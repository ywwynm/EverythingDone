package com.ywwynm.everythingdone.speechprototype

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.opengl.GLES30
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.Choreographer
import android.os.Build
import com.ywwynm.everythingdone.activities.ThingsActivity
import com.ywwynm.everythingdone.interaction.UiInteractions
import com.ywwynm.everythingdone.speech.HomeSpeechInput
import com.ywwynm.everythingdone.speech.SpeechInput
import com.ywwynm.everythingdone.views.recording.fablesol.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Collections
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.*

/** 普通应用进程里的首页覆盖／性能对照；DUMP 权限保护，结束一律取消，不创建记事。 */
class SpeechHomeCoverageReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (running) return
        val run = intent.getStringExtra("run") ?: return
        require(run.matches(Regex("[A-Za-z0-9_-]{1,80}")))
        val sessions = field<Map<*, *>>(UiInteractions, "sessions")
        val home = sessions.keys.filterIsInstance<ThingsActivity>().firstOrNull { it.hasWindowFocus() } ?: return
        running = true
        val ui = field<HomeSpeechInput>(home, "homeSpeech")
        val fab = field<View>(ui, "fab")
        val compatibility = intent.getBooleanExtra("compatibility", false)
        val geometry = intent.getBooleanExtra("geometry", true)
        val refreshExperiment = intent.getStringExtra("refresh") ?: "unchanged"
        val orientation = intent.getStringExtra("orientation") ?: "current"
        val resetScene = intent.getBooleanExtra("resetScene", false)
        val sweepOnly = intent.getBooleanExtra("sweepOnly", false)
        val modeOuter = intent.getBooleanExtra("modeOuter", false)
        val previousOrientation = home.requestedOrientation
        val output = File(context.getExternalFilesDir(null), "speech-home-coverage/$run").apply { mkdirs() }
        val oldHdr = FableSolTuning.hdrStrength(context)
        val oldTilt = FableSolTuning.liveTiltEnabled(context)
        val main = Handler(Looper.getMainLooper())
        val report = JSONObject().put("compatibility", compatibility).put("geometry", geometry)
            .put("refreshExperiment", refreshExperiment)
            .put("resetScene", resetScene)
            .put("oldHomeTilt", intent.getBooleanExtra("oldHomeTilt", false))
            .put("modeOuter", modeOuter)
            .put("kotlinField", intent.getBooleanExtra("kotlinField", false))
            .put("redrawEnvironment", intent.getBooleanExtra("redrawEnvironment", false))
            .put("originalPresentation", intent.getBooleanExtra("originalPresentation", false))
            .put("presentationExtra", intent.getIntExtra("presentationExtra", 1))
        val cases = JSONArray()
        val inputEvents = JSONArray()
        val previousCallback = home.window.callback
        if (refreshExperiment == "held") home.window.callback = object : android.view.Window.Callback by previousCallback {
            override fun dispatchTouchEvent(event: MotionEvent): Boolean {
                inputEvents.put(JSONObject().put("ms", SystemClock.uptimeMillis()).put("action", event.actionMasked)
                    .put("x", event.rawX).put("y", event.rawY)
                    .put("phase", SpeechInput.state.value?.phase?.name))
                return previousCallback.dispatchTouchEvent(event)
            }
        }
        val beforeWindow = home.window.attributes.let { it.preferredRefreshRate to it.preferredDisplayModeId }
        var render: FableSolGlRenderThread? = null
        var renderer: FableSolGlRenderer? = null
        var systemVsync: SystemVsync? = null
        var finished = false
        fun finish(error: Throwable? = null) {
            if (finished) return
            finished = true
            home.window.callback = previousCallback
            report.put("inputEvents", inputEvents).put("phaseBeforeCleanup", SpeechInput.state.value?.phase?.name)
                .put("errorBeforeCleanup", SpeechInput.state.value?.error)
            render?.frameTimingObserver = null
            render?.setPerformanceMonitor(null)
            systemVsync?.stop()
            renderer?.presentationObserver = null
            SpeechInput.visualizer = null
            SpeechInput.finish(cancelled = true)
            val now = SystemClock.uptimeMillis()
            MotionEvent.obtain(now, now, MotionEvent.ACTION_CANCEL, 0f, 0f, 0).also {
                fab.dispatchTouchEvent(it); it.recycle()
            }
            call(ui, "hide")
            main.postDelayed({
                call(ui, "releaseVisuals")
                FableSolTuning.setHdrStrength(context, oldHdr)
                FableSolTuning.setLiveTiltEnabled(context, oldTilt)
                WaveVisualizerFableSolHost.homeCompatibilityForDiagnostics = false
                home.requestedOrientation = previousOrientation
                ui.onResume()
                report.put("cases", cases).put("error", error?.stackTraceToString() ?: JSONObject.NULL)
                    .put("phaseAfter", SpeechInput.state.value?.phase?.name)
                    .put("windowRequestRestored", home.window.attributes.let {
                        it.preferredRefreshRate == beforeWindow.first && it.preferredDisplayModeId == beforeWindow.second
                    })
                File(output, "report.json").writeText(report.toString(2))
                running = false
            }, 700)
        }
        fun guarded(action: () -> Unit) { try { action() } catch (e: Throwable) { finish(e) } }
        guarded {
            when (orientation) {
                "portrait" -> home.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                "landscape" -> home.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            }
            FableSolTuning.setHdrStrength(context, if (refreshExperiment == "sdr") 0f else FableSolHdrPolicy.DEFAULT_STRENGTH)
            FableSolTuning.setLiveTiltEnabled(context, false)
            WaveVisualizerFableSolHost.homeCompatibilityForDiagnostics = compatibility
            call(ui, "releaseVisuals"); ui.onResume()
            home.window.decorView.invalidate()
        }
        val angles = if (geometry) listOf(0.0, 30.0, 45.0, 60.0, 75.0, 90.0, 120.0, 150.0, 180.0, -45.0, -90.0, -135.0)
            else if (sweepOnly) listOf(Double.NaN) else listOf(0.0, 60.0, Double.NaN)
        var index = 0
        lateinit var next: () -> Unit
        next = next@{
            if (finished) return@next
            guarded {
                check(!home.isDestroyed && (home.hasWindowFocus() || compatibility)) { "首页已离开前台" }
                val wave = field<WaveVisualizerFableSolHost>(ui, "wave")
                val angle = angles[index++]
                val row = JSONObject().put("angle", if (angle.isNaN()) "sweep" else angle)
                val started = System.nanoTime()
                val startedBoot = SystemClock.elapsedRealtimeNanos()
                val samples = Collections.synchronizedList(mutableListOf<DoubleArray>())
                val warmNs = if (geometry) 1_500_000_000L else intent.getLongExtra("warmMs", 4000).coerceIn(1000, 20000) * 1_000_000L
                val durationNs = if (geometry) warmNs else warmNs + intent.getLongExtra("sampleMs", 10000).coerceIn(5000, 45000) * 1_000_000L
                row.put("sampleStartBootNs", startedBoot + warmNs).put("sampleEndBootNs", startedBoot + durationNs)
                    .put("sampleStartMonoNs", started + warmNs).put("sampleEndMonoNs", started + durationNs)
                File(output, "stage.json").writeText(JSONObject().put("case", index).put("angle", row.get("angle"))
                    .put("sampleStartBootNs", startedBoot + warmNs).toString())
                val captured = AtomicBoolean()
                val gl = renderer!!
                val scene = field<FableSolSimulation>(gl, "sim")
                val stars = field<FableSolStarField>(gl, "starField")
                val presented = if (!geometry) FableSolPresentedFrameProbe() else null
                val monitor = if (!geometry) FableSolPerformanceMonitor(context) else null
                render!!.setPerformanceMonitor(monitor)
                systemVsync = if (!geometry && Build.VERSION.SDK_INT >= 33) SystemVsync().also { it.start() } else null
                gl.presentationObserver = { current ->
                    presented?.beforeSwap()
                    if (geometry && !captured.get() && System.nanoTime() - started >= warmNs) {
                        try { row.put("coverage", coverage(current, output, "angle-${angle.toInt()}")) }
                        catch (e: Throwable) { row.put("failure", e.stackTraceToString()) }
                        captured.set(true)
                    }
                }
                render!!.frameTimingObserver = { t ->
                    val elapsed = System.nanoTime() - started
                    if (!geometry && elapsed >= warmNs && elapsed < durationNs) samples.add(doubleArrayOf(
                        elapsed / 1e6, t.drainNs / 1e6, t.physicsNs / 1e6, t.buildNs / 1e6, t.drawNs / 1e6,
                        t.sampleNs / 1e6, t.vertexNs / 1e6, t.physicsSubsteps.toDouble(),
                        t.sheenNs / 1e6, t.colorNs / 1e6, t.opticsNs / 1e6, t.rimNs / 1e6, t.starNs / 1e6,
                        scene.t, Math.toRadians(scene.thetaDeg), stars.starCount.toDouble(), t.packetCount.toDouble(),
                        t.samplePrepNs / 1e6, t.sampleFieldNs / 1e6, t.sampleFairNs / 1e6, t.sampleSlopeNs / 1e6))
                }
                val tick = object : Runnable {
                    override fun run() = guarded {
                        if (finished) return@guarded
                        val elapsed = System.nanoTime() - started
                        if (elapsed >= durationNs && (!geometry || captured.get())) {
                            gl.presentationObserver = null; render!!.frameTimingObserver = null
                            render!!.setPerformanceMonitor(null)
                            systemVsync?.stop()
                            val backend = field<Any>(wave, "glView")
                            val display = checkNotNull(wave.display)
                            row.put("displayHz", display.refreshRate).put("modeHz", display.mode.refreshRate)
                                .put("modeId", display.mode.modeId)
                                .put("surfaceVoteHz", if (compatibility)
                                    field<FableSolDirectFrameRate>(backend, "frameRate").applied?.hz
                                    else field<Float>(backend, "votedFrameRate"))
                                .put("observedVsyncMs", render!!.observedVsyncIntervalNs() / 1e6)
                                .put("pacerTargetHz", field<Double>(render!!, "targetFps"))
                            if (!geometry) {
                                row.put("presented", presented!!.report(started + warmNs, started + durationNs))
                                val windows = field<Array<FableSolMetricWindow>>(monitor!!, "glWindows")
                                val timelines = field<Array<FableSolMetricWindow>>(monitor, "timelineWindows")
                                val diagnostic = JSONObject()
                                for ((name, metric) in listOf("swap" to windows[4],
                                    "timelineGrid" to timelines[0], "timelineLead" to timelines[1],
                                    "timelineDeadline" to timelines[2],
                                    "callbackWork" to field<FableSolMetricWindow>(monitor, "workWindow"),
                                    "callbackIdle" to field<FableSolMetricWindow>(monitor, "idleWindow"),
                                    "callbackLate" to field<FableSolMetricWindow>(monitor, "armWindow"),
                                    "callbackInterval" to field<FableSolMetricWindow>(monitor, "vsyncWindow"))) {
                                    diagnostic.put(name + "P50Ms", metric.percentile(50.0))
                                        .put(name + "P95Ms", metric.percentile(95.0))
                                }
                                diagnostic.put("pacerSkipped", field<Int>(monitor, "skipCount"))
                                    .put("callbacks", field<Int>(monitor, "callbackCount"))
                                    .put("mainTimelineGridP50Ms", systemVsync?.grid?.percentile(50.0))
                                    .put("mainCallbackIntervalP50Ms", systemVsync?.interval?.percentile(50.0))
                                for (name in listOf("mFPSDivisor", "mFrameIntervalNanos", "mLastFrameIntervalNanos")) {
                                    diagnostic.put("main_" + name, runCatching {
                                        field<Any>(Choreographer.getInstance(), name) }.getOrNull())
                                    diagnostic.put("gl_" + name, runCatching {
                                        field<Any>(field<Any>(render!!, "choreographer"), name) }.getOrNull())
                                }
                                row.put("loop", diagnostic)
                                val copy = synchronized(samples) { samples.toList() }
                                check(copy.size > 100) { "实际渲染帧过少：${copy.size}" }
                                row.put("frames", JSONArray(copy.map { JSONArray(it.toList()) }))
                                    .put("renderFps", (copy.size - 1) * 1000.0 / (copy.last()[0] - copy.first()[0]))
                                val intervals = copy.zipWithNext { a, b -> b[0] - a[0] }
                                row.put("intervalP95Ms", percentile(intervals, .95))
                                for ((name, column) in listOf("drain" to 1, "physics" to 2, "build" to 3, "drawSubmit" to 4,
                                    "sample" to 5, "vertex" to 6, "sheen" to 8, "color" to 9, "optics" to 10, "rim" to 11, "star" to 12))
                                    row.put(name + "P50Ms", percentile(copy.map { it[column] }, .5))
                                row.put("cpuP50Ms", percentile(copy.map { it[1] + it[2] + it[3] + it[4] }, .5))
                                    .put("cpuP95Ms", percentile(copy.map { it[1] + it[2] + it[3] + it[4] }, .95))
                            }
                            cases.put(row)
                            if (index < angles.size) next() else {
                                if (geometry) for (i in 0 until cases.length()) {
                                    val coverage = cases.getJSONObject(i).getJSONObject("coverage")
                                    check(coverage.getInt("wetSamples") > 0 && coverage.getInt("transparentWetSamples") == 0 &&
                                        coverage.getInt("uncoveredWetSamples") == 0) { "倾斜水体仍有缺口：$coverage" }
                                }
                                if (geometry) check(report.getBoolean("fullScreenViewport")) {
                                    "渲染视口没有覆盖整个屏幕：${report.getJSONObject("viewport")}" }
                                finish()
                            }
                        } else {
                            check(elapsed < durationNs + 8_000_000_000L) { "覆盖帧超时" }
                            val degrees = if (angle.isNaN()) 85 * sin(elapsed / 1e9 * PI / 4) else angle
                            val radians = Math.toRadians(degrees)
                            wave.setContainerGravity(sin(radians).toFloat(), cos(radians).toFloat(), .35f)
                            if (refreshExperiment == "invalidate") wave.invalidate()
                            if (Build.VERSION.SDK_INT >= 35 && refreshExperiment == "category") {
                                runCatching { wave.requestedFrameRate = View.REQUESTED_FRAME_RATE_CATEGORY_HIGH }
                                    .onFailure { row.put("categoryApiError", it.toString()) }
                                wave.invalidate()
                            }
                            if (refreshExperiment == "fixed-source" && Build.VERSION.SDK_INT >= 31) {
                                val surfaceView = field<Any>(wave, "glView") as android.view.SurfaceView
                                surfaceView.holder.surface.setFrameRate(120f,
                                    android.view.Surface.FRAME_RATE_COMPATIBILITY_FIXED_SOURCE,
                                    android.view.Surface.CHANGE_FRAME_RATE_ALWAYS)
                            }
                            if (refreshExperiment == "compatible120" && Build.VERSION.SDK_INT >= 31) {
                                val view = field<Any>(wave, "glView") as android.view.SurfaceView
                                view.holder.surface.setFrameRate(120f, android.view.Surface.FRAME_RATE_COMPATIBILITY_DEFAULT,
                                    android.view.Surface.CHANGE_FRAME_RATE_ALWAYS)
                            }
                            main.postDelayed(this, 16)
                        }
                    }
                }
                tick.run()
            }
        }
        val deadline = SystemClock.uptimeMillis() + 45000
        val ready = object : Runnable {
            override fun run() = guarded {
                if (finished) return@guarded
                if (SpeechInput.state.value?.ready == true) {
                    if (refreshExperiment == "held") {
                        if (SpeechInput.state.value?.phase != SpeechInput.Phase.LISTENING) {
                            check(SystemClock.uptimeMillis() < deadline) { "没有收到实际按住手势" }
                            val target = File(output, "touch-target.json")
                            if (!target.exists()) {
                                val at = IntArray(2).also(fab::getLocationOnScreen)
                                target.writeText(JSONObject().put("x", at[0] + fab.width / 2)
                                    .put("y", at[1] + fab.height / 2).toString())
                            }
                            main.postDelayed(this, 100)
                            return@guarded
                        }
                    } else { fab.performLongClick(); fab.cancelLongPress() }
                    check(SpeechInput.state.value?.phase == SpeechInput.Phase.LISTENING) { "真实长按未开始收音" }
                    main.postDelayed(object : Runnable { override fun run() = guarded {
                        if (finished) return@guarded
                        check(SpeechInput.state.value?.phase == SpeechInput.Phase.LISTENING) {
                            "测量前录音已经结束：${SpeechInput.state.value}"
                        }
                        val stage = field<View?>(ui, "waterStage")
                        val readyWave = field<WaveVisualizerFableSolHost?>(ui, "wave")
                        val at = IntArray(2).also { readyWave?.getLocationOnScreen(it) }
                        if (stage == null || stage.translationY != 0f || readyWave?.isAttachedToWindow != true ||
                            readyWave.width == 0 || at[0] != 0 || at[1] != 0) {
                            check(SystemClock.uptimeMillis() < deadline) { "水体入场未完成，不能测稳态视口" }
                            main.postDelayed(this, 50)
                            return@guarded
                        }
                        SpeechInput.visualizer = null // ASR 仍然收音；水体使用固定种子演示负载。
                        val wave = field<WaveVisualizerFableSolHost>(ui, "wave")
                        val backend = field<Any>(wave, "glView")
                        render = field(backend, if (compatibility) "render" else "renderThread")
                        renderer = field(render!!, "renderer")
                        // 对照固定同一颜色；生产仍沿用新记事随机配色。
                        wave.setThingBackground(com.ywwynm.everythingdone.model.ThingBackground.pure(0xff26a69a.toInt()))
                        renderer!!.setTuningValue("demo_mode", 1.0)
                        report.put("output", field<Any>(renderer!!, "screenOutput").toString())
                            .put("widthPx", wave.width).put("heightPx", wave.height)
                            .put("density", context.resources.displayMetrics.density)
                            .put("displayHz", home.windowManager.defaultDisplay.refreshRate)
                        val location = IntArray(2).also(wave::getLocationOnScreen)
                        val screen = android.graphics.Point().also(home.windowManager.defaultDisplay::getRealSize)
                        val parent = field<View>(ui, "parent")
                        val parentLocation = IntArray(2).also(parent::getLocationOnScreen)
                        report.put("viewport", JSONObject().put("x", location[0]).put("y", location[1])
                            .put("width", wave.width).put("height", wave.height)
                            .put("screenWidth", screen.x).put("screenHeight", screen.y)
                            .put("parentX", parentLocation[0]).put("parentY", parentLocation[1])
                            .put("parentWidth", parent.width).put("parentHeight", parent.height))
                            .put("fullScreenViewport", location[0] == 0 && location[1] == 0 &&
                                wave.width == screen.x && wave.height == screen.y)
                            .put("windowPreferredHz", home.window.attributes.preferredRefreshRate)
                            .put("windowPreferredMode", home.window.attributes.preferredDisplayModeId)
                            .put("contentOffsetDp", field<Float>(renderer!!, "contentOffsetYPx") / context.resources.displayMetrics.density)
                            .put("windowPowerSavingsBalanced", if (android.os.Build.VERSION.SDK_INT >= 35)
                                home.window.isFrameRatePowerSavingsBalanced else JSONObject.NULL)
                            .put("supportedModes", JSONArray(wave.display.supportedModes.map {
                                JSONObject().put("id", it.modeId).put("hz", it.refreshRate)
                                    .put("w", it.physicalWidth).put("h", it.physicalHeight)
                            }))
                        if (compatibility) {
                            val compatibilityWindow = field<Any>(ui, "compatibilityWindow")
                            val window = field<android.view.Window>(compatibilityWindow, "window")
                            report.put("compatibilityWindowPreferredHz", window.attributes.preferredRefreshRate)
                                .put("compatibilityWindowPreferredMode", window.attributes.preferredDisplayModeId)
                        }
                        val popup = field<android.widget.PopupWindow>(ui, "previewWindow")
                        val popupAttributes = popup.contentView.rootView.layoutParams as android.view.WindowManager.LayoutParams
                        report.put("popupPreferredHz", popupAttributes.preferredRefreshRate)
                            .put("popupPreferredMode", popupAttributes.preferredDisplayModeId)
                            .put("popupPowerSavingsBalanced", if (android.os.Build.VERSION.SDK_INT >= 35)
                                popupAttributes.isFrameRatePowerSavingsBalanced else JSONObject.NULL)
                        val display = checkNotNull(wave.display)
                        val best = display.supportedModes.filter { it.physicalWidth == display.mode.physicalWidth &&
                            it.physicalHeight == display.mode.physicalHeight }.maxBy { it.refreshRate }
                        report.put("highestSupportedHz", best.refreshRate)
                        check(home.window.attributes.preferredDisplayModeId == best.modeId &&
                            popupAttributes.preferredDisplayModeId == best.modeId) { "首页或卡片窗口未请求最高刷新率模式" }
                        if (refreshExperiment == "no-popup") popup.dismiss()
                        if (refreshExperiment == "compatible120") {
                            val mode = display.supportedModes.first { abs(it.refreshRate - 120f) < 1f &&
                                it.physicalWidth == display.mode.physicalWidth && it.physicalHeight == display.mode.physicalHeight }
                            home.window.attributes = home.window.attributes.apply {
                                preferredDisplayModeId = mode.modeId; preferredRefreshRate = mode.refreshRate
                            }
                            popupAttributes.preferredDisplayModeId = mode.modeId
                            popupAttributes.preferredRefreshRate = mode.refreshRate
                            home.windowManager.updateViewLayout(popup.contentView.rootView, popupAttributes)
                        }
                        if (resetScene) {
                            // 仅 Debug 对照：清除首次麦克风输入和入场耗时造成的模拟初态差异。
                            // GL 所有者线程替换模拟及派生状态，真实 ASR／麦克风继续运行。
                            field<Handler>(render!!, "handler").post {
                                try {
                                    val params = field<FableSolParams>(renderer!!, "params")
                                    params.set("demo_mode", 1.0)
                                    val mapper = FableSolFeatureMapper(params)
                                    setField(renderer!!, "mapper\$delegate", FableSolMutableLazy { mapper })
                                    val fresh = mapper.createSimulation()
                                    fresh.homeTiltResponseEnabledForTest = !intent.getBooleanExtra("oldHomeTilt", false)
                                    fresh.surface2d.forceModeOuterFieldForTest = modeOuter
                                    fresh.surface2d.forceKotlinFieldForTest = intent.getBooleanExtra("kotlinField", false)
                                    renderer!!.forceRedrawEnvironmentForTest = intent.getBooleanExtra("redrawEnvironment", false)
                                    render!!.usePresentationTimelineForTest = !intent.getBooleanExtra("originalPresentation", false)
                                    render!!.presentationExtraIntervalsForTest = intent.getIntExtra("presentationExtra", 1)
                                    setField(renderer!!, "sim\$delegate", FableSolMutableLazy { fresh })
                                    setField(renderer!!, "starField\$delegate", FableSolMutableLazy { FableSolStarField(field<Double>(renderer!!, "density")) })
                                    setField(renderer!!, "lastAudioElapsed", 0L)
                                    renderer!!.clearPendingAudio()
                                    renderer!!.resetFrameTimeAnchor()
                                    renderer!!.resize(wave.width, wave.height)
                                    main.post { guarded { next() } }
                                } catch (error: Throwable) { main.post { finish(error) } }
                            }
                        } else next()
                    } }, 2500)
                } else {
                    check(SystemClock.uptimeMillis() < deadline) { "识别器预热超时" }
                    main.postDelayed(this, 100)
                }
            }
        }
        main.post(ready)
    }

    @androidx.annotation.RequiresApi(33)
    private class SystemVsync : Choreographer.VsyncCallback {
        val grid = FableSolMetricWindow(512)
        val interval = FableSolMetricWindow(512)
        private var previous = 0L
        private val choreographer = Choreographer.getInstance()
        fun start() = choreographer.postVsyncCallback(this)
        fun stop() = choreographer.removeVsyncCallback(this)
        override fun onVsync(data: Choreographer.FrameData) {
            val timelines = data.frameTimelines
            if (timelines.size >= 2) grid.add((timelines[1].expectedPresentationTimeNanos -
                timelines[0].expectedPresentationTimeNanos) / 1e6)
            if (previous != 0L) interval.add((data.frameTimeNanos - previous) / 1e6)
            previous = data.frameTimeNanos
            choreographer.postVsyncCallback(this)
        }
    }

    companion object {
        private var running = false
        private fun percentile(values: List<Double>, q: Double): Double = values.sorted()[(q * (values.size - 1)).toInt()]
        private fun setField(owner: Any, name: String, value: Any) {
            owner.javaClass.getDeclaredField(name).apply { isAccessible = true }.set(owner, value)
        }
        @Suppress("UNCHECKED_CAST") private fun <T> field(owner: Any, name: String): T = try {
            owner.javaClass.getDeclaredField(name).apply { isAccessible = true }.get(owner) as T
        } catch (_: NoSuchFieldException) {
            (owner.javaClass.getDeclaredField(name + "$" + "delegate").apply { isAccessible = true }.get(owner) as Lazy<*>).value as T
        }
        private fun call(owner: Any, name: String) = owner.javaClass.getDeclaredMethod(name).apply { isAccessible = true }.invoke(owner)

        /** 取远离所有水面的湿区：此处若透明，只可能是几何未覆盖或合成错误。 */
        private fun coverage(renderer: FableSolGlRenderer, output: File, label: String): JSONObject {
            val width = field<Int>(renderer, "width"); val height = field<Int>(renderer, "height")
            val density = field<Double>(renderer, "density")
            val vertices = field<FloatArray>(renderer, "vertexData")
            val count = field<Int>(renderer, "vertexFloatCount")
            val front = field<FloatArray>(renderer, "frontData")
            val columns = field<Int>(renderer, "columns")
            val theta = field<Float>(renderer, "rotationRad").toDouble()
            val maxSurfaceY = (1 until count step 9).maxOf { vertices[it].toDouble() }
            val xMin = front[0].toDouble(); val xMax = front[(columns - 1) * 18].toDouble()
            val bottom = front[10].toDouble()
            val pixels = ByteBuffer.allocateDirect(width * height * 4)
            if (field<Any>(renderer, "screenOutput").toString() == "SCRGB") {
                // scRGB 的默认缓冲为 RGBA16F；不能使用仅适合 UNORM 缓冲的 UBYTE 读取。
                val floats = ByteBuffer.allocateDirect(width * height * 16).order(ByteOrder.nativeOrder()).asFloatBuffer()
                GLES30.glReadPixels(0, 0, width, height, GLES30.GL_RGBA, GLES30.GL_FLOAT, floats)
                for (i in 0 until width * height * 4) pixels.put(i, (floats.get(i).coerceIn(0f, 1f) * 255).roundToInt().toByte())
            } else GLES30.glReadPixels(0, 0, width, height, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, pixels)
            val error = GLES30.glGetError()
            check(error == GLES30.GL_NO_ERROR) { "读取实际呈现缓冲失败：GL $error" }
            var wet = 0; var holes = 0; var geometricalHoles = 0
            for (y in 4 until height - 4 step 16) for (x in 4 until width - 4 step 16) {
                val cx = x - width / 2.0; val cy = y - height / 2.0
                val localX = cos(theta) * cx - sin(theta) * cy
                val localY = sin(theta) * cx + cos(theta) * cy
                if (localY > maxSurfaceY + density * 12) {
                    wet++
                    if (localX < xMin || localX > xMax || localY > bottom) geometricalHoles++
                    if ((pixels.get(((height - 1 - y) * width + x) * 4 + 3).toInt() and 255) < 240) holes++
                }
            }
            val argb = IntArray(width * height) { i ->
                val p = ((height - 1 - i / width) * width + i % width) * 4
                ((pixels.get(p + 3).toInt() and 255) shl 24) or ((pixels.get(p).toInt() and 255) shl 16) or
                    ((pixels.get(p + 1).toInt() and 255) shl 8) or (pixels.get(p + 2).toInt() and 255)
            }
            Bitmap.createBitmap(argb, width, height, Bitmap.Config.ARGB_8888).also { bitmap ->
                File(output, "$label.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                bitmap.recycle()
            }
            val sim = field<FableSolSimulation>(renderer, "sim")
            return JSONObject().put("theta", Math.toDegrees(theta)).put("wetSamples", wet)
                .put("transparentWetSamples", holes).put("uncoveredWetSamples", geometricalHoles)
                .put("leftDp", xMin / density).put("rightDp", xMax / density).put("bottomDp", bottom / density)
                .put("gridSpanDp", sim.uGrid.last() - sim.uGrid.first()).put("columns", columns)
        }
    }
}
