package com.interconn.moto.rtc

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import com.interconn.moto.audio.AudioRouter
import com.interconn.moto.audio.MicGate
import com.interconn.moto.audio.MicMeter
import com.interconn.moto.service.IntercomSettings
import org.webrtc.IceCandidate
import org.webrtc.PeerConnection
import org.webrtc.SessionDescription

/**
 * Enciende el micrófono sin una sesión, para probar la sensibilidad (barra-microfono, design.md, D7).
 * Conecta el teléfono consigo mismo: WebRTC solo graba si tiene a quién enviar, y así el sonido
 * pasa por el mismo procesado que en una sesión. No se guarda, no se reproduce ni sale del teléfono.
 * Se usa desde el hilo principal.
 */
class MicTest(context: Context, private val onFailed: () -> Unit) {
    val meter = MicMeter()
    private val gate = MicGate(meter)
    private val main = Handler(Looper.getMainLooper())
    private var released = false

    // Con los audífonos conectados, se prueba su micrófono, como en una sesión.
    private val router = AudioRouter(context.applicationContext, object : AudioRouter.Listener {
        override fun onRouteChanged(route: AudioRouter.Route) = Unit
        override fun onHeadsetAudioClosed(eventMs: Long) = Unit
        override fun onHeadsetChannel(open: Boolean) = Unit
    })
    private val engine = RtcEngine(context, loopback = true) { levelDb, blockMs ->
        gate.process(levelDb, blockMs, SystemClock.elapsedRealtime())
    }
    private val sender: RtcSession = RtcSession(engine, isOfferer = true, Side { receiver })
    private val receiver: RtcSession = RtcSession(engine, isOfferer = false, Side { sender })

    private val checkSound = Runnable { if (meter.read(SystemClock.elapsedRealtime()) == null) onFailed() }

    fun apply(settings: IntercomSettings) {
        gate.sensitivity = settings.sensitivity
        gate.voiceActivation = settings.voiceActivation
    }

    fun start() {
        router.start()
        // No silenciar el micrófono de ninguno de los dos: WebRTC lo aplica a todos y deja de medir.
        sender.start()
        main.postDelayed(checkSound, START_TIMEOUT_MS)
    }

    fun release() {
        if (released) return
        released = true
        main.removeCallbacks(checkSound)
        sender.close()
        receiver.close()
        engine.dispose()
        router.stop()
    }

    /** Entrega a [other] lo que en una sesión viajaría por el canal de control. */
    private inner class Side(private val other: () -> RtcSession) : RtcSession.Listener {
        override fun onLocalDescription(sdp: SessionDescription) = post {
            if (sdp.type == SessionDescription.Type.OFFER) other().onRemoteOffer(sdp.description)
            else other().onRemoteAnswer(sdp.description)
        }

        override fun onLocalCandidate(candidate: IceCandidate) = post { other().onRemoteCandidate(candidate) }

        override fun onIceState(state: PeerConnection.IceConnectionState) {
            if (state == PeerConnection.IceConnectionState.FAILED) fail("ICE")
        }

        /** Nadie quiere oírse a sí mismo. */
        override fun onRemoteTrack() = post {
            sender.setPlaybackEnabled(false)
            receiver.setPlaybackEnabled(false)
        }

        override fun onError(message: String) = fail(message)

        private fun fail(reason: String) = post {
            Log.w("MicTest", "Falló la prueba del micrófono: $reason")
            onFailed()
        }

        private fun post(action: () -> Unit) {
            main.post { if (!released) action() }
        }
    }

    private companion object {
        const val START_TIMEOUT_MS = 8_000L
    }
}
