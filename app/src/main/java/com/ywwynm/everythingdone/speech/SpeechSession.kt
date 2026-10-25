package com.ywwynm.everythingdone.speech

import com.k2fsa.sherpa.onnx.OnlineRecognizer
import com.k2fsa.sherpa.onnx.OnlineStream
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit

internal interface SpeechStream : AutoCloseable {
    fun accept(pcm: FloatArray, rate: Int)
    fun finishInput()
    fun ready(): Boolean
    fun decode()
    fun result(): String
    fun endpoint(): Boolean
    fun reset()
}

internal class NativeSpeechStream(private val recognizer: OnlineRecognizer) : SpeechStream {
    private val stream: OnlineStream = recognizer.createStream()
    override fun accept(pcm: FloatArray, rate: Int) = stream.acceptWaveform(pcm, rate)
    override fun finishInput() = stream.inputFinished()
    override fun ready() = recognizer.isReady(stream)
    override fun decode() = recognizer.decode(stream)
    override fun result() = recognizer.getResult(stream).text
    override fun endpoint() = recognizer.isEndpoint(stream)
    override fun reset() = recognizer.reset(stream)
    override fun close() = stream.release()
}

/** 单次输入的终止状态只前进；取消优先，已定稿文字不再回写。 */
internal class SpeechSession(
    private val text: (String, String) -> Unit,
    private val done: (String, String?, Boolean) -> Unit
) {
    private data class Packet(val pcm: ShortArray, val rate: Int)
    // 48 kHz / 512 样本约 12 秒、1.2 MiB，用于冷加载；超出后明确终止，不静默漏字。
    private val queue = ArrayBlockingQueue<Packet>(1152)
    @Volatile private var ended = false
    @Volatile private var cancelled = false
    @Volatile private var overflow = false
    private val committed = StringBuilder()
    private var provisional = ""
    fun offer(pcm: ShortArray, count: Int, rate: Int) {
        if (!ended && !cancelled && !queue.offer(Packet(pcm.copyOf(count), rate))) overflow = true
    }
    fun finish() { ended = true }
    fun cancel() { cancelled = true; ended = true; queue.clear() }
    fun run(acquire: () -> SpeechStream) {
        var stream: SpeechStream? = null
        var failure: String? = null
        try {
            if (cancelled) return
            stream = acquire()
            if (cancelled) return
            var rate = 0
            while (!cancelled) {
                check(!overflow) { "识别准备或处理用时过长，输入已停止" }
                val packet = queue.poll(50, TimeUnit.MILLISECONDS)
                if (packet == null) { if (ended) break; continue }
                check(rate == 0 || rate == packet.rate) { "音频采样率发生变化" }
                rate = packet.rate
                stream.accept(FloatArray(packet.pcm.size) { packet.pcm[it] / 32768f }, rate)
                decode(stream, true)
            }
            if (!cancelled) {
                if (rate > 0) stream.accept(FloatArray((rate * .8).toInt()), rate)
                stream.finishInput()
                decode(stream, false)
                commit()
            }
        } catch (error: Exception) { failure = error.message ?: "语音识别失败" }
        catch (error: LinkageError) { failure = "语音运行环境加载失败，请重新下载" }
        catch (error: OutOfMemoryError) { failure = "可用内存不足，语音输入已停止" }
        finally {
            stream?.close(); queue.clear()
            done(joinSpeechText(committed.toString(), provisional), failure, cancelled)
        }
    }
    private fun decode(stream: SpeechStream, endpoints: Boolean) {
        while (!cancelled && stream.ready()) stream.decode()
        if (cancelled) return
        val next = stream.result().trim()
        if (next != provisional) { provisional = next; text(committed.toString(), provisional) }
        if (endpoints && stream.endpoint()) { commit(); stream.reset() }
    }
    private fun commit() {
        if (provisional.isNotBlank()) {
            val combined = joinSpeechText(committed.toString(), provisional)
            committed.clear().append(combined)
        }
        provisional = ""; text(committed.toString(), "")
    }
}

/** 识别端点只是片段边界；预览和定稿共用连续正文拼接，不替用户插入段落。 */
internal fun joinSpeechText(committed: String, provisional: String): String {
    val before = committed.trim()
    val after = provisional.trim()
    if (before.isEmpty()) return after
    if (after.isEmpty()) return before
    val last = Character.codePointBefore(before, before.length)
    val first = Character.codePointAt(after, 0)
    val firstType = Character.getType(first)
    val lastType = Character.getType(last)
    // 迟到的逗号、句号及右引号直接接在前文后；左括号／左引号后的内容也不额外加空格。
    val attached = firstType == Character.END_PUNCTUATION.toInt() ||
        firstType == Character.FINAL_QUOTE_PUNCTUATION.toInt() ||
        firstType == Character.OTHER_PUNCTUATION.toInt() ||
        firstType == Character.DASH_PUNCTUATION.toInt() ||
        lastType == Character.START_PUNCTUATION.toInt() ||
        lastType == Character.INITIAL_QUOTE_PUNCTUATION.toInt()
    val chineseBoundary = Character.isIdeographic(last) || Character.isIdeographic(first)
    val latinBoundary = Character.UnicodeScript.of(last) == Character.UnicodeScript.LATIN ||
        Character.UnicodeScript.of(first) == Character.UnicodeScript.LATIN
    val separator = if (attached || (chineseBoundary && !latinBoundary)) "" else " "
    return before + separator + after
}
