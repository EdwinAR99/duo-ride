package com.interconn.moto.work

import com.interconn.moto.pairing.HostCredentials
import com.interconn.moto.pairing.PairingPayload
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Base64

class WorkKeyTest {
    private val key = WorkKey.generate()

    @Test
    fun qrRoundTrip() {
        assertEquals(key, WorkKey.fromQr(key.toQr()))
        assertNotEquals(key, WorkKey.generate())
    }

    @Test
    fun intercomAndWorkQrsAreNotInterchangeable() {
        assertNull(WorkKey.fromQr(HostCredentials.generate().toPayload("192.168.49.1").encode()))
        assertNull(PairingPayload.decode(key.toQr()))
    }

    @Test
    fun rejectsOtherTexts() {
        for (text in listOf("", "https://example.com", """{"foo":"bar"}""")) assertNull(WorkKey.fromQr(text))
    }

    @Test
    fun rejectsWrongKeySizeAndVersion() {
        fun mutate(name: String, value: Any) = JSONObject(key.toQr()).put(name, value).toString()
        for (size in listOf(0, 16, 31, 33)) {
            assertNull(WorkKey.fromQr(mutate("k", Base64.getUrlEncoder().encodeToString(ByteArray(size)))))
        }
        assertNull(WorkKey.fromQr(mutate("k", "no es base64")))
        assertNull(WorkKey.fromQr(mutate("v", 2)))
    }

    @Test
    fun textFormHidesTheKey() {
        assertFalse(WorkConfig(WorkRole.BIKE, key).toString().contains(key.encode()))
    }
}
