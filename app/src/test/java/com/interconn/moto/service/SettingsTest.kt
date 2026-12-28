package com.interconn.moto.service

import com.interconn.moto.audio.VoiceGate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class SettingsTest {
    @Test
    fun defaultsKeepV1Behaviour() {
        val s = IntercomSettings()
        assertEquals(100, s.peerVolume)
        assertFalse(s.voiceActivation)
        assertFalse(s.headsetButton)
        assertFalse(s.showMicLevel)
        assertEquals(VoiceGate.Sensitivity.MEDIUM, s.sensitivity)
    }

    @Test
    fun volumeIsLimited() {
        assertEquals(10, IntercomSettings(peerVolume = 0).sanitized().peerVolume)
        assertEquals(200, IntercomSettings(peerVolume = 900).sanitized().peerVolume)
        assertEquals(0, IntercomSettings(musicVolume = -5).sanitized().musicVolume)
        assertEquals(100, IntercomSettings(musicVolume = 101).sanitized().musicVolume)
        assertEquals(150, IntercomSettings(peerVolume = 150).sanitized().peerVolume)
    }

    @Test
    fun unknownSensitivityFallsBackToMedium() {
        assertEquals(VoiceGate.Sensitivity.HIGH, IntercomSettings.parseSensitivity("HIGH"))
        assertEquals(VoiceGate.Sensitivity.MEDIUM, IntercomSettings.parseSensitivity("otra"))
        assertEquals(VoiceGate.Sensitivity.MEDIUM, IntercomSettings.parseSensitivity(null))
    }
}
