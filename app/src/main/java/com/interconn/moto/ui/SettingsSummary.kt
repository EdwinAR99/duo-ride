package com.interconn.moto.ui

import com.interconn.moto.R
import com.interconn.moto.audio.VoiceGate.Sensitivity
import com.interconn.moto.service.IntercomSettings

/** Valor actual que muestra la fila de cada apartado de los ajustes. */
object SettingsSummary {
    fun mic(s: IntercomSettings): UiText = uiText(
        when {
            !s.voiceActivation -> R.string.settings_mic_open
            s.sensitivity == Sensitivity.LOW -> R.string.settings_mic_low
            s.sensitivity == Sensitivity.HIGH -> R.string.settings_mic_high
            else -> R.string.settings_mic_medium
        },
    )

    fun headset(s: IntercomSettings): UiText =
        uiText(if (s.headsetButton) R.string.settings_headset_on else R.string.settings_headset_off)

    fun language(language: AppLanguage): UiText = uiText(
        when (language) {
            AppLanguage.SYSTEM -> R.string.language_system
            AppLanguage.SPANISH -> R.string.language_spanish
            AppLanguage.ENGLISH -> R.string.language_english
        },
    )

    /** [newer]: versión más nueva que la instalada, si ya se conoce. */
    fun updates(installed: String, newer: String?): UiText =
        if (newer != null) uiText(R.string.update_available, newer) else uiText(R.string.settings_version, installed)
}
