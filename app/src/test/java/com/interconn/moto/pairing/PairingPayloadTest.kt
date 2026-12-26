package com.interconn.moto.pairing

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PairingPayloadTest {

    private val valid = PairingPayload(
        ssid = "DIRECT-ic-MotoAB12",
        passphrase = "abcDEF234567",
        hostIp = "192.168.49.1",
        port = 47321,
        sessionSecret = "s3cr3t-s3cr3t-s3cr3t",
    )

    @Test
    fun roundTrip() {
        assertEquals(valid, PairingPayload.decode(valid.encode()))
    }

    @Test
    fun generatedCredentialsProduceValidPayload() {
        val creds = HostCredentials.generate()
        val decoded = PairingPayload.decode(creds.toPayload("192.168.49.1").encode())
        assertEquals(creds.ssid, decoded?.ssid)
        assertEquals(creds.passphrase, decoded?.passphrase)
        assertEquals(creds.sessionSecret, decoded?.sessionSecret)
        assertEquals(PairingPayload.DEFAULT_PORT, decoded?.port)
    }

    @Test
    fun eachSessionGetsANewSecret() {
        assertNotEquals(HostCredentials.generate().sessionSecret, HostCredentials.generate().sessionSecret)
    }

    @Test
    fun generatedNetworkNameFollowsWifiDirectRules() {
        val ssid = HostCredentials.generate().ssid
        assertTrue(ssid.startsWith("DIRECT-"))
        assertTrue(ssid.length <= 32)
    }

    @Test
    fun rejectsTextFromOtherApps() {
        assertNull(PairingPayload.decode("https://example.com"))
        assertNull(PairingPayload.decode("WIFI:S:casa;T:WPA;P:clave123;;"))
        assertNull(PairingPayload.decode(""))
        assertNull(PairingPayload.decode("""{"foo":"bar"}"""))
    }

    @Test
    fun rejectsUnknownVersion() {
        val json = JSONObject(valid.encode()).put("v", 99).toString()
        assertNull(PairingPayload.decode(json))
    }

    @Test
    fun rejectsInvalidFields() {
        fun mutate(key: String, value: Any) = JSONObject(valid.encode()).put(key, value).toString()
        assertNull("ssid sin prefijo DIRECT-", PairingPayload.decode(mutate("s", "MiCasa")))
        assertNull("clave corta", PairingPayload.decode(mutate("p", "1234567")))
        assertNull("IP no válida", PairingPayload.decode(mutate("ip", "999.1.1.1")))
        assertNull("IP no numérica", PairingPayload.decode(mutate("ip", "anfitrion.local")))
        assertNull("puerto fuera de rango", PairingPayload.decode(mutate("port", 80)))
        assertNull("secreto corto", PairingPayload.decode(mutate("k", "corto")))
    }

    @Test
    fun rejectsMissingFields() {
        val json = JSONObject(valid.encode()).apply { remove("k") }.toString()
        assertNull(PairingPayload.decode(json))
    }
}
