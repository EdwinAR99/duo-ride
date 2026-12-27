package com.interconn.moto.work

import java.net.URLEncoder

/** Apps de navegación y sus enlaces públicos (change modo-trabajo, D9). */
enum class NavApp(val packageName: String) {
    WAZE("com.waze"),
    MAPS("com.google.android.apps.maps");

    fun link(address: String): String {
        // URLEncoder usa "+" para el espacio; "%20" vale en cualquier parte de un enlace.
        val q = URLEncoder.encode(address.trim(), "UTF-8").replace("+", "%20")
        return when (this) {
            WAZE -> "https://waze.com/ul?q=$q&navigate=yes"
            // Sin travelmode: con el modo moto, donde no existe, Maps no empieza a navegar.
            MAPS -> "https://www.google.com/maps/dir/?api=1&destination=$q&dir_action=navigate"
        }
    }
}
