package com.ywwynm.everythingdone.speechprototype

import android.graphics.Rect
import android.os.SystemClock
import com.ywwynm.everythingdone.views.recording.fablesol.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.*

/** 仅 Debug：在真实 GL 提交帧上测量投影后的浪峰，不能用静息水位或布局常量代替。 */
internal class SpeechWavePeakProbe(
    water: WaveVisualizerFableSolHost,
    private val card: Rect,
    private val waterBounds: Rect,
    private val density: Float,
    private val output: File
) {
    private val renderer = field(field(field(water, "glView")!!, "renderThread")!!, "renderer") as FableSolGlRenderer
    private val finished = CountDownLatch(1)
    @Volatile private var snapshotReady = false
    @Volatile private var snapshotTaken = false
    private var failure: Throwable? = null
    private val rows = StringBuilder("t,state,levelDp,grandActive,grandAmplitudeDp,peakScreenYDp,clearanceDp\n")
    private val states = linkedSetOf<String>()
    private var minimumGap = Double.POSITIVE_INFINITY
    private var worst = JSONObject()
    private var snapshot = JSONObject()
    private var frames = 0
    private var start = Double.NaN
    private var maximumLevel = 0.0
    private var grandFrames = 0
    private var topClippedFrames = 0
    private var triggerCount = 0
    private var dropSent = false
    private var onsetSlot = -1
    private var xs = FloatArray(0)
    private var ys = FloatArray(0)

    fun run(takeScreenshot: () -> Unit): JSONObject {
        renderer.clearPendingAudio()
        // 只修改当前覆盖层实例，不写用户设置；1.5 是巨浪支持的最高表现增益。
        renderer.setTuningValue("expression_gain", 1.5)
        renderer.presentationObserver = { r ->
            try { observe(r) } catch (error: Throwable) { failure = error; finished.countDown() }
        }
        try {
            val deadline = SystemClock.uptimeMillis() + 90000
            while (!finished.await(40, TimeUnit.MILLISECONDS)) {
                if (snapshotReady && !snapshotTaken) {
                    // 暂停的是刚测量到的大浪中央帧，截屏后立即恢复，让整道波浪继续走完。
                    SystemClock.sleep(80)
                    takeScreenshot()
                    snapshotTaken = true
                    renderer.setSimulationPaused(false)
                }
                check(SystemClock.uptimeMillis() < deadline) { "高浪峰探针超时" }
            }
            failure?.let { throw it }
            check(frames > 300 && maximumLevel > 128.0 && grandFrames > 20 && "CLIMAX" in states) {
                "强输入未达到验收状态：frames=$frames level=$maximumLevel grand=$grandFrames states=$states"
            }
            check(topClippedFrames == 0) { "最高浪峰被绘制区域顶边裁切：$topClippedFrames 帧" }
            return JSONObject().put("frames", frames).put("states", JSONArray(states.toList()))
                .put("maximumLevelDp", maximumLevel).put("grandWaveFrames", grandFrames)
                .put("grandWaveTriggerCount", triggerCount).put("expressionGain", 1.5)
                .put("topClippedFrames", topClippedFrames)
                .put("waterContentOffsetDp", (field(renderer, "contentOffsetYPx") as Float) / density)
                .put("minimumClearanceDp", minimumGap).put("worstFrame", worst)
                .put("snapshotFrame", snapshot).put("snapshotTaken", snapshotTaken)
                .put("measurement", "actual projected mesh triangles clipped to card horizontal bounds; positive gap means separation")
        } finally {
            renderer.presentationObserver = null
            renderer.setSimulationPaused(false)
            File(output, "wave-peak-frames.csv").writeText(rows.toString())
        }
    }

    private fun observe(r: FableSolGlRenderer) {
        if (finished.count == 0L || snapshotReady && !snapshotTaken) return
        val sim = field(r, "sim") as FableSolSimulation
        if (start.isNaN()) start = sim.t
        val elapsed = sim.t - start
        if (elapsed >= 24.0) { finished.countDown(); return }
        val width = field(r, "width") as Int
        val height = field(r, "height") as Int
        val vertices = field(r, "vertexData") as FloatArray
        val count = (field(r, "vertexFloatCount") as Int) / FableSolGlMeshLayout.COMPONENTS_PER_VERTEX
        val columns = field(r, "columns") as Int
        if (count > 0) {
            if (xs.size < count) { xs = FloatArray(count); ys = FloatArray(count) }
            val rotation = -(field(r, "rotationRad") as Float).toDouble()
            val c = cos(rotation).toFloat(); val s = sin(rotation).toFloat()
            for (i in 0 until count) {
                val x = vertices[i * 9]; val y = vertices[i * 9 + 1]
                // 与 water.vert 一致；waterBounds 已包含首页平板的水平缩放。
                xs[i] = waterBounds.left + (c * x - s * y + width / 2f) * waterBounds.width() / width
                ys[i] = waterBounds.top + s * x + c * y + height / 2f
            }
            var peak = Double.POSITIVE_INFINITY
            val left = max(card.left, waterBounds.left).toFloat()
            val right = min(card.right, waterBounds.right).toFloat()
            for (i in 0 until count) if (xs[i] in left..right) peak = min(peak, ys[i].toDouble())
            fun edge(a: Int, b: Int) {
                val ax = xs[a]; val bx = xs[b]
                if (ax == bx) return
                if ((ax < left && bx > left) || (bx < left && ax > left)) {
                    peak = min(peak, (ys[a] + (ys[b] - ys[a]) * (left - ax) / (bx - ax)).toDouble())
                }
                if ((ax < right && bx > right) || (bx < right && ax > right)) {
                    peak = min(peak, (ys[a] + (ys[b] - ys[a]) * (right - ax) / (bx - ax)).toDouble())
                }
            }
            // 水面三角形的全部边：极小 y 必在内含顶点或裁剪边交点上。
            for (i in 0 until count) {
                if (i % columns + 1 < columns) edge(i, i + 1)
                if (i + columns < count) {
                    edge(i, i + columns)
                    if (i % columns + 1 < columns) edge(i, i + columns + 1)
                }
            }
            if (peak < waterBounds.top) topClippedFrames++
            peak = max(peak, waterBounds.top.toDouble())
            val gap = (peak - card.bottom) / density
            frames++
            states += sim.visualState
            maximumLevel = max(maximumLevel, sim.visualLevelDp)
            if (sim.grandWave.active) grandFrames++
            triggerCount = sim.grandWave.triggerCount
            rows.append("$elapsed,${sim.visualState},${sim.visualLevelDp},${sim.grandWave.active},${sim.grandWave.amplitudeDp},${peak / density},$gap\n")
            fun frame() = JSONObject().put("simulationSeconds", elapsed).put("state", sim.visualState)
                .put("peakScreenYDp", peak / density).put("cardBottomScreenDp", card.bottom / density)
                .put("clearanceDp", gap).put("levelDp", sim.visualLevelDp)
                .put("grandAmplitudeDp", sim.grandWave.amplitudeDp)
                .put("grandCenterDp", sim.grandWave.centerUDp)
            if (gap < minimumGap) { minimumGap = gap; worst = frame() }
            if (!snapshotReady && sim.grandWave.active && abs(sim.grandWave.centerUDp) < 8.0) {
                snapshot = frame(); snapshotReady = true; r.setSimulationPaused(true)
                return
            }
        }
        val t = 100.0 + elapsed
        val events = mutableListOf<FableSolEvent>()
        if (elapsed >= 6.0 && !dropSent) { events += FableSolEvent.Drop(t, 1.0); dropSent = true }
        val slot = (elapsed * 2).toInt()
        if (slot != onsetSlot) {
            onsetSlot = slot
            events += FableSolEvent.Onset(t, 1.0, .52, 1.0, 1.0, 1.0, .20, .50, .45, 1.0, 1.0)
            events += FableSolEvent.Prominence(t, 1.0, .5)
        }
        r.onAudioFrames(listOf(strongFrame(t, if (dropSent) 1.0 else 0.0)), events)
    }

    private fun strongFrame(t: Double, climax: Double) = FableSolFeatureFrame(
        t = t, loudness01 = 1.0, bandLow = .90, bandMid = 1.0, bandHigh = .86,
        relLow = .34, relMid = .36, relHigh = .30, centroid01 = .52, spectralTilt01 = .50,
        flatness01 = .20, percussive01 = .74, punch01 = .82, stereoWidth01 = .45, pan01 = .50,
        onsetEnv = 0.0, flow01 = 1.0, activity01 = 1.0, loudDb = -12.0, floorDb = -60.0,
        isSilent = false, tempoBpm = 126.0, beatPhase01 = 0.0, beatConf01 = .80,
        arousal01 = 1.0, waterDrive01 = 1.0, speed01 = 1.0, kineticDrive01 = 1.0,
        percussiveMotion01 = .78, vocalMotion01 = .12, harmonicMotion01 = .80,
        grooveMotion01 = 1.0, intensityDrive01 = 1.0, musicArousal01 = 1.0, punchLu01 = 1.0,
        energy01 = 1.0, gradeDrive01 = 1.0, climaxScore01 = climax, gradeAbsolute01 = 1.0
    )

    private fun field(owner: Any, name: String): Any? = try {
        owner.javaClass.getDeclaredField(name).apply { isAccessible = true }.get(owner)
    } catch (_: NoSuchFieldException) {
        (owner.javaClass.getDeclaredField(name + "\$delegate").apply { isAccessible = true }.get(owner) as Lazy<*>).value
    }
}
