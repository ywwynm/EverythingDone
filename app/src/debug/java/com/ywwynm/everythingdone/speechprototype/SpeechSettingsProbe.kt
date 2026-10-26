package com.ywwynm.everythingdone.speechprototype

import android.app.Activity
import android.app.Instrumentation
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import android.text.format.Formatter
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.RadioButton
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatDelegate
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.ywwynm.everythingdone.Def
import com.ywwynm.everythingdone.R
import com.ywwynm.everythingdone.activities.SettingsActivity
import com.ywwynm.everythingdone.activities.SpeechSettingsActivity
import com.ywwynm.everythingdone.settings.SettingsAlignmentChecks
import com.ywwynm.everythingdone.speech.SpeechAssets
import com.ywwynm.everythingdone.speech.SpeechDownloadWorker
import com.ywwynm.everythingdone.speech.SpeechDownloadPrompt
import com.ywwynm.everythingdone.speech.SpeechInput
import com.ywwynm.everythingdone.speech.SpeechPreferences
import com.ywwynm.everythingdone.speech.SpeechVariant
import com.ywwynm.everythingdone.utils.LocaleUtil
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** 仅 Debug：默认重放页面状态；显式 download 模式实际下载，并恢复原组件与偏好。所有模式均不创建记事。 */
class SpeechSettingsProbe : Instrumentation() {
    private var args = Bundle()
    private var host: Activity? = null
    private lateinit var output: File
    private val failures = JSONArray()
    private val samples = JSONArray()
    private var checks = 0
    private val hiddenAssets = mutableListOf<Pair<File, File>>()
    private val generatedFiles = mutableListOf<File>()
    private var probeDownloadId: UUID? = null
    private val alignment = SettingsAlignmentChecks(::verify, samples)

    override fun onCreate(arguments: Bundle?) { super.onCreate(arguments); args = arguments ?: Bundle(); start() }
    private fun <T> main(block: () -> T): T {
        var result: Result<T>? = null
        runOnMainSync { result = runCatching(block) }
        return result!!.getOrThrow()
    }
    private fun verify(name: String, condition: Boolean) { checks++; if (!condition) failures.put(name) }
    private fun views(root: View): Sequence<View> = sequence {
        yield(root)
        if (root is ViewGroup) for (i in 0 until root.childCount) yieldAll(views(root.getChildAt(i)))
    }
    private fun close() { main { host?.finish(); host = null }; waitForIdleSync() }
    private fun open(tag: String, dark: Boolean = false): SpeechSettingsActivity {
        close()
        val value = tag.replace('-', '_').let { if ('_' in it) it else "${it}_" }
        check(targetContext.getSharedPreferences(Def.Meta.PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit().putString(Def.Meta.KEY_LANGUAGE_CODE, value).commit())
        main {
            LocaleUtil.applyStoredLanguageToAppCompat(targetContext)
            AppCompatDelegate.setDefaultNightMode(if (dark) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO)
        }
        val activity = startActivitySync(Intent(targetContext, SpeechSettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as SpeechSettingsActivity
        host = activity
        waitForIdleSync()
        verify("$tag locale", activity.resources.configuration.locales[0].language == java.util.Locale.forLanguageTag(tag).language)
        return activity
    }
    private fun refresh(activity: SpeechSettingsActivity, info: WorkInfo? = null) = main {
        SpeechSettingsActivity::class.java.getDeclaredField("work").apply { isAccessible = true }.set(activity, info)
        SpeechSettingsActivity::class.java.getDeclaredMethod("refresh").apply { isAccessible = true }.invoke(activity)
    }
    private fun capture(name: String, activity: SpeechSettingsActivity) {
        waitForIdleSync()
        syncFrame()
        main {
            for (text in views(activity.findViewById(R.id.speech_settings_scroll)).filterIsInstance<TextView>().filter { it.visibility == View.VISIBLE }) {
                val layout = text.layout ?: continue
                if (text.text.isEmpty()) continue
                verify("$name height: ${text.text}", layout.height <= text.height - text.compoundPaddingTop - text.compoundPaddingBottom)
                verify("$name ellipsis: ${text.text}", (0 until layout.lineCount).all { layout.getEllipsisCount(it) == 0 })
                // getLineWidth 包括换行处的尾部空格；getLineMax 才对应可见文字边界。
                verify("$name width: ${text.text}", (0 until layout.lineCount).all { layout.getLineMax(it) <= layout.width + 1 })
            }
            samples.put(JSONObject().put("scene", name).put("fontScale", activity.resources.configuration.fontScale)
                .put("night", activity.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                .put("texts", JSONArray(views(activity.findViewById(R.id.speech_settings_scroll)).filterIsInstance<TextView>()
                    .filter { it.isShown && it.text.isNotEmpty() }.map { it.text.toString() }.toList())))
        }
        shot(name)
        val scroll = activity.findViewById<ScrollView>(R.id.speech_settings_scroll)
        main { scroll.isSmoothScrollingEnabled = false }
        if (main { scroll.canScrollVertically(1) }) {
            main { scroll.scrollTo(0, scroll.getChildAt(0).height) }; waitForIdleSync(); shot("$name-bottom")
            verify("$name bottom reached", main { scroll.scrollY > 0 && !scroll.canScrollVertically(1) })
            main { scroll.scrollTo(0, 0) }; waitForIdleSync()
        }
    }
    private fun syncFrame() {
        val committed = CountDownLatch(1)
        main {
            val root = host!!.window.decorView
            root.viewTreeObserver.registerFrameCommitCallback { committed.countDown() }
            root.invalidate()
        }
        check(committed.await(5, TimeUnit.SECONDS)) { "页面没有提交新画面" }
        uiAutomation.waitForIdle(150, 5000)
    }
    private fun shot(name: String) {
        syncFrame()
        main { (host as? SpeechSettingsActivity)?.let {
            alignment.inspect(it, it.findViewById(R.id.speech_settings_scroll), name)
        } }
        val image = uiAutomation.takeScreenshot() ?: error("无法截屏")
        File(output, "$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        image.recycle()
    }
    private fun hideAssets(runtime: Boolean = true, variants: List<SpeechVariant> = SpeechVariant.entries) {
        // 使用同目录重命名暂存原文件；finally 原样恢复，不触发下载或删除。
        val root = SpeechAssets.root(targetContext)
        val files = (if (runtime) listOf(File(root, "runtime")) else emptyList()) + variants.flatMap {
            listOf(File(root, it.modelId), File(targetContext.noBackupFilesDir, "speech-prototype/${it.modelId}"))
        }
        for (file in files.filter { it.exists() }) {
            val backup = File(file.parentFile, "${file.name}.settings-probe-backup")
            check(!backup.exists() && file.renameTo(backup)) { "无法暂存组件：$file" }
            hiddenAssets += file to backup
        }
    }
    private fun restoreAssets() {
        for ((file, backup) in hiddenAssets.asReversed()) check(!file.exists() && backup.renameTo(file)) { "无法恢复组件：$backup" }
        hiddenAssets.clear()
    }

    private fun selectionSample(activity: SpeechSettingsActivity, name: String, variant: SpeechVariant): JSONObject = main {
        val row = activity.findViewById<View>(if (variant == SpeechVariant.MS480) R.id.row_speech_model_480 else R.id.row_speech_model_160)
        val radio = row.findViewById<RadioButton>(R.id.rb_speech_component)
        val text = row.findViewById<View>(R.id.ll_speech_component_text)
        val bitmap = Bitmap.createBitmap(radio.width.coerceAtLeast(1), radio.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val drawable = checkNotNull(radio.buttonDrawable)
        drawable.draw(Canvas(bitmap))
        val bounds = drawable.bounds
        val centerAlpha = Color.alpha(bitmap.getPixel(bounds.centerX().coerceIn(0, bitmap.width - 1), bounds.centerY().coerceIn(0, bitmap.height - 1)))
        bitmap.recycle()
        JSONObject().put("scene", name).put("chunk", variant.chunkMs)
            .put("checked", radio.isChecked).put("drawableChecked", drawable.state.contains(android.R.attr.state_checked))
            .put("centerAlpha", centerAlpha).put("textLeft", text.left)
            .put("gapDp", (text.left - radio.right) / activity.resources.displayMetrics.density)
            .put("status", row.findViewById<TextView>(R.id.tv_speech_component_status).text)
            .also(samples::put)
    }

    /** 保持同一个 Activity，覆盖默认选择及未下载→下载中→已安装的实际布局。 */
    private fun transitions() {
        val prefs = targetContext.getSharedPreferences("offline-speech", Context.MODE_PRIVATE)
        check(SpeechAssets.modelReady(targetContext, SpeechVariant.MS480)) { "需要已有均衡模型" }
        check(SpeechAssets.modelReady(targetContext, SpeechVariant.MS160)) { "需要已有低延迟模型以安全重放安装完成" }
        check(prefs.edit().remove("chunk-ms").putBoolean("enabled", false).commit())
        main { SpeechInput.settingsChanged() }
        (SpeechInput::class.java.getDeclaredField("decoder").apply { isAccessible = true }.get(SpeechInput) as ExecutorService)
            .submit {}.get(10, TimeUnit.SECONDS)
        hideAssets(runtime = false, variants = listOf(SpeechVariant.MS160))
        val activity = open("zh-CN")
        capture("transition-default", activity)
        val initial = selectionSample(activity, "default-no-preference", SpeechVariant.MS480)
        verify("default balanced checked", initial.getBoolean("checked"))
        verify("default balanced visibly filled", initial.getInt("centerAlpha") > 200)
        verify("default balanced status enabled", initial.getString("status").startsWith("已启用"))
        main { SpeechPreferences.setVariant(activity, SpeechVariant.MS160) }
        refresh(activity)
        capture("transition-stale-selection", activity)
        val fallback = selectionSample(activity, "stored-selection-unavailable", SpeechVariant.MS480)
        verify("unavailable preference falls back to installed balanced", SpeechPreferences.variant(activity) == SpeechVariant.MS480 && fallback.getBoolean("checked"))
        main { prefs.edit().remove("chunk-ms").commit() }
        val running = WorkInfo(UUID.randomUUID(), WorkInfo.State.RUNNING, setOf("model-160"),
            progress = workDataOf("component" to "model-160", "stage" to SpeechDownloadWorker.STAGE_DOWNLOADING, "percent" to 42))
        refresh(activity, running)
        capture("transition-downloading", activity)
        main {
            for (id in listOf(R.id.row_speech_runtime, R.id.row_speech_model_480)) {
                val row = activity.findViewById<View>(id)
                verify("blocked row disabled $id", !row.isEnabled)
                for (textId in listOf(R.id.tv_speech_component_title, R.id.tv_speech_component_description, R.id.tv_speech_component_status)) {
                    val text = row.findViewById<View>(textId)
                    verify("blocked text faded $id/$textId", row.alpha * text.alpha <= .5f)
                }
            }
            verify("active download can cancel", activity.findViewById<View>(R.id.row_speech_model_160)
                .findViewById<View>(R.id.btn_speech_component).isEnabled)
        }
        restoreAssets()
        val finished = WorkInfo(running.id, WorkInfo.State.SUCCEEDED, setOf("model-160"), outputData = workDataOf("component" to "model-160"))
        refresh(activity, finished)
        capture("transition-finished", activity)
        val completed = selectionSample(activity, "completed-without-reopening", SpeechVariant.MS160)
        verify("completed text aligns with settings title", main {
            alignment.leadingTextIsAligned(activity.findViewById<View>(R.id.row_speech_model_160)
                .findViewById(R.id.ll_speech_component_text))
        })
        val reopened = open("zh-CN")
        capture("transition-reopened", reopened)
        val afterReopen = selectionSample(reopened, "reopened", SpeechVariant.MS160)
        verify("completed gap matches reopened", kotlin.math.abs(completed.getDouble("gapDp") - afterReopen.getDouble("gapDp")) < .5)
        main {
            reopened.findViewById<View>(R.id.row_speech_model_160).performClick()
        }
        capture("transition-selected", reopened)
        val selected = selectionSample(reopened, "selected-low-latency", SpeechVariant.MS160)
        verify("manual selection checked and visible", selected.getBoolean("checked") && selected.getInt("centerAlpha") > 200)
    }

    private fun awaitCondition(name: String, timeoutMs: Long = 30000, condition: () -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + timeoutMs
        while (!condition()) {
            check(SystemClock.uptimeMillis() < deadline) { "等待超时：$name" }
            SystemClock.sleep(40)
        }
    }

    private fun waitForTransferIdle() {
        val lock = SpeechDownloadWorker::class.java.getDeclaredField("transferLock").apply { isAccessible = true }.get(null)
        val waiter = Executors.newSingleThreadExecutor()
        try { waiter.submit { synchronized(lock) {} }.get(30, TimeUnit.SECONDS) }
        finally { waiter.shutdownNow() }
    }

    /** 仅显式 download 模式：真实下载一次，包含整行发起后取消、按钮重试及原页面完成。 */
    private fun realDownload() {
        check(!SpeechDownloadPrompt.needsConfirmation(targetContext)) { "真实下载检查仅使用无需计费确认的网络" }
        check(SpeechAssets.runtimeReady(targetContext) && SpeechAssets.modelReady(targetContext, SpeechVariant.MS480))
        val prefs = targetContext.getSharedPreferences("offline-speech", Context.MODE_PRIVATE)
        main { SpeechPreferences.setEnabled(targetContext, false); SpeechInput.memoryPressure() }
        (SpeechInput::class.java.getDeclaredField("decoder").apply { isAccessible = true }.get(SpeechInput) as ExecutorService)
            .submit {}.get(10, TimeUnit.SECONDS)
        hideAssets(runtime = false, variants = listOf(SpeechVariant.MS160))
        val root = SpeechAssets.root(targetContext)
        val part = File(root, "model-160.part")
        if (part.exists()) {
            val backup = File(root, "${part.name}.settings-probe-backup")
            check(!backup.exists() && part.renameTo(backup))
            hiddenAssets += part to backup
        }
        generatedFiles += listOf(File(root, SpeechVariant.MS160.modelId), part)
        main { SpeechPreferences.setVariant(targetContext, SpeechVariant.MS480) }
        val activity = open("zh-CN")
        val manager = WorkManager.getInstance(activity)
        val row = activity.findViewById<View>(R.id.row_speech_model_160)
        val action = row.findViewById<View>(R.id.btn_speech_component)
        fun currentWork() = manager.getWorkInfoById(checkNotNull(probeDownloadId)).get(5, TimeUnit.SECONDS)
        fun rememberWork() { probeDownloadId = UUID.fromString(prefs.getString("last-download", null)) }
        main { row.performClick() }
        rememberWork()
        verify("row download keeps previous selection", prefs.getInt("chunk-ms", 0) == 480)
        awaitCondition("下载可取消") { main { action.contentDescription == activity.getString(R.string.cancel) && action.isEnabled } }
        main { action.performClick() }
        awaitCondition("取消完成") { currentWork()?.state?.isFinished == true }
        waitForTransferIdle()
        verify("row download cancelled", currentWork()?.state == WorkInfo.State.CANCELLED)
        verify("cancel keeps balanced selection", prefs.getInt("chunk-ms", 0) == 480 && !SpeechAssets.modelReady(activity, SpeechVariant.MS160))
        awaitCondition("取消后按钮恢复") { main { action.contentDescription == activity.getString(R.string.spatial_download) && action.isEnabled } }
        capture("real-cancelled", activity)
        main { action.performClick() }
        rememberWork()
        verify("button download keeps previous selection", prefs.getInt("chunk-ms", 0) == 480)
        awaitCondition("真实下载进度", 60000) {
            val info = currentWork()
            info?.state?.isFinished == true || (info?.state == WorkInfo.State.RUNNING && info.progress.getInt("percent", 0) > 0)
        }
        capture("real-downloading", activity)
        awaitCondition("真实下载与安装完成", 180000) { currentWork()?.state?.isFinished == true }
        waitForTransferIdle()
        check(currentWork()?.state == WorkInfo.State.SUCCEEDED) { "实际下载未成功：${currentWork()?.state} ${currentWork()?.outputData}" }
        awaitCondition("完成状态显示") { main { action.visibility == View.GONE && row.findViewById<View>(R.id.rb_speech_component).visibility == View.VISIBLE } }
        capture("real-completed", activity)
        val selected = selectionSample(activity, "real-completed", SpeechVariant.MS160)
        verify("successful download automatically selects model", prefs.getInt("chunk-ms", 0) == 160 && selected.getBoolean("checked") && selected.getInt("centerAlpha") > 200)
        verify("real completion text aligns with settings title", main {
            alignment.leadingTextIsAligned(row.findViewById(R.id.ll_speech_component_text))
        })
        verify("download does not enable voice behavior", !SpeechPreferences.enabled(activity))
        // 完成后通过原界面打开功能，确认实际识别器也使用新模型；不录音、不创建记事。
        main { activity.findViewById<View>(R.id.row_speech_enable).performClick() }
        awaitCondition("新模型识别器就绪", 30000) { main { SpeechInput.state.value?.ready == true } }
        val nativeVariant = main { SpeechInput::class.java.getDeclaredField("nativeVariant").apply { isAccessible = true }.get(SpeechInput) }
        verify("recognizer uses newly selected low latency model", nativeVariant == SpeechVariant.MS160)
        samples.put(JSONObject().put("scene", "native-after-real-download").put("variant", nativeVariant.toString()))
        capture("real-enabled", activity)
    }

    private fun downloadDialog(activity: SpeechSettingsActivity, language: String, variant: SpeechVariant?, bytes: Long, confirm: Boolean = false) {
        var downloads = 0
        val name = SpeechDownloadPrompt.componentName(activity, variant)
        // 复用生产弹窗，回调仅计数；不切换设备网络策略、不真正下载组件。
        val dialog = main {
            SpeechDownloadPrompt.confirmation(activity, name, bytes) { downloads++ }.also {
                it.show(activity.supportFragmentManager, SpeechDownloadPrompt.TAG)
                activity.supportFragmentManager.executePendingTransactions()
            }
        }
        waitForIdleSync()
        val settled = com.ywwynm.everythingdone.fragments.BaseDialogFragment::class.java
            .getDeclaredField("appearanceSettled").apply { isAccessible = true }
        val appearanceDeadline = SystemClock.uptimeMillis() + 5000
        while (!main { settled.getBoolean(dialog) && dialog.requireDialog().window!!.attributes.alpha >= .99f } && SystemClock.uptimeMillis() < appearanceDeadline) SystemClock.sleep(40)
        check(main { settled.getBoolean(dialog) && dialog.requireDialog().window!!.attributes.alpha >= .99f }) { "弹窗入场没有结束" }
        syncFrame()
        main {
            val root = dialog.requireView()
            verify("$language download title", root.findViewById<TextView>(R.id.tv_title_alert).text.toString() == activity.getString(R.string.spatial_metered_title))
            val message = root.findViewById<TextView>(R.id.tv_content_alert).text.toString()
            verify("$language download message", message == activity.getString(R.string.speech_metered_message, name, Formatter.formatFileSize(activity, bytes)))
            if (language.startsWith("zh")) {
                verify("$language Chinese spacing", !Regex("[\\p{IsHan}]\\s+[\\p{IsHan}]").containsMatchIn(message))
                if (variant != null) {
                    val shortName = activity.getString(if (variant == SpeechVariant.MS480) R.string.speech_model_480 else R.string.speech_model_160)
                    verify("$language Chinese full model name", name == "${shortName}模型")
                } else verify("$language runtime is not a model", name == activity.getString(R.string.speech_runtime_name))
            }
            verify("$language download button", root.findViewById<TextView>(R.id.tv_confirm_as_bt_alert).text.toString() == activity.getString(R.string.spatial_download))
            verify("$language cancel button", root.findViewById<TextView>(R.id.tv_cancel_as_bt_alert).text.toString() == activity.getString(R.string.cancel))
            for (text in views(root).filterIsInstance<TextView>().filter { it.isShown && it.text.isNotEmpty() }) {
                val layout = text.layout ?: continue
                if (text.id == R.id.tv_confirm_as_bt_alert || text.id == R.id.tv_cancel_as_bt_alert) {
                    // 单行按钮允许字形占用留白；检查实际字形边界，不把字体度量留白误判为裁切。
                    val glyphs = android.graphics.Rect()
                    val rendered = layout.text.toString()
                    text.paint.getTextBounds(rendered, 0, rendered.length, glyphs)
                    verify("$language dialog button glyphs: ${text.text}", layout.lineCount == 1 && text.baseline + glyphs.top >= 0 && text.baseline + glyphs.bottom <= text.height)
                } else {
                    verify("$language dialog height: ${text.text}", layout.height <= text.height - text.compoundPaddingTop - text.compoundPaddingBottom)
                }
                verify("$language dialog ellipsis: ${text.text}", (0 until layout.lineCount).all { layout.getEllipsisCount(it) == 0 })
                verify("$language dialog width: ${text.text}", (0 until layout.lineCount).all { layout.getLineMax(it) <= layout.width + 1 })
            }
        }
        shot("download-$language-${variant?.chunkMs ?: "runtime"}")
        main { dialog.requireView().findViewById<View>(if (confirm) R.id.tv_confirm_as_bt_alert else R.id.tv_cancel_as_bt_alert).performClick() }
        val deadline = SystemClock.uptimeMillis() + 5000
        while (main { activity.supportFragmentManager.findFragmentByTag(SpeechDownloadPrompt.TAG) != null } && SystemClock.uptimeMillis() < deadline) SystemClock.sleep(40)
        check(main { activity.supportFragmentManager.findFragmentByTag(SpeechDownloadPrompt.TAG) == null }) { "下载确认框没有关闭" }
        verify("$language download callback confirm=$confirm", downloads == if (confirm) 1 else 0)
    }

    override fun onStart() {
        waitForIdleSync()
        output = File(targetContext.getExternalFilesDir(null), "speech-settings-probe").apply { mkdirs() }
        val prefs = targetContext.getSharedPreferences("offline-speech", Context.MODE_PRIVATE)
        val previousSpeech = prefs.all
        val appPrefs = targetContext.getSharedPreferences(Def.Meta.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val previousLanguage = appPrefs.getString(Def.Meta.KEY_LANGUAGE_CODE, null)
        val previousNight = AppCompatDelegate.getDefaultNightMode()
        try {
            check(WorkManager.getInstance(targetContext).getWorkInfosForUniqueWork(SpeechDownloadWorker.WORK).get().none { !it.state.isFinished }) { "已有语音下载任务" }
            check(main { SpeechInput.state.value?.phase == SpeechInput.Phase.IDLE }) { "正在语音输入" }
            host = startActivitySync(Intent(targetContext, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            syncFrame()
            main { alignment.reference(host!!) }
            shot("settings-reference")
            close()
            if (args.getString("mode") == "transitions") { transitions(); return }
            if (args.getString("mode") == "download") { realDownload(); return }
            check(prefs.edit().remove("enabled").remove("save-audio").commit())
            verify("default toggles off", !SpeechPreferences.enabled(targetContext) && !SpeechPreferences.saveAudio(targetContext))
            main { SpeechInput.settingsChanged() }
            (SpeechInput::class.java.getDeclaredField("decoder").apply { isAccessible = true }.get(SpeechInput) as ExecutorService)
                .submit {}.get(10, TimeUnit.SECONDS)
            val languages = args.getString("languages", "zh-CN,en,de,es,fr,hi,it,ja,ko,pt,ru,zh-TW,zh-HK")!!.split(',')
            for (language in languages) {
                val activity = open(language)
                refresh(activity)
                verify("$language defaults visible", main { !activity.findViewById<CheckBox>(R.id.cb_speech_enable).isChecked && !activity.findViewById<CheckBox>(R.id.cb_speech_save_audio).isChecked })
                main {
                    activity.findViewById<View>(R.id.row_speech_save_audio).performClick()
                    verify("$language attachment toggle", SpeechPreferences.saveAudio(activity))
                    activity.findViewById<View>(R.id.row_speech_save_audio).performClick()
                }
                capture("installed-$language", activity)
                if (!SpeechDownloadPrompt.needsConfirmation(activity)) {
                    val requests = mutableListOf<Boolean>()
                    main { SpeechDownloadPrompt.request(activity, SpeechDownloadPrompt.componentName(activity, SpeechVariant.MS480), SpeechVariant.MS480.archiveSize) { requests += it } }
                    verify("$language unmetered starts without metered consent", requests == listOf(false))
                    verify("$language unmetered no dialog", main { activity.supportFragmentManager.findFragmentByTag(SpeechDownloadPrompt.TAG) == null })
                }
            }
            val activity = open("zh-CN", dark = true)
            refresh(activity)
            capture("installed-zh-CN-dark", activity)
            // 切换已安装模型，验证状态与偏好一起更新；不触发识别器预加载。
            for ((variant, rowId) in listOf(SpeechVariant.MS160 to R.id.row_speech_model_160, SpeechVariant.MS480 to R.id.row_speech_model_480)) {
                if (SpeechAssets.modelReady(activity, variant)) main {
                    activity.findViewById<View>(rowId).performClick()
                    val row = activity.findViewById<View>(rowId)
                    verify("select ${variant.chunkMs}", SpeechPreferences.variant(activity) == variant && row.findViewById<RadioButton>(R.id.rb_speech_component).isChecked)
                    verify("selected status ${variant.chunkMs}", row.findViewById<TextView>(R.id.tv_speech_component_status).text.toString() ==
                        activity.getString(R.string.spatial_model_enabled, Formatter.formatFileSize(activity, SpeechAssets.modelInstalledBytes(activity, variant))))
                }
            }
            close()
            hideAssets()
            for (language in languages) {
                val missing = open(language)
                refresh(missing)
                verify("$language missing radio hidden", main { missing.findViewById<View>(R.id.row_speech_model_480).findViewById<View>(R.id.rb_speech_component).visibility == View.GONE })
                capture("missing-$language", missing)
            }
            val missing = host as SpeechSettingsActivity
            // 先检查组件状态，再打开确认框，避免弹窗退场粒子覆盖状态截图。
            for ((state, stage) in listOf(
                WorkInfo.State.ENQUEUED to SpeechDownloadWorker.STAGE_PREPARING,
                WorkInfo.State.RUNNING to SpeechDownloadWorker.STAGE_DOWNLOADING,
                WorkInfo.State.RUNNING to SpeechDownloadWorker.STAGE_RUNTIME_INSTALLING,
                WorkInfo.State.RUNNING to SpeechDownloadWorker.STAGE_MODEL_INSTALLING,
                WorkInfo.State.FAILED to "retry",
                WorkInfo.State.CANCELLED to "cancelled"
            )) {
                val component = if (stage == SpeechDownloadWorker.STAGE_MODEL_INSTALLING) "model-480" else "runtime"
                val info = WorkInfo(UUID.randomUUID(), state, emptySet(),
                    outputData = workDataOf("component" to component, "error-code" to "retry"),
                    progress = workDataOf("component" to component, "stage" to stage, "percent" to 42))
                refresh(missing, info)
                capture("state-${state.name}-$stage", missing)
            }
            for (language in languages) {
                for (variant in SpeechVariant.entries) {
                    downloadDialog(open(language), language, variant, SpeechAssets.RUNTIME_SIZE + variant.archiveSize)
                }
            }
            downloadDialog(open("zh-CN"), "zh-CN-runtime", null, SpeechAssets.RUNTIME_SIZE)
            downloadDialog(open("zh-CN"), "zh-CN-low-latency", SpeechVariant.MS160, SpeechAssets.RUNTIME_SIZE + SpeechVariant.MS160.archiveSize, confirm = true)
            verify("dialog previews keep feature disabled", !SpeechPreferences.enabled(missing))
            close()
            restoreAssets()
            val settings = startActivitySync(Intent(targetContext, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as SettingsActivity
            host = settings; waitForIdleSync()
            main {
                val row = settings.findViewById<View>(R.id.rl_speech_settings_as_bt)
                val labels = views(row).filterIsInstance<TextView>().toList()
                verify("advanced single label", labels.size == 1 && labels.single().text.toString() == settings.getString(R.string.speech_page_title))
                val adjacentTitle = views(settings.findViewById(R.id.rl_quick_create_as_bt))
                    .filterIsInstance<TextView>().first { it.text.toString() == settings.getString(R.string.quick_create_title) }
                verify("advanced title matches adjacent color", labels.single().currentTextColor == adjacentTitle.currentTextColor)
                val scroll = settings.findViewById<ScrollView>(R.id.sv_settings)
                val bounds = android.graphics.Rect(0, 0, row.width, row.height)
                scroll.offsetDescendantRectToMyCoords(row, bounds)
                scroll.scrollTo(0, bounds.top - (60 * settings.resources.displayMetrics.density).toInt())
            }
            waitForIdleSync(); shot("advanced-entry")
            verify("advanced entry visible", main {
                val row = settings.findViewById<View>(R.id.rl_speech_settings_as_bt)
                val visible = android.graphics.Rect()
                row.getGlobalVisibleRect(visible) && visible.height() == row.height
            })
        } catch (error: Throwable) {
            failures.put(error.stackTraceToString())
        } finally {
            close()
            runCatching {
                probeDownloadId?.let { WorkManager.getInstance(targetContext).cancelWorkById(it).result.get(10, TimeUnit.SECONDS); waitForTransferIdle() }
                if (generatedFiles.isNotEmpty()) {
                    main { SpeechInput.memoryPressure() }
                    (SpeechInput::class.java.getDeclaredField("decoder").apply { isAccessible = true }.get(SpeechInput) as ExecutorService)
                        .submit {}.get(10, TimeUnit.SECONDS)
                    for (file in generatedFiles) {
                        check(file.canonicalFile.parentFile == SpeechAssets.root(targetContext).canonicalFile)
                        check(file.name in listOf(SpeechVariant.MS160.modelId, "model-160.part"))
                        check(!file.exists() || file.deleteRecursively()) { "无法清理本次下载产物：$file" }
                    }
                }
            }.onFailure { failures.put(it.stackTraceToString()) }
            runCatching { restoreAssets() }.onFailure { failures.put(it.stackTraceToString()) }
            val editor = prefs.edit().clear()
            previousSpeech.forEach { (key, value) -> when (value) {
                is Boolean -> editor.putBoolean(key, value)
                is Int -> editor.putInt(key, value)
                is Long -> editor.putLong(key, value)
                is String -> editor.putString(key, value)
            } }
            verify("speech preferences restored", editor.commit() && prefs.all == previousSpeech)
            val languageEditor = appPrefs.edit()
            if (previousLanguage == null) languageEditor.remove(Def.Meta.KEY_LANGUAGE_CODE) else languageEditor.putString(Def.Meta.KEY_LANGUAGE_CODE, previousLanguage)
            verify("language restored", languageEditor.commit())
            main { LocaleUtil.applyStoredLanguageToAppCompat(targetContext); AppCompatDelegate.setDefaultNightMode(previousNight) }
            File(output, "result.json").writeText(JSONObject().put("model", android.os.Build.MODEL).put("checks", checks)
                .put("failures", failures).put("samples", samples).toString(2))
            finish(if (failures.length() == 0) Activity.RESULT_OK else Activity.RESULT_CANCELED,
                Bundle().apply { putInt("checks", checks); putInt("failures", failures.length()) })
        }
    }
}
