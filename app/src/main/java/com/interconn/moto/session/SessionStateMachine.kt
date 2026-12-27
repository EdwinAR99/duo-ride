package com.interconn.moto.session

/**
 * Estados de la sesión (design.md, D6). Lógica pura, sin Android: el servicio
 * le pasa eventos y ejecuta los efectos que devuelve.
 */
sealed interface SessionState {
    data object Idle : SessionState
    data object Linking : SessionState
    data object Signaling : SessionState
    data object Connected : SessionState
    /**
     * Intentando recuperar la conexión.
     * @param attempt 0 = periodo de gracia tras ICE disconnected (aún no se ha hecho nada);
     *                1+ = número de reconstrucciones completas lanzadas.
     * @param sinceMs instante en que empezó la recuperación (para el límite de tiempo).
     * @param wasConnected si la sesión llegó a estar conectada: decide el tono al recuperar
     *                y el límite (2 min en marcha, [INITIAL_CONNECT_LIMIT_MS] al arrancar).
     */
    data class Recovering(val attempt: Int, val sinceMs: Long, val wasConnected: Boolean) : SessionState
    data object Failed : SessionState
}

sealed interface SessionEvent {
    /** El usuario crea o se une a una sesión, o pide reconectar tras un fallo. */
    data object Start : SessionEvent
    data object LinkUp : SessionEvent
    /** Anfitrión: el enlace está arriba y todavía no hay invitado. */
    data object WaitingForPeer : SessionEvent
    data object LinkLost : SessionEvent
    /** Un intento de levantar el enlace o el canal falló (p. ej. Wi-Fi apagado): reintentar pronto. */
    data object LinkAttemptFailed : SessionEvent
    /** El canal de control está autenticado y listo. */
    data object SignalingReady : SessionEvent
    data object SignalingLost : SessionEvent
    data object IceConnected : SessionEvent
    data object IceDisconnected : SessionEvent
    data object IceFailed : SessionEvent
    /** Vence el temporizador programado con [SessionEffect.ScheduleTimer]. */
    data object TimerElapsed : SessionEvent
    data object Stop : SessionEvent
}

sealed interface SessionEffect {
    /** Levantar (o confirmar) el enlace Wi-Fi Direct. Idempotente. */
    data object BringUpLink : SessionEffect
    /** Abrir el canal de control (anfitrión: esperar al invitado; invitado: conectarse). */
    data object OpenSignaling : SessionEffect
    /** Crear una PeerConnection nueva y negociar (el anfitrión envía la oferta). */
    data object Negotiate : SessionEffect
    /** Reinicio ICE sobre la PeerConnection actual (solo lo ejecuta el anfitrión). */
    data object IceRestart : SessionEffect
    /** Cerrar PeerConnection y canal de control para reconstruir desde el enlace. */
    data object ResetTransport : SessionEffect
    /** Programa el temporizador único, sustituyendo al anterior. */
    data class ScheduleTimer(val delayMs: Long) : SessionEffect
    data object CancelTimer : SessionEffect
    data object PlayLostTone : SessionEffect
    data object PlayRecoveredTone : SessionEffect
    /** Se agotó el tiempo de recuperación: avisar y ofrecer reconexión manual. */
    data class NotifyFailed(val wasConnected: Boolean) : SessionEffect
    /** Liberar todo: fin de sesión. */
    data object ReleaseAll : SessionEffect
}

data class Transition(val state: SessionState, val effects: List<SessionEffect> = emptyList())

object SessionStateMachine {
    /** Espera tras ICE disconnected antes de actuar: muchas caídas se recuperan solas. */
    const val ICE_GRACE_MS = 3_000L
    /** Tiempo que se deja al reinicio ICE antes de pasar a reconstruir. */
    const val ICE_RESTART_TIMEOUT_MS = 4_000L
    /** Tiempo que se deja a un intento (unirse al grupo, canal, ICE) antes de repetirlo. */
    const val ATTEMPT_TIMEOUT_MS = 10_000L
    /** Espera máxima entre reintentos tras un fallo conocido. Corta para cumplir
     *  "la voz vuelve en 10 s desde que el enlace vuelve" (spec link-recovery). */
    const val MAX_BACKOFF_MS = 4_000L
    /** Límite de recuperación con la sesión ya establecida (spec link-recovery). */
    const val RECOVERY_LIMIT_MS = 120_000L
    /** Límite si nunca llegó a conectar (p. ej. QR de una sesión que ya no existe). */
    const val INITIAL_CONNECT_LIMIT_MS = 30_000L

    /** 1 s, 2 s, 4 s, 4 s... */
    fun backoffMs(attempt: Int): Long {
        val shift = (attempt - 1).coerceIn(0, 10)
        return (1_000L shl shift).coerceAtMost(MAX_BACKOFF_MS)
    }

    fun reduce(state: SessionState, event: SessionEvent, nowMs: Long): Transition {
        if (event == SessionEvent.Stop) {
            return Transition(SessionState.Idle, listOf(SessionEffect.CancelTimer, SessionEffect.ReleaseAll))
        }
        return when (state) {
            SessionState.Idle, SessionState.Failed -> when (event) {
                SessionEvent.Start -> Transition(
                    SessionState.Linking,
                    listOf(SessionEffect.BringUpLink, SessionEffect.ScheduleTimer(ATTEMPT_TIMEOUT_MS)),
                )
                else -> Transition(state)
            }

            SessionState.Linking -> when (event) {
                // El anfitrión puede esperar al invitado sin límite: se cancela el temporizador.
                SessionEvent.LinkUp -> Transition(
                    SessionState.Signaling,
                    listOf(SessionEffect.CancelTimer, SessionEffect.OpenSignaling),
                )
                SessionEvent.LinkLost, SessionEvent.TimerElapsed -> startRebuild(nowMs, wasConnected = false)
                SessionEvent.LinkAttemptFailed -> retrySoon(nowMs)
                else -> Transition(state)
            }

            SessionState.Signaling -> when (event) {
                // Con el canal listo, ICE tiene que conectar en un tiempo razonable.
                SessionEvent.SignalingReady -> Transition(
                    state,
                    listOf(SessionEffect.Negotiate, SessionEffect.ScheduleTimer(ATTEMPT_TIMEOUT_MS)),
                )
                SessionEvent.IceConnected -> Transition(SessionState.Connected, listOf(SessionEffect.CancelTimer))
                SessionEvent.LinkLost, SessionEvent.SignalingLost, SessionEvent.IceFailed, SessionEvent.TimerElapsed ->
                    startRebuild(nowMs, wasConnected = false)
                SessionEvent.LinkAttemptFailed -> retrySoon(nowMs)
                else -> Transition(state)
            }

            SessionState.Connected -> when (event) {
                SessionEvent.IceDisconnected -> Transition(
                    SessionState.Recovering(attempt = 0, sinceMs = nowMs, wasConnected = true),
                    listOf(SessionEffect.PlayLostTone, SessionEffect.ScheduleTimer(ICE_GRACE_MS)),
                )
                SessionEvent.LinkLost, SessionEvent.SignalingLost, SessionEvent.IceFailed ->
                    startRebuild(nowMs, wasConnected = true)
                // El invitado se reconectó al canal de control con la llamada en marcha: renegociar.
                SessionEvent.SignalingReady -> Transition(state, listOf(SessionEffect.Negotiate))
                else -> Transition(state)
            }

            is SessionState.Recovering -> reduceRecovering(state, event, nowMs)
        }
    }

    private fun reduceRecovering(state: SessionState.Recovering, event: SessionEvent, nowMs: Long): Transition =
        when (event) {
            SessionEvent.IceConnected -> Transition(
                SessionState.Connected,
                buildList {
                    add(SessionEffect.CancelTimer)
                    if (state.wasConnected) add(SessionEffect.PlayRecoveredTone)
                },
            )
            SessionEvent.LinkUp -> Transition(state, listOf(SessionEffect.OpenSignaling))
            // La red se creó tras algún fallo: esperar al invitado sin límite, como en un primer intento normal.
            // En marcha sigue contando el límite de recuperación.
            SessionEvent.WaitingForPeer ->
                if (state.wasConnected) Transition(state)
                else Transition(SessionState.Signaling, listOf(SessionEffect.CancelTimer))
            // Canal listo: darle a la negociación una ventana completa antes del siguiente reset.
            SessionEvent.SignalingReady -> Transition(
                state,
                listOf(SessionEffect.Negotiate, SessionEffect.ScheduleTimer(ATTEMPT_TIMEOUT_MS)),
            )
            SessionEvent.TimerElapsed -> when {
                nowMs - state.sinceMs >= limitFor(state) -> Transition(
                    SessionState.Failed,
                    listOf(SessionEffect.ResetTransport, SessionEffect.NotifyFailed(state.wasConnected)),
                )
                // Fin del periodo de gracia: primero un reinicio ICE, que es lo más barato.
                state.attempt == 0 -> Transition(
                    state.copy(attempt = 1),
                    listOf(SessionEffect.IceRestart, SessionEffect.ScheduleTimer(ICE_RESTART_TIMEOUT_MS)),
                )
                else -> Transition(
                    state.copy(attempt = state.attempt + 1),
                    listOf(
                        SessionEffect.ResetTransport,
                        SessionEffect.BringUpLink,
                        SessionEffect.ScheduleTimer(ATTEMPT_TIMEOUT_MS),
                    ),
                )
            }
            // Durante la gracia, una caída del enlace o del canal adelanta la reconstrucción.
            // Después, el temporizador del intento en curso decide.
            SessionEvent.LinkLost, SessionEvent.SignalingLost, SessionEvent.IceFailed ->
                if (state.attempt == 0) {
                    Transition(
                        state.copy(attempt = 1),
                        listOf(
                            SessionEffect.ResetTransport,
                            SessionEffect.BringUpLink,
                            SessionEffect.ScheduleTimer(ATTEMPT_TIMEOUT_MS),
                        ),
                    )
                } else {
                    Transition(state)
                }
            // Fallo conocido del intento en curso: no esperar al timeout completo.
            SessionEvent.LinkAttemptFailed ->
                if (state.attempt >= 1) {
                    Transition(state, listOf(SessionEffect.ScheduleTimer(backoffMs(state.attempt))))
                } else {
                    Transition(state)
                }
            else -> Transition(state)
        }

    private fun limitFor(state: SessionState.Recovering) =
        if (state.wasConnected) RECOVERY_LIMIT_MS else INITIAL_CONNECT_LIMIT_MS

    private fun startRebuild(nowMs: Long, wasConnected: Boolean) = Transition(
        SessionState.Recovering(attempt = 1, sinceMs = nowMs, wasConnected = wasConnected),
        buildList {
            if (wasConnected) add(SessionEffect.PlayLostTone)
            add(SessionEffect.ResetTransport)
            add(SessionEffect.BringUpLink)
            add(SessionEffect.ScheduleTimer(ATTEMPT_TIMEOUT_MS))
        },
    )

    /** Fallo conocido al arrancar: limpiar y reintentar tras una espera corta. */
    private fun retrySoon(nowMs: Long) = Transition(
        SessionState.Recovering(attempt = 1, sinceMs = nowMs, wasConnected = false),
        listOf(SessionEffect.ResetTransport, SessionEffect.ScheduleTimer(backoffMs(1))),
    )
}
