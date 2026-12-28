package com.interconn.moto.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.interconn.moto.R
import com.interconn.moto.audio.MicMeter
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/** Barra con el nivel del micrófono y la marca que activa la voz (barra-microfono, design.md, D5). */
class MicLevelView(context: Context, attrs: AttributeSet?) : View(context, attrs) {

    private val track = paint(R.color.outline_soft)
    private val sent = paint(R.color.ok_on_surface)
    private val captured = paint(R.color.on_surface_muted)
    private val mark = paint(R.color.on_surface)
    private val barHeight = resources.getDimension(R.dimen.mic_bar_height)
    private val markWidth = resources.getDimension(R.dimen.mic_mark_width)

    var bar = MicBar.EMPTY
        set(value) {
            if (field == value) return
            field = value
            invalidate()
            onChanged?.invoke(value)
        }

    /** Para el texto que acompaña a la barra. */
    var onChanged: ((MicBar) -> Unit)? = null

    init {
        // El texto del micrófono ya lo cuenta; los niveles serían ruido para un lector de pantalla.
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val top = (height - barHeight) / 2
        val bottom = top + barHeight
        val r = barHeight / 2
        canvas.drawRoundRect(0f, top, w, bottom, r, r, track)
        if (bar.level > 0f) {
            // Nunca más estrecha que alta: con menos ancho, los extremos redondos se deforman.
            val end = maxOf(barHeight, w * bar.level)
            canvas.drawRoundRect(0f, top, end, bottom, r, r, if (bar.sent) sent else captured)
        }
        bar.mark?.let {
            val x = (w - markWidth) * it
            canvas.drawRect(x, 0f, x + markWidth, height.toFloat(), mark)
        }
    }

    private fun paint(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).also { it.color = context.getColor(color) }
}

/** Mueve la barra con las lecturas de [meter] mientras se vea; con null la deja vacía. */
fun bindMicLevel(view: MicLevelView, owner: LifecycleOwner, meter: Flow<MicMeter?>) {
    owner.lifecycleScope.launch {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            meter.distinctUntilChanged().collectLatest { source ->
                while (source != null) {
                    view.bar = MicBar.from(source.read(SystemClock.elapsedRealtime()))
                    delay(MicMeter.READ_EVERY_MS)
                }
                view.bar = MicBar.EMPTY
            }
        }
    }
}
