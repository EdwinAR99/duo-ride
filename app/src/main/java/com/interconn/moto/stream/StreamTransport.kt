package com.interconn.moto.stream

import com.interconn.moto.music.Wire
import org.json.JSONObject
import java.io.DataInputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread

/** Lo que el invitado quiere hacer con la conexión. */
enum class StreamOp { LISTEN, SEND }

/** Una conexión de audio. Cada una es distinta aunque comparta el búfer con la anterior. */
class StreamLink(val op: StreamOp, val buffer: JitterBuffer)

/** Envía bloques hasta que se cierre el búfer o falle la conexión. */
internal fun sendAudio(from: JitterBuffer, out: OutputStream) {
    while (!from.closed) from.take(500)?.let(out::write)
}

/** Recibe bloques hasta que se corte la conexión. */
internal fun receiveAudio(input: InputStream, to: JitterBuffer) {
    val data = DataInputStream(input)
    while (!to.closed) to.put(ByteArray(Pcm.CHUNK_BYTES).also(data::readFully))
}

private fun tune(s: Socket) {
    s.tcpNoDelay = true
    // Poco búfer en el sistema: lo que se acumule debe verlo JitterBuffer, que sabe descartarlo.
    s.sendBufferSize = Pcm.CHUNK_BYTES * 8
    s.soTimeout = STREAM_TIMEOUT_MS
}

private const val STREAM_TIMEOUT_MS = 5_000

/** Lado anfitrión. Atiende una conexión a la vez: la nueva, ya autenticada, sustituye a la anterior. */
class StreamServer(private val secret: String, private val handler: Handler) {
    /** Se llama en hilos de red. */
    interface Handler {
        /** Búfer del que leer (LISTEN) o en el que escribir (SEND), o null para rechazar. */
        fun open(op: StreamOp): StreamLink?
        fun onClosed(link: StreamLink)
    }

    private val serverSocket = ServerSocket()
    private val sockets = ConcurrentHashMap.newKeySet<Socket>()
    private var current: Socket? = null
    @Volatile private var running = true
    val port: Int get() = serverSocket.localPort

    @Throws(IOException::class)
    fun start() {
        serverSocket.bind(InetSocketAddress(0))
        thread(name = "stream-accept", isDaemon = true) {
            while (running) {
                val s = try { serverSocket.accept() } catch (_: IOException) { break }
                sockets.add(s)
                if (!running) close(s)
                thread(name = "stream-serve", isDaemon = true) {
                    try { s.use(::serve) } catch (_: IOException) {} finally { sockets.remove(s) }
                }
            }
        }
    }

    fun stop() {
        running = false
        close(serverSocket)
        dropAll()
    }

    fun dropAll() = sockets.forEach(::close)

    private fun serve(s: Socket) {
        tune(s)
        val input = s.getInputStream().buffered()
        val out = s.getOutputStream()
        val req = Wire.readLine(input)
        if (!MessageDigest.isEqual(req.optString("secret").toByteArray(), secret.toByteArray())) return
        val op = StreamOp.entries.firstOrNull { it.name == req.optString("op") }
        synchronized(this) {
            current?.let(::close)
            current = s
        }
        val link = op?.let(handler::open) ?: return Wire.writeLine(out, JSONObject().put("ok", false))
        try {
            Wire.writeLine(out, JSONObject().put("ok", true))
            if (op == StreamOp.LISTEN) sendAudio(link.buffer, out) else receiveAudio(input, link.buffer)
        } finally {
            handler.onClosed(link)
        }
    }
}

/** Lado invitado: una conexión por instancia. */
class StreamClient(private val host: String, private val port: Int, private val secret: String) {
    private val socket = Socket()

    /** Bloquea hasta que termine la transmisión. [onOpen] se llama al aceptarla el anfitrión. */
    @Throws(IOException::class)
    fun run(link: StreamLink, onOpen: () -> Unit) = socket.use { s ->
        tune(s)
        s.connect(InetSocketAddress(host, port), STREAM_TIMEOUT_MS)
        val out = s.getOutputStream()
        Wire.writeLine(out, JSONObject().put("secret", secret).put("op", link.op.name))
        val input = s.getInputStream().buffered()
        if (!Wire.readLine(input).optBoolean("ok")) throw IOException("El anfitrión rechazó la transmisión")
        onOpen()
        if (link.op == StreamOp.LISTEN) receiveAudio(input, link.buffer) else sendAudio(link.buffer, out)
    }

    fun close() = close(socket)
}

private fun close(c: java.io.Closeable) {
    try { c.close() } catch (_: IOException) {}
}
