package com.ywwynm.everythingdone.speechprototype

import com.k2fsa.sherpa.onnx.OnlineRecognizer
import com.k2fsa.sherpa.onnx.OnlineStream
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.math.max

/** 一次性原型会话：所有 JNI 调用和释放都在同一线程；不打开网络或第二个麦克风。 */
internal class SpeechPrototypeSession(
    private val model: SpeechPrototypeModel,
    private val owner: SpeechPrototypeRecognizer,
    private val metrics: SpeechPrototypeMetrics,
    private val onReady: () -> Unit,
    private val onText: (committed: String, provisional: String, sessionFinal: Boolean) -> Unit,
    private val onFinished: (error: String?, cancelled: Boolean) -> Unit
) {
    private data class Packet(val pcm: ShortArray, val rate: Int, val atNs: Long)
    private val queue = ArrayBlockingQueue<Packet>(256)
    @Volatile private var inputFinished = false
    @Volatile private var cancelled = false
    @Volatile private var overflow = false
    private var previous = ""
    private val committed = StringBuilder()
    private var rate = 0

    fun start() { owner.execute(::run) }

    /** 采集线程只复制有效样本并非阻塞入队。容量约为 48 kHz 下 2.7 秒。 */
    fun offer(samples: ShortArray, count: Int, sampleRate: Int) {
        if (inputFinished || cancelled || overflow) return
        if (!queue.offer(Packet(samples.copyOf(count), sampleRate, System.nanoTime()))) {
            overflow = true
            metrics.overflows++
        }
        metrics.queueMaxPackets = max(metrics.queueMaxPackets, queue.size)
    }

    /** 必须先停止生产者，再标记结束；工作线程按顺序排空已接收数据。 */
    fun finish() { inputFinished = true }
    fun cancel() { cancelled = true; inputFinished = true; queue.clear() }

    private fun run() {
        var stream: OnlineStream? = null
        var error: String? = null
        try {
            if (cancelled) return
            val recognizer = owner.acquire(model, metrics.threads, metrics)
            stream = recognizer.createStream()
            if (cancelled) return
            onReady()
            while (!cancelled) {
                check(!overflow) { "识别积压超过队列容量，本次结果不完整；请降低线程竞争或改用更快的设备" }
                val packet = queue.poll(50, TimeUnit.MILLISECONDS)
                if (packet == null) {
                    if (inputFinished) break
                    continue
                }
                metrics.queueMaxMs = max(metrics.queueMaxMs, (System.nanoTime() - packet.atNs) / 1e6)
                check(rate == 0 || rate == packet.rate) { "采样率在会话内改变" }
                rate = packet.rate
                val start = System.nanoTime()
                val floats = FloatArray(packet.pcm.size) { packet.pcm[it] / 32768.0f }
                // 上游特征提取器执行带低通滤波的重采样；保持原采样率，不自行丢样。
                stream.acceptWaveform(floats, rate)
                decode(recognizer, stream, allowEndpoint = true)
                metrics.processingNs += System.nanoTime() - start
            }
            if (!cancelled) {
                check(!overflow) { "音频队列溢出，本次结果不完整" }
                val start = System.nanoTime()
                if (rate > 0) {
                    // 保持输入采样率一致；补足流式模型的右侧上下文，避免丢掉松手前尾音。
                    // 两模型统一补 0.8 秒，覆盖 480 ms 模型窗口；不实际等待这段时长。
                    stream.acceptWaveform(FloatArray((rate * 0.8).toInt()), rate)
                }
                stream.inputFinished()
                decode(recognizer, stream, allowEndpoint = false)
                commit(recognizer.getResult(stream).text, sessionFinal = true)
                metrics.processingNs += System.nanoTime() - start
            }
        } catch (failure: Exception) {
            error = "${failure.javaClass.simpleName}: ${failure.message}"
        } catch (failure: LinkageError) {
            error = "无法加载本机运行库：${failure.message}"
        } catch (failure: OutOfMemoryError) {
            error = "本机内存不足，模型未完成识别"
        } finally {
            stream?.release()
            queue.clear()
            onFinished(error, cancelled)
        }
    }

    private fun decode(recognizer: OnlineRecognizer, stream: OnlineStream, allowEndpoint: Boolean) {
        while (!cancelled && recognizer.isReady(stream)) recognizer.decode(stream)
        if (cancelled) return
        val text = recognizer.getResult(stream).text.trim()
        if (text != previous) {
            previous = text
            metrics.producedText(text)
            onText(committed.toString(), text, false)
        }
        if (allowEndpoint && recognizer.isEndpoint(stream)) {
            commit(text)
            recognizer.reset(stream)
            previous = ""
        }
    }

    private fun commit(text: String, sessionFinal: Boolean = false) {
        if (text.isNotBlank()) {
            if (committed.isNotEmpty()) committed.append('\n')
            committed.append(text.trim())
            metrics.finalizedSegments++
        }
        onText(committed.toString(), "", sessionFinal)
    }
}
