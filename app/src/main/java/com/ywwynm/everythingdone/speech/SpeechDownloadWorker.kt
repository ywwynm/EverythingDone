package com.ywwynm.everythingdone.speech

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.StatFs
import android.text.format.Formatter
import androidx.core.app.NotificationCompat
import androidx.work.*
import com.ywwynm.everythingdone.R
import com.ywwynm.everythingdone.activities.SpeechSettingsActivity
import com.ywwynm.everythingdone.utils.LocaleUtil
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

class SpeechDownloadWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    private var lastProgress = 0L
    private var lastStage: String? = null
    private var component = "runtime"
    private class DownloadFailure(val code: String, val requiredBytes: Long = 0L) : IllegalStateException(code)
    override fun doWork(): Result = synchronized(transferLock) { downloadComponents() }
    private fun downloadComponents(): Result {
        if (isStopped) return Result.failure()
        val chunk = inputData.getInt("chunk", 480)
        val variant = SpeechVariant.entries.firstOrNull { it.chunkMs == chunk } ?: SpeechVariant.MS480
        if (chunk != 0 && SpeechAssets.runtimeReady(applicationContext)) component = "model-$chunk"
        return try {
            if (SpeechAssets.abi() == null) throw DownloadFailure("unsupported")
            setForegroundAsync(notification(STAGE_PREPARING, 0)).get()
            val requiredMiB = if (chunk != 0 && !SpeechAssets.modelReady(applicationContext, variant)) 420L else 80L
            val requiredBytes = requiredMiB * 1024 * 1024
            if (StatFs(SpeechAssets.root(applicationContext).absolutePath).availableBytes <= requiredBytes) {
                throw DownloadFailure("space", requiredBytes)
            }
            if (!SpeechAssets.runtimeReady(applicationContext)) {
                val archive = download("runtime", SpeechAssets.RUNTIME_URL, SpeechAssets.RUNTIME_SIZE, SpeechAssets.RUNTIME_SHA)
                check(!isStopped) { "下载已取消" }
                progress(STAGE_RUNTIME_INSTALLING, 100)
                SpeechAssets.installRuntime(applicationContext, archive)
                archive.delete()
            }
            if (chunk != 0 && !SpeechAssets.modelReady(applicationContext, variant)) {
                component = "model-$chunk"
                val archive = download("model-$chunk", SpeechAssets.modelUrl(variant), variant.archiveSize, variant.archiveSha)
                check(!isStopped) { "下载已取消" }
                progress(STAGE_MODEL_INSTALLING, 100)
                SpeechAssets.installModel(applicationContext, variant, archive) { isStopped }
                archive.delete()
            }
            check(!isStopped) { "下载已取消" }
            if (chunk != 0) SpeechPreferences.setVariant(applicationContext, variant)
            SpeechInput.assetsChanged()
            Result.success()
        } catch (failure: Exception) {
            android.util.Log.w("OfflineSpeech", "下载语音组件失败", failure)
            if (isStopped) Result.failure()
            else if (failure is IOException && runAttemptCount < 3) Result.retry()
            else Result.failure(workDataOf(
                "component" to component,
                "error-code" to ((failure as? DownloadFailure)?.code ?: "retry"),
                "required-bytes" to ((failure as? DownloadFailure)?.requiredBytes ?: 0L)
            ))
        }
    }
    private fun download(name: String, address: String, size: Long, sha: String): File {
        component = name
        progress(STAGE_DOWNLOADING, 0)
        val file = File(SpeechAssets.root(applicationContext), "$name.part")
        if (file.length() > size) file.delete()
        if (file.length() == size) {
            if (SpeechAssets.sha256(file) == sha) return file
            file.delete()
        }
        var offset = file.length()
        val connection = URL(address).openConnection() as HttpURLConnection
        connection.connectTimeout = 30000; connection.readTimeout = 30000
        if (offset > 0) connection.setRequestProperty("Range", "bytes=$offset-")
        try {
            val code = connection.responseCode
            check(code == 200 || code == 206) { "下载失败：HTTP $code" }
            if (code == 200) offset = 0
            else check(connection.getHeaderField("Content-Range")?.startsWith("bytes $offset-") == true) { "服务器返回的续传范围无效" }
            file.outputStreamAppend(offset > 0).use { output ->
                connection.inputStream.use { input ->
                    val buffer = ByteArray(65536)
                    while (true) {
                        check(!isStopped) { "下载已取消" }
                        val n = input.read(buffer); if (n < 0) break
                        offset += n; check(offset <= size) { "下载文件大小异常" }
                        output.write(buffer, 0, n)
                        progress(STAGE_DOWNLOADING, (offset * 100 / size).toInt())
                    }
                    output.fd.sync()
                }
            }
            if (file.length() != size || SpeechAssets.sha256(file) != sha) {
                file.delete(); error("下载文件校验失败，请重试")
            }
            return file
        } finally { connection.disconnect() }
    }
    private fun File.outputStreamAppend(append: Boolean) = java.io.FileOutputStream(this, append)
    private fun progress(stage: String, percent: Int) {
        val now = android.os.SystemClock.elapsedRealtime()
        if (stage == lastStage && percent != 100 && now - lastProgress < 500) return
        lastProgress = now
        lastStage = stage
        setProgressAsync(workDataOf("component" to component, "stage" to stage, "percent" to percent))
        setForegroundAsync(notification(stage, percent))
    }
    private fun notification(stage: String, percent: Int): ForegroundInfo {
        val context = LocaleUtil.getContextForLanguage(applicationContext)
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.speech_download_channel), NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(applicationContext, 0, Intent(applicationContext, SpeechSettingsActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val cancel = WorkManager.getInstance(applicationContext).createCancelPendingIntent(id)
        val notice = NotificationCompat.Builder(applicationContext, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download).setContentTitle(context.getString(R.string.spatial_download_title,
                context.getString(if (component == "runtime") R.string.speech_runtime_name else if (component == "model-160") R.string.speech_model_160 else R.string.speech_model_480)))
            .setContentText(progressText(context, workDataOf("stage" to stage, "percent" to percent)))
            .setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true)
            .setProgress(100, percent, stage != STAGE_DOWNLOADING).addAction(0, context.getString(R.string.cancel), cancel).build()
        return if (Build.VERSION.SDK_INT >= 29) ForegroundInfo(24601, notice, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        else ForegroundInfo(24601, notice)
    }
    companion object {
        // 取消任务后，阻塞中的 HTTP 读取可能尚未返回；下一任务不能同时写同一续传文件。
        private val transferLock = Any()
        const val WORK = "offline-speech-components"
        private const val CHANNEL = "offline-speech-download"
        const val STAGE_PREPARING = "preparing"
        const val STAGE_DOWNLOADING = "downloading"
        const val STAGE_RUNTIME_INSTALLING = "runtime-installing"
        const val STAGE_MODEL_INSTALLING = "model-installing"

        // 任务只保存状态码；页面和通知在显示时按当前应用语言解析。
        fun progressText(context: Context, progress: Data?): String = when (progress?.getString("stage")) {
            STAGE_PREPARING -> context.getString(R.string.speech_download_preparing)
            STAGE_RUNTIME_INSTALLING -> context.getString(R.string.speech_runtime_installing)
            STAGE_MODEL_INSTALLING -> context.getString(R.string.speech_model_installing)
            else -> context.getString(R.string.spatial_download_progress, progress?.getInt("percent", 0) ?: 0)
        }

        fun failureText(context: Context, output: Data?): String = when (output?.getString("error-code")) {
            "unsupported" -> context.getString(R.string.speech_error_unsupported)
            "space" -> context.getString(R.string.speech_error_space, Formatter.formatFileSize(context, output.getLong("required-bytes", 0L)))
            else -> context.getString(R.string.speech_download_retry)
        }
        fun enqueue(context: Context, chunkMs: Int, allowMetered: Boolean) {
            val request = OneTimeWorkRequestBuilder<SpeechDownloadWorker>().setInputData(workDataOf("chunk" to chunkMs))
                    .addTag(if (chunkMs == 0) "runtime" else "model-$chunkMs")
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(if (allowMetered) NetworkType.CONNECTED else NetworkType.UNMETERED).build())
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS).build()
            context.getSharedPreferences("offline-speech", Context.MODE_PRIVATE).edit().putString("last-download", request.id.toString()).apply()
            WorkManager.getInstance(context).enqueueUniqueWork(WORK, ExistingWorkPolicy.KEEP, request)
        }
    }
}
