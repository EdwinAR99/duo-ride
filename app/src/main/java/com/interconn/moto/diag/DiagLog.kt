package com.interconn.moto.diag

import android.content.Context
import java.io.File
import java.io.IOException
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.Callable
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future

/**
 * Registro de las sesiones, solo en este teléfono (voz-fiable, design.md, D1). Dos archivos, el actual y
 * el anterior: al llenarse el actual se descarta el más antiguo. Todo el disco va por un hilo propio.
 */
class DiagLog internal constructor(
    private val dir: File,
    maxBytes: Long = MAX_BYTES,
    private val now: () -> OffsetDateTime = OffsetDateTime::now,
) {
    private val half = maxBytes / 2
    private val current = File(dir, "actual.txt")
    private val previous = File(dir, "anterior.txt")
    private val executor: ExecutorService = Executors.newSingleThreadExecutor { r ->
        Thread(r, "diag-log").apply { isDaemon = true }
    }

    /** No llamar desde el hilo de audio. */
    fun add(event: DiagEvent) {
        val at = now()
        executor.execute {
            val line = "${TIME.format(at)} ${event.line()}\n".toByteArray()
            try {
                dir.mkdirs()
                if (current.length() + line.size > half) {
                    previous.delete()
                    current.renameTo(previous)
                }
                current.appendBytes(line)
            } catch (_: IOException) {
                // Sin espacio en disco: el diagnóstico nunca debe afectar a la sesión.
            }
        }
    }

    /** Copia todo el registro en [target], de lo más antiguo a lo más reciente. False si está vacío. */
    fun export(target: File): Future<Boolean> = executor.submit(
        Callable {
            val parts = listOf(previous, current).filter { it.length() > 0 }
            target.parentFile?.mkdirs()
            target.delete()
            parts.forEach { target.appendBytes(it.readBytes()) }
            parts.isNotEmpty()
        },
    )

    /** Borra el registro y la [copy] hecha para compartir. */
    fun clear(copy: File? = null): Future<*> = executor.submit {
        previous.delete()
        current.delete()
        copy?.delete()
    }

    companion object {
        const val MAX_BYTES = 1_000_000L
        private val TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSxxx")

        @Volatile private var instance: DiagLog? = null

        fun get(context: Context): DiagLog = instance ?: synchronized(this) {
            instance ?: DiagLog(File(context.applicationContext.filesDir, "diagnostico")).also { instance = it }
        }

        /** Archivo que se entrega al compartir (res/xml/diag_paths.xml). */
        fun sharedCopy(context: Context) = File(context.cacheDir, "diagnostico/duo-ride-diagnostico.txt")
    }
}
