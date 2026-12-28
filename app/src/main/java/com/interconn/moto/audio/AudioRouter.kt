package com.interconn.moto.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat

/**
 * Enruta la voz del intercom (design.md, D4): modo comunicación y dispositivo explícito,
 * con prioridad LE Audio > Bluetooth HFP > audífonos con cable > teléfono.
 *
 * No pide foco de audio: la música de otras apps sigue sonando y el sistema la mezcla
 * en el canal de comunicación (spec voice-intercom, "Convivencia con la música local").
 */
class AudioRouter(private val context: Context, private val listener: Listener) {

    enum class Route(val isHeadset: Boolean) {
        LE_AUDIO(true), BLUETOOTH_SCO(true), WIRED(true), PHONE(false)
    }

    interface Listener {
        /** Llamado en el hilo principal cada vez que cambia la ruta efectiva. */
        fun onRouteChanged(route: Route)

        /**
         * El canal de voz Bluetooth se cerró con los audífonos aún conectados. Suele ser su botón,
         * que en modo llamada envía "colgar" (design.md, D5, vía 2).
         */
        fun onHeadsetAudioClosed(eventMs: Long)

        /** El canal de voz Bluetooth se abrió o se cerró, por cualquier motivo. */
        fun onHeadsetChannel(open: Boolean)
    }

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val handler = Handler(Looper.getMainLooper())
    private var started = false
    private var previousMode = AudioManager.MODE_NORMAL
    var route: Route = Route.PHONE
        private set

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) = scheduleApply()
        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) = scheduleApply()
    }

    private val applyRunnable = Runnable { apply() }

    private var scoConnected = false
    private val scoReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            val state = intent.getIntExtra(AudioManager.EXTRA_SCO_AUDIO_STATE, -1)
            Log.i(TAG, "Canal SCO: $state")
            if (state == AudioManager.SCO_AUDIO_STATE_CONNECTED) listener.onHeadsetChannel(true)
            if (state == AudioManager.SCO_AUDIO_STATE_DISCONNECTED) listener.onHeadsetChannel(false)
            if (state == AudioManager.SCO_AUDIO_STATE_CONNECTED) scoConnected = true
            if (state != AudioManager.SCO_AUDIO_STATE_DISCONNECTED || !scoConnected) return
            scoConnected = false
            val at = SystemClock.elapsedRealtime()
            // Esperar: si los audífonos se apagaron o entra una llamada, ya se sabrá.
            handler.postDelayed({
                if (started && !scoConnected && route == Route.BLUETOOTH_SCO && hasScoDevice()) {
                    listener.onHeadsetAudioClosed(at)
                }
            }, SCO_CLOSE_CHECK_MS)
        }
    }

    fun start() {
        if (started) return
        started = true
        previousMode = audioManager.mode
        audioManager.registerAudioDeviceCallback(deviceCallback, handler)
        ContextCompat.registerReceiver(
            context, scoReceiver, IntentFilter(AudioManager.ACTION_SCO_AUDIO_STATE_UPDATED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        apply(force = true)
    }

    private fun hasScoDevice() = if (Build.VERSION.SDK_INT >= 31) {
        audioManager.availableCommunicationDevices.any { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO }
    } else {
        audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO }
    }

    /** Reabre el canal de voz de los audífonos después de que su botón lo cerrara. */
    fun reopenHeadsetAudio() {
        if (!started) return
        // Sin soltarlo antes, Android cree que ya está seleccionado y no reabre el canal.
        if (Build.VERSION.SDK_INT >= 31) audioManager.clearCommunicationDevice()
        scheduleApply()
    }

    /** Vuelve a fijar modo y dispositivo (p. ej. tras una llamada telefónica, que los cambia). */
    fun reapply() {
        if (started) apply(force = true)
    }

    fun stop() {
        if (!started) return
        started = false
        handler.removeCallbacks(applyRunnable)
        context.unregisterReceiver(scoReceiver)
        scoConnected = false
        audioManager.unregisterAudioDeviceCallback(deviceCallback)
        if (Build.VERSION.SDK_INT >= 31) {
            audioManager.clearCommunicationDevice()
        } else {
            @Suppress("DEPRECATION")
            audioManager.stopBluetoothSco()
            @Suppress("DEPRECATION")
            audioManager.isBluetoothScoOn = false
        }
        audioManager.mode = previousMode
    }

    // Los eventos de dispositivos llegan en ráfagas al conectar audífonos: agruparlos.
    private fun scheduleApply() {
        handler.removeCallbacks(applyRunnable)
        handler.postDelayed(applyRunnable, 300)
    }

    private fun apply(force: Boolean = false) {
        if (!started) return
        audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
        val newRoute = if (Build.VERSION.SDK_INT >= 31) applyModern() else applyLegacy()
        if (newRoute != route || force) {
            Log.i(TAG, "Ruta de audio: $newRoute")
            route = newRoute
            listener.onRouteChanged(newRoute)
        }
    }

    private fun applyModern(): Route {
        if (Build.VERSION.SDK_INT < 31) return Route.PHONE
        val devices = audioManager.availableCommunicationDevices
        val preference = listOf(
            AudioDeviceInfo.TYPE_BLE_HEADSET to Route.LE_AUDIO,
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO to Route.BLUETOOTH_SCO,
            AudioDeviceInfo.TYPE_WIRED_HEADSET to Route.WIRED,
            AudioDeviceInfo.TYPE_USB_HEADSET to Route.WIRED,
            AudioDeviceInfo.TYPE_BUILTIN_EARPIECE to Route.PHONE,
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER to Route.PHONE,
        )
        for ((type, r) in preference) {
            val device = devices.firstOrNull { it.type == type } ?: continue
            if (audioManager.communicationDevice?.id != device.id) {
                if (!audioManager.setCommunicationDevice(device)) {
                    Log.w(TAG, "setCommunicationDevice rechazó $type")
                    continue
                }
            }
            return r
        }
        return Route.PHONE
    }

    @Suppress("DEPRECATION")
    private fun applyLegacy(): Route {
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val hasSco = outputs.any { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO }
        val hasWired = outputs.any {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET || it.type == AudioDeviceInfo.TYPE_USB_HEADSET
        }
        audioManager.isSpeakerphoneOn = false
        return if (hasSco) {
            audioManager.startBluetoothSco()
            audioManager.isBluetoothScoOn = true
            Route.BLUETOOTH_SCO
        } else {
            audioManager.stopBluetoothSco()
            audioManager.isBluetoothScoOn = false
            if (hasWired) Route.WIRED else Route.PHONE
        }
    }

    private companion object {
        const val TAG = "AudioRouter"
        const val SCO_CLOSE_CHECK_MS = 500L
    }
}
