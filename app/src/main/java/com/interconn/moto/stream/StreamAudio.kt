package com.interconn.moto.stream

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.projection.MediaProjection
import android.os.Process
import android.os.SystemClock
import android.util.Log
import kotlin.concurrent.thread

private const val TAG = "AudioStream"

private fun format(channelMask: Int) = AudioFormat.Builder()
    .setSampleRate(Pcm.RATE)
    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
    .setChannelMask(channelMask)
    .build()

/**
 * Captura el audio multimedia de las demás apps (design.md, D1). Sin VirtualDisplay a propósito:
 * con él, Android corta la captura al bloquear el teléfono.
 */
class PlaybackCapture(
    projection: MediaProjection,
    ownUid: Int,
    private val to: JitterBuffer,
    /** Llega en el hilo de captura si deja de funcionar por sí sola. */
    private val onFailed: () -> Unit,
) {
    @SuppressLint("MissingPermission") // la sesión ya exige el micrófono
    private val record: AudioRecord = AudioRecord.Builder()
        .setAudioFormat(format(AudioFormat.CHANNEL_IN_STEREO))
        .setBufferSizeInBytes(Pcm.CHUNK_BYTES * 8)
        .setAudioPlaybackCaptureConfig(
            AudioPlaybackCaptureConfiguration.Builder(projection)
                .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                .addMatchingUsage(AudioAttributes.USAGE_GAME)
                .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                .excludeUid(ownUid)
                .build(),
        )
        .build()

    @Volatile private var running = true
    /** Último instante con sonido (o el de inicio). */
    @Volatile var lastSoundMs = SystemClock.elapsedRealtime()
        private set

    /** Llegó sonido alguna vez: la app de música sí permite la captura. */
    @Volatile var heard = false
        private set

    fun start() {
        thread(name = "stream-capture", isDaemon = true) {
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
            try {
                record.startRecording()
                while (running) {
                    val chunk = ByteArray(Pcm.CHUNK_BYTES)
                    var got = 0
                    while (running && got < chunk.size) {
                        val n = record.read(chunk, got, chunk.size - got)
                        check(n > 0) { "AudioRecord.read: $n" }
                        got += n
                    }
                    if (chunk.any { it != 0.toByte() }) {
                        lastSoundMs = SystemClock.elapsedRealtime()
                        heard = true
                    }
                    if (running) to.put(chunk)
                }
            } catch (e: IllegalStateException) {
                Log.w(TAG, "Captura detenida", e)
                if (running) onFailed()
            } finally {
                record.release()
            }
        }
    }

    /** El hilo termina tras el bloque en curso y libera la captura. */
    fun stop() {
        running = false
    }
}

/** Reproduce lo que llega por [from] hasta que se cierre. */
class StreamPlayer(private val from: JitterBuffer) {
    private val track = AudioTrack.Builder()
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build(),
        )
        .setAudioFormat(format(AudioFormat.CHANNEL_OUT_STEREO))
        .setBufferSizeInBytes(
            maxOf(
                Pcm.CHUNK_BYTES * 4,
                AudioTrack.getMinBufferSize(Pcm.RATE, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT),
            ),
        )
        .build()

    @Volatile private var gain = 1f

    fun start() {
        thread(name = "stream-play", isDaemon = true) {
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
            var applied = -1f
            try {
                track.play()
                while (!from.closed) {
                    val chunk = from.take(500) ?: continue
                    if (applied != gain) {
                        applied = gain
                        track.setVolume(applied)
                    }
                    val n = track.write(chunk, 0, chunk.size)
                    check(n >= 0) { "AudioTrack.write: $n" }
                }
            } catch (e: IllegalStateException) {
                Log.w(TAG, "Reproducción detenida", e)
            } finally {
                track.release()
                // Si falló el reproductor, cerrar también la conexión para que se reintente.
                from.close()
            }
        }
    }

    fun setGain(value: Float) {
        gain = value
    }
}
