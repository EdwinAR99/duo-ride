package com.interconn.moto.audio

/**
 * Lo que capta el micrófono en un momento dado.
 * @param thresholdDb nivel que activa la voz, o null con la activación por voz apagada.
 * @param sent el sonido se envía al compañero.
 */
data class MicReading(val levelDb: Double, val thresholdDb: Double?, val sent: Boolean, val atMs: Long)

/**
 * Última lectura del micrófono, para la barra de nivel (barra-microfono, design.md, D1).
 * Escribe solo el hilo de audio; puede leer cualquiera, y varios a la vez.
 */
class MicMeter {
    private val recent = DoubleArray(WINDOW_BLOCKS) { Double.NEGATIVE_INFINITY }
    private var next = 0

    @Volatile private var last: MicReading? = null

    /** Un bloque de 10 ms. */
    fun add(levelDb: Double, thresholdDb: Double?, sent: Boolean, nowMs: Long) {
        // Tras un corte, los niveles de antes ya no cuentan.
        if (read(nowMs) == null) recent.fill(Double.NEGATIVE_INFINITY)
        recent[next] = levelDb
        next = (next + 1) % WINDOW_BLOCKS
        last = MicReading(recent.max(), thresholdDb, sent, nowMs)
    }

    /** Lectura con el nivel más alto de los últimos 80 ms, o null si ya no llega sonido (D3). */
    fun read(nowMs: Long): MicReading? = last?.takeIf { nowMs - it.atMs <= STALE_MS }

    companion object {
        /** Algo menos que la ventana, para que entre dos lecturas no se pierda ninguna sílaba corta. */
        const val READ_EVERY_MS = 70L
        const val STALE_MS = 300L
        private const val WINDOW_BLOCKS = 8
    }
}
