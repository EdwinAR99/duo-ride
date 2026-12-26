package com.interconn.moto.link

import com.interconn.moto.pairing.HostCredentials
import com.interconn.moto.pairing.PairingPayload

/**
 * Enlace IP local entre los dos teléfonos (design.md, D1). Hoy: Wi-Fi Direct;
 * mañana, si hace falta: LocalOnlyHotspot detrás de la misma interfaz.
 *
 * Contrato:
 * - [startHost] / [join] son idempotentes: si el enlace ya está arriba con los mismos
 *   datos, vuelven a emitir [Listener.onLinkUp] sin recrearlo.
 * - Tras [stop] no se emite ningún evento más hasta un nuevo start/join.
 * - [Listener.onLinkLost] solo se emite si antes hubo un [Listener.onLinkUp].
 * - Los callbacks llegan en el hilo principal.
 */
interface LocalLink {
    interface Listener {
        fun onLinkUp(info: LinkInfo)
        fun onLinkLost(reason: String)
        /** Un intento de crear o unirse falló. [fatal] = no tiene sentido reintentar (p. ej. sin soporte). */
        fun onLinkError(reason: String, fatal: Boolean)
    }

    var listener: Listener?

    fun startHost(credentials: HostCredentials)
    fun join(payload: PairingPayload)
    fun stop()
}

/**
 * @param hostAddress IP del anfitrión dentro del enlace (va en el QR y es el destino del invitado).
 * @param frequencyMhz frecuencia del grupo si el sistema la expone (>= 5000 = banda de 5 GHz).
 */
data class LinkInfo(val hostAddress: String, val frequencyMhz: Int?) {
    val is5GHz: Boolean? get() = frequencyMhz?.let { it >= 5000 }
}
