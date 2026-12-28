package com.interconn.moto.ui

import com.interconn.moto.audio.MicReading
import com.interconn.moto.service.IntercomUiState
import com.interconn.moto.session.SessionState

/** Lo que dibuja la barra del micrófono: posiciones de 0 a 1. Sin Android: se prueba en el PC. */
data class MicBar(val level: Float, val mark: Float?, val sent: Boolean) {
    companion object {
        val EMPTY = MicBar(0f, null, sent = false)

        private const val MIN_DB = -70.0
        private const val MAX_DB = -10.0

        /** Hay algo que medir: sesión conectada y micrófono encendido. */
        fun isLive(ui: IntercomUiState) = ui.session == SessionState.Connected && ui.micOpen

        fun from(reading: MicReading?): MicBar =
            if (reading == null) EMPTY
            else MicBar(position(reading.levelDb), reading.thresholdDb?.let(::position), reading.sent)

        private fun position(db: Double) = ((db - MIN_DB) / (MAX_DB - MIN_DB)).coerceIn(0.0, 1.0).toFloat()
    }
}
