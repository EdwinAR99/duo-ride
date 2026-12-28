package com.interconn.moto.diag

import com.interconn.moto.session.SessionEvent
import com.interconn.moto.session.SessionState
import java.util.Locale

enum class DiagState { IDLE, LINKING, SIGNALING, CONNECTED, RECOVERING, FAILED }

enum class DiagCause {
    START, LINK_UP, WAITING_FOR_PEER, LINK_LOST, LINK_ATTEMPT_FAILED, SIGNALING_READY, SIGNALING_LOST,
    ICE_CONNECTED, ICE_DISCONNECTED, ICE_FAILED, TIMER, STOP,
}

/**
 * Lo que se puede anotar en el diagnóstico (voz-fiable, design.md, D1). Los campos son solo números,
 * sí/no y enumerados, nunca texto: así ni un secreto, ni una IP, ni un nombre pueden acabar en el archivo.
 */
sealed class DiagEvent(private val name: String) {

    data class SessionStart(val host: Boolean, val version: Int, val sdk: Int) : DiagEvent("inicio")

    data class Settings(val voiceActivation: Boolean, val sensitivity: Enum<*>) : DiagEvent("ajustes")

    /** @param attempt intento de recuperación en curso; 0 si no se está recuperando. */
    data class State(val from: DiagState, val to: DiagState, val cause: DiagCause, val attempt: Int) :
        DiagEvent("estado")

    data class Ice(val state: Enum<*>) : DiagEvent("ice")

    data class Route(val route: Enum<*>) : DiagEvent("ruta")

    /** Canal de voz de los audífonos Bluetooth. */
    data class HeadsetChannel(val open: Boolean) : DiagEvent("canal_audifonos")

    data class Mic(val userMuted: Boolean, val autoMuted: Boolean, val inCall: Boolean) : DiagEvent("microfono")

    /** La activación por voz abrió o cerró el micrófono. */
    data class Gate(val open: Boolean) : DiagEvent("puerta")

    /** Resumen periódico. Null: no se pudo medir. */
    data class Summary(
        val voiceDb: Int?,
        val noiseDb: Int?,
        val sentKbps: Double,
        val receivedKbps: Double,
        val lostPercent: Double,
        val jitterMs: Int?,
        val roundTripMs: Int?,
        /** Audio que faltó y hubo que inventar, sin contar el silencio. */
        val concealedMs: Int,
    ) : DiagEvent("resumen")

    /**
     * Una actualización de la app no terminó.
     * @param code motivo que dio Android, si dio alguno.
     */
    data class UpdateFailed(
        val phase: Enum<*>, val error: Enum<*>, val code: Int?, val neededBytes: Long?, val freeBytes: Long?,
    ) : DiagEvent("actualizacion_fallida")

    fun line(): String = name + when (this) {
        is SessionStart -> fields("anfitrion" to host, "version" to version, "android" to sdk)
        is Settings -> fields("activacion_voz" to voiceActivation, "sensibilidad" to sensitivity)
        is State -> fields("de" to from, "a" to to, "por" to cause, "intento" to attempt)
        is Ice -> fields("estado" to state)
        is Route -> fields("a" to route)
        is HeadsetChannel -> fields("abierto" to open)
        is Mic -> fields("silenciado" to userMuted, "sin_audifonos" to autoMuted, "en_llamada" to inCall)
        is Gate -> fields("abierta" to open)
        is Summary -> fields(
            "voz_db" to voiceDb, "ruido_db" to noiseDb, "envio_kbps" to sentKbps, "recepcion_kbps" to receivedKbps,
            "perdida_pct" to lostPercent, "jitter_ms" to jitterMs, "ida_vuelta_ms" to roundTripMs,
            "reconstruido_ms" to concealedMs,
        )
        is UpdateFailed -> fields(
            "paso" to phase, "error" to error, "codigo" to code,
            "necesita_bytes" to neededBytes, "hay_bytes" to freeBytes,
        )
    }

    private fun fields(vararg pairs: Pair<String, Any?>) = pairs.joinToString("") { (key, value) ->
        val text = when (value) {
            null -> "-"
            true -> "si"
            false -> "no"
            is Double -> "%.1f".format(Locale.ROOT, value)
            is Enum<*> -> value.name
            is Long -> value.toString()
            else -> (value as Int).toString()
        }
        " $key=$text"
    }

    companion object {
        fun state(from: SessionState, to: SessionState, event: SessionEvent) = State(
            nameOf(from), nameOf(to), causeOf(event), (to as? SessionState.Recovering)?.attempt ?: 0,
        )

        private fun nameOf(state: SessionState) = when (state) {
            SessionState.Idle -> DiagState.IDLE
            SessionState.Linking -> DiagState.LINKING
            SessionState.Signaling -> DiagState.SIGNALING
            SessionState.Connected -> DiagState.CONNECTED
            is SessionState.Recovering -> DiagState.RECOVERING
            SessionState.Failed -> DiagState.FAILED
        }

        private fun causeOf(event: SessionEvent) = when (event) {
            SessionEvent.Start -> DiagCause.START
            SessionEvent.LinkUp -> DiagCause.LINK_UP
            SessionEvent.WaitingForPeer -> DiagCause.WAITING_FOR_PEER
            SessionEvent.LinkLost -> DiagCause.LINK_LOST
            SessionEvent.LinkAttemptFailed -> DiagCause.LINK_ATTEMPT_FAILED
            SessionEvent.SignalingReady -> DiagCause.SIGNALING_READY
            SessionEvent.SignalingLost -> DiagCause.SIGNALING_LOST
            SessionEvent.IceConnected -> DiagCause.ICE_CONNECTED
            SessionEvent.IceDisconnected -> DiagCause.ICE_DISCONNECTED
            SessionEvent.IceFailed -> DiagCause.ICE_FAILED
            SessionEvent.TimerElapsed -> DiagCause.TIMER
            SessionEvent.Stop -> DiagCause.STOP
        }
    }
}
