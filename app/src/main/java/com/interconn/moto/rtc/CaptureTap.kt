package com.interconn.moto.rtc

import com.interconn.moto.audio.VoiceGate
import org.webrtc.ExternalAudioProcessingFactory
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Pasa por aquí el audio del micrófono ya sin eco ni ruido, justo antes de codificarlo
 * (voz-fiable, design.md, D7). Permite medirlo y callarlo sin apagar el micrófono: silenciar la pista
 * hace que WebRTC deje de grabar, y entonces la activación por voz no vuelve a oír nada.
 *
 * Uno por proceso: [ExternalAudioProcessingFactory.destroy] deja un puntero nativo inválido y no se
 * puede volver a crear después. Por eso nunca se destruye.
 */
internal object CaptureTap : ExternalAudioProcessingFactory.AudioProcessing {

    /**
     * Recibe el nivel de cada bloque (dBFS) y su duración, y devuelve si se transmite.
     * Corre en el hilo de audio: no debe bloquear.
     */
    @Volatile var listener: ((levelDb: Double, blockMs: Int) -> Boolean)? = null

    /** Requiere la librería nativa cargada. */
    val factory: ExternalAudioProcessingFactory by lazy {
        ExternalAudioProcessingFactory().also { it.setCapturePostProcessing(this) }
    }

    override fun initialize(sampleRateHz: Int, numChannels: Int) = Unit

    override fun reset(newRate: Int) = Unit

    override fun process(numBands: Int, numFrames: Int, buffer: ByteBuffer) {
        filter(buffer.order(ByteOrder.nativeOrder()).asFloatBuffer(), listener ?: return)
    }

    internal fun filter(samples: FloatBuffer, onBlock: (Double, Int) -> Boolean) {
        if (onBlock(VoiceGate.levelDb(samples), BLOCK_MS)) return
        for (i in 0 until samples.limit()) samples.put(i, 0f)
    }

    /** WebRTC procesa siempre en bloques de 10 ms. */
    private const val BLOCK_MS = 10
}
