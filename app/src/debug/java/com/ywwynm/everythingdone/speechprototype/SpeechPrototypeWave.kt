package com.ywwynm.everythingdone.speechprototype

import android.content.Context
import android.os.Debug
import com.ywwynm.everythingdone.views.recording.fablesol.FableSolCaptureProfile
import com.ywwynm.everythingdone.views.recording.fablesol.FableSolFrameReceiver
import com.ywwynm.everythingdone.views.recording.fablesol.FableSolFrontEndTuning
import com.ywwynm.everythingdone.views.recording.fablesol.FableSolRealtimeAnalyzer
import com.ywwynm.everythingdone.views.recording.fablesol.FableSolTuning
import java.io.File
import java.io.RandomAccessFile
import java.util.concurrent.locks.LockSupport
import kotlin.math.max

/** 将固定 WAV 按采样时钟送入识别和正式 FableSol 分析器；不经过扬声器／麦克风。 */
internal class SpeechPrototypeWave(
    private val context: Context,
    private val file: File,
    private val metrics: SpeechPrototypeMetrics,
    private val decoder: SpeechPrototypeSession?,
    private val visualizer: FableSolFrameReceiver?,
    private val onDone: (String?) -> Unit
) {
    @Volatile private var stopped = false
    private var thread: Thread? = null

    fun start() { thread = Thread(::run, "SpeechPrototypeReplay").also(Thread::start) }
    fun stop() {
        stopped = true
        thread?.interrupt()
        if (thread !== Thread.currentThread()) thread?.join(2000)
    }

    private fun run() {
        var error: String? = null
        try {
            val info = inspect(file)
            metrics.inputRate = info.rate
            val analyzer = if (visualizer == null) null else FableSolRealtimeAnalyzer(info.rate, FableSolCaptureProfile.PHONE_CAPTURE_V1)
            val tuning = FableSolFrontEndTuning().also { FableSolTuning.applyFrontEndStored(context, it) }
            val bytes = ByteArray(512 * info.channels * 2)
            val samples = ShortArray(512)
            val doubles = DoubleArray(512)
            RandomAccessFile(file, "r").use { input ->
                input.seek(info.offset)
                var remaining = info.bytes
                val startNs = System.nanoTime()
                var framesSent = 0L
                while (!stopped && remaining > 0) {
                    val count = minOf(bytes.size.toLong(), remaining).toInt()
                    val frames = count / (2 * info.channels)
                    val targetNs = startNs + (framesSent + frames) * 1_000_000_000L / info.rate
                    while (!stopped && System.nanoTime() < targetNs) LockSupport.parkNanos(targetNs - System.nanoTime())
                    if (stopped) break
                    metrics.replayMaxLateMs = max(metrics.replayMaxLateMs, (System.nanoTime() - targetNs) / 1e6)
                    input.readFully(bytes, 0, count)
                    for (frame in 0 until frames) {
                        val offset = frame * info.channels * 2
                        val left = ((bytes[offset].toInt() and 255) or (bytes[offset + 1].toInt() shl 8)).toShort().toInt()
                        val sample = if (info.channels == 1) left else {
                            val right = ((bytes[offset + 2].toInt() and 255) or (bytes[offset + 3].toInt() shl 8)).toShort().toInt()
                            (left + right) / 2
                        }
                        samples[frame] = sample.toShort()
                        doubles[frame] = sample / 32768.0
                    }
                    metrics.receivedPcm()
                    metrics.audioSamples += frames
                    decoder?.offer(samples, frames, info.rate)
                    analyzer?.let {
                        val analysisNs = System.nanoTime()
                        val analysisCpuNs = Debug.threadCpuTimeNanos()
                        tuning.applyTo(it)
                        val (features, events) = it.feed(doubles, frames)
                        metrics.replayStage(true, analysisNs, analysisCpuNs, framesSent * 1000.0 / info.rate)
                        if (features.isNotEmpty() || events.isNotEmpty()) {
                            val dispatchNs = System.nanoTime()
                            val dispatchCpuNs = Debug.threadCpuTimeNanos()
                            visualizer?.onAudioFrames(features, events)
                            metrics.replayStage(false, dispatchNs, dispatchCpuNs, framesSent * 1000.0 / info.rate)
                        }
                    }
                    framesSent += frames
                    remaining -= count
                }
            }
        } catch (failure: Exception) {
            if (!stopped) error = "WAV 输入失败：${failure.message}"
        } finally {
            if (!stopped) onDone(error)
        }
    }

    data class Info(val rate: Int, val channels: Int, val offset: Long, val bytes: Long)
    companion object {
        const val MAX_BYTES = 64L * 1024 * 1024
        fun inspect(file: File): Info = RandomAccessFile(file, "r").use { input ->
            check(file.length() in 44..MAX_BYTES) { "WAV 大小须在 44 字节至 64 MiB 之间" }
            check(input.readTag() == "RIFF") { "需要 RIFF PCM WAV 文件" }
            input.readUnsignedIntLe()
            check(input.readTag() == "WAVE") { "不是 WAV 文件" }
            var rate = 0
            var channels = 0
            while (input.filePointer + 8 <= input.length()) {
                val tag = input.readTag()
                val size = input.readUnsignedIntLe()
                val start = input.filePointer
                check(size <= input.length() - start) { "WAV 数据截断" }
                if (tag == "fmt ") {
                    check(size >= 16) { "WAV 格式头不完整" }
                    check(input.readUnsignedShortLe() == 1) { "只支持未压缩 PCM16 WAV" }
                    channels = input.readUnsignedShortLe()
                    rate = input.readUnsignedIntLe().toInt()
                    input.readUnsignedIntLe()
                    val blockAlign = input.readUnsignedShortLe()
                    check(input.readUnsignedShortLe() == 16 && channels in 1..2 && rate in 8000..96000 && blockAlign == channels * 2) {
                        "只支持 8–96 kHz、单／双声道、16 位 PCM WAV"
                    }
                }
                if (tag == "data") {
                    check(rate > 0 && size > 0 && size % (channels * 2) == 0L) { "缺少有效 WAV 格式或数据" }
                    return@use Info(rate, channels, start, size)
                }
                input.seek(start + size + size % 2)
            }
            error("WAV 中没有音频数据")
        }
        private fun RandomAccessFile.readTag() = ByteArray(4).also(::readFully).toString(Charsets.US_ASCII)
        private fun RandomAccessFile.readUnsignedShortLe() = readUnsignedByte() or (readUnsignedByte() shl 8)
        private fun RandomAccessFile.readUnsignedIntLe() = Integer.reverseBytes(readInt()).toLong() and 0xffffffffL
    }
}
