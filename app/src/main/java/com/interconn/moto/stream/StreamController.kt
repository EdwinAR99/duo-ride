package com.interconn.moto.stream

import android.content.Context
import android.media.projection.MediaProjection
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import com.interconn.moto.R
import com.interconn.moto.music.Side
import com.interconn.moto.signaling.SignalingMessage
import com.interconn.moto.ui.UiText
import com.interconn.moto.ui.uiText
import java.io.IOException
import kotlin.concurrent.thread

/** Órdenes para la app de música del teléfono que transmite. */
enum class StreamCommand { TOGGLE, NEXT, PREVIOUS }

/** Lo que la pantalla y la notificación necesitan de la transmisión. */
data class StreamUi(
    /** null hasta que el compañero diga si su versión puede transmitir. */
    val peerSupports: Boolean? = null,
    val sending: Boolean = false,
    val receiving: Boolean = false,
    /** Hay conexión de audio entre los dos. */
    val linked: Boolean = false,
    /** Suena música en el teléfono que transmite. */
    val playing: Boolean = false,
    /** Se transmite, pero nunca ha llegado sonido. */
    val silent: Boolean = false,
    val notice: UiText? = null,
) {
    val live: Boolean get() = sending || receiving
}

/**
 * Transmisión en directo del audio de un teléfono al otro (design.md de transmitir-audio).
 * Lo crea y lo usa [com.interconn.moto.service.IntercomService] desde el hilo principal.
 */
class StreamController(
    private val context: Context,
    private val side: Side,
    private val secret: String,
    private val hostAddress: () -> String?,
    private val send: (SignalingMessage) -> Unit,
    private val controlMusicApp: (StreamCommand) -> Unit,
    private val onChanged: () -> Unit,
) {
    private val main = Handler(Looper.getMainLooper())
    private var released = false
    private var connected = false
    private var peerSupports: Boolean? = null
    private var peerSending = false
    private var notice: UiText? = null
    private var silent = false
    private var playing = false

    private var projection: MediaProjection? = null
    private var capture: PlaybackCapture? = null
    /** Lo capturado, pendiente de enviar. No nulo mientras se transmite; lo leen los hilos de red. */
    @Volatile private var outgoing: JitterBuffer? = null

    private var server: StreamServer? = null
    private var hostPort: Int? = null
    private var client: StreamClient? = null

    /** Conexión de audio en curso y, si se recibe, su reproductor. */
    private var active: StreamLink? = null
    private var player: StreamPlayer? = null
    private var volume = 1f
    private var inCall = false

    val sending: Boolean get() = outgoing != null

    val ui: StreamUi
        get() = StreamUi(peerSupports, sending, peerSending && !sending, active != null, playing, silent, notice)

    fun start() {
        if (side != Side.HOST) return
        try {
            server = StreamServer(secret, serverHandler).also { it.start() }
        } catch (e: IOException) {
            Log.e(TAG, "Sin puerto para transmitir audio", e)
        }
    }

    fun release() {
        released = true
        main.removeCallbacksAndMessages(null)
        endCapture()
        client?.close()
        server?.stop()
        active?.buffer?.close()
    }

    fun setVolume(percent: Int) {
        // El oído percibe el volumen de forma no lineal (igual que la música por archivos).
        val v = percent.coerceIn(0, 100) / 100f
        volume = v * v
        applyGain()
    }

    fun setInCall(value: Boolean) {
        inCall = value
        applyGain()
    }

    private fun applyGain() {
        player?.setGain(if (inCall) 0f else volume)
    }

    /** Controla la app de música que se está transmitiendo, esté en este teléfono o en el otro. */
    fun control(command: StreamCommand) {
        if (sending) controlMusicApp(command) else if (peerSending) send(SignalingMessage.StreamControl(command))
    }

    // ------------------------------------------------------------------ transmitir

    fun canStart() = connected && peerSupports == true && !peerSending && !sending

    /** [newProjection] ya autorizada y con el servicio en primer plano del tipo adecuado. */
    fun startSending(newProjection: MediaProjection) {
        if (!canStart()) {
            newProjection.stop()
            return
        }
        notice = null
        silent = false
        playing = false
        projection = newProjection
        newProjection.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                if (projection === newProjection) stopSending(STOPPED_BY_SYSTEM)
            }
        }, main)
        val buffer = JitterBuffer(start = 1, max = SEND_MAX)
        try {
            capture = PlaybackCapture(newProjection, context.applicationInfo.uid, buffer) {
                main.post { if (outgoing === buffer) stopSending(CAPTURE_FAILED) }
            }.also { it.start() }
        } catch (e: Exception) {
            // UnsupportedOperationException, SecurityException... según el fabricante.
            Log.w(TAG, "No se puede capturar el audio", e)
            buffer.close()
            endCapture()
            fail(CAPTURE_FAILED)
            return
        }
        outgoing = buffer
        Log.i(TAG, "Transmisión iniciada")
        send(SignalingMessage.StreamState(true))
        main.postDelayed(watch, WATCH_MS)
        pump()
        onChanged()
    }

    fun fail(message: UiText) {
        notice = message
        onChanged()
    }

    fun stopSending(reason: UiText? = null) {
        if (!sending) return
        Log.i(TAG, "Transmisión detenida: ${reason?.resolve(context) ?: "por el usuario"}")
        endCapture()
        client?.close()
        server?.dropAll()
        silent = false
        playing = false
        notice = reason
        send(SignalingMessage.StreamState(false))
        onChanged()
    }

    private fun endCapture() {
        main.removeCallbacks(watch)
        capture?.stop()
        capture = null
        outgoing?.close()
        outgoing = null
        val p = projection
        projection = null // antes de stop(): su aviso ya no debe hacer nada
        p?.stop()
    }

    /** Detecta silencio y deja en el registro cómo va la transmisión. */
    private val watch = object : Runnable {
        override fun run() {
            val c = capture ?: return
            val quietMs = SystemClock.elapsedRealtime() - c.lastSoundMs
            val nowSilent = !c.heard && quietMs >= SILENT_MS
            val nowPlaying = c.heard && quietMs < PAUSED_MS
            Log.i(TAG, "Transmitiendo: conectado=${active != null} sin sonido=${quietMs / 1000} s descartados=${outgoing?.dropped}")
            if (nowSilent != silent || nowPlaying != playing) {
                silent = nowSilent
                if (nowPlaying != playing) {
                    playing = nowPlaying
                    send(SignalingMessage.StreamState(true, playing))
                }
                onChanged()
            }
            main.postDelayed(this, WATCH_MS)
        }
    }

    // ------------------------------------------------------------------ enlace

    fun onPeerConnected() {
        connected = true
        if (side == Side.HOST) server?.let { send(SignalingMessage.StreamPort(it.port)) } else hostPort = null
        if (sending) send(SignalingMessage.StreamState(true, playing))
        onChanged()
    }

    fun onPeerDisconnected() {
        if (!connected) return
        connected = false
        // Si el compañero sigue transmitiendo, lo repetirá al volver.
        peerSending = false
        client?.close()
        server?.dropAll()
        onChanged()
    }

    fun onPeerSupports(supported: Boolean) {
        if (peerSupports == supported) return
        peerSupports = supported
        onChanged()
    }

    fun onMessage(m: SignalingMessage.Stream) {
        when (m) {
            is SignalingMessage.StreamPort -> if (side == Side.GUEST) hostPort = m.port
            is SignalingMessage.StreamState -> {
                peerSending = m.active
                if (m.active) notice = null
                // Empezaron los dos a la vez: gana el anfitrión.
                if (m.active && sending && side == Side.GUEST) stopSending()
                if (!sending) {
                    playing = m.active && m.playing
                    if (!m.active) client?.close()
                }
            }
            is SignalingMessage.StreamControl -> if (sending) controlMusicApp(m.command)
        }
        pump()
        onChanged()
    }

    /** Invitado: abre la conexión que haga falta, si no hay ya una. */
    private fun pump() {
        if (side != Side.GUEST || !connected || client != null || released) return
        val op = when {
            sending -> StreamOp.SEND
            peerSending -> StreamOp.LISTEN
            else -> return
        }
        val port = hostPort ?: return
        val host = hostAddress() ?: return
        val link = StreamLink(op, if (op == StreamOp.SEND) outgoing!! else receiveBuffer())
        val c = StreamClient(host, port, secret)
        client = c
        thread(name = "stream-client", isDaemon = true) {
            try {
                c.run(link) { main.post { opened(link, incoming = op == StreamOp.LISTEN) } }
            } catch (e: IOException) {
                Log.i(TAG, "Conexión de audio cerrada: ${e.message}")
            }
            if (op == StreamOp.LISTEN) link.buffer.close()
            main.post {
                closed(link)
                client = null
                main.postDelayed({ pump() }, RETRY_MS)
            }
        }
    }

    private val serverHandler = object : StreamServer.Handler {
        override fun open(op: StreamOp): StreamLink? {
            val out = outgoing
            val buffer = when (op) {
                StreamOp.LISTEN -> out
                StreamOp.SEND -> if (out == null) receiveBuffer() else null
            } ?: return null
            val link = StreamLink(op, buffer)
            main.post { opened(link, incoming = op == StreamOp.SEND) }
            return link
        }

        override fun onClosed(link: StreamLink) {
            if (link.op == StreamOp.SEND) link.buffer.close()
            main.post { closed(link) }
        }
    }

    private fun receiveBuffer() = JitterBuffer(RECEIVE_START, RECEIVE_MAX)

    private fun opened(link: StreamLink, incoming: Boolean) {
        if (released || link.buffer.closed) return
        Log.i(TAG, "Conexión de audio abierta: ${link.op}")
        active = link
        if (incoming) {
            try {
                player = StreamPlayer(link.buffer).also { it.start() }
                applyGain()
            } catch (e: UnsupportedOperationException) {
                Log.w(TAG, "No se puede reproducir la transmisión", e)
                link.buffer.close()
                notice = uiText(R.string.stream_play_failed)
            }
        }
        onChanged()
    }

    private fun closed(link: StreamLink) {
        if (released || active !== link) return
        if (link.buffer.dropped > 0) Log.i(TAG, "Bloques descartados: ${link.buffer.dropped}")
        active = null
        player = null
        onChanged()
    }

    private companion object {
        const val TAG = "AudioStream"
        const val RECEIVE_START = 6 // 120 ms
        const val RECEIVE_MAX = 20 // 400 ms
        const val SEND_MAX = 20
        const val RETRY_MS = 1_000L
        const val WATCH_MS = 1_000L
        const val SILENT_MS = 5_000L
        const val PAUSED_MS = 1_500L
        val STOPPED_BY_SYSTEM = uiText(R.string.stream_stopped_by_system)
        val CAPTURE_FAILED = uiText(R.string.stream_capture_failed)
    }
}
