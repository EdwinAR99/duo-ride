package com.interconn.moto.audio

import android.media.AudioManager
import android.media.ToneGenerator
import android.util.Log

/**
 * Avisos sonoros en los audífonos (spec link-recovery): durante la marcha no se mira la pantalla.
 * Se reproducen por el flujo de llamada, que es el que va a los audífonos en modo comunicación.
 */
class Tones {
    private val generator: ToneGenerator? = try {
        ToneGenerator(AudioManager.STREAM_VOICE_CALL, 90)
    } catch (e: RuntimeException) {
        Log.w("Tones", "ToneGenerator no disponible", e)
        null
    }

    /** Tono descendente: se perdió la conexión con el compañero. */
    fun playDisconnected() {
        generator?.startTone(ToneGenerator.TONE_CDMA_CALLDROP_LITE, 600)
    }

    /** Doble pitido: la conexión volvió. */
    fun playConnected() {
        generator?.startTone(ToneGenerator.TONE_PROP_ACK, 400)
    }

    /** Tono grave: micrófono silenciado desde los audífonos. */
    fun playMuted() {
        generator?.startTone(ToneGenerator.TONE_DTMF_1, 150)
    }

    /** Tono agudo: micrófono activo de nuevo. */
    fun playUnmuted() {
        generator?.startTone(ToneGenerator.TONE_DTMF_D, 150)
    }

    /** Pitidos alternos: batería baja. */
    fun playLowBattery() {
        generator?.startTone(ToneGenerator.TONE_CDMA_ABBR_ALERT, 800)
    }

    fun release() {
        generator?.release()
    }
}
