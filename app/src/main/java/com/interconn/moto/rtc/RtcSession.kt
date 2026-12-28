package com.interconn.moto.rtc

import android.content.Context
import android.util.Log
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.DataChannel
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.NetworkMonitorAutoDetect
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.audio.JavaAudioDeviceModule
import kotlin.math.roundToInt

/**
 * Fábrica WebRTC y módulo de audio: uno por sesión de intercom (vive lo que el servicio).
 * @param onMicBlock ver [CaptureTap.listener].
 * @param loopback permite conectar el teléfono consigo mismo, para [MicTest].
 */
class RtcEngine(
    context: Context,
    loopback: Boolean = false,
    onMicBlock: (levelDb: Double, blockMs: Int) -> Boolean,
) {

    val factory: PeerConnectionFactory
    private val audioDeviceModule: JavaAudioDeviceModule

    init {
        // initialize() carga la librería nativa: tiene que ir antes de crear el módulo de audio.
        initializeOnce(context.applicationContext)
        audioDeviceModule = JavaAudioDeviceModule.builder(context.applicationContext)
            // design.md D3: por defecto se usa el procesado por software de WebRTC (AEC/NS/AGC),
            // igual en todos los teléfonos. Cambiar a true para comparar con el de hardware.
            .setUseHardwareAcousticEchoCanceler(USE_HARDWARE_AUDIO_EFFECTS)
            .setUseHardwareNoiseSuppressor(USE_HARDWARE_AUDIO_EFFECTS)
            .setUseStereoInput(false)
            .setUseStereoOutput(false)
            .createAudioDeviceModule() as JavaAudioDeviceModule
        factory = PeerConnectionFactory.builder()
            .setAudioDeviceModule(audioDeviceModule)
            .setAudioProcessingFactory(CaptureTap.factory)
            .apply {
                // Sin opciones, WebRTC descarta la interfaz local; con la máscara a cero la admite.
                if (loopback) setOptions(PeerConnectionFactory.Options().apply { networkIgnoreMask = 0 })
            }
            .createPeerConnectionFactory()
        CaptureTap.listener = onMicBlock
    }

    fun dispose() {
        CaptureTap.listener = null
        factory.dispose()
        audioDeviceModule.release()
    }

    companion object {
        const val USE_HARDWARE_AUDIO_EFFECTS = false
        @Volatile private var initialized = false

        private fun initializeOnce(context: Context) {
            if (initialized) return
            synchronized(this) {
                if (initialized) return
                // Sin esto WebRTC descarta la interfaz Wi-Fi Direct (Android no la expone como red)
                // y no hay candidatos ICE. Tiene que ir antes de crear la primera PeerConnection.
                NetworkMonitorAutoDetect.setIncludeWifiDirect(true)
                PeerConnectionFactory.initialize(
                    PeerConnectionFactory.InitializationOptions.builder(context).createInitializationOptions(),
                )
                initialized = true
            }
        }
    }
}

/**
 * Una PeerConnection de solo audio entre los dos teléfonos. Roles fijos (design.md D2):
 * el anfitrión crea las ofertas (también las de reinicio ICE) y el invitado responde.
 * Los callbacks del [Listener] llegan en hilos de WebRTC.
 */
class RtcSession(
    engine: RtcEngine,
    private val isOfferer: Boolean,
    private val listener: Listener,
) {
    interface Listener {
        fun onLocalDescription(sdp: SessionDescription)
        fun onLocalCandidate(candidate: IceCandidate)
        fun onIceState(state: PeerConnection.IceConnectionState)
        /** La pista del compañero está lista: aplicar volumen y silencio. */
        fun onRemoteTrack()
        fun onError(message: String)
    }

    private val audioSource: AudioSource
    private val audioTrack: AudioTrack
    private val peerConnection: PeerConnection
    private val pendingRemoteCandidates = mutableListOf<IceCandidate>()
    private var remoteDescriptionSet = false
    @Volatile private var closed = false

    // Declarado antes de init: init lo usa al crear la PeerConnection.
    private val observer = object : PeerConnection.Observer {
        override fun onIceCandidate(candidate: IceCandidate) {
            if (!closed) listener.onLocalCandidate(candidate)
        }

        override fun onIceConnectionChange(state: PeerConnection.IceConnectionState) {
            Log.i(TAG, "ICE: $state")
            if (!closed) listener.onIceState(state)
        }

        override fun onSignalingChange(state: PeerConnection.SignalingState) {}
        override fun onIceConnectionReceivingChange(receiving: Boolean) {}
        override fun onIceGatheringChange(state: PeerConnection.IceGatheringState) {}
        override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>) {}
        override fun onAddStream(stream: MediaStream) {}
        override fun onRemoveStream(stream: MediaStream) {}
        override fun onDataChannel(channel: DataChannel) {}
        override fun onRenegotiationNeeded() {}
        override fun onAddTrack(receiver: RtpReceiver, streams: Array<out MediaStream>) {
            if (!closed) listener.onRemoteTrack()
        }
    }

    init {
        val audioConstraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googHighpassFilter", "true"))
        }
        audioSource = engine.factory.createAudioSource(audioConstraints)
        audioTrack = engine.factory.createAudioTrack("mic", audioSource)

        // Sin STUN ni TURN: solo candidatos locales de la interfaz P2P.
        val config = PeerConnection.RTCConfiguration(emptyList()).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            bundlePolicy = PeerConnection.BundlePolicy.MAXBUNDLE
            rtcpMuxPolicy = PeerConnection.RtcpMuxPolicy.REQUIRE
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
            tcpCandidatePolicy = PeerConnection.TcpCandidatePolicy.DISABLED
        }
        peerConnection = engine.factory.createPeerConnection(config, observer)
            ?: throw IllegalStateException("No se pudo crear la PeerConnection")
        peerConnection.addTrack(audioTrack, listOf("intercom"))
    }

    /** Anfitrión: primera oferta. */
    fun start() {
        if (isOfferer) createOffer(iceRestart = false)
    }

    /** Anfitrión: reinicio ICE sobre la misma conexión. El invitado lo ignora. */
    fun restartIce() {
        if (isOfferer && !closed) createOffer(iceRestart = true)
    }

    fun onRemoteOffer(sdp: String) {
        if (isOfferer || closed) return
        val desc = SessionDescription(SessionDescription.Type.OFFER, sdp)
        peerConnection.setRemoteDescription(object : SimpleSdpObserver("setRemote(offer)") {
            override fun onSetSuccess() {
                onRemoteDescriptionApplied()
                createAnswer()
            }
        }, desc)
    }

    fun onRemoteAnswer(sdp: String) {
        if (!isOfferer || closed) return
        val desc = SessionDescription(SessionDescription.Type.ANSWER, sdp)
        peerConnection.setRemoteDescription(object : SimpleSdpObserver("setRemote(answer)") {
            override fun onSetSuccess() = onRemoteDescriptionApplied()
        }, desc)
    }

    fun onRemoteCandidate(candidate: IceCandidate) {
        if (closed) return
        synchronized(pendingRemoteCandidates) {
            if (!remoteDescriptionSet) {
                pendingRemoteCandidates.add(candidate)
                return
            }
        }
        peerConnection.addIceCandidate(candidate)
    }

    /** Silencia o reactiva el micrófono sin tocar la conexión (respuesta inmediata). */
    fun setMicEnabled(enabled: Boolean) {
        if (!closed) audioTrack.setEnabled(enabled)
    }

    /** Silencia o reactiva la voz del compañero (p. ej. durante una llamada telefónica). */
    fun setPlaybackEnabled(enabled: Boolean) {
        if (closed) return
        peerConnection.receivers.forEach { it.track()?.setEnabled(enabled) }
    }

    /** Volumen de la voz del compañero, en % del original. No toca el volumen del sistema. */
    fun setPeerVolume(percent: Int) {
        if (closed) return
        peerConnection.receivers.forEach { (it.track() as? AudioTrack)?.setVolume(percent / 100.0) }
    }

    /** Contadores de audio acumulados desde que se creó la conexión. Null: sin medida todavía. */
    data class AudioStats(
        val sentBytes: Long = 0,
        val receivedBytes: Long = 0,
        val packetsReceived: Long = 0,
        val packetsLost: Long = 0,
        /** Audio reconstruido por pérdidas, sin el que solo rellena silencio (DTX). */
        val concealedSamples: Long = 0,
        val jitterMs: Int? = null,
        val roundTripMs: Int? = null,
    )

    /** El callback llega en un hilo de WebRTC. */
    fun fetchAudioStats(callback: (AudioStats) -> Unit) {
        if (closed) return
        peerConnection.getStats { report ->
            var stats = AudioStats()
            report.statsMap.values.forEach { s ->
                fun long(name: String) = (s.members[name] as? Number)?.toLong() ?: 0
                fun ms(name: String) = (s.members[name] as? Number)?.let { (it.toDouble() * 1000).roundToInt() }
                val audio = s.members["kind"] == "audio"
                when {
                    s.type == "outbound-rtp" && audio ->
                        stats = stats.copy(sentBytes = stats.sentBytes + long("bytesSent"))
                    s.type == "inbound-rtp" && audio -> stats = stats.copy(
                        receivedBytes = stats.receivedBytes + long("bytesReceived"),
                        packetsReceived = stats.packetsReceived + long("packetsReceived"),
                        packetsLost = stats.packetsLost + long("packetsLost"),
                        concealedSamples = stats.concealedSamples +
                            long("concealedSamples") - long("silentConcealedSamples"),
                        jitterMs = ms("jitter"),
                    )
                    s.type == "candidate-pair" && s.members["nominated"] == true ->
                        stats = stats.copy(roundTripMs = ms("currentRoundTripTime") ?: stats.roundTripMs)
                }
            }
            callback(stats)
        }
    }

    fun close() {
        if (closed) return
        closed = true
        peerConnection.dispose()
        audioSource.dispose()
    }

    // --- interno ---

    private fun createOffer(iceRestart: Boolean) {
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            if (iceRestart) mandatory.add(MediaConstraints.KeyValuePair("IceRestart", "true"))
        }
        peerConnection.createOffer(object : SimpleSdpObserver("createOffer") {
            override fun onCreateSuccess(desc: SessionDescription) = applyLocal(desc)
        }, constraints)
    }

    private fun createAnswer() {
        peerConnection.createAnswer(object : SimpleSdpObserver("createAnswer") {
            override fun onCreateSuccess(desc: SessionDescription) = applyLocal(desc)
        }, MediaConstraints())
    }

    private fun applyLocal(desc: SessionDescription) {
        if (closed) return
        val tuned = SessionDescription(desc.type, SdpMunger.tuneOpus(desc.description))
        peerConnection.setLocalDescription(object : SimpleSdpObserver("setLocal") {
            override fun onSetSuccess() = listener.onLocalDescription(tuned)
        }, tuned)
    }

    private fun onRemoteDescriptionApplied() {
        val pending = synchronized(pendingRemoteCandidates) {
            remoteDescriptionSet = true
            pendingRemoteCandidates.toList().also { pendingRemoteCandidates.clear() }
        }
        pending.forEach { peerConnection.addIceCandidate(it) }
    }

    private open inner class SimpleSdpObserver(private val op: String) : SdpObserver {
        override fun onCreateSuccess(desc: SessionDescription) {}
        override fun onSetSuccess() {}
        override fun onCreateFailure(error: String?) = fail(error)
        override fun onSetFailure(error: String?) = fail(error)

        private fun fail(error: String?) {
            Log.e(TAG, "$op falló: $error")
            if (!closed) listener.onError("$op: $error")
        }
    }

    private companion object {
        const val TAG = "RtcSession"
    }
}
