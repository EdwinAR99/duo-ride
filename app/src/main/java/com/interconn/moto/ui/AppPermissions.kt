package com.interconn.moto.ui

import android.Manifest

/** Pasos del recorrido inicial, en orden (design.md de guia-primer-uso, D2). */
enum class TourStep { WELCOME, CONNECT, SCAN, TALK, CALLS, NOTIFICATION, SCREEN_OFF, MUSIC, SETTINGS }

/** @param required sin él no hay intercom; los demás solo mejoran la experiencia. */
data class AppPermission(val name: String, val required: Boolean)

/** Qué permisos usa la app en cada versión de Android y cuándo se piden. Sin Android: se prueba en el PC. */
object AppPermissions {

    fun forStep(step: TourStep, sdk: Int): List<AppPermission> = when (step) {
        TourStep.CONNECT -> buildList {
            add(AppPermission(if (sdk >= 33) Manifest.permission.NEARBY_WIFI_DEVICES else FINE, required = true))
            if (sdk >= 31) add(AppPermission(Manifest.permission.BLUETOOTH_CONNECT, required = false))
        }
        TourStep.SCAN -> listOf(AppPermission(Manifest.permission.CAMERA, required = false))
        TourStep.TALK -> listOf(AppPermission(Manifest.permission.RECORD_AUDIO, required = true))
        TourStep.CALLS -> listOf(AppPermission(Manifest.permission.READ_PHONE_STATE, required = false))
        TourStep.NOTIFICATION ->
            if (sdk >= 33) listOf(AppPermission(Manifest.permission.POST_NOTIFICATIONS, required = false)) else emptyList()
        TourStep.WELCOME, TourStep.SCREEN_OFF, TourStep.MUSIC, TourStep.SETTINGS -> emptyList()
    }

    /** Lo que hay que pedir en ese paso del recorrido. */
    fun toRequest(step: TourStep, sdk: Int, granted: (String) -> Boolean): List<String> =
        withCompanions(forStep(step, sdk).map { it.name }.filterNot(granted))

    /**
     * Lo que hay que pedir al crear o unirse: los imprescindibles que falten y los opcionales
     * que nunca se pidieron. La cámara no: la pide el escáner, y al anfitrión no le hace falta.
     */
    fun toStart(sdk: Int, granted: (String) -> Boolean, asked: Set<String>): List<String> = withCompanions(
        TourStep.entries.filter { it != TourStep.SCAN }.flatMap { forStep(it, sdk) }
            .filter { !granted(it.name) && (it.required || it.name !in asked) }
            .map { it.name },
    )

    fun hasRequired(sdk: Int, granted: (String) -> Boolean): Boolean =
        TourStep.entries.flatMap { forStep(it, sdk) }.all { !it.required || granted(it.name) }

    /** Android 12 ignora la ubicación precisa si no se pide junto con la aproximada. */
    private fun withCompanions(names: List<String>) =
        if (FINE in names) names + Manifest.permission.ACCESS_COARSE_LOCATION else names

    private const val FINE = Manifest.permission.ACCESS_FINE_LOCATION
}
