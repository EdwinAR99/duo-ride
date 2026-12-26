package com.interconn.moto.audio

import android.content.Context
import android.os.Build
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import android.util.Log
import androidx.core.content.ContextCompat

/**
 * Detecta llamadas telefónicas reales para ceder el audio (spec voice-intercom,
 * "Llamadas telefónicas entrantes"). Necesita READ_PHONE_STATE en Android 12+;
 * sin ese permiso no detecta nada y el intercom simplemente no se pausa.
 */
class CallMonitor(context: Context, private val onInCallChanged: (inCall: Boolean) -> Unit) {

    private val appContext = context.applicationContext
    private val telephony = appContext.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager?
    private var inCall = false
    // Campos separados: en Android 10-11 no existe la clase TelephonyCallback y no se puede ni comprobar con `is`.
    private var modernCallback: Any? = null
    private var legacyListener: PhoneStateListener? = null

    fun start() {
        val tm = telephony ?: return
        try {
            if (Build.VERSION.SDK_INT >= 31) {
                val cb = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
                    override fun onCallStateChanged(state: Int) = update(state)
                }
                tm.registerTelephonyCallback(ContextCompat.getMainExecutor(appContext), cb)
                modernCallback = cb
            } else {
                @Suppress("DEPRECATION")
                val listener = object : PhoneStateListener() {
                    @Deprecated("Deprecated in Java")
                    override fun onCallStateChanged(state: Int, phoneNumber: String?) = update(state)
                }
                @Suppress("DEPRECATION")
                tm.listen(listener, PhoneStateListener.LISTEN_CALL_STATE)
                legacyListener = listener
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Sin permiso de estado del teléfono: no se detectarán llamadas")
        }
    }

    fun stop() {
        val tm = telephony ?: return
        if (Build.VERSION.SDK_INT >= 31) {
            (modernCallback as? TelephonyCallback)?.let { tm.unregisterTelephonyCallback(it) }
        }
        @Suppress("DEPRECATION")
        legacyListener?.let { tm.listen(it, PhoneStateListener.LISTEN_NONE) }
        modernCallback = null
        legacyListener = null
        inCall = false
    }

    private fun update(state: Int) {
        // Sonando o descolgado cuentan como "en llamada": al sonar ya conviene callar el intercom.
        val now = state != TelephonyManager.CALL_STATE_IDLE
        if (now != inCall) {
            inCall = now
            onInCallChanged(now)
        }
    }

    private companion object {
        const val TAG = "CallMonitor"
    }
}
