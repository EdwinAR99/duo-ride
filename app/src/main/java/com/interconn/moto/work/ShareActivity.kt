package com.interconn.moto.work

import android.app.Application
import android.content.ContentResolver
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.IntentCompat
import androidx.core.view.isVisible
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import com.interconn.moto.R
import com.interconn.moto.databinding.ActivityShareBinding
import com.interconn.moto.service.IntercomStore
import com.interconn.moto.ui.padForSystemBars
import com.interconn.moto.ui.setStatusBarIconsFor
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ShareState { SENDING, SENT, NO_ANSWER, BAD_IMAGE, INTERCOM_ACTIVE, NOT_LINKED, IS_BIKE }

/** Sobrevive a los giros de pantalla: el envío no se repite. */
class ShareViewModel(app: Application) : AndroidViewModel(app) {
    val state = MutableStateFlow<ShareState?>(null)
    private var image: ByteArray? = null
    private var offer: ImageOffer? = null
    private var job: Job? = null

    fun start(uri: Uri?) {
        if (state.value != null) return
        val block = ModeRules.shareBlock(
            WorkStore.get(getApplication()).config.value, IntercomStore.state.value.active,
        )
        if (block != null) {
            state.value = when (block) {
                ModeRules.ShareBlock.INTERCOM_ACTIVE -> ShareState.INTERCOM_ACTIVE
                ModeRules.ShareBlock.NOT_LINKED -> ShareState.NOT_LINKED
                ModeRules.ShareBlock.IS_BIKE -> ShareState.IS_BIKE
            }
            return
        }
        state.value = ShareState.SENDING
        job = viewModelScope.launch {
            image = withContext(Dispatchers.IO) { uri?.let(::prepare) }
            if (image == null) state.value = ShareState.BAD_IMAGE else send()
        }
    }

    /** Otra captura con esta pantalla aún abierta: se olvida la anterior, haya llegado o no. */
    fun restart(uri: Uri?) {
        job?.cancel()
        offer?.close()
        image = null
        state.value = null
        start(uri)
    }

    fun retry() {
        if (state.value != ShareState.NO_ANSWER) return
        state.value = ShareState.SENDING
        job = viewModelScope.launch { send() }
    }

    private suspend fun send() {
        val key = WorkStore.get(getApplication()).config.value.key
        val data = image
        if (key == null || data == null) {
            state.value = ShareState.NOT_LINKED
            return
        }
        // Un envío anterior que siga abierto ocuparía el puerto.
        current?.close()
        val new = ImageOffer(key, data)
        offer = new
        current = new
        val delivered = withContext(Dispatchers.IO) {
            try {
                new.open()
                new.await(OFFER_MS)
            } catch (e: IOException) {
                false
            }
        }
        state.value = if (delivered) ShareState.SENT else ShareState.NO_ANSWER
    }

    /** Volver a codificar valida el archivo y le quita los metadatos (D5). Null si no se puede abrir. */
    private fun prepare(uri: Uri): ByteArray? {
        if (uri.scheme != ContentResolver.SCHEME_CONTENT) return null
        return try {
            val source = ImageDecoder.createSource(getApplication<Application>().contentResolver, uri)
            val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val longest = maxOf(info.size.width, info.size.height)
                if (longest > MAX_SIDE) {
                    decoder.setTargetSize(
                        (info.size.width * MAX_SIDE / longest).coerceAtLeast(1),
                        (info.size.height * MAX_SIDE / longest).coerceAtLeast(1),
                    )
                }
            }
            ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray()
                .takeIf { it.size in 1..MAX_IMAGE_BYTES }
        } catch (e: IOException) {
            null
        } catch (e: SecurityException) {
            null
        }
    }

    override fun onCleared() {
        offer?.close()
    }

    private companion object {
        const val OFFER_MS = 30_000L
        const val MAX_SIDE = 2_400
        @Volatile var current: ImageOffer? = null
    }
}

/** Destino de Compartir: envía la captura al teléfono de la moto y dice si llegó (spec destination-handoff). */
class ShareActivity : AppCompatActivity() {

    private val model: ShareViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val binding = ActivityShareBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.padForSystemBars()
        binding.closeButton.setOnClickListener { finish() }
        binding.retryButton.setOnClickListener { model.retry() }
        binding.setupButton.setOnClickListener {
            startActivity(Intent(this, WorkActivity::class.java))
            finish()
        }
        model.start(streamOf(intent))
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                model.state.collect { if (it != null) render(binding, it) }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        model.restart(streamOf(intent))
    }

    private fun streamOf(intent: Intent) = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)

    private fun render(b: ActivityShareBinding, state: ShareState) {
        val sending = state == ShareState.SENDING
        // Al bloquearse a mitad, Android podría detener el envío.
        if (sending) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val (background, foreground) = when (state) {
            ShareState.SENDING -> R.color.surface to R.color.on_surface
            ShareState.SENT -> R.color.ok_bg to R.color.ok_text
            else -> R.color.off_bg to R.color.off_text
        }
        val color = getColor(foreground)
        b.root.setBackgroundColor(getColor(background))
        setStatusBarIconsFor(getColor(background))
        b.icon.imageTintList = ColorStateList.valueOf(color)
        b.title.setTextColor(color)
        b.detail.setTextColor(color)
        b.progress.isVisible = sending
        b.icon.isVisible = !sending
        b.icon.setImageResource(if (state == ShareState.SENT) R.drawable.ic_check else R.drawable.ic_error)
        val (title, detail) = when (state) {
            ShareState.SENDING -> R.string.share_sending to R.string.share_sending_detail
            ShareState.SENT -> R.string.share_sent to R.string.share_sent_detail
            ShareState.NO_ANSWER -> R.string.share_no_answer to R.string.share_no_answer_detail
            ShareState.BAD_IMAGE -> R.string.share_bad_image to R.string.share_bad_image_detail
            ShareState.INTERCOM_ACTIVE -> R.string.share_blocked to R.string.share_intercom_active
            ShareState.NOT_LINKED -> R.string.share_blocked to R.string.share_not_linked
            ShareState.IS_BIKE -> R.string.share_blocked to R.string.share_is_bike
        }
        b.title.setText(title)
        b.detail.setText(detail)
        b.retryButton.isVisible = state == ShareState.NO_ANSWER
        b.setupButton.isVisible = state == ShareState.NOT_LINKED || state == ShareState.IS_BIKE
        b.closeButton.setText(if (sending) R.string.cancel else R.string.work_close)
    }
}
