package com.interconn.moto.audio

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MicGateTest {
    private val meter = MicMeter()
    private val gate = MicGate(meter)
    private var now = 0L

    private fun feed(db: Double, ms: Int): Boolean {
        var sent = false
        repeat(ms / 10) {
            now += 10
            sent = gate.process(db, 10, now)
        }
        return sent
    }

    private fun reading() = meter.read(now)!!

    @Test
    fun withoutVoiceActivationEverythingIsSentAndMeasured() {
        assertTrue(feed(-60.0, 500))
        assertTrue(reading().sent)
        assertNull(reading().thresholdDb)
        assertTrue(reading().levelDb < -59)
    }

    @Test
    fun withVoiceActivationTheReadingMatchesWhatIsSent() {
        gate.voiceActivation = true
        assertFalse(feed(-60.0, 1_000))
        assertFalse(reading().sent)
        assertNotNull(reading().thresholdDb)
        assertTrue(feed(-25.0, 100))
        assertTrue(reading().sent)
        assertTrue(reading().levelDb > reading().thresholdDb!!)
    }

    @Test
    fun moreSensitivityLowersTheMark() {
        gate.voiceActivation = true
        val marks = VoiceGate.Sensitivity.entries.map {
            gate.sensitivity = it
            feed(-50.0, 100)
            reading().thresholdDb!!
        }
        assertTrue(marks[0] > marks[1] && marks[1] > marks[2])
    }

    @Test
    fun turningVoiceActivationOffClosesTheGate() {
        gate.voiceActivation = true
        feed(-60.0, 1_000)
        feed(-25.0, 100)
        assertTrue(gate.isOpen)
        gate.voiceActivation = false
        feed(-25.0, 10)
        assertFalse(gate.isOpen)
    }
}
