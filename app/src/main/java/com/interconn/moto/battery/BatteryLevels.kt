package com.interconn.moto.battery

/** Batería en %, o null si no se conoce. */
data class BatteryLevels(val phone: Int? = null, val headset: Int? = null) {
    companion object {
        const val LOW = 15
        const val REARM = 20

        /** Android usa valores negativos para "desconocido": todo lo que no sea 0-100 es null. */
        fun valid(level: Int?): Int? = level?.takeIf { it in 0..100 }

        fun fromScale(level: Int, scale: Int): Int? =
            if (level < 0 || scale <= 0) null else valid(level * 100 / scale)

        fun isLow(level: Int?) = level != null && level <= LOW
    }
}

/** Decide cuándo avisar de batería baja: una vez al llegar a 15 % y no más hasta superar el 20 %. */
class BatteryAlert {
    private var armed = true

    /** Devuelve true si hay que avisar ahora. Un nivel desconocido no cambia nada. */
    fun update(level: Int?): Boolean {
        if (level == null) return false
        if (level > BatteryLevels.REARM) armed = true
        if (armed && level <= BatteryLevels.LOW) {
            armed = false
            return true
        }
        return false
    }
}
