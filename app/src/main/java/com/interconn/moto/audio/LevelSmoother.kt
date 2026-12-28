package com.interconn.moto.audio

/** Suaviza niveles en dB para que un bloque suelto no decida. */
class LevelSmoother {
    private var last: Double? = null

    fun add(levelDb: Double): Double =
        (last?.let { it + WEIGHT * (levelDb - it) } ?: levelDb).also { last = it }

    fun reset() {
        last = null
    }

    private companion object {
        const val WEIGHT = 0.4
    }
}
