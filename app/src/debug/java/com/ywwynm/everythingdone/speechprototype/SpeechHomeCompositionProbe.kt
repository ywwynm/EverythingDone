package com.ywwynm.everythingdone.speechprototype

import android.app.Instrumentation
import android.app.UiAutomation
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.os.SystemClock
import android.opengl.GLES30
import android.view.View
import android.view.ViewGroup
import android.view.inspector.WindowInspector
import android.widget.FrameLayout
import androidx.cardview.widget.CardView
import com.ywwynm.everythingdone.views.recording.fablesol.FableSolTuning
import com.ywwynm.everythingdone.views.recording.fablesol.FableSolGlRenderer
import com.ywwynm.everythingdone.views.recording.fablesol.WaveVisualizerFableSolHost
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.max

/** 仅 Debug：真实首页上切换底色，比较稳定水体／透明天空的屏幕像素，保留原生卡片窗口。 */
internal class SpeechHomeCompositionProbe(
    private val instrumentation: Instrumentation,
    private val automation: UiAutomation,
    private val water: WaveVisualizerFableSolHost,
    private val output: File,
    private val expectCompatibility: Boolean
) {
    private fun <T> main(action: () -> T): T {
        var result: Result<T>? = null
        instrumentation.runOnMainSync { result = runCatching(action) }
        return result!!.getOrThrow()
    }

    fun run(): JSONObject {
        val backend = main { field(water, "glView")!! }
        check(backend.javaClass.simpleName == if (expectCompatibility) "WaveVisualizerFableSolDirect" else "WaveVisualizerFableSolGl")
        val originalStrength = main { FableSolTuning.hdrStrength(water.context) }
        if (expectCompatibility) main {
            check(field(backend, "strength") == originalStrength) { "首页没有保留 HDR 偏好" }
            val window = water.rootView.layoutParams as android.view.WindowManager.LayoutParams
            check(window.dimAmount == .6f && window.flags and android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND != 0)
            check(window.flags and android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE != 0)
            check(window.flags and android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE != 0)
            check(field(backend, "windowUnderlay") != null) { "首页未使用媒体子窗口" }
        }
        val holder = main { if (expectCompatibility) (water.context as android.app.Activity).findViewById<FrameLayout>(android.R.id.content)
            else water.parent as FrameLayout }
        val backdrop = main { TestBackdrop(water).also { holder.addView(it, if (expectCompatibility) holder.childCount else 0,
            FrameLayout.LayoutParams(-1, -1)) } }
        val cases = JSONArray()
        try {
            for ((name, strength) in listOf("SDR" to 1f, "HDR" to 3f)) {
                main { water.setSimulationPaused(true); water.setFrozen(false); water.setHdrStrength(strength) }
                if (expectCompatibility) {
                    val expected = if (strength > 1f) "PQ" else "SDR"
                    val until = SystemClock.uptimeMillis() + 7000
                    while (!main { directOutput(backend) == expected && field(field(backend, "transition")!!, "preparing") == null }) {
                        check(SystemClock.uptimeMillis() < until) { "直接图层未完成切换：$expected" }
                        SystemClock.sleep(30)
                    }
                }
                // 内容高光渐变完成后冻结；两张截图使用同一份最终水体缓冲。
                SystemClock.sleep(500)
                val bufferAlpha = if (expectCompatibility) readBufferAlpha(backend) else null
                main { water.setFrozen(true) }
                val black = capture(backdrop, false, "$name-pattern")
                val white = capture(backdrop, true, "$name-inverted")
                try {
                    val bounds = main { bounds(water, scaled = true) }
                    val excluded = main { WindowInspector.getGlobalWindowViews().filter { it !== water.rootView && it !== backdrop.rootView }
                        .flatMap { views(it).filter { v -> v is CardView || v is android.widget.TextView }.toList() }
                        .filter(View::isShown).map { bounds(it) } }
                    val backdropBounds = main { bounds(backdrop) }
                    fun difference(from: Float, to: Float): JSONObject {
                        var count = 0; var total = 0L
                        val sums = arrayOf(DoubleArray(3), DoubleArray(3))
                        val counts = IntArray(2)
                        for (y in max(0, bounds.top + (bounds.height() * from).toInt()) until
                            minOf(black.height, bounds.top + (bounds.height() * to).toInt()) step 4) {
                            for (x in max(0, bounds.left + 16) until minOf(black.width, bounds.right - 16) step 4) {
                                if (excluded.any { it.contains(x, y) }) continue
                                val a = black.getPixel(x, y); val b = white.getPixel(x, y)
                                val delta = intArrayOf(Color.red(b) - Color.red(a), Color.green(b) - Color.green(a),
                                    Color.blue(b) - Color.blue(a))
                                val group = ((x - backdropBounds.left) * 12 / backdropBounds.width()) % 2
                                delta.forEachIndexed { channel, value -> sums[group][channel] += value; total += abs(value) }
                                counts[group]++
                                count++
                            }
                        }
                        check(counts.all { it > 100 }) { "有效像素不足：${counts.toList()}" }
                        // 两组条带的底色变化方向相反，整体亮度漂移在作差后消除；穿透信号保留。
                        val response = (0..2).sumOf { abs(sums[0][it] / counts[0] - sums[1][it] / counts[1]) } / 6
                        return JSONObject().put("samples", count).put("meanAbsoluteRgbDifference", total.toDouble() / (count * 3))
                            .put("backgroundCorrelatedRgbDifference", response)
                    }
                    val sky = difference(.03f, .15f)
                    val body = difference(.80f, .95f)
                    val row = JSONObject().put("requested", name).put("sky", sky).put("water", body)
                        .put("bufferAlpha", bufferAlpha).put("waterScreenBounds", bounds.toShortString())
                    main {
                        val actual = if (expectCompatibility) directOutput(backend) else field(backend, "attachedOutput").toString()
                        row.put("actualOutput", actual).put("effectiveStrength", field(backend, if (expectCompatibility) "strength" else "hdrStrength"))
                        if (expectCompatibility) {
                            check(actual == if (strength > 1f) "PQ" else "SDR") { "首页未遵循用户 HDR 设置：$row" }
                            row.put("systemDim", (water.rootView.layoutParams as android.view.WindowManager.LayoutParams).dimAmount)
                        }
                    }
                    cases.put(row)
                    check(sky.getDouble("backgroundCorrelatedRgbDifference") > 40) { "透明天空未透出测试底色：$row" }
                    check(body.getDouble("backgroundCorrelatedRgbDifference") < 8) { "底色穿透水体：$row" }
                } finally { black.recycle(); white.recycle() }
            }
        } finally {
            main {
                holder.removeView(backdrop)
                water.setHdrStrength(originalStrength); water.setSimulationPaused(false); water.setFrozen(false)
                check(FableSolTuning.hdrStrength(water.context) == originalStrength) { "兼容输出改写了用户偏好" }
            }
            File(output, "composition.json").writeText(cases.toString(2))
        }
        return JSONObject().put("backend", backend.javaClass.simpleName).put("cases", cases)
    }

    private fun readBufferAlpha(backend: Any): JSONObject {
        val renderer = main { field(field(backend, if (expectCompatibility) "render" else "renderThread")!!, "renderer") as FableSolGlRenderer }
        val done = CountDownLatch(1)
        val once = AtomicBoolean(false)
        var result = JSONObject()
        var failure: Throwable? = null
        renderer.presentationObserver = { source ->
            if (once.compareAndSet(false, true)) try {
                val width = field(source, "width") as Int
                val height = field(source, "height") as Int
                val previous = IntArray(1)
                GLES30.glGetIntegerv(GLES30.GL_READ_FRAMEBUFFER_BINDING, previous, 0)
                GLES30.glBindFramebuffer(GLES30.GL_READ_FRAMEBUFFER, 0)
                try {
                    fun alpha(y: Int): Int {
                        val pixel = ByteBuffer.allocateDirect(4)
                        GLES30.glReadPixels(width / 2, y, 1, 1, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, pixel)
                        check(GLES30.glGetError() == GLES30.GL_NO_ERROR)
                        return pixel.get(3).toInt() and 255
                    }
                    val waterAlpha = alpha(height / 10)
                    val skyAlpha = alpha(height * 9 / 10)
                    result = JSONObject().put("water", waterAlpha).put("sky", skyAlpha)
                    check(waterAlpha == 255 && skyAlpha == 0) { "真实输出缓冲 alpha 异常：$result" }
                } finally { GLES30.glBindFramebuffer(GLES30.GL_READ_FRAMEBUFFER, previous[0]) }
            } catch (error: Throwable) { failure = error }
            finally { done.countDown() }
        }
        try {
            check(done.await(3, TimeUnit.SECONDS)) { "未取得真实 GPU 提交帧" }
            failure?.let { throw it }
            return result
        } finally { renderer.presentationObserver = null }
    }

    private class TestBackdrop(water: View) : View(water.context) {
        var inverted = false
        private val paint = Paint()
        override fun onDraw(canvas: Canvas) {
            // 两幅画面始终一半黑、一半白，避免整屏亮度改变触发 HDR 截图的色调映射。
            val stripeWidth = width / 12f
            repeat(12) { index ->
                paint.color = if ((index % 2 == 0) != inverted) Color.BLACK else Color.WHITE
                canvas.drawRect(index * stripeWidth, 0f, (index + 1) * stripeWidth, height.toFloat(), paint)
            }
        }
    }

    private fun capture(backdrop: TestBackdrop, inverted: Boolean, name: String): Bitmap {
        val committed = CountDownLatch(1)
        main {
            backdrop.viewTreeObserver.registerFrameCommitCallback { committed.countDown() }
            backdrop.inverted = inverted; backdrop.invalidate()
        }
        check(committed.await(2, TimeUnit.SECONDS)) { "测试底色未提交" }
        SystemClock.sleep(120)
        return (automation.takeScreenshot() ?: error("无法截屏")).also { bitmap ->
            File(output, "composition-$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    companion object {
        private fun field(owner: Any, name: String): Any? = owner.javaClass.getDeclaredField(name)
            .apply { isAccessible = true }.get(owner)
        private fun directOutput(backend: Any): String? = field(backend, "shown")?.let { layer ->
            if (field(layer, "frameReady") != true) null else field(field(field(layer, "ticket")!!, "spec")!!, "output").toString()
        }
        private fun bounds(view: View, scaled: Boolean = false): Rect {
            val at = IntArray(2).also(view::getLocationOnScreen)
            return Rect(at[0], at[1], at[0] + (view.width * if (scaled) view.scaleX else 1f).toInt(),
                at[1] + (view.height * if (scaled) view.scaleY else 1f).toInt())
        }
        private fun views(view: View): Sequence<View> = sequence {
            yield(view)
            if (view is ViewGroup) for (index in 0 until view.childCount) yieldAll(views(view.getChildAt(index)))
        }
    }
}
