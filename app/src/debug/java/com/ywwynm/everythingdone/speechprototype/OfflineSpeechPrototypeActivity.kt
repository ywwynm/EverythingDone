package com.ywwynm.everythingdone.speechprototype

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.Process
import android.view.Choreographer
import android.view.View
import android.view.WindowManager
import android.widget.ArrayAdapter
import android.widget.AdapterView
import android.widget.Button
import android.widget.CheckBox
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.ywwynm.everythingdone.model.ThingBackground
import com.ywwynm.everythingdone.views.recording.AudioCaptureEngine
import com.ywwynm.everythingdone.views.recording.AudioInputMode
import com.ywwynm.everythingdone.views.recording.fablesol.FableSolPerformanceMonitor
import com.ywwynm.everythingdone.views.recording.fablesol.WaveVisualizerFableSolHost
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import org.json.JSONObject

/** 可删除的 Debug 技术原型；不读写记事，不实现正式输入手势。 */
open class OfflineSpeechPrototypeActivity : Activity() {
    protected open val automaticPreload = true
    protected open val keepScreenBetweenProbes = false
    private val recognizer = SpeechPrototypeRecognizer()
    private lateinit var variant: Spinner
    private var preloadGeneration = 0
    private var recognizerReady = false
    private var loadingRecognizer = false
    private var probeControlled = false
    private var foreground = false
    private val main = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()
    private val destroyed = AtomicBoolean(false)
    private val memoryPending = AtomicBoolean(false)
    private lateinit var model: SpeechPrototypeModel
    private lateinit var root: LinearLayout
    private lateinit var modelStatus: TextView
    private lateinit var transcript: TextView
    private lateinit var provisional: TextView
    private lateinit var statistics: TextView
    private lateinit var stage: FrameLayout
    private lateinit var mode: Spinner
    private lateinit var threads: Spinner
    private lateinit var hdr: CheckBox
    private lateinit var download: Button
    private lateinit var importModel: Button
    private lateinit var start: Button
    private lateinit var stop: Button
    private lateinit var cancel: Button
    private lateinit var export: Button
    private lateinit var chooseWave: Button
    private lateinit var useMic: Button
    private lateinit var sourceStatus: TextView
    private var visualizer: WaveVisualizerFableSolHost? = null
    private var monitor: FableSolPerformanceMonitor? = null
    private var engine: AudioCaptureEngine? = null
    private var replay: SpeechPrototypeWave? = null
    private var selectedWave: File? = null
    private var waveHash = ""
    private lateinit var waveCache: File
    private var onProbeFinished: ((JSONObject) -> Unit)? = null
    private var probeDurationMs = 0L
    private var probeCancel = false
    private var session: SpeechPrototypeSession? = null
    private var metrics: SpeechPrototypeMetrics? = null
    private var preparing = false
    @Volatile private var active = false
    @Volatile private var capturing = false
    private var discarding = false
    private var generation = 0
    private var stopNs = 0L
    private var pendingReport = ""

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!active) return
            if ((metrics?.audioStartNs ?: 0L) > 0L) metrics?.uiFrame(frameTimeNanos)
            Choreographer.getInstance().postFrameCallback(this)
        }
    }
    private val tick = object : Runnable {
        override fun run() {
            if (!active) return
            val current = metrics ?: return
            statistics.text = current.summary()
            if (memoryPending.compareAndSet(false, true)) io.execute {
                try { current.sampleResources(getSystemService(POWER_SERVICE) as PowerManager) }
                finally { memoryPending.set(false) }
            }
            main.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        model = SpeechPrototypeModel(this)
        waveCache = File(cacheDir, "speech-prototype-${UUID.randomUUID()}").apply { mkdirs() }
        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(12), dp(16), dp(24)) }
        val scroll = ScrollView(this).apply { setBackgroundColor(Color.rgb(247, 248, 250)); addView(root) }
        ViewCompat.setOnApplyWindowInsetsListener(scroll) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        setContentView(scroll)
        label("离线语音 · 技术验证", 23f)
        label("X-ASR 中英混说 · 160／480 ms INT8 · sherpa-onnx 1.13.8\n模型准备可联网；识别仅在本机进行。不会创建记事或保存录音。", 14f)
        row { button(this, "语音组件设置") {
            startActivity(Intent(this@OfflineSpeechPrototypeActivity, com.ywwynm.everythingdone.activities.SpeechSettingsActivity::class.java))
        } }
        if (!com.ywwynm.everythingdone.speech.SpeechAssets.runtimeReady(this)) {
            label("请先进入语音组件设置，下载语音运行环境。", 14f)
        }
        modelStatus = label(if (model.isReady()) "模型已准备，可断网测试" else "请先下载或导入模型包（约 128 MiB）", 14f)
        row {
            download = button(this, "下载模型") { prepareModel(null) }
            importModel = button(this, "导入模型包") {
                startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE); type = "*/*"
                }, IMPORT_MODEL)
            }
        }
        variant = spinner(listOf("480 ms 模型", "160 ms 模型"))
        mode = spinner(listOf("仅识别", "仅 FableSol", "识别 + FableSol")).apply { setSelection(2) }
        threads = spinner(listOf("CPU 1 线程", "CPU 2 线程"))
        sourceStatus = label("输入：麦克风", 14f)
        row {
            chooseWave = button(this, "选择本地 WAV") {
                startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE); type = "*/*"
                }, IMPORT_WAVE)
            }
            useMic = button(this, "切回麦克风") { selectedWave = null; sourceStatus.text = "输入：麦克风" }
        }
        hdr = CheckBox(this).apply { text = "FableSol HDR（4 倍强度；默认 SDR）"; root.addView(this) }
        row {
            start = button(this, "开始测试") { requestStart() }
            stop = button(this, "停止并定稿") { endCapture(false) }
            cancel = button(this, "取消") { endCapture(true) }
        }
        stage = FrameLayout(this).apply { root.addView(this, LinearLayout.LayoutParams(-1, dp(216))) }
        label("已定稿", 14f)
        transcript = label("", 18f).apply { setTextIsSelectable(true); minHeight = dp(48) }
        provisional = label("尚未开始", 18f).apply { setTextColor(Color.rgb(46, 94, 163)); minHeight = dp(48) }
        statistics = label("运行后显示延迟、队列、内存和帧间隔。", 13f)
        row { export = button(this, "导出本次 JSON（含文字）") { exportReport() } }
        label("对照方法：固定线程数和 HDR 状态，分别运行三种模式。首字时间从采集开始计算，包含开口前的静音。GL 指标是提交间隔，不是屏幕呈现延迟。", 13f)
        label("试读：明天 review 一下 EverythingDone 的 PR，下午三点开 meeting。\n再连续说话 60 秒，并检查松手前的最后几个字。", 14f)
        label("代码／模型：sherpa-onnx 与 X-ASR（Apache-2.0）。完整许可和来源随 Debug assets 分发。", 12f)
        updateControls()
        val configurationChanged = object : AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (!probeControlled && automaticPreload && !active && !preparing) preload()
            }
        }
        variant.onItemSelectedListener = configurationChanged
        threads.onItemSelectedListener = configurationChanged
        mode.onItemSelectedListener = configurationChanged
    }

    private fun preload(done: ((String?) -> Unit)? = null) {
        val token = ++preloadGeneration
        model = SpeechPrototypeModel(this, SpeechPrototypeVariant.entries[variant.selectedItemPosition])
        recognizerReady = false
        loadingRecognizer = true
        updateControls()
        if (mode.selectedItemPosition == 1 || !model.isReady()) {
            recognizer.evict { main.post {
                if (token == preloadGeneration && !destroyed.get()) {
                    loadingRecognizer = false
                    modelStatus.text = if (mode.selectedItemPosition == 1) "仅运行 FableSol；识别器已释放" else "请下载或导入当前模型"
                    updateControls()
                    done?.invoke(if (mode.selectedItemPosition == 1) null else "当前模型未准备")
                }
            } }
            return
        }
        modelStatus.text = "正在预加载 ${model.variant.chunkMs} ms 识别器…"
        recognizer.preload(model, threads.selectedItemPosition + 1) { ready, error -> main.post {
            if (token == preloadGeneration && !destroyed.get()) {
                loadingRecognizer = false
                recognizerReady = ready != null
                modelStatus.text = error ?: "识别器已就绪 · 实例 ${ready!!.instance}\n校验 ${ready.verificationMs.toInt()} ms · 加载 ${ready.loadMs.toInt()} ms；本页连续输入复用"
                updateControls()
                done?.invoke(error)
            }
        } }
    }

    private fun requestStart() {
        if (selectedWave == null && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), MICROPHONE)
            return
        }
        startTest()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == MICROPHONE && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) startTest()
        else if (requestCode == MICROPHONE) modelStatus.text = "需要麦克风权限才能测试；可再次点击开始或前往系统设置授权"
    }

    private fun startTest() {
        if (active || preparing) return
        val useSpeech = mode.selectedItemPosition != 1
        val useAnimation = mode.selectedItemPosition != 0
        if (useSpeech && !model.isReady()) { modelStatus.text = "请先准备模型"; return }
        if (useSpeech && !Process.is64Bit() && android.os.Build.SUPPORTED_32_BIT_ABIS.firstOrNull() == "x86") {
            modelStatus.text = "原型未包含 32 位 x86 运行库，请使用 ARM 或 x86_64 环境"; return
        }
        active = true
        discarding = false
        stopNs = 0
        val token = ++generation
        val current = SpeechPrototypeMetrics(mode.selectedItem.toString(), threads.selectedItemPosition + 1, hdr.isChecked, model.variant)
        metrics = current
        current.source = if (selectedWave == null) "microphone" else "wav-sha256:$waveHash"
        transcript.text = ""
        provisional.text = if (useSpeech) "正在创建本次语音流…" else "正在准备输入…"
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        updateControls()
        main.post(tick)
        Choreographer.getInstance().postFrameCallback(frameCallback)
        val captureReady = {
            main.post {
                if (token == generation && active && !discarding && !destroyed.get()) {
                    beginCapture(current, useAnimation, token)
                }
            }
            Unit
        }
        if (useSpeech) {
            session = SpeechPrototypeSession(model, recognizer, current, captureReady,
                onText = { committed, pending, sessionFinal -> main.post {
                    if (token == generation && active && !discarding && !destroyed.get()) {
                        transcript.text = committed
                        provisional.text = pending
                        current.displayed(listOf(committed, pending).filter(String::isNotBlank).joinToString("\n"), pending.isEmpty())
                        if (sessionFinal && stopNs != 0L) current.finalizationMs = (System.nanoTime() - stopNs) / 1e6
                    }
                } },
                onFinished = { error, cancelled -> main.post {
                    if (token == generation && !destroyed.get()) finishTest(error, cancelled)
                } }
            ).also { it.start() }
        } else captureReady()
    }

    private fun beginCapture(current: SpeechPrototypeMetrics, useAnimation: Boolean, token: Int) {
        try {
            if (useAnimation) {
                val perf = FableSolPerformanceMonitor(this)
                monitor = perf
                perf.onPrototypeGlFrame = { interval, work -> if (active && current.audioStartNs > 0L) current.glFrame(interval, work) }
                val wave = WaveVisualizerFableSolHost(this).apply {
                    setThingBackground(ThingBackground.pure(Color.rgb(54, 120, 192)))
                    setContainerGravity(0f, 1f, 0f)
                    setPresentationAlpha(1f)
                    setHdrStrength(if (current.hdr) 4f else 1f)
                    setRecordingHdrActive(current.hdr)
                    setPerformanceMonitor(perf)
                    onGlFallback = { current.glFallback = true }
                }
                visualizer = wave
                stage.addView(wave, FrameLayout.LayoutParams(-1, -1))
                perf.start(window)
            }
            val sourceWave = selectedWave
            if (sourceWave != null) {
                current.inputRate = SpeechPrototypeWave.inspect(sourceWave).rate
                current.start()
                capturing = true
                provisional.text = "正在按原速输入 WAV（不经过扬声器）…"
                replay = SpeechPrototypeWave(applicationContext, sourceWave, current, session, visualizer) { error ->
                    main.post {
                        if (token == generation && active && !discarding) {
                            if (error == null) endCapture(false) else captureFailed(error)
                        }
                    }
                }.also { it.start() }
                scheduleProbeStop(token)
                updateControls()
                return
            }
            val capture = AudioCaptureEngine(applicationContext)
            engine = capture
            capture.fableSolAnalysisEnabled = useAnimation
            capture.setGravityTrackEnabled(false)
            val result = capture.configure(AudioInputMode.MICROPHONE, null)
            check(result.success) { result.error ?: "无法配置麦克风" }
            current.inputRate = result.sampleRate
            visualizer?.let(capture::linkFableSol)
            capture.listener = object : AudioCaptureEngine.Listener {
                override fun onSystemSilenceChanged(mode: AudioInputMode, silent: Boolean) = Unit
                override fun onRecordingSizeLimitReached(mode: AudioInputMode) = Unit
                override fun onCaptureFailure(mode: AudioInputMode, source: AudioCaptureEngine.CaptureSource, errorCode: Int) {
                    main.post { if (token == generation && active) captureFailed("麦克风采集失败：$source / $errorCode") }
                }
            }
            val decoder = session
            capture.pcmObserver = AudioCaptureEngine.PcmObserver { samples, count, rate ->
                current.receivedPcm()
                current.audioSamples += count
                decoder?.offer(samples, count, rate)
            }
            current.start()
            capturing = true
            check(capture.startListening()) { "无法启动麦克风，可能正被其他录音占用" }
            scheduleProbeStop(token)
            provisional.text = if (session == null) "FableSol 单独运行，不进行识别" else "请开始说话…"
            modelStatus.text = "识别器不发起网络请求；可在飞行模式下测试"
            updateControls()
        } catch (failure: Exception) {
            captureFailed(failure.message ?: "无法开始测试")
        }
    }

    private var captureError: String? = null
    private fun captureFailed(message: String) {
        captureError = message
        endCapture(true)
    }

    private fun endCapture(cancelled: Boolean) {
        if (!active) return
        if (stopNs == 0L) {
            stopNs = System.nanoTime()
            metrics?.audioEndNs = stopNs
        }
        discarding = discarding || cancelled
        // 先关闭生产者，再结束解码，保证尾部数据不会落在结束标记之后。
        engine?.release()
        engine = null
        replay?.stop()
        replay = null
        capturing = false
        if (discarding) stopVisuals()
        provisional.text = if (discarding) "已取消，正在释放本次语音流…" else "正在处理尾音并定稿…"
        metrics?.status = if (discarding) "取消中" else "收尾中"
        val decoder = session
        if (decoder == null) finishTest(null, discarding)
        else if (discarding) decoder.cancel() else decoder.finish()
        updateControls()
    }

    private fun finishTest(error: String?, cancelled: Boolean) {
        engine?.release()
        engine = null
        replay?.stop()
        replay = null
        capturing = false
        stopVisuals()
        val failure = captureError ?: error
        captureError = null
        val current = metrics
        current?.finish(failure ?: if (cancelled) "已取消" else "已完成")
        current?.let { statistics.text = it.summary() }
        if (failure != null) provisional.text = failure
        else if (cancelled) provisional.text = "已取消；已显示的文字仅用于本次诊断"
        else if (session != null) provisional.text = if (current?.transcript.isNullOrBlank()) "没有识别到文字" else "定稿完成"
        active = false
        session = null
        main.removeCallbacks(tick)
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        if (!keepScreenBetweenProbes) window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        updateControls()
        onProbeFinished?.also { onProbeFinished = null }?.invoke(current!!.report())
        if (foreground && automaticPreload && !probeControlled && !recognizerReady && !preparing) preload()
    }

    private fun stopVisuals() {
        visualizer?.setFrozen(true)
        visualizer?.setPerformanceMonitor(null)
        monitor?.onPrototypeGlFrame = null
        monitor?.stop()
        monitor = null
        stage.removeAllViews()
        visualizer = null
    }

    private fun prepareModel(uri: android.net.Uri?) {
        if (active || preparing) return
        preparing = true
        ++preloadGeneration
        recognizerReady = false
        loadingRecognizer = false
        updateControls()
        modelStatus.text = "正在准备模型…"
        val installingModel = model
        recognizer.evict {
            if (!destroyed.get()) io.execute {
                try {
                    val progress: (String) -> Unit = { value -> main.post { if (!destroyed.get()) modelStatus.text = value } }
                    if (uri == null) installingModel.download(destroyed::get, progress)
                    else contentResolver.openInputStream(uri)?.use { installingModel.install(it, destroyed::get, progress) }
                        ?: error("无法读取所选文件")
                } catch (failure: Exception) {
                    main.post { if (!destroyed.get()) modelStatus.text = "${failure.message}；可重新下载或导入官方原始包" }
                } finally {
                    main.post { if (!destroyed.get()) { preparing = false; if (foreground) preload() else updateControls() } }
                }
            }
        }
    }

    private fun exportReport() {
        if (active || preparing) return
        pendingReport = metrics?.report()?.toString(2) ?: return
        startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
            putExtra(Intent.EXTRA_TITLE, "speech-prototype-${System.currentTimeMillis()}.json")
        }, EXPORT_REPORT)
    }

    private fun importWave(uri: android.net.Uri) {
        preparing = true
        updateControls()
        sourceStatus.text = "正在检查 WAV…"
        io.execute {
            val destination = File(waveCache, "input.wav")
            val partial = File(waveCache, "input.part")
            try {
                val digest = MessageDigest.getInstance("SHA-256")
                var total = 0L
                contentResolver.openInputStream(uri)?.use { input ->
                    partial.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            check(!destroyed.get()) { "已取消" }
                            val count = input.read(buffer)
                            if (count < 0) break
                            total += count
                            check(total <= SpeechPrototypeWave.MAX_BYTES) { "WAV 不能超过 64 MiB" }
                            digest.update(buffer, 0, count)
                            output.write(buffer, 0, count)
                        }
                    }
                } ?: error("无法读取文件")
                val info = SpeechPrototypeWave.inspect(partial)
                check(!destroyed.get()) { "已取消" }
                check(partial.renameTo(destination)) { "无法保存 WAV 缓存" }
                val hash = digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
                main.post {
                    if (!destroyed.get()) {
                        selectedWave = destination; waveHash = hash
                        sourceStatus.text = "输入：本地 WAV · ${info.rate} Hz · ${info.channels} 声道\n三种模式请保持此文件不变；缓存会在关闭页面后清理。"
                    }
                }
            } catch (failure: Exception) {
                main.post { if (!destroyed.get()) sourceStatus.text = "${failure.message}；保留之前的输入来源" }
            } finally {
                partial.delete()
                if (destroyed.get()) waveCache.deleteRecursively()
                main.post { if (!destroyed.get()) { preparing = false; if (foreground) preload() else updateControls() } }
            }
        }
    }

    @Deprecated("Debug 原型沿用 Activity 文档选择回调")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data ?: return
        if (resultCode != RESULT_OK) return
        if (requestCode == IMPORT_MODEL) prepareModel(uri)
        if (requestCode == IMPORT_WAVE) importWave(uri)
        if (requestCode == EXPORT_REPORT) {
            val report = pendingReport
            io.execute {
                val message = try {
                    contentResolver.openOutputStream(uri, "wt")?.use { it.write(report.toByteArray(Charsets.UTF_8)) }
                        ?: error("无法写入所选位置")
                    "诊断已导出"
                } catch (error: Exception) { "导出失败：${error.message}" }
                main.post { if (!destroyed.get()) Toast.makeText(this, message, Toast.LENGTH_LONG).show() }
            }
        }
    }

    private fun updateControls() {
        val idle = !active && !preparing
        variant.isEnabled = idle; mode.isEnabled = idle; threads.isEnabled = idle; hdr.isEnabled = idle
        download.isEnabled = idle; importModel.isEnabled = idle
        start.isEnabled = idle && !loadingRecognizer && (mode.selectedItemPosition == 1 || recognizerReady)
        chooseWave.isEnabled = idle; useMic.isEnabled = idle
        stop.isEnabled = capturing; cancel.isEnabled = active && !discarding
        export.isEnabled = idle && metrics != null
    }

    override fun onPause() {
        foreground = false
        if (active) endCapture(true)
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        // 独立对照页自行持有模型，避免正式首页的缓存影响诊断内存与线程指标。
        com.ywwynm.everythingdone.speech.SpeechInput.memoryPressure()
        foreground = true
        if (automaticPreload && !probeControlled && !active && !preparing) preload()
    }

    override fun onStop() {
        ++preloadGeneration
        recognizerReady = false
        loadingRecognizer = false
        recognizer.evict()
        super.onStop()
    }

    override fun onDestroy() {
        destroyed.set(true)
        ++generation
        session?.cancel()
        recognizer.close()
        engine?.release()
        replay?.stop()
        stopVisuals()
        main.removeCallbacksAndMessages(null)
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        io.shutdownNow()
        waveCache.deleteRecursively()
        super.onDestroy()
    }

    /** 供内部探针调用；正常 Activity 批次入口另外限制为 WAV，不接受外部自动录音。 */
    internal fun runProbe(file: File?, hash: String, modeIndex: Int, numThreads: Int,
                          durationMs: Long, cancelled: Boolean, chunkMs: Int = 480, done: (JSONObject) -> Unit) {
        check(!active && !preparing)
        probeControlled = true
        selectedWave = file
        waveHash = hash
        sourceStatus.text = if (file == null) "输入：麦克风" else "输入：本地 WAV · ${file.name}"
        mode.setSelection(modeIndex)
        threads.setSelection(numThreads - 1)
        variant.setSelection(SpeechPrototypeVariant.entries.indexOfFirst { it.chunkMs == chunkMs }.also { check(it >= 0) })
        hdr.isChecked = false
        probeDurationMs = durationMs
        probeCancel = cancelled
        onProbeFinished = done
        preload { error ->
            if (error == null) startTest()
            else { onProbeFinished = null; done(JSONObject().put("status", error)) }
        }
    }

    private fun scheduleProbeStop(token: Int) {
        if (probeDurationMs <= 0) return
        main.postDelayed({ if (token == generation && active && capturing) endCapture(probeCancel) }, probeDurationMs)
    }

    internal fun probeLifecycleSnapshot() = JSONObject()
        .put("active", active).put("capturing", capturing)
        .put("engineReleased", engine == null).put("decoderReleased", session == null)
        .put("replayReleased", replay == null).put("visualizerReleased", visualizer == null)
        .put("residentRecognizerInstance", recognizer.instance)
        .put("recognizerCreations", recognizer.creations).put("recognizerReleases", recognizer.releases)
        .put("transcript", metrics?.transcript ?: "")

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun label(value: String, size: Float) = TextView(this).apply {
        text = value; textSize = size; setTextColor(Color.rgb(30, 35, 42)); setPadding(0, dp(6), 0, dp(6)); root.addView(this)
    }
    private fun row(block: LinearLayout.() -> Unit) {
        LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; root.addView(this); block() }
    }
    private fun button(row: LinearLayout, title: String, click: () -> Unit) = Button(this).apply {
        text = title; textSize = 13f; isAllCaps = false
        row.addView(this, LinearLayout.LayoutParams(0, -2, 1f)); setOnClickListener { click() }
    }
    private fun spinner(values: List<String>) = Spinner(this).apply {
        adapter = ArrayAdapter(this@OfflineSpeechPrototypeActivity, android.R.layout.simple_spinner_dropdown_item, values)
        root.addView(this, LinearLayout.LayoutParams(-1, dp(48)))
    }

    companion object {
        private const val MICROPHONE = 1
        private const val IMPORT_MODEL = 2
        private const val EXPORT_REPORT = 3
        private const val IMPORT_WAVE = 4
    }
}
