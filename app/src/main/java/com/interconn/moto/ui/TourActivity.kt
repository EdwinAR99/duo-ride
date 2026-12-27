package com.interconn.moto.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.activity.addCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.interconn.moto.R
import com.interconn.moto.databinding.ActivityTourBinding
import com.interconn.moto.databinding.ItemTourBinding

/**
 * Recorrido del primer uso: explica la app y pide cada permiso en el paso que dice para qué sirve
 * (spec user-guide). Se da por visto al terminarlo o saltarlo, no al abrirlo.
 */
class TourActivity : AppCompatActivity() {

    private lateinit var binding: ActivityTourBinding
    private lateinit var store: GuideStore
    private val steps = TourStep.entries
    private val pages = Pages()

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            // Vacío si el aviso se interrumpió: el usuario no respondió.
            store.addAsked(result.keys)
            pages.notifyDataSetChanged()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        store = GuideStore(this)
        binding = ActivityTourBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.padForSystemBars()

        binding.progress.max = steps.size
        binding.pager.adapter = pages
        binding.pager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) = renderNavigation(position)
        })
        binding.skipButton.setOnClickListener { close() }
        binding.backButton.setOnClickListener { binding.pager.currentItem-- }
        binding.nextButton.setOnClickListener { if (isLast()) close() else binding.pager.currentItem++ }
        onBackPressedDispatcher.addCallback(this) {
            if (binding.pager.currentItem > 0) binding.pager.currentItem-- else close()
        }
    }

    /** Al volver de los ajustes de Android puede haber cambiado cualquier permiso. */
    override fun onResume() {
        super.onResume()
        pages.notifyDataSetChanged()
    }

    private fun isLast() = binding.pager.currentItem == steps.lastIndex

    private fun close() {
        store.tourSeen = true
        finish()
    }

    private fun renderNavigation(position: Int) {
        binding.stepText.text = getString(R.string.tour_step, position + 1, steps.size)
        binding.progress.setProgressCompat(position + 1, true)
        binding.backButton.isInvisible = position == 0
        binding.nextButton.setText(if (position == steps.lastIndex) R.string.tour_done else R.string.tour_next)
        binding.skipButton.isInvisible = position == steps.lastIndex
    }

    private fun openAppSettings() =
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))

    private fun bind(b: ItemTourBinding, step: TourStep) {
        val page = pageOf(step)
        b.icon.setImageResource(page.icon)
        b.title.setText(page.title)
        b.body.setText(page.body)
        if (step == TourStep.SCREEN_OFF) bindBattery(b) else bindPermission(b, step, page)
    }

    private fun bindPermission(b: ItemTourBinding, step: TourStep, page: Page) {
        val permissions = AppPermissions.forStep(step, Build.VERSION.SDK_INT).map { it.name }
        b.permissionCard.isVisible = permissions.isNotEmpty()
        if (permissions.isEmpty()) return
        val missing = permissions.filterNot(::isGranted)
        val rejected = missing.filter { it in store.asked }
        b.why.setText(page.why)
        b.granted.isVisible = missing.isEmpty()
        b.granted.setText(R.string.tour_granted)
        b.denied.isVisible = rejected.isNotEmpty()
        if (page.denied != 0) b.denied.setText(page.denied)
        b.allowButton.isVisible = missing.isNotEmpty()
        b.allowButton.setText(R.string.tour_allow)
        b.allowButton.setOnClickListener {
            permissionLauncher.launch(
                AppPermissions.toRequest(step, Build.VERSION.SDK_INT, ::isGranted).toTypedArray(),
            )
        }
        // Android no avisa del rechazo definitivo; cerrar el aviso sin responder da la misma señal,
        // así que "Permitir" no desaparece (design.md, D4).
        b.settingsButton.isVisible = rejected.any { !shouldShowRequestPermissionRationale(it) }
        b.settingsButton.setOnClickListener { openAppSettings() }
    }

    private fun bindBattery(b: ItemTourBinding) {
        val excluded = BatterySaver.isExcluded(this)
        b.permissionCard.isVisible = true
        b.why.setText(R.string.tour_battery_why)
        b.granted.isVisible = excluded
        b.granted.setText(R.string.tour_battery_done)
        b.denied.isVisible = false
        b.allowButton.isVisible = !excluded
        b.allowButton.setText(R.string.battery_allow)
        b.allowButton.setOnClickListener { BatterySaver.requestExclusion(this) }
        b.settingsButton.isVisible = false
    }

    private class Page(val icon: Int, val title: Int, val body: Int, val why: Int = 0, val denied: Int = 0)

    private fun pageOf(step: TourStep) = when (step) {
        TourStep.WELCOME -> Page(R.drawable.ic_headset, R.string.tour_welcome_title, R.string.tour_welcome_body)
        TourStep.CONNECT -> Page(
            R.drawable.ic_phone_share, R.string.guide_connect_title, R.string.guide_connect_body,
            when {
                Build.VERSION.SDK_INT >= 33 -> R.string.tour_connect_why
                Build.VERSION.SDK_INT >= 31 -> R.string.tour_connect_why_31
                else -> R.string.tour_connect_why_29
            },
            R.string.tour_connect_denied,
        )
        TourStep.SCAN -> Page(
            R.drawable.ic_qr, R.string.tour_scan_title, R.string.tour_scan_body,
            R.string.tour_scan_why, R.string.tour_scan_denied,
        )
        TourStep.TALK -> Page(
            R.drawable.ic_mic, R.string.tour_talk_title, R.string.tour_talk_body,
            R.string.tour_talk_why, R.string.tour_talk_denied,
        )
        TourStep.CALLS -> Page(
            R.drawable.ic_phone, R.string.tour_calls_title, R.string.tour_calls_body,
            R.string.tour_calls_why, R.string.tour_calls_denied,
        )
        TourStep.NOTIFICATION -> Page(
            R.drawable.ic_notifications, R.string.tour_notification_title, R.string.tour_notification_body,
            R.string.tour_notification_why, R.string.tour_notification_denied,
        )
        TourStep.SCREEN_OFF -> Page(R.drawable.ic_battery, R.string.tour_battery_title, R.string.tour_battery_body)
        TourStep.MUSIC -> Page(R.drawable.ic_music, R.string.guide_music_title, R.string.guide_music_body)
        TourStep.SETTINGS -> Page(R.drawable.ic_tune, R.string.guide_settings_title, R.string.guide_settings_body)
    }

    private inner class Pages : RecyclerView.Adapter<PageHolder>() {
        override fun getItemCount() = steps.size
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            PageHolder(ItemTourBinding.inflate(LayoutInflater.from(parent.context), parent, false))
        override fun onBindViewHolder(holder: PageHolder, position: Int) = bind(holder.binding, steps[position])
    }

    private class PageHolder(val binding: ItemTourBinding) : RecyclerView.ViewHolder(binding.root)
}
