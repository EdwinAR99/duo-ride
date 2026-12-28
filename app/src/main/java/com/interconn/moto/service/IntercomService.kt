package com.interconn.moto.service

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import com.interconn.moto.BuildConfig
import com.interconn.moto.MainActivity
import com.interconn.moto.R
import com.interconn.moto.audio.AudioRouter
import com.interconn.moto.audio.CallMonitor
import com.interconn.moto.audio.HeadsetButton
import com.interconn.moto.audio.HeadsetPressFilter
import com.interconn.moto.audio.MicGate
import com.interconn.moto.audio.Tones
import com.interconn.moto.audio.micShouldRecord
import com.interconn.moto.battery.BatteryAlert
import com.interconn.moto.battery.BatteryLevels
import com.interconn.moto.battery.BatteryMonitor
import com.interconn.moto.diag.DiagEvent
import com.interconn.moto.diag.DiagLog
import com.interconn.moto.diag.LevelMeter
import com.interconn.moto.link.LinkInfo
import com.interconn.moto.link.LocalLink
import com.interconn.moto.link.WifiDirectLink
import com.interconn.moto.music.MusicCommand
import com.interconn.moto.music.MusicController
import com.interconn.moto.music.MusicUi
import com.interconn.moto.music.Side
import com.interconn.moto.pairing.HostCredentials
import com.interconn.moto.pairing.PairingPayload
import com.interconn.moto.rtc.RtcEngine
import com.interconn.moto.rtc.RtcSession
import com.interconn.moto.session.SessionEffect
import com.interconn.moto.session.SessionEvent
import com.interconn.moto.session.SessionState
import com.interconn.moto.session.SessionStateMachine
import com.interconn.moto.signaling.SignalingClient
import com.interconn.moto.signaling.SignalingConnection
import com.interconn.moto.signaling.SignalingMessage
import com.interconn.moto.signaling.SignalingServer
import com.interconn.moto.stream.StreamCommand
import com.interconn.moto.stream.StreamController
import com.interconn.moto.stream.StreamUi
import com.interconn.moto.ui.UiText
import com.interconn.moto.ui.inAppLanguage
import com.interconn.moto.ui.uiText
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.webrtc.IceCandidate
import org.webrtc.PeerConnection
import org.webrtc.SessionDescription
import java.io.IOException
import java.util.concurrent.Executors
import kotlin.concurrent.thread

/**
 * Dueño único de la sesión (design.md, D5): enlace, canal de control, PeerConnection y audio.
 * Corre como Foreground Service de tipo micrófono para seguir con la pantalla apagada.
 * Toda la lógica corre en el hilo principal; los callbacks de red y WebRTC se pasan a él.
 */
class IntercomService : Service() {

    private val main = Handler(Looper.getMainLooper())
    /** Escrituras de red fuera del hilo principal, en orden. */
    private val sendExecutor = Executors.newSingleThreadExecutor()

    private var role: Role? = null
    private var hostCredentials: HostCredentials? = null
    private var guestPayload: PairingPayload? = null
    private var linkInfo: LinkInfo? = null

    private var link: LocalLink? = null
    private var server: SignalingServer? = null
    private var connection: SignalingConnection? = null
    private var engine: RtcEngine? = null
    private var rtc: RtcSession? = null
    private var audioRouter: AudioRouter? = null
    private var callMonitor: CallMonitor? = null
    private var tones: Tones? = null
    private var music: MusicController? = null
    private var stream: StreamController? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null

    private var state: SessionState = SessionState.Idle
    /** Se incrementa en cada ResetTransport: descarta callbacks de transportes viejos. */
    private var transportGeneration = 0
    private var everConnected = false
    private var hadHeadset = false
    private var userMuted = false
    private var autoMuted = false
    private var inCall = false
    private var peer: PeerStatus? = null
    private var pendingMessage: UiText? = null

    private val scope = MainScope()
    private var settings = IntercomSettings()
    private var batteryMonitor: BatteryMonitor? = null
    private var phoneAlert = BatteryAlert()
    private var headsetAlert = BatteryAlert()
    private var headsetButton: HeadsetButton? = null
    private var pressFilter = HeadsetPressFilter()
    private var callEndedMs: Long? = null
    private var connectedAtMs = 0L
    private var shownNotification: Any? = null

    /** La usa solo el hilo de captura; los cambios pasan al principal como [voiceDetected]. */
    private val micGate = MicGate(IntercomStore.micMeter)
    private var voiceDetected = false

    private val timer = Runnable { dispatch(SessionEvent.TimerElapsed) }

    private lateinit var diag: DiagLog
    /** Niveles del micrófono: los suma el hilo de captura y los recoge el resumen. */
    private val micLevels = LevelMeter()
    private var loggedMic: DiagEvent.Mic? = null

    /** Anota un resumen de red y de niveles cada 10 s mientras hay conexión (voz-fiable, D1). */
    private var lastStats: RtcSession.AudioStats? = null
    private val statsLogger = object : Runnable {
        override fun run() {
            if (state != SessionState.Connected) {
                lastStats = null
                return
            }
            val gen = transportGeneration
            rtc?.fetchAudioStats { stats -> main.post { if (gen == transportGeneration) logSummary(stats) } }
            main.postDelayed(this, STATS_INTERVAL_MS)
        }
    }

    /** Eventos que llegan mientras se ejecutan efectos (p. ej. un enlace que responde al instante). */
    private val eventQueue = ArrayDeque<SessionEvent>()
    private var dispatching = false
    /** true mientras se cierra una sesión para abrir otra: no detener el servicio. */
    private var restarting = false

    override fun onCreate() {
        super.onCreate()
        diag = DiagLog.get(this)
        val store = SettingsStore.get(this)
        applySettings(store.settings.value)
        scope.launch { store.settings.collect { applySettings(it) } }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_HOST -> begin(Role.HOST, null)
            ACTION_JOIN -> {
                val payload = intent.getStringExtra(EXTRA_PAYLOAD)?.let { PairingPayload.decode(it) }
                if (payload == null) {
                    if (state == SessionState.Idle) stopSelf()
                } else {
                    begin(Role.GUEST, payload)
                }
            }
            ACTION_TOGGLE_MUTE -> if (state != SessionState.Idle) toggleMute()
            ACTION_LANGUAGE -> if (state != SessionState.Idle) publish() else stopSelf()
            ACTION_RETRY -> if (state == SessionState.Failed) {
                pendingMessage = null
                dispatch(SessionEvent.Start)
            }
            ACTION_MUSIC_TOGGLE ->
                if (stream?.ui?.live == true) stream?.control(StreamCommand.TOGGLE) else music?.togglePlay()
            ACTION_MUSIC_ADD -> music?.add(
                IntentCompat.getParcelableArrayListExtra(intent, EXTRA_URIS, Uri::class.java).orEmpty(),
            )
            ACTION_MUSIC -> MusicCommand.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA_COMMAND) }
                ?.let { onMusicCommand(it, intent.getStringExtra(EXTRA_TRACK)) }
            ACTION_STREAM_START -> startStream(IntentCompat.getParcelableExtra(intent, EXTRA_PROJECTION, Intent::class.java))
            ACTION_STREAM_STOP -> stream?.stopSending()
            ACTION_STOP -> endSession(notifyPeer = true, message = null)
            else -> if (state == SessionState.Idle) stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        if (state != SessionState.Idle) dispatch(SessionEvent.Stop)
        scope.cancel()
        sendExecutor.shutdown()
        super.onDestroy()
    }

    // ------------------------------------------------------------------ inicio / fin

    private fun begin(newRole: Role, payload: PairingPayload?) {
        if (state != SessionState.Idle) {
            if (newRole == role && (newRole == Role.HOST || payload == guestPayload)) return
            restarting = true
            send(SignalingMessage.Bye)
            dispatch(SessionEvent.Stop)
            restarting = false
        }
        // Obligatorio en los primeros segundos y con la app en primer plano (Android 14+).
        ServiceCompat.startForeground(
            this, NOTIFICATION_ID, buildNotification(IntercomUiState(role = newRole)),
            // El tipo "microphone" existe desde Android 11; en Android 10 se usan los tipos del manifiesto.
            if (Build.VERSION.SDK_INT >= 30) ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            else ServiceInfo.FOREGROUND_SERVICE_TYPE_MANIFEST,
        )
        role = newRole
        guestPayload = payload
        hostCredentials = if (newRole == Role.HOST) HostCredentials.generate() else null
        everConnected = false
        hadHeadset = false
        userMuted = false
        autoMuted = false
        inCall = false
        peer = null
        pendingMessage = null
        linkInfo = null
        callEndedMs = null
        shownNotification = null
        voiceDetected = false
        loggedMic = null
        diag.add(DiagEvent.SessionStart(newRole == Role.HOST, BuildConfig.VERSION_CODE, Build.VERSION.SDK_INT))
        diag.add(DiagEvent.Settings(settings.voiceActivation, settings.sensitivity))
        phoneAlert = BatteryAlert()
        headsetAlert = BatteryAlert()
        pressFilter = HeadsetPressFilter()

        tones = Tones()
        engine = RtcEngine(this, onMicBlock = ::onMicBlock)
        batteryMonitor = BatteryMonitor(this, ::onBatteryChanged).also { it.start() }
        music = MusicController(
            this,
            side = if (newRole == Role.HOST) Side.HOST else Side.GUEST,
            secret = hostCredentials?.sessionSecret ?: payload!!.sessionSecret,
            hostAddress = { linkInfo?.hostAddress ?: guestPayload?.hostIp },
            send = ::send,
            onChanged = { if (state != SessionState.Idle) publish() },
        ).also {
            it.start()
            it.setVolume(settings.musicVolume)
        }
        stream = StreamController(
            this,
            side = if (newRole == Role.HOST) Side.HOST else Side.GUEST,
            secret = hostCredentials?.sessionSecret ?: payload!!.sessionSecret,
            hostAddress = { linkInfo?.hostAddress ?: guestPayload?.hostIp },
            send = ::send,
            controlMusicApp = ::controlMusicApp,
            onChanged = { if (state != SessionState.Idle) publish() },
        ).also {
            it.start()
            it.setVolume(settings.musicVolume)
        }
        audioRouter = AudioRouter(this, routeListener).also { it.start() }
        callMonitor = CallMonitor(this) { onInCallChanged(it) }.also { it.start() }
        link = WifiDirectLink(this).also { it.listener = linkListener }

        if (newRole == Role.HOST) {
            val s = SignalingServer(PairingPayload.DEFAULT_PORT, hostCredentials!!.sessionSecret, serverListener)
            try {
                s.start()
                server = s
            } catch (e: IOException) {
                Log.e(TAG, "No se pudo abrir el puerto de señalización", e)
                endSession(notifyPeer = false, message = uiText(R.string.error_port, PairingPayload.DEFAULT_PORT.toString()))
                return
            }
        }
        dispatch(SessionEvent.Start)
        updateHeadsetButton()
    }

    private fun endSession(notifyPeer: Boolean, message: UiText?) {
        if (notifyPeer) send(SignalingMessage.Bye)
        pendingMessage = message
        dispatch(SessionEvent.Stop)
    }

    /** Siguiente y anterior sin canción concreta controlan lo que esté sonando: transmisión o archivos. */
    private fun onMusicCommand(command: MusicCommand, trackId: String?) {
        val live = when (command) {
            MusicCommand.NEXT -> StreamCommand.NEXT
            MusicCommand.PREVIOUS -> StreamCommand.PREVIOUS
            else -> null
        }
        if (live != null && trackId == null && stream?.ui?.live == true) stream?.control(live)
        else music?.command(command, trackId)
    }

    /** Envía la tecla multimedia a la app de música de este teléfono, como harían unos audífonos. */
    private fun controlMusicApp(command: StreamCommand) {
        Log.i(TAG, "Control de la app de música: $command")
        val code = when (command) {
            StreamCommand.TOGGLE -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
            StreamCommand.NEXT -> KeyEvent.KEYCODE_MEDIA_NEXT
            StreamCommand.PREVIOUS -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
        }
        // Con "Silenciar con los audífonos" activo, la tecla volvería a esta app: apartarse un momento.
        headsetButton?.stop()
        headsetButton = null
        val audio = getSystemService(AudioManager::class.java)
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
        main.removeCallbacks(restoreHeadsetButton)
        main.postDelayed(restoreHeadsetButton, RESTORE_BUTTON_MS)
    }

    private val restoreHeadsetButton = Runnable { updateHeadsetButton() }

    /** [permission] es la respuesta al aviso de captura del sistema, válida para una sola vez. */
    private fun startStream(permission: Intent?) {
        val s = stream ?: return
        if (permission == null || !s.canStart()) return
        try {
            // Android 14+: el tipo "mediaProjection" tiene que estar activo antes de pedir la captura.
            // Se queda hasta terminar la sesión (design.md de transmitir-audio, D6).
            ServiceCompat.startForeground(
                this, NOTIFICATION_ID, buildNotification(IntercomStore.state.value),
                if (Build.VERSION.SDK_INT >= 30) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE or ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                } else {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                },
            )
            val projection = getSystemService(MediaProjectionManager::class.java)
                .getMediaProjection(Activity.RESULT_OK, permission)
            if (projection == null) {
                s.fail(uiText(R.string.stream_denied))
                return
            }
            if (music?.ui?.state?.playing == true) music?.command(MusicCommand.PAUSE)
            s.startSending(projection)
        } catch (e: RuntimeException) {
            // SecurityException o ForegroundServiceStartNotAllowedException: la voz sigue igual.
            Log.w(TAG, "No se pudo empezar a transmitir", e)
            s.fail(uiText(R.string.stream_denied))
        }
    }

    // ------------------------------------------------------------------ máquina de estados

    private fun dispatch(event: SessionEvent) {
        check(Looper.myLooper() == Looper.getMainLooper())
        eventQueue.addLast(event)
        if (dispatching) return
        dispatching = true
        try {
            while (eventQueue.isNotEmpty()) process(eventQueue.removeFirst())
        } finally {
            dispatching = false
        }
    }

    private fun process(event: SessionEvent) {
        val transition = SessionStateMachine.reduce(state, event, SystemClock.elapsedRealtime())
        if (transition.state != state) Log.i(TAG, "$state --$event--> ${transition.state}")
        // Sin cambio de estado, el temporizador no aporta nada.
        if (transition.state != state || event != SessionEvent.TimerElapsed) {
            diag.add(DiagEvent.state(state, transition.state, event))
        }
        val wasConnected = state == SessionState.Connected
        state = transition.state
        if (state == SessionState.Connected && !wasConnected) {
            connectedAtMs = SystemClock.elapsedRealtime()
            lastStats = null
            micLevels.take()
            main.removeCallbacks(statsLogger)
            main.postDelayed(statsLogger, STATS_INTERVAL_MS)
        }
        transition.effects.forEach(::run)
        if (state != SessionState.Idle) publish()
    }

    private fun run(effect: SessionEffect) {
        when (effect) {
            SessionEffect.BringUpLink -> {
                acquireLocks()
                when (role) {
                    Role.HOST -> link?.startHost(hostCredentials!!)
                    Role.GUEST -> link?.join(guestPayload!!)
                    null -> Unit
                }
            }
            SessionEffect.OpenSignaling -> openSignaling()
            SessionEffect.Negotiate -> negotiate()
            SessionEffect.IceRestart -> rtc?.restartIce()
            SessionEffect.ResetTransport -> resetTransport()
            is SessionEffect.ScheduleTimer -> {
                main.removeCallbacks(timer)
                main.postDelayed(timer, effect.delayMs)
            }
            SessionEffect.CancelTimer -> main.removeCallbacks(timer)
            SessionEffect.PlayLostTone -> tones?.playDisconnected()
            SessionEffect.PlayRecoveredTone -> tones?.playConnected()
            is SessionEffect.NotifyFailed -> {
                pendingMessage = when {
                    !effect.wasConnected && role == Role.GUEST -> uiText(R.string.error_host_not_found)
                    !everConnected -> uiText(R.string.error_peer_never_joined)
                    else -> uiText(R.string.error_reconnect)
                }
                // Sin conexión no hace falta mantener el teléfono despierto.
                releaseLocks()
            }
            SessionEffect.ReleaseAll -> releaseAll()
        }
    }

    private fun logSummary(stats: RtcSession.AudioStats) {
        val levels = micLevels.take()
        val last = lastStats
        lastStats = stats
        if (last == null) return
        // Una negociación nueva pone los contadores a cero.
        fun grown(value: (RtcSession.AudioStats) -> Long) = (value(stats) - value(last)).coerceAtLeast(0)
        fun kbps(bytes: Long) = bytes * 8.0 / STATS_INTERVAL_MS
        val lost = grown { it.packetsLost }
        val expected = lost + grown { it.packetsReceived }
        diag.add(
            DiagEvent.Summary(
                voiceDb = levels?.voiceDb,
                noiseDb = levels?.noiseDb,
                sentKbps = kbps(grown { it.sentBytes }),
                receivedKbps = kbps(grown { it.receivedBytes }),
                lostPercent = if (expected == 0L) 0.0 else lost * 100.0 / expected,
                jitterMs = stats.jitterMs,
                roundTripMs = stats.roundTripMs,
                // WebRTC cuenta las muestras de Opus a 48 kHz.
                concealedMs = (grown { it.concealedSamples } / 48).toInt(),
            ),
        )
    }

    private fun openSignaling() {
        when (role) {
            Role.HOST -> if (connection?.isOpen == true) {
                // El invitado ya estaba conectado (p. ej. el grupo se recreó sin cortar el socket).
                dispatch(SessionEvent.SignalingReady)
            } else {
                dispatch(SessionEvent.WaitingForPeer)
            }
            Role.GUEST -> connectAsGuest()
            null -> Unit
        }
    }

    private fun connectAsGuest() {
        val payload = guestPayload ?: return
        val host = linkInfo?.hostAddress ?: payload.hostIp
        val gen = transportGeneration
        thread(name = "signaling-connect", isDaemon = true) {
            val result = SignalingClient.connect(host, payload.port, payload.sessionSecret)
            main.post {
                if (gen != transportGeneration || state == SessionState.Idle) {
                    (result as? SignalingClient.Result.Connected)?.connection?.close()
                    return@post
                }
                when (result) {
                    is SignalingClient.Result.Connected -> {
                        connection = result.connection
                        LastPartnerStore(this).save(payload)
                        // Primero crear la PeerConnection (Negotiate) y luego arrancar el lector,
                        // para que la oferta del anfitrión no llegue antes que la sesión.
                        dispatch(SessionEvent.SignalingReady)
                        sendPeerState()
                        music?.onPeerConnected()
                        stream?.onPeerConnected()
                        result.connection.start(connectionListener)
                    }
                    SignalingClient.Result.Rejected -> endSession(
                        notifyPeer = false,
                        message = uiText(if (everConnected) R.string.error_new_session else R.string.error_old_qr),
                    )
                    is SignalingClient.Result.Failed -> {
                        Log.w(TAG, "Canal de control: ${result.error.message}")
                        dispatch(SessionEvent.LinkAttemptFailed)
                    }
                }
            }
        }
    }

    private fun negotiate() {
        val e = engine ?: return
        rtc?.close()
        val gen = transportGeneration
        val session = RtcSession(e, isOfferer = role == Role.HOST, listener = object : RtcSession.Listener {
            override fun onLocalDescription(sdp: SessionDescription) {
                main.post {
                    if (gen != transportGeneration) return@post
                    send(
                        if (sdp.type == SessionDescription.Type.OFFER) SignalingMessage.Offer(sdp.description)
                        else SignalingMessage.Answer(sdp.description),
                    )
                }
            }

            override fun onLocalCandidate(candidate: IceCandidate) {
                main.post {
                    if (gen != transportGeneration) return@post
                    send(SignalingMessage.Candidate(candidate.sdpMid, candidate.sdpMLineIndex, candidate.sdp))
                }
            }

            override fun onIceState(state: PeerConnection.IceConnectionState) {
                diag.add(DiagEvent.Ice(state))
                main.post {
                    if (gen != transportGeneration) return@post
                    when (state) {
                        PeerConnection.IceConnectionState.CONNECTED,
                        PeerConnection.IceConnectionState.COMPLETED -> {
                            everConnected = true
                            dispatch(SessionEvent.IceConnected)
                        }
                        PeerConnection.IceConnectionState.DISCONNECTED -> dispatch(SessionEvent.IceDisconnected)
                        PeerConnection.IceConnectionState.FAILED -> dispatch(SessionEvent.IceFailed)
                        else -> Unit
                    }
                }
            }

            override fun onRemoteTrack() {
                main.post { if (gen == transportGeneration) applyMedia() }
            }

            override fun onError(message: String) {
                main.post { if (gen == transportGeneration) dispatch(SessionEvent.IceFailed) }
            }
        })
        rtc = session
        applyMedia()
        session.start()
    }

    private fun resetTransport() {
        transportGeneration++
        rtc?.close()
        rtc = null
        if (role == Role.HOST) server?.dropCurrent() else connection?.close()
        connection = null
        peer = null
        music?.onPeerDisconnected()
        stream?.onPeerDisconnected()
    }

    private fun releaseAll() {
        main.removeCallbacks(timer)
        main.removeCallbacks(statsLogger)
        eventQueue.clear()
        transportGeneration++
        rtc?.close()
        rtc = null
        // Cerrar los sockets por la cola de envíos, después de un posible Bye pendiente.
        val conn = connection
        val srv = server
        sendExecutor.execute {
            conn?.close()
            srv?.stop()
        }
        connection = null
        server = null
        link?.stop()
        link = null
        music?.release()
        music = null
        stream?.release()
        stream = null
        engine?.dispose()
        engine = null
        audioRouter?.stop()
        audioRouter = null
        headsetButton?.stop()
        headsetButton = null
        batteryMonitor?.stop()
        batteryMonitor = null
        callMonitor?.stop()
        callMonitor = null
        tones?.release()
        tones = null
        releaseLocks()
        val message = pendingMessage
        IntercomStore.update { IntercomUiState(role = role, message = message) }
        role = null
        if (!restarting) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    // ------------------------------------------------------------------ mensajes

    private fun send(message: SignalingMessage) {
        val conn = connection ?: return
        sendExecutor.execute { conn.send(message) }
    }

    private fun sendPeerState() {
        send(
            SignalingMessage.PeerState(
                muted = userMuted || autoMuted,
                inCall = inCall,
                noHeadset = audioRouter?.route?.isHeadset == false,
                phoneBattery = batteryMonitor?.levels?.phone,
                headsetBattery = batteryMonitor?.levels?.headset,
                music = true,
                stream = true,
                version = BuildConfig.VERSION_CODE,
            ),
        )
    }

    private fun handleMessage(message: SignalingMessage) {
        when (message) {
            is SignalingMessage.Offer -> rtc?.onRemoteOffer(message.sdp)
            is SignalingMessage.Answer -> rtc?.onRemoteAnswer(message.sdp)
            is SignalingMessage.Candidate ->
                rtc?.onRemoteCandidate(IceCandidate(message.sdpMid, message.sdpMLineIndex, message.candidate))
            is SignalingMessage.PeerState -> {
                music?.onPeerSupports(message.music)
                stream?.onPeerSupports(message.stream)
                peer = PeerStatus(
                    message.muted, message.inCall, message.noHeadset,
                    BatteryLevels(message.phoneBattery, message.headsetBattery),
                    message.version,
                )
                publish()
            }
            SignalingMessage.Bye -> endSession(notifyPeer = false, message = uiText(R.string.peer_ended))
            is SignalingMessage.Music -> music?.onMessage(message) ?: Unit
            is SignalingMessage.Stream -> stream?.onMessage(message) ?: Unit
            is SignalingMessage.Hello, SignalingMessage.Welcome -> Unit
        }
    }

    private val connectionListener = object : SignalingConnection.Listener {
        override fun onMessage(connection: SignalingConnection, message: SignalingMessage) {
            main.post { if (connection === this@IntercomService.connection) handleMessage(message) }
        }

        override fun onClosed(connection: SignalingConnection) {
            main.post {
                if (connection === this@IntercomService.connection) {
                    this@IntercomService.connection = null
                    music?.onPeerDisconnected()
                    stream?.onPeerDisconnected()
                    dispatch(SessionEvent.SignalingLost)
                }
            }
        }
    }

    private val serverListener = object : SignalingServer.Listener {
        override fun onPeerConnected(connection: SignalingConnection) {
            main.post {
                if (state == SessionState.Idle) return@post
                this@IntercomService.connection = connection
                dispatch(SessionEvent.SignalingReady)
                sendPeerState()
                music?.onPeerConnected()
                stream?.onPeerConnected()
            }
        }

        override fun onMessage(connection: SignalingConnection, message: SignalingMessage) =
            connectionListener.onMessage(connection, message)

        override fun onPeerDisconnected(connection: SignalingConnection) =
            connectionListener.onClosed(connection)

        override fun onRejected(remote: String) {
            Log.w(TAG, "Conexión rechazada de $remote (secreto incorrecto)")
        }
    }

    // ------------------------------------------------------------------ enlace y audio

    private val linkListener = object : LocalLink.Listener {
        override fun onLinkUp(info: LinkInfo) {
            linkInfo = info
            dispatch(SessionEvent.LinkUp)
        }

        override fun onLinkLost(reason: String) {
            Log.w(TAG, "Enlace perdido: $reason")
            dispatch(SessionEvent.LinkLost)
        }

        override fun onLinkError(reason: String, fatal: Boolean) {
            Log.w(TAG, "Error de enlace: $reason (fatal=$fatal)")
            // El único error sin arreglo es que el teléfono no tenga Wi-Fi Direct.
            if (fatal) endSession(notifyPeer = false, message = uiText(R.string.error_no_wifi_direct))
            else dispatch(SessionEvent.LinkAttemptFailed)
        }
    }

    private val routeListener = object : AudioRouter.Listener {
        override fun onHeadsetChannel(open: Boolean) = diag.add(DiagEvent.HeadsetChannel(open))

        override fun onRouteChanged(route: AudioRouter.Route) {
            diag.add(DiagEvent.Route(route))
            if (route.isHeadset) {
                hadHeadset = true
                autoMuted = false
            } else if (hadHeadset) {
                // Audífonos perdidos a mitad de sesión: silenciar el mic del teléfono (va en el
                // bolsillo, solo captaría viento) hasta que vuelvan (spec link-recovery).
                autoMuted = true
            }
            batteryMonitor?.refreshHeadset()
            applyMedia()
            sendPeerState()
            publish()
        }

        override fun onHeadsetAudioClosed(eventMs: Long) {
            // Sin voz en curso (esperando al compañero), Android cierra el canal por su cuenta y lo
            // reabre al conectar: no es una pulsación ni hay nada que restablecer.
            if (!settings.headsetButton || inCall || !connectedAt(eventMs)) return
            onHeadsetPress(eventMs)
            audioRouter?.reopenHeadsetAudio()
        }
    }

    // ------------------------------------------------------------------ ajustes, voz y baterías

    private fun applySettings(new: IntercomSettings) {
        val voiceChanged = new.voiceActivation != settings.voiceActivation || new.sensitivity != settings.sensitivity
        if (voiceChanged && state != SessionState.Idle) {
            diag.add(DiagEvent.Settings(new.voiceActivation, new.sensitivity))
        }
        settings = new
        micGate.sensitivity = new.sensitivity
        micGate.voiceActivation = new.voiceActivation
        updateHeadsetButton()
        music?.setVolume(new.musicVolume)
        stream?.setVolume(new.musicVolume)
        applyMedia()
        if (state != SessionState.Idle) publish()
    }

    /** Hilo de audio: decide si el bloque se transmite y avisa al principal cuando cambia la puerta. */
    private fun onMicBlock(levelDb: Double, blockMs: Int): Boolean {
        micLevels.add(levelDb)
        val wasOpen = micGate.isOpen
        val sent = micGate.process(levelDb, blockMs, SystemClock.elapsedRealtime())
        val open = micGate.isOpen
        if (open != wasOpen) {
            main.post {
                voiceDetected = open
                if (state != SessionState.Idle) {
                    diag.add(DiagEvent.Gate(open))
                    publish()
                }
            }
        }
        return sent
    }

    private fun onBatteryChanged(levels: BatteryLevels) {
        // Evaluar los dos: cada aviso lleva su propia cuenta.
        val phoneLow = phoneAlert.update(levels.phone)
        val headsetLow = headsetAlert.update(levels.headset)
        if (phoneLow || headsetLow) tones?.playLowBattery()
        sendPeerState()
        if (state != SessionState.Idle) publish()
    }

    private fun updateHeadsetButton() {
        if (settings.headsetButton && state != SessionState.Idle) {
            if (headsetButton == null) headsetButton = HeadsetButton(this, ::onHeadsetPress).also { it.start() }
        } else {
            headsetButton?.stop()
            headsetButton = null
        }
    }

    /** El evento ocurrió con la sesión ya conectada (los cierres del canal se procesan con retraso). */
    private fun connectedAt(eventMs: Long) = state == SessionState.Connected && eventMs >= connectedAtMs

    private fun onHeadsetPress(eventMs: Long) {
        val accepted = pressFilter.accept(
            eventMs, settings.headsetButton, connectedAt(eventMs), inCall, callEndedMs,
        )
        Log.i(TAG, "Botón de audífonos: aceptado=$accepted")
        if (!accepted) return
        toggleMute()
        if (userMuted) tones?.playMuted() else tones?.playUnmuted()
    }

    private fun toggleMute() {
        userMuted = !userMuted
        applyMedia()
        sendPeerState()
        publish()
    }

    private fun onInCallChanged(nowInCall: Boolean) {
        inCall = nowInCall
        if (!nowInCall) callEndedMs = SystemClock.elapsedRealtime()
        music?.setInCall(nowInCall)
        stream?.setInCall(nowInCall)
        applyMedia()
        // La llamada cambia el modo y el dispositivo de audio: recuperarlos al colgar.
        if (!nowInCall) audioRouter?.reapply()
        sendPeerState()
        publish()
    }

    private fun applyMedia() {
        val mic = DiagEvent.Mic(userMuted, autoMuted, inCall)
        if (mic != loggedMic && state != SessionState.Idle) {
            loggedMic = mic
            diag.add(mic)
        }
        rtc?.setMicEnabled(micShouldRecord(userMuted, autoMuted, inCall))
        rtc?.setPlaybackEnabled(!inCall)
        rtc?.setPeerVolume(settings.peerVolume)
    }

    // ------------------------------------------------------------------ bloqueos de energía

    @SuppressLint("WakelockTimeout") // se libera al terminar la sesión o al fallar
    private fun acquireLocks() {
        if (wakeLock == null) {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "interconn:intercom").also { it.acquire() }
        }
        if (wifiLock == null) {
            val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            wifiLock = wm.createWifiLock(WifiManager.WIFI_MODE_FULL_LOW_LATENCY, "interconn:intercom")
                .also { it.acquire() }
        }
    }

    private fun releaseLocks() {
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
        wifiLock?.let { if (it.isHeld) it.release() }
        wifiLock = null
    }

    // ------------------------------------------------------------------ estado visible

    private fun publish() {
        val ui = IntercomUiState(
            role = role,
            session = state,
            waitingForPeer = role == Role.HOST && state == SessionState.Signaling && connection == null,
            qrPayload = if (role == Role.HOST) linkInfo?.let { hostCredentials?.toPayload(it.hostAddress)?.encode() } else null,
            everConnected = everConnected,
            linkEstablished = linkInfo != null,
            userMuted = userMuted,
            autoMuted = autoMuted,
            inCall = inCall,
            route = audioRouter?.route,
            peer = peer,
            battery = batteryMonitor?.levels ?: BatteryLevels(),
            voiceActivation = settings.voiceActivation,
            voiceDetected = voiceDetected,
            music = music?.ui ?: MusicUi(),
            stream = stream?.ui ?: StreamUi(),
            linkFrequencyMhz = linkInfo?.frequencyMhz,
            message = pendingMessage,
        )
        IntercomStore.update { ui }
        // La voz y las baterías cambian a menudo: no renovar la notificación si se vería igual.
        val shown = listOf(
            language(), ui.statusText(), ui.userMuted, ui.session == SessionState.Failed,
            ui.music.state.tracks.isEmpty(), ui.music.state.playing, ui.stream.sending,
        )
        if (shown == shownNotification) return
        shownNotification = shown
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(ui))
    }

    private fun language() = inAppLanguage().resources.configuration.locales.toLanguageTags()

    /** Desde Android 13 el sistema avisa aquí del cambio de idioma. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (state != SessionState.Idle) publish()
    }

    private fun buildNotification(ui: IntercomUiState): Notification {
        val texts = inAppLanguage()
        ensureChannel()
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_intercom)
            .setContentTitle(texts.getString(R.string.app_name))
            .setContentText(ui.statusText().resolve(texts))
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        if (ui.session == SessionState.Failed) {
            val label = if (ui.everConnected) R.string.action_retry else R.string.action_try_again
            builder.addAction(0, texts.getString(label), serviceIntent(ACTION_RETRY, 1))
        } else {
            builder.addAction(
                0,
                texts.getString(if (ui.userMuted) R.string.action_unmute else R.string.action_mute),
                serviceIntent(ACTION_TOGGLE_MUTE, 2),
            )
        }
        // Solo caben tres acciones: mientras se transmite, detenerla sustituye a la música por archivos.
        if (ui.stream.sending) {
            builder.addAction(0, texts.getString(R.string.stream_stop), serviceIntent(ACTION_STREAM_STOP, 5))
        } else if (ui.music.state.tracks.isNotEmpty()) {
            builder.addAction(
                0,
                texts.getString(if (ui.music.state.playing) R.string.music_pause else R.string.music_play),
                serviceIntent(ACTION_MUSIC_TOGGLE, 4),
            )
        }
        builder.addAction(0, texts.getString(R.string.action_stop), serviceIntent(ACTION_STOP, 3))
        return builder.build()
    }

    private fun serviceIntent(action: String, requestCode: Int): PendingIntent = PendingIntent.getService(
        this, requestCode, Intent(this, IntercomService::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun ensureChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        // Crear un canal que ya existe solo le cambia el nombre, que sigue el idioma de la app.
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, inAppLanguage().getString(R.string.channel_name), NotificationManager.IMPORTANCE_LOW),
        )
    }

    companion object {
        private const val TAG = "IntercomService"
        private const val CHANNEL_ID = "intercom"
        private const val NOTIFICATION_ID = 1
        private const val STATS_INTERVAL_MS = 10_000L
        private const val RESTORE_BUTTON_MS = 1_000L

        private const val ACTION_HOST = "com.interconn.moto.HOST"
        private const val ACTION_JOIN = "com.interconn.moto.JOIN"
        private const val ACTION_TOGGLE_MUTE = "com.interconn.moto.TOGGLE_MUTE"
        private const val ACTION_LANGUAGE = "com.interconn.moto.LANGUAGE"
        private const val ACTION_RETRY = "com.interconn.moto.RETRY"
        private const val ACTION_STOP = "com.interconn.moto.STOP"
        private const val EXTRA_PAYLOAD = "payload"
        private const val ACTION_MUSIC = "com.interconn.moto.MUSIC"
        private const val ACTION_MUSIC_TOGGLE = "com.interconn.moto.MUSIC_TOGGLE"
        private const val ACTION_MUSIC_ADD = "com.interconn.moto.MUSIC_ADD"
        private const val ACTION_STREAM_START = "com.interconn.moto.STREAM_START"
        private const val ACTION_STREAM_STOP = "com.interconn.moto.STREAM_STOP"
        private const val EXTRA_PROJECTION = "projection"
        private const val EXTRA_COMMAND = "command"
        private const val EXTRA_TRACK = "track"
        private const val EXTRA_URIS = "uris"

        fun startHost(context: Context) = startFg(context, Intent(context, IntercomService::class.java).setAction(ACTION_HOST))

        fun join(context: Context, payload: PairingPayload) = startFg(
            context,
            Intent(context, IntercomService::class.java).setAction(ACTION_JOIN).putExtra(EXTRA_PAYLOAD, payload.encode()),
        )

        /** Renueva la notificación de una sesión en curso con el idioma elegido. */
        fun languageChanged(context: Context) = context.startService(
            Intent(context, IntercomService::class.java).setAction(ACTION_LANGUAGE),
        )

        fun toggleMusic(context: Context) = context.startService(Intent(context, IntercomService::class.java).setAction(ACTION_MUSIC_TOGGLE))

        fun addMusic(context: Context, uris: List<Uri>) = context.startService(
            Intent(context, IntercomService::class.java).setAction(ACTION_MUSIC_ADD)
                .putParcelableArrayListExtra(EXTRA_URIS, ArrayList(uris)),
        )

        fun music(context: Context, command: MusicCommand, trackId: String? = null) = context.startService(
            Intent(context, IntercomService::class.java).setAction(ACTION_MUSIC)
                .putExtra(EXTRA_COMMAND, command.name).putExtra(EXTRA_TRACK, trackId),
        )

        /** [permission]: datos que devuelve el aviso de captura del sistema. */
        fun startStream(context: Context, permission: Intent) = context.startService(
            Intent(context, IntercomService::class.java).setAction(ACTION_STREAM_START)
                .putExtra(EXTRA_PROJECTION, permission),
        )

        fun stopStream(context: Context) = context.startService(Intent(context, IntercomService::class.java).setAction(ACTION_STREAM_STOP))

        fun toggleMute(context: Context) = context.startService(Intent(context, IntercomService::class.java).setAction(ACTION_TOGGLE_MUTE))
        fun retry(context: Context) = context.startService(Intent(context, IntercomService::class.java).setAction(ACTION_RETRY))
        fun stop(context: Context) = context.startService(Intent(context, IntercomService::class.java).setAction(ACTION_STOP))

        private fun startFg(context: Context, intent: Intent) = ContextCompat.startForegroundService(context, intent)
    }
}
