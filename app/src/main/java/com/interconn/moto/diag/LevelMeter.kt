package com.interconn.moto.diag

import java.util.concurrent.atomic.AtomicIntegerArray
import kotlin.math.roundToInt

/**
 * Reparto de niveles del micrófono entre dos resúmenes. [add] corre en el hilo de audio: solo suma,
 * sin bloqueos ni memoria nueva.
 */
class LevelMeter {
    /** Un contador por dB, de -96 a 0. */
    private val bins = AtomicIntegerArray(BINS)

    fun add(levelDb: Double) {
        bins.incrementAndGet((levelDb.roundToInt() + FLOOR_DB).coerceIn(0, BINS - 1))
    }

    /** @param voiceDb nivel que solo supera el 10 % del tiempo. @param noiseDb el que supera el 90 %. */
    data class Levels(val voiceDb: Int, val noiseDb: Int)

    /** Devuelve los niveles desde la última llamada y vuelve a empezar. Null si no hubo audio. */
    fun take(): Levels? {
        val counts = IntArray(BINS) { bins.getAndSet(it, 0) }
        val total = counts.sum()
        if (total == 0) return null
        fun percentile(fraction: Double): Int {
            var left = (total * fraction).toInt().coerceAtMost(total - 1)
            for (i in counts.indices) {
                left -= counts[i]
                if (left < 0) return i - FLOOR_DB
            }
            return 0
        }
        return Levels(voiceDb = percentile(0.9), noiseDb = percentile(0.1))
    }

    private companion object {
        const val FLOOR_DB = 96
        const val BINS = FLOOR_DB + 1
    }
}
