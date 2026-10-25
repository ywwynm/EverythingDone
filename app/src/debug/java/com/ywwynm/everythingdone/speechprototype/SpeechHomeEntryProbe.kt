package com.ywwynm.everythingdone.speechprototype

import android.app.Instrumentation
import android.content.Intent
import android.graphics.Color
import android.opengl.GLES30
import android.os.Bundle
import android.os.SystemClock
import android.view.Choreographer
import android.view.View
import androidx.lifecycle.MutableLiveData
import com.ywwynm.everythingdone.activities.ThingsActivity
import com.ywwynm.everythingdone.model.ThingBackground
import com.ywwynm.everythingdone.speech.HomeSpeechInput
import com.ywwynm.everythingdone.speech.SpeechInput
import com.ywwynm.everythingdone.views.recording.fablesol.FableSolGlRenderer
import com.ywwynm.everythingdone.views.recording.fablesol.FableSolTuning
import com.ywwynm.everythingdone.views.recording.fablesol.FableSolHdrPolicy
import com.ywwynm.everythingdone.views.recording.fablesol.FableSolRealtimeAnalyzer
import com.ywwynm.everythingdone.views.recording.fablesol.FableSolCaptureProfile
import com.ywwynm.everythingdone.views.recording.fablesol.FableSolSimulation
import com.ywwynm.everythingdone.views.recording.fablesol.FableSolHomeTiltSession
import com.ywwynm.everythingdone.views.recording.fablesol.WaveVisualizerFableSolHost
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.atomic.AtomicReference

/** 真实首页视觉入口的冷／热帧时序；可选真实麦克风，结束一律取消，不创建记事。 */
class SpeechHomeEntryProbe : Instrumentation() {
    @Volatile private var resumedHome: ThingsActivity? = null
    private var compatibility = false
    private var geometryOnly = false
    private var microphone = false
    private var sessionReset = false
    private var startupTilt = false
    private var resetDelayMs = 600L
    private lateinit var ui: HomeSpeechInput
    private val report = JSONObject()
    private val cases = JSONArray()
    override fun onCreate(arguments: Bundle?) {
        compatibility = arguments?.getString("compatibility") == "true"
        geometryOnly = arguments?.getString("geometryOnly") == "true"
        microphone = arguments?.getString("microphone") == "true"
        sessionReset = arguments?.getString("sessionReset") == "true"
        startupTilt = arguments?.getString("startupTilt") == "true"
        resetDelayMs = arguments?.getString("resetDelayMs")?.toLongOrNull()?.coerceAtLeast(0L) ?: 600L
        super.onCreate(arguments); start()
    }
    override fun callActivityOnResume(activity: android.app.Activity) {
        super.callActivityOnResume(activity)
        if (activity is ThingsActivity) resumedHome = activity
    }
    private fun <T> main(action: () -> T): T {
        var result: Result<T>? = null
        runOnMainSync { result = runCatching(action) }
        return result!!.getOrThrow()
    }
    @Suppress("UNCHECKED_CAST") private fun <T> field(owner: Any, name: String): T = try {
        owner.javaClass.getDeclaredField(name).apply { isAccessible = true }.get(owner) as T
    } catch (_: NoSuchFieldException) {
        (owner.javaClass.getDeclaredField(name + "$" + "delegate").apply { isAccessible = true }
            .get(owner) as Lazy<*>).value as T
    }
    private fun call(name: String) = ui.javaClass.getDeclaredMethod(name).apply { isAccessible = true }.invoke(ui)

    override fun onStart() {
        val oldStrength = FableSolTuning.hdrStrength(targetContext)
        val oldTilt = FableSolTuning.liveTiltEnabled(targetContext)
        FableSolTuning.setHdrStrength(targetContext, FableSolHdrPolicy.DEFAULT_STRENGTH)
        // 首音频层高回归固定姿态。实时重力／俯仰会改变取景峰值，不能把它算成音频初始化跳变；
        // 真实传感器由 SpeechHomeCancellationProbe 独立覆盖并恢复用户选择。
        FableSolTuning.setLiveTiltEnabled(targetContext, startupTilt)
        val output = File(targetContext.getExternalFilesDir(null), "speech-home-entry-probe").apply { mkdirs() }
        try {
            main { WaveVisualizerFableSolHost.homeCompatibilityForDiagnostics = compatibility }
            var activity = startActivitySync(Intent(targetContext, ThingsActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as ThingsActivity
            val until = SystemClock.uptimeMillis() + 45000
            while (SystemClock.uptimeMillis() < until && !main {
                resumedHome?.let { activity = it }
                SpeechInput.state.value?.ready == true && activity.hasWindowFocus() && !activity.isDestroyed
            }) SystemClock.sleep(40)
            main {
                report.put("startup", JSONObject().put("destroyed", activity.isDestroyed)
                    .put("focus", activity.hasWindowFocus()).put("ready", SpeechInput.state.value?.ready))
                ui = field(activity, "homeSpeech"); call("releaseVisuals")
            }
            waitForIdleSync()
            for (name in if (startupTilt) listOf("actual-sensor", "early-pose", "late-pose", "early-repeat")
                else if (sessionReset) listOf("cold", "repeat", "repeat-again") else listOf("cold", "repeat")) {
                val sample = record(name)
                cases.put(sample)
                main {
                    if (microphone) SpeechInput.finish(cancelled = true)
                    call("hide")
                    if (!microphone) (SpeechInput.state as MutableLiveData).value = SpeechInput.Snapshot(ready = true)
                }
                if (microphone) {
                    val stopBy = SystemClock.uptimeMillis() + 10000
                    while (SystemClock.uptimeMillis() < stopBy && main { SpeechInput.state.value?.phase != SpeechInput.Phase.IDLE }) SystemClock.sleep(25)
                    check(main { SpeechInput.state.value?.phase == SpeechInput.Phase.IDLE }) { "麦克风取消未完成" }
                }
                if (sessionReset || startupTilt) {
                    val hiddenBy = SystemClock.uptimeMillis() + 5000
                    while (SystemClock.uptimeMillis() < hiddenBy && main { field<Boolean>(ui, "exiting") }) SystemClock.sleep(1)
                    check(main { !field<Boolean>(ui, "exiting") }) { "退场没有完成" }
                }
                SystemClock.sleep(if (sessionReset || startupTilt) resetDelayMs else 160)
            }
            if (sessionReset) check((0 until cases.length()).all {
                cases.getJSONObject(it).getBoolean("startsSilent")
            }) { "新一轮首页语音仍携带上一轮声音／物理状态" }
            if (sessionReset) {
                val first = cases.getJSONObject(0).getJSONObject("firstSilentFrame")
                for (i in 1 until cases.length()) {
                    val next = cases.getJSONObject(i).getJSONObject("firstSilentFrame")
                    check(next.getInt("positionHash") == first.getInt("positionHash")) { "新会话首帧浪形不等于初始静音浪形" }
                    if (!compatibility) for (key in listOf("rendererId", "programId", "sceneTexture")) {
                        check(first.getInt(key) == next.getInt(key)) { "重置声音不应重建 $key" }
                    }
                }
            }
            check((0 until cases.length()).all { cases.getJSONObject(it).getBoolean("firstBufferBeforeRise") }) {
                "水体首个有效缓冲出现前入场位移已推进"
            }
            check((0 until cases.length()).all { kotlin.math.abs(cases.getJSONObject(it).getDouble("finalTranslation")) < 1 }) {
                "水体入场未完成"
            }
            if (microphone) check((0 until cases.length()).all {
                cases.getJSONObject(it).optDouble("firstAudioJumpDp", Double.POSITIVE_INFINITY) < 1.0
            }) { "未覆盖首批真实音频或发生水面突变，见 cases 的完整帧记录" }
            if (compatibility && !geometryOnly) check((0 until cases.length()).all { cases.getJSONObject(it).getBoolean("foregroundInWaterBuffer") }) {
                "兼容水体没有合成前景提示"
            }
            main {
                call("releaseVisuals")
                ui.javaClass.getDeclaredMethod("show", ThingBackground::class.java).apply { isAccessible = true }
                    .invoke(ui, ThingBackground.pure(Color.rgb(47, 107, 102)))
                call("hide")
            }
            SystemClock.sleep(1500)
            main {
                check(field<Any?>(ui, "animator") == null) { "取消后迟到回调重启入场动画" }
                check(field<Any?>(ui, "entrance") == null) { "取消后迟到回调重启水体入场" }
                if (compatibility) check(field<Any?>(ui, "compatibilityWindow") == null)
            }
            report.put("cancelBeforeReady", true)
            report.put("passed", true)
        } catch (error: Throwable) { report.put("error", error.stackTraceToString()) }
        finally {
            FableSolTuning.setHdrStrength(targetContext, oldStrength)
            FableSolTuning.setLiveTiltEnabled(targetContext, oldTilt)
            runCatching { main {
                if (::ui.isInitialized) call("hide")
                if (microphone) SpeechInput.finish(cancelled = true)
                (SpeechInput.state as MutableLiveData).value = SpeechInput.Snapshot(ready = true)
                WaveVisualizerFableSolHost.homeCompatibilityForDiagnostics = false
            } }.exceptionOrNull()?.let { report.put("cleanupError", it.stackTraceToString()) }
            report.put("compatibility", compatibility).put("microphone", microphone)
                .put("sessionReset", sessionReset).put("startupTilt", startupTilt).put("resetDelayMs", resetDelayMs).put("cases", cases)
            File(output, "report.json").writeText(report.toString(2))
            finish(0, Bundle().apply { putString("report", File(output, "report.json").absolutePath) })
        }
    }

    private fun record(name: String): JSONObject {
        val frames = java.util.Collections.synchronizedList(mutableListOf<JSONObject>())
        val uiFrames = java.util.Collections.synchronizedList(mutableListOf<JSONObject>())
        val uiPose = AtomicReference(JSONObject())
        val observerFailure = AtomicReference<Throwable?>(null)
        val foregroundPixels = AtomicReference<Int?>(null)
        val began = SystemClock.uptimeMillis()
        var running = true
        lateinit var water: WaveVisualizerFableSolHost
        lateinit var renderer: FableSolGlRenderer
        lateinit var callback: Choreographer.FrameCallback
        var syntheticPose: FableSolHomeTiltSession? = null
        var injected = false
        var riseAt = 0L
        main {
            val background = ThingBackground.pure(Color.rgb(47, 107, 102))
            if (microphone) check(SpeechInput.start(background, null)) { "无法开启真实麦克风会话" }
            ui.javaClass.getDeclaredMethod("show", ThingBackground::class.java).apply { isAccessible = true }
                .invoke(ui, background)
            if (!microphone) (SpeechInput.state as MutableLiveData).value = SpeechInput.Snapshot(
                SpeechInput.Phase.LISTENING, "首帧时序与提示文字验证", ready = true)
            water = field(ui, "wave")
            val backend: Any = field(water, "glView")
            val render: Any = field(backend, if (compatibility) "render" else "renderThread")
            renderer = field(render, "renderer")
            if (startupTilt && name != "actual-sensor") {
                // 保留实际首页的入场/退场调用，只把传感器生产端换为确定性样本。
                // 替换 Registration 身份后旧回调会被生产 listener 拒绝，避免与真实传感器竞争。
                val tilt: Any = field(ui, "tilt")
                synchronized(field<Any>(tilt, "lock")) {
                    val old: Any = field(tilt, "registration")
                    val manager = field<android.hardware.SensorManager>(old, "manager")
                    val thread = field<android.os.HandlerThread>(old, "thread")
                    manager.unregisterListener(old as android.hardware.SensorEventListener)
                    thread.quitSafely()
                    field<FableSolHomeTiltSession>(old, "pose").close()
                    val pose = water.beginHomeTilt()
                    syntheticPose = pose
                    val replacement = old.javaClass.declaredConstructors.single().apply { isAccessible = true }
                        .newInstance(tilt, manager, thread, pose, field<Int>(old, "rotation"))
                    tilt.javaClass.getDeclaredField("registration").apply { isAccessible = true }.set(tilt, replacement)
                    // 固定迟到用例的起点，排除 show() 返回前真实传感器抢先到达的设备差异。
                    if (name == "late-pose") { water.setContainerGravity(0f, 1f, 0f); water.resetHomeSession() }
                    if (name != "late-pose") {
                        pose.offer(0f, .8660254f, .5f)
                        injected = true
                    }
                }
            }
            fun pose() {
                val host = (water.parent as? View)?.takeIf {
                    it.javaClass.simpleName == "FableSolForegroundLayout"
                } ?: water
                val height = host.height.takeIf { it > 0 } ?: host.layoutParams.height
                val location = IntArray(2).also(host::getLocationOnScreen)
                uiPose.set(JSONObject().put("elapsedMs", SystemClock.uptimeMillis() - began)
                    .put("translation", host.translationY).put("height", height)
                    .put("screenX", location[0]).put("screenY", location[1])
                    .put("hiddenFraction", host.translationY / height.coerceAtLeast(1)))
                uiFrames.add(uiPose.get())
                if (startupTilt && host.translationY < height * .98f && riseAt == 0L)
                    riseAt = SystemClock.uptimeMillis()
                if (startupTilt && name == "late-pose" && !injected && riseAt != 0L &&
                    SystemClock.uptimeMillis() - riseAt >= 300) {
                    syntheticPose!!.offer(0f, .8660254f, .5f)
                    injected = true
                }
            }
            pose()
            callback = Choreographer.FrameCallback {
                if (running) { pose(); Choreographer.getInstance().postFrameCallback(callback) }
            }
            Choreographer.getInstance().postFrameCallback(callback)
            renderer.presentationObserver = { source ->
                try {
                val vertices: FloatArray = field(source, "vertexData")
                val count: Int = field(source, "vertexFloatCount")
                val height: Int = field(source, "height")
                var top = Float.POSITIVE_INFINITY
                var i = 1
                while (i < count) { top = minOf(top, vertices[i] + height / 2f); i += 9 }
                var positionHash = 1
                if (sessionReset) for (vertex in 0 until count step 9) {
                    positionHash = 31 * positionHash + vertices[vertex].toRawBits()
                    positionHash = 31 * positionHash + vertices[vertex + 1].toRawBits()
                }
                frames.add(JSONObject().put("elapsedMs", SystemClock.uptimeMillis() - began)
                    .put("ui", uiPose.get()).put("width", field<Int>(source, "width"))
                    .put("height", height).put("peakY", if (top.isFinite()) top else -1f)
                    .put("alpha", field<Float>(source, "presentationAlpha"))
                    .put("foregroundTexture", field<Int>(source, "foregroundTexture"))
                    .put("audioFrames", field<Int>(source, "perfAudioFrames"))
                    .put("simulationTime", field<FableSolSimulation>(source, "sim").t)
                    .put("soundEnergy", field<Double>(field<Any>(source, "mapper"), "levelEnergy"))
                    .put("soundWaterDrive", field<FableSolSimulation>(source, "sim").visualWaterDrive01)
                    .put("rendererId", System.identityHashCode(source))
                    .put("programId", System.identityHashCode(field<Any>(source, "waterProgram")))
                    .put("sceneTexture", field<Int>(source, "sceneTextureId"))
                    .put("positionHash", positionHash)
                    .put("tiltDeg", field<Double>(field<Any>(source, "sim"), "thetaDeg"))
                    .put("pitchDeg", field<Double>(field<Any>(source, "sim"), "pitchDeg"))
                    .put("layerSpread", field<Double>(field<Any>(source, "sim"), "layerSpread"))
                    .apply {
                        if (startupTilt) {
                            val sim = field<FableSolSimulation>(source, "sim")
                            put("pitchLag", Math.toDegrees(sim.surface2d.pitchEffRad) - sim.motionPitchDeg)
                            put("rollLag", Math.toDegrees(sim.layers[0].thetaEff) - sim.thetaDeg)
                            val session: FableSolHomeTiltSession? = field(source, "homeTiltSession")
                            val state: Any = field(source, "homeTiltState")
                            put("poseVisible", session?.visible == true)
                            put("poseInitialized", session?.initialized == true)
                            put("poseClosed", session?.closed == true)
                            put("poseHasInput", session?.inbox?.hasUpdateAfter(0) == true)
                            put("poseConsumed", field<Any?>(state, "session") === session && field<Int>(state, "consumed") != 0)
                            put("poseNeedsFrame", source.homeTiltNeedsFrame())
                            val columns: Int = field(source, "columns")
                            val front = vertices[(columns / 2) * 9 + 1]
                            val back = vertices[(96 * columns + columns / 2) * 9 + 1]
                            put("layerSpanDp", (front - back) / targetContext.resources.displayMetrics.density)
                        }
                    })
                val texture = field<Int>(source, "foregroundTexture")
                if (!geometryOnly && texture != 0 && foregroundPixels.get() == null) {
                    val previous = IntArray(1)
                    GLES30.glGetIntegerv(GLES30.GL_READ_FRAMEBUFFER_BINDING, previous, 0)
                    val buffer = IntArray(1); GLES30.glGenFramebuffers(1, buffer, 0)
                    try {
                        GLES30.glBindFramebuffer(GLES30.GL_READ_FRAMEBUFFER, buffer[0])
                        GLES30.glFramebufferTexture2D(GLES30.GL_READ_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, texture, 0)
                        check(GLES30.glCheckFramebufferStatus(GLES30.GL_READ_FRAMEBUFFER) == GLES30.GL_FRAMEBUFFER_COMPLETE)
                        val width = field<Int>(source, "width")
                        val strip = minOf(height, (180 * targetContext.resources.displayMetrics.density).toInt())
                        val pixels = java.nio.ByteBuffer.allocateDirect(width * strip * 4)
                        // 与 present.frag 一致：HWUI 导入纹理原点在左上，提示位于纹理的下方。
                        GLES30.glReadPixels(0, height - strip, width, strip, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, pixels)
                        check(GLES30.glGetError() == GLES30.GL_NO_ERROR)
                        var count = 0
                        for (i in 3 until pixels.capacity() step 4) if ((pixels.get(i).toInt() and 255) > 16) count++
                        foregroundPixels.set(count)
                    } finally {
                        GLES30.glBindFramebuffer(GLES30.GL_READ_FRAMEBUFFER, previous[0]); GLES30.glDeleteFramebuffers(1, buffer, 0)
                    }
                }
                } catch (error: Throwable) { observerFailure.compareAndSet(null, error) }
            }
        }
        try {
            val deadline = SystemClock.uptimeMillis() + 8000
            while (SystemClock.uptimeMillis() < deadline) {
                if (frames.size >= 2 && main {
                    ((water.parent as? View)?.takeIf { it.javaClass.simpleName == "FableSolForegroundLayout" } ?: water).translationY == 0f
                }) break
                SystemClock.sleep(25)
            }
            SystemClock.sleep(if (microphone || startupTilt) 1800 else if (geometryOnly) 800 else 100)
            if (startupTilt && name == "actual-sensor") {
                // 真机 HAL 首样本可能晚于入场；只延长探针观测，应用本身不等待。
                val sensorBy = began + 10000
                while (SystemClock.uptimeMillis() < sensorBy && synchronized(frames) {
                    frames.lastOrNull()?.optBoolean("poseInitialized") != true
                }) SystemClock.sleep(25)
            }
            if (sessionReset) {
                // 经过真实特征分析和生产接收队列激起水体，避免仅测一个从未收到声音的空会话。
                val analyzer = FableSolRealtimeAnalyzer(16000, FableSolCaptureProfile.PHONE_CAPTURE_V1)
                repeat(48) { batch ->
                    val pcm = DoubleArray(800) { n ->
                        val t = (batch * 800 + n) / 16000.0
                        (.4 + .3 * kotlin.math.sin(2 * Math.PI * 3 * t)) * kotlin.math.sin(2 * Math.PI * 220 * t)
                    }
                    val (features, events) = analyzer.feed(pcm)
                    water.onAudioFrames(features, events)
                    SystemClock.sleep(50)
                }
            }
            if (microphone) {
                val audioBy = SystemClock.uptimeMillis() + 6000
                while (SystemClock.uptimeMillis() < audioBy && synchronized(frames) { frames.none { it.getInt("audioFrames") > 0 } }) SystemClock.sleep(25)
            }
            val rows = synchronized(frames) { frames.toList() }
            observerFailure.get()?.let { throw it }
            check(rows.isNotEmpty()) { "没有真实 GL 帧：" + main {
                "attached=${water.isAttachedToWindow},shown=${water.isShown},size=${water.width}x${water.height}," +
                    "resumed=${field<Boolean>(ui,"resumed")},disposed=${field<Boolean>(ui,"disposed")},state=${SpeechInput.state.value}"
            } }
            val first = rows.first { it.getDouble("alpha") > .99 }
            val last = rows.last()
            if (startupTilt) {
                report.put("lastStartupCase", JSONObject().put("name", name).put("frames", JSONArray(rows))
                    .put("uiFrames", JSONArray(synchronized(uiFrames) { uiFrames.toList() })))
                check(last.getBoolean("poseVisible") && last.getBoolean("poseInitialized")) { "实际首页没有完成本轮初始姿态交接：$last" }
                if (name != "actual-sensor") {
                    check(injected && kotlin.math.abs(last.getDouble("pitchDeg") - 30) < .01) { "确定性首姿态未生效" }
                    val aligned = rows.filter { it.getBoolean("poseConsumed") }
                    check(aligned.isNotEmpty()) { "新通道的真实姿态没有被消费" }
                    check(aligned.all { kotlin.math.abs(it.getDouble("pitchLag")) < .01 }) { "首姿态仍注入俯仰回弹" }
                    check(aligned.all { kotlin.math.abs(it.getDouble("rollLag")) < .01 }) { "首姿态仍注入滚转回弹" }
                    if (name == "late-pose") {
                        val changes = rows.zipWithNext().map { (a, b) -> b.getDouble("pitchDeg") - a.getDouble("pitchDeg") }
                        check(changes.all { it > -.01 } && changes.maxOrNull()!! < 12) { "迟到首姿态不是平滑单调对齐" }
                    }
                }
                report.remove("lastStartupCase")
            }
            if (sessionReset) check(last.getDouble("soundEnergy") > .001) { "测试声音没有驱动实际水体" }
            val firstAudioIndex = rows.indexOfFirst { it.getInt("audioFrames") > 0 }
            val audioJumpDp = if (firstAudioIndex > 0) kotlin.math.abs(rows[firstAudioIndex].getDouble("peakY") -
                rows[firstAudioIndex - 1].getDouble("peakY")) / targetContext.resources.displayMetrics.density else null
            return JSONObject().put("name", name).put("frames", JSONArray(rows))
                .put("uiFrames", JSONArray(synchronized(uiFrames) { uiFrames.toList() }))
                .put("firstBufferMs", first.getLong("elapsedMs"))
                .put("firstSilentFrame", JSONObject(first.toString()).apply { remove("ui") })
                .put("startsSilent", first.getDouble("soundEnergy") == 0.0 &&
                    first.getDouble("soundWaterDrive") == 0.0 && first.getDouble("simulationTime") == 0.0)
                .put("firstBufferHiddenFraction", first.getJSONObject("ui").getDouble("hiddenFraction"))
                .put("firstBufferBeforeRise", first.getJSONObject("ui").getDouble("hiddenFraction") >= .98)
                .put("foregroundInWaterBuffer", last.getInt("foregroundTexture") != 0 && (foregroundPixels.get() ?: 0) > 64)
                .put("foregroundTextPixels", foregroundPixels.get())
                .put("firstAudioJumpDp", audioJumpDp)
                .put("finalTranslation", main {
                    ((water.parent as? View)?.takeIf { it.javaClass.simpleName == "FableSolForegroundLayout" } ?: water).translationY
                })
        } finally {
            renderer.presentationObserver = null
            main { running = false; Choreographer.getInstance().removeFrameCallback(callback) }
        }
    }
}
