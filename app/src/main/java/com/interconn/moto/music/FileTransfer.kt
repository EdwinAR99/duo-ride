package com.interconn.moto.music

import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread

/** Contenido que se puede enviar. */
class FileSource(val size: Long, val open: () -> InputStream)

/** El archivo de origen no se puede leer: reintentar no sirve. */
class SourceException(cause: Throwable?) : IOException("No se puede leer el archivo", cause)

/**
 * Copia de archivos por una conexión aparte de la señalización (design.md, D2).
 * El invitado abre una conexión por archivo: petición JSON con el secreto, respuesta JSON y,
 * en el sentido que toque, el contenido seguido de su SHA-256.
 */
internal object Wire {
    const val TIMEOUT_MS = 10_000
    const val CHUNK = 32 * 1024
    private const val MAX_LINE = 4096
    private const val HASH_BYTES = 32

    fun writeLine(out: OutputStream, o: JSONObject) {
        out.write((o.toString() + "\n").toByteArray())
        out.flush()
    }

    /** Byte a byte: un lector con búfer se comería el principio del contenido. */
    fun readLine(input: InputStream): JSONObject {
        val b = ByteArrayOutputStream()
        while (true) {
            val c = input.read()
            if (c < 0) throw IOException("Conexión cerrada")
            if (c == '\n'.code) break
            if (b.size() >= MAX_LINE) throw IOException("Línea demasiado larga")
            b.write(c)
        }
        try {
            return JSONObject(b.toString("UTF-8"))
        } catch (e: JSONException) {
            throw IOException("Mensaje no válido", e)
        }
    }

    fun send(source: FileSource, out: OutputStream, bytesPerSecond: Long, onProgress: (Long, Long) -> Unit) {
        val hash = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(CHUNK)
        val start = System.nanoTime()
        var sent = 0L
        val input = try { source.open() } catch (e: Exception) { throw SourceException(e) }
        input.use {
            while (sent < source.size) {
                val n = try {
                    it.read(buffer, 0, minOf(CHUNK.toLong(), source.size - sent).toInt())
                } catch (e: IOException) {
                    throw SourceException(e)
                }
                if (n < 0) throw SourceException(null)
                out.write(buffer, 0, n)
                hash.update(buffer, 0, n)
                sent += n
                onProgress(sent, source.size)
                // Límite de velocidad: deja sitio a la voz en el enlace.
                val aheadMs = sent * 1000 / bytesPerSecond - (System.nanoTime() - start) / 1_000_000
                if (aheadMs > 5) Thread.sleep(aheadMs)
            }
        }
        out.write(hash.digest())
        out.flush()
    }

    fun receive(input: InputStream, size: Long, to: File, onProgress: (Long, Long) -> Unit) {
        val hash = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(CHUNK)
        try {
            var got = 0L
            to.outputStream().use { out ->
                while (got < size) {
                    val n = input.read(buffer, 0, minOf(CHUNK.toLong(), size - got).toInt())
                    if (n < 0) throw IOException("Copia cortada")
                    out.write(buffer, 0, n)
                    hash.update(buffer, 0, n)
                    got += n
                    onProgress(got, size)
                }
            }
            val expected = ByteArray(HASH_BYTES).also { DataInputStream(input).readFully(it) }
            if (!MessageDigest.isEqual(expected, hash.digest())) throw IOException("La copia no coincide")
        } catch (e: IOException) {
            to.delete()
            throw e
        }
    }
}

/** Lado anfitrión. Los métodos de [Handler] llegan en hilos de red. */
class MusicFileServer(
    private val secret: String,
    private val handler: Handler,
    private val bytesPerSecond: Long = DEFAULT_RATE,
) {
    interface Handler {
        fun source(id: String): FileSource?
        /** Dónde guardar un archivo que ofrece el invitado, o null para rechazarlo. */
        fun destination(id: String, size: Long): File?
        fun onReceived(id: String, part: File)
        fun onSourceFailed(id: String)
        fun onProgress(id: String, done: Long, total: Long)
        /** La copia de [id] acabó, bien o mal. */
        fun onFinished(id: String)
    }

    private val serverSocket = ServerSocket()
    private val open = ConcurrentHashMap.newKeySet<Socket>()
    @Volatile private var running = true
    val port: Int get() = serverSocket.localPort

    @Throws(IOException::class)
    fun start() {
        serverSocket.bind(InetSocketAddress(0))
        thread(name = "music-accept", isDaemon = true) {
            while (running) {
                val s = try { serverSocket.accept() } catch (_: IOException) { break }
                open.add(s)
                if (!running) s.close()
                thread(name = "music-serve", isDaemon = true) {
                    try { s.use(::serve) } catch (_: IOException) {} finally { open.remove(s) }
                }
            }
        }
    }

    fun stop() {
        running = false
        serverSocket.close()
        dropAll()
    }

    /** Corta las copias en curso (p. ej. al caer el enlace); el invitado las reintentará. */
    fun dropAll() = open.forEach { try { it.close() } catch (_: IOException) {} }

    private fun serve(s: Socket) {
        s.soTimeout = Wire.TIMEOUT_MS
        val input = s.getInputStream().buffered()
        val out = s.getOutputStream()
        val req = Wire.readLine(input)
        if (!MessageDigest.isEqual(req.optString("secret").toByteArray(), secret.toByteArray())) return
        val id = req.optString("id")
        if (!MusicFiles.isValidId(id)) return
        val no = JSONObject().put("ok", false)
        when (req.optString("op")) {
            "get" -> {
                val source = handler.source(id) ?: return Wire.writeLine(out, no)
                Wire.writeLine(out, JSONObject().put("ok", true).put("size", source.size))
                try {
                    Wire.send(source, out, bytesPerSecond) { d, t -> handler.onProgress(id, d, t) }
                } catch (e: SourceException) {
                    handler.onSourceFailed(id)
                } finally {
                    handler.onFinished(id)
                }
            }
            "put" -> {
                val size = req.optLong("size", -1)
                val part = handler.destination(id, size) ?: return Wire.writeLine(out, no)
                Wire.writeLine(out, JSONObject().put("ok", true))
                try {
                    Wire.receive(input, size, part) { d, t -> handler.onProgress(id, d, t) }
                    handler.onReceived(id, part)
                    Wire.writeLine(out, JSONObject().put("ok", true))
                } finally {
                    handler.onFinished(id)
                }
            }
        }
    }

    companion object {
        /** 3 MB/s: una canción de 8 MB tarda unos 3 s y la voz (24 kbps) no lo nota. */
        const val DEFAULT_RATE = 3L * 1024 * 1024
    }
}

/** Lado invitado: una copia por llamada, bloqueante. */
class MusicFileClient(
    private val host: String,
    private val port: Int,
    private val secret: String,
    private val bytesPerSecond: Long = MusicFileServer.DEFAULT_RATE,
) {
    @Volatile private var socket: Socket? = null
    @Volatile private var cancelled = false

    /** Copia al invitado un archivo del anfitrión. [size] es el tamaño anunciado en la lista. */
    @Throws(IOException::class)
    fun get(id: String, size: Long, to: File, onProgress: (Long, Long) -> Unit) = request("get", id, size) { s, input, answer ->
        if (answer.optLong("size", -1) != size) throw IOException("Tamaño inesperado")
        Wire.receive(input, size, to, onProgress)
    }

    @Throws(IOException::class)
    fun put(id: String, source: FileSource, onProgress: (Long, Long) -> Unit) = request("put", id, source.size) { s, input, _ ->
        Wire.send(source, s.getOutputStream(), bytesPerSecond, onProgress)
        if (!Wire.readLine(input).optBoolean("ok")) throw IOException("El anfitrión no guardó el archivo")
    }

    fun cancel() {
        cancelled = true
        try { socket?.close() } catch (_: IOException) {}
    }

    private fun request(op: String, id: String, size: Long, body: (Socket, InputStream, JSONObject) -> Unit) {
        Socket().use { s ->
            socket = s
            if (cancelled) throw IOException("Cancelado")
            s.connect(InetSocketAddress(host, port), Wire.TIMEOUT_MS)
            s.soTimeout = Wire.TIMEOUT_MS
            Wire.writeLine(
                s.getOutputStream(),
                JSONObject().put("secret", secret).put("op", op).put("id", id).put("size", size),
            )
            val input = s.getInputStream().buffered()
            val answer = Wire.readLine(input)
            if (!answer.optBoolean("ok")) throw IOException("El anfitrión rechazó la copia")
            body(s, input, answer)
        }
    }
}
