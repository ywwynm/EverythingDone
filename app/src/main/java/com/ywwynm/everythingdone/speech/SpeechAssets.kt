package com.ywwynm.everythingdone.speech

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.os.Process
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipFile

enum class SpeechVariant(val chunkMs: Int, val archiveSize: Long, val archiveSha: String, val encoderSha: String) {
    MS480(480, 133895136, "fa5f63d618e5a01526e275a358bb7772e403f84808a4769fba52cffd8160bf74", "908596dcc137a73b95be908ca55e88caa1b3dbbe8027c171615f4b0609c5eb1e"),
    MS160(160, 133898007, "8a6fca056e1a342546edd78be4d50274e2c01898e7b8ae8fc336f6410319c399", "68633dced8b8891be5b9309496cd939bbeba9188f1c1774957196f11a491aa25");
    val modelId get() = "sherpa-onnx-x-asr-${chunkMs}ms-streaming-zipformer-transducer-zh-en-punct-int8-2026-06-05"
}

/** 固定版本与摘要由 APK 信任；下载、校验与加载互相独立，识别路径不访问网络。 */
object SpeechAssets {
    data class Spec(val size: Long, val sha: String)
    const val RUNTIME_SIZE = 38691998L
    const val RUNTIME_SHA = "b22c3fc1b6a45666d28892bb2f7694beeb77a8362d7ebd77c1a5431ec9435471"
    private const val DOWNLOAD_BASE = "http://120.25.194.207/everythingdone-updates/speech/v1"
    const val RUNTIME_URL = "$DOWNLOAD_BASE/runtime-1.13.8.aar"
    fun modelUrl(variant: SpeechVariant) = "$DOWNLOAD_BASE/x-asr-${variant.chunkMs}ms-2026-06-05.tar.bz2"
    private val libraries = mapOf(
        "arm64-v8a" to Spec(24169352, "b4a53d915c19cb6d09b1cdc9a8084be54419b647aab9097ffdfb46f30c3c4dd8"),
        "armeabi-v7a" to Spec(16437284, "2c0350f9c23dda60318c0d195fcc02d505f05cdbfba89492a4468d2c4276be28"),
        "x86_64" to Spec(27359872, "968e24f61d1e4dae0d5e7860aded42fee45b0f804e1c5a42dfa49186864cefc4")
    )
    fun abi(): String? = Build.SUPPORTED_ABIS.firstOrNull { it in libraries && it.contains("64") == Process.is64Bit() }
    fun root(context: Context) = File(context.noBackupFilesDir, "offline-speech/v1").apply { mkdirs() }
    private fun runtime(context: Context) = File(root(context), "runtime/${abi()}/libsherpa-onnx-jni.so")
    fun runtimeReady(context: Context) = abi()?.let { runtime(context).length() == libraries.getValue(it).size } == true
    fun runtimeInstalledBytes(context: Context) = runtime(context).length()
    fun modelFiles(variant: SpeechVariant) = linkedMapOf(
        "encoder.int8.onnx" to Spec(155278641, variant.encoderSha),
        "decoder.onnx" to Spec(11309084, "a1cbc9eac2d5e3fb6617a218c67ad6daaa7f4e0fd225f08b2c22ab0413c8c257"),
        "joiner.int8.onnx" to Spec(2581422, "aedb7fa697b2ab43f20499826fff7c997eea7d67db77be97769aeeeb726e63b3"),
        "tokens.txt" to Spec(58806, "b818a60878b9aae978cbb8ad594acbd403d76d1af2e31ef4197c84e2dbdba27c")
    )
    private fun complete(directory: File, variant: SpeechVariant) = modelFiles(variant).all { (name, spec) -> File(directory, name).length() == spec.size }
    fun modelDirectory(context: Context, variant: SpeechVariant): File {
        val directory = File(root(context), variant.modelId)
        // 已授权原型下载的是相同权重；复用其文件，加载前仍逐文件校验。
        val legacy = File(context.noBackupFilesDir, "speech-prototype/${variant.modelId}")
        return if (!complete(directory, variant) && complete(legacy, variant)) legacy else directory
    }
    fun modelReady(context: Context, variant: SpeechVariant) = complete(modelDirectory(context, variant), variant)
    fun modelInstalledBytes(context: Context, variant: SpeechVariant): Long {
        val directory = modelDirectory(context, variant)
        return modelFiles(variant).keys.sumOf { File(directory, it).length() }
    }
    fun ready(context: Context) = runtimeReady(context) && modelReady(context, SpeechPreferences.variant(context))
    fun verifyModel(context: Context, variant: SpeechVariant): File = modelDirectory(context, variant).also { directory ->
        modelFiles(variant).forEach { (name, spec) -> verify(File(directory, name), spec) }
    }
    fun verify(file: File, spec: Spec) { check(file.isFile && file.length() == spec.size && sha256(file) == spec.sha) { "语音组件不完整或校验失败，请在语音设置中删除后重新下载" } }
    fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val bytes = ByteArray(65536)
            while (true) { val n = input.read(bytes); if (n < 0) break; digest.update(bytes, 0, n) }
        }
        return digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
    }
    @Volatile private var loaded = false
    @Synchronized @SuppressLint("UnsafeDynamicallyLoadedCode")
    fun ensureRuntimeLoaded(context: Context) {
        if (loaded) return
        val spec = libraries[abi()] ?: error("本机架构暂不支持离线语音")
        val library = runtime(context)
        verify(library, spec)
        check(library.setReadOnly()) { "无法保护语音运行库" }
        System.load(library.absolutePath)
        loaded = true
    }
    @Synchronized fun installRuntime(context: Context, archive: File) {
        val abi = abi() ?: error("本机架构暂不支持离线语音")
        val spec = libraries.getValue(abi)
        verify(archive, Spec(RUNTIME_SIZE, RUNTIME_SHA))
        val target = runtime(context); target.parentFile!!.mkdirs()
        val part = File(target.parentFile, "installing.so")
        try {
            ZipFile(archive).use { zip ->
                val entry = zip.getEntry("jni/$abi/libsherpa-onnx-jni.so") ?: error("运行组件缺少本机架构")
                check(entry.size == spec.size)
                zip.getInputStream(entry).use { input -> part.outputStream().use { output -> input.copyTo(output) } }
            }
            verify(part, spec)
            check(part.setReadOnly())
            check(part.renameTo(target)) { "无法安装语音运行环境" }
        } finally { part.delete() }
    }
    @Synchronized fun installModel(context: Context, variant: SpeechVariant, archive: File, cancelled: () -> Boolean) {
        verify(archive, Spec(variant.archiveSize, variant.archiveSha))
        val staging = File(root(context), "installing-${variant.chunkMs}-${java.util.UUID.randomUUID()}").apply { mkdirs() }
        try {
            val files = modelFiles(variant)
            TarArchiveInputStream(BZip2CompressorInputStream(archive.inputStream().buffered())).use { tar ->
                while (true) {
                    check(!cancelled()) { "下载已取消" }
                    val entry = tar.nextEntry ?: break
                    val name = entry.name.removePrefix("${variant.modelId}/")
                    val spec = files[name] ?: continue
                    check(entry.isFile && entry.name == "${variant.modelId}/$name" && entry.size == spec.size)
                    File(staging, name).outputStream().use { output ->
                        val buffer = ByteArray(65536)
                        while (true) { check(!cancelled()); val n = tar.read(buffer); if (n < 0) break; output.write(buffer, 0, n) }
                    }
                }
            }
            files.forEach { (name, spec) -> verify(File(staging, name), spec) }
            check(!cancelled())
            val target = File(root(context), variant.modelId)
            if (target.exists()) check(target.deleteRecursively())
            check(staging.renameTo(target)) { "无法安装语音模型" }
        } finally { staging.deleteRecursively() }
    }
    @Synchronized fun deleteModel(context: Context, variant: SpeechVariant) {
        File(root(context), variant.modelId).deleteRecursively()
        File(context.noBackupFilesDir, "speech-prototype/${variant.modelId}").deleteRecursively()
    }
    @Synchronized fun deleteRuntime(context: Context) { File(root(context), "runtime").deleteRecursively() }
}
