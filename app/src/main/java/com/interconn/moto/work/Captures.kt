package com.interconn.moto.work

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException

/**
 * @param id momento de llegada, en ms.
 * @param lines texto leído, o null mientras se lee.
 * @param address dirección con la que se abrió la navegación.
 */
data class Capture(val id: Long, val image: File, val lines: List<String>? = null, val address: String? = null) {
    val addresses: List<String> = lines?.let(AddressFinder::find).orEmpty()

    /** Lo que se ofrece para elegir: las direcciones o, si no hay, lo leído que tenga alguna palabra. */
    val choices: List<String> get() = addresses.ifEmpty {
        lines.orEmpty().filter { line -> line.count(Char::isLetter) >= 3 }
    }

    /** Con varias direcciones elige el usuario: puede haber recogida y entrega. */
    val suggested: String? get() = address ?: addresses.singleOrNull()
}

/** Capturas recibidas, en el almacenamiento privado (change modo-trabajo, D10). La más reciente va primero. */
class Captures(private val dir: File, private val now: () -> Long = System::currentTimeMillis) {

    private val _list = MutableStateFlow(load())
    val list: StateFlow<List<Capture>> = _list.asStateFlow()

    @Synchronized
    @Throws(IOException::class)
    fun add(image: ByteArray): Capture {
        if (!dir.isDirectory && !dir.mkdirs()) throw IOException("No se pudo crear la carpeta")
        // Siempre creciente, aunque cambie la hora del teléfono.
        val id = maxOf(now(), (_list.value.firstOrNull()?.id ?: 0) + 1)
        val part = File(dir, "$id.part")
        part.writeBytes(image)
        val file = File(dir, "$id.jpg")
        if (!part.renameTo(file)) throw IOException("No se pudo guardar la captura")
        val capture = Capture(id, file)
        val all = listOf(capture) + _list.value
        all.drop(MAX).forEach(::delete)
        _list.value = all.take(MAX)
        return capture
    }

    fun setLines(id: Long, lines: List<String>) = update(id) { it.copy(lines = lines) }

    fun setAddress(id: Long, address: String) = update(id) { it.copy(address = address) }

    @Synchronized
    fun clear() {
        dir.listFiles()?.forEach { it.delete() }
        _list.value = emptyList()
    }

    /** Si Android cerró la app sin apagar el modo, las capturas se borran al abrirla con el modo apagado. */
    fun clearIfOff(config: WorkConfig) {
        if (!config.active) clear()
    }

    /** Si ya se borró, no hace nada: la lectura del texto puede terminar después de apagar. */
    @Synchronized
    private fun update(id: Long, change: (Capture) -> Capture) {
        val old = _list.value.firstOrNull { it.id == id } ?: return
        val new = change(old)
        val json = JSONObject().putOpt(ADDRESS, new.address)
        new.lines?.let { json.put(LINES, JSONArray(it)) }
        dataFile(id).writeText(json.toString())
        _list.value = _list.value.map { if (it.id == id) new else it }
    }

    private fun delete(capture: Capture) {
        capture.image.delete()
        dataFile(capture.id).delete()
    }

    private fun dataFile(id: Long) = File(dir, "$id.json")

    private fun load(): List<Capture> = dir.listFiles().orEmpty()
        .filter { it.extension == "jpg" }
        .mapNotNull { file ->
            val id = file.nameWithoutExtension.toLongOrNull() ?: return@mapNotNull null
            val json = try {
                JSONObject(dataFile(id).readText())
            } catch (e: IOException) {
                JSONObject()
            } catch (e: JSONException) {
                JSONObject()
            }
            // Si no llegó a leerse, se ofrece escribir la dirección.
            val lines = json.optJSONArray(LINES)?.let { a -> List(a.length()) { a.getString(it) } }.orEmpty()
            Capture(id, file, lines, json.optString(ADDRESS).ifEmpty { null })
        }
        .sortedByDescending { it.id }

    companion object {
        const val MAX = 10
        private const val LINES = "lines"
        private const val ADDRESS = "address"

        @Volatile private var instance: Captures? = null

        fun get(context: Context): Captures = instance ?: synchronized(this) {
            instance ?: Captures(File(context.applicationContext.noBackupFilesDir, "work-captures")).also { instance = it }
        }
    }
}
