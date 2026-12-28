package com.interconn.moto.diag

import com.interconn.moto.audio.AudioRouter
import com.interconn.moto.audio.VoiceGate
import com.interconn.moto.session.SessionEvent
import com.interconn.moto.session.SessionState
import com.interconn.moto.update.UpdateError
import com.interconn.moto.update.UpdatePhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.OffsetDateTime
import java.util.concurrent.TimeUnit

class DiagTest {
    @get:Rule val tmp = TemporaryFolder()
    private val time = OffsetDateTime.parse("2026-12-28T10:15:03.120-05:00")

    private fun DiagLog.text(): String {
        val out = File(tmp.root, "copia/salida.txt")
        return if (export(out).get(5, TimeUnit.SECONDS)) out.readText() else ""
    }

    private val all = listOf(
        DiagEvent.SessionStart(host = true, version = 9, sdk = 36),
        DiagEvent.Settings(true, VoiceGate.Sensitivity.MEDIUM),
        DiagEvent.state(SessionState.Connected, SessionState.Recovering(1, 0, true), SessionEvent.SignalingLost),
        DiagEvent.Ice(DiagState.CONNECTED),
        DiagEvent.Route(AudioRouter.Route.BLUETOOTH_SCO),
        DiagEvent.HeadsetChannel(false),
        DiagEvent.Mic(userMuted = false, autoMuted = true, inCall = false),
        DiagEvent.Gate(true),
        DiagEvent.UpdateFailed(UpdatePhase.DOWNLOAD, UpdateError.NO_SPACE, 1006, 106_007_322, null),
        DiagEvent.Summary(-25, -60, 21.44, 0.0, 1.25, 12, null, 40),
    )

    @Test
    fun writesInOrderWithTimeAndCause() {
        val log = DiagLog(tmp.root, now = { time })
        all.forEach(log::add)
        val lines = log.text().trim().lines()
        assertEquals(all.size, lines.size)
        assertEquals("2026-12-28T10:15:03.120-05:00 inicio anfitrion=si version=9 android=36", lines[0])
        assertTrue(lines[2].endsWith("estado de=CONNECTED a=RECOVERING por=SIGNALING_LOST intento=1"))
        assertTrue(
            lines[8].endsWith(
                "actualizacion_fallida paso=DOWNLOAD error=NO_SPACE codigo=1006 necesita_bytes=106007322 hay_bytes=-",
            ),
        )
        assertTrue(
            lines.last().endsWith(
                "voz_db=-25 ruido_db=-60 envio_kbps=21.4 recepcion_kbps=0.0 perdida_pct=1.3 jitter_ms=12 " +
                    "ida_vuelta_ms=- reconstruido_ms=40",
            ),
        )
    }

    /** Ningún evento admite texto libre: un secreto, una IP o un SSID no caben. */
    @Test
    fun eventsOnlyHoldClosedFields() {
        val kinds = DiagEvent::class.java.declaredClasses.filter { DiagEvent::class.java.isAssignableFrom(it) }
        assertEquals(all.map { it.javaClass }.toSet(), kinds.toSet())
        for (kind in kinds) for (field in kind.declaredFields) {
            val t = field.type
            val closed = t.isPrimitive || t == Integer::class.java || t == java.lang.Long::class.java || Enum::class.java.isAssignableFrom(t)
            assertTrue("${kind.simpleName}.${field.name}: $t", closed)
        }
        all.forEach { assertTrue(it.line(), it.line().matches(Regex("""[a-z_]+( [a-z_]+=[A-Za-z0-9_.\-]+)*"""))) }
    }

    @Test
    fun staysUnderTheLimitAndKeepsTheNewest() {
        val dir = File(tmp.root, "registro")
        val log = DiagLog(dir, maxBytes = 4_000)
        repeat(500) { log.add(DiagEvent.SessionStart(true, it, 36)) }
        val versions = Regex("version=(\\d+)").findAll(log.text()).map { it.groupValues[1].toInt() }.toList()
        assertTrue(dir.walk().filter { it.isFile }.sumOf { it.length() } <= 4_000)
        assertEquals(499, versions.last())
        assertEquals((versions.first()..499).toList(), versions)
        assertTrue(versions.size > 20)
    }

    @Test
    fun survivesReopeningAndCanBeCleared() {
        DiagLog(tmp.root).run { add(DiagEvent.Gate(true)); text() }
        val log = DiagLog(tmp.root)
        log.add(DiagEvent.Gate(false))
        assertEquals(2, log.text().trim().lines().size)
        val copy = File(tmp.root, "copia/salida.txt")
        log.clear(copy).get(5, TimeUnit.SECONDS)
        assertFalse(copy.exists())
        assertEquals("", log.text())
    }

    @Test
    fun levelsSeparateVoiceFromNoise() {
        val meter = LevelMeter()
        assertNull(meter.take())
        repeat(700) { meter.add(-60.0) }
        repeat(300) { meter.add(-24.6) }
        assertEquals(LevelMeter.Levels(voiceDb = -25, noiseDb = -60), meter.take())
        assertNull(meter.take())
        meter.add(-200.0)
        assertEquals(LevelMeter.Levels(-96, -96), meter.take())
    }
}
