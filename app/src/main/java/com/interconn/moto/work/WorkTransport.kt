package com.interconn.moto.work

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.concurrent.thread

/*
 * Una conexión por captura (change modo-trabajo, D4). T = trabajo, M = moto:
 *   T -> M  marca, versión y número aleatorio de T
 *   M -> T  número aleatorio de M y prueba de que tiene la clave
 *   T -> M  tamaño e imagen cifrada
 *   M -> T  confirmación cifrada
 * Todo lo cifrado queda ligado a los dos números, así que no se puede repetir otro día.
 */

const val WORK_PORT = 47322
const val MAX_IMAGE_BYTES = 10 * 1024 * 1024

private const val MAGIC = 0x49434D57 // "ICMW"
private const val PROTOCOL = 1
private const val NONCE_BYTES = 16
private const val IV_BYTES = 12
private const val TAG_BYTES = 16
private const val READ_TIMEOUT_MS = 5_000
private const val MAX_CONNECTIONS = 8

private val random = SecureRandom()
private fun randomBytes(size: Int) = ByteArray(size).also(random::nextBytes)

/** Cifra y descifra los mensajes de una conexión. [Step] impide usar un mensaje en lugar de otro. */
private class Sealer(key: WorkKey, private val workNonce: ByteArray, private val bikeNonce: ByteArray) {
    enum class Step { HELLO, IMAGE, ACK }

    private val spec = SecretKeySpec(key.bytes, "AES")

    fun seal(step: Step, data: ByteArray): ByteArray {
        val iv = randomBytes(IV_BYTES)
        return iv + cipher(Cipher.ENCRYPT_MODE, iv, step).doFinal(data)
    }

    @Throws(IOException::class)
    fun open(step: Step, sealed: ByteArray): ByteArray = try {
        cipher(Cipher.DECRYPT_MODE, sealed.copyOf(IV_BYTES), step)
            .doFinal(sealed, IV_BYTES, sealed.size - IV_BYTES)
    } catch (e: GeneralSecurityException) {
        throw IOException("Mensaje no auténtico", e)
    }

    private fun cipher(mode: Int, iv: ByteArray, step: Step) = Cipher.getInstance("AES/GCM/NoPadding").apply {
        init(mode, spec, GCMParameterSpec(TAG_BYTES * 8, iv))
        updateAAD(byteArrayOf(PROTOCOL.toByte(), step.ordinal.toByte()) + workNonce + bikeNonce)
    }
}

private const val EMPTY_SEALED = IV_BYTES + TAG_BYTES
private val EMPTY = ByteArray(0)

private fun DataInputStream.readBytes(size: Int) = ByteArray(size).also(::readFully)

/** Teléfono de trabajo: ofrece una imagen hasta que el de la moto confirme que la tiene. */
class ImageOffer(private val key: WorkKey, private val image: ByteArray, private val port: Int = WORK_PORT) {
    init {
        require(image.size in 1..MAX_IMAGE_BYTES) { "Tamaño no válido: ${image.size}" }
    }

    private val serverSocket = ServerSocket()
    private val sockets = ConcurrentHashMap.newKeySet<Socket>()
    private val done = CountDownLatch(1)
    @Volatile private var delivered = false

    val boundPort: Int get() = serverSocket.localPort

    /** Abre el puerto. */
    @Throws(IOException::class)
    fun open() {
        serverSocket.reuseAddress = true
        serverSocket.bind(InetSocketAddress(port))
        thread(name = "work-accept", isDaemon = true) {
            while (true) {
                val socket = try {
                    serverSocket.accept()
                } catch (e: IOException) {
                    break
                }
                // Cada conexión va aparte: una ajena no retrasa a la legítima.
                if (sockets.size >= MAX_CONNECTIONS) {
                    socket.close()
                    continue
                }
                sockets += socket
                thread(name = "work-send", isDaemon = true) { serve(socket) }
            }
        }
    }

    /** Espera la confirmación y cierra el puerto. Falso si pasa el tiempo o se llama a [close]. */
    fun await(timeoutMs: Long): Boolean {
        try {
            done.await(timeoutMs, TimeUnit.MILLISECONDS)
        } finally {
            close()
        }
        return delivered
    }

    fun close() {
        done.countDown()
        serverSocket.close()
        sockets.forEach { it.close() }
    }

    private fun serve(socket: Socket) {
        try {
            socket.use {
                it.soTimeout = READ_TIMEOUT_MS
                it.tcpNoDelay = true
                val input = DataInputStream(it.getInputStream().buffered())
                val output = DataOutputStream(it.getOutputStream().buffered())
                val workNonce = randomBytes(NONCE_BYTES)
                output.writeInt(MAGIC)
                output.writeByte(PROTOCOL)
                output.write(workNonce)
                output.flush()

                val sealer = Sealer(key, workNonce, input.readBytes(NONCE_BYTES))
                sealer.open(Sealer.Step.HELLO, input.readBytes(EMPTY_SEALED))

                val sealed = sealer.seal(Sealer.Step.IMAGE, image)
                output.writeInt(sealed.size)
                output.write(sealed)
                output.flush()

                sealer.open(Sealer.Step.ACK, input.readBytes(EMPTY_SEALED))
                delivered = true
                done.countDown()
            }
        } catch (_: IOException) {
            // Conexión ajena o cortada: la oferta sigue abierta.
        } finally {
            sockets -= socket
        }
    }
}

/** Teléfono de la moto. */
object ImageReceiver {
    /**
     * Recibe una imagen por un [socket] ya conectado y lo cierra. [store] la guarda;
     * si falla no se confirma, y el otro teléfono la sigue ofreciendo.
     */
    @Throws(IOException::class)
    fun receive(socket: Socket, key: WorkKey, store: (ByteArray) -> Unit) = socket.use {
        it.soTimeout = READ_TIMEOUT_MS
        it.tcpNoDelay = true
        val input = DataInputStream(it.getInputStream().buffered())
        val output = DataOutputStream(it.getOutputStream().buffered())
        if (input.readInt() != MAGIC || input.readUnsignedByte() != PROTOCOL) throw IOException("Protocolo desconocido")
        val workNonce = input.readBytes(NONCE_BYTES)
        val bikeNonce = randomBytes(NONCE_BYTES)
        val sealer = Sealer(key, workNonce, bikeNonce)
        output.write(bikeNonce)
        output.write(sealer.seal(Sealer.Step.HELLO, EMPTY))
        output.flush()

        val size = input.readInt()
        // Antes de reservar memoria: el tamaño aún no está autenticado.
        if (size !in EMPTY_SEALED + 1..EMPTY_SEALED + MAX_IMAGE_BYTES) throw IOException("Tamaño no válido: $size")
        store(sealer.open(Sealer.Step.IMAGE, input.readBytes(size)))

        output.write(sealer.seal(Sealer.Step.ACK, EMPTY))
        output.flush()
    }
}
