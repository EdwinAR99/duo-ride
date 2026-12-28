package com.interconn.moto.music

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.OpenableColumns
import android.util.Log
import com.interconn.moto.R
import com.interconn.moto.signaling.SignalingMessage
import com.interconn.moto.ui.UiText
import com.interconn.moto.ui.uiText
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import kotlin.concurrent.thread

/** Lo que la pantalla y la notificación necesitan de la música. */
data class MusicUi(
    val state: MusicState = MusicState(),
    /** null hasta que el compañero diga si su versión tiene música. */
    val peerSupports: Boolean? = null,
    val copyingId: String? = null,
    val copyPercent: Int = 0,
    /** Posición mostrada y el instante (reloj propio) en que era esa. */
    val positionMs: Long = 0,
    val positionAtMs: Long = 0,
    val durationMs: Long = 0,
    val notice: UiText? = null,
)

/**
 * Une lista, copia, reloj y reproductor durante una sesión (design.md). Lo crea y lo usa
 * [com.interconn.moto.service.IntercomService] desde el hilo principal.
 */
class MusicController(
    context: Context,
    private val side: Side,
    private val secret: String,
    private val hostAddress: () -> String?,
    private val send: (SignalingMessage) -> Unit,
    private val onChanged: () -> Unit,
) {
    private class Local(val source: FileSource, val uri: Uri, val own: Boolean) {
        @Volatile var durationMs = 0L
        @Volatile var playable = false
    }

    private val appContext = context.applicationContext
    private val resolver: ContentResolver = appContext.contentResolver
    private val main = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()
    private val files = folder(appContext)
    private val locals = ConcurrentHashMap<String, Local>()
    private val clock = ClockSync()
    private var released = false
    private var connected = false
    private var peerSupports: Boolean? = null

    /** Anfitrión: la lista buena. Invitado: solo existe mientras el enlace está caído. */
    private var playlist: SharedPlaylist? = if (side == Side.HOST) SharedPlaylist() else null
    /** Invitado: último estado recibido del anfitrión. */
    private var remote = MusicState()
    private var sentRev = -1L
    /** Invitado: añadidos que el anfitrión aún no ha confirmado. */
    private val pendingAdds = linkedMapOf<String, SignalingMessage.MusicAdd>()

    private var inCall = false
    private var focusHold = false
    private var sentHold = false

    private var server: MusicFileServer? = null
    private var hostPort: Int? = null
    private var copying: MusicFileClient? = null
    private val uploaded = mutableSetOf<String>()
    private var copyingId: String? = null
    private var copyPercent = 0
    private var notice: UiText? = null

    private val player = MusicPlayer(appContext, object : MusicPlayer.Listener {
        override fun onCompleted(id: String) {
            // Conectado, el invitado espera la orden del anfitrión, que también llegó al final.
            val list = playlist ?: return
            list.completed(id, sharedNow() ?: return)
            apply()
        }
        override fun onError(id: String) = markLocal(id, MusicError.Reason.UNPLAYABLE)
        override fun onFocusLost() = command(MusicCommand.PAUSE)
        override fun onFocusHold(held: Boolean) {
            focusHold = held
            updateHold()
        }
    })

    private val state: MusicState get() = playlist?.state ?: remote

    val ui: MusicUi
        get() {
            val s = state
            val offset = offset() ?: 0
            val now = SystemClock.elapsedRealtime()
            return MusicUi(
                state = s, peerSupports = peerSupports, copyingId = copyingId, copyPercent = copyPercent,
                positionMs = s.positionAt(now + offset), positionAtMs = maxOf(now, s.atMs - offset),
                durationMs = s.currentId?.let { locals[it]?.durationMs } ?: 0, notice = notice,
            )
        }

    fun start() {
        files.clear()
        if (side == Side.HOST) {
            try {
                server = MusicFileServer(secret, serverHandler).also { it.start() }
            } catch (e: IOException) {
                Log.e(TAG, "Sin puerto para copiar archivos", e)
            }
        }
    }

    fun release() {
        released = true
        main.removeCallbacksAndMessages(null)
        player.release()
        copying?.cancel()
        server?.stop()
        locals.values.filter { it.own }.forEach { releaseUri(it.uri) }
        locals.clear()
        io.execute { files.clear() }
        io.shutdown()
    }

    fun setVolume(percent: Int) = player.setVolume(percent)

    // ------------------------------------------------------------------ enlace

    fun onPeerConnected() {
        connected = true
        uploaded.clear()
        if (side == Side.HOST) {
            sentRev = -1
            server?.let { send(SignalingMessage.MusicPort(it.port)) }
            playlist?.setPeerConnected(true, now())
        } else {
            hostPort = null
            sentHold = false
            pendingAdds.values.forEach(send)
            send(SignalingMessage.MusicInventory(locals.filterValues { it.playable }.keys.toSet(), locals.keys.toSet()))
            pings = 0
            main.removeCallbacks(pingRunnable)
            main.post(pingRunnable)
        }
        updateHold()
        apply()
    }

    fun onPeerDisconnected() {
        if (!connected) return
        connected = false
        copying?.cancel()
        server?.dropAll()
        main.removeCallbacks(pingRunnable)
        if (side == Side.HOST) {
            playlist?.setPeerConnected(false, now())
        } else {
            // Sigue por su cuenta con lo que tiene hasta que vuelva el anfitrión.
            playlist = SharedPlaylist(remote, solo = Side.GUEST)
            sharedNow()?.let {
                if (holding()) playlist?.command(MusicCommand.HOLD, null, Side.GUEST, it)
                // Acabó justo antes del corte: la orden de seguir ya no va a llegar.
                if (player.hasEnded) remote.currentId?.let { id -> playlist?.completed(id, it) }
            }
        }
        apply()
    }

    fun onPeerSupports(supported: Boolean) {
        if (peerSupports == supported) return
        peerSupports = supported
        onChanged()
    }

    fun onMessage(m: SignalingMessage.Music) {
        if (side == Side.HOST) onGuestMessage(m) else onHostMessage(m)
    }

    private fun onGuestMessage(m: SignalingMessage.Music) {
        val list = playlist ?: return
        when (m) {
            is SignalingMessage.ClockPing -> send(SignalingMessage.ClockPong(m.sentMs, now()))
            is SignalingMessage.MusicAdd -> if (MusicFiles.isValidId(m.id)) {
                val r = list.add(Track(m.id, m.title.take(MAX_TITLE), m.size), now())
                reason(r)?.let { send(SignalingMessage.MusicRejected(m.id, MusicError(it), m.title.take(MAX_TITLE))) }
            }
            is SignalingMessage.MusicReady ->
                if (m.error == null) list.setHas(m.id, Side.GUEST, now()) else list.fail(m.id, m.error, now())
            is SignalingMessage.MusicInventory -> list.guestInventory(m.has, m.canSend, now())
            is SignalingMessage.MusicRequest -> list.command(m.command, m.id, Side.GUEST, now())
            else -> Unit
        }
        apply()
    }

    private fun onHostMessage(m: SignalingMessage.Music) {
        when (m) {
            is SignalingMessage.ClockPong -> clock.add(m.sentMs, m.hostMs, now())
            is SignalingMessage.MusicPort -> hostPort = m.port
            is SignalingMessage.MusicRejected -> {
                pendingAdds.remove(m.id)
                forget(m.id)
                // Sin título aparte, el texto de una versión anterior ya lo incluye.
                notice = if (m.title.isEmpty()) m.error.label else rejected(m.error, m.title)
            }
            is SignalingMessage.MusicSync -> {
                remote = m.state
                playlist = null
                m.state.tracks.forEach { pendingAdds.remove(it.id) }
            }
            else -> Unit
        }
        apply()
    }

    private val pingRunnable = object : Runnable {
        override fun run() {
            if (!connected) return
            send(SignalingMessage.ClockPing(now()))
            pings++
            main.postDelayed(this, if (pings < CLOCK_BURST) 200 else CLOCK_EVERY_MS)
        }
    }
    private var pings = 0

    // ------------------------------------------------------------------ órdenes del usuario

    fun command(command: MusicCommand, id: String? = null) {
        notice = null
        val target = if (id == null && (command == MusicCommand.NEXT || command == MusicCommand.PREVIOUS)) state.currentId else id
        val list = playlist
        if (list != null) {
            list.command(command, target, side, sharedNow() ?: return)
        } else {
            send(SignalingMessage.MusicRequest(command, target))
        }
        apply()
    }

    fun togglePlay() = command(if (state.playing) MusicCommand.PAUSE else MusicCommand.PLAY)

    fun setInCall(value: Boolean) {
        inCall = value
        updateHold()
    }

    private fun holding() = inCall || focusHold

    private fun updateHold() {
        val command = if (holding()) MusicCommand.HOLD else MusicCommand.UNHOLD
        val list = playlist
        if (list != null) {
            sharedNow()?.let { list.command(command, null, side, it) }
        }
        if (side == Side.GUEST && connected && sentHold != holding()) {
            sentHold = holding()
            send(SignalingMessage.MusicRequest(command))
        }
        apply()
    }

    fun add(uris: List<Uri>) {
        notice = null
        if (!connected) {
            notice = uiText(R.string.music_needs_connection)
            onChanged()
            return
        }
        for (uri in uris) background {
            val (title, size) = describe(uri)
            main.post { if (!released) addOwn(uri, title, size) }
        }
    }

    private fun addOwn(uri: Uri, title: String, size: Long) {
        val id = UUID.randomUUID().toString()
        val problem = when {
            size <= 0 -> MusicError.Reason.UNREADABLE
            else -> {
                val pendingFull = state.tracks.size + pendingAdds.size >= SharedPlaylist.MAX_TRACKS
                val r = when {
                    size > SharedPlaylist.MAX_BYTES -> SharedPlaylist.AddResult.TOO_BIG
                    side == Side.HOST -> playlist!!.add(Track(id, title, size), now())
                    pendingFull -> SharedPlaylist.AddResult.FULL
                    else -> SharedPlaylist.AddResult.ADDED
                }
                reason(r)
            }
        }
        if (problem != null) {
            notice = rejected(MusicError(problem), title)
            onChanged()
            return
        }
        try {
            resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: SecurityException) {
            // Hay proveedores que solo dan acceso temporal; dura lo que la app.
        }
        locals[id] = Local(
            FileSource(size) { resolver.openInputStream(uri) ?: throw FileNotFoundException(title) }, uri, own = true,
        )
        if (side == Side.GUEST) {
            val m = SignalingMessage.MusicAdd(id, title, size)
            pendingAdds[id] = m
            if (connected) send(m)
        }
        probe(id)
        apply()
    }

    private fun describe(uri: Uri): Pair<String, Long> {
        var name: String? = null
        var size = -1L
        try {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use {
                if (it.moveToFirst()) {
                    name = it.getString(0)
                    if (!it.isNull(1)) size = it.getLong(1)
                }
            }
            if (size <= 0) size = resolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1
        } catch (e: Exception) {
            // Cada proveedor falla a su manera; sin tamaño, la canción se rechaza con aviso.
            Log.w(TAG, "No se puede leer el archivo elegido", e)
        }
        return (name?.substringBeforeLast('.')?.ifBlank { null } ?: "Audio").take(MAX_TITLE) to size
    }

    // ------------------------------------------------------------------ archivos

    /** Comprueba que este teléfono puede reproducirlo antes de darlo por listo. */
    private fun probe(id: String) = background {
        val local = locals[id] ?: return@background
        val p = MediaPlayer()
        val error = try {
            p.setDataSource(appContext, local.uri)
            p.prepare()
            local.durationMs = maxOf(0, p.duration).toLong()
            null
        } catch (e: Exception) {
            Log.w(TAG, "No reproducible", e)
            MusicError.Reason.UNPLAYABLE
        } finally {
            p.release()
        }
        main.post { if (!released) markLocal(id, error) }
    }

    private fun markLocal(id: String, error: MusicError.Reason?) {
        locals[id]?.playable = error == null
        if (side == Side.HOST) {
            if (error == null) playlist?.setHas(id, Side.HOST, now()) else playlist?.fail(id, error, now())
        } else {
            sharedNow()?.let { t ->
                if (error == null) playlist?.setHas(id, Side.GUEST, t) else playlist?.fail(id, error, t)
            }
            if (connected) send(SignalingMessage.MusicReady(id, error?.let(::MusicError)))
        }
        apply()
    }

    private fun received(id: String, part: File) {
        val file = files.commit(part)
        locals[id] = Local(FileSource(file.length()) { file.inputStream() }, Uri.fromFile(file), own = false)
        probe(id)
    }

    private val serverHandler = object : MusicFileServer.Handler {
        override fun source(id: String) = locals[id]?.source
        override fun destination(id: String, size: Long): File? {
            val expected = tracksSnapshot.firstOrNull { it.id == id && it.error == null }?.size
            if (expected == null || expected != size) return null
            if (!files.hasRoom(size)) {
                main.post { if (!released) markLocal(id, MusicError.Reason.NO_ROOM) }
                return null
            }
            return files.partFile(id)
        }
        override fun onReceived(id: String, part: File) = received(id, part)
        override fun onSourceFailed(id: String) {
            main.post { if (!released) markLocal(id, MusicError.Reason.UNPLAYABLE) }
        }
        override fun onProgress(id: String, done: Long, total: Long) = progress(id, done, total)
        override fun onFinished(id: String) = progress(null, 0, 1)
    }

    /** Copia de la lista para los hilos de red. */
    @Volatile private var tracksSnapshot: List<Track> = emptyList()
    @Volatile private var lastPercent = -1

    private fun progress(id: String?, done: Long, total: Long) {
        val percent = if (id == null) -1 else (done * 100 / total).toInt()
        if (percent == lastPercent) return
        lastPercent = percent
        main.post {
            if (released) return@post
            copyingId = id
            copyPercent = maxOf(0, percent)
            onChanged()
        }
    }

    /** Invitado: lanza la siguiente copia pendiente, de una en una y empezando por la que toca. */
    private fun pump() {
        if (side != Side.GUEST || !connected || copying != null || released) return
        val port = hostPort ?: return
        val host = hostAddress() ?: return
        val job = remote.tracks.filter { it.error == null }.sortedByDescending { it.id == remote.currentId }.firstOrNull {
            val local = locals[it.id]
            if (local == null) it.hostHas else !it.hostHas && local.playable && it.id !in uploaded
        } ?: return
        val local = locals[job.id]
        if (local == null && !files.hasRoom(job.size)) {
            markLocal(job.id, MusicError.Reason.NO_ROOM)
            // El error vuelve en el próximo estado; hasta entonces, no insistir.
            remote = remote.copy(tracks = remote.tracks.map { if (it.id == job.id) it.copy(error = MusicError(MusicError.Reason.NO_ROOM)) else it })
            return pump()
        }
        val client = MusicFileClient(host, port, secret)
        copying = client
        thread(name = "music-copy", isDaemon = true) {
            var sourceBroken = false
            val ok = try {
                if (local == null) {
                    val part = files.partFile(job.id)
                    client.get(job.id, job.size, part) { d, t -> progress(job.id, d, t) }
                    received(job.id, part)
                } else {
                    client.put(job.id, local.source) { d, t -> progress(job.id, d, t) }
                }
                true
            } catch (e: SourceException) {
                sourceBroken = true
                false
            } catch (e: Exception) {
                Log.w(TAG, "Copia interrumpida: ${e.message}")
                false
            }
            progress(null, 0, 1)
            main.post {
                copying = null
                if (released) return@post
                if (ok && local != null) uploaded.add(job.id)
                if (sourceBroken) {
                    uploaded.add(job.id)
                    markLocal(job.id, MusicError.Reason.UNPLAYABLE)
                }
                if (ok) pump() else main.postDelayed({ pump() }, RETRY_MS)
            }
        }
    }

    // ------------------------------------------------------------------ aplicar el estado

    private fun apply() {
        if (released) return
        val s = state
        tracksSnapshot = s.tracks
        // Lo que ya no está en la lista se borra (los originales, no: solo se suelta el acceso).
        val keep = s.tracks.mapTo(mutableSetOf()) { it.id }.apply { addAll(pendingAdds.keys) }
        locals.keys.filter { it !in keep }.forEach(::forget)

        val offset = offset()
        val current = s.currentId?.let { locals[it] }
        if (current == null || !current.playable || offset == null) {
            player.unload()
            player.follow(Timeline(false, s.held, 0, 0))
        } else {
            player.load(s.currentId!!, current.uri)
            player.follow(Timeline(s.running, s.held, s.positionMs, s.atMs - offset))
        }
        if (side == Side.HOST && connected && s.rev != sentRev) {
            sentRev = s.rev
            send(SignalingMessage.MusicSync(s))
        }
        pump()
        onChanged()
    }

    private fun forget(id: String) {
        val local = locals.remove(id) ?: return
        if (local.own) releaseUri(local.uri) else files.delete(id)
    }

    private fun releaseUri(uri: Uri) {
        if (locals.values.any { it.own && it.uri == uri }) return
        try {
            resolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: SecurityException) {
            // No se había guardado el acceso.
        }
    }

    private fun background(block: () -> Unit) {
        try { io.execute(block) } catch (_: RejectedExecutionException) { /* sesión terminada */ }
    }

    private fun now() = SystemClock.elapsedRealtime()
    private fun offset(): Long? = if (side == Side.HOST) 0 else clock.offsetMs
    private fun sharedNow(): Long? = offset()?.let { now() + it }

    companion object {
        private const val TAG = "MusicController"
        private const val MAX_TITLE = 120
        private const val CLOCK_BURST = 5
        private const val CLOCK_EVERY_MS = 10_000L
        private const val RETRY_MS = 2_000L

        private fun reason(r: SharedPlaylist.AddResult) = when (r) {
            SharedPlaylist.AddResult.FULL -> MusicError.Reason.FULL
            SharedPlaylist.AddResult.TOO_BIG -> MusicError.Reason.TOO_BIG
            SharedPlaylist.AddResult.ADDED, SharedPlaylist.AddResult.DUPLICATE -> null
        }

        private fun rejected(error: MusicError, title: String) = uiText(R.string.music_rejected, error.label, title)

        private fun folder(context: Context) = MusicFiles(File(context.cacheDir, MusicFiles.DIR_NAME))

        /** Restos de una sesión que se cerró mal. Solo sin sesión activa. */
        fun cleanUp(context: Context) {
            folder(context).clear()
            context.contentResolver.persistedUriPermissions.forEach {
                context.contentResolver.releasePersistableUriPermission(it.uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }
}
