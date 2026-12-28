package com.interconn.moto.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TextsTest {
    private val main = File("src/main")

    /**
     * Todo texto para el usuario está en los recursos. Lo que queda en el código son registros y
     * excepciones, que no se muestran, y el protocolo de MusicError.
     */
    @Test
    fun noUserTextInTheCode() {
        val literal = Regex(""""((?:[^"\\]|\\.)*)"""")
        val phrase = Regex("""[áéíóúñ¿¡…]|\p{L}{2,} \p{L}{2,}""")
        val internal = Regex("""Log\.[vdiwe]\(|Exception\(|Error\(|require\(|check\(|onLinkError\(|onLinkLost\(|@Deprecated|^\s*(\*|//|/\*)""")
        val files = File(main, "java").walk().filter { it.extension == "kt" && it.name !in EXCLUDED }.toList()
        assertTrue(files.size > 50)
        val found = files.flatMap { file ->
            file.readLines().mapIndexedNotNull { i, line ->
                val text = literal.findAll(line).map { it.groupValues[1] }.firstOrNull(phrase::containsMatchIn)
                if (text == null || internal.containsMatchIn(line)) null else "${file.name}:${i + 1} $text"
            }
        }
        assertEquals(emptyList<String>(), found)
    }

    /** Lint ya exige que no falte ninguno; esto comprueba que los argumentos coinciden. */
    @Test
    fun bothLanguagesHaveTheSameArguments() {
        val spanish = strings("values-es")
        val english = strings("values")
        assertEquals(english.keys - "app_name", spanish.keys)
        val argument = Regex("""%\d\$[sd]""")
        for ((name, text) in spanish) {
            fun arguments(s: String) = argument.findAll(s).map { it.value }.sorted().toList()
            assertEquals(name, arguments(english.getValue(name)), arguments(text))
        }
    }

    private fun strings(folder: String): Map<String, String> {
        val entry = Regex("""<string name="(\w+)"[^>]*>(.*?)</string>""")
        return File(main, "res/$folder").listFiles()!!.filter { it.name.startsWith("strings") }
            .flatMap { entry.findAll(it.readText()).map { m -> m.groupValues[1] to m.groupValues[2] } }.toMap()
    }

    @Test
    fun languageFromAndroidSettings() {
        assertEquals(AppLanguage.SYSTEM, AppLanguage.of(""))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.of("en"))
        assertEquals(AppLanguage.SPANISH, AppLanguage.of("es-CO,en-US"))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.of("fr"))
    }

    private companion object {
        /**
         * MusicError: textos que leen las versiones anteriores. AddressFinder: expresiones para leer
         * direcciones. WifiDirectLink: motivos que el servicio solo escribe en el registro.
         */
        val EXCLUDED = setOf("MusicError.kt", "AddressFinder.kt", "WifiDirectLink.kt")
    }
}
