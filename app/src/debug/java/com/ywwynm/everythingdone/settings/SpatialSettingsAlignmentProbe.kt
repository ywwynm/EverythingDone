package com.ywwynm.everythingdone.settings

import android.app.Activity
import android.app.Instrumentation
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.widget.ScrollView
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkQuery
import androidx.work.workDataOf
import com.ywwynm.everythingdone.R
import com.ywwynm.everythingdone.activities.SettingsActivity
import com.ywwynm.everythingdone.activities.SpatialPhotoSettingsActivity
import com.ywwynm.everythingdone.spatial.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** 真机布局回归：暂存就绪标记，调用原页面刷新与选择逻辑；不下载、删除或伪造模型。 */
class SpatialSettingsAlignmentProbe : Instrumentation() {
    private val failures = JSONArray()
    private val samples = JSONArray()
    private var checks = 0
    private var host: Activity? = null
    private lateinit var output: File
    private val hidden = mutableListOf<Pair<File, File>>()
    private val alignment = SettingsAlignmentChecks(::verify, samples)

    override fun onCreate(arguments: Bundle?) { super.onCreate(arguments); start() }
    private fun verify(name: String, value: Boolean) { checks++; if (!value) failures.put(name) }
    private fun <T> main(block: () -> T): T {
        var value: Result<T>? = null
        runOnMainSync { value = runCatching(block) }
        return value!!.getOrThrow()
    }
    private fun close() { main { host?.finish(); host = null }; waitForIdleSync() }
    private fun frame() {
        waitForIdleSync()
        val committed = CountDownLatch(1)
        main {
            host!!.window.decorView.apply {
                viewTreeObserver.registerFrameCommitCallback { committed.countDown() }
                invalidate()
            }
        }
        check(committed.await(5, TimeUnit.SECONDS)) { "页面未提交画面" }
        uiAutomation.waitForIdle(150, 5000)
    }
    private fun shot(name: String) {
        val image = checkNotNull(uiAutomation.takeScreenshot())
        File(output, "$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        image.recycle()
    }
    private fun capture(activity: SpatialPhotoSettingsActivity, name: String, screenshot: Boolean = true) {
        val scroll = activity.findViewById<ScrollView>(R.id.sv_spatial_settings)
        main { scroll.isSmoothScrollingEnabled = false; scroll.scrollTo(0, 0) }
        var page = 0
        do {
            frame()
            main { alignment.inspect(activity, scroll, "$name-$page") }
            if (screenshot) shot("$name-$page")
            val more = main { scroll.canScrollVertically(1) }
            if (!more) break
            main { scroll.scrollBy(0, (scroll.height * .65f).toInt()) }
            check(++page < 24) { "滚动未到达底部" }
        } while (true)
    }
    private fun field(activity: SpatialPhotoSettingsActivity, name: String) =
        activity.javaClass.getDeclaredField(name).apply { isAccessible = true }
    private fun refresh(activity: SpatialPhotoSettingsActivity) = main {
        activity.javaClass.getDeclaredMethod("refreshAll").apply { isAccessible = true }.invoke(activity)
    }
    @Suppress("UNCHECKED_CAST")
    private fun state(activity: SpatialPhotoSettingsActivity, value: WorkInfo?) = main {
        for (name in listOf("runtimeWorkInfo", "qnnRuntimeWorkInfo", "mattingWorkInfo", "segmentationWorkInfo",
            "boundaryRefinementWorkInfo", "precompiledWorkInfo")) field(activity, name).set(activity, value)
        (field(activity, "workInfo").get(activity) as MutableMap<SpatialDepthModel, WorkInfo?>).apply {
            clear(); SpatialDepthModel.entries.forEach { put(it, value) }
        }
        (field(activity, "inpaintingWorkInfo").get(activity) as MutableMap<SpatialInpaintingModel, WorkInfo?>).apply {
            clear(); SpatialInpaintingModel.entries.forEach { put(it, value) }
        }
    }
    private fun work(state: WorkInfo.State, stage: String = "downloading") = WorkInfo(
        UUID.randomUUID(), state, emptySet(),
        progress = workDataOf("state" to stage, "downloaded" to 42L, "total" to 100L),
        outputData = workDataOf("error" to "布局状态验证")
    )
    private fun hideMarkers() {
        val root = File(targetContext.noBackupFilesDir, "spatial-photo")
        val directories = listOf("models", "inpainting-models", "matting-models", "segmentation-models",
            "boundary-refinement-models", "qnn-precompiled")
        val markers = directories.flatMap { File(root, it).walkTopDown().filter { f -> f.isFile && f.name == "ready.json" }.toList() } +
            listOf(File(root, "runtime/current.json"), File(root, "runtime/current-qnn.json")).filter(File::isFile)
        for (file in markers) {
            val backup = File(file.parentFile, "${file.name}.alignment-backup")
            check(!backup.exists() && file.renameTo(backup)) { "无法暂存 $file" }
            hidden += file to backup
        }
    }
    private fun restoreMarkers() {
        for ((file, backup) in hidden.asReversed()) check(!file.exists() && backup.renameTo(file)) { "无法恢复 $backup" }
        hidden.clear()
    }
    private fun restorePreferences(prefs: SharedPreferences, saved: Map<String, *>) {
        val edit = prefs.edit().clear()
        for ((key, value) in saved) when (value) {
            is Boolean -> edit.putBoolean(key, value)
            is String -> edit.putString(key, value)
            is Int -> edit.putInt(key, value)
            is Long -> edit.putLong(key, value)
            is Float -> edit.putFloat(key, value)
            is Set<*> -> edit.putStringSet(key, value.filterIsInstance<String>().toSet())
        }
        check(edit.commit())
        verify("原偏好恢复", prefs.all == saved)
    }
    override fun onStart() {
        output = File(targetContext.getExternalFilesDir(null), "spatial-settings-alignment").apply { mkdirs() }
        val prefs = targetContext.getSharedPreferences("spatial_photo_settings", Context.MODE_PRIVATE)
        val saved = prefs.all
        try {
            val active = WorkManager.getInstance(targetContext).getWorkInfos(WorkQuery.Builder.fromStates(
                listOf(WorkInfo.State.RUNNING, WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED)).build()).get()
            check(active.none { work -> work.tags.any { it.contains("spatial", ignoreCase = true) } }) { "已有空间组件任务" }
            host = startActivitySync(Intent(targetContext, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            frame(); main { alignment.reference(host!!) }; shot("settings-reference"); close()
            val activity = startActivitySync(Intent(targetContext, SpatialPhotoSettingsActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as SpatialPhotoSettingsActivity
            host = activity
            val deadline = SystemClock.uptimeMillis() + 20000
            do { frame() } while (main { field(activity, "runtimeCatalogLoading").getBoolean(activity) } && SystemClock.uptimeMillis() < deadline)
            val installedDepth = SpatialDepthModel.entries.filter { SpatialModelStore.isInstalled(activity, it) }
            val installedFill = SpatialInpaintingModel.entries.filter { SpatialInpaintingModelStore.isInstalled(activity, it) }
            samples.put(JSONObject().put("installedDepth", JSONArray(installedDepth.map { it.stableId }))
                .put("runtimeInstalled", SpatialRuntimeStore.isVariantInstalled(activity, false))
                .put("qnnInstalled", SpatialRuntimeStore.isVariantInstalled(activity, true)))
            capture(activity, "initial")
            hideMarkers(); state(activity, null); refresh(activity); capture(activity, "missing")
            state(activity, work(WorkInfo.State.ENQUEUED)); refresh(activity); capture(activity, "queued", false)
            state(activity, work(WorkInfo.State.RUNNING)); refresh(activity); capture(activity, "downloading")
            state(activity, work(WorkInfo.State.RUNNING, "verifying")); refresh(activity); capture(activity, "verifying", false)
            state(activity, work(WorkInfo.State.FAILED)); refresh(activity); capture(activity, "failed", false)
            state(activity, work(WorkInfo.State.CANCELLED)); refresh(activity); capture(activity, "cancelled", false)
            restoreMarkers(); state(activity, work(WorkInfo.State.SUCCEEDED)); refresh(activity)
            capture(activity, "completed-same-page")
            state(activity, null)
            main {
                SpatialPreferences.setQnnEnabled(activity, false)
                SpatialPreferences.setMattingEnabled(activity, false)
                SpatialPreferences.setSelectedSegmentationModel(activity, null)
                SpatialPreferences.setSelectedBoundaryRefinementModel(activity, null)
            }
            refresh(activity); capture(activity, "installed-unselected")
            main {
                SpatialPreferences.setQnnEnabled(activity, true)
                SpatialPreferences.setMattingEnabled(activity, true)
                SpatialSegmentationModel.entries.firstOrNull { SpatialSegmentationModelStore.isInstalled(activity, it) }
                    ?.let { SpatialPreferences.setSelectedSegmentationModel(activity, it) }
                SpatialBoundaryRefinementModel.entries.firstOrNull { SpatialBoundaryRefinementModelStore.isInstalled(activity, it) }
                    ?.let { SpatialPreferences.setSelectedBoundaryRefinementModel(activity, it) }
            }
            refresh(activity); capture(activity, "installed-enabled")
            for (model in installedDepth) {
                main { SpatialPreferences.setSelectedModel(activity, model) }; refresh(activity)
                capture(activity, "depth-${model.stableId}", false)
            }
            for (model in installedFill) {
                main { SpatialPreferences.setSelectedInpaintingModel(activity, model) }; refresh(activity)
                capture(activity, "fill-${model.stableId}", false)
            }
        } catch (error: Throwable) {
            failures.put(error.stackTraceToString())
        } finally {
            close()
            restoreMarkers()
            restorePreferences(prefs, saved)
            File(output, "result.json").writeText(JSONObject().put("device", android.os.Build.MODEL)
                .put("checks", checks).put("failures", failures).put("samples", samples).toString(2))
            finish(if (failures.length() == 0) Activity.RESULT_OK else Activity.RESULT_CANCELED,
                Bundle().apply { putString("stream", "checks=$checks failures=${failures.length()} output=$output") })
        }
    }
}
