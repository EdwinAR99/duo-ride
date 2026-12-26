package com.interconn.moto.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceGateTest {
    private val gate = VoiceGate()

    private fun feed(db: Double, ms: Int): Boolean {
        repeat(ms / 10) { gate.process(db, 10) }
        return gate.isOpen
    }

    @Test
    fun opensWithin100msOfVoice() {
        assertFalse(feed(-60.0, 1_000))
        assertTrue(feed(-25.0, 100))
    }

    @Test
    fun shortPauseKeepsItOpenAndLongPauseCloses() {
        feed(-60.0, 1_000)
        feed(-25.0, 500)
        assertTrue(feed(-60.0, 700))
        assertFalse(feed(-60.0, 300))
    }

    @Test
    fun constantNoiseClosesAfterAdapting() {
        feed(-60.0, 1_000)
        feed(-25.0, VoiceGate.NOISE_WINDOW_MS + 1_500)
        assertFalse(gate.isOpen)
        assertFalse(feed(-25.0, 5_000))
        // Y la voz por encima de ese ruido vuelve a abrir.
        assertTrue(feed(-8.0, 100))
    }

    @Test
    fun longSpeechWithGapsStaysOpen() {
        feed(-60.0, 1_000)
        repeat(40) {
            assertTrue(feed(-25.0, 300))
            assertTrue(feed(-55.0, 100))
        }
    }

    @Test
    fun sensitivityChangesTheThreshold() {
        // Voz 15 dB por encima de un ruido de -45: abre en media y alta, no en baja.
        val expected = mapOf(
            VoiceGate.Sensitivity.LOW to false,
            VoiceGate.Sensitivity.MEDIUM to true,
            VoiceGate.Sensitivity.HIGH to true,
        )
        for ((s, open) in expected) {
            gate.reset()
            gate.sensitivity = s
            feed(-45.0, 1_000)
            assertEquals(s.name, open, feed(-30.0, 200))
        }
    }

    @Test
    fun faintNoiseInSilenceDoesNotOpen() {
        feed(-90.0, 1_000)
        assertFalse(feed(-58.0, 500))
    }

    @Test
    fun levelOfPcm() {
        assertEquals(-96.0, VoiceGate.levelDb(ByteArray(320)), 0.01)
        // -16384 en little-endian: la mitad de la escala, -6 dBFS.
        val half = ByteArray(320) { if (it % 2 == 0) 0 else 0xC0.toByte() }
        assertEquals(-6.02, VoiceGate.levelDb(half), 0.01)
    }

    @Test
    fun anyMuteWinsOverVoice() {
        for (voice in listOf(true, false)) {
            assertFalse(micShouldSend(true, false, false, voice, true))
            assertFalse(micShouldSend(false, true, false, voice, true))
            assertFalse(micShouldSend(false, false, true, voice, true))
        }
        assertTrue(micShouldSend(false, false, false, voiceActivation = false, gateOpen = false))
        assertFalse(micShouldSend(false, false, false, voiceActivation = true, gateOpen = false))
        assertTrue(micShouldSend(false, false, false, voiceActivation = true, gateOpen = true))
    }
}

class HeadsetPressFilterTest {
    private val f = HeadsetPressFilter()
    private fun press(at: Long, enabled: Boolean = true, connected: Boolean = true, inCall: Boolean = false, ended: Long? = null) =
        f.accept(at, enabled, connected, inCall, ended)

    @Test
    fun groupsEventsOfTheSamePress() {
        assertTrue(press(1_000))
        assertFalse(press(1_300))
        assertFalse(press(900)) // el cierre del canal se procesa tarde, con su hora original
        assertTrue(press(1_600))
    }

    @Test
    fun ignoredWhenDisabledDisconnectedOrInCall() {
        assertFalse(press(1_000, enabled = false))
        assertFalse(press(1_000, connected = false))
        assertFalse(press(1_000, inCall = true))
        assertTrue(press(1_000))
    }

    @Test
    fun ignoredRightAfterACall() {
        assertFalse(press(10_000, ended = 9_000))
        assertFalse(press(10_000, ended = 10_100))
        assertTrue(press(13_000, ended = 9_000))
    }
}
