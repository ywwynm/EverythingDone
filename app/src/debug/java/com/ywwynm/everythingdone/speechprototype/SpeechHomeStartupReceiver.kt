package com.ywwynm.everythingdone.speechprototype

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.ComponentCallbacks2
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Choreographer
import android.view.View
import android.view.MotionEvent
import android.view.WindowManager
import android.view.inspector.WindowInspector
import com.ywwynm.everythingdone.activities.ThingsActivity
import com.ywwynm.everythingdone.interaction.UiInteractions
import com.ywwynm.everythingdone.speech.HomeSpeechInput
import com.ywwynm.everythingdone.speech.SpeechInput
import com.ywwynm.everythingdone.views.recording.fablesol.WaveVisualizerFableSolHost
import com.ywwynm.everythingdone.views.recording.fablesol.FableSolGlRenderThread
import com.ywwynm.everythingdone.views.recording.fablesol.FableSolTuning
import com.ywwynm.everythingdone.views.recording.fablesol.FableSolHdrPolicy
import com.ywwynm.everythingdone.speech.SpeechMicrophonePermission
import com.ywwynm.everythingdone.model.ThingBackground
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** 普通应用进程中执行真实长按入口，不使用会影响 ART 性能的 Instrumentation；一律取消。 */
class SpeechHomeStartupReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (running) return
        val run = intent.getStringExtra("run") ?: return
        require(run.matches(Regex("[A-Za-z0-9_-]{1,64}")))
        val sessions = field<Map<*, *>>(UiInteractions, "sessions")
        val home = sessions.keys.filterIsInstance<ThingsActivity>().firstOrNull { it.hasWindowFocus() } ?: return
        val ui = field<HomeSpeechInput>(home, "homeSpeech")
        val fab = field<View>(ui, "fab")
        if (intent.getBooleanExtra("status", false)) {
            val granted = SpeechMicrophonePermission.granted(context)
            val report = JSONObject().put("granted", granted)
                .put("phase", SpeechInput.state.value?.phase?.name)
                .put("active", field<Any?>(SpeechInput, "active") != null)
            if (!granted) report.put("deniedStartAccepted", SpeechInput.start(ThingBackground.pure(0xff336655.toInt()), null))
            val output = File(context.getExternalFilesDir(null), "speech-home-startup/$run.json")
            output.parentFile?.mkdirs(); output.writeText(report.toString(2))
            return
        }
        if (intent.getBooleanExtra("permission", false)) { fab.performLongClick(); return }
        running = true
        val compatibility = intent.getBooleanExtra("compatibility", false)
        val output = File(context.getExternalFilesDir(null), "speech-home-startup/$run.json")
        val report = JSONObject().put("compatibility", compatibility)
        val oldStrength = FableSolTuning.hdrStrength(context)
        FableSolTuning.setHdrStrength(context, FableSolHdrPolicy.DEFAULT_STRENGTH)
        val cases = JSONArray()
        val handler = Handler(Looper.getMainLooper())
        fun cancel() {
            SpeechInput.finish(cancelled = true)
            val now = SystemClock.uptimeMillis()
            val event = MotionEvent.obtain(now, now, MotionEvent.ACTION_CANCEL, 0f, 0f, 0)
            fab.dispatchTouchEvent(event); event.recycle()
            call(ui, "hide")
        }
        fun finish(error: String? = null) {
            cancel()
            call(ui, "releaseVisuals")
            FableSolTuning.setHdrStrength(context, oldStrength)
            WaveVisualizerFableSolHost.homeCompatibilityForDiagnostics = false
            ui.onResume()
            home.window.decorView.invalidate()
            report.put("cases", cases).put("error", error ?: JSONObject.NULL)
            output.parentFile?.mkdirs(); output.writeText(report.toString(2))
            running = false
        }
        WaveVisualizerFableSolHost.homeCompatibilityForDiagnostics = compatibility
        call(ui, "releaseVisuals")
        ui.onResume()
        home.window.decorView.invalidate()
        var index = 0
        fun idleWindows() = WindowInspector.getGlobalWindowViews().count {
            val title = (it.layoutParams as? WindowManager.LayoutParams)?.title?.toString().orEmpty()
            title.contains("HomeSpeechHdrWindow") || title.contains("FableSolMediaUnderlay")
        }
        fun verifyLifecycle() {
            val oldWave = field<Any?>(ui, "wave")
            val backend = oldWave?.let { field<Any>(it, "glView") }
            val render = backend?.let { field<FableSolGlRenderThread>(it, if (compatibility) "render" else "renderThread") }
            field<ComponentCallbacks2>(ui, "memoryCallbacks").onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW)
            val deadline = SystemClock.uptimeMillis() + 5000
            val wait = object : Runnable {
                override fun run() {
                    if (render != null && field<Any?>(render, "handler") != null && SystemClock.uptimeMillis() < deadline) {
                        handler.postDelayed(this, 50); return
                    }
                    val result = JSONObject().put("idleWindows", idleWindows())
                        .put("trimClearedVisuals", field<Any?>(ui, "wave") == null)
                        .put("trimReleasedRenderer", render == null || field<Any?>(render, "handler") == null)
                    ui.onPause()
                    result.put("pauseClearedPreparedWindow", field<Any?>(ui, "preparedCompatibilityWindow") == null)
                    report.put("lifecycle", result)
                    finish(if (result.getInt("idleWindows") != 0 || !result.getBoolean("trimClearedVisuals") ||
                        !result.getBoolean("trimReleasedRenderer") || !result.getBoolean("pauseClearedPreparedWindow"))
                        "lifecycle_cleanup_failed" else null)
                }
            }
            handler.post(wait)
        }
        lateinit var next: () -> Unit
        next = next@{
            if (home.isDestroyed || !home.hasWindowFocus()) { finish("home_not_ready"); return@next }
            val began = SystemClock.uptimeMillis()
            val row = JSONObject().put("index", index++)
                .put("visualsPrepared", field<Any?>(ui, "wave") != null)
                .put("idleWindowAbsent", field<Any?>(ui, "compatibilityWindow") == null)
                .put("systemIdleWindows", idleWindows())
            fab.performLongClick()
            row.put("longClickWorkMs", SystemClock.uptimeMillis() - began)
            val stage = field<View?>(ui, "waterStage")
            if (stage == null || SpeechInput.state.value?.phase != SpeechInput.Phase.LISTENING) {
                finish("long_click_did_not_start"); return@next
            }
            val backend = field<Any>(field<Any>(ui, "wave"), "glView")
            val render = field<FableSolGlRenderThread>(backend, if (compatibility) "render" else "renderThread")
            val timings = java.util.Collections.synchronizedList(mutableListOf<JSONObject>())
            render.frameTimingObserver = { t ->
                if (timings.size < 12) timings.add(JSONObject().put("ms", SystemClock.uptimeMillis() - began)
                    .put("drainMs", t.drainNs / 1e6).put("physicsMs", t.physicsNs / 1e6)
                    .put("buildMs", t.buildNs / 1e6).put("drawMs", t.drawNs / 1e6))
            }
            val frames = JSONArray()
            var firstMotion = -1L
            var entered = -1L
            val callback = object : Choreographer.FrameCallback {
                override fun doFrame(frameTimeNanos: Long) {
                    val ms = SystemClock.uptimeMillis() - began
                    val fraction = stage.translationY / stage.height.coerceAtLeast(1)
                    frames.put(JSONObject().put("ms", ms).put("hiddenFraction", fraction))
                    if (fraction < .99f && firstMotion < 0) firstMotion = ms
                    if (fraction <= .001f && entered < 0) entered = ms
                    if ((entered >= 0 && ms > entered + 600) || ms > 10000) {
                        row.put("firstMotionMs", firstMotion).put("enteredMs", entered).put("frames", frames)
                            .put("output", field<Any>(field<Any>(render, "renderer"), "screenOutput").toString())
                            .put("renderTimings", JSONArray(synchronized(timings) { timings.toList() }))
                        render.frameTimingObserver = null
                        cases.put(row)
                        cancel()
                        if (index < 3 && entered >= 0) handler.postDelayed({ next() }, 3500)
                        else handler.postDelayed({ if (entered < 0) finish("entry_timeout") else verifyLifecycle() }, 1200)
                    } else Choreographer.getInstance().postFrameCallback(this)
                }
            }
            Choreographer.getInstance().postFrameCallback(callback)
        }
        val deadline = SystemClock.uptimeMillis() + 45000
        val ready = object : Runnable {
            override fun run() {
                if (SpeechInput.state.value?.ready == true) handler.postDelayed({ next() }, 3500)
                else if (SystemClock.uptimeMillis() < deadline) handler.postDelayed(this, 100)
                else finish("recognizer_not_ready")
            }
        }
        handler.post(ready)
    }
    companion object {
        private var running = false
        @Suppress("UNCHECKED_CAST") private fun <T> field(owner: Any, name: String): T =
            owner.javaClass.getDeclaredField(name).apply { isAccessible = true }.get(owner) as T
        private fun call(owner: Any, name: String) = owner.javaClass.getDeclaredMethod(name)
            .apply { isAccessible = true }.invoke(owner)
    }
}
