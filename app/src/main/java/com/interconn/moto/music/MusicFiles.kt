package com.interconn.moto.music

import java.io.File

/** Carpeta temporal con los archivos recibidos (design.md, D6). */
class MusicFiles(private val dir: File, private val freeBytes: () -> Long = { dir.usableSpace }) {

    fun hasRoom(size: Long): Boolean {
        dir.mkdirs()
        return freeBytes() - size >= MARGIN_BYTES
    }

    /** El id viene del otro teléfono y se usa como nombre: solo se aceptan los que genera la app. */
    fun partFile(id: String): File {
        require(isValidId(id)) { "id no válido" }
        dir.mkdirs()
        return File(dir, "$id.part")
    }

    /** La copia terminó y es correcta: pasa a ser definitiva. */
    fun commit(part: File): File {
        val final = File(dir, part.name.removeSuffix(".part"))
        final.delete()
        check(part.renameTo(final)) { "No se pudo guardar ${final.name}" }
        return final
    }

    fun delete(id: String) {
        if (!isValidId(id)) return
        File(dir, id).delete()
        File(dir, "$id.part").delete()
    }

    fun clear() {
        dir.listFiles()?.forEach { it.delete() }
    }

    companion object {
        const val DIR_NAME = "shared-music"
        const val MARGIN_BYTES = 100L * 1024 * 1024
        private val ID = Regex("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}")

        fun isValidId(id: String) = ID.matches(id)
    }
}
