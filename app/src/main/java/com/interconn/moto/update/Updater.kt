package com.interconn.moto.update

import android.app.DownloadManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.os.storage.StorageManager
import android.util.Log
import androidx.core.content.IntentCompat
import com.interconn.moto.BuildConfig
import com.interconn.moto.R
import com.interconn.moto.diag.DiagEvent
import com.interconn.moto.diag.DiagLog
import com.interconn.moto.service.IntercomStore
import com.interconn.moto.work.WorkStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

enum class CheckState { IDLE, CHECKING, UP_TO_DATE, FAILED }

enum class UpdateStep { OFFER, DOWNLOADING, READY, PREPARING }

/** Dónde falló una actualización, para el diagnóstico. */
enum class UpdatePhase { FOLDER, SPACE, ENQUEUE, DOWNLOAD, VERIFY, PREPARE, INSTALL }

enum class UpdateError { DOWNLOAD, NO_SPACE, DAMAGED, CANCELLED, BUSY, BLOCKED, INSTALL }

data class UpdateState(
    val auto: Boolean = true,
    val check: CheckState = CheckState.IDLE,
    /** Versión más nueva que la instalada, o null. */
    val release: ReleaseInfo? = null,
    val step: UpdateStep = UpdateStep.OFFER,
    val percent: Int = 0,
    /** La descarga espera a que vuelva la conexión. */
    val waiting: Boolean = false,
    val error: UpdateError? = null,
    /** Con [UpdateError.NO_SPACE]: cuánto hace falta y cuánto hay. */
    val space: SpaceCheck? = null,
    /** Pantalla de confirmación de Android, pendiente de abrir. */
    val confirm: Intent? = null,
)

/** Busca, descarga e instala versiones publicadas en GitHub. Se usa desde el hilo principal. */
class Updater private constructor(private val context: Context) {
    private val store = UpdateStore(context.getSharedPreferences("updates", Context.MODE_PRIVATE))
    private val downloads = context.getSystemService(DownloadManager::class.java)
    private val installer = context.packageManager.packageInstaller
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var polling: Job? = null
    /** Sesión de instalación en curso; los avisos de las anteriores se ignoran. */
    private var sessionId = -1

    private val _state = MutableStateFlow(UpdateState(auto = store.auto))
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    init {
        val saved = store.release
        if (saved != null && UpdateRules.isNewer(saved, BuildConfig.VERSION_CODE)) {
            val step = if (store.downloadId != null) UpdateStep.DOWNLOADING else UpdateStep.OFFER
            _state.update { it.copy(release = saved, step = step) }
            if (step == UpdateStep.DOWNLOADING) poll()
        } else {
            // Ya está instalada, o no había nada.
            forget()
        }
    }

    fun canAct() = UpdateRules.canAct(
        IntercomStore.state.value.active, WorkStore.get(context).config.value.active,
    )

    fun setAuto(on: Boolean) {
        store.auto = on
        _state.update { it.copy(auto = on) }
    }

    /** Al abrir la app: en silencio, sin mostrar fallos. */
    fun checkOnOpen() {
        if (UpdateRules.autoCheckDue(store.auto, store.lastCheckMs, System.currentTimeMillis())) check(manual = false)
    }

    fun check(manual: Boolean) {
        val s = _state.value
        if (!ENABLED || !canAct() || s.check == CheckState.CHECKING) return
        if (s.step == UpdateStep.DOWNLOADING || s.step == UpdateStep.PREPARING) return
        _state.update { it.copy(check = CheckState.CHECKING) }
        scope.launch {
            val latest = withContext(Dispatchers.IO) { fetchLatest() }
            if (latest == null) {
                _state.update { it.copy(check = if (manual) CheckState.FAILED else CheckState.IDLE) }
                return@launch
            }
            store.lastCheckMs = System.currentTimeMillis()
            if (!UpdateRules.isNewer(latest, BuildConfig.VERSION_CODE)) {
                forget()
                _state.update { it.copy(check = CheckState.UP_TO_DATE) }
                return@launch
            }
            // Pudo empezar una descarga durante la consulta: se deja terminar.
            val current = _state.value
            if (latest != current.release && current.step != UpdateStep.DOWNLOADING && current.step != UpdateStep.PREPARING) {
                forget()
                store.release = latest
                _state.update { it.copy(release = latest) }
            }
            _state.update { it.copy(check = CheckState.IDLE) }
        }
    }

    fun download() {
        val s = _state.value
        val release = s.release ?: return
        if (s.step != UpdateStep.OFFER) return
        if (!canAct()) return fail(UpdateError.BUSY)
        deleteFiles()
        _state.update {
            it.copy(step = UpdateStep.DOWNLOADING, percent = 0, waiting = false, error = null, space = null)
        }
        polling?.cancel()
        polling = scope.launch {
            // El APK se copia entero otra vez al instalarlo.
            val space = withContext(Dispatchers.IO) { measure(release.size * 2) }
            val error = SpaceCheck.blocks(space)
            if (space != null && error == null) return@launch enqueue(release, space)
            fail(
                error ?: UpdateError.DOWNLOAD,
                phase = if (space == null) UpdatePhase.FOLDER else UpdatePhase.SPACE, space = space,
            )
        }
    }

    /** Puede tardar segundos: fuera del hilo principal. Null: Android no da la carpeta de la app. */
    private fun measure(needed: Long): SpaceCheck? {
        val folder = context.getExternalFilesDir(FOLDER) ?: return null
        val storage = context.getSystemService(StorageManager::class.java)
        val allocatable = try {
            storage.getAllocatableBytes(storage.getUuidForPath(folder))
        } catch (e: IOException) {
            Log.w(TAG, "Android no dice cuánto espacio hay", e)
            null
        }
        return SpaceCheck.of(needed, folder.usableSpace, allocatable)
    }

    private fun enqueue(release: ReleaseInfo, space: SpaceCheck) {
        val request = DownloadManager.Request(Uri.parse(release.apkUrl))
            .setTitle("${context.getString(R.string.app_name)} ${release.versionName}")
            .setMimeType("application/vnd.android.package-archive")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
            .setDestinationInExternalFilesDir(context, FOLDER, FILE)
        store.downloadId = try {
            downloads.enqueue(request)
        } catch (e: IllegalArgumentException) {
            // El gestor de descargas del sistema está desactivado.
            Log.w(TAG, "No se puede descargar", e)
            return fail(UpdateError.DOWNLOAD, phase = UpdatePhase.ENQUEUE, space = space)
        }
        poll()
    }

    fun cancelDownload() {
        polling?.cancel()
        deleteFiles()
        _state.update { it.copy(step = UpdateStep.OFFER, error = null) }
    }

    private fun poll() {
        polling?.cancel()
        polling = scope.launch {
            while (true) {
                val id = store.downloadId ?: return@launch
                val row = withContext(Dispatchers.IO) { query(id) }
                when (row?.status) {
                    // Quitada desde la notificación del sistema.
                    null -> {
                        store.downloadId = null
                        _state.update { it.copy(step = UpdateStep.OFFER) }
                        return@launch
                    }
                    DownloadManager.STATUS_SUCCESSFUL -> {
                        _state.update { it.copy(step = UpdateStep.READY, percent = 100, waiting = false) }
                        return@launch
                    }
                    DownloadManager.STATUS_FAILED -> {
                        deleteFiles()
                        val space = measureFor(1)
                        val noSpace = row.reason == DownloadManager.ERROR_INSUFFICIENT_SPACE
                        fail(
                            if (noSpace) space.errorOr(UpdateError.DOWNLOAD) else UpdateError.DOWNLOAD,
                            phase = UpdatePhase.DOWNLOAD, code = row.reason, space = space,
                        )
                        return@launch
                    }
                    else -> _state.update {
                        val size = it.release?.size ?: 1
                        it.copy(
                            step = UpdateStep.DOWNLOADING,
                            percent = (row.bytes * 100 / size).toInt().coerceIn(0, 100),
                            waiting = row.status == DownloadManager.STATUS_PAUSED,
                        )
                    }
                }
                delay(500)
            }
        }
    }

    private class Row(val status: Int, val reason: Int, val bytes: Long)

    private fun query(id: Long): Row? = downloads.query(DownloadManager.Query().setFilterById(id))?.use { c ->
        if (!c.moveToFirst()) return null
        Row(
            c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)),
            c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON)),
            c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)),
        )
    }

    /** Requiere que Android permita a la app instalar; lo pide [UpdateSheet]. */
    fun install() {
        val s = _state.value
        val release = s.release ?: return
        if (s.step != UpdateStep.READY) return
        if (!canAct()) return fail(UpdateError.BUSY, UpdateStep.READY)
        _state.update { it.copy(step = UpdateStep.PREPARING, error = null) }
        scope.launch {
            val apk = File(context.getExternalFilesDir(FOLDER), FILE)
            val intact = withContext(Dispatchers.IO) {
                try { UpdateRules.matches(apk, release) } catch (e: IOException) { false }
            }
            if (!intact) {
                deleteFiles()
                return@launch fail(UpdateError.DAMAGED, phase = UpdatePhase.VERIFY)
            }
            try {
                sessionId = withContext(Dispatchers.IO) { copyToSession(apk, release) }
            } catch (e: IOException) {
                Log.w(TAG, "No se pudo preparar la instalación", e)
                val space = measureFor(1)
                return@launch fail(
                    if (space.enough) UpdateError.INSTALL else UpdateError.NO_SPACE, UpdateStep.READY,
                    phase = UpdatePhase.PREPARE, space = space,
                )
            }
            // Copiar tarda unos segundos: pudo empezar una sesión.
            if (!canAct()) {
                abandonSessions()
                return@launch fail(UpdateError.BUSY, UpdateStep.READY)
            }
            commit(sessionId)
        }
    }

    private fun copyToSession(apk: File, release: ReleaseInfo): Int {
        abandonSessions()
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(context.packageName)
        params.setSize(release.size)
        if (Build.VERSION.SDK_INT >= 31) {
            params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED)
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("base.apk", 0, release.size).use { out ->
                apk.inputStream().use { it.copyTo(out, 64 * 1024) }
                session.fsync(out)
            }
        }
        return id
    }

    private fun commit(id: Int) {
        // Mutable: Android añade el resultado al intent.
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
        val result = PendingIntent.getBroadcast(context, id, Intent(context, UpdateReceiver::class.java), flags)
        try {
            installer.openSession(id).use { it.commit(result.intentSender) }
        } catch (e: IOException) {
            Log.w(TAG, "No se pudo instalar", e)
            fail(UpdateError.INSTALL, UpdateStep.READY, phase = UpdatePhase.INSTALL)
        }
    }

    /** Respuesta de Android a la instalación. Si sale bien, la app ya se ha cerrado. */
    internal fun onInstallResult(intent: Intent) {
        if (intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1) != sessionId) return
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                // Lo abre la pantalla visible: Android no deja hacerlo desde segundo plano.
                _state.update { it.copy(step = UpdateStep.READY, confirm = confirm) }
            }
            PackageInstaller.STATUS_SUCCESS -> Unit
            else -> {
                Log.w(TAG, "Instalación $status: ${intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)}")
                scope.launch {
                    val space = measureFor(1)
                    fail(
                        when (status) {
                            PackageInstaller.STATUS_FAILURE_ABORTED -> UpdateError.CANCELLED
                            PackageInstaller.STATUS_FAILURE_STORAGE -> space.errorOr(UpdateError.INSTALL)
                            PackageInstaller.STATUS_FAILURE_BLOCKED -> UpdateError.BLOCKED
                            else -> UpdateError.INSTALL
                        },
                        UpdateStep.READY, phase = UpdatePhase.INSTALL, code = status, space = space,
                    )
                }
            }
        }
    }

    /** Entrega una sola vez la confirmación de Android, si todavía se puede instalar. */
    fun takeConfirm(): Intent? {
        val confirm = _state.value.confirm ?: return null
        _state.update { it.copy(confirm = null) }
        if (canAct()) return confirm
        fail(UpdateError.BUSY, UpdateStep.READY)
        return null
    }

    /** Espacio para [copies] copias del APK, tras un fallo. */
    private suspend fun measureFor(copies: Int): SpaceCheck {
        val needed = (_state.value.release?.size ?: 0) * copies
        return withContext(Dispatchers.IO) { measure(needed) } ?: SpaceCheck(needed, null)
    }

    /** @param phase dónde falló, para el diagnóstico; null si no es un fallo, sino que ahora no se puede. */
    private fun fail(
        error: UpdateError,
        step: UpdateStep = UpdateStep.OFFER,
        phase: UpdatePhase? = null,
        code: Int? = null,
        space: SpaceCheck? = null,
    ) {
        if (phase != null) {
            DiagLog.get(context).add(DiagEvent.UpdateFailed(phase, error, code, space?.needed, space?.available))
        }
        _state.update { it.copy(step = step, error = error, space = space, confirm = null) }
    }

    /** Ya no hay versión que ofrecer. */
    private fun forget() {
        polling?.cancel()
        deleteFiles()
        store.release = null
        _state.update { it.copy(release = null, step = UpdateStep.OFFER, percent = 0, error = null, confirm = null) }
    }

    private fun deleteFiles() {
        store.downloadId?.let { downloads.remove(it) }
        store.downloadId = null
        context.getExternalFilesDir(FOLDER)?.listFiles()?.forEach { it.delete() }
    }

    private fun abandonSessions() {
        for (session in installer.mySessions) {
            try {
                installer.abandonSession(session.sessionId)
            } catch (e: SecurityException) {
                Log.w(TAG, "Sesión ajena o ya cerrada", e)
            }
        }
    }

    private fun fetchLatest(): ReleaseInfo? {
        val connection = try {
            URL(ReleaseInfo.LATEST_URL).openConnection() as HttpURLConnection
        } catch (e: IOException) {
            return null
        }
        return try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            connection.useCaches = false
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
            connection.inputStream.use { ReleaseInfo.decode(it.readAtMost(ReleaseInfo.MAX_JSON_BYTES) ?: return null) }
        } catch (e: IOException) {
            Log.i(TAG, "No se pudo consultar la última versión: ${e.message}")
            null
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        /** El APK de depuración lleva otra firma: no puede instalar lo publicado. */
        val ENABLED = !BuildConfig.DEBUG
        private const val TAG = "Updater"
        private const val FOLDER = "updates"
        private const val FILE = "duo-ride.apk"

        // Solo guarda el contexto de la aplicación.
        @android.annotation.SuppressLint("StaticFieldLeak")
        @Volatile private var instance: Updater? = null

        fun get(context: Context): Updater = instance ?: synchronized(this) {
            instance ?: Updater(context.applicationContext).also { instance = it }
        }
    }
}

/** Texto completo, o null si pasa de [max] bytes. */
internal fun java.io.InputStream.readAtMost(max: Int): String? {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(8 * 1024)
    while (true) {
        val read = read(buffer)
        if (read < 0) return out.toString("UTF-8")
        if (out.size() + read > max) return null
        out.write(buffer, 0, read)
    }
}

/** Recibe de Android el resultado de la instalación. */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = Updater.get(context).onInstallResult(intent)
}
