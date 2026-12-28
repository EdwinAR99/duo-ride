package com.interconn.moto.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MicMeterTest {
    private val meter = MicMeter()
    private var now = 0L

    private fun feed(db: Double, ms: Int, threshold: Double? = null, sent: Boolean = true) =
        repeat(ms / 10) {
            now += 10
            meter.add(db, threshold, sent, now)
        }

    private fun level() = meter.read(now)!!.levelDb

    @Test
    fun shortSyllableIsSeenByTheNextRead() {
        feed(-60.0, 500)
        feed(-20.0, 10)
        feed(-60.0, MicMeter.READ_EVERY_MS.toInt())
        assertEquals(-20.0, level(), 0.0)
    }

    @Test
    fun dropsWithin200ms() {
        feed(-20.0, 500)
        // El peor caso: el sonido baja justo después de una lectura.
        feed(-60.0, 200 - MicMeter.READ_EVERY_MS.toInt())
        assertEquals(-60.0, level(), 0.0)
    }

    @Test
    fun twoReadersSeeTheSame() {
        feed(-60.0, 100)
        feed(-20.0, 10)
        val first = meter.read(now)
        assertEquals(first, meter.read(now))
        assertEquals(-20.0, first!!.levelDb, 0.0)
    }

    @Test
    fun staleReadingIsEmpty() {
        assertNull(meter.read(0))
        feed(-20.0, 100)
        assertEquals(-20.0, meter.read(now + MicMeter.STALE_MS)!!.levelDb, 0.0)
        assertNull(meter.read(now + MicMeter.STALE_MS + 1))
        // Al volver el sonido no reaparece el nivel de antes.
        now += 1_000
        feed(-60.0, 10)
        assertEquals(-60.0, level(), 0.0)
    }

    @Test
    fun keepsThresholdAndSent() {
        feed(-50.0, 100, threshold = -33.0, sent = false)
        assertEquals(-33.0, meter.read(now)!!.thresholdDb!!, 0.0)
        assertFalse(meter.read(now)!!.sent)
        feed(-50.0, 10, threshold = null, sent = true)
        assertNull(meter.read(now)!!.thresholdDb)
        assertTrue(meter.read(now)!!.sent)
    }
}
