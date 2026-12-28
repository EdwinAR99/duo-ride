package com.interconn.moto.service

import android.content.Context
import android.content.SharedPreferences
import com.interconn.moto.audio.VoiceGate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Ajustes del usuario. Los valores por defecto dejan la voz igual que en la v1. */
data class IntercomSettings(
    /** Volumen de la voz del compañero, en % del original. */
    val peerVolume: Int = 100,
    val voiceActivation: Boolean = false,
    val sensitivity: VoiceGate.Sensitivity = VoiceGate.Sensitivity.MEDIUM,
    val headsetButton: Boolean = false,
    /** Volumen de la música compartida, en %. */
    val musicVolume: Int = 100,
    /** Barra de nivel en la tarjeta del usuario durante la sesión. */
    val showMicLevel: Boolean = false,
) {
    /** Lleva a un valor válido lo que venga de fuera (disco o pantalla). */
    fun sanitized() = copy(
        peerVolume = peerVolume.coerceIn(MIN_VOLUME, MAX_VOLUME),
        musicVolume = musicVolume.coerceIn(0, 100),
    )

    companion object {
        const val MIN_VOLUME = 10
        const val MAX_VOLUME = 200

        fun parseSensitivity(name: String?): VoiceGate.Sensitivity =
            VoiceGate.Sensitivity.entries.firstOrNull { it.name == name } ?: VoiceGate.Sensitivity.MEDIUM
    }
}

/** Guarda los ajustes entre sesiones. La pantalla escribe; el servicio observa y aplica (design.md, D2). */
class SettingsStore private constructor(private val prefs: SharedPreferences) {

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<IntercomSettings> = _settings.asStateFlow()

    fun update(transform: (IntercomSettings) -> IntercomSettings) {
        val new = transform(_settings.value).sanitized()
        if (new == _settings.value) return
        _settings.value = new
        prefs.edit()
            .putInt(VOLUME, new.peerVolume)
            .putBoolean(VOICE, new.voiceActivation)
            .putString(SENSITIVITY, new.sensitivity.name)
            .putBoolean(BUTTON, new.headsetButton)
            .putInt(MUSIC, new.musicVolume)
            .putBoolean(MIC_LEVEL, new.showMicLevel)
            .apply()
    }

    private fun load() = IntercomSettings(
        peerVolume = prefs.getInt(VOLUME, 100),
        voiceActivation = prefs.getBoolean(VOICE, false),
        sensitivity = IntercomSettings.parseSensitivity(prefs.getString(SENSITIVITY, null)),
        headsetButton = prefs.getBoolean(BUTTON, false),
        musicVolume = prefs.getInt(MUSIC, 100),
        showMicLevel = prefs.getBoolean(MIC_LEVEL, false),
    ).sanitized()

    companion object {
        private const val VOLUME = "peer_volume"
        private const val VOICE = "voice_activation"
        private const val SENSITIVITY = "sensitivity"
        private const val BUTTON = "headset_button"
        private const val MUSIC = "music_volume"
        private const val MIC_LEVEL = "show_mic_level"

        @Volatile private var instance: SettingsStore? = null

        fun get(context: Context): SettingsStore = instance ?: synchronized(this) {
            instance ?: SettingsStore(
                context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE),
            ).also { instance = it }
        }
    }
}
