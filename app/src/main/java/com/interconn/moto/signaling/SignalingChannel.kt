package com.interconn.moto.signaling

import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.IOException
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

private const val HANDSHAKE_TIMEOUT_MS = 5_000

/**
 * Una conexión autenticada del canal de control. Los callbacks llegan en el
 * hilo lector de la conexión: quien los consuma debe pasarlos a su propio hilo.
 */
class SignalingConnection internal constructor(
    private val socket: Socket,
    private val reader: BufferedReader,
    private val writer: BufferedWriter,
) {
    interface Listener {
        fun onMessage(connection: SignalingConnection, message: SignalingMessage)
        fun onClosed(connection: SignalingConnection)
    }

    private val closed = AtomicBoolean(false)
    @Volatile private var silent = false
    private var listener: Listener? = null

    /** Arranca el hilo lector. El invitado lo llama cuando ya está listo para recibir mensajes. */
    fun start(listener: Listener) {
        this.listener = listener
        thread(name = "signaling-reader", isDaemon = true) {
            try {
                while (!closed.get()) {
                    val line = reader.readLine() ?: break
                    val msg = SignalingMessage.decode(line) ?: continue
                    listener.onMessage(this, msg)
                }
            } catch (_: IOException) {
                // socket cerrado o red caída
            } finally {
                closeInternal()
            }
        }
    }

    /** Envía un mensaje; devuelve false si la conexión ya no sirve. */
    fun send(message: SignalingMessage): Boolean = synchronized(writer) {
        if (closed.get()) return false
        try {
            writer.write(SignalingMessage.encode(message))
            writer.write("\n")
            writer.flush()
            true
        } catch (e: IOException) {
            closeInternal()
            false
        }
    }

    /** Cierra la conexión. Con [notify] = false no se avisa a onClosed (cierre intencionado). */
    fun close(notify: Boolean = false) {
        if (!notify) silent = true
        closeInternal()
    }

    val isOpen: Boolean get() = !closed.get()

    private fun closeInternal() {
        if (!closed.compareAndSet(false, true)) return
        try {
            socket.close()
        } catch (_: IOException) {
        }
        if (!silent) listener?.onClosed(this)
    }
}

/**
 * Lado anfitrión: escucha en [port] y acepta una única conexión autenticada.
 * Si el invitado se reconecta, la nueva conexión sustituye a la anterior.
 * Cualquier conexión sin el secreto vigente se cierra sin afectar a la actual.
 */
class SignalingServer(
    private val port: Int,
    private val secret: String,
    private val listener: Listener,
) {
    interface Listener {
        fun onPeerConnected(connection: SignalingConnection)
        fun onMessage(connection: SignalingConnection, message: SignalingMessage)
        fun onPeerDisconnected(connection: SignalingConnection)
        fun onRejected(remote: String) {}
    }

    private var serverSocket: ServerSocket? = null
    private val running = AtomicBoolean(false)
    @Volatile var current: SignalingConnection? = null
        private set

    /** Puerto realmente usado (útil con port = 0 en tests). */
    val boundPort: Int get() = serverSocket?.localPort ?: port

    @Throws(IOException::class)
    fun start() {
        if (!running.compareAndSet(false, true)) return
        val ss = ServerSocket()
        ss.reuseAddress = true
        ss.bind(InetSocketAddress(port))
        serverSocket = ss
        thread(name = "signaling-accept", isDaemon = true) {
            while (running.get()) {
                val socket = try {
                    ss.accept()
                } catch (e: IOException) {
                    break
                }
                thread(name = "signaling-handshake", isDaemon = true) { handshake(socket) }
            }
        }
    }

    private fun handshake(socket: Socket) {
        try {
            socket.soTimeout = HANDSHAKE_TIMEOUT_MS
            socket.keepAlive = true
            socket.tcpNoDelay = true
            val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
            val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))
            val hello = reader.readLine()?.let { SignalingMessage.decode(it) } as? SignalingMessage.Hello
            if (hello == null || !secretsMatch(hello.secret, secret)) {
                listener.onRejected(socket.inetAddress?.hostAddress ?: "?")
                socket.close()
                return
            }
            socket.soTimeout = 0
            val conn = SignalingConnection(socket, reader, writer)
            conn.send(SignalingMessage.Welcome)
            val previous = current
            current = conn
            previous?.close(notify = false)
            // Avisar antes de arrancar el lector para que onPeerConnected llegue antes que cualquier mensaje.
            listener.onPeerConnected(conn)
            conn.start(object : SignalingConnection.Listener {
                override fun onMessage(connection: SignalingConnection, message: SignalingMessage) =
                    listener.onMessage(connection, message)

                override fun onClosed(connection: SignalingConnection) {
                    if (current === connection) current = null
                    listener.onPeerDisconnected(connection)
                }
            })
        } catch (e: IOException) {
            try {
                socket.close()
            } catch (_: IOException) {
            }
        }
    }

    /** Cierra la conexión actual sin parar la escucha (el invitado podrá reconectarse). */
    fun dropCurrent() {
        current?.close(notify = false)
        current = null
    }

    fun stop() {
        running.set(false)
        try {
            serverSocket?.close()
        } catch (_: IOException) {
        }
        serverSocket = null
        dropCurrent()
    }

    companion object {
        internal fun secretsMatch(a: String, b: String): Boolean =
            MessageDigest.isEqual(a.toByteArray(Charsets.UTF_8), b.toByteArray(Charsets.UTF_8))
    }
}

/** Lado invitado: conexión bloqueante; llamar desde un hilo de fondo. */
object SignalingClient {
    sealed interface Result {
        data class Connected(val connection: SignalingConnection) : Result
        /** El anfitrión cerró la conexión al recibir el secreto: QR caducado o de otra sesión. */
        data object Rejected : Result
        data class Failed(val error: IOException) : Result
    }

    /** Si devuelve Connected, el llamador debe invocar [SignalingConnection.start] para recibir mensajes. */
    fun connect(
        host: String,
        port: Int,
        secret: String,
        connectTimeoutMs: Int = 5_000,
    ): Result {
        val socket = Socket()
        return try {
            socket.connect(InetSocketAddress(host, port), connectTimeoutMs)
            socket.soTimeout = HANDSHAKE_TIMEOUT_MS
            socket.keepAlive = true
            socket.tcpNoDelay = true
            val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
            val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))
            writer.write(SignalingMessage.encode(SignalingMessage.Hello(secret)))
            writer.write("\n")
            writer.flush()
            val reply = try {
                reader.readLine()
            } catch (e: SocketTimeoutException) {
                socket.close()
                return Result.Failed(e)
            } catch (e: IOException) {
                // un reset al leer la respuesta equivale a un cierre del anfitrión
                null
            }
            if (reply == null || SignalingMessage.decode(reply) != SignalingMessage.Welcome) {
                socket.close()
                return Result.Rejected
            }
            socket.soTimeout = 0
            Result.Connected(SignalingConnection(socket, reader, writer))
        } catch (e: IOException) {
            try {
                socket.close()
            } catch (_: IOException) {
            }
            Result.Failed(e)
        }
    }
}
