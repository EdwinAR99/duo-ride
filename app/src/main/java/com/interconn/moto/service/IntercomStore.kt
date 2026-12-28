package com.interconn.moto.service

import android.content.Context
import com.interconn.moto.audio.AudioRouter
import com.interconn.moto.audio.MicMeter
import com.interconn.moto.battery.BatteryLevels
import com.interconn.moto.music.MusicUi
import com.interconn.moto.pairing.PairingPayload
import com.interconn.moto.session.SessionState
import com.interconn.moto.stream.StreamUi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class Role { HOST, GUEST }

data class PeerStatus(
    val muted: Boolean,
    val inCall: Boolean,
    val noHeadset: Boolean,
    val battery: BatteryLevels = BatteryLevels(),
    /** versionCode de su app, o null si es anterior a la 0.8.0. */
    val version: Int? = null,
)

/** Lo que la Activity y la notificación muestran. Lo escribe solo el servicio. */
data class IntercomUiState(
    val role: Role? = null,
    val session: SessionState = SessionState.Idle,
    /** Anfitrión con el enlace listo pero sin invitado conectado. */
    val waitingForPeer: Boolean = false,
    /** Texto del QR (solo anfitrión, cuando el enlace está arriba). */
    val qrPayload: String? = null,
    /** La sesión llegó a estar conectada: distingue "Reconectando" de un primer intento. */
    val everConnected: Boolean = false,
    /** Hubo enlace Wi-Fi Direct en esta sesión, aunque ahora esté caído. */
    val linkEstablished: Boolean = false,
    val userMuted: Boolean = false,
    /** Micrófono silenciado porque se desconectaron los audífonos. */
    val autoMuted: Boolean = false,
    val inCall: Boolean = false,
    val route: AudioRouter.Route? = null,
    val peer: PeerStatus? = null,
    val battery: BatteryLevels = BatteryLevels(),
    val voiceActivation: Boolean = false,
    /** Con activación por voz: se está detectando voz y transmitiendo. */
    val voiceDetected: Boolean = false,
    val music: MusicUi = MusicUi(),
    val stream: StreamUi = StreamUi(),
    /** Frecuencia del grupo Wi-Fi Direct, si el sistema la da. */
    val linkFrequencyMhz: Int? = null,
    /** Último error o aviso para el usuario (también tras terminar la sesión). */
    val message: String? = null,
) {
    val active: Boolean get() = session != SessionState.Idle
    val micOpen: Boolean get() = !userMuted && !autoMuted && !inCall

    /** Estado corto, común a la pantalla y la notificación. */
    fun sessionLabel(): String {
        val linking = if (role == Role.HOST) "Creando red…" else "Uniéndose…"
        return when (session) {
            SessionState.Idle -> "Listo para conectar"
            SessionState.Linking -> linking
            SessionState.Signaling -> if (waitingForPeer) "Esperando al compañero" else "Conectando…"
            is SessionState.Recovering -> when {
                everConnected -> "Reconectando"
                linkEstablished -> "Conectando…"
                else -> linking
            }
            SessionState.Failed -> if (everConnected) "Desconectado" else "No se pudo conectar"
            SessionState.Connected -> "Conectado"
        }
    }

    /** Estado en una línea (spec link-recovery, "Estado de conexión visible"). */
    fun statusText(): String = when (session) {
        SessionState.Connected -> when {
            inCall -> "En llamada telefónica"
            route?.isHeadset == false -> "Conectado · sin audífonos"
            peer?.inCall == true -> "Conectado · compañero en llamada"
            peer?.noHeadset == true -> "Conectado · compañero sin audífonos"
            peer?.muted == true -> "Conectado · compañero silenciado"
            else -> sessionLabel()
        }
        else -> sessionLabel()
    }.let { if (session == SessionState.Connected && userMuted) "$it · micrófono silenciado" else it }
}

object IntercomStore {
    private val _state = MutableStateFlow(IntercomUiState())
    val state: StateFlow<IntercomUiState> = _state.asStateFlow()

    /** Fuera de [state] porque cambia 100 veces por segundo y repintaría toda la pantalla. */
    val micMeter = MicMeter()

    internal fun update(transform: (IntercomUiState) -> IntercomUiState) = _state.update(transform)
}

/** Recuerda el último anfitrión al que se unió este teléfono (spec device-pairing, re-emparejamiento). */
class LastPartnerStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("pairing", Context.MODE_PRIVATE)

    fun save(payload: PairingPayload) = prefs.edit().putString(KEY, payload.encode()).apply()

    fun load(): PairingPayload? = prefs.getString(KEY, null)?.let { PairingPayload.decode(it) }

    private companion object {
        const val KEY = "last_payload"
    }
}
