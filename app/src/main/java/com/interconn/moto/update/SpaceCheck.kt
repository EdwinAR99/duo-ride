package com.interconn.moto.update

/**
 * Espacio para una actualización (idioma-y-descarga, design.md, D1 y D2).
 * @param available lo que Android puede ofrecer, contando la caché que puede borrar. Null: no lo dijo.
 */
data class SpaceCheck(val needed: Long, val available: Long?) {

    /** Sin el dato no se impide descargar: decide el gestor de descargas. */
    val enough: Boolean get() = available == null || available >= needed

    /**
     * Error que se enseña cuando Android dice que falta espacio. Si hay de sobra, la causa es otra,
     * y pedir que se libere espacio no serviría de nada.
     */
    fun errorOr(other: UpdateError): UpdateError =
        if (available == null || available < needed) UpdateError.NO_SPACE else other

    companion object {
        /** Por qué no se puede empezar la descarga, o null si se puede. [space] null: no hay carpeta. */
        fun blocks(space: SpaceCheck?): UpdateError? = when {
            space == null -> UpdateError.DOWNLOAD
            !space.enough -> UpdateError.NO_SPACE
            else -> null
        }

        /**
         * @param usable espacio libre; 0 también si no se pudo leer.
         * @param allocatable espacio libre más la caché que Android borraría, o null si no lo dijo.
         */
        fun of(needed: Long, usable: Long, allocatable: Long?) = SpaceCheck(
            needed,
            when {
                allocatable != null -> maxOf(usable, allocatable)
                usable >= needed -> usable
                // Podría faltar o podría ser una lectura fallida: no afirmarlo.
                else -> null
            },
        )
    }
}
