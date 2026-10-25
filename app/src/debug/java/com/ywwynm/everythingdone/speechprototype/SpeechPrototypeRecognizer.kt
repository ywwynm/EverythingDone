package com.ywwynm.everythingdone.speechprototype

import com.k2fsa.sherpa.onnx.EndpointConfig
import com.k2fsa.sherpa.onnx.EndpointRule
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OnlineModelConfig
import com.k2fsa.sherpa.onnx.OnlineRecognizer
import com.k2fsa.sherpa.onnx.OnlineRecognizerConfig
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig
import java.io.File
import java.util.concurrent.Executors

/** 页面拥有一个实例；全部 JNI 调用串行执行，每次输入另建 stream。 */
internal class SpeechPrototypeRecognizer {
    data class Ready(val instance: Int, val verificationMs: Double, val loadMs: Double)
    private val worker = Executors.newSingleThreadExecutor { Thread(it, "SpeechPrototypeDecode") }
    private var recognizer: OnlineRecognizer? = null
    private var key = ""
    private var ready: Ready? = null
    @Volatile var instance = 0; private set
    @Volatile var creations = 0; private set
    @Volatile var releases = 0; private set

    fun execute(block: () -> Unit) { worker.execute(block) }

    fun preload(model: SpeechPrototypeModel, threads: Int, done: (Ready?, String?) -> Unit) = execute {
        try { acquire(model, threads); done(ready, null) }
        catch (failure: Exception) { releaseOnWorker(); done(null, "${failure.javaClass.simpleName}: ${failure.message}") }
        catch (failure: LinkageError) { releaseOnWorker(); done(null, "无法加载本机运行库：${failure.message}") }
        catch (failure: OutOfMemoryError) { releaseOnWorker(); done(null, "本机内存不足，无法加载识别器") }
    }

    /** 只能从本类工作线程调用；会话运行期间不会交错执行预加载或释放。 */
    fun acquire(model: SpeechPrototypeModel, threads: Int, metrics: SpeechPrototypeMetrics? = null): OnlineRecognizer {
        val requested = "${model.variant.modelId}:$threads"
        val reused = recognizer != null && key == requested
        if (!reused) {
            releaseOnWorker()
            val verificationStart = System.nanoTime()
            model.verify()
            val verificationMs = (System.nanoTime() - verificationStart) / 1e6
            val loadStart = System.nanoTime()
            recognizer = OnlineRecognizer(config = OnlineRecognizerConfig(
                featConfig = FeatureConfig(sampleRate = 16000, featureDim = 80),
                modelConfig = OnlineModelConfig(
                    transducer = OnlineTransducerModelConfig(
                        encoder = File(model.directory, "encoder.int8.onnx").absolutePath,
                        decoder = File(model.directory, "decoder.onnx").absolutePath,
                        joiner = File(model.directory, "joiner.int8.onnx").absolutePath),
                    tokens = File(model.directory, "tokens.txt").absolutePath,
                    numThreads = threads, provider = "cpu", modelType = "zipformer2"),
                decodingMethod = "greedy_search", enableEndpoint = true,
                endpointConfig = EndpointConfig(
                    rule1 = EndpointRule(false, 2.4f, 0f),
                    rule2 = EndpointRule(true, 1.2f, 0f),
                    rule3 = EndpointRule(false, 0f, 20f))))
            key = requested
            instance = ++creations
            ready = Ready(instance, verificationMs, (System.nanoTime() - loadStart) / 1e6)
            android.util.Log.i("SpeechPrototype", "recognizer-ready instance=$instance chunk=${model.variant.chunkMs} threads=$threads creations=$creations releases=$releases")
        }
        metrics?.apply {
            recognizerReused = reused
            recognizerInstance = instance
            recognizerCreations = creations
            recognizerReleases = releases
            preloadMs = ready!!.loadMs
            preloadVerificationMs = ready!!.verificationMs
            loadMs = if (reused) 0.0 else preloadMs
            verificationMs = if (reused) 0.0 else preloadVerificationMs
        }
        return recognizer!!
    }

    fun evict(done: () -> Unit = {}) = execute { releaseOnWorker(); done() }
    private fun releaseOnWorker() {
        recognizer?.release()
        if (recognizer != null) {
            releases++
            android.util.Log.i("SpeechPrototype", "recognizer-released instance=$instance creations=$creations releases=$releases")
        }
        recognizer = null; key = ""; ready = null; instance = 0
    }
    fun close() { evict(); worker.shutdown() }
}
