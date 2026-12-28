package com.interconn.moto.ui

import com.interconn.moto.BuildConfig
import com.interconn.moto.R
import com.interconn.moto.audio.AudioRouter
import com.interconn.moto.battery.BatteryLevels
import com.interconn.moto.music.MusicUi
import com.interconn.moto.service.IntercomUiState
import com.interconn.moto.service.Role
import com.interconn.moto.session.SessionState
import com.interconn.moto.stream.StreamUi
import com.interconn.moto.update.UpdateRules

enum class Stage { HOME, PAIRING, SESSION }

/** Aspecto del estado: cada uno tiene su color y su icono. */
enum class Tone { IDLE, OK, BUSY, OFF }

data class PersonCard(
    val mic: UiText,
    val micOn: Boolean,
    val headset: UiText,
    val phoneBattery: Int?,
    val headsetBattery: Int?,
)

data class MusicCard(
    val title: UiText,
    val subtitle: UiText,
    /** Se pueden añadir canciones. */
    val canAdd: Boolean,
    val canControl: Boolean,
    val playing: Boolean,
    /** Copia en curso de la canción actual (0-100), o null. */
    val copyPercent: Int?,
) {
    companion object {
        fun from(music: MusicUi, connected: Boolean): MusicCard {
            val s = music.state
            val current = s.current
            val supported = music.peerSupports == true
            val copying = music.copyPercent.takeIf { current != null && music.copyingId == current.id }
            val subtitle = when {
                connected && music.peerSupports == false -> uiText(R.string.music_peer_must_update)
                music.notice != null -> music.notice
                current == null -> uiText(R.string.music_choose)
                current.error != null -> current.error.label
                s.playing && s.held -> uiText(R.string.music_held)
                s.running -> uiText(R.string.music_playing)
                copying != null -> uiText(R.string.music_copying, copying)
                s.playing -> uiText(R.string.music_getting_ready)
                else -> uiText(R.string.music_paused)
            }
            return MusicCard(
                title = current?.let { UiText.Plain(it.title) } ?: uiText(R.string.music),
                subtitle = subtitle,
                canAdd = connected && supported,
                canControl = current != null && (supported || !connected),
                playing = s.playing,
                copyPercent = copying,
            )
        }

        /** Mientras se transmite, la tarjeta controla la app de música del teléfono que transmite. */
        fun live(s: StreamUi, connected: Boolean) = MusicCard(
            title = uiText(if (s.sending) R.string.stream_mine else R.string.stream_theirs),
            subtitle = StreamCard.from(s, connected).status,
            canAdd = false,
            canControl = s.sending || connected,
            playing = s.playing,
            copyPercent = null,
        )

        fun trackStatus(track: com.interconn.moto.music.Track, music: MusicUi): UiText = when {
            track.error != null -> track.error.label
            music.copyingId == track.id -> uiText(R.string.track_copying, music.copyPercent)
            track.id == music.state.currentId && music.state.running -> uiText(R.string.music_playing)
            track.hostHas && track.guestHas -> uiText(R.string.track_ready)
            else -> uiText(R.string.track_pending)
        }
    }
}

data class StreamCard(val status: UiText, val sending: Boolean, val enabled: Boolean) {
    companion object {
        fun from(s: StreamUi, connected: Boolean) = StreamCard(
            status = when {
                s.sending && !connected -> uiText(R.string.stream_on_hold)
                s.sending && s.silent -> uiText(R.string.stream_silent)
                s.sending && !s.linked -> uiText(R.string.stream_linking)
                s.live && s.linked && !s.playing -> uiText(R.string.stream_paused)
                s.sending -> uiText(R.string.stream_heard)
                s.receiving -> uiText(if (s.linked) R.string.stream_live else R.string.stream_joining)
                connected && s.peerSupports == false -> uiText(R.string.stream_peer_must_update)
                s.notice != null -> s.notice
                else -> uiText(R.string.stream_hint)
            },
            sending = s.sending,
            enabled = s.sending || (connected && s.peerSupports == true && !s.receiving),
        )
    }
}

/** Lo que se ve en pantalla, calculado a partir del estado del servicio. Sin Android: se prueba en el PC. */
data class ScreenModel(
    val stage: Stage,
    val status: UiText,
    val tone: Tone,
    /** Función del teléfono y banda del Wi-Fi. */
    val detail: List<UiText>,
    /** Qué revisar si el enlace no se establece (spec device-pairing). */
    val help: UiText?,
    val me: PersonCard,
    val peer: PersonCard?,
    val qr: String?,
    val muted: Boolean,
    val canMute: Boolean,
    val canRetry: Boolean,
    /** Todavía no se ha conectado: "Reintentar" en vez de "Reconectar". */
    val firstAttempt: Boolean,
    val confirmStop: Boolean,
    val music: MusicCard,
    val stream: StreamCard,
    /** Los dos teléfonos tienen versiones distintas (spec app-updates). */
    val versionNotice: UiText?,
) {
    companion object {
        fun from(ui: IntercomUiState, ownVersion: Int = BuildConfig.VERSION_CODE): ScreenModel {
            val s = ui.session
            val stage = when (s) {
                SessionState.Idle -> Stage.HOME
                SessionState.Linking, SessionState.Signaling -> Stage.PAIRING
                is SessionState.Recovering -> if (s.wasConnected) Stage.SESSION else Stage.PAIRING
                SessionState.Connected, SessionState.Failed -> Stage.SESSION
            }
            return ScreenModel(
                stage = stage,
                status = ui.sessionLabel(),
                tone = when (s) {
                    SessionState.Idle -> Tone.IDLE
                    SessionState.Connected -> Tone.OK
                    SessionState.Failed -> Tone.OFF
                    else -> Tone.BUSY
                },
                detail = if (s == SessionState.Idle) emptyList() else listOfNotNull(
                    when (ui.role) {
                        Role.HOST -> uiText(R.string.role_host)
                        Role.GUEST -> uiText(R.string.role_guest)
                        null -> null
                    },
                    ui.linkFrequencyMhz?.let { uiText(if (it >= 5000) R.string.band_5 else R.string.band_2) },
                ),
                help = help(ui),
                me = me(ui),
                peer = if (s == SessionState.Connected) ui.peer?.let(::peer) else null,
                qr = ui.qrPayload?.takeIf { ui.role == Role.HOST && stage == Stage.PAIRING },
                muted = ui.userMuted,
                canMute = stage == Stage.SESSION && s != SessionState.Failed,
                canRetry = s == SessionState.Failed,
                firstAttempt = !ui.everConnected,
                confirmStop = s == SessionState.Connected || (stage == Stage.SESSION && s != SessionState.Failed),
                music = if (ui.stream.live) MusicCard.live(ui.stream, connected = s == SessionState.Connected)
                else MusicCard.from(ui.music, connected = s == SessionState.Connected),
                stream = StreamCard.from(ui.stream, connected = s == SessionState.Connected),
                versionNotice = ui.peer?.takeIf { s == SessionState.Connected }
                    ?.let { UpdateRules.versionNotice(ownVersion, it.version) },
            )
        }

        /**
         * Depende del estado y no del código de error: Android da errores distintos, o ninguno,
         * cuando el punto de acceso o el Wi-Fi impiden crear la red (design.md de guia-primer-uso, D7).
         */
        private fun help(ui: IntercomUiState): UiText? {
            val failing = ui.session is SessionState.Recovering || ui.session == SessionState.Failed
            if (!failing || ui.everConnected || ui.linkEstablished) return null
            return uiText(if (ui.role == Role.HOST) R.string.help_host else R.string.help_guest)
        }

        private fun me(ui: IntercomUiState): PersonCard {
            val sending = ui.micOpen && (!ui.voiceActivation || ui.voiceDetected)
            return PersonCard(
                mic = when {
                    ui.inCall -> uiText(R.string.mic_in_call)
                    ui.userMuted -> uiText(R.string.mic_muted)
                    ui.autoMuted -> uiText(R.string.mic_auto_muted)
                    !ui.voiceActivation -> uiText(R.string.mic_open)
                    ui.voiceDetected -> uiText(R.string.mic_sending)
                    else -> uiText(R.string.mic_waiting)
                },
                micOn = sending,
                headset = when (ui.route) {
                    AudioRouter.Route.LE_AUDIO -> uiText(R.string.headset_le_audio)
                    AudioRouter.Route.BLUETOOTH_SCO -> uiText(R.string.headset_bluetooth)
                    AudioRouter.Route.WIRED -> uiText(R.string.headset_wired)
                    AudioRouter.Route.PHONE, null -> uiText(R.string.headset_none)
                },
                phoneBattery = ui.battery.phone,
                headsetBattery = ui.battery.headset,
            )
        }

        private fun peer(p: com.interconn.moto.service.PeerStatus) = PersonCard(
            mic = when {
                p.inCall -> uiText(R.string.mic_in_call)
                p.muted -> uiText(R.string.mic_muted)
                else -> uiText(R.string.mic_open)
            },
            micOn = !p.inCall && !p.muted,
            headset = uiText(if (p.noHeadset) R.string.headset_none else R.string.headset_some),
            phoneBattery = p.battery.phone,
            headsetBattery = p.battery.headset,
        )

        fun batteryText(level: Int?) = level?.let { uiText(R.string.battery_level, it) } ?: uiText(R.string.battery_unknown)

        fun isLow(level: Int?) = BatteryLevels.isLow(level)
    }
}
