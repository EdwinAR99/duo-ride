package com.interconn.moto.ui

import com.interconn.moto.R
import com.interconn.moto.audio.VoiceGate.Sensitivity
import com.interconn.moto.service.IntercomSettings
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsSummaryTest {
    @Test
    fun micShowsSensitivityOnlyWithVoiceActivation() {
        for (level in Sensitivity.entries) {
            assertEquals(uiText(R.string.settings_mic_open), SettingsSummary.mic(IntercomSettings(sensitivity = level)))
        }
        fun byVoice(level: Sensitivity) = SettingsSummary.mic(IntercomSettings(voiceActivation = true, sensitivity = level))
        assertEquals(uiText(R.string.settings_mic_low), byVoice(Sensitivity.LOW))
        assertEquals(uiText(R.string.settings_mic_medium), byVoice(Sensitivity.MEDIUM))
        assertEquals(uiText(R.string.settings_mic_high), byVoice(Sensitivity.HIGH))
    }

    @Test
    fun headsetButton() {
        assertEquals(uiText(R.string.settings_headset_off), SettingsSummary.headset(IntercomSettings()))
        assertEquals(uiText(R.string.settings_headset_on), SettingsSummary.headset(IntercomSettings(headsetButton = true)))
    }

    @Test
    fun languages() {
        assertEquals(uiText(R.string.language_system), SettingsSummary.language(AppLanguage.SYSTEM))
        assertEquals(uiText(R.string.language_spanish), SettingsSummary.language(AppLanguage.SPANISH))
        assertEquals(uiText(R.string.language_english), SettingsSummary.language(AppLanguage.ENGLISH))
    }

    @Test
    fun newVersionReplacesTheInstalledOne() {
        assertEquals(uiText(R.string.settings_version, "0.9.1"), SettingsSummary.updates("0.9.1", null))
        assertEquals(uiText(R.string.update_available, "0.9.2"), SettingsSummary.updates("0.9.1", "0.9.2"))
    }
}
