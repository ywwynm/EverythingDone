package com.ywwynm.everythingdone.speechprototype

import android.app.Activity
import android.app.Instrumentation
import android.os.Bundle
import com.k2fsa.sherpa.onnx.*
import com.ywwynm.everythingdone.database.ThingDAO
import com.ywwynm.everythingdone.helpers.AttachmentHelper
import com.ywwynm.everythingdone.managers.ThingManager
import com.ywwynm.everythingdone.model.Thing
import com.ywwynm.everythingdone.model.ThingBackground
import com.ywwynm.everythingdone.speech.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.RandomAccessFile

/** 固定公开语音经过正式流式会话；仅创建自身虚构测试记事，并在 finally 中撤销。 */
class SpeechHomeProbe : Instrumentation() {
    private var arguments = Bundle()
    private val created = mutableListOf<Thing>()
    override fun onCreate(arguments: Bundle?) { super.onCreate(arguments); this.arguments = arguments ?: Bundle(); start() }
    private fun main(action: () -> Unit) {
        var failure: Throwable? = null
        runOnMainSync { try { action() } catch (error: Throwable) { failure = error } }
        failure?.let { throw it }
    }
    override fun onStart() {
        val report = JSONObject()
        val previousEnabled = SpeechPreferences.enabled(targetContext)
        var audio: File? = null
        var code = Activity.RESULT_CANCELED
        try {
            val wave = File(arguments.getString("wave") ?: error("缺少固定语音" )).canonicalFile
            check(listOf(targetContext.filesDir, targetContext.cacheDir).any { wave.path.startsWith(it.canonicalPath + File.separator) } && wave.isFile)
            val info = SpeechPrototypeWave.inspect(wave)
            check(info.bytes.toDouble() / (info.rate * info.channels * 2) <= 30)
            main { SpeechPreferences.setEnabled(targetContext, false); SpeechInput.settingsChanged() }
            val results = JSONArray()
            var finalText = ""
            for (variant in SpeechVariant.entries) {
                val directory = SpeechAssets.verifyModel(targetContext, variant)
                val recognizer = OnlineRecognizer(config = OnlineRecognizerConfig(
                    featConfig = FeatureConfig(16000, 80),
                    modelConfig = OnlineModelConfig(transducer = OnlineTransducerModelConfig(
                        encoder = File(directory, "encoder.int8.onnx").path, decoder = File(directory, "decoder.onnx").path,
                        joiner = File(directory, "joiner.int8.onnx").path), tokens = File(directory, "tokens.txt").path,
                        numThreads = 1, provider = "cpu", modelType = "zipformer2"),
                    endpointConfig = EndpointConfig(EndpointRule(false, 2.4f, 0f), EndpointRule(true, 1.2f, 0f), EndpointRule(false, 0f, 20f))))
                try {
                    var result = ""; var failure: String? = null; var discarded = false
                    var updates = 0; var stable = ""
                    val session = SpeechSession({ committed, _ ->
                        check(committed.startsWith(stable)); stable = committed; updates++
                    }, { text, error, cancelled -> result = text; failure = error; discarded = cancelled })
                    val worker = Thread { session.run { NativeSpeechStream(recognizer) } }
                    worker.start()
                    RandomAccessFile(wave, "r").use { input ->
                        input.seek(info.offset)
                        var remaining = info.bytes
                        val bytes = ByteArray(512 * info.channels * 2)
                        while (remaining > 0) {
                            val count = minOf(remaining, bytes.size.toLong()).toInt()
                            input.readFully(bytes, 0, count)
                            val samples = ShortArray(count / (info.channels * 2)) { index ->
                                val offset = index * info.channels * 2
                                ((bytes[offset].toInt() and 255) or (bytes[offset + 1].toInt() shl 8)).toShort()
                            }
                            session.offer(samples, samples.size, info.rate)
                            remaining -= count
                            Thread.sleep(5)
                        }
                    }
                    session.finish(); worker.join(30000)
                    check(!worker.isAlive && failure == null && !discarded) { "流式识别失败：$failure" }
                    check(result.any { it in '\u4e00'..'\u9fff' } && result.any { it in 'A'..'Z' || it in 'a'..'z' } && updates > 1)
                    results.put(JSONObject().put("chunkMs", variant.chunkMs).put("updates", updates).put("text", result))
                    finalText = result
                } finally { recognizer.release() }
            }
            report.put("nativeSessions", results)
            audio = AttachmentHelper.createAttachmentFile(AttachmentHelper.AUDIO) ?: error("无法准备测试附件")
            wave.copyTo(audio, overwrite = true)
            val body = "[语音接入自动验证]\n$finalText"
            main {
                val background = ThingBackground.pure(0xff04a6db.toInt())
                val first = SpeechNotes.create(body, background, null, audio).also(created::add)
                val persisted = ThingDAO.getInstance(targetContext)!!.getThingById(first.id)!!
                check(persisted.title.isNullOrEmpty() && persisted.content == body && persisted.folderId == null)
                check(persisted.getBackground() == background && persisted.attachment?.contains(audio!!.absolutePath) == true)
                // 共享同一附件，撤销第一条不能清掉第二条仍在使用的文件。
                val second = SpeechNotes.create("[语音接入自动验证] 共享录音", background, null, audio).also(created::add)
                check(SpeechNotes.undo(first)); created.remove(first)
                check(audio!!.isFile)
                val originalTitle = second.title
                second.title = "改变快照，模拟内容已修改"
                check(!SpeechNotes.undo(second))
                second.title = originalTitle
                check(SpeechNotes.undo(second)); created.remove(second)
                check(ThingDAO.getInstance(targetContext)!!.getThingById(first.id) == null)
                check(ThingDAO.getInstance(targetContext)!!.getThingById(second.id) == null)
                check(runCatching { SpeechNotes.create("  ", background, null, null) }.isFailure)
            }
            val deadline = System.nanoTime() + 5_000_000_000L
            while (audio!!.exists() && System.nanoTime() < deadline) Thread.sleep(50)
            check(!audio!!.exists()) { "撤销后测试音频未清理" }
            report.put("noteBodyAndEmptyTitle", true).put("sharedAudioKept", true).put("undoAudioCleanup", true).put("emptyRejected", true)
            code = Activity.RESULT_OK
        } catch (failure: Throwable) { report.put("error", "${failure.javaClass.simpleName}: ${failure.message}") }
        finally {
            main {
                created.toList().forEach { SpeechNotes.undo(it) }
                SpeechPreferences.setEnabled(targetContext, previousEnabled)
                SpeechInput.settingsChanged()
            }
            // instrumentation 结束可能立即终止进程；同步完成测试设置的落盘，避免 apply 尚未写入。
            check(targetContext.getSharedPreferences("offline-speech", 0).edit()
                .putBoolean("enabled", previousEnabled).commit())
            report.put("restoredEnabled", previousEnabled)
            if (created.isEmpty()) audio?.delete()
        }
        File(targetContext.filesDir, "speech-home-probe.json").writeText(report.toString(2))
        finish(code, Bundle().apply { putString("report", report.toString()) })
    }
}
