package com.interconn.moto.audio

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log

/**
 * Enruta la voz del intercom (design.md, D4): modo comunicación y dispositivo explícito,
 * con prioridad LE Audio > Bluetooth HFP > audífonos con cable > teléfono.
 *
 * No pide foco de audio: la música de otras apps sigue sonando y el sistema la mezcla
 * en el canal de comunicación (spec voice-intercom, "Convivencia con la música local").
 */
class AudioRouter(context: Context, private val listener: Listener) {

    enum class Route(val isHeadset: Boolean) {
        LE_AUDIO(true), BLUETOOTH_SCO(true), WIRED(true), PHONE(false)
    }

    interface Listener {
        /** Llamado en el hilo principal cada vez que cambia la ruta efectiva. */
        fun onRouteChanged(route: Route)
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

    fun start() {
        if (started) return
        started = true
        previousMode = audioManager.mode
        audioManager.registerAudioDeviceCallback(deviceCallback, handler)
        apply(force = true)
    }

    /** Vuelve a fijar modo y dispositivo (p. ej. tras una llamada telefónica, que los cambia). */
    fun reapply() {
        if (started) apply(force = true)
    }

    fun stop() {
        if (!started) return
        started = false
        handler.removeCallbacks(applyRunnable)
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
    }
}
