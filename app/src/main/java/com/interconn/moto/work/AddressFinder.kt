package com.interconn.moto.work

/**
 * Busca direcciones colombianas en el texto leído de una captura (change modo-trabajo, D8).
 * No corrige dígitos dudosos: el usuario confirma la dirección antes de navegar.
 */
object AddressFinder {
    // Espacio dentro de una línea. Solo se cruza de línea si hay "#" o "No.", para no unir textos sueltos.
    private const val S = "[ \\t]*"
    private const val ROAD =
        "(?:(?:avenida|av)\\.?$S)?(?:calle|cll|cl|carrera|cra|kra|kr|cr|diagonal|diag|dg|transversal|transv|tv|circular|circ)" +
            "|avenida|av|ak|ac"
    private const val LETTER = "(?:$S[a-z](?![\\p{L}]))?"
    private const val SIDE = "(?:$S(?:sur|norte|este|oeste)(?![\\p{L}]))?"
    private const val NUMBER = "\\d{1,3}$LETTER(?:${S}bis(?![\\p{L}])$LETTER)?$SIDE"
    private const val MARK = "(?:#|n(?:[o°º]|ro|[uú]m)\\.?)"
    private const val DASH = "[-–—]"

    private val ADDRESS = Regex(
        "(?<![\\p{L}\\d])(?:$ROAD)(?:" +
            "\\.?\\s*$NUMBER\\s*$MARK\\s*$NUMBER\\s*$DASH\\s*\\d{1,3}" +
            "|\\.?$S$NUMBER$S$NUMBER$S$DASH$S\\d{1,3}" +
            ")(?!\\d)$SIDE",
        RegexOption.IGNORE_CASE,
    )
    private val SPACES = Regex("\\s+")
    private val DASHES = Regex("\\s*$DASH\\s*")
    private val HASH = Regex("\\s*#\\s*")

    /** Direcciones sin repetir, en el orden de la captura. */
    fun find(lines: List<String>): List<String> =
        ADDRESS.findAll(lines.joinToString("\n"))
            .map { tidy(it.value) }
            .distinctBy { it.lowercase() }
            .toList()

    private fun tidy(text: String) = text
        .replace(HASH, " # ")
        .replace(DASHES, "-")
        .replace(SPACES, " ")
        .trim()
}
