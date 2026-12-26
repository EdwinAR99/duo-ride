package com.interconn.moto.audio

import android.content.Context
import android.content.Intent
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import kotlin.math.abs

/** Decide si un evento de los audífonos es una pulsación para el intercom. Lógica pura. */
class HeadsetPressFilter {
    private var lastAcceptedMs: Long? = null

    /**
     * @param eventMs instante del evento. Unos audífonos pueden enviar tecla y orden de colgar
     *                a la vez: dos eventos a menos de [DEBOUNCE_MS] son la misma pulsación.
     * @param callEndedMs fin de la última llamada real: al colgar también se cierra el canal.
     */
    fun accept(eventMs: Long, enabled: Boolean, connected: Boolean, inCall: Boolean, callEndedMs: Long?): Boolean {
        if (!enabled || !connected || inCall) return false
        if (callEndedMs != null && eventMs - callEndedMs < AFTER_CALL_MS) return false
        lastAcceptedMs?.let { if (abs(eventMs - it) < DEBOUNCE_MS) return false }
        lastAcceptedMs = eventMs
        return true
    }

    companion object {
        const val DEBOUNCE_MS = 500L
        const val AFTER_CALL_MS = 3_000L
    }
}

/**
 * Recibe la tecla multimedia de los audífonos (design.md, D5, vía 1). Mientras está activa
 * puede quitarle el botón a la app de música: solo se usa si el usuario activa el ajuste.
 */
class HeadsetButton(private val context: Context, private val onPress: (eventMs: Long) -> Unit) {
    private var session: MediaSession? = null

    fun start() {
        if (session != null) return
        session = MediaSession(context, "intercom").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onMediaButtonEvent(intent: Intent): Boolean {
                    @Suppress("DEPRECATION")
                    val key: KeyEvent? = if (Build.VERSION.SDK_INT >= 33) {
                        intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
                    } else {
                        intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT)
                    }
                    Log.i(TAG, "Tecla de audífonos: $key")
                    if (key == null || key.keyCode !in KEYS) return super.onMediaButtonEvent(intent)
                    if (key.action == KeyEvent.ACTION_DOWN && key.repeatCount == 0) {
                        onPress(SystemClock.elapsedRealtime())
                    }
                    return true
                }
            })
            setPlaybackState(
                PlaybackState.Builder()
                    .setActions(PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE)
                    .setState(PlaybackState.STATE_PLAYING, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1f)
                    .build(),
            )
            isActive = true
        }
    }

    fun stop() {
        session?.release()
        session = null
    }

    private companion object {
        const val TAG = "HeadsetButton"
        val KEYS = setOf(
            KeyEvent.KEYCODE_HEADSETHOOK, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
            KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE,
        )
    }
}
