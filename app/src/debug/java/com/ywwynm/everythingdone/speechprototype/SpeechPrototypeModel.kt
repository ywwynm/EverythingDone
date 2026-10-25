package com.ywwynm.everythingdone.speechprototype

import android.content.Context
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.UUID

/** 临时原型的固定模型包，不与正式空间照片 catalog 混用。 */
internal enum class SpeechPrototypeVariant(val chunkMs: Int, val archiveSize: Long, val archiveSha: String, val encoderSha: String) {
    MS480(480, 133895136L, "fa5f63d618e5a01526e275a358bb7772e403f84808a4769fba52cffd8160bf74", "908596dcc137a73b95be908ca55e88caa1b3dbbe8027c171615f4b0609c5eb1e"),
    MS160(160, 133898007L, "8a6fca056e1a342546edd78be4d50274e2c01898e7b8ae8fc336f6410319c399", "68633dced8b8891be5b9309496cd939bbeba9188f1c1774957196f11a491aa25");

    val modelId get() = "sherpa-onnx-x-asr-${chunkMs}ms-streaming-zipformer-transducer-zh-en-punct-int8-2026-06-05"
}

internal class SpeechPrototypeModel(context: Context, val variant: SpeechPrototypeVariant = SpeechPrototypeVariant.MS480) {
    val directory = File(context.noBackupFilesDir, "speech-prototype/${variant.modelId}")
    private val MODEL_ID = variant.modelId
    private val ARCHIVE_SIZE = variant.archiveSize
    private val ARCHIVE_SHA = variant.archiveSha
    private val DOWNLOAD_URL = "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/$MODEL_ID.tar.bz2"
    private val FILES = SHARED_FILES + ("encoder.int8.onnx" to (155278641L to variant.encoderSha))

    fun isReady() = FILES.all { (name, spec) -> File(directory, name).length() == spec.first }

    fun verify() {
        check(isReady()) { "请先下载或导入模型" }
        FILES.forEach { (name, spec) ->
            check(sha256(File(directory, name)) == spec.second) { "模型损坏：$name，请重新准备模型" }
        }
    }

    fun download(cancelled: () -> Boolean, progress: (String) -> Unit) {
        val connection = URL(DOWNLOAD_URL).openConnection() as HttpURLConnection
        connection.connectTimeout = 30_000
        connection.readTimeout = 30_000
        try {
            check(connection.responseCode == 200) { "模型下载失败：HTTP ${connection.responseCode}" }
            connection.inputStream.use { install(it, cancelled, progress) }
        } finally {
            connection.disconnect()
        }
    }

    fun install(input: InputStream, cancelled: () -> Boolean, progress: (String) -> Unit) = synchronized(LOCK) {
        val parent = directory.parentFile!!.apply { mkdirs() }
        val staging = File(parent, "preparing-${UUID.randomUUID()}").apply { mkdirs() }
        val archive = File(staging, "model.tar.bz2")
        val unpacked = File(staging, "model").apply { mkdirs() }
        try {
            var copied = 0L
            var lastPercent = -1L
            val buffer = ByteArray(64 * 1024)
            archive.outputStream().use { output ->
                while (true) {
                    check(!cancelled()) { "已取消模型准备" }
                    val count = input.read(buffer)
                    if (count < 0) break
                    copied += count
                    check(copied <= ARCHIVE_SIZE) { "模型包大小不符合预期" }
                    output.write(buffer, 0, count)
                    val percent = copied * 100 / ARCHIVE_SIZE
                    if (percent != lastPercent) {
                        progress("接收模型 $percent%（共 128 MiB）")
                        lastPercent = percent
                    }
                }
            }
            check(copied == ARCHIVE_SIZE && sha256(archive) == ARCHIVE_SHA) { "模型包 SHA-256 校验失败" }
            progress("校验通过，正在解压模型")
            TarArchiveInputStream(BZip2CompressorInputStream(archive.inputStream().buffered())).use { tar ->
                while (true) {
                    check(!cancelled()) { "已取消模型准备" }
                    val entry = tar.nextEntry ?: break
                    val name = entry.name.removePrefix("$MODEL_ID/")
                    val spec = FILES[name] ?: continue
                    check(entry.isFile && entry.name == "$MODEL_ID/$name" && entry.size == spec.first) {
                        "模型包目录或大小不符合预期"
                    }
                    File(unpacked, name).outputStream().use { output ->
                        while (true) {
                            check(!cancelled()) { "已取消模型准备" }
                            val count = tar.read(buffer)
                            if (count < 0) break
                            output.write(buffer, 0, count)
                        }
                    }
                }
            }
            FILES.forEach { (name, spec) ->
                val file = File(unpacked, name)
                check(file.length() == spec.first && sha256(file) == spec.second) { "模型文件校验失败：$name" }
            }
            check(!cancelled()) { "已取消模型准备" }
            if (directory.exists()) check(directory.deleteRecursively()) { "无法替换原型模型" }
            check(unpacked.renameTo(directory)) { "无法保存原型模型" }
            progress("模型就绪：现在可以关闭网络，再开始识别")
        } finally {
            staging.deleteRecursively()
        }
    }

    companion object {
        private val LOCK = Any()
        private val SHARED_FILES = mapOf(
            "decoder.onnx" to (11309084L to "a1cbc9eac2d5e3fb6617a218c67ad6daaa7f4e0fd225f08b2c22ab0413c8c257"),
            "joiner.int8.onnx" to (2581422L to "aedb7fa697b2ab43f20499826fff7c997eea7d67db77be97769aeeeb726e63b3"),
            "tokens.txt" to (58806L to "b818a60878b9aae978cbb8ad594acbd403d76d1af2e31ef4197c84e2dbdba27c")
        )

        private fun sha256(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(64 * 1024)
            file.inputStream().use { input ->
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    digest.update(buffer, 0, count)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
        }
    }
}
