package com.interconn.moto.music

import kotlin.math.abs

/**
 * Estima la diferencia entre el reloj del anfitrión y el del invitado (design.md, D4).
 * De las últimas muestras usa la de menor ida y vuelta, que es la menos afectada por retrasos.
 */
class ClockSync {
    private data class Sample(val rttMs: Long, val offsetMs: Long)

    private val samples = ArrayDeque<Sample>()

    /** Reloj del anfitrión menos el propio; null si aún no hay muestras. */
    val offsetMs: Long? get() = samples.minByOrNull { it.rttMs }?.offsetMs

    /**
     * @param sentMs envío de la pregunta (reloj propio).
     * @param hostMs hora del anfitrión al responder.
     * @param receivedMs llegada de la respuesta (reloj propio).
     */
    fun add(sentMs: Long, hostMs: Long, receivedMs: Long) {
        val rtt = receivedMs - sentMs
        if (rtt !in 0..MAX_RTT_MS) return
        samples.addLast(Sample(rtt, hostMs - (sentMs + rtt / 2)))
        if (samples.size > MAX_SAMPLES) samples.removeFirst()
    }

    companion object {
        const val MAX_SAMPLES = 8
        const val MAX_RTT_MS = 2_000L
    }
}

enum class SyncAction { NONE, START, CORRECT, PAUSE }

/** Qué hacer con el reproductor para que coincida con lo que debe sonar. */
fun decideSync(shouldRun: Boolean, isRunning: Boolean, actualMs: Long, expectedMs: Long): SyncAction = when {
    !shouldRun -> if (isRunning) SyncAction.PAUSE else SyncAction.NONE
    !isRunning -> SyncAction.START
    abs(actualMs - expectedMs) > MAX_DRIFT_MS -> SyncAction.CORRECT
    else -> SyncAction.NONE
}

/** Desfase máximo entre los teléfonos (spec shared-music) repartido entre los dos. */
const val MAX_DRIFT_MS = 75L
