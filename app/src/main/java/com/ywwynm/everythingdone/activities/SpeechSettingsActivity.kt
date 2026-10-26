package com.ywwynm.everythingdone.activities

import android.text.format.Formatter
import android.view.View
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.widget.Toolbar
import androidx.core.content.ContextCompat
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.ywwynm.everythingdone.App
import com.ywwynm.everythingdone.R
import com.ywwynm.everythingdone.fragments.AlertDialogFragment
import com.ywwynm.everythingdone.speech.SpeechMicrophonePermission
import com.ywwynm.everythingdone.speech.SpeechAssets
import com.ywwynm.everythingdone.speech.SpeechDownloadWorker
import com.ywwynm.everythingdone.speech.SpeechDownloadPrompt
import com.ywwynm.everythingdone.speech.SpeechInput
import com.ywwynm.everythingdone.speech.SpeechPreferences
import com.ywwynm.everythingdone.speech.SpeechVariant
import com.ywwynm.everythingdone.utils.BackgroundUtil
import com.ywwynm.everythingdone.utils.DisplayUtil
import com.ywwynm.everythingdone.utils.EdgeEffectUtil
import com.ywwynm.everythingdone.views.GradientRippleDrawable

/** 沿用空间照片的组件行与粒子设置的连续渐变顶栏。 */
class SpeechSettingsActivity : EverythingDoneBaseActivity() {
    private lateinit var enabled: CheckBox
    private lateinit var saveAudio: CheckBox
    private val components = mutableListOf<ComponentRow>()
    private var refreshing = false
    private var work: WorkInfo? = null
    private val downloading get() = work?.state?.isFinished == false

    private class ComponentRow(val root: View, val variant: SpeechVariant?) {
        val radio: RadioButton = root.findViewById(R.id.rb_speech_component)
        val title: TextView = root.findViewById(R.id.tv_speech_component_title)
        val description: TextView = root.findViewById(R.id.tv_speech_component_description)
        val status: TextView = root.findViewById(R.id.tv_speech_component_status)
        val action: ImageView = root.findViewById(R.id.btn_speech_component)
        val delete: ImageView = root.findViewById(R.id.iv_speech_component_delete)
        val key get() = variant?.let { "model-${it.chunkMs}" } ?: "runtime"
    }

    override fun getLayoutResource() = R.layout.activity_speech_settings
    override fun initMembers() {}
    override fun onResume() { super.onResume(); SpeechInput.refreshMicrophonePermission(); refresh() }
    override fun findViews() {
        enabled = f(R.id.cb_speech_enable)
        saveAudio = f(R.id.cb_speech_save_audio)
        components += ComponentRow(f(R.id.row_speech_runtime), null)
        components += ComponentRow(f(R.id.row_speech_model_480), SpeechVariant.MS480)
        components += ComponentRow(f(R.id.row_speech_model_160), SpeechVariant.MS160)
    }
    override fun initUI() {
        DisplayUtil.expandLayoutToStatusBarAboveLollipop(this)
        DisplayUtil.expandStatusBarViewAboveKitkat(f(R.id.view_status_bar))
        DisplayUtil.darkStatusBar(this)
        val accent = App.defaultAccentBackground
        BackgroundUtil.applyBackground(f<View>(R.id.ll_speech_header), accent)
        val scroll = f<ScrollView>(R.id.speech_settings_scroll)
        DisplayUtil.applyBottomInsetAsScrollPadding(scroll)
        EdgeEffectUtil.forScrollView(scroll, accent.color)
        listOf(R.id.tv_title_group_speech_input, R.id.tv_title_group_speech_runtime, R.id.tv_title_group_speech_models).forEach { id ->
            val title = f<TextView>(id)
            BackgroundUtil.applyTextBackground(title, accent)
            title.compoundDrawablesRelative[0]?.let { source ->
                val icon = BackgroundUtil.tintDrawable(resources, source, accent)
                icon?.setBounds(0, 0, dp(20), dp(20))
                title.setCompoundDrawablesRelative(icon, null, null, null)
            }
        }
        listOf(enabled, saveAudio).forEach { checkbox ->
            BackgroundUtil.applyCheckboxAccent(checkbox, accent, footprintDp = BackgroundUtil.CHECKBOX_LABEL_ROW_FOOTPRINT_DP, uncheckedGradient = true)
            GradientRippleDrawable.applyCheckboxRipple(checkbox, accent)
        }
        listOf(R.id.row_speech_enable, R.id.row_speech_save_audio).forEach { id ->
            GradientRippleDrawable.applyAccentRowRipple(f(id), accent, accent.representativeColor())
        }
        components.forEach { row ->
            val variant = row.variant
            row.title.setText(when (variant) {
                null -> R.string.speech_runtime_name
                SpeechVariant.MS480 -> R.string.speech_model_480
                SpeechVariant.MS160 -> R.string.speech_model_160
            })
            row.radio.visibility = if (variant == null) View.GONE else View.VISIBLE
            row.radio.contentDescription = row.title.text
            if (variant != null) {
                // 行首使用默认 24dp 占位：16dp 行留白 + 12dp 半宽 = 组图标中心 28dp。
                BackgroundUtil.applyRadioAccent(row.radio, accent, uncheckedGradient = true)
                GradientRippleDrawable.applyCheckboxRipple(row.radio, accent)
            }
            GradientRippleDrawable.applyAccentRowRipple(row.root, accent, accent.representativeColor())
            listOf(row.action, row.delete).forEach { it.background = GradientRippleDrawable(accent, shapeOval = true) }
            row.delete.setImageDrawable(DisplayUtil.opaqueTintDrawable(this, ContextCompat.getDrawable(this, R.drawable.vec_ic_delete), ContextCompat.getColor(this, R.color.app_chrome_control_unchecked)))
        }
        refresh()
    }
    override fun setActionbar() {
        val toolbar = f<Toolbar>(R.id.actionbar)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = getString(R.string.speech_page_title)
        val color = BackgroundUtil.onColor(App.defaultAccentBackground, BackgroundUtil.ON_ALPHA_PRIMARY)
        toolbar.setTitleTextColor(color)
        toolbar.navigationIcon?.let { toolbar.navigationIcon = DisplayUtil.opaqueTintDrawable(this, it, color) }
        toolbar.setNavigationOnClickListener { finish() }
    }
    override fun setEvents() {
        f<View>(R.id.row_speech_enable).setOnClickListener { enabled.toggle() }
        f<View>(R.id.row_speech_save_audio).setOnClickListener { saveAudio.toggle() }
        enabled.setOnCheckedChangeListener { _, checked ->
            if (!refreshing) {
                if (!checked) { SpeechPreferences.setEnabled(this, false); SpeechInput.settingsChanged(); refresh() }
                else if (!SpeechAssets.ready(this)) download(SpeechPreferences.variant(this).chunkMs, true)
                else enable()
            }
        }
        saveAudio.setOnCheckedChangeListener { _, checked -> if (!refreshing) SpeechPreferences.setSaveAudio(this, checked) }
        components.forEach { row ->
            val select = View.OnClickListener {
                if (!downloading) {
                    if (!installed(row)) download(row.variant?.chunkMs ?: 0)
                    else {
                        row.variant?.let { SpeechPreferences.setVariant(this, it); SpeechInput.settingsChanged() }
                        refresh()
                    }
                }
            }
            row.root.setOnClickListener(select)
            row.radio.setOnClickListener(select)
            row.action.setOnClickListener {
                if (downloading) WorkManager.getInstance(this).cancelUniqueWork(SpeechDownloadWorker.WORK)
                else download(row.variant?.chunkMs ?: 0)
            }
            row.delete.setOnClickListener { if (!downloading) confirm(getString(R.string.speech_delete_confirm)) {
                if (downloading) return@confirm
                if (row.variant == null || SpeechPreferences.variant(this) == row.variant) SpeechPreferences.setEnabled(this, false)
                SpeechInput.deleteAssets(row.variant) { refresh() }
            } }
        }
        WorkManager.getInstance(this).getWorkInfosForUniqueWorkLiveData(SpeechDownloadWorker.WORK).observe(this) { rows ->
            val lastId = getSharedPreferences("offline-speech", MODE_PRIVATE).getString("last-download", null)
            work = rows.firstOrNull { !it.state.isFinished } ?: rows.firstOrNull { it.id.toString() == lastId }
            refresh()
            if (work?.state == WorkInfo.State.SUCCEEDED) SpeechInput.preload()
        }
        SpeechInput.state.observe(this) { refresh() }
    }
    private fun installed(row: ComponentRow) = row.variant?.let { SpeechAssets.modelReady(this, it) } ?: SpeechAssets.runtimeReady(this)
    private fun enable() {
        SpeechPreferences.setEnabled(this, true)
        SpeechInput.settingsChanged()
        SpeechMicrophonePermission.request(this, changed = ::refresh)
        refresh()
    }
    private fun download(chunk: Int, enableAfter: Boolean = false) {
        if (downloading) { refresh(); return }
        val runtime = if (SpeechAssets.runtimeReady(this)) 0L else SpeechAssets.RUNTIME_SIZE
        val model = SpeechVariant.entries.firstOrNull { it.chunkMs == chunk }
        val bytes = runtime + if (model != null && !SpeechAssets.modelReady(this, model)) model.archiveSize else 0
        if (bytes == 0L) { if (enableAfter) enable(); return }
        refresh()
        val name = SpeechDownloadPrompt.componentName(this, model)
        SpeechDownloadPrompt.request(this, name, bytes) { allowMetered ->
            if (enableAfter) enable()
            SpeechDownloadWorker.enqueue(this, chunk, allowMetered)
        }
    }
    private fun refresh() {
        refreshing = true
        enabled.isChecked = SpeechPreferences.enabled(this)
        saveAudio.isChecked = SpeechPreferences.saveAudio(this)
        val component = work?.outputData?.getString("component") ?: work?.progress?.getString("component")
            ?: if (SpeechAssets.runtimeReady(this)) {
                components.firstOrNull { it.variant != null && it.key in work?.tags.orEmpty() }?.key ?: "runtime"
            } else "runtime"
        components.forEach { row ->
            val ready = installed(row)
            val active = downloading && component == row.key
            val selected = ready && SpeechPreferences.variant(this) == row.variant
            val size = Formatter.formatFileSize(this, if (ready) {
                row.variant?.let { SpeechAssets.modelInstalledBytes(this, it) } ?: SpeechAssets.runtimeInstalledBytes(this)
            } else row.variant?.archiveSize ?: SpeechAssets.RUNTIME_SIZE)
            val description = row.variant?.let { getString(R.string.speech_model_info, it.chunkMs) }
                ?: getString(R.string.speech_runtime_info)
            row.description.text = if (row.variant == null && !ready) {
                getString(R.string.speech_description_download_size, description, size)
            } else description
            row.radio.visibility = if (row.variant != null && ready) View.VISIBLE else View.GONE
            row.root.findViewById<LinearLayout>(R.id.ll_speech_component_text).let { text ->
                val margin = if (row.radio.visibility == View.VISIBLE) {
                    resources.getDimensionPixelSize(R.dimen.settings_leading_control_text_gap)
                } else 0
                val params = text.layoutParams as LinearLayout.LayoutParams
                if (params.marginStart != margin) {
                    params.marginStart = margin
                    text.layoutParams = params
                }
            }
            row.root.isEnabled = !downloading
            row.root.alpha = if (!downloading || active) 1f else .4f
            row.radio.isChecked = selected
            row.radio.isEnabled = !downloading
            row.status.text = when {
                active && work?.state == WorkInfo.State.ENQUEUED -> getString(R.string.speech_download_waiting, size)
                active -> SpeechDownloadWorker.progressText(this, work?.progress)
                selected -> getString(R.string.spatial_model_enabled, size)
                ready -> getString(if (row.variant == null) R.string.spatial_runtime_installed else R.string.spatial_model_installed, size)
                work?.state == WorkInfo.State.FAILED && component == row.key -> getString(
                    R.string.spatial_model_failed, SpeechDownloadWorker.failureText(this, work?.outputData)
                )
                row.variant == null -> getString(R.string.spatial_model_not_downloaded_short)
                else -> getString(R.string.spatial_model_not_downloaded, size)
            }
            row.action.visibility = if (!ready || active) View.VISIBLE else View.GONE
            row.action.isEnabled = !downloading || active
            row.action.alpha = 1f
            row.action.contentDescription = getString(if (active) R.string.cancel else R.string.spatial_download)
            row.action.setImageDrawable(DisplayUtil.opaqueTintDrawable(this, ContextCompat.getDrawable(this, if (active) R.drawable.vec_ic_download_cancel else R.drawable.vec_ic_download), ContextCompat.getColor(this, R.color.app_chrome_control_unchecked)))
            row.delete.visibility = if (ready && !active) View.VISIBLE else View.GONE
            row.delete.isEnabled = !downloading
            row.delete.alpha = 1f
        }
        refreshing = false
    }
    private fun confirm(message: String, action: () -> Unit) {
        val title = getString(R.string.speech_page_title)
        val yes = getString(android.R.string.ok)
        val no = getString(android.R.string.cancel)
        AlertDialogFragment().apply {
            setTitle(title); setContent(message)
            setTitleBackground(App.defaultAccentBackground); setConfirmBackground(App.defaultAccentBackground)
            setConfirmText(yes); setCancelText(no); setShowCancel(true)
            setConfirmListener(object : AlertDialogFragment.ConfirmListener { override fun onConfirm() { action() } })
        }.show(supportFragmentManager, "speech-confirm")
    }
    private fun dp(value: Int) = (resources.displayMetrics.density * value).toInt()
}
