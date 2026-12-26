package com.interconn.moto.pairing

import org.json.JSONException
import org.json.JSONObject
import java.security.SecureRandom
import java.util.Base64

/**
 * Lo que el anfitrión codifica en el QR: todo lo que el invitado necesita para
 * unirse al grupo Wi-Fi Direct y autenticarse en el socket de señalización.
 */
data class PairingPayload(
    val ssid: String,
    val passphrase: String,
    val hostIp: String,
    val port: Int,
    val sessionSecret: String,
) {
    fun encode(): String = JSONObject()
        .put(KEY_APP, APP_TAG)
        .put(KEY_VERSION, VERSION)
        .put(KEY_SSID, ssid)
        .put(KEY_PASS, passphrase)
        .put(KEY_IP, hostIp)
        .put(KEY_PORT, port)
        .put(KEY_SECRET, sessionSecret)
        .toString()

    companion object {
        const val VERSION = 1
        const val DEFAULT_PORT = 47321
        private const val APP_TAG = "icm"

        private const val KEY_APP = "app"
        private const val KEY_VERSION = "v"
        private const val KEY_SSID = "s"
        private const val KEY_PASS = "p"
        private const val KEY_IP = "ip"
        private const val KEY_PORT = "port"
        private const val KEY_SECRET = "k"

        private val IPV4 = Regex("""^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$""")

        /** Devuelve null si el texto no es un QR válido de esta app (otra app, versión desconocida o datos corruptos). */
        fun decode(text: String): PairingPayload? {
            val json = try {
                JSONObject(text)
            } catch (e: JSONException) {
                return null
            }
            if (json.optString(KEY_APP) != APP_TAG) return null
            if (json.optInt(KEY_VERSION, -1) != VERSION) return null
            val payload = PairingPayload(
                ssid = json.optString(KEY_SSID),
                passphrase = json.optString(KEY_PASS),
                hostIp = json.optString(KEY_IP),
                port = json.optInt(KEY_PORT, -1),
                sessionSecret = json.optString(KEY_SECRET),
            )
            return payload.takeIf { it.isValid() }
        }

        private fun PairingPayload.isValid(): Boolean =
            ssid.startsWith("DIRECT-") && ssid.length <= 32 &&
                passphrase.length in 8..63 &&
                isIpv4(hostIp) &&
                port in 1024..65535 &&
                sessionSecret.length >= 16

        private fun isIpv4(s: String): Boolean {
            val m = IPV4.matchEntire(s) ?: return false
            return m.groupValues.drop(1).all { it.toInt() in 0..255 }
        }

        private val random = SecureRandom()
        private const val ALNUM = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789"

        fun randomAlnum(length: Int): String =
            (1..length).map { ALNUM[random.nextInt(ALNUM.length)] }.joinToString("")

        fun randomSecret(): String {
            val bytes = ByteArray(18)
            random.nextBytes(bytes)
            return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        }
    }
}

/** Credenciales del grupo que el anfitrión genera una vez por sesión y reutiliza al recrear el grupo. */
data class HostCredentials(val ssid: String, val passphrase: String, val sessionSecret: String) {
    fun toPayload(hostIp: String, port: Int = PairingPayload.DEFAULT_PORT) =
        PairingPayload(ssid, passphrase, hostIp, port, sessionSecret)

    companion object {
        fun generate() = HostCredentials(
            // Wi-Fi Direct exige que el nombre empiece por "DIRECT-xy"
            ssid = "DIRECT-ic-Moto" + PairingPayload.randomAlnum(4),
            passphrase = PairingPayload.randomAlnum(12),
            sessionSecret = PairingPayload.randomSecret(),
        )
    }
}
