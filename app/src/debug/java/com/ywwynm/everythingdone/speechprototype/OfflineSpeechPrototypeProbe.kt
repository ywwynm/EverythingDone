package com.ywwynm.everythingdone.speechprototype

import android.app.Activity
import android.app.Instrumentation
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** 真实 Android/JNI/麦克风/渲染探针；运行设备操作仍需用户授权。 */
class OfflineSpeechPrototypeProbe : Instrumentation() {
    private lateinit var args: Bundle
    override fun onCreate(arguments: Bundle?) { super.onCreate(arguments); args = arguments ?: Bundle(); start() }

    override fun onStart() {
        val result = Bundle()
        var activity: OfflineSpeechPrototypeActivity? = null
        var resultCode = Activity.RESULT_CANCELED
        try {
            fun input(name: String): File {
                val file = File(args.getString(name) ?: error("缺少参数 $name")).canonicalFile
                val allowed = listOf(targetContext.cacheDir, targetContext.filesDir).any {
                    file.path.startsWith(it.canonicalPath + File.separator)
                }
                check(allowed && file.isFile) { "$name 须为目标应用私有目录内已存在的文件" }
                return file
            }
            val chunkMs = args.getString("chunkMs", "480").toInt()
            val variant = SpeechPrototypeVariant.entries.first { it.chunkMs == chunkMs }
            val model = SpeechPrototypeModel(targetContext, variant)
            if (!model.isReady()) input("modelArchive").inputStream().use { model.install(it, { false }, {}) }
            model.verify()
            val source = args.getString("source", "wav")
            check(source in listOf("wav", "microphone"))
            val wave = if (source == "wav") input("wave") else null
            var hash = ""
            if (wave != null) {
                val info = SpeechPrototypeWave.inspect(wave)
                check(info.bytes.toDouble() / (info.rate * info.channels * 2) <= 180) { "自动探针限 180 秒内的音频" }
                val digest = MessageDigest.getInstance("SHA-256")
                wave.inputStream().use { stream ->
                    val bytes = ByteArray(65536)
                    while (true) { val count = stream.read(bytes); if (count < 0) break; digest.update(bytes, 0, count) }
                }
                hash = digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
            } else {
                check(targetContext.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) { "请先授予麦克风权限" }
            }
            val durationMs = args.getString("durationMs", if (wave == null) "5000" else "0").toLong()
            check(durationMs in 0..180_000 && (wave != null || durationMs > 0))
            val cancelled = args.getString("cancel", "false") == "true"
            check(!cancelled || durationMs > 0)
            val mode = args.getString("mode", "both")
            val index = listOf("asr", "fable", "both").indexOf(mode)
            check(index >= 0) { "mode 须为 asr、fable 或 both" }
            val threads = args.getString("threads", "1").toInt()
            check(threads in 1..2)
            val launched = startActivitySync(Intent(targetContext, OfflineSpeechPrototypeActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as OfflineSpeechPrototypeActivity
            activity = launched
            val completed = CountDownLatch(1)
            var report: JSONObject? = null
            runOnMainSync { launched.runProbe(wave, hash, index, threads, durationMs, cancelled, chunkMs) { report = it; completed.countDown() } }
            check(completed.await(240, TimeUnit.SECONDS)) { "原型运行超时" }
            val textAtFinish = report!!.getString("transcript")
            Thread.sleep(500)
            var lifecycle: JSONObject? = null
            runOnMainSync { lifecycle = launched.probeLifecycleSnapshot() }
            report!!.put("probeLifecycleAfter500Ms", lifecycle)
            val output = File(targetContext.filesDir, "speech-prototype-$mode-$threads.json")
            output.writeText(report!!.toString(2))
            result.putString("report", output.absolutePath)
            check(report!!.getString("status") == if (cancelled) "已取消" else "已完成") { report!!.getString("status") }
            check(lifecycle!!.getString("transcript") == textAtFinish && !lifecycle!!.getBoolean("active") && !lifecycle!!.getBoolean("capturing")) { "结束后仍有迟到结果或采集活动" }
            check(listOf("engineReleased", "decoderReleased", "replayReleased", "visualizerReleased").all { lifecycle!!.getBoolean(it) }) { "结束后资源未释放" }
            runOnMainSync { launched.finish() }
            waitForIdleSync()
            val releaseDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
            do {
                Thread.sleep(50)
                runOnMainSync { lifecycle = launched.probeLifecycleSnapshot() }
            } while (lifecycle!!.getInt("residentRecognizerInstance") != 0 && System.nanoTime() < releaseDeadline)
            report!!.put("probeAfterClose", lifecycle)
            output.writeText(report!!.toString(2))
            check(lifecycle!!.getInt("residentRecognizerInstance") == 0 &&
                lifecycle!!.getInt("recognizerCreations") == lifecycle!!.getInt("recognizerReleases")) { "页面关闭后识别器未释放" }
            result.putString("transcript", report!!.getString("transcript"))
            resultCode = Activity.RESULT_OK
        } catch (failure: Throwable) {
            result.putString("error", "${failure.javaClass.simpleName}: ${failure.message}")
        } finally {
            activity?.let { runOnMainSync { it.finish() } }
        }
        finish(resultCode, result)
    }
}
