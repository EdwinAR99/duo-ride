package com.interconn.moto.link

import com.interconn.moto.pairing.HostCredentials
import com.interconn.moto.pairing.PairingPayload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Implementación falsa de [LocalLink] que sigue el contrato documentado en la interfaz.
 * Sirve de referencia ejecutable para cualquier implementación (Wi-Fi Direct, LocalOnlyHotspot).
 */
class FakeLocalLink : LocalLink {
    override var listener: LocalLink.Listener? = null
    private var target: Any? = null
    private var up = false
    var creations = 0
        private set

    override fun startHost(credentials: HostCredentials) = bringUp(credentials)
    override fun join(payload: PairingPayload) = bringUp(payload)

    private fun bringUp(newTarget: Any) {
        if (target == newTarget && up) {
            listener?.onLinkUp(INFO) // idempotente: re-emite sin recrear
            return
        }
        target = newTarget
        up = false
        creations++
    }

    /** Simula que el grupo terminó de formarse. */
    fun completeFormation() {
        if (target == null) return
        up = true
        listener?.onLinkUp(INFO)
    }

    /** Simula una caída del enlace. */
    fun drop() {
        if (!up) return
        up = false
        listener?.onLinkLost("caída simulada")
    }

    fun fail(fatal: Boolean) {
        if (target == null) return
        listener?.onLinkError("fallo simulado", fatal)
    }

    override fun stop() {
        target = null
        up = false
    }

    companion object {
        val INFO = LinkInfo("192.168.49.1", 5180)
    }
}

class LocalLinkContractTest {

    private val events = mutableListOf<String>()
    private val link = FakeLocalLink().apply {
        listener = object : LocalLink.Listener {
            override fun onLinkUp(info: LinkInfo) { events += "up:${info.hostAddress}" }
            override fun onLinkLost(reason: String) { events += "lost" }
            override fun onLinkError(reason: String, fatal: Boolean) { events += "error:$fatal" }
        }
    }
    private val creds = HostCredentials("DIRECT-ic-MotoAAAA", "clave-12345", "secreto-secreto-1234")

    @Test
    fun startEmitsUpOnceFormed() {
        link.startHost(creds)
        assertTrue(events.isEmpty())
        link.completeFormation()
        assertEquals(listOf("up:192.168.49.1"), events)
    }

    @Test
    fun repeatedStartWhileUpReEmitsWithoutRecreating() {
        link.startHost(creds)
        link.completeFormation()
        link.startHost(creds)
        assertEquals(listOf("up:192.168.49.1", "up:192.168.49.1"), events)
        assertEquals(1, link.creations)
    }

    @Test
    fun startWithDifferentDataRecreates() {
        link.startHost(creds)
        link.completeFormation()
        link.startHost(creds.copy(sessionSecret = "otro-secreto-123456"))
        assertEquals(2, link.creations)
    }

    @Test
    fun lostOnlyAfterUp() {
        link.startHost(creds)
        link.drop()
        assertTrue(events.isEmpty())
        link.completeFormation()
        link.drop()
        assertEquals(listOf("up:192.168.49.1", "lost"), events)
    }

    @Test
    fun noEventsAfterStop() {
        link.startHost(creds)
        link.completeFormation()
        link.stop()
        events.clear()
        link.drop()
        link.completeFormation()
        link.fail(fatal = false)
        assertTrue(events.isEmpty())
    }

    @Test
    fun errorsCarryFatality() {
        link.startHost(creds)
        link.fail(fatal = false)
        link.fail(fatal = true)
        assertEquals(listOf("error:false", "error:true"), events)
    }

    @Test
    fun bandIsDerivedFromFrequency() {
        assertEquals(true, LinkInfo("x", 5180).is5GHz)
        assertEquals(false, LinkInfo("x", 2437).is5GHz)
        assertEquals(null, LinkInfo("x", null).is5GHz)
    }
}
