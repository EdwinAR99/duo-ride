package com.interconn.moto.music

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import java.io.IOException
import kotlin.math.abs

/** Lo que debe sonar aquí, ya con el reloj de este teléfono. */
data class Timeline(val running: Boolean, val held: Boolean, val positionMs: Long, val atMs: Long) {
    fun positionAt(nowMs: Long) = if (running) positionMs + maxOf(0, nowMs - atMs) else positionMs
}

/**
 * Reproduce un archivo siguiendo una [Timeline] (design.md, D4 y D5). Todo en el hilo principal.
 * No decide nada: el estado compartido manda y este reproductor se ajusta a él.
 */
class MusicPlayer(private val context: Context, private val listener: Listener) {

    interface Listener {
        fun onCompleted(id: String)
        fun onError(id: String)
        /** Otra app de música tomó el audio. */
        fun onFocusLost()
        /** Pérdida breve del audio (p. ej. una llamada) o su regreso. */
        fun onFocusHold(held: Boolean)
    }

    private val main = Handler(Looper.getMainLooper())
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()
    private val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attributes)
        .setAcceptsDelayedFocusGain(true)
        .setOnAudioFocusChangeListener({ change ->
            when (change) {
                AudioManager.AUDIOFOCUS_LOSS -> { hasFocus = false; listener.onFocusLost() }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> listener.onFocusHold(true)
                AudioManager.AUDIOFOCUS_GAIN -> listener.onFocusHold(false)
            }
        }, main)
        .build()

    private var hasFocus = false
    private var player: MediaPlayer? = null
    private var loadedId: String? = null
    private var prepared = false
    private var started = false
    private var seeking = false
    private var timeline = Timeline(false, false, 0, 0)
    private var volume = 1f
    /** Lo que tarda en arrancar este teléfono: se mide y se compensa. */
    private var biasMs = 0L
    private var corrections = 0
    private var startAtMs = 0L
    /** Arranque ya programado para esta línea de tiempo: no volver a empezarlo. */
    private var scheduledFor: Timeline? = null
    /** Línea de tiempo cuya canción ya terminó: no repetir el final. */
    private var endedFor: Timeline? = null

    val hasEnded: Boolean get() = endedFor != null && endedFor == timeline

    private val startRunnable = Runnable { startNow() }
    private val checkRunnable = Runnable { check(afterStart = false) }
    private val firstCheckRunnable = Runnable { check(afterStart = true) }

    fun setVolume(percent: Int) {
        // El oído percibe el volumen de forma no lineal.
        val v = percent.coerceIn(0, 100) / 100f
        volume = v * v
        player?.setVolume(volume, volume)
    }

    fun load(id: String, uri: Uri) {
        if (id == loadedId) return
        unload()
        loadedId = id
        val p = MediaPlayer()
        player = p
        p.setAudioAttributes(attributes)
        p.setVolume(volume, volume)
        p.setOnPreparedListener { if (it === player) { prepared = true; step() } }
        p.setOnSeekCompleteListener { if (it === player) onSeekComplete() }
        p.setOnCompletionListener { if (it === player) finish() }
        p.setOnErrorListener { mp, what, extra ->
            Log.w(TAG, "Error del reproductor: $what/$extra")
            if (mp === player) fail()
            true
        }
        try {
            p.setDataSource(context, uri)
            p.prepareAsync()
        } catch (e: IOException) {
            Log.w(TAG, "No se puede abrir el archivo", e)
            main.post { if (p === player) fail() }
        } catch (e: SecurityException) {
            Log.w(TAG, "Sin acceso al archivo", e)
            main.post { if (p === player) fail() }
        }
    }

    fun unload() {
        cancelScheduled()
        player?.release()
        player = null
        loadedId = null
        prepared = false
        started = false
        seeking = false
        endedFor = null
    }

    fun follow(new: Timeline) {
        val changed = new != timeline
        timeline = new
        if (new.running && player != null) requestFocus()
        if (!new.running && !new.held) abandonFocus()
        if (changed) corrections = 0
        if (changed || !started) step()
    }

    fun release() {
        unload()
        abandonFocus()
    }

    private fun fail() {
        val id = loadedId
        unload()
        id?.let(listener::onError)
    }

    private fun finish() {
        cancelScheduled()
        started = false
        endedFor = timeline
        loadedId?.let(listener::onCompleted)
    }

    private fun step() {
        val p = player ?: return
        if (!prepared || seeking || hasEnded) return
        if (!started && timeline.running && scheduledFor == timeline) return
        val now = SystemClock.elapsedRealtime()
        when (decideSync(timeline.running, started, p.currentPosition.toLong(), timeline.positionAt(now))) {
            SyncAction.PAUSE -> {
                cancelScheduled()
                p.pause()
                started = false
            }
            SyncAction.START, SyncAction.CORRECT -> seekAndStart(p, now)
            SyncAction.NONE -> {
                if (!timeline.running) cancelScheduled()
                else scheduleCheck()
            }
        }
    }

    /** Salta a donde se estará en un instante próximo y arranca justo entonces. */
    private fun seekAndStart(p: MediaPlayer, now: Long) {
        cancelScheduled()
        if (started) p.pause()
        started = false
        seeking = true
        startAtMs = maxOf(timeline.atMs, now + SEEK_LEAD_MS)
        val target = timeline.positionAt(startAtMs)
        if (p.duration in 1..target) {
            // Ya debería haber acabado (p. ej. tras un corte largo).
            seeking = false
            endedFor = timeline
            main.post { if (p === player && hasEnded) loadedId?.let(listener::onCompleted) }
            return
        }
        p.seekTo(target, MediaPlayer.SEEK_CLOSEST)
        scheduledFor = timeline
    }

    private fun onSeekComplete() {
        seeking = false
        if (scheduledFor != timeline) {
            step()
            return
        }
        main.postDelayed(startRunnable, maxOf(0, startAtMs - biasMs - SystemClock.elapsedRealtime()))
    }

    private fun startNow() {
        val p = player ?: return
        scheduledFor = null
        if (!timeline.running) return
        p.start()
        started = true
        main.postDelayed(firstCheckRunnable, FIRST_CHECK_MS)
    }

    private fun check(afterStart: Boolean) {
        val p = player ?: return
        if (!started || !timeline.running) return
        val error = p.currentPosition - timeline.positionAt(SystemClock.elapsedRealtime())
        Log.i(TAG, "Desfase: $error ms (compensación $biasMs ms)")
        if (afterStart && abs(error) > BIAS_STEP_MS) biasMs = (biasMs - error).coerceIn(-MAX_BIAS_MS, MAX_BIAS_MS)
        if (abs(error) <= MAX_DRIFT_MS) {
            corrections = 0
        } else if (corrections++ >= MAX_CORRECTIONS) {
            // Cada corrección se oye como un salto: si no converge, esperar a la siguiente revisión.
            corrections = 0
            scheduleCheck()
            return
        }
        step()
    }

    private fun scheduleCheck() {
        main.removeCallbacks(checkRunnable)
        main.postDelayed(checkRunnable, CHECK_MS)
    }

    private fun cancelScheduled() {
        main.removeCallbacks(startRunnable)
        main.removeCallbacks(checkRunnable)
        main.removeCallbacks(firstCheckRunnable)
        scheduledFor = null
    }

    private fun requestFocus() {
        if (hasFocus) return
        hasFocus = true
        if (audioManager.requestAudioFocus(focusRequest) == AudioManager.AUDIOFOCUS_REQUEST_DELAYED) {
            main.post { listener.onFocusHold(true) }
        }
    }

    private fun abandonFocus() {
        if (!hasFocus) return
        hasFocus = false
        audioManager.abandonAudioFocusRequest(focusRequest)
    }

    private companion object {
        const val TAG = "MusicPlayer"
        const val SEEK_LEAD_MS = 250L
        const val FIRST_CHECK_MS = 1_500L
        const val CHECK_MS = 10_000L
        const val BIAS_STEP_MS = 30L
        const val MAX_BIAS_MS = 200L
        const val MAX_CORRECTIONS = 3
    }
}
