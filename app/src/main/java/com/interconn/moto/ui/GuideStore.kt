package com.interconn.moto.ui

import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat

/** Recuerda si ya se vio el recorrido y qué permisos se han pedido alguna vez. */
class GuideStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("guide", Context.MODE_PRIVATE)

    var tourSeen: Boolean
        get() = prefs.getBoolean(TOUR_SEEN, false)
        set(value) = prefs.edit().putBoolean(TOUR_SEEN, value).apply()

    val asked: Set<String> get() = prefs.getStringSet(ASKED, null).orEmpty()

    fun addAsked(permissions: Collection<String>) = prefs.edit().putStringSet(ASKED, asked + permissions).apply()

    private companion object {
        const val TOUR_SEEN = "tour_seen"
        const val ASKED = "asked_permissions"
    }
}

fun Context.isGranted(permission: String) =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
