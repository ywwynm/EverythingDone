package com.ywwynm.everythingdone.speechprototype

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.Executors

/** shell 权限保护的正常 Activity 测量入口；只输入应用私有 WAV，不自动录音。 */
class OfflineSpeechBenchmarkActivity : OfflineSpeechPrototypeActivity() {
    override val automaticPreload = false
    override val keepScreenBetweenProbes = true
    private val handler = Handler(Looper.getMainLooper())
    private val filesWorker = Executors.newSingleThreadExecutor()
    private lateinit var output: File
    private var interrupted = false
    private val results = JSONArray()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        output = File(filesDir, "speech-prototype-benchmark").apply { mkdirs() }
        filesWorker.execute {
            try {
                val planFile = privateInput(intent.getStringExtra("plan") ?: error("缺少 plan"))
                check(planFile.length() <= 65536)
                val plan = JSONObject(planFile.readText())
                val jobs = plan.getJSONArray("jobs")
                check(jobs.length() in 1..64)
                val id = plan.getString("id")
                check(id.matches(Regex("[a-zA-Z0-9_-]{1,64}")))
                val validated = (0 until jobs.length()).map { index ->
                    val job = jobs.getJSONObject(index)
                    val file = privateInput(job.getString("wave"))
                    val info = SpeechPrototypeWave.inspect(file)
                    check(info.bytes.toDouble() / (info.rate * info.channels * 2) <= 180)
                    check(job.getInt("chunkMs") in listOf(160, 480))
                    check(job.optInt("threads", 1) in 1..2)
                    check(job.getString("mode") in listOf("asr", "fable", "both"))
                    check(job.optLong("durationMs", 0) in 0..180000)
                    check(!job.optBoolean("cancel", false) || job.optLong("durationMs", 0) > 0)
                    job.put("sha256", sha256(file))
                    job
                }
                handler.post { next(id, validated, 0) }
            } catch (failure: Exception) { writeFailure(failure) }
        }
    }

    private fun next(id: String, jobs: List<JSONObject>, index: Int) {
        if (interrupted) return
        if (index == jobs.size) {
            val lifecycle = probeLifecycleSnapshot()
            filesWorker.execute {
                writeJson(File(output, "$id.json"), JSONObject().put("completed", true)
                    .put("launch", "normal-activity").put("results", results).put("idleLifecycle", lifecycle))
                handler.post { window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
            }
            return
        }
        val job = jobs[index]
        runProbe(File(job.getString("wave")), job.getString("sha256"),
            listOf("asr", "fable", "both").indexOf(job.getString("mode")), job.optInt("threads", 1),
            job.optLong("durationMs", 0), job.optBoolean("cancel", false), job.getInt("chunkMs")) { report ->
            handler.postDelayed({
                if (!interrupted) {
                    report.put("job", job).put("lifecycleAfter500Ms", probeLifecycleSnapshot())
                    results.put(report)
                    filesWorker.execute {
                        writeJson(File(output, "$id.json"), JSONObject().put("completed", false)
                            .put("completedJobs", index + 1).put("totalJobs", jobs.size).put("results", results))
                        handler.post { next(id, jobs, index + 1) }
                    }
                }
            }, 500)
        }
    }

    private fun privateInput(path: String): File {
        val file = File(path).canonicalFile
        check(listOf(cacheDir, filesDir).any { file.path.startsWith(it.canonicalPath + File.separator) } && file.isFile)
        return file
    }
    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(65536)
            while (true) { val count = input.read(buffer); if (count < 0) break; digest.update(buffer, 0, count) }
        }
        return digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
    }
    private fun writeJson(file: File, json: JSONObject) {
        val temporary = File(file.parentFile, file.name + ".part")
        temporary.writeText(json.toString(2))
        check(temporary.renameTo(file))
    }
    private fun writeFailure(error: Exception) {
        writeJson(File(output, "error.json"), JSONObject().put("error", "${error.javaClass.simpleName}: ${error.message}"))
    }
    override fun onPause() {
        android.util.Log.i("SpeechPrototype", "benchmark-paused completedJobs=${results.length()}")
        interrupted = true
        handler.removeCallbacksAndMessages(null)
        super.onPause()
    }
    override fun onDestroy() {
        filesWorker.shutdown()
        super.onDestroy()
    }
}
