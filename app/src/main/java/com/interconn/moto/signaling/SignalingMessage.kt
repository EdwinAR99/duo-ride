package com.interconn.moto.signaling

import com.interconn.moto.battery.BatteryLevels
import com.interconn.moto.music.MusicCommand
import com.interconn.moto.music.MusicError
import com.interconn.moto.music.MusicState
import com.interconn.moto.music.Track
import com.interconn.moto.stream.StreamCommand
import org.json.JSONArray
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
        /** El compañero tiene música compartida (desde la 0.3.0). */
        val music: Boolean = false,
        /** El compañero puede transmitir y recibir audio en directo (desde la 0.4.0). */
        val stream: Boolean = false,
        /** versionCode del compañero (desde la 0.8.0). */
        val version: Int? = null,
    ) : SignalingMessage
    /** Fin de sesión pedido por el usuario. */
    data object Bye : SignalingMessage

    /** Mensajes de la música compartida. Las versiones anteriores los ignoran. */
    sealed interface Music : SignalingMessage
    /** Anfitrión: puerto donde copiar archivos. */
    data class MusicPort(val port: Int) : Music
    /** Anfitrión: lista y reproducción que deben seguir los dos. */
    data class MusicSync(val state: MusicState) : Music
    /** Invitado: quiere añadir un archivo suyo. */
    data class MusicAdd(val id: String, val title: String, val size: Long) : Music
    /** Anfitrión: no se pudo añadir. */
    data class MusicRejected(val id: String, val error: MusicError, val title: String) : Music
    /** Invitado: ya puede reproducir el archivo, o no podrá ([error]). */
    data class MusicReady(val id: String, val error: MusicError? = null) : Music
    /** Invitado, al conectar: archivos que puede reproducir y archivos que puede enviar. */
    data class MusicInventory(val has: Set<String>, val canSend: Set<String>) : Music
    data class MusicRequest(val command: MusicCommand, val id: String? = null) : Music
    data class ClockPing(val sentMs: Long) : Music
    data class ClockPong(val sentMs: Long, val hostMs: Long) : Music

    /** Transmisión de audio en directo. Las versiones anteriores los ignoran. */
    sealed interface Stream : SignalingMessage
    /** Anfitrión: puerto de la transmisión. */
    data class StreamPort(val port: Int) : Stream
    /** Este teléfono transmite o deja de transmitir. */
    data class StreamState(
        val active: Boolean,
        /** Se está oyendo algo ahora mismo (para el botón de reproducir/pausar). */
        val playing: Boolean = false,
    ) : Stream
    /** Quien recibe pide controlar la app de música del que transmite. */
    data class StreamControl(val command: StreamCommand) : Stream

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
                    .putOpt("music", true.takeIf { msg.music })
                    .putOpt("stream", true.takeIf { msg.stream })
                    .putOpt("ver", msg.version)
                Bye -> o.put(T, "bye")
                is StreamPort -> o.put(T, "sport").put("port", msg.port)
                is StreamState -> o.put(T, "sstate").put("on", msg.active).put("play", msg.playing)
                is StreamControl -> o.put(T, "sctl").put("cmd", msg.command.name)
                is MusicPort -> o.put(T, "mport").put("port", msg.port)
                is MusicSync -> encodeState(o.put(T, "mstate"), msg.state)
                is MusicAdd -> o.put(T, "madd").put("id", msg.id).put("title", msg.title).put("size", msg.size)
                is MusicRejected -> o.put(T, "mrej").put("id", msg.id).put("title", msg.title)
                    .put("reason", "${msg.error.text}: ${msg.title}").putOpt("code", msg.error.reason?.name)
                is MusicReady -> o.put(T, "mready").put("id", msg.id).putError(msg.error)
                is MusicInventory -> o.put(T, "minv")
                    .put("has", JSONArray(msg.has.toList())).put("send", JSONArray(msg.canSend.toList()))
                is MusicRequest -> o.put(T, "mreq").put("cmd", msg.command.name).putOpt("id", msg.id)
                is ClockPing -> o.put(T, "ping").put("sent", msg.sentMs)
                is ClockPong -> o.put(T, "pong").put("sent", msg.sentMs).put("host", msg.hostMs)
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
                    music = o.optBoolean("music", false),
                    stream = o.optBoolean("stream", false),
                    version = o.optInt("ver", 0).takeIf { it > 0 },
                )
                "bye" -> Bye
                "sport" -> o.getInt("port").takeIf { it in 1..65535 }?.let(::StreamPort)
                "sstate" -> StreamState(o.getBoolean("on"), o.optBoolean("play", false))
                "sctl" -> StreamCommand.entries.firstOrNull { it.name == o.getString("cmd") }?.let(::StreamControl)
                "mport" -> o.getInt("port").takeIf { it in 1..65535 }?.let(::MusicPort)
                "mstate" -> MusicSync(decodeState(o))
                "madd" -> MusicAdd(o.getString("id"), o.getString("title"), o.getLong("size"))
                "mrej" -> {
                    val title = o.text("title").orEmpty()
                    // Las versiones anteriores solo envían "motivo: título".
                    MusicRejected(o.getString("id"), MusicError.of(o.text("code"), o.getString("reason").removeSuffix(": $title")), title)
                }
                "mready" -> MusicReady(o.getString("id"), o.error())
                "minv" -> MusicInventory(o.getJSONArray("has").strings(), o.getJSONArray("send").strings())
                "mreq" -> MusicCommand.entries.firstOrNull { it.name == o.getString("cmd") }
                    ?.let { MusicRequest(it, o.text("id")) }
                "ping" -> ClockPing(o.getLong("sent"))
                "pong" -> ClockPong(o.getLong("sent"), o.getLong("host"))
                else -> null
            }
        } catch (e: JSONException) {
            null
        }

        private fun encodeState(o: JSONObject, s: MusicState) = o
            .put("rev", s.rev).putOpt("cur", s.currentId)
            .put("play", s.playing).put("run", s.running).put("held", s.held)
            .put("pos", s.positionMs).put("at", s.atMs)
            .put(
                "tracks",
                JSONArray(
                    s.tracks.map {
                        JSONObject().put("id", it.id).put("title", it.title).put("size", it.size)
                            .put("h", it.hostHas).put("g", it.guestHas).putError(it.error)
                    },
                ),
            )

        private fun decodeState(o: JSONObject): MusicState {
            val list = o.getJSONArray("tracks")
            return MusicState(
                rev = o.getLong("rev"),
                tracks = (0 until list.length()).map { i ->
                    val t = list.getJSONObject(i)
                    Track(
                        t.getString("id"), t.getString("title"), t.getLong("size"),
                        t.getBoolean("h"), t.getBoolean("g"), t.error(),
                    )
                },
                currentId = o.text("cur"),
                playing = o.getBoolean("play"),
                running = o.getBoolean("run"),
                held = o.getBoolean("held"),
                positionMs = o.getLong("pos"),
                atMs = o.getLong("at"),
            )
        }

        private fun JSONObject.putError(e: MusicError?) = putOpt("error", e?.text).putOpt("code", e?.reason?.name)

        private fun JSONObject.error(): MusicError? = text("error")?.let { MusicError.of(text("code"), it) }

        private fun JSONObject.text(key: String): String? = if (isNull(key)) null else getString(key)

        private fun JSONArray.strings(): Set<String> = (0 until length()).map { getString(it) }.toSet()
    }
}
