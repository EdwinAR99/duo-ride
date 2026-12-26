package com.interconn.moto.link

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pGroup
import android.net.wifi.p2p.WifiP2pInfo
import android.net.wifi.p2p.WifiP2pManager
import android.os.Build
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import com.interconn.moto.pairing.HostCredentials
import com.interconn.moto.pairing.PairingPayload

/**
 * Enlace por Wi-Fi Direct (design.md, D1). El anfitrión crea un grupo autónomo con
 * nombre y clave fijos durante la sesión, pidiendo la banda de 5 GHz para no chocar
 * con el Bluetooth de los audífonos; el invitado se une con esos datos sin diálogos.
 * El grupo P2P no sustituye la red con internet del invitado.
 *
 * Requiere el permiso NEARBY_WIFI_DEVICES (Android 13+) o ACCESS_FINE_LOCATION
 * (Android 10-12), que la Activity pide antes de iniciar el servicio.
 */
@SuppressLint("MissingPermission")
class WifiDirectLink(context: Context) : LocalLink {

    override var listener: LocalLink.Listener? = null

    private val appContext = context.applicationContext
    private val manager = appContext.getSystemService(Context.WIFI_P2P_SERVICE) as WifiP2pManager?
    private var channel: WifiP2pManager.Channel? = null

    private sealed interface Target {
        data class Host(val credentials: HostCredentials) : Target
        data class Guest(val payload: PairingPayload) : Target
    }

    private var target: Target? = null
    private var up = false
    private var lastInfo: LinkInfo? = null
    /** Se incrementa en cada intento o stop: los callbacks de intentos viejos se descartan. */
    private var generation = 0
    private var receiverRegistered = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            when (intent.action) {
                WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION -> {
                    val state = intent.getIntExtra(WifiP2pManager.EXTRA_WIFI_STATE, -1)
                    if (state == WifiP2pManager.WIFI_P2P_STATE_DISABLED) onP2pDisabled()
                }
                WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION -> {
                    @Suppress("DEPRECATION")
                    val info: WifiP2pInfo? = if (Build.VERSION.SDK_INT >= 33) {
                        intent.getParcelableExtra(WifiP2pManager.EXTRA_WIFI_P2P_INFO, WifiP2pInfo::class.java)
                    } else {
                        intent.getParcelableExtra(WifiP2pManager.EXTRA_WIFI_P2P_INFO)
                    }
                    onConnectionChanged(info)
                }
            }
        }
    }

    override fun startHost(credentials: HostCredentials) {
        val t = Target.Host(credentials)
        if (target == t && up) {
            lastInfo?.let { listener?.onLinkUp(it) }
            return
        }
        begin(t)
        createGroup(credentials, preferred5GHz = true, gen = generation)
    }

    override fun join(payload: PairingPayload) {
        val t = Target.Guest(payload)
        if (target == t && up) {
            lastInfo?.let { listener?.onLinkUp(it) }
            return
        }
        begin(t)
        val gen = generation
        val ch = channel ?: return
        // Salir de cualquier grupo viejo antes de unirse (ignorar el resultado).
        manager!!.removeGroup(ch, object : WifiP2pManager.ActionListener {
            override fun onSuccess() = connect(payload, gen)
            override fun onFailure(reason: Int) = connect(payload, gen)
        })
    }

    override fun stop() {
        generation++
        val ch = channel
        target = null
        up = false
        lastInfo = null
        if (ch != null && manager != null) {
            // Cerrar el canal solo cuando removeGroup termine, o se cancelaría.
            manager.removeGroup(ch, object : WifiP2pManager.ActionListener {
                override fun onSuccess() = ch.close()
                override fun onFailure(reason: Int) = ch.close()
            })
        }
        channel = null
        if (receiverRegistered) {
            appContext.unregisterReceiver(receiver)
            receiverRegistered = false
        }
    }

    // --- interno ---

    private fun begin(t: Target) {
        generation++
        target = t
        up = false
        lastInfo = null
        if (manager == null) {
            listener?.onLinkError("Este teléfono no soporta Wi-Fi Direct", fatal = true)
            return
        }
        if (channel == null) {
            channel = manager.initialize(appContext, Looper.getMainLooper()) {
                // El framework perdió el canal: se recrea en el siguiente intento.
                channel = null
                if (up) {
                    up = false
                    listener?.onLinkLost("Canal Wi-Fi Direct perdido")
                }
            }
        }
        if (!receiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION)
                addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION)
            }
            ContextCompat.registerReceiver(appContext, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            receiverRegistered = true
        }
    }

    private fun createGroup(credentials: HostCredentials, preferred5GHz: Boolean, gen: Int) {
        val ch = channel ?: return
        manager!!.removeGroup(ch, object : WifiP2pManager.ActionListener {
            override fun onSuccess() = doCreate()
            override fun onFailure(reason: Int) = doCreate()

            fun doCreate() {
                if (gen != generation) return
                val config = WifiP2pConfig.Builder()
                    .setNetworkName(credentials.ssid)
                    .setPassphrase(credentials.passphrase)
                    .setGroupOperatingBand(
                        if (preferred5GHz) WifiP2pConfig.GROUP_OWNER_BAND_5GHZ
                        else WifiP2pConfig.GROUP_OWNER_BAND_AUTO,
                    )
                    .build()
                manager.createGroup(ch, config, object : WifiP2pManager.ActionListener {
                    override fun onSuccess() {
                        Log.i(TAG, "Grupo solicitado (5 GHz preferido: $preferred5GHz)")
                        // La formación del grupo llega por WIFI_P2P_CONNECTION_CHANGED_ACTION.
                    }

                    override fun onFailure(reason: Int) {
                        if (gen != generation) return
                        if (preferred5GHz && reason != WifiP2pManager.P2P_UNSUPPORTED) {
                            Log.w(TAG, "5 GHz no disponible (${reasonText(reason)}), reintento en banda automática")
                            createGroup(credentials, preferred5GHz = false, gen = gen)
                        } else {
                            listener?.onLinkError(
                                "No se pudo crear el grupo: ${reasonText(reason)}",
                                fatal = reason == WifiP2pManager.P2P_UNSUPPORTED,
                            )
                        }
                    }
                })
            }
        })
    }

    private fun connect(payload: PairingPayload, gen: Int) {
        if (gen != generation) return
        val ch = channel ?: return
        val config = WifiP2pConfig.Builder()
            .setNetworkName(payload.ssid)
            .setPassphrase(payload.passphrase)
            .setGroupOperatingBand(WifiP2pConfig.GROUP_OWNER_BAND_AUTO)
            .build()
        manager!!.connect(ch, config, object : WifiP2pManager.ActionListener {
            override fun onSuccess() {
                Log.i(TAG, "Uniéndose a ${payload.ssid}")
            }

            override fun onFailure(reason: Int) {
                if (gen != generation) return
                listener?.onLinkError(
                    "No se pudo unir al grupo: ${reasonText(reason)}",
                    fatal = reason == WifiP2pManager.P2P_UNSUPPORTED,
                )
            }
        })
    }

    private fun onConnectionChanged(info: WifiP2pInfo?) {
        val t = target ?: return
        val formed = info?.groupFormed == true
        val roleOk = when (t) {
            is Target.Host -> info?.isGroupOwner == true
            is Target.Guest -> info?.isGroupOwner == false
        }
        if (formed && roleOk) {
            if (up) return
            val gen = generation
            val ch = channel ?: return
            manager!!.requestGroupInfo(ch) { group: WifiP2pGroup? ->
                if (gen != generation || target != t) return@requestGroupInfo
                if (group != null && group.networkName != expectedSsid(t)) {
                    Log.w(TAG, "Grupo inesperado: ${group.networkName}")
                    return@requestGroupInfo
                }
                val address = info?.groupOwnerAddress?.hostAddress
                    ?: (t as? Target.Guest)?.payload?.hostIp
                    ?: return@requestGroupInfo
                val freq = group?.frequency?.takeIf { it > 0 }
                val linkInfo = LinkInfo(address, freq)
                Log.i(TAG, "Enlace arriba: $linkInfo")
                up = true
                lastInfo = linkInfo
                listener?.onLinkUp(linkInfo)
            }
        } else if (!formed && up) {
            up = false
            lastInfo = null
            listener?.onLinkLost("Grupo Wi-Fi Direct desconectado")
        }
    }

    private fun onP2pDisabled() {
        if (target == null) return
        if (up) {
            up = false
            lastInfo = null
            listener?.onLinkLost("Wi-Fi apagado")
        } else {
            listener?.onLinkError("Wi-Fi apagado", fatal = false)
        }
    }

    private fun expectedSsid(t: Target) = when (t) {
        is Target.Host -> t.credentials.ssid
        is Target.Guest -> t.payload.ssid
    }

    private fun reasonText(reason: Int) = when (reason) {
        WifiP2pManager.P2P_UNSUPPORTED -> "Wi-Fi Direct no soportado"
        WifiP2pManager.BUSY -> "Wi-Fi ocupado"
        WifiP2pManager.ERROR -> "error interno"
        else -> "código $reason"
    }

    private companion object {
        const val TAG = "WifiDirectLink"
    }
}
