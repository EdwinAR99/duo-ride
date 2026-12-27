package com.interconn.moto.signaling

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

class SignalingMessageCodecTest {

    private val samples = listOf(
        SignalingMessage.Hello("secreto"),
        SignalingMessage.Welcome,
        SignalingMessage.Offer("v=0\r\no=- 1 2 IN IP4 127.0.0.1\r\nm=audio 9 UDP/TLS/RTP/SAVPF 111\r\n"),
        SignalingMessage.Answer("v=0\r\na=group:BUNDLE 0\r\n"),
        SignalingMessage.Candidate("0", 0, "candidate:1 1 udp 2122260223 192.168.49.1 50000 typ host"),
        SignalingMessage.Candidate(null, 1, "candidate:2 1 udp 1 10.0.0.1 1 typ host"),
        SignalingMessage.PeerState(muted = true, inCall = false, noHeadset = true),
        SignalingMessage.PeerState(muted = false, inCall = false, noHeadset = false, phoneBattery = 80, headsetBattery = 0),
        SignalingMessage.PeerState(muted = false, inCall = false, noHeadset = false, version = 10),
        SignalingMessage.Bye,
    )

    @Test
    fun roundTripsEveryMessage() {
        samples.forEach { assertEquals(it, SignalingMessage.decode(SignalingMessage.encode(it))) }
    }

    @Test
    fun encodesOneLinePerMessage() {
        // Los SDP llevan saltos de línea: deben quedar escapados para el protocolo por líneas.
        samples.forEach { assertFalse(SignalingMessage.encode(it).contains('\n')) }
    }

    @Test
    fun peerStateBatteriesAreOptional() {
        // Mensaje de la v1, sin baterías.
        val v1 = """{"t":"state","muted":true,"inCall":false,"noHeadset":false}"""
        assertEquals(SignalingMessage.PeerState(true, false, false), SignalingMessage.decode(v1))
        assertEquals(false, SignalingMessage.encode(SignalingMessage.PeerState(true, false, false)).contains("Bat"))
        // Valores fuera de rango: no disponible, sin perder el resto del estado.
        val bad = """{"t":"state","muted":true,"inCall":false,"noHeadset":false,"phoneBat":300,"headsetBat":-1}"""
        assertEquals(SignalingMessage.PeerState(true, false, false), SignalingMessage.decode(bad))
    }

    @Test
    fun ignoresGarbageAndUnknownTypes() {
        assertNull(SignalingMessage.decode("no es json"))
        assertNull(SignalingMessage.decode("""{"t":"desconocido"}"""))
        assertNull(SignalingMessage.decode("""{"t":"offer"}"""))
        assertNull(SignalingMessage.decode("""{"sin":"tipo"}"""))
    }
}

class SignalingChannelTest {

    private val secret = "secreto-de-sesion-123"
    private val serverEvents = LinkedBlockingQueue<String>()
    private val serverMessages = LinkedBlockingQueue<SignalingMessage>()
    private val connected = LinkedBlockingQueue<SignalingConnection>()

    private val server = SignalingServer(port = 0, secret = secret, listener = object : SignalingServer.Listener {
        override fun onPeerConnected(connection: SignalingConnection) {
            serverEvents.add("connected")
            connected.add(connection)
        }

        override fun onMessage(connection: SignalingConnection, message: SignalingMessage) {
            serverMessages.add(message)
        }

        override fun onPeerDisconnected(connection: SignalingConnection) {
            serverEvents.add("disconnected")
        }

        override fun onRejected(remote: String) {
            serverEvents.add("rejected")
        }
    }).also { it.start() }

    @After
    fun tearDown() = server.stop()

    private fun connect(withSecret: String) =
        SignalingClient.connect("127.0.0.1", server.boundPort, withSecret, connectTimeoutMs = 2_000)

    private class Collector : SignalingConnection.Listener {
        val messages = LinkedBlockingQueue<SignalingMessage>()
        val closed = CountDownLatch(1)
        override fun onMessage(connection: SignalingConnection, message: SignalingMessage) {
            messages.add(message)
        }
        override fun onClosed(connection: SignalingConnection) = closed.countDown()
    }

    @Test
    fun correctSecretConnectsAndExchangesMessagesBothWays() {
        val result = connect(secret)
        assertTrue(result is SignalingClient.Result.Connected)
        val client = (result as SignalingClient.Result.Connected).connection
        val collector = Collector()
        client.start(collector)
        assertEquals("connected", serverEvents.poll(2, TimeUnit.SECONDS))
        val hostSide = connected.poll(2, TimeUnit.SECONDS)!!

        assertTrue(client.send(SignalingMessage.Answer("sdp-del-invitado")))
        assertEquals(SignalingMessage.Answer("sdp-del-invitado"), serverMessages.poll(2, TimeUnit.SECONDS))

        assertTrue(hostSide.send(SignalingMessage.Offer("sdp-del-anfitrion")))
        assertEquals(SignalingMessage.Offer("sdp-del-anfitrion"), collector.messages.poll(2, TimeUnit.SECONDS))
        client.close()
    }

    /** Spec device-pairing, escenario "Tercer dispositivo". */
    @Test
    fun wrongSecretIsRejectedWithoutAffectingCurrentSession() {
        val good = connect(secret) as SignalingClient.Result.Connected
        good.connection.start(Collector())
        assertEquals("connected", serverEvents.poll(2, TimeUnit.SECONDS))

        assertEquals(SignalingClient.Result.Rejected, connect("secreto-equivocado"))
        assertEquals("rejected", serverEvents.poll(2, TimeUnit.SECONDS))

        // La sesión existente sigue funcionando.
        assertTrue(good.connection.send(SignalingMessage.Bye))
        assertEquals(SignalingMessage.Bye, serverMessages.poll(2, TimeUnit.SECONDS))
        assertNull("no hubo desconexión", serverEvents.poll(300, TimeUnit.MILLISECONDS))
        good.connection.close()
    }

    @Test
    fun reconnectingGuestReplacesPreviousConnectionSilently() {
        val first = connect(secret) as SignalingClient.Result.Connected
        val firstCollector = Collector()
        first.connection.start(firstCollector)
        assertEquals("connected", serverEvents.poll(2, TimeUnit.SECONDS))

        val second = connect(secret) as SignalingClient.Result.Connected
        second.connection.start(Collector())
        assertEquals("connected", serverEvents.poll(2, TimeUnit.SECONDS))
        // La conexión vieja se cierra desde el anfitrión, sin evento "disconnected" para él.
        assertTrue(firstCollector.closed.await(2, TimeUnit.SECONDS))
        assertNull(serverEvents.poll(300, TimeUnit.MILLISECONDS))
        second.connection.close()
    }

    @Test
    fun guestClosingIsReportedToHost() {
        val result = connect(secret) as SignalingClient.Result.Connected
        result.connection.start(Collector())
        assertEquals("connected", serverEvents.poll(2, TimeUnit.SECONDS))
        result.connection.close()
        assertEquals("disconnected", serverEvents.poll(2, TimeUnit.SECONDS))
    }

    @Test
    fun unreachableHostFails() {
        val port = server.boundPort
        server.stop()
        val result = SignalingClient.connect("127.0.0.1", port, secret, connectTimeoutMs = 1_000)
        assertTrue(result is SignalingClient.Result.Failed)
    }
}
