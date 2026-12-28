package com.interconn.moto.music

/** Un archivo de la lista. El error, si lo hay, se muestra en los dos teléfonos. */
data class Track(
    val id: String,
    val title: String,
    val size: Long,
    val hostHas: Boolean = false,
    val guestHas: Boolean = false,
    val error: MusicError? = null,
)

/**
 * Lo que debe sonar en los dos teléfonos: "posición [positionMs] en el instante [atMs]",
 * medido con el reloj del anfitrión (design.md, D3 y D4).
 */
data class MusicState(
    val rev: Long = 0,
    val tracks: List<Track> = emptyList(),
    val currentId: String? = null,
    /** El usuario quiere que suene. */
    val playing: Boolean = false,
    /** Suena de verdad: además, el archivo está listo y no hay llamadas. */
    val running: Boolean = false,
    val held: Boolean = false,
    val positionMs: Long = 0,
    val atMs: Long = 0,
) {
    val current: Track? get() = tracks.firstOrNull { it.id == currentId }

    fun positionAt(nowMs: Long): Long = if (running) positionMs + maxOf(0, nowMs - atMs) else positionMs
}

enum class MusicCommand { PLAY, PAUSE, NEXT, PREVIOUS, REMOVE, STOP, HOLD, UNHOLD }

enum class Side { HOST, GUEST }

/**
 * Lista compartida. El anfitrión tiene la buena; el invitado crea una propia ([solo]) solo
 * mientras el enlace está caído. Lógica pura: el tiempo llega siempre como parámetro.
 */
class SharedPlaylist(initial: MusicState = MusicState(), private val solo: Side? = null) {

    enum class AddResult { ADDED, FULL, TOO_BIG, DUPLICATE }

    var state: MusicState = initial
        private set

    /** Con el enlace caído, basta con que este teléfono tenga el archivo. */
    private var peerConnected = true
    private val holds = mutableSetOf<Side>()
    /** La canción que ya empezó no se detiene aunque al reconectar le falte al otro. */
    private var startedId: String? = initial.currentId.takeIf { initial.running }

    fun add(track: Track, nowMs: Long): AddResult {
        if (state.tracks.any { it.id == track.id }) return AddResult.DUPLICATE
        if (state.tracks.size >= MAX_TRACKS) return AddResult.FULL
        if (track.size !in 1..MAX_BYTES) return AddResult.TOO_BIG
        commit(nowMs) { it.copy(tracks = it.tracks + track, currentId = it.currentId ?: track.id) }
        return AddResult.ADDED
    }

    /** El fallo lo cuenta el otro teléfono, que puede tener otra versión. */
    fun fail(id: String, error: MusicError, nowMs: Long) = editTrack(id, nowMs) { it.copy(error = it.error ?: error) }

    fun setHas(id: String, side: Side, nowMs: Long) = editTrack(id, nowMs) { it.withHas(side, true) }

    fun fail(id: String, reason: MusicError.Reason, nowMs: Long) = editTrack(id, nowMs) { it.copy(error = it.error ?: MusicError(reason)) }

    /** El invitado (re)conectado dice qué archivos puede reproducir y cuáles puede enviar. */
    fun guestInventory(has: Set<String>, canSend: Set<String>, nowMs: Long) = commit(nowMs) { s ->
        s.copy(
            tracks = s.tracks.map {
                val lost = !it.hostHas && it.id !in has && it.id !in canSend
                it.copy(guestHas = it.id in has, error = it.error ?: if (lost) MusicError(MusicError.Reason.UNAVAILABLE) else null)
            },
        )
    }

    fun setPeerConnected(connected: Boolean, nowMs: Long) {
        peerConnected = connected
        // Sin enlace no se sabe cuándo acaba su llamada: no dejar la música parada.
        if (!connected) holds.remove(Side.GUEST)
        commit(nowMs) { it }
    }

    /**
     * @param id para PLAY, la canción a reproducir (null = la actual); para REMOVE, la que se quita;
     *           para NEXT y PREVIOUS, la que veía quien pulsó: si ya cambió, se ignora.
     */
    fun command(command: MusicCommand, id: String?, from: Side, nowMs: Long) {
        when (command) {
            MusicCommand.PLAY -> commit(nowMs) { s ->
                if (id == null || id == s.currentId) s.copy(playing = true)
                else if (s.tracks.none { it.id == id && it.error == null }) s
                else s.copy(playing = true, currentId = id, positionMs = 0)
            }
            MusicCommand.PAUSE -> commit(nowMs) { it.copy(playing = false) }
            MusicCommand.STOP -> commit(nowMs) { it.copy(playing = false, positionMs = 0) }
            MusicCommand.NEXT -> advance(id, nowMs)
            MusicCommand.PREVIOUS -> commit(nowMs) { s ->
                if (id != null && id != s.currentId) return@commit s
                val before = s.tracks.takeWhile { it.id != s.currentId }.lastOrNull { it.error == null }
                if (s.positionMs > RESTART_AFTER_MS || before == null) s.copy(positionMs = 0)
                else s.copy(currentId = before.id, positionMs = 0)
            }
            MusicCommand.REMOVE -> commit(nowMs) { s ->
                val i = s.tracks.indexOfFirst { it.id == id }
                if (i < 0) return@commit s
                val left = s.tracks.filterIndexed { n, _ -> n != i }
                if (id != s.currentId) return@commit s.copy(tracks = left)
                val next = left.drop(i).firstOrNull { it.error == null }
                s.copy(
                    tracks = left, currentId = (next ?: left.firstOrNull())?.id,
                    playing = s.playing && next != null, positionMs = 0,
                )
            }
            MusicCommand.HOLD -> { holds.add(from); commit(nowMs) { it } }
            MusicCommand.UNHOLD -> { holds.remove(from); commit(nowMs) { it } }
        }
    }

    /** La canción [id] terminó de sonar. */
    fun completed(id: String, nowMs: Long) = advance(id, nowMs)

    private fun advance(fromId: String?, nowMs: Long) = commit(nowMs) { s ->
        if (fromId != null && fromId != s.currentId) s else s.toNext()
    }

    /** Siguiente reproducible; al final de la lista vuelve al principio y se detiene. */
    private fun MusicState.toNext(): MusicState {
        val next = tracks.dropWhile { it.id != currentId }.drop(1).firstOrNull { it.error == null }
        return if (next != null) copy(currentId = next.id, positionMs = 0)
        else copy(currentId = (tracks.firstOrNull { it.error == null } ?: tracks.firstOrNull())?.id, playing = false, positionMs = 0)
    }

    private fun editTrack(id: String, nowMs: Long, edit: (Track) -> Track) = commit(nowMs) { s ->
        s.copy(tracks = s.tracks.map { if (it.id == id) edit(it) else it })
    }

    private fun available(t: Track) = t.error == null && when (solo) {
        Side.HOST -> t.hostHas
        Side.GUEST -> t.guestHas
        null -> t.hostHas && (t.guestHas || !peerConnected)
    }

    /** Aplica un cambio, decide si suena y vuelve a fijar el instante de referencia si hace falta. */
    private fun commit(nowMs: Long, change: (MusicState) -> MusicState) {
        val old = state
        val frozen = old.copy(positionMs = old.positionAt(nowMs))
        var new = change(frozen)
        if (new.playing && new.current?.error != null) new = new.toNext()
        // Sin enlace no va a llegar lo que falta: pasar a algo que sí esté aquí.
        if (new.playing && (solo != null || !peerConnected)) {
            val c = new.current
            if (c != null && !available(c)) {
                val next = new.tracks.dropWhile { it.id != c.id }.firstOrNull(::available)
                new = if (next != null) new.copy(currentId = next.id, positionMs = 0) else new.copy(playing = false)
            }
        }
        val current = new.current
        if (startedId != new.currentId) startedId = null
        val held = holds.isNotEmpty()
        val running = new.playing && !held && current != null && (available(current) || startedId == current.id)
        if (running) startedId = current!!.id

        val continues = running && old.running && new.currentId == old.currentId && new.positionMs == frozen.positionMs
        new = new.copy(
            held = held,
            running = running,
            positionMs = if (continues) old.positionMs else new.positionMs,
            atMs = when {
                continues -> old.atMs
                running -> nowMs + LEAD_MS
                // En pausa el instante no significa nada: no cambiarlo evita avisos inútiles.
                else -> old.atMs
            },
        )
        if (new != old) state = new.copy(rev = old.rev + 1)
    }

    private fun Track.withHas(side: Side, has: Boolean) =
        if (side == Side.HOST) copy(hostHas = has) else copy(guestHas = has)

    companion object {
        const val MAX_TRACKS = 50
        const val MAX_BYTES = 200L * 1024 * 1024
        /** Margen para que los dos teléfonos reciban la orden y preparen el archivo. */
        const val LEAD_MS = 600L
        const val RESTART_AFTER_MS = 3_000L
    }
}
