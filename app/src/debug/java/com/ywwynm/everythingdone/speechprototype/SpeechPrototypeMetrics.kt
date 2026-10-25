package com.ywwynm.everythingdone.speechprototype

import android.os.Build
import android.os.Debug
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max

/** 指标只在内存累计；导出由用户显式触发。帧间隔使用定长直方图，长测不增长内存。 */
internal class SpeechPrototypeMetrics(val mode: String, val threads: Int, val hdr: Boolean,
                                    val variant: SpeechPrototypeVariant) {
    val requestStartNs = System.nanoTime()
    @Volatile var recognizerReused = false
    @Volatile var recognizerInstance = 0
    @Volatile var recognizerCreations = 0
    @Volatile var recognizerReleases = 0
    @Volatile var preloadMs = 0.0
    @Volatile var preloadVerificationMs = 0.0
    @Volatile var loadMs = 0.0
    @Volatile var verificationMs = 0.0
    @Volatile var audioStartNs = 0L
    @Volatile var audioEndNs = 0L
    @Volatile var firstTextMs: Double? = null
    @Volatile var firstPcmMs: Double? = null
    @Volatile var firstResultProducedMs: Double? = null
    @Volatile var firstGlFrameMs: Double? = null
    @Volatile var finalizationMs: Double? = null
    @Volatile var inputRate = 0
    @Volatile var audioSamples = 0L
    @Volatile var processingNs = 0L
    @Volatile var queueMaxMs = 0.0
    @Volatile var queueMaxPackets = 0
    @Volatile var overflows = 0
    @Volatile var resultChanges = 0
    @Volatile var finalizedSegments = 0
    @Volatile var source = "microphone"
    @Volatile var replayMaxLateMs = 0.0
    @Volatile var glFallback = false
    @Volatile var transcript = ""
    @Volatile var status = "准备中"
    private var lastDisplayed = ""
    private var lastUiNs = 0L
    private val uiIntervals = Histogram()
    private val glIntervals = Histogram()
    private val glWork = Histogram()
    private val replayAnalysis = Histogram()
    private val replayDispatch = Histogram()
    private var replayAnalysisTotalMs = 0.0
    private var replayAnalysisCpuMs = 0.0
    private var replayDispatchTotalMs = 0.0
    private val replaySlowStages = JSONArray()
    private val events = JSONArray()
    private val resources = JSONArray()
    private var peakPssKb = 0
    private var peakNativeBytes = 0L
    private var lastResourcesSecond = -1L
    private var cpuStartMs = 0L
    private var cpuEndMs = 0L
    private var startWallMs = 0L
    private var endWallMs = 0L

    fun start() {
        audioStartNs = System.nanoTime()
        startWallMs = SystemClock.elapsedRealtime()
        cpuStartMs = Process.getElapsedCpuTime()
        status = "运行中"
    }

    fun finish(value: String) {
        status = value
        endWallMs = SystemClock.elapsedRealtime()
        cpuEndMs = Process.getElapsedCpuTime()
    }

    fun displayed(text: String, final: Boolean) {
        transcript = text
        if (text == lastDisplayed && !final) return
        val elapsed = if (audioStartNs == 0L) 0.0 else (System.nanoTime() - audioStartNs) / 1e6
        if (text.isNotBlank() && firstTextMs == null) firstTextMs = elapsed
        lastDisplayed = text
        resultChanges++
        // 记录时间和字数，不在事件序列中重复保存全文；最多保留 8192 次更新。
        if (events.length() < 8192) events.put(JSONObject().put("atMs", elapsed).put("characters", text.length).put("final", final))
    }

    fun receivedPcm() {
        if (firstPcmMs == null) firstPcmMs = (System.nanoTime() - audioStartNs) / 1e6
    }

    fun replayStage(analysis: Boolean, startedNs: Long, cpuStartedNs: Long, audioOffsetMs: Double) {
        val wallMs = (System.nanoTime() - startedNs) / 1e6
        val cpuMs = (Debug.threadCpuTimeNanos() - cpuStartedNs) / 1e6
        if (analysis) {
            replayAnalysis.add(wallMs)
            replayAnalysisTotalMs += wallMs
            replayAnalysisCpuMs += cpuMs
        } else {
            replayDispatch.add(wallMs)
            replayDispatchTotalMs += wallMs
        }
        if (wallMs >= 50 && replaySlowStages.length() < 64) replaySlowStages.put(JSONObject()
            .put("stage", if (analysis) "analysis" else "dispatch").put("audioOffsetMs", audioOffsetMs)
            .put("wallMs", wallMs).put("threadCpuMs", cpuMs))
    }

    fun producedText(text: String) {
        if (text.isNotBlank() && firstResultProducedMs == null) firstResultProducedMs = (System.nanoTime() - audioStartNs) / 1e6
    }

    fun uiFrame(frameNs: Long) {
        if (lastUiNs != 0L) uiIntervals.add((frameNs - lastUiNs) / 1e6)
        lastUiNs = frameNs
    }

    fun glFrame(intervalMs: Double, workMs: Double) {
        if (firstGlFrameMs == null) firstGlFrameMs = (System.nanoTime() - audioStartNs) / 1e6
        if (intervalMs > 0) glIntervals.add(intervalMs)
        glWork.add(workMs)
    }

    @Synchronized fun sampleResources(power: PowerManager) {
        val second = SystemClock.elapsedRealtime() / 1000
        if (second == lastResourcesSecond) return
        lastResourcesSecond = second
        val memory = Debug.MemoryInfo().also(Debug::getMemoryInfo)
        peakPssKb = max(peakPssKb, memory.totalPss)
        peakNativeBytes = max(peakNativeBytes, Debug.getNativeHeapAllocatedSize())
        if (resources.length() < 1200) resources.put(JSONObject()
            .put("elapsedMs", if (startWallMs == 0L) 0 else SystemClock.elapsedRealtime() - startWallMs)
            .put("pssKb", memory.totalPss)
            .put("nativeHeapBytes", Debug.getNativeHeapAllocatedSize())
            .put("thermalStatus", if (Build.VERSION.SDK_INT >= 29) power.currentThermalStatus else -1))
    }

    fun summary(): String {
        val seconds = if (inputRate == 0) 0.0 else audioSamples.toDouble() / inputRate
        val rtf = if (seconds == 0.0) 0.0 else processingNs / 1e9 / seconds
        return String.format(Locale.ROOT,
            "音频 %.1f s · %d Hz\n本次加载 %.0f ms · 首字 %s ms · 收尾 %s ms\n处理 RTF %.3f · 最大排队 %.0f ms · 溢出 %d\nGL 帧间隔 p95 %.1f ms · UI p95 %.1f ms\n进程峰值 PSS %.1f MiB · %s",
            seconds, inputRate, loadMs, firstTextMs?.let { "%.0f".format(Locale.ROOT, it) } ?: "—",
            finalizationMs?.let { "%.0f".format(Locale.ROOT, it) } ?: "—", rtf, queueMaxMs, overflows,
            glIntervals.percentile(0.95), uiIntervals.percentile(0.95), peakPssKb / 1024.0, status)
    }

    @Synchronized fun report(): JSONObject {
        val audioSeconds = if (inputRate == 0) 0.0 else audioSamples.toDouble() / inputRate
        val wallMs = (if (endWallMs != 0L) endWallMs else SystemClock.elapsedRealtime()) - startWallMs
        val cpuMs = (if (endWallMs != 0L) cpuEndMs else Process.getElapsedCpuTime()) - cpuStartMs
        return JSONObject()
            .put("schema", 2).put("prototype", true).put("runtime", "sherpa-onnx 1.13.8 static ORT")
            .put("model", variant.modelId).put("chunkMs", variant.chunkMs).put("archiveSha256", variant.archiveSha)
            .put("device", JSONObject().put("manufacturer", Build.MANUFACTURER).put("model", Build.MODEL)
                .put("build", Build.DISPLAY).put("sdk", Build.VERSION.SDK_INT).put("abis", JSONArray(Build.SUPPORTED_ABIS.toList()))
                .put("process64Bit", Process.is64Bit()))
            .put("mode", mode).put("threads", threads).put("hdrRequested", hdr).put("glFallback", glFallback)
            .put("source", source).put("replayMaxLateMs", replayMaxLateMs)
            .put("replayAnalysisMs", replayAnalysis.json()).put("replayDispatchMs", replayDispatch.json())
            .put("replayAnalysisTotalMs", replayAnalysisTotalMs).put("replayAnalysisThreadCpuMs", replayAnalysisCpuMs)
            .put("replayDispatchTotalMs", replayDispatchTotalMs).put("replaySlowStages", replaySlowStages)
            .put("tailPaddingMs", 800).put("endpointTrailingSilenceSeconds", 1.2).put("maxSegmentSeconds", 20)
            .put("status", status).put("inputSampleRate", inputRate).put("audioSeconds", audioSeconds)
            .put("inputWallMs", if (audioStartNs > 0 && audioEndNs >= audioStartNs) (audioEndNs - audioStartNs) / 1e6 else JSONObject.NULL)
            .put("modelVerificationMs", verificationMs).put("modelLoadMs", loadMs)
            .put("recognizerReused", recognizerReused).put("recognizerInstance", recognizerInstance)
            .put("recognizerCreations", recognizerCreations).put("recognizerReleases", recognizerReleases)
            .put("residentModelLoadMs", preloadMs).put("residentModelVerificationMs", preloadVerificationMs)
            .put("startToCaptureMs", if (audioStartNs > 0) (audioStartNs - requestStartNs) / 1e6 else JSONObject.NULL)
            .put("startToFirstVisibleTextMs", firstTextMs?.let { it + (audioStartNs - requestStartNs) / 1e6 } ?: JSONObject.NULL)
            .put("firstVisibleTextFromCaptureStartMs", firstTextMs ?: JSONObject.NULL)
            .put("firstPcmFromCaptureStartMs", firstPcmMs ?: JSONObject.NULL)
            .put("firstResultProducedFromCaptureStartMs", firstResultProducedMs ?: JSONObject.NULL)
            .put("firstGlFrameFromCaptureStartMs", firstGlFrameMs ?: JSONObject.NULL)
            .put("firstTextFromFirstPcmMs", if (firstTextMs != null && firstPcmMs != null) firstTextMs!! - firstPcmMs!! else JSONObject.NULL)
            .put("firstTextMainQueueDelayMs", if (firstTextMs != null && firstResultProducedMs != null) firstTextMs!! - firstResultProducedMs!! else JSONObject.NULL)
            .put("stopToFinalVisibleMs", finalizationMs ?: JSONObject.NULL)
            .put("processingMs", processingNs / 1e6)
            .put("processingRtf", if (audioSeconds > 0) processingNs / 1e9 / audioSeconds else JSONObject.NULL)
            .put("maxQueueWaitMs", queueMaxMs).put("maxQueuePackets", queueMaxPackets).put("overflowCount", overflows)
            .put("peakProcessPssKb", peakPssKb).put("peakNativeHeapBytes", peakNativeBytes)
            .put("processCpuCoreEquivalent", if (wallMs > 0 && startWallMs > 0) cpuMs.toDouble() / wallMs else JSONObject.NULL)
            .put("glFrameIntervalMs", glIntervals.json()).put("glWorkMs", glWork.json()).put("uiCallbackIntervalMs", uiIntervals.json())
            .put("finalizedSegments", finalizedSegments).put("textChanges", events).put("resources", resources)
            .put("transcript", transcript)
            .put("measurementLimits", "首字从采集开始计算，包含开口前静音；RTF 包含重采样、特征与解码及收尾补零。GL 是线程提交间隔，不等于屏幕呈现间隔。PSS/CPU 为整个进程。未自动评价准确率；独立页面不等于正式录音弹窗合成。")
    }

    private class Histogram {
        private val bins = LongArray(2001)
        private var count = 0L
        private var maxMs = 0.0
        @Synchronized fun add(ms: Double) {
            if (ms < 0 || !ms.isFinite()) return
            bins[ceil(ms * 2).toInt().coerceIn(0, 2000)]++
            count++
            maxMs = max(maxMs, ms)
        }
        @Synchronized fun percentile(p: Double): Double {
            if (count == 0L) return 0.0
            val target = ceil(count * p).toLong()
            var sum = 0L
            for (i in bins.indices) { sum += bins[i]; if (sum >= target) return i / 2.0 }
            return 1000.0
        }
        @Synchronized fun json() = JSONObject().put("samples", count).put("p50", percentile(0.5))
            .put("p95", percentile(0.95)).put("p99", percentile(0.99)).put("max", maxMs)
            .put("histogramResolutionMs", 0.5).put("histogramTopBinMs", 1000)
    }
}
