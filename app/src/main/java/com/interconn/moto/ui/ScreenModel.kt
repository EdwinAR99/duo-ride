package com.interconn.moto.ui

import com.interconn.moto.audio.AudioRouter
import com.interconn.moto.battery.BatteryLevels
import com.interconn.moto.service.IntercomUiState
import com.interconn.moto.service.Role
import com.interconn.moto.session.SessionState

enum class Stage { HOME, PAIRING, SESSION }

/** Aspecto del estado: cada uno tiene su color y su icono. */
enum class Tone { IDLE, OK, BUSY, OFF }

data class PersonCard(
    val mic: String,
    val micOn: Boolean,
    val headset: String,
    val phoneBattery: Int?,
    val headsetBattery: Int?,
)

/** Lo que se ve en pantalla, calculado a partir del estado del servicio. Sin Android: se prueba en el PC. */
data class ScreenModel(
    val stage: Stage,
    val status: String,
    val tone: Tone,
    val detail: String,
    val me: PersonCard,
    val peer: PersonCard?,
    val qr: String?,
    val muted: Boolean,
    val canMute: Boolean,
    val canRetry: Boolean,
    val confirmStop: Boolean,
) {
    companion object {
        fun from(ui: IntercomUiState): ScreenModel {
            val s = ui.session
            val stage = when (s) {
                SessionState.Idle -> Stage.HOME
                SessionState.Linking, SessionState.Signaling -> Stage.PAIRING
                is SessionState.Recovering -> if (s.wasConnected) Stage.SESSION else Stage.PAIRING
                SessionState.Connected, SessionState.Failed -> Stage.SESSION
            }
            return ScreenModel(
                stage = stage,
                status = when (s) {
                    SessionState.Idle -> "Listo para conectar"
                    SessionState.Linking -> if (ui.role == Role.HOST) "Creando red…" else "Uniéndose…"
                    SessionState.Signaling -> if (ui.waitingForPeer) "Esperando al compañero" else "Conectando…"
                    is SessionState.Recovering -> "Reconectando"
                    SessionState.Connected -> "Conectado"
                    SessionState.Failed -> "Desconectado"
                },
                tone = when (s) {
                    SessionState.Idle -> Tone.IDLE
                    SessionState.Connected -> Tone.OK
                    SessionState.Failed -> Tone.OFF
                    else -> Tone.BUSY
                },
                detail = if (s == SessionState.Idle) "" else listOfNotNull(
                    when (ui.role) {
                        Role.HOST -> "Anfitrión"
                        Role.GUEST -> "Invitado"
                        null -> null
                    },
                    ui.linkFrequencyMhz?.let { if (it >= 5000) "Wi-Fi 5 GHz" else "Wi-Fi 2.4 GHz" },
                ).joinToString(" · "),
                me = me(ui),
                peer = if (s == SessionState.Connected) ui.peer?.let(::peer) else null,
                qr = ui.qrPayload?.takeIf { ui.role == Role.HOST && stage == Stage.PAIRING },
                muted = ui.userMuted,
                canMute = stage == Stage.SESSION && s != SessionState.Failed,
                canRetry = s == SessionState.Failed,
                confirmStop = s == SessionState.Connected || (stage == Stage.SESSION && s != SessionState.Failed),
            )
        }

        private fun me(ui: IntercomUiState): PersonCard {
            val sending = ui.micOpen && (!ui.voiceActivation || ui.voiceDetected)
            return PersonCard(
                mic = when {
                    ui.inCall -> "En llamada"
                    ui.userMuted -> "Silenciado"
                    ui.autoMuted -> "Silenciado: sin audífonos"
                    !ui.voiceActivation -> "Micrófono abierto"
                    ui.voiceDetected -> "Transmitiendo"
                    else -> "Esperando tu voz"
                },
                micOn = sending,
                headset = when (ui.route) {
                    AudioRouter.Route.LE_AUDIO -> "LE Audio"
                    AudioRouter.Route.BLUETOOTH_SCO -> "Bluetooth"
                    AudioRouter.Route.WIRED -> "Con cable"
                    AudioRouter.Route.PHONE, null -> "Sin audífonos"
                },
                phoneBattery = ui.battery.phone,
                headsetBattery = ui.battery.headset,
            )
        }

        private fun peer(p: com.interconn.moto.service.PeerStatus) = PersonCard(
            mic = when {
                p.inCall -> "En llamada"
                p.muted -> "Silenciado"
                else -> "Micrófono abierto"
            },
            micOn = !p.inCall && !p.muted,
            headset = if (p.noHeadset) "Sin audífonos" else "Con audífonos",
            phoneBattery = p.battery.phone,
            headsetBattery = p.battery.headset,
        )

        fun batteryText(level: Int?) = level?.let { "$it %" } ?: "no disponible"

        fun isLow(level: Int?) = BatteryLevels.isLow(level)
    }
}
