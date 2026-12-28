package com.interconn.moto.audio

/**
 * Decide si se envía cada bloque del micrófono y deja su lectura en [meter]. La usan la sesión y la
 * prueba del micrófono, para que las dos se comporten igual.
 * [process] corre en el hilo de audio; los ajustes pueden cambiar desde cualquiera.
 */
class MicGate(private val meter: MicMeter) {
    private val gate = VoiceGate()
    /** Solo para medir con la activación por voz apagada. */
    private val smoother = LevelSmoother()

    @Volatile var voiceActivation = false
    var sensitivity by gate::sensitivity

    val isOpen get() = gate.isOpen

    /** Devuelve si el bloque se envía. */
    fun process(levelDb: Double, blockMs: Int, nowMs: Long): Boolean {
        if (!voiceActivation) {
            if (gate.isOpen) gate.reset()
            meter.add(smoother.add(levelDb), thresholdDb = null, sent = true, nowMs)
            return true
        }
        val open = gate.process(levelDb, blockMs)
        meter.add(gate.levelDb, gate.openThresholdDb, open, nowMs)
        return open
    }
}
