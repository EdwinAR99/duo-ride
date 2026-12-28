package com.interconn.moto.stream

import com.interconn.moto.R
import com.interconn.moto.signaling.SignalingMessage
import com.interconn.moto.ui.MusicCard
import com.interconn.moto.ui.StreamCard
import com.interconn.moto.ui.uiText
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamTest {
    private fun chunk(n: Int) = ByteArray(Pcm.CHUNK_BYTES) { n.toByte() }
    private fun JitterBuffer.next() = take(0)?.first()?.toInt()

    // ---- búfer

    @Test
    fun `espera a tener suficiente y vuelve a esperar al vaciarse`() {
        val b = JitterBuffer(start = 3, max = 10)
        b.put(chunk(1)); b.put(chunk(2))
        assertNull(b.next())
        b.put(chunk(3))
        assertEquals(listOf(1, 2, 3, null), List(4) { b.next() })
        b.put(chunk(4))
        assertNull(b.next())
    }

    @Test
    fun `con exceso descarta lo antiguo y sigue en directo`() {
        val b = JitterBuffer(start = 2, max = 5)
        (1..6).forEach { b.put(chunk(it)) }
        assertEquals(4, b.dropped)
        assertEquals(listOf(5, 6, null), List(3) { b.next() })
    }

    @Test
    fun `cerrar despierta a quien espera`() {
        val b = JitterBuffer(start = 1, max = 5)
        val done = CountDownLatch(1)
        thread { assertNull(b.take(60_000)); done.countDown() }
        b.close()
        assertTrue(done.await(5, TimeUnit.SECONDS))
        b.put(chunk(1))
        assertNull(b.next())
    }

    // ---- red

    private val hostBuffer = JitterBuffer(start = 1, max = 50)
    @Volatile private var allowed: StreamOp? = StreamOp.LISTEN
    private val closed = CountDownLatch(1)
    private val server = StreamServer("secreto", object : StreamServer.Handler {
        override fun open(op: StreamOp) = if (op == allowed) StreamLink(op, hostBuffer) else null
        override fun onClosed(link: StreamLink) = closed.countDown()
    }).also { it.start() }

    @After
    fun tearDown() {
        hostBuffer.close()
        server.stop()
    }

    private fun client(secret: String = "secreto") = StreamClient("127.0.0.1", server.port, secret)

    private fun background(c: StreamClient, link: StreamLink) = thread(isDaemon = true) {
        try { c.run(link) {} } catch (_: IOException) {}
    }

    @Test
    fun `el invitado escucha al anfitrion y puede reconectar`() {
        repeat(2) { round ->
            val local = JitterBuffer(start = 1, max = 50)
            val c = client()
            val t = background(c, StreamLink(StreamOp.LISTEN, local))
            // Una conexión anterior a punto de morir puede llevarse algún bloque: seguir enviando.
            var got: ByteArray? = null
            for (i in 1..50) {
                hostBuffer.put(chunk(7 + round))
                got = local.take(100)
                if (got != null && got[0].toInt() == 7 + round) break
            }
            assertArrayEquals(chunk(7 + round), got)
            c.close()
            t.join(5_000)
            assertFalse(t.isAlive)
        }
    }

    @Test
    fun `el invitado envia al anfitrion`() {
        allowed = StreamOp.SEND
        val local = JitterBuffer(start = 1, max = 50)
        local.put(chunk(9))
        val c = client()
        background(c, StreamLink(StreamOp.SEND, local))
        assertArrayEquals(chunk(9), hostBuffer.take(5_000))
        local.close()
        assertTrue(closed.await(5, TimeUnit.SECONDS))
    }

    @Test
    fun `sin el secreto o sin transmision se rechaza`() {
        val link = StreamLink(StreamOp.LISTEN, JitterBuffer(1, 5))
        var opened = false
        assertThrows(IOException::class.java) { client("otro").run(link) { opened = true } }
        allowed = null
        assertThrows(IOException::class.java) { client().run(link) { opened = true } }
        assertFalse(opened)
    }

    @Test
    fun `un intruso no corta la transmision en curso`() {
        val local = JitterBuffer(start = 1, max = 50)
        background(client(), StreamLink(StreamOp.LISTEN, local))
        hostBuffer.put(chunk(1))
        assertNotNull(local.take(5_000))
        assertThrows(IOException::class.java) { client("otro").run(StreamLink(StreamOp.LISTEN, JitterBuffer(1, 5))) {} }
        hostBuffer.put(chunk(2))
        assertArrayEquals(chunk(2), local.take(5_000))
    }

    // ---- mensajes y pantalla

    @Test
    fun `mensajes de ida y vuelta y version anterior`() {
        for (m in listOf(
            SignalingMessage.StreamPort(4567), SignalingMessage.StreamState(true, playing = true), SignalingMessage.StreamState(false),
            SignalingMessage.StreamControl(StreamCommand.NEXT),
            SignalingMessage.PeerState(muted = false, inCall = false, noHeadset = false, music = true, stream = true),
        )) assertEquals(m, SignalingMessage.decode(SignalingMessage.encode(m)))
        assertNull(SignalingMessage.decode("""{"t":"sport","port":0}"""))
        assertNull(SignalingMessage.decode("""{"t":"sctl","cmd":"OTRA"}"""))
        assertEquals(SignalingMessage.StreamState(true), SignalingMessage.decode("""{"t":"sstate","on":true}"""))
        val old = SignalingMessage.decode("""{"t":"state","muted":false,"inCall":false,"noHeadset":false,"music":true}""")
        assertFalse((old as SignalingMessage.PeerState).stream)
    }

    @Test
    fun `la tarjeta refleja cada situacion`() {
        val base = StreamUi(peerSupports = true)
        assertTrue(StreamCard.from(base, true).enabled)
        assertFalse(StreamCard.from(base, false).enabled)
        assertFalse(StreamCard.from(StreamUi(peerSupports = null), true).enabled)

        val old = StreamCard.from(StreamUi(peerSupports = false), true)
        assertFalse(old.enabled)
        assertEquals(uiText(R.string.stream_peer_must_update), old.status)

        val receiving = StreamCard.from(base.copy(receiving = true, linked = true, playing = true), true)
        assertFalse(receiving.enabled)
        assertEquals(uiText(R.string.stream_live), receiving.status)

        val silent = StreamCard.from(base.copy(sending = true, linked = true, silent = true), true)
        assertTrue(silent.sending && silent.enabled)
        assertEquals(uiText(R.string.stream_silent), silent.status)
        // Los controles sirven en los dos teléfonos mientras se transmite.
        val live = MusicCard.live(base.copy(receiving = true, linked = true, playing = true), true)
        assertTrue(live.canControl && live.playing)
        val paused = MusicCard.live(base.copy(sending = true, linked = true), true)
        assertTrue(paused.canControl && !paused.playing)
        assertEquals(uiText(R.string.stream_paused), paused.subtitle)
        // Con el enlace caído se puede detener igualmente.
        assertTrue(StreamCard.from(base.copy(sending = true), false).enabled)
    }
}
