package com.interconn.moto.signaling

import com.interconn.moto.battery.BatteryLevels
import org.json.JSONException
import org.json.JSONObject

/** Mensajes del canal de control entre los dos teléfonos (una línea JSON por mensaje). */
sealed interface SignalingMessage {
    /** Primer mensaje del invitado: autentica la conexión con el secreto del QR. */
    data class Hello(val secret: String) : SignalingMessage
    /** Respuesta del anfitrión cuando el secreto es correcto. */
    data object Welcome : SignalingMessage
    data class Offer(val sdp: String) : SignalingMessage
    data class Answer(val sdp: String) : SignalingMessage
    data class Candidate(val sdpMid: String?, val sdpMLineIndex: Int, val candidate: String) : SignalingMessage
    /** Estado del compañero, para mostrarlo en la app y en la notificación. */
    data class PeerState(
        val muted: Boolean,
        val inCall: Boolean,
        val noHeadset: Boolean,
        /** Opcionales: null si no se conocen o si el compañero usa la v1. */
        val phoneBattery: Int? = null,
        val headsetBattery: Int? = null,
    ) : SignalingMessage
    /** Fin de sesión pedido por el usuario. */
    data object Bye : SignalingMessage

    companion object {
        private const val T = "t"

        fun encode(msg: SignalingMessage): String {
            val o = JSONObject()
            when (msg) {
                is Hello -> o.put(T, "hello").put("secret", msg.secret)
                Welcome -> o.put(T, "welcome")
                is Offer -> o.put(T, "offer").put("sdp", msg.sdp)
                is Answer -> o.put(T, "answer").put("sdp", msg.sdp)
                is Candidate -> o.put(T, "cand")
                    .put("mid", msg.sdpMid ?: JSONObject.NULL)
                    .put("idx", msg.sdpMLineIndex)
                    .put("c", msg.candidate)
                is PeerState -> o.put(T, "state")
                    .put("muted", msg.muted)
                    .put("inCall", msg.inCall)
                    .put("noHeadset", msg.noHeadset)
                    // putOpt omite los null.
                    .putOpt("phoneBat", msg.phoneBattery)
                    .putOpt("headsetBat", msg.headsetBattery)
                Bye -> o.put(T, "bye")
            }
            // JSONObject.toString() escapa los saltos de línea: una línea por mensaje.
            return o.toString()
        }

        /** Devuelve null si la línea no es un mensaje conocido o le faltan campos. */
        fun decode(line: String): SignalingMessage? = try {
            val o = JSONObject(line)
            when (o.getString(T)) {
                "hello" -> Hello(o.getString("secret"))
                "welcome" -> Welcome
                "offer" -> Offer(o.getString("sdp"))
                "answer" -> Answer(o.getString("sdp"))
                "cand" -> Candidate(
                    sdpMid = if (o.isNull("mid")) null else o.getString("mid"),
                    sdpMLineIndex = o.getInt("idx"),
                    candidate = o.getString("c"),
                )
                "state" -> PeerState(
                    muted = o.getBoolean("muted"),
                    inCall = o.getBoolean("inCall"),
                    noHeadset = o.getBoolean("noHeadset"),
                    phoneBattery = BatteryLevels.valid(o.optInt("phoneBat", -1)),
                    headsetBattery = BatteryLevels.valid(o.optInt("headsetBat", -1)),
                )
                "bye" -> Bye
                else -> null
            }
        } catch (e: JSONException) {
            null
        }
    }
}
