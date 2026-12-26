package com.interconn.moto.music

import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.net.ServerSocket
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.random.Random

class FileTransferTest {
    @get:Rule val tmp = TemporaryFolder()

    private val id = UUID.randomUUID().toString()
    private val data = Random(1).nextBytes(300_000)
    private val source = FileSource(data.size.toLong()) { ByteArrayInputStream(data) }
    private lateinit var hostFiles: MusicFiles
    private lateinit var guestFiles: MusicFiles
    private var offered: FileSource? = source
    private var accept = true
    private val received = mutableMapOf<String, File>()
    private var sourceFailed = false
    private lateinit var server: MusicFileServer

    @Before
    fun start() {
        hostFiles = MusicFiles(tmp.newFolder("h"), { Long.MAX_VALUE })
        guestFiles = MusicFiles(tmp.newFolder("g"), { Long.MAX_VALUE })
        server = server(100L shl 20)
    }

    private fun server(rate: Long) = MusicFileServer("secreto", object : MusicFileServer.Handler {
        override fun source(id: String) = offered
        override fun destination(id: String, size: Long) = if (accept) hostFiles.partFile(id) else null
        override fun onReceived(id: String, part: File) { received[id] = hostFiles.commit(part) }
        override fun onSourceFailed(id: String) { sourceFailed = true }
        override fun onProgress(id: String, done: Long, total: Long) {}
        override fun onFinished(id: String) {}
    }, rate).also { it.start() }

    @After
    fun stop() = server.stop()

    private fun client(secret: String = "secreto") = MusicFileClient("127.0.0.1", server.port, secret, 100L shl 20)

    @Test
    fun copiesBothWays() {
        val part = guestFiles.partFile(id)
        var last = 0L
        client().get(id, source.size, part) { d, _ -> last = d }
        assertArrayEquals(data, guestFiles.commit(part).readBytes())
        assertEquals(source.size, last)

        client().put(id, source) { _, _ -> }
        assertArrayEquals(data, received.getValue(id).readBytes())
    }

    @Test
    fun wrongSecretGetsNothing() {
        val part = guestFiles.partFile(id)
        assertThrows(IOException::class.java) { client("otro").get(id, source.size, part) { _, _ -> } }
        assertThrows(IOException::class.java) { client("otro").put(id, source) { _, _ -> } }
        assertFalse(part.exists())
        assertTrue(received.isEmpty())
    }

    @Test
    fun cutHalfwayLeavesNoFileAndCanRetry() {
        server.stop()
        server = server(200_000) // unos 1,5 s: da tiempo a cortar
        val part = guestFiles.partFile(id)
        val started = CountDownLatch(1)
        thread { started.await(5, TimeUnit.SECONDS); server.dropAll() }
        assertThrows(IOException::class.java) { client().get(id, source.size, part) { _, _ -> started.countDown() } }
        assertFalse(part.exists())
        client().get(id, source.size, part) { _, _ -> }
        assertArrayEquals(data, part.readBytes())
    }

    @Test
    fun corruptCopyIsRejected() {
        ServerSocket(0).use { fake ->
            thread {
                fake.accept().use { s ->
                    s.getInputStream().bufferedReader().readLine()
                    s.getOutputStream().write((JSONObject().put("ok", true).put("size", 4).toString() + "\n").toByteArray())
                    s.getOutputStream().write(ByteArray(4 + 32))
                }
            }
            val part = guestFiles.partFile(id)
            assertThrows(IOException::class.java) {
                MusicFileClient("127.0.0.1", fake.localPort, "secreto").get(id, 4, part) { _, _ -> }
            }
            assertFalse(part.exists())
        }
    }

    @Test
    fun refusedOrUnreadable() {
        accept = false
        assertThrows(IOException::class.java) { client().put(id, source) { _, _ -> } }
        val broken = FileSource(10) { throw SecurityException("sin permiso") }
        accept = true
        assertThrows(SourceException::class.java) { client().put(id, broken) { _, _ -> } }
        offered = broken
        assertThrows(IOException::class.java) { client().get(id, 10, guestFiles.partFile(id)) { _, _ -> } }
        assertTrue(sourceFailed)
    }
}

class MusicFilesTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test
    fun roomLeavesAMargin() {
        val f = MusicFiles(tmp.root) { MusicFiles.MARGIN_BYTES + 100 }
        assertTrue(f.hasRoom(100))
        assertFalse(f.hasRoom(101))
    }

    @Test
    fun onlyOwnIdsBecomeFiles() {
        val f = MusicFiles(tmp.root)
        assertThrows(IllegalArgumentException::class.java) { f.partFile("../../databases/x") }
        assertThrows(IllegalArgumentException::class.java) { f.partFile("") }
    }

    @Test
    fun deleteAndClear() {
        val f = MusicFiles(tmp.root) { Long.MAX_VALUE }
        val a = UUID.randomUUID().toString()
        val b = UUID.randomUUID().toString()
        val done = f.commit(f.partFile(a).apply { writeText("a") })
        f.partFile(b).writeText("b")
        assertEquals("a", done.readText())
        f.delete(a)
        assertFalse(done.exists())
        f.clear()
        assertEquals(0, tmp.root.listFiles()!!.size)
    }
}
