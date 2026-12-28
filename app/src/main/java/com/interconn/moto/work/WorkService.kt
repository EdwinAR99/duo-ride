package com.interconn.moto.work

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.interconn.moto.R
import com.interconn.moto.ui.inAppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import kotlin.concurrent.thread

enum class WorkStatus { OFF, NO_WIFI, WAITING }

/**
 * Teléfono de la moto: pregunta cada poco al teléfono de trabajo, que es la puerta de enlace
 * de su punto de acceso, si tiene una captura que enviar (change modo-trabajo, D2 y D6).
 */
class WorkService : Service() {

    private class Target(val network: Network, val gateway: InetAddress)

    private lateinit var store: WorkStore
    private lateinit var captures: Captures
    private var reader: TextReader? = null
    private var wakeLock: PowerManager.WakeLock? = null
    @Volatile private var target: Target? = null
    private var worker: Thread? = null

    /** Protege [running] y el guardado: tras apagar no se escribe ninguna captura. */
    private val lock = Any()
    @Volatile private var running = false

    private var lastImage: ByteArray? = null
    private var lastImageMs = 0L

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onLinkPropertiesChanged(network: Network, properties: LinkProperties) {
            val gateway = properties.routes.firstOrNull { it.isDefaultRoute && it.gateway is Inet4Address }?.gateway
            if (gateway != null) setTarget(Target(network, gateway))
            else if (target?.network == network) setTarget(null)
        }

        override fun onLost(network: Network) {
            if (target?.network == network) setTarget(null)
        }
    }

    override fun onCreate() {
        super.onCreate()
        store = WorkStore.get(this)
        captures = Captures.get(this)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            turnOff()
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_LANGUAGE && running) {
            renewNotification()
            return START_STICKY
        }
        // Sin acción: Android lo reinicia tras cerrarlo.
        if (!running && !begin()) return START_NOT_STICKY
        return START_STICKY
    }

    private fun begin(): Boolean {
        try {
            ServiceCompat.startForeground(
                this, NOTIFICATION_ID, ongoingNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE,
            )
        } catch (e: IllegalStateException) {
            // Android 12+ puede impedirlo en segundo plano. Se retoma al abrir la app.
            Log.w(TAG, "No se pudo iniciar en segundo plano", e)
            stopSelf()
            return false
        }
        val key = store.config.value.key
        if (!store.config.value.active || key == null) {
            stopSelf()
            return false
        }
        running = true
        _status.value = WorkStatus.NO_WIFI
        reader = TextReader()
        holdCpu()
        getSystemService(ConnectivityManager::class.java).registerNetworkCallback(
            NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build(), networkCallback,
        )
        worker = thread(name = "work-poll", isDaemon = true) { poll(key) }
        return true
    }

    /** Con la pantalla apagada, sin esto el teléfono podría dormirse más de lo que espera el envío. */
    @SuppressLint("WakelockTimeout")
    private fun holdCpu() {
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "interconn:work").also { it.acquire() }
    }

    private fun setTarget(new: Target?) {
        target = new
        if (running) _status.value = if (new == null) WorkStatus.NO_WIFI else WorkStatus.WAITING
    }

    private fun poll(key: WorkKey) {
        while (running) {
            target?.let { tryReceive(it, key) }
            try {
                Thread.sleep(POLL_MS)
            } catch (_: InterruptedException) {
                return
            }
        }
    }

    private fun tryReceive(t: Target, key: WorkKey) {
        try {
            // Por la red Wi-Fi aunque el teléfono tenga datos móviles.
            val socket = t.network.socketFactory.createSocket()
            try {
                socket.connect(InetSocketAddress(t.gateway, WORK_PORT), CONNECT_TIMEOUT_MS)
            } catch (e: IOException) {
                socket.close()
                return // Lo normal: no hay nada que recibir.
            }
            ImageReceiver.receive(socket, key, ::store)
        } catch (e: IOException) {
            Log.w(TAG, "Recepción fallida: ${e.message}")
        }
    }

    private fun store(image: ByteArray) {
        // Si se perdió la confirmación, el otro teléfono repite el mismo envío.
        val now = SystemClock.elapsedRealtime()
        val repeated = now - lastImageMs < REPEAT_MS && lastImage?.contentEquals(image) == true
        val capture = synchronized(lock) {
            if (!running) throw IOException("Modo apagado")
            if (repeated) return
            captures.add(image)
        }
        lastImage = image
        lastImageMs = now
        reader?.read(capture.image) { lines ->
            captures.setLines(capture.id, lines)
            if (running) notifyCapture(capture.id)
        }
    }

    private fun turnOff() {
        synchronized(lock) { running = false }
        store.setActive(false)
        captures.clear()
        getSystemService(NotificationManager::class.java).cancel(CAPTURE_NOTIFICATION_ID)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        synchronized(lock) { running = false }
        worker?.let {
            it.interrupt()
            getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(networkCallback)
        }
        reader?.close()
        wakeLock?.release()
        _status.value = WorkStatus.OFF
        super.onDestroy()
    }

    // ------------------------------------------------------------------ notificaciones

    private fun openIntent(captureId: Long?): PendingIntent = PendingIntent.getActivity(
        this, if (captureId == null) 0 else 1,
        Intent(this, WorkActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .apply { captureId?.let { putExtra(WorkActivity.EXTRA_CAPTURE, it) } },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private val texts get() = inAppLanguage()

    /** Desde Android 13 el sistema avisa aquí del cambio de idioma. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        renewNotification()
    }

    private fun renewNotification() {
        if (running) getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, ongoingNotification())
    }

    private fun ongoingNotification(): Notification {
        channel(CHANNEL_ID, R.string.work_channel, NotificationManager.IMPORTANCE_LOW)
        val stop = PendingIntent.getService(
            this, 0, Intent(this, WorkService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_intercom)
            .setContentTitle(texts.getString(R.string.work_mode))
            .setContentText(texts.getString(R.string.work_notification))
            .setContentIntent(openIntent(null))
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, texts.getString(R.string.work_turn_off), stop)
            .build()
    }

    /** Avisa sin abrir la pantalla: taparía el mapa en marcha. */
    private fun notifyCapture(id: Long) {
        val capture = captures.list.value.firstOrNull { it.id == id } ?: return
        channel(CAPTURE_CHANNEL_ID, R.string.work_capture_channel, NotificationManager.IMPORTANCE_HIGH)
        val text = capture.suggested ?: when (capture.addresses.size) {
            0 -> texts.getString(R.string.work_capture_no_address)
            else -> texts.getString(R.string.work_capture_choose, capture.addresses.size)
        }
        getSystemService(NotificationManager::class.java).notify(
            CAPTURE_NOTIFICATION_ID,
            NotificationCompat.Builder(this, CAPTURE_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_navigation)
                .setContentTitle(texts.getString(R.string.work_capture_title))
                .setContentText(text)
                .setContentIntent(openIntent(id))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .build(),
        )
    }

    private fun channel(id: String, name: Int, importance: Int) =
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(id, texts.getString(name), importance))

    companion object {
        private const val TAG = "WorkService"
        private const val CHANNEL_ID = "work"
        private const val CAPTURE_CHANNEL_ID = "work_captures"
        private const val NOTIFICATION_ID = 2
        const val CAPTURE_NOTIFICATION_ID = 3
        private const val ACTION_STOP = "com.interconn.moto.WORK_STOP"
        private const val ACTION_LANGUAGE = "com.interconn.moto.WORK_LANGUAGE"
        private const val POLL_MS = 2_000L
        private const val CONNECT_TIMEOUT_MS = 2_000
        private const val REPEAT_MS = 60_000L

        private val _status = MutableStateFlow(WorkStatus.OFF)
        val status: StateFlow<WorkStatus> = _status.asStateFlow()

        /** Con la app en primer plano. */
        fun start(context: Context) {
            WorkStore.get(context).setActive(true)
            resume(context)
        }

        /** Vuelve a arrancar el servicio si el modo sigue activo y Android lo cerró. */
        fun resume(context: Context) {
            if (WorkStore.get(context).config.value.active) {
                ContextCompat.startForegroundService(context, Intent(context, WorkService::class.java))
            }
        }

        /** Renueva la notificación con el idioma elegido. */
        fun languageChanged(context: Context) {
            context.startService(Intent(context, WorkService::class.java).setAction(ACTION_LANGUAGE))
        }

        fun stop(context: Context) {
            context.startService(Intent(context, WorkService::class.java).setAction(ACTION_STOP))
        }
    }
}
