package com.interconn.moto.work

import org.json.JSONException
import org.json.JSONObject
import java.security.SecureRandom
import java.util.Base64

/**
 * Clave permanente que comparten el teléfono de trabajo y el de la moto.
 * Viaja una sola vez, en el QR, y cifra todos los envíos (change modo-trabajo, D3 y D4).
 */
class WorkKey private constructor(private val raw: ByteArray) {

    val bytes: ByteArray get() = raw.copyOf()

    fun encode(): String = Base64.getUrlEncoder().withoutPadding().encodeToString(raw)

    /** Texto del QR de vinculación. Su etiqueta es distinta a la del intercom. */
    fun toQr(): String = JSONObject()
        .put(QR_APP, QR_TAG)
        .put(QR_VERSION, VERSION)
        .put(QR_KEY, encode())
        .toString()

    override fun equals(other: Any?) = other is WorkKey && raw.contentEquals(other.raw)
    override fun hashCode() = raw.contentHashCode()
    /** Sin la clave, para que no acabe en un registro. */
    override fun toString() = "WorkKey"

    companion object {
        const val SIZE = 32
        private const val VERSION = 1
        private const val QR_TAG = "icm-work"
        private const val QR_APP = "app"
        private const val QR_VERSION = "v"
        private const val QR_KEY = "k"

        fun generate() = WorkKey(ByteArray(SIZE).also { SecureRandom().nextBytes(it) })

        fun decode(text: String): WorkKey? = try {
            Base64.getUrlDecoder().decode(text).takeIf { it.size == SIZE }?.let(::WorkKey)
        } catch (e: IllegalArgumentException) {
            null
        }

        /** Null si no es un QR del modo trabajo: del intercom, de otra app o dañado. */
        fun fromQr(text: String): WorkKey? {
            val json = try {
                JSONObject(text)
            } catch (e: JSONException) {
                return null
            }
            if (json.optString(QR_APP) != QR_TAG || json.optInt(QR_VERSION, -1) != VERSION) return null
            return decode(json.optString(QR_KEY))
        }
    }
}
