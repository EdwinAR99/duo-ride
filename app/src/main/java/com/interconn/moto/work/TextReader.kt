package com.interconn.moto.work

import android.graphics.BitmapFactory
import android.util.Log
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.Closeable
import java.io.File

/** Lee el texto de una imagen en el propio teléfono, sin internet (change modo-trabajo, D7). */
class TextReader : Closeable {
    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    /** Llamar fuera del hilo principal. [onLines] llega en el principal; vacío si no se pudo leer. */
    fun read(image: File, onLines: (List<String>) -> Unit) {
        val bitmap = BitmapFactory.decodeFile(image.path)
        if (bitmap == null) {
            onLines(emptyList())
            return
        }
        // En una captura de pantalla entera, lo de arriba es la hora, la batería y los avisos.
        val fullScreen = bitmap.height >= bitmap.width * 1.8
        val statusBar = if (fullScreen) (bitmap.height * 0.045).toInt() else 0
        recognizer.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { text ->
                // Las líneas de un bloque van juntas: una dirección puede ocupar dos.
                onLines(
                    text.textBlocks.sortedBy { it.boundingBox?.top ?: 0 }
                        .flatMap { it.lines }
                        .filter { (it.boundingBox?.bottom ?: Int.MAX_VALUE) > statusBar }
                        .map { it.text.trim() }.filter { it.isNotEmpty() },
                )
            }
            .addOnFailureListener {
                Log.w("TextReader", "No se pudo leer la captura", it)
                onLines(emptyList())
            }
    }

    override fun close() = recognizer.close()
}
