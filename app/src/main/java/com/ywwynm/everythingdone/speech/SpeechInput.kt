package com.ywwynm.everythingdone.speech

import android.app.Activity
import android.app.Application
import android.content.*
import android.os.*
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.k2fsa.sherpa.onnx.*
import com.ywwynm.everythingdone.App
import com.ywwynm.everythingdone.model.Thing
import com.ywwynm.everythingdone.model.ThingBackground
import com.ywwynm.everythingdone.services.AudioRecordingService
import com.ywwynm.everythingdone.views.recording.*
import com.ywwynm.everythingdone.views.recording.fablesol.*
import java.io.File
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** 应用级所有者；只在解码线程持有 JNI，采集与动画分析互不等待。 */
object SpeechInput {
    enum class Phase { IDLE, LISTENING, FINISHING }
    data class Snapshot(val phase: Phase = Phase.IDLE, val committed: String = "", val provisional: String = "", val preparing: Boolean = false, val ready: Boolean = false, val error: String? = null)
    data class Completion(val thing: Thing?, val interrupted: Boolean, val error: String?)
    private lateinit var app: Application
    private val main = Handler(Looper.getMainLooper())
    private val decoder = Executors.newSingleThreadExecutor { Thread(it, "SpeechDecode") }
    private val capture = Executors.newSingleThreadExecutor { Thread(it, "SpeechCaptureControl") }
    private val mutableState = MutableLiveData(Snapshot())
    val state: LiveData<Snapshot> = mutableState
    private val mutableCompletion = MutableLiveData<Completion?>()
    val completion: LiveData<Completion?> = mutableCompletion
    private var native: OnlineRecognizer? = null // 仅解码线程
    private var nativeVariant: SpeechVariant? = null
    private var generation = 0
    @Volatile private var foreground = false
    @Volatile private var active: Input? = null
    @Volatile var visualizer: FableSolFrameReceiver? = null
    private var installed = false
    private var preparing = false

    fun install(application: Application) {
        if (installed) return
        installed = true; app = application
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            private var started = 0
            override fun onActivityStarted(activity: Activity) { started++; foreground = true }
            override fun onActivityStopped(activity: Activity) {
                started--
                if (started == 0 && !activity.isChangingConfigurations) { foreground = false; finish(interrupted = true); evict() }
            }
            override fun onActivityCreated(a: Activity, b: Bundle?) {}
            override fun onActivityResumed(a: Activity) {}
            override fun onActivityPaused(a: Activity) {}
            override fun onActivitySaveInstanceState(a: Activity, b: Bundle) {}
            override fun onActivityDestroyed(a: Activity) {}
        })
        val off = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) { finish(interrupted = true) }
        }
        androidx.core.content.ContextCompat.registerReceiver(app, off, IntentFilter(Intent.ACTION_SCREEN_OFF), androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED)
    }
    fun assetsChanged() { main.post { settingsChanged() } }
    fun settingsChanged() { evict(); preload() }
    fun refreshMicrophonePermission() {
        if (installed && SpeechMicrophonePermission.granted(app) &&
            state.value?.error == app.getString(com.ywwynm.everythingdone.R.string.speech_permission_denied))
            update { it.copy(error = null) }
    }
    fun memoryPressure() { finish(interrupted = true); evict() }
    fun preload() {
        if (!installed || !foreground || active != null || preparing || state.value?.ready == true || !SpeechPreferences.enabled(app) || !SpeechAssets.ready(app)) return
        val variant = SpeechPreferences.variant(app)
        val epoch = generation
        preparing = true
        update { it.copy(preparing = true, error = null) }
        decoder.execute {
            var error: String? = null
            try { acquire(variant) }
            catch (failure: Exception) { error = failure.message ?: "识别器准备失败"; releaseNative() }
            catch (failure: LinkageError) { error = "语音运行环境无法加载"; releaseNative() }
            catch (failure: OutOfMemoryError) { error = "内存不足，暂时无法准备识别器"; releaseNative() }
            main.post {
                if (epoch == generation) {
                    preparing = false
                    update { it.copy(preparing = false, ready = error == null, error = error) }
                }
            }
        }
    }
    private fun acquire(variant: SpeechVariant): OnlineRecognizer {
        if (native != null && nativeVariant == variant) return native!!
        releaseNative()
        val directory = SpeechAssets.verifyModel(app, variant)
        val start = SystemClock.elapsedRealtime()
        native = OnlineRecognizer(config = OnlineRecognizerConfig(
            featConfig = FeatureConfig(16000, 80),
            modelConfig = OnlineModelConfig(transducer = OnlineTransducerModelConfig(
                encoder = File(directory, "encoder.int8.onnx").path,
                decoder = File(directory, "decoder.onnx").path,
                joiner = File(directory, "joiner.int8.onnx").path),
                tokens = File(directory, "tokens.txt").path, numThreads = 1, provider = "cpu", modelType = "zipformer2"),
            endpointConfig = EndpointConfig(EndpointRule(false, 2.4f, 0f), EndpointRule(true, 1.2f, 0f), EndpointRule(false, 0f, 20f))))
        nativeVariant = variant
        android.util.Log.i("OfflineSpeech", "识别器准备完成 chunk=${variant.chunkMs} loadMs=${SystemClock.elapsedRealtime() - start}")
        return native!!
    }
    private fun releaseNative() { native?.release(); native = null; nativeVariant = null }
    private fun evict() {
        generation++; preparing = false
        update { it.copy(preparing = false, ready = false) }
        decoder.execute { releaseNative() }
    }
    fun start(background: ThingBackground, folderId: Long?): Boolean {
        if (active != null || !SpeechPreferences.enabled(app) || !SpeechAssets.ready(app)) return false
        if (!SpeechMicrophonePermission.granted(app)) {
            update { it.copy(error = app.getString(com.ywwynm.everythingdone.R.string.speech_permission_denied)) }
            return false
        }
        if (AudioRecordingService.activeSession) { update { it.copy(error = "请先结束正在进行的录音") }; return false }
        val input = Input(background, folderId, SpeechPreferences.variant(app), SpeechPreferences.saveAudio(app))
        active = input
        mutableCompletion.value = null
        update { it.copy(phase = Phase.LISTENING, committed = "", provisional = "", error = null) }
        input.start()
        return true
    }
    fun finish(cancelled: Boolean = false, interrupted: Boolean = false) {
        val input = active ?: return
        input.cancelled = input.cancelled || cancelled
        input.interrupted = input.interrupted || interrupted
        if (input.cancelled) input.session.cancel()
        if (input.stopping) return
        input.stopping = true
        update { it.copy(phase = Phase.FINISHING) }
        capture.execute { input.stopCapture() }
    }
    fun acknowledgeCompletion() { mutableCompletion.value = null }
    fun deleteAssets(variant: SpeechVariant?, done: () -> Unit) {
        evict()
        decoder.execute {
            if (variant == null) SpeechAssets.deleteRuntime(app) else SpeechAssets.deleteModel(app, variant)
            main.post { done(); preload() }
        }
    }
    fun undoCreated(expected: Thing): Boolean {
        return SpeechNotes.undo(expected)
    }
    private inline fun update(change: (Snapshot) -> Snapshot) { mutableState.value = change(mutableState.value ?: Snapshot()) }

    private class Input(val background: ThingBackground, val folderId: Long?, val variant: SpeechVariant, val saveAudio: Boolean) {
        @Volatile var cancelled = false
        @Volatile var stopping = false
        @Volatile var interrupted = false
        private var engine: AudioCaptureEngine? = null // 仅 capture 控制线程
        private var audioFile: File? = null
        private var captureError: String? = null
        private val frames = ArrayBlockingQueue<Pair<ShortArray, Int>>(96)
        @Volatile private var analyzing = true
        val session = SpeechSession({ stable, pending -> main.post {
            if (active === this) update { it.copy(committed = stable, provisional = pending) }
        } }, { result, error, discarded ->
            // 解码异常也先关采集，再处理结果，防止遗留麦克风。
            stopping = true
            capture.execute {
                stopCapture()
                main.post { complete(result, error ?: captureError, discarded || cancelled) }
            }
        })
        fun start() {
            decoder.execute { session.run {
                NativeSpeechStream(acquire(variant)).also {
                    main.post { if (active === this) update { it.copy(preparing = false, ready = true) } }
                }
            } }
            Thread({ analyze() }, "SpeechVisualization").start()
            capture.execute {
                if (stopping) { session.finish(); return@execute }
                try {
                    // 主线程检查与后台打开采集之间，授权可能被系统撤回。
                    check(SpeechMicrophonePermission.granted(app)) {
                        app.getString(com.ywwynm.everythingdone.R.string.speech_permission_denied)
                    }
                    val next = AudioCaptureEngine(app)
                    engine = next
                    next.fableSolAnalysisEnabled = false
                    next.pcmObserver = AudioCaptureEngine.PcmObserver { pcm, count, rate ->
                        session.offer(pcm, count, rate)
                        if (analyzing) {
                            val copy = pcm.copyOf(count) to rate
                            if (!frames.offer(copy)) { frames.poll(); frames.offer(copy) }
                        }
                    }
                    next.listener = object : AudioCaptureEngine.Listener {
                        override fun onMicrophoneSilenced() { main.post { finish(interrupted = true) } }
                        override fun onSystemSilenceChanged(mode: AudioInputMode, silent: Boolean) {}
                        override fun onCaptureFailure(mode: AudioInputMode, source: AudioCaptureEngine.CaptureSource, errorCode: Int) { main.post { captureError = "录音被中断，已保存现有内容"; finish(interrupted = true) } }
                        override fun onRecordingSizeLimitReached(mode: AudioInputMode) { main.post { finish(interrupted = true) } }
                    }
                    check(next.configure(AudioInputMode.MICROPHONE, null).success) { "无法打开麦克风" }
                    if (stopping) { stopCapture(); return@execute }
                    check(next.startListening()) { "无法开始收音，请检查麦克风权限或占用情况" }
                    if (saveAudio) {
                        audioFile = next.startRecording()
                        check(audioFile != null) { "无法保存录音附件" }
                    }
                } catch (failure: Exception) {
                    captureError = failure.message ?: "无法开始语音输入"
                    stopping = true; stopCapture()
                }
            }
        }
        fun stopCapture() {
            val current = engine
            engine = null
            if (current != null) {
                val recorded = current.stopListening(saveFile = saveAudio && !cancelled)
                if (saveAudio && !cancelled && audioFile != null && recorded == null) {
                    captureError = "文字已保留，但录音附件保存失败"
                    audioFile?.delete()
                    audioFile = null
                } else audioFile = recorded ?: audioFile
                current.release()
            }
            analyzing = false; frames.clear()
            if (cancelled) session.cancel() else session.finish()
        }
        private fun analyze() {
            var rate = 0
            var analyzer: FableSolRealtimeAnalyzer? = null
            val tuning = FableSolFrontEndTuning().also { FableSolTuning.applyFrontEndStored(app, it) }
            while (analyzing) {
                val item = frames.poll(100, TimeUnit.MILLISECONDS) ?: continue
                if (rate != item.second) { rate = item.second; analyzer = FableSolRealtimeAnalyzer(rate, FableSolCaptureProfile.PHONE_CAPTURE_V1) }
                tuning.applyTo(analyzer!!)
                val (features, events) = analyzer.feed(DoubleArray(item.first.size) { item.first[it] / 32768.0 })
                if (analyzing) visualizer?.onAudioFrames(features, events)
            }
        }
        private fun complete(result: String, error: String?, discarded: Boolean) {
            if (active !== this) return
            active = null
            var saved: Thing? = null
            var failure = error
            if (!discarded && result.isNotBlank()) {
                try {
                    saved = SpeechNotes.create(result, background, folderId, audioFile.takeIf { saveAudio })
                } catch (storageError: Exception) { saved = null; failure = "记事保存失败：${storageError.message}" }
            }
            if (saved == null) audioFile?.delete()
            App.onNewThingCreationFinished(created = saved != null)
            update { it.copy(phase = Phase.IDLE, preparing = false, error = failure) }
            if (!discarded) mutableCompletion.value = Completion(saved, interrupted, failure ?: if (result.isBlank()) "没有识别到文字" else null)
            if (!foreground || !SpeechPreferences.enabled(app)) evict()
        }
    }
}
