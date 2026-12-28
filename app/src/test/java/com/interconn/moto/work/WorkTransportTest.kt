package com.interconn.moto.work

import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

class WorkTransportTest {
    private val key = WorkKey.generate()
    private val image = ByteArray(300_000) { (it * 31).toByte() }
    private val local = InetAddress.getLoopbackAddress()
    private val offers = mutableListOf<ImageOffer>()

    private fun offer(data: ByteArray = image) = ImageOffer(key, data, port = 0).also { it.open(); offers += it }
    private fun connect(port: Int) = Socket(local, port)

    @After
    fun tearDown() = offers.forEach { it.close() }

    @Test
    fun deliversAndConfirms() {
        val offer = offer()
        var received: ByteArray? = null
        ImageReceiver.receive(connect(offer.boundPort), key) { received = it }
        assertArrayEquals(image, received)
        assertTrue(offer.await(5_000))
        awaitClosed(offer.boundPort)
    }

    /** En Linux el puerto sigue abierto un instante, hasta que despierta el hilo que acepta conexiones. */
    private fun awaitClosed(port: Int) {
        val limit = System.nanoTime() + 3_000_000_000
        while (System.nanoTime() < limit) {
            try {
                connect(port).close()
            } catch (_: IOException) {
                return
            }
            Thread.sleep(10)
        }
        throw AssertionError("El puerto $port sigue abierto")
    }

    @Test
    fun wrongKeyGetsNothingAndTheOfferStaysOpen() {
        val offer = offer()
        assertThrows(IOException::class.java) {
            ImageReceiver.receive(connect(offer.boundPort), WorkKey.generate()) { throw AssertionError("recibida") }
        }
        // Tras una prueba de clave falsa, la conexión se cierra sin enviar ni el tamaño.
        connect(offer.boundPort).use {
            val input = DataInputStream(it.getInputStream())
            input.readFully(ByteArray(21))
            it.getOutputStream().write(ByteArray(16 + 28))
            it.soTimeout = 3_000
            val next = try { input.read() } catch (e: java.net.SocketException) { -1 }
            assertEquals(-1, next)
        }
        ImageReceiver.receive(connect(offer.boundPort), key) {}
        assertTrue(offer.await(5_000))
    }

    @Test
    fun silentStrangersDoNotDelayTheRealPhone() {
        val offer = offer()
        val strangers = List(3) { connect(offer.boundPort) }
        val start = System.nanoTime()
        ImageReceiver.receive(connect(offer.boundPort), key) {}
        assertTrue(offer.await(5_000))
        assertTrue((System.nanoTime() - start) / 1_000_000 < 3_000)
        strangers.forEach { it.close() }
    }

    @Test
    fun notConfirmedIfItCannotBeStored() {
        val offer = offer()
        assertThrows(IOException::class.java) {
            ImageReceiver.receive(connect(offer.boundPort), key) { throw IOException("sin espacio") }
        }
        assertFalse(offer.await(300))
    }

    @Test
    fun nobodyComes() = assertFalse(offer().await(200))

    @Test
    fun recordedDeliveryCannotBeReplayed() {
        // Un intermediario graba lo que envía el teléfono de trabajo.
        val offer = offer()
        val recorded = ByteArrayOutputStream()
        ServerSocket(0, 1, local).use { proxy ->
            thread(isDaemon = true) {
                val bike = proxy.accept()
                val work = connect(offer.boundPort)
                thread(isDaemon = true) { runCatching { bike.getInputStream().copyTo(work.getOutputStream()) } }
                val buffer = ByteArray(8_192)
                runCatching {
                    while (true) {
                        val n = work.getInputStream().read(buffer)
                        if (n < 0) break
                        recorded.write(buffer, 0, n)
                        bike.getOutputStream().write(buffer, 0, n)
                    }
                }
            }
            ImageReceiver.receive(connect(proxy.localPort), key) {}
        }
        assertTrue(offer.await(5_000))
        assertTrue(recorded.size() > image.size)
        assertThrows(IOException::class.java) { receiveFrom { it.write(recorded.toByteArray()) } }
    }

    @Test
    fun rejectsOversizedAndTruncated() {
        fun hello(out: DataOutputStream) {
            out.writeInt(0x49434D57)
            out.writeByte(1)
            out.write(ByteArray(16))
        }
        for (size in listOf(Int.MAX_VALUE, MAX_IMAGE_BYTES + 29, 28, -1)) {
            val e = assertThrows(IOException::class.java) { receiveFrom { hello(it); it.writeInt(size) } }
            assertTrue(e.message.orEmpty().startsWith("Tamaño"))
        }
        assertThrows(IOException::class.java) {
            receiveFrom { hello(it); it.writeInt(50_000); it.write(ByteArray(1_000)) }
        }
        assertThrows(IllegalArgumentException::class.java) { ImageOffer(key, ByteArray(MAX_IMAGE_BYTES + 1), 0) }
    }

    /** Recibe de un teléfono de trabajo falso que envía [script] y deja de enviar. */
    private fun receiveFrom(script: (DataOutputStream) -> Unit) {
        ServerSocket(0, 1, local).use { server ->
            thread(isDaemon = true) {
                runCatching {
                    server.accept().use { s ->
                        DataOutputStream(s.getOutputStream()).also(script).flush()
                        s.shutdownOutput()
                        s.getInputStream().readBytes()
                    }
                }
            }
            ImageReceiver.receive(connect(server.localPort), key) { throw AssertionError("recibida") }
        }
    }
}
