package com.ywwynm.everythingdone.views.recording.fablesol

import android.opengl.EGL14
import com.ywwynm.everythingdone.views.particledismiss.ParticleFrameTimestamps
import org.json.JSONArray
import org.json.JSONObject
import java.util.ArrayDeque

/** 仅 Debug：使用项目已有 EGL 时间戳绑定，直接核对水体缓冲的显示与 GPU 完成时刻。 */
internal class FableSolPresentedFrameProbe {
    private var initialized = false
    private var enabled = false
    private val pending = ArrayDeque<LongArray>()
    private val completed = ArrayList<LongArray>()
    private var invalid = 0
    private var failed = 0
    private var sequence = 0L
    private val missingCodes = HashMap<String, Int>()

    /** 在 GL 所有者线程、下一次 swap 前调用，不等待 GPU，不读回像素。 */
    @Synchronized fun beforeSwap() {
        val display = EGL14.eglGetCurrentDisplay()
        val surface = EGL14.eglGetCurrentSurface(EGL14.EGL_DRAW)
        if (!initialized) {
            initialized = true
            enabled = ParticleFrameTimestamps.enable(display, surface)
        }
        if (!enabled) return
        sequence++
        val iterator = pending.iterator()
        while (iterator.hasNext()) {
            val first = iterator.next()
            if (sequence - first[2] < 1) continue
            val present = ParticleFrameTimestamps.presentTime(display, surface, first[0])
            // 个别帧永久 pending 不能挡住后面的帧，否则驱动的有限历史会被挤掉。
            if (present == ParticleFrameTimestamps.PENDING && sequence - first[2] < 32) continue
            val error = if (present == ParticleFrameTimestamps.FAILED) EGL14.eglGetError() else 0
            iterator.remove()
            val ready = ParticleFrameTimestamps.renderingCompleteTime(display, surface, first[0])
            if (present > 0) completed.add(longArrayOf(first[0], first[1], ready, present))
            else {
                if (present == ParticleFrameTimestamps.INVALID) invalid++ else failed++
                val code = "$present/0x${error.toString(16)}"
                missingCodes[code] = (missingCodes[code] ?: 0) + 1
            }
        }
        val next = ParticleFrameTimestamps.nextFrameId(display, surface)
        if (next >= 0) pending.addLast(longArrayOf(next, System.nanoTime(), sequence))
    }

    @Synchronized fun report(startNs: Long, endNs: Long): JSONObject {
        val rows = completed.filter { it[3] in startNs until endNs }
        val presents = rows.map { it[3] }.distinct().sorted()
        val result = JSONObject().put("enabled", enabled).put("invalid", invalid)
            .put("failed", failed).put("pending", pending.size)
            .put("missingCodes", JSONObject(missingCodes.toMap()))
            .put("columns", JSONArray(listOf("frameId", "submitNs", "gpuReadyNs", "presentNs")))
            .put("frames", JSONArray(rows.map { JSONArray(it.toList()) }))
        if (presents.size >= 2) {
            val intervals = presents.zipWithNext { a, b -> (b - a) / 1e6 }.sorted()
            val gpuLag = rows.filter { it[2] > 0 }.map { (it[2] - it[1]) / 1e6 }.sorted()
            result.put("presentFps", (presents.size - 1) * 1e9 / (presents.last() - presents.first()))
                .put("intervalP95Ms", intervals[(.95 * (intervals.size - 1)).toInt()])
                .put("presentedFrames", presents.size)
            if (gpuLag.isNotEmpty()) result.put("gpuAfterSubmitP50Ms", gpuLag[gpuLag.size / 2])
                .put("gpuAfterSubmitP95Ms", gpuLag[(.95 * (gpuLag.size - 1)).toInt()])
        }
        return result
    }
}
