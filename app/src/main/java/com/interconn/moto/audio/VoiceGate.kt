package com.interconn.moto.audio

import java.nio.FloatBuffer
import kotlin.math.log10
import kotlin.math.sqrt

/**
 * Detector de voz por energía (design.md, D4). Compara el nivel del micrófono con el ruido de
 * fondo, que es el mínimo de los últimos [NOISE_WINDOW_MS]: la voz tiene huecos entre sílabas,
 * mientras que un ruido constante (motor, viento sostenido) sube el mínimo y deja de abrir.
 * Lógica pura; se usa solo desde el hilo de audio.
 */
class VoiceGate {

    /**
     * @param marginDb cuánto debe superar la voz al ruido de fondo.
     * @param minDb nivel mínimo absoluto (dBFS), para no abrir con ruidos leves en silencio.
     */
    enum class Sensitivity(val marginDb: Double, val minDb: Double) {
        LOW(18.0, -40.0), MEDIUM(12.0, -48.0), HIGH(7.0, -55.0)
    }

    @Volatile var sensitivity = Sensitivity.MEDIUM

    var isOpen = false
        private set

    /** Nivel suavizado del último bloque: el que se compara con el umbral. */
    var levelDb = SILENCE_DB
        private set

    /** Nivel que abre la puerta. No incluye la histéresis: no cambia al empezar a hablar. */
    var openThresholdDb = 0.0
        private set

    private val minima = ArrayDeque<Double>()
    private var bucketMin = Double.MAX_VALUE
    private var bucketMs = 0
    private val smoother = LevelSmoother()
    private var loudMs = 0
    private var quietMs = 0

    /** Procesa un bloque de [blockMs] ms con nivel [levelDb] y devuelve si la puerta está abierta. */
    fun process(levelDb: Double, blockMs: Int): Boolean {
        val level = smoother.add(levelDb)
        this.levelDb = level

        bucketMin = minOf(bucketMin, level)
        bucketMs += blockMs
        val floor = minOf(bucketMin, minima.minOrNull() ?: Double.MAX_VALUE)
        if (bucketMs >= BUCKET_MS) {
            minima.addLast(bucketMin)
            if (minima.size > NOISE_WINDOW_MS / BUCKET_MS) minima.removeFirst()
            bucketMin = Double.MAX_VALUE
            bucketMs = 0
        }

        val s = sensitivity
        openThresholdDb = maxOf(floor + s.marginDb, s.minDb)
        // Abierta, exige algo menos: evita que se corte al final de las palabras.
        val margin = if (isOpen) s.marginDb - HYSTERESIS_DB else s.marginDb
        val loud = level >= floor + margin && level >= s.minDb
        if (loud) {
            loudMs += blockMs
            quietMs = 0
            if (loudMs >= OPEN_MS) isOpen = true
        } else {
            loudMs = 0
            quietMs += blockMs
            if (quietMs >= HOLD_MS) isOpen = false
        }
        return isOpen
    }

    fun reset() {
        isOpen = false
        minima.clear()
        bucketMin = Double.MAX_VALUE
        bucketMs = 0
        smoother.reset()
        loudMs = 0
        quietMs = 0
    }

    companion object {
        const val HOLD_MS = 800
        const val OPEN_MS = 30
        const val NOISE_WINDOW_MS = 3_000
        private const val BUCKET_MS = 100
        private const val HYSTERESIS_DB = 3.0
        private const val SILENCE_DB = -96.0

        /** Nivel RMS en dBFS de muestras con la escala de 16 bits (±32768), como las entrega WebRTC. */
        fun levelDb(samples: FloatBuffer): Double {
            val n = samples.limit()
            if (n == 0) return SILENCE_DB
            var sum = 0.0
            for (i in 0 until n) {
                val v = samples.get(i).toDouble()
                sum += v * v
            }
            val rms = sqrt(sum / n) / 32768.0
            return if (rms <= 0.0) SILENCE_DB else maxOf(SILENCE_DB, 20 * log10(rms))
        }
    }
}

/**
 * Regla única del micrófono: cualquier silencio lo apaga. La activación por voz no cuenta aquí: con el
 * micrófono apagado no podría oír que se vuelve a hablar (ver CaptureTap).
 */
fun micShouldRecord(userMuted: Boolean, autoMuted: Boolean, inCall: Boolean): Boolean =
    !userMuted && !autoMuted && !inCall
