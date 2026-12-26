package com.interconn.moto.battery

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat

/**
 * Batería del teléfono y de los audífonos (design.md, D6). Android no tiene API pública para la
 * de los audífonos: se usa su aviso interno y una lectura por reflexión. Si algo falla, el nivel
 * queda en null ("no disponible") y el intercom sigue igual. Todo corre en el hilo principal.
 */
@SuppressLint("MissingPermission") // sin BLUETOOTH_CONNECT salta SecurityException, que se captura
class BatteryMonitor(context: Context, private val onChanged: (BatteryLevels) -> Unit) {

    private val appContext = context.applicationContext
    private val adapter = (appContext.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager?)?.adapter
    private val proxies = mutableMapOf<Int, BluetoothProfile>()
    private var started = false
    var levels = BatteryLevels()
        private set

    private val phoneReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) = readPhone(intent)
    }

    private val headsetReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            val level = BatteryLevels.valid(intent.getIntExtra(EXTRA_BATTERY_LEVEL, -1))
            if (level != null) set(levels.copy(headset = level)) else refreshHeadset()
        }
    }

    private val proxyListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            if (!started) {
                adapter?.closeProfileProxy(profile, proxy)
                return
            }
            proxies[profile] = proxy
            refreshHeadset()
        }

        override fun onServiceDisconnected(profile: Int) {
            proxies.remove(profile)
        }
    }

    fun start() {
        if (started) return
        started = true
        ContextCompat.registerReceiver(
            appContext, phoneReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED,
        )?.let(::readPhone)
        // Exportado: lo envía el proceso de Bluetooth, no el sistema. Es un aviso protegido,
        // así que otras apps no pueden falsificarlo.
        ContextCompat.registerReceiver(
            appContext, headsetReceiver, IntentFilter(ACTION_BATTERY_LEVEL_CHANGED), ContextCompat.RECEIVER_EXPORTED,
        )
        val profiles = buildList {
            add(BluetoothProfile.HEADSET)
            if (Build.VERSION.SDK_INT >= 33) add(BluetoothProfile.LE_AUDIO)
        }
        for (p in profiles) {
            try {
                adapter?.getProfileProxy(appContext, proxyListener, p)
            } catch (e: SecurityException) {
                Log.w(TAG, "Sin permiso Bluetooth: batería de audífonos no disponible")
            }
        }
    }

    fun stop() {
        if (!started) return
        started = false
        appContext.unregisterReceiver(phoneReceiver)
        appContext.unregisterReceiver(headsetReceiver)
        proxies.forEach { (profile, proxy) -> adapter?.closeProfileProxy(profile, proxy) }
        proxies.clear()
    }

    /** Vuelve a leer los audífonos (p. ej. al conectarse o desconectarse). */
    fun refreshHeadset() {
        if (!started) return
        val level = try {
            proxies.values.flatMap { it.connectedDevices }.firstNotNullOfOrNull(::readHeadset)
        } catch (e: SecurityException) {
            null
        }
        set(levels.copy(headset = level))
    }

    private fun readHeadset(device: BluetoothDevice): Int? = try {
        BatteryLevels.valid(BluetoothDevice::class.java.getMethod("getBatteryLevel").invoke(device) as? Int)
    } catch (e: ReflectiveOperationException) {
        Log.w(TAG, "Batería de audífonos no legible: ${e.cause ?: e}")
        null
    }

    private fun readPhone(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        set(levels.copy(phone = BatteryLevels.fromScale(level, scale)))
    }

    private fun set(new: BatteryLevels) {
        if (!started || new == levels) return
        levels = new
        Log.i(TAG, "Niveles: $new")
        onChanged(new)
    }

    private companion object {
        const val TAG = "BatteryMonitor"
        const val ACTION_BATTERY_LEVEL_CHANGED = "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
        const val EXTRA_BATTERY_LEVEL = "android.bluetooth.device.extra.BATTERY_LEVEL"
    }
}
