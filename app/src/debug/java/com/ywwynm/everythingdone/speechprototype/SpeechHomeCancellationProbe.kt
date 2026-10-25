package com.ywwynm.everythingdone.speechprototype

import android.app.Instrumentation
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.os.Handler
import android.os.SystemClock
import android.view.Choreographer
import android.view.MotionEvent
import android.view.Surface
import android.view.View
import android.view.inspector.WindowInspector
import android.widget.PopupWindow
import com.ywwynm.everythingdone.activities.ThingsActivity
import com.ywwynm.everythingdone.speech.HomeSpeechInput
import com.ywwynm.everythingdone.speech.SpeechInput
import com.ywwynm.everythingdone.views.recording.fablesol.FableSolTuning
import com.ywwynm.everythingdone.views.recording.fablesol.FableSolHdrPolicy
import com.ywwynm.everythingdone.views.recording.fablesol.WaveVisualizerFableSolHost
import com.ywwynm.everythingdone.views.recording.fablesol.FableSolGlRenderer
import com.ywwynm.everythingdone.views.recording.fablesol.FableSolHomeTiltSession
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/** Debug 专用：真实麦克风会话一律取消，检查生产手势回调、逐帧退场和传感器输入。 */
class SpeechHomeCancellationProbe : Instrumentation() {
    private var compatibility = false
    private lateinit var activity: ThingsActivity
    private lateinit var ui: HomeSpeechInput
    private lateinit var fab: View
    private val cases = JSONArray()
    private val report = JSONObject()
    private var downTime = 0L
    @Volatile private var resumedHome: ThingsActivity? = null

    override fun onCreate(arguments: Bundle?) {
        compatibility = arguments?.getString("compatibility") == "true"
        super.onCreate(arguments); start()
    }
    override fun callActivityOnResume(activity: android.app.Activity) {
        super.callActivityOnResume(activity)
        if (activity is ThingsActivity) resumedHome = activity
    }
    private fun <T> main(action: () -> T): T {
        var value: Result<T>? = null
        runOnMainSync { value = runCatching(action) }
        return value!!.getOrThrow()
    }
    @Suppress("UNCHECKED_CAST") private fun <T> field(owner: Any, name: String): T = try {
        owner.javaClass.getDeclaredField(name).apply { isAccessible = true }.get(owner) as T
    } catch (_: NoSuchFieldException) {
        (owner.javaClass.getDeclaredField(name + "$" + "delegate").apply { isAccessible = true }
            .get(owner) as Lazy<*>).value as T
    }
    private fun call(name: String) = ui.javaClass.getDeclaredMethod(name).apply { isAccessible = true }.invoke(ui)
    private fun await(label: String, timeout: Long = 8000, condition: () -> Boolean) {
        val until = SystemClock.uptimeMillis() + timeout
        while (SystemClock.uptimeMillis() < until) {
            if (main(condition)) return
            SystemClock.sleep(15)
        }
        error("等待超时：$label")
    }
    private fun send(action: Int, cancel: Boolean = false) {
        val y = fab.height / 2f - if (cancel) 144 * activity.resources.displayMetrics.density else 0f
        MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action, fab.width / 2f, y, 0).let {
            fab.dispatchTouchEvent(it); it.recycle()
        }
    }
    private fun begin() {
        await("识别器空闲") { SpeechInput.state.value?.phase == SpeechInput.Phase.IDLE }
        main { beginOnMain() }
    }
    private fun beginOnMain() {
        downTime = SystemClock.uptimeMillis()
        send(MotionEvent.ACTION_DOWN)
        check(fab.performLongClick())
        // 直接调用 performLongClick 不会移除 View 的长按定时器；模拟已完成的真实长按识别。
        fab.cancelLongPress()
        check(SpeechInput.state.value?.phase == SpeechInput.Phase.LISTENING)
    }
    private fun entered() = await("水体完成入场") {
        field<View?>(ui, "waterStage")?.let { it.height > 0 && it.translationY == 0f } == true
    }
    private fun cancel() = main { send(MotionEvent.ACTION_MOVE, true); send(MotionEvent.ACTION_UP, true) }
    private fun checkCase(name: String, action: (JSONObject) -> Unit) {
        val row = JSONObject().put("name", name); cases.put(row)
        try { action(row); row.put("passed", true) }
        catch (error: Throwable) { row.put("error", error.stackTraceToString()) }
        finally {
            main { SpeechInput.finish(cancelled = true); send(MotionEvent.ACTION_CANCEL); call("hide") }
            await("取消会话完成") { SpeechInput.state.value?.phase == SpeechInput.Phase.IDLE }
            SystemClock.sleep(500)
            main { if (field<Boolean>(ui, "visible")) call("releaseVisuals") }
        }
    }
    override fun onStart() {
        val oldTilt = FableSolTuning.liveTiltEnabled(targetContext)
        val oldHdr = FableSolTuning.hdrStrength(targetContext)
        try {
            FableSolTuning.setHdrStrength(targetContext, FableSolHdrPolicy.DEFAULT_STRENGTH)
            main { WaveVisualizerFableSolHost.homeCompatibilityForDiagnostics = compatibility }
            activity = startActivitySync(Intent(targetContext, ThingsActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as ThingsActivity
            await("首页就绪", 45000) {
                resumedHome?.let { activity = it }
                activity.hasWindowFocus() && SpeechInput.state.value?.ready == true
            }
            main { ui = field(activity, "homeSpeech"); fab = field(ui, "fab"); call("releaseVisuals") }
            for (i in 1..2) checkCase("swipe-cancel-$i") { row ->
                begin(); entered(); SystemClock.sleep(150)
                recordCancellation(row) { send(MotionEvent.ACTION_MOVE, true); send(MotionEvent.ACTION_UP, true) }
            }
            checkCase("cancel-during-entry") { row ->
                begin()
                await("水体正在入场") {
                    field<View?>(ui, "waterStage")?.let { it.height > 0 && it.translationY / it.height in .2f.. .9f } == true
                }
                recordCancellation(row) { send(MotionEvent.ACTION_MOVE, true); send(MotionEvent.ACTION_UP, true) }
            }
            checkCase("cancel-before-first-frame") { row ->
                main {
                    call("releaseVisuals"); beginOnMain()
                    send(MotionEvent.ACTION_MOVE, true); send(MotionEvent.ACTION_UP, true)
                }
                SystemClock.sleep(1200)
                main {
                    check(!field<Boolean>(ui, "visible"))
                    check(field<Any?>(ui, "entrance") == null && field<Any?>(ui, "exit") == null)
                    check(field<Any?>(ui, "compatibilityWindow") == null)
                }
                row.put("lateEntrySuppressed", true)
            }
            checkCase("back-cancel-and-rapid-reentry") { row ->
                begin(); entered()
                recordCancellation(row) {
                    activity.onBackPressedDispatcher.onBackPressed()
                    check(field<Boolean>(ui, "exiting"))
                    fab.performLongClick()
                    check(field<Boolean>(ui, "exiting"))
                }
                begin(); entered(); cancel()
            }
            checkCase("pause-during-exit") { row ->
                begin(); entered(); cancel()
                main { ui.onPause() }
                SystemClock.sleep(500)
                main {
                    check(field<Any?>(ui, "wave") == null && field<Any?>(ui, "exit") == null)
                    check(field<Any?>(field<Any>(ui, "tilt"), "registration") == null)
                    check(field<Any?>(ui, "compatibilityWindow") == null)
                    ui.onResume()
                }
                row.put("released", true)
            }
            for (enabled in listOf(true, false)) checkCase("tilt-$enabled") { row ->
                FableSolTuning.setLiveTiltEnabled(targetContext, enabled)
                val orientation = main { activity.requestedOrientation }
                begin(); entered()
                verifyGravity(row, enabled)
                cancel(); SystemClock.sleep(600)
                main {
                    check(field<Any?>(field<Any>(ui, "tilt"), "registration") == null)
                    check(activity.requestedOrientation == orientation) { "退出后方向未恢复" }
                }
                row.put("sensorReleased", true).put("orientationRestored", true)
            }
            report.put("passed", (0 until cases.length()).all { cases.getJSONObject(it).optBoolean("passed") })
        } catch (error: Throwable) { report.put("error", error.stackTraceToString()) }
        finally {
            FableSolTuning.setLiveTiltEnabled(targetContext, oldTilt)
            FableSolTuning.setHdrStrength(targetContext, oldHdr)
            if (::ui.isInitialized) main {
                SpeechInput.finish(cancelled = true); send(MotionEvent.ACTION_CANCEL); call("releaseVisuals")
                WaveVisualizerFableSolHost.homeCompatibilityForDiagnostics = false
            }
            report.put("compatibility", compatibility).put("cases", cases)
            val file = File(targetContext.getExternalFilesDir(null), "speech-home-cancellation/report.json")
            file.parentFile!!.mkdirs(); file.writeText(report.toString(2))
            finish(0, Bundle().apply { putString("report", file.absolutePath) })
        }
    }
    private fun recordCancellation(row: JSONObject, action: () -> Unit) {
        val frames = JSONArray()
        lateinit var stage: View
        lateinit var card: View
        lateinit var popup: PopupWindow
        val started = SystemClock.uptimeMillis()
        var running = true
        lateinit var frame: Choreographer.FrameCallback
        main {
            stage = field(ui, "waterStage"); card = field(ui, "card"); popup = field(ui, "previewWindow")
            fun record() {
                frames.put(JSONObject().put("ms", SystemClock.uptimeMillis() - started)
                    .put("waterY", stage.translationY / stage.height.coerceAtLeast(1))
                    .put("cardAlpha", card.alpha).put("cardY", card.translationY)
                    .put("cardVisible", card.isShown && popup.isShowing)
                    .put("attached", stage.isAttachedToWindow))
            }
            record(); action(); record()
            frame = Choreographer.FrameCallback { if (running) { record(); Choreographer.getInstance().postFrameCallback(frame) } }
            Choreographer.getInstance().postFrameCallback(frame)
        }
        try { SystemClock.sleep(1200) } finally {
            main { running = false; Choreographer.getInstance().removeFrameCallback(frame); row.put("frames", frames) }
        }
        val rows = (0 until frames.length()).map(frames::getJSONObject)
        check(rows[1].getBoolean("cardVisible") && rows[1].getDouble("waterY") < .99) { "取消同一调用内卡片／水体直接消失" }
        check(rows.count { it.getDouble("waterY") in .01.. .99 && it.getBoolean("attached") } >= 3) { "缺少水体退场中间帧" }
        check(rows.count { it.getDouble("cardAlpha") in .01.. .99 && it.getBoolean("cardVisible") } >= 3) { "缺少卡片退场中间帧" }
        check(!rows.last().getBoolean("cardVisible")) { "退场后仍有预览窗口" }
        main {
            check(field<View?>(ui, "overlay")?.isClickable != true)
            check(SpeechInput.completion.value?.thing == null)
            check(WindowInspector.getGlobalWindowViews().none {
                (it.layoutParams as? android.view.WindowManager.LayoutParams)?.title?.let { title ->
                    title.contains("HomeSpeechHdrWindow") || title.contains("FableSolMediaUnderlay")
                } == true
            }) { "取消后残留兼容窗口" }
        }
    }
    private fun verifyGravity(row: JSONObject, enabled: Boolean) {
        val manager = targetContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = manager.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            ?: error("设备无重力或加速度传感器")
        var latest: FloatArray? = null
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) { latest = event.values.copyOf() }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        main { check(manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)) }
        try {
            await("实际重力样本") { latest != null }; SystemClock.sleep(500)
            main {
                val input = latest!!
                val (x, y) = when (activity.windowManager.defaultDisplay.rotation) {
                    Surface.ROTATION_90 -> -input[1] to input[0]
                    Surface.ROTATION_180 -> -input[0] to -input[1]
                    Surface.ROTATION_270 -> input[1] to -input[0]
                    else -> input[0] to input[1]
                }
                val expected = if (enabled) floatArrayOf(-x, y, input[2]) else floatArrayOf(0f, 1f, 0f)
                val water: WaveVisualizerFableSolHost = field(ui, "wave")
                val actual = floatArrayOf(field(water, "gravityX"), field(water, "gravityY"), field(water, "gravityZ"))
                if (enabled) {
                    val registration: Any = field(field<Any>(ui, "tilt"), "registration")
                    val pose: FableSolHomeTiltSession = field(registration, "pose")
                    check(pose.inbox.drainLatest(0, actual) != 0) { "本轮真实重力通道没有样本" }
                }
                row.put("sensor", sensor.name).put("expected", JSONArray(expected.toList())).put("actual", JSONArray(actual.toList()))
                check(expected.indices.all { abs(expected[it] - actual[it]) < .8f }) { "首页重力未遵循实际传感器和实时倾斜设置" }
                val tilt: Any = field(ui, "tilt")
                check((field<Any?>(tilt, "registration") != null) == enabled) { "倾斜开关没有控制订阅" }
            }
            val rendered = CountDownLatch(1)
            main {
                val water: WaveVisualizerFableSolHost = field(ui, "wave")
                check(water.isGlActive()) { "首页已回退至 Canvas，不能计为 GL／HDR 姿态验证通过" }
                val backend: Any = field(water, "glView")
                val render: Any = field(backend, if (compatibility) "render" else "renderThread")
                val renderer: FableSolGlRenderer = field(render, "renderer")
                checkNotNull(field<Handler?>(render, "handler")) { "首页 GL 渲染线程已释放" }.post {
                    val sim: Any = field(renderer, "sim")
                    row.put("renderedTilt", field<Double>(sim, "thetaDeg"))
                    row.put("renderedPitch", field<Double>(sim, "pitchDeg"))
                    rendered.countDown()
                }
            }
            check(rendered.await(3, TimeUnit.SECONDS)) { "未取得实际渲染姿态" }
            val gravity = row.getJSONArray("actual")
            val expectedPitch = Math.toDegrees(kotlin.math.atan2(gravity.getDouble(2), kotlin.math.hypot(gravity.getDouble(0), gravity.getDouble(1))))
            check(abs(row.getDouble("renderedPitch") - expectedPitch) < 2) { "渲染器未消费重力俯仰" }
            val expectedTilt = Math.toDegrees(kotlin.math.atan2(gravity.getDouble(0), gravity.getDouble(1)))
            val tiltError = ((row.getDouble("renderedTilt") - expectedTilt + 540) % 360) - 180
            check(abs(tiltError) < 8) { "渲染器未消费左右倾斜" }
        } finally { main { manager.unregisterListener(listener) } }
    }
}
