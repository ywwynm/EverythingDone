package com.ywwynm.everythingdone.views.recording.fablesol

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.opengl.GLES30
import android.os.SystemClock
import android.util.TypedValue
import com.ywwynm.everythingdone.BuildConfig
import com.ywwynm.everythingdone.R
import com.ywwynm.everythingdone.model.ThingBackground
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 最终呈现的接管点。屏上不装（走渲染器自己的 present），离线导出装上把场景合成进画框、
 * 套传递函数并写进编码器 input surface 的实现。
 */
internal interface ScenePresenter {
    fun present(
        sceneTextureId: Int,
        sceneWidthPx: Int,
        sceneHeightPx: Int,
        sceneLinear: Boolean,
        hdrHeadroom: Float
    )
}

/** Stage 1 连续水面 GLES 渲染器。Simulation、采样与 GL 调用都只在独立 GL 线程执行。 */
internal class FableSolGlRenderer(context: Context, private val density: Double) {

    /** 调试回归按需读取当前已绘制帧；正常运行不安装观察器。 */
    @Volatile internal var presentationObserver: ((FableSolGlRenderer) -> Unit)? = null
    /** Debug 对照可强制重画环境，核对缓存的画面与整帧收益。 */
    internal var forceRedrawEnvironmentForTest = false

    data class Timing(
        val drainNs: Long,
        val physicsNs: Long,
        val buildNs: Long,
        val drawNs: Long,
        val physicsSubsteps: Int,
        val boundaryLayers: Int,
        val boundaryNs: Long,
        val waveNs: Long,
        val surfaceNs: Long,
        val composeNs: Long,
        // build 内部分解（2026-07-21 帧率排查）：定位 build 段耗时落在哪一块。
        val sampleNs: Long,
        val vertexNs: Long,
        val sheenNs: Long,
        val colorNs: Long,
        val opticsNs: Long,
        // 2026-07-25 掉帧排查：银丝法向距离场与星芒 CPU 扫描单列，定位新特效成本。
        val rimNs: Long,
        val starNs: Long,
        val audioFrames: Int,
        val audioEvents: Int,
        val packetCount: Int,
        val repairRows: Int,
        // sample() 内部四段：串行预备 / 方向场累加 / 合成与 fairing / 纵深梯度。
        val samplePrepNs: Long,
        val sampleFieldNs: Long,
        val sampleLimitNs: Long,
        val sampleFairNs: Long,
        val sampleSlopeNs: Long
    )

    private data class BackgroundSnapshot(
        val color: Int,
        val endColor: Int,
        val gradient: Boolean,
        val orientation: ThingBackground.Orientation
    )

    private data class MaterialColorKey(
        val color: Int,
        val endColor: Int,
        val gradient: Boolean
    )

    private val assets = context.assets
    // 持久化调参覆盖必须在 sim/mapper 构造前套用，二者与渲染共享同一 params 实例。
    private val params = FableSolParams().also { FableSolTuning.applyStored(context, it) }
    private var mapper by FableSolMutableLazy { FableSolFeatureMapper(params) }
    private var sim by FableSolMutableLazy { mapper.createSimulation() }
    private val homeSessionResetPending = java.util.concurrent.atomic.AtomicBoolean()
    private val inputLock = Any()
    private val audioInbox = FableSolAnalysisBatchInbox()
    private val pendingTuning = HashMap<String, Double>()

    // 重型模拟、星光和网格只在首次 GL 使用时初始化，不挤占弹窗构造与触摸反馈。
    // build 段的分解计时与本帧消费的音频 hop 数（2026-07-21 帧率排查仪表）。
    private var perfSampleNs = 0L
    private var perfVertexNs = 0L
    private var perfSheenNs = 0L
    private var perfColorNs = 0L
    private var perfOpticsNs = 0L
    private var perfRimNs = 0L
    private var perfStarNs = 0L
    private var perfAudioFrames = 0
    private var perfAudioEvents = 0
    /** 投影单调修复触发的行数；顶点填充在行并行区内，故用原子计数。 */
    private val perfRepairRows = AtomicInteger(0)
    // 颜色过渡（调参 Dialog 换色）：UI 线程投递目标，GL 线程消费推进。
    @Volatile private var pendingTransitionTarget: BackgroundSnapshot? = null
    private var transitionFrom: BackgroundSnapshot? = null
    private var transitionTo: BackgroundSnapshot? = null
    private var transitionStartMs = 0L
    private var transitionEased = 0f
    private var lastFillBottom = 0.0
    // 预览取景：内容沿屏幕 y 的平移（px，负 = 上移；旋转在 CPU 侧补偿）与
    // 底部两角半径覆盖（<0 = 与顶部一致）。默认零/负一 = 录音界面原样。
    @Volatile private var contentOffsetYPx = 0f
    private var appliedContentOffsetYPx = Float.NaN
    @Volatile private var bottomCornerRadiusPx = -1f
    // 暂停冻结（与 Python canvas 同语义）：不推进模拟与音频泵，渲染循环
    // 照跑——冻结画面上调参、换色、HDR 切换仍逐帧实时生效。
    @Volatile private var simulationPaused = false
    @Volatile private var frozen = false
    private var surfaceComposed = false
    /** 调参冻结与完全冻结在"运动是否推进"上同义；两者任一成立即停。 */
    private val motionPaused: Boolean get() = simulationPaused || frozen
    private val gravityInbox = FableSolGravityInbox()
    private val gravityScratch = FloatArray(3)
    private var consumedGravitySequence = 0
    private var gravitySeeded = false
    @Volatile private var homeTiltSession: FableSolHomeTiltSession? = null
    private val homeTiltState = FableSolHomeTiltState()
    private var lastAudioElapsed = 0L
    private var lastFrameTimeNanos = 0L
    @Volatile private var background = BackgroundSnapshot(
        Color.parseColor("#F02A4B"),
        Color.parseColor("#F02A4B"),
        false,
        ThingBackground.Orientation.T_B
    )

    private val environmentBase = run {
        val value = TypedValue()
        if (context.theme.resolveAttribute(android.R.attr.colorBackground, value, true) &&
            value.type in TypedValue.TYPE_FIRST_COLOR_INT..TypedValue.TYPE_LAST_COLOR_INT
        ) FableSolColor.fromColor(value.data) else intArrayOf(255, 255, 255)
    }
    private val presentationBackdrop = FloatArray(3) { environmentBase[it] / 255f }
    private val cornerRadiusPx = context.resources.getDimension(
        R.dimen.app_chrome_dialog_popup_corner_radius
    )

    private var width = 1
    private var height = 1
    private lateinit var environmentProgram: FableSolGlProgram
    private lateinit var waterProgram: FableSolGlProgram
    private lateinit var opticalProgram: FableSolGlProgram
    private lateinit var presentationProgram: FableSolGlProgram
    private var vertexBufferId = 0
    private var frontBufferId = 0
    private var indexBufferId = 0
    private var opticalBufferId = 0
    private var vertexArrayId = 0
    private var waterVaoId = 0
    private var frontVaoId = 0
    private var opticalVaoId = 0
    private var sceneFramebufferId = 0
    private var sceneTextureId = 0
    private var preWaterFramebufferId = 0
    private var preWaterTextureId = 0
    // 场景几何画进多重采样 renderbuffer，再 resolve 进单采样 sceneTexture 供折射/present 采样。
    // 只解决九层弯曲界线、水天轮廓和光学几何的覆盖锯齿；材质与颜色仍逐像素一次计算。
    private var sceneMsaaFramebufferId = 0
    private var sceneMsaaRenderbufferId = 0
    private var sceneSamples = 1
    private var sceneTargetWidth = 0
    private var sceneTargetHeight = 0
    private val indexBufferState = FableSolGlIndexBufferState()
    @Volatile private var presentationAlpha = PREPARED_PRESENTATION_ALPHA
    @Volatile private var overlayMode = false
    @Volatile private var hdrRecordingRequested = false
    @Volatile private var displayHdrSdrRatio = 1f
    // 用户 HDR 强度（D204）：1.0=关，3.6=峰值表标定档，默认=上限 9.6；只缩放超白增量。
    @Volatile private var hdrStrength = FableSolHdrPolicy.DEFAULT_STRENGTH
    private val hdrTransition = FableSolHdrTransition()
    private var screenOutput = FableSolScreenOutput.SDR
    private var lastPresentedTextureId = 0
    private var preparedSceneBackground: BackgroundSnapshot? = null
    private val pqStrengthTransition = FableSolPqStrengthTransition()
    private var sceneLinear = false
    private var hdrContentEnabled = false
    @Volatile private var scenePresenter: ScenePresenter? = null
    @Volatile private var offlineTimebase = false
    @Volatile private var offlineFixedDt = 0.0
    private var hdrGain = 0f
    private var hdrHeadroom = 1f
    private var hdrExcessScale = 1f
    private val scaledTransmissionPeaks = FloatArray(FableSolSpec.N_LAYERS)
    private var uploadedTransmissionScale = Float.NaN

    private val sourceIndex = IntArray(FableSolSpec.N_POINTS)
    private val sourceFraction = DoubleArray(FableSolSpec.N_POINTS)
    private val sourceUDp = DoubleArray(FableSolSpec.N_POINTS)
    private val hermiteWeights by lazy(LazyThreadSafetyMode.NONE) { FableSolHermiteWeightTable(FableSolSpec.N_POINTS) }
    private val layerMeans = DoubleArray(FableSolSpec.N_LAYERS)
    private val layerMeanTangents = DoubleArray(FableSolSpec.N_LAYERS)
    private val sheenSlopeX by lazy(LazyThreadSafetyMode.NONE) {
        FloatArray(FableSolContinuousSurface.Z_ROWS * FableSolSpec.N_POINTS)
    }
    private val sheenSlopeZ by lazy(LazyThreadSafetyMode.NONE) {
        FloatArray(FableSolContinuousSurface.Z_ROWS * FableSolSpec.N_POINTS)
    }
    // 投影 X 先保留 Double 精度，逐行求唯一收回比例后再写入 Float 顶点；
    // 数组按最大列数预分配，稳态零分配。
    private val projectedX by lazy(LazyThreadSafetyMode.NONE) {
        DoubleArray(FableSolContinuousSurface.Z_ROWS * FableSolSpec.N_POINTS)
    }
    // D151 厚度透光：逐锚层轮廓均值 y（物理 px，未旋转），供 uLayerMeanYPx。
    private val layerMeanYPx = FloatArray(FableSolSpec.N_LAYERS)
    // D156 v17 银丝太阳柱：row 0 可见跨度（本地 px），供 shader 换算 x01。
    private var crestRimX0Px = 0f
    private var crestRimSpanPx = 1f
    // 两路 sheen 共派发（C6）后必须各持一份 scratch，否则行体内两路会互相踩踏。
    private val sheenSlopeScratchX by lazy(LazyThreadSafetyMode.NONE) {
        FloatArray(FableSolContinuousSurface.Z_ROWS * FableSolSpec.N_POINTS)
    }
    private val sheenSlopeScratchZ by lazy(LazyThreadSafetyMode.NONE) {
        FloatArray(FableSolContinuousSurface.Z_ROWS * FableSolSpec.N_POINTS)
    }
    private val vertexData by lazy(LazyThreadSafetyMode.NONE) {
        FloatArray(FableSolContinuousSurface.Z_ROWS * FableSolSpec.N_POINTS *
            FableSolGlMeshLayout.COMPONENTS_PER_VERTEX)
    }
    private val frontData by lazy(LazyThreadSafetyMode.NONE) {
        FloatArray(FableSolSpec.N_POINTS * 2 * FableSolGlMeshLayout.COMPONENTS_PER_VERTEX)
    }
    private val vertexUpload by lazy(LazyThreadSafetyMode.NONE) {
        ByteBuffer.allocateDirect(vertexData.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer()
    }
    private val frontUpload by lazy(LazyThreadSafetyMode.NONE) {
        ByteBuffer.allocateDirect(frontData.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer()
    }
    private val optics by lazy(LazyThreadSafetyMode.NONE) { FableSolGlOptics(density) }
    private val opticalUpload by lazy(LazyThreadSafetyMode.NONE) {
        ByteBuffer.allocateDirect(optics.vertices.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer()
    }
    // 人眼眩光（D206~D209）：CPU 星光轨迹 + present 前 PSF pass。
    private var starField by FableSolMutableLazy { FableSolStarField(density) }
    private val glarePass by lazy(LazyThreadSafetyMode.NONE) { FableSolGlarePass(context.assets) }
    private val layerStart = FloatArray(FableSolSpec.N_LAYERS * 3)
    private val layerStop1 = FloatArray(FableSolSpec.N_LAYERS * 3)
    private val layerStop2 = FloatArray(FableSolSpec.N_LAYERS * 3)
    private val layerEnd = FloatArray(FableSolSpec.N_LAYERS * 3)
    private val layerSubsurfaceStart = FloatArray(FableSolSpec.N_LAYERS * 3)
    private val layerSubsurfaceStop1 = FloatArray(FableSolSpec.N_LAYERS * 3)
    private val layerSubsurfaceStop2 = FloatArray(FableSolSpec.N_LAYERS * 3)
    private val layerSubsurfaceEnd = FloatArray(FableSolSpec.N_LAYERS * 3)
    private val layerStartRgb = Array(FableSolSpec.N_LAYERS) { IntArray(3) }
    private val layerStop1Rgb = Array(FableSolSpec.N_LAYERS) { IntArray(3) }
    private val layerStop2Rgb = Array(FableSolSpec.N_LAYERS) { IntArray(3) }
    private val layerEndRgb = Array(FableSolSpec.N_LAYERS) { IntArray(3) }
    private val layerAlpha = FloatArray(FableSolSpec.N_LAYERS)
    private val interfaceWeightStart = FloatArray(FableSolSpec.N_LAYERS)
    private val interfaceWeightStop1 = FloatArray(FableSolSpec.N_LAYERS)
    private val interfaceWeightStop2 = FloatArray(FableSolSpec.N_LAYERS)
    private val interfaceWeightEnd = FloatArray(FableSolSpec.N_LAYERS)
    private val layerGradientOrigin = FloatArray(FableSolSpec.N_LAYERS * 2)
    private val layerGradientDirection = FloatArray(FableSolSpec.N_LAYERS * 2)
    private val layerGradientDenominator = FloatArray(FableSolSpec.N_LAYERS)
    private val environmentTop = FloatArray(3)
    private val environmentHorizon = FloatArray(3)
    private val environmentBottom = FloatArray(3)
    private val environmentHorizonRgb = IntArray(3)
    private var columns = 0
    private var vertexFloatCount = 0
    private var frontFloatCount = 0
    private var opticalFloatCount = 0
    private var rotationRad = 0f
    private var viewElevationRad = 0f
    private var materialColorKey: MaterialColorKey? = null
    private var framesUntilGlErrorCheck = GL_ERROR_CHECK_INTERVAL_FRAMES
    private var environmentUniformsDirty = true
    private var preWaterEnvironmentValid = false
    private var waterMaterialUniformsDirty = true
    // 每帧上传光学顶点后置位；帧内全层共享的光学 uniform 只在首个光学层上传。
    private var opticalUniformsDirty = true

    /**
     * [linearScene] = 场景以线性光合成、并允许超过 SDR reference white 的值。
     *
     * 屏上由 EGL 是否建成 HDR 输出（scRGB 或兼容 PQ）决定；**离线导出自行决定**，与任何显示器
     * 无关（fablesol-video-export D5）——超白值算不算得出来只取决于 `GL_RGBA16F` 能否
     * 渲染，而那是 GL 能力，不是显示能力。
     */
    fun initialize(linearScene: Boolean) {
        sceneLinear = linearScene
        hdrContentEnabled = linearScene
        hdrGain = 0f
        hdrHeadroom = 1f
        hdrTransition.reset()
        pqStrengthTransition.reset()
        // EGL 上下文重建：眩光 pass 的 GL 名字已随旧上下文失效。
        // 程序重建后 uniform 全部丢失；置 NaN 强制首帧重传透射峰值表。
        uploadedTransmissionScale = Float.NaN
        materialColorKey = null
        framesUntilGlErrorCheck = GL_ERROR_CHECK_INTERVAL_FRAMES
        environmentUniformsDirty = true
        waterMaterialUniformsDirty = true
        environmentProgram = FableSolGlProgram(
            assets,
            "fablesol/glsl/fullscreen.vert",
            "fablesol/glsl/environment.frag"
        )
        waterProgram = FableSolGlProgram(
            assets,
            "fablesol/glsl/water.vert",
            "fablesol/glsl/water.frag"
        )
        opticalProgram = FableSolGlProgram(
            assets,
            "fablesol/glsl/optical.vert",
            "fablesol/glsl/optical.frag"
        )
        presentationProgram = FableSolGlProgram(
            assets,
            "fablesol/glsl/fullscreen.vert",
            "fablesol/glsl/present.frag"
        )
        waterProgram.use()
        uploadStaticWaterUniforms()
        // 眩光 program 随场景 program 一起预编译（消除首星帧卡顿，D214）。
        glarePass.invalidateGlObjects()
        glarePass.prewarm()
        val buffers = IntArray(4)
        GLES30.glGenBuffers(4, buffers, 0)
        vertexBufferId = buffers[0]
        frontBufferId = buffers[1]
        indexBufferId = buffers[2]
        opticalBufferId = buffers[3]
        val arrays = IntArray(4)
        GLES30.glGenVertexArrays(4, arrays, 0)
        vertexArrayId = arrays[0]
        waterVaoId = arrays[1]
        frontVaoId = arrays[2]
        opticalVaoId = arrays[3]
        // 顶点布局各自捕获进专属 VAO：绘制循环内只需 glBindVertexArray 一次切换，
        // 不再逐组重设 5~6 个 attrib pointer（布局与既有完全一致）。
        GLES30.glBindVertexArray(waterVaoId)
        specifyWaterVertexLayout(vertexBufferId)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, indexBufferId)
        GLES30.glBindVertexArray(frontVaoId)
        specifyWaterVertexLayout(frontBufferId)
        GLES30.glBindVertexArray(opticalVaoId)
        specifyOpticalVertexLayout()
        // vertexArrayId 保持零 attrib，供全屏三角形的环境/呈现 pass 使用。
        GLES30.glBindVertexArray(vertexArrayId)
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glDisable(GLES30.GL_BLEND)
        checkGl("initialize")
    }

    fun resize(width: Int, height: Int) {
        this.width = max(width, 1)
        this.height = max(height, 1)
        appliedContentOffsetYPx = contentOffsetYPx
        sim.setRenderViewportDp(this.width / density, this.height / density, overlayMode, appliedContentOffsetYPx / density)
        // 冻结预备期间也可能发生布局变化；下一帧按新世界坐标重合成，不能留用旧网格高度。
        if (overlayMode) surfaceComposed = false
        ensureSceneTargets(this.width, this.height)
        GLES30.glViewport(0, 0, this.width, this.height)
    }

    fun setPresentationAlpha(alpha: Float) {
        presentationAlpha = alpha.coerceIn(0f, 1f)
    }
    fun setOverlayMode(enabled: Boolean) { overlayMode = enabled }

    fun setHdrRecordingRequested(requested: Boolean) {
        hdrRecordingRequested = requested
    }

    fun setDisplayHdrSdrRatio(ratio: Float) {
        displayHdrSdrRatio = ratio
    }

    /** 只由屏幕 EGL 会话设置；离线导出继续使用独立的 ScenePresenter。 */
    fun setScreenOutput(output: FableSolScreenOutput) {
        screenOutput = output
    }

    fun setHdrStrength(strength: Float) {
        hdrStrength = strength.coerceIn(
            FableSolHdrPolicy.STRENGTH_OFF,
            FableSolHdrPolicy.MAX_STRENGTH
        )
    }

    fun isHdrContentEnabled(): Boolean = hdrContentEnabled

    /**
     * 接管最终呈现。为 null 时走屏上的 [presentScene]（输出到默认 framebuffer）；
     * 离线导出装上自己的实现，把场景纹理合成进画框再编码。
     */
    internal fun setScenePresenter(presenter: ScenePresenter?) {
        scenePresenter = presenter
    }

    /**
     * 离线时基：`now` 改由 [render] 的 frameTimeNanos 推出，不读挂钟。
     *
     * 必须这么做——[drainAndApply] 用 `now - lastAudioElapsed > IDLE_SILENCE_MS` 判静默，
     * 而导出的挂钟推进速度与音频时间无关（120fps 导出比实时还慢），沿用挂钟会在两个音频
     * hop 之间误判成静默并调用 `applySilence`。
     */
    internal fun setOfflineTimebase(enabled: Boolean) {
        offlineTimebase = enabled
    }

    /**
     * 预置上一帧的时间戳，使**第一帧的 dt 也等于导出步长**。
     *
     * 不预置的话 `lastFrameTimeNanos == 0` 会走 [TARGET_FRAME_SECONDS]（1/60）分支：
     * 120fps 导出的首帧会多推进一个物理子步，之后整段一直领先半步。
     */
    internal fun primeFrameTime(nanos: Long) {
        lastFrameTimeNanos = nanos
    }

    /**
     * 离线导出的**精确**步长（秒）；<= 0 表示仍按时间戳差推 dt。
     *
     * 必须有这一条：帧时间戳是整数纳秒，`1e9/120` 截断后每帧比 [FableSolSpec.PHYSICS_DT]
     * 少约 0.33ns，定步长累加器于是给出 `0,1,2,0,1,2…` 的子步序列——平均速度对，但相邻帧
     * 要么原地不动要么跳两步，"120fps 每帧正好一个物理步"根本不成立。直接下发有理数步长
     * 后，120fps 恒 1 步、60fps 恒 2 步。
     */
    internal fun setOfflineFixedDt(seconds: Double) {
        offlineFixedDt = seconds
    }

    /**
     * 导出的 HDR 亮度基准：直接钉在用户强度档，且增益从第一帧就是满的。
     *
     * 与屏上不同，这里不存在"显示器当前余量"这个概念——文件的 headroom 是文件自己的属性，
     * 还原交给播放端（fablesol-video-export D5）。
     */
    internal fun primeHdrForExport(strength: Float) {
        val value = strength.coerceIn(
            FableSolHdrPolicy.STRENGTH_OFF,
            FableSolHdrPolicy.MAX_STRENGTH
        )
        hdrStrength = value
        displayHdrSdrRatio = value
        hdrRecordingRequested = true
        hdrHeadroom = if (hdrContentEnabled) value else 1f
        hdrExcessScale = FableSolHdrPolicy.excessScale(value)
        hdrTransition.snapTo(if (hdrContentEnabled && value > 1f) 1f else 0f)
        hdrGain = hdrTransition.value
    }

    fun setThingBackground(background: ThingBackground) {
        this.background = BackgroundSnapshot(
            background.color,
            background.endColor,
            background.mode == ThingBackground.Mode.GRADIENT,
            background.orientation
        )
    }

    /**
     * 渐变切换到新配色（调参 Dialog 换色）：新颜色的水体从右缘涌入、软带边界
     * 左推、最终完全替代；进行中再次调用会以当前插值色为起点接力，无跳变。
     */
    fun beginBackgroundTransition(background: ThingBackground) {
        pendingTransitionTarget = BackgroundSnapshot(
            background.color,
            background.endColor,
            background.mode == ThingBackground.Mode.GRADIENT,
            background.orientation
        )
    }

    /** 预览取景：内容整体沿屏幕 y 平移（dp，负 = 上移）。只影响构图，不动物理。 */
    fun setContentVerticalOffsetDp(offsetDp: Float) {
        contentOffsetYPx = (offsetDp * density).toFloat()
    }

    /** 底部两角半径覆盖（px；<0 恢复与顶部一致）。 */
    fun setBottomCornerRadiusPx(radiusPx: Float) {
        bottomCornerRadiusPx = radiusPx
    }

    /** 暂停冻结：模拟与音频泵停住、画面静止，渲染照跑（调参实时可见）。 */
    fun setSimulationPaused(paused: Boolean) {
        simulationPaused = paused
    }

    /**
     * 完全冻结（导出进度对话框在前台）：运动一侧与 [setSimulationPaused] 同语义，但帧循环
     * 由 [FableSolGlRenderThread] 一并停掉，因此 buildFrame / drawFrame 也不再发生。
     *
     * 与调参那个冻结是两个独立开关。两者实际不会同时出现（调参在设置页，导出对话框在详情页），
     * 但也不能合并成一个字段：那样解除其中一个会把另一个一起解除。
     */
    fun setFrozen(value: Boolean) {
        frozen = value
    }

    /**
     * 解冻后的第一帧不能拿"冻结前那一帧"当时间锚：那样 dt 等于整段冻结时长，被
     * [MAX_DT_SECONDS] 夹住之后仍是常规步长的 6 倍，会看到一次可见的跳变。归零后
     * [render] 走 [TARGET_FRAME_SECONDS] 分支，恢复的第一帧与常规帧无异。
     */
    fun resetFrameTimeAnchor() {
        lastFrameTimeNanos = 0L
    }

    fun setGravity(x: Float, y: Float, z: Float) {
        gravityInbox.offer(x, y, z)
    }

    fun setHomeTiltSession(session: FableSolHomeTiltSession) { homeTiltSession = session }

    fun homeTiltNeedsFrame(): Boolean = homeTiltState.needsFrame(homeTiltSession)

    private fun applyGravity(frameTimeNanos: Long) {
        val home = homeTiltSession?.takeUnless { it.closed }
        if (home != null) {
            if (homeTiltState.apply(sim, home, frameTimeNanos, motionPaused)) surfaceComposed = false
        } else if (!motionPaused || !surfaceComposed) applyLatestGravity()
    }

    fun onAudioFrames(frames: List<FableSolFeatureFrame>, events: List<FableSolEvent>) {
        audioInbox.offer(frames, events)
    }

    fun clearPendingAudio() {
        audioInbox.clear()
    }

    /** 首页退出后在屏幕外准备下一轮；不改变普通冻结／恢复的连续播放语义。 */
    fun resetHomeSession() {
        clearPendingAudio()
        homeSessionResetPending.set(true)
    }

    /** 只在 GL 线程替换声音、浪形、倾斜回弹和星光历史，保留 EGL、程序及全部 GPU 缓冲。 */
    private fun applyHomeSessionReset() {
        if (!homeSessionResetPending.getAndSet(false)) return
        clearPendingAudio()
        mapper = FableSolFeatureMapper(params)
        sim = mapper.createSimulation().also {
            it.setRenderViewportDp(width / density, height / density, overlayMode, contentOffsetYPx / density)
        }
        starField = FableSolStarField(density)
        lastAudioElapsed = 0L
        lastFrameTimeNanos = 0L
        consumedGravitySequence = 0
        gravitySeeded = false
        homeTiltState.reset()
        appliedContentOffsetYPx = contentOffsetYPx
        surfaceComposed = false
        preparedSceneBackground = null
        lastPresentedTextureId = 0
    }

    /** 运行时调参（UI 线程调用）：入待应用表，渲染帧起始在 GL 线程统一写入 params。 */
    fun setTuningValue(key: String, value: Double) {
        synchronized(inputLock) { pendingTuning[key] = value }
    }

    fun render(frameTimeNanos: Long, beforePresentation: (() -> Unit)? = null): Timing {
        applyHomeSessionReset()
        val renderingBackground = background
        if (overlayMode && appliedContentOffsetYPx != contentOffsetYPx) {
            appliedContentOffsetYPx = contentOffsetYPx
            sim.setRenderViewportDp(width / density, height / density, true, appliedContentOffsetYPx / density)
            surfaceComposed = false
        }
        val drainStart = SystemClock.elapsedRealtimeNanos()
        val now = if (offlineTimebase) {
            frameTimeNanos / 1_000_000L
        } else {
            SystemClock.elapsedRealtime()
        }
        drainAndApply(now)
        applyGravity(frameTimeNanos)
        advanceColorTransition(now)
        val physicsStart = SystemClock.elapsedRealtimeNanos()
        var dt = when {
            offlineFixedDt > 0.0 -> offlineFixedDt
            lastFrameTimeNanos == 0L -> TARGET_FRAME_SECONDS
            else -> (frameTimeNanos - lastFrameTimeNanos) / 1_000_000_000.0
        }
        lastFrameTimeNanos = frameTimeNanos
        if (dt <= 0.0) dt = TARGET_FRAME_SECONDS
        val boundedDt = dt.coerceAtMost(MAX_DT_SECONDS)
        // 帧内一致地读一次用户强度：headroom 上限、增量倍率同源。
        val pq = screenOutput == FableSolScreenOutput.PQ
        val strength = if (pq) pqStrengthTransition.update(hdrStrength, boundedDt.toFloat()) else hdrStrength
        hdrHeadroom = if (hdrContentEnabled) {
            FableSolHdrPolicy.advanceHeadroom(
                hdrHeadroom,
                if (pq) FableSolDisplayPolicy.contentHeadroom(true, displayHdrSdrRatio) else displayHdrSdrRatio,
                strength,
                boundedDt.toFloat()
            )
        } else {
            1f
        }
        hdrExcessScale = FableSolHdrPolicy.excessScale(strength)
        hdrGain = hdrTransition.update(
            hdrContentEnabled && hdrRecordingRequested && hdrHeadroom > 1f,
            boundedDt.toFloat()
        )
        if (!motionPaused) {
            sim.update(boundedDt)
            surfaceComposed = true
        } else if (!surfaceComposed) {
            // 初次显示可能已经被粒子交接冻结。仍需合成零时刻水面，不能把尚未
            // 填入基准水位的 heights 当作首帧；零步长不推进物理或音频时间。
            sim.update(0.0)
            surfaceComposed = true
        }
        val buildStart = SystemClock.elapsedRealtimeNanos()
        buildFrame()
        val drawStart = SystemClock.elapsedRealtimeNanos()
        drawFrame(beforePresentation)
        preparedSceneBackground = renderingBackground.takeIf { it == background && transitionTo == null }
        val drawEnd = SystemClock.elapsedRealtimeNanos()
        if (BuildConfig.DEBUG) presentationObserver?.invoke(this)
        return Timing(
            physicsStart - drainStart,
            buildStart - physicsStart,
            drawStart - buildStart,
            drawEnd - drawStart,
            sim.perfSubsteps,
            sim.perfBoundaryLayers,
            sim.perfBoundaryNs,
            sim.perfWaveNs,
            sim.perfSurfaceNs,
            sim.perfComposeNs,
            perfSampleNs,
            perfVertexNs,
            perfSheenNs,
            perfColorNs,
            perfOpticsNs,
            perfRimNs,
            perfStarNs,
            perfAudioFrames,
            perfAudioEvents,
            sim.surface2d.perfPacketCount,
            perfRepairRows.get() + sim.surface2d.perfWorldRepairRows,
            sim.surface2d.perfPrepNs,
            sim.surface2d.perfFieldNs,
            sim.surface2d.perfLimitNs,
            sim.surface2d.perfFairNs,
            sim.surface2d.perfSlopeNs
        )
    }

    fun release() {
        if (::environmentProgram.isInitialized) environmentProgram.release()
        if (::waterProgram.isInitialized) waterProgram.release()
        if (::opticalProgram.isInitialized) opticalProgram.release()
        if (::presentationProgram.isInitialized) presentationProgram.release()
        glarePass.release()
        if (vertexBufferId != 0) {
            GLES30.glDeleteBuffers(
                4,
                intArrayOf(vertexBufferId, frontBufferId, indexBufferId, opticalBufferId),
                0
            )
        }
        if (vertexArrayId != 0) {
            GLES30.glDeleteVertexArrays(
                4,
                intArrayOf(vertexArrayId, waterVaoId, frontVaoId, opticalVaoId),
                0
            )
        }
        releaseSceneTargets()
        vertexBufferId = 0
        frontBufferId = 0
        indexBufferId = 0
        opticalBufferId = 0
        vertexArrayId = 0
        waterVaoId = 0
        frontVaoId = 0
        opticalVaoId = 0
        indexBufferState.onGlResourcesReleased()
        sceneLinear = false
        hdrContentEnabled = false
        hdrGain = 0f
        hdrHeadroom = 1f
        hdrTransition.reset()
    }

    private fun drainAndApply(now: Long) {
        val batches = audioInbox.drain()
        var tuned = false
        synchronized(inputLock) {
            if (pendingTuning.isNotEmpty()) {
                for ((key, value) in pendingTuning) params.set(key, value)
                pendingTuning.clear()
                tuned = true
            }
        }
        perfAudioFrames = batches.sumOf { it.frames.size }
        perfAudioEvents = batches.sumOf { it.events.size }
        if (tuned) {
            // 静态材质色缓存读 lighten_far/color_breath/environment_tint 等参数，
            // 调参后强制下一帧重建。
            materialColorKey = null
        }
        if (motionPaused) {
            // 冻结：丢弃本帧 drain 到的特征与事件（恢复后从最新实时输入继续），
            // 静默衰减计时锚随帧推移一并冻结。
            if (lastAudioElapsed != 0L) lastAudioElapsed = now
            return
        }
        val hasFrames = batches.any { it.frames.isNotEmpty() }
        if (hasFrames) {
            // 七境、突发确认和巨浪门控以音频 hop 的 authoritative 时钟积分。
            // 多次 feed 在一个渲染帧内到达时仍保留观测 batch；批内同 t 先 frame 后 event。
            FableSolAnalysisBatchConsumer.consume(
                batches,
                { mapper.applyFrame(sim, it) },
                ::applyAudioEvent
            )
            lastAudioElapsed = now
        } else if (lastAudioElapsed != 0L && now - lastAudioElapsed > IDLE_SILENCE_MS) {
            mapper.applySilence(sim)
            FableSolAnalysisBatchConsumer.consume(batches, {}, ::applyAudioEvent)
        } else {
            FableSolAnalysisBatchConsumer.consume(batches, {}, ::applyAudioEvent)
        }

    }

    private fun applyAudioEvent(event: FableSolEvent) {
        when (event) {
            is FableSolEvent.Onset -> mapper.applyOnset(sim, event)
            is FableSolEvent.Section -> mapper.applySection(sim, event)
            is FableSolEvent.Prominence -> mapper.applyProminence(sim, event)
            is FableSolEvent.Drop -> mapper.applyDrop(sim, event)
            is FableSolEvent.NoveltyMinor -> Unit
        }
    }

    /** 推进颜色过渡：消费待启动目标、按真实时间求缓动进度，结束时落定目标色。 */
    private fun advanceColorTransition(now: Long) {
        val target = pendingTransitionTarget
        if (target != null) {
            pendingTransitionTarget = null
            transitionFrom = if (transitionTo != null) currentLerpSnapshot() else background
            transitionTo = target
            transitionStartMs = now
            transitionEased = 0f
        }
        val to = transitionTo ?: return
        val progress = ((now - transitionStartMs).toFloat() / COLOR_TRANSITION_MS)
            .coerceIn(0f, 1f)
        transitionEased = progress * progress * (3f - 2f * progress)
        if (progress >= 1f) {
            background = to
            transitionFrom = null
            transitionTo = null
            materialColorKey = null
        }
    }

    private fun currentLerpSnapshot(): BackgroundSnapshot {
        val from = transitionFrom ?: return background
        val to = transitionTo ?: return background
        return lerpSnapshot(from, to, transitionEased.toDouble())
    }

    private fun lerpSnapshot(
        from: BackgroundSnapshot,
        to: BackgroundSnapshot,
        fraction: Double
    ): BackgroundSnapshot {
        val start = mixColorOklab(from.color, to.color, fraction)
        val fromEnd = if (from.gradient) from.endColor else from.color
        val toEnd = if (to.gradient) to.endColor else to.color
        val gradient = from.gradient || to.gradient
        val end = if (gradient) mixColorOklab(fromEnd, toEnd, fraction) else start
        return BackgroundSnapshot(start, end, gradient, to.orientation)
    }

    private fun mixColorOklab(a: Int, b: Int, fraction: Double): Int {
        val mixed = FableSolColor.mixOklab(
            FableSolColor.fromColor(a),
            FableSolColor.fromColor(b),
            fraction
        )
        return Color.rgb(mixed[0], mixed[1], mixed[2])
    }

    private fun applyLatestGravity() {
        val sequence = gravityInbox.drainLatest(consumedGravitySequence, gravityScratch)
        if (sequence == consumedGravitySequence) return
        consumedGravitySequence = sequence
        val x = gravityScratch[0].toDouble()
        val y = gravityScratch[1].toDouble()
        val z = gravityScratch[2].toDouble()
        val tilt = Math.toDegrees(atan2(x, y))
        val pitch = Math.toDegrees(atan2(z, hypot(x, y)))
        sim.setTilt(tilt, snap = !gravitySeeded)
        sim.setPitch(pitch, snap = !gravitySeeded)
        gravitySeeded = true
    }

    private fun buildFrame() {
        val info = sim.continuousRenderInfo()
        val rawColumns = info.i1 - info.i0
        columns = sim.continuousRenderColumnCount(rawColumns)
        if (columns < 2) {
            vertexFloatCount = 0
            frontFloatCount = 0
            opticalFloatCount = 0
            return
        }
        perfRepairRows.set(0)
        val sampleStart = SystemClock.elapsedRealtimeNanos()
        val sample = sim.surface2d.sample(sim, info)
        perfSampleNs = SystemClock.elapsedRealtimeNanos() - sampleStart
        val vertexStart = perfSampleNs + sampleStart
        sim.fillLayerDcDp(layerMeans)   // 巨浪的局部隆起不计入基准高度（D178）
        FableSolDepthBaseline.updateTangents(layerMeans, layerMeanTangents)
        val viewBase = params.get("surface_view_elev_deg")
        val viewElevation = FableSolPitchPolicy.viewElevationDeg(sim.pitchDeg, viewBase)
        val depthScale = sin(Math.toRadians(viewElevation)) /
            max(sin(Math.toRadians(viewBase)), 0.2)
        rotationRad = info.thetaRad.toFloat()
        viewElevationRad = Math.toRadians(viewElevation).toFloat()
        // 预览取景平移：顶点在旋转前空间，偏移向量按 R^{-1}·(0, dy) 补偿，
        // 使屏幕上是纯垂直平移（录音界面 offset=0，两分量恒 0）。
        val offsetDy = (if (overlayMode) appliedContentOffsetYPx else contentOffsetYPx).toDouble()
        val offsetXPx = sin(info.thetaRad) * offsetDy
        val offsetYPx = cos(info.thetaRad) * offsetDy

        for (column in 0 until columns) {
            val source = sim.continuousRenderSourcePosition(info.i0, rawColumns, columns, column)
            val index = min(source.toInt(), info.i1 - 2)
            sourceIndex[column] = index
            val fraction = (source - index).coerceIn(0.0, 1.0)
            sourceFraction[column] = fraction
            sourceUDp[column] = lerp(sim.uGrid[index], sim.uGrid[index + 1], fraction)
            hermiteWeights.update(column, fraction, sim.gridSpacingDp)
        }

        // 逐行独立填充（游标 = 行基址 + 列内偏移），行间无共享写，可安全并行；
        // 每个顶点的数学与串行版逐条一致。
        val fillColumns = columns
        // 帧常量提到循环外：这两项在 19012 个顶点上恒定，其中 hG/2 原本是逐顶点
        // 一次双精度除法。除数与被除数数值均未改变，除法本身仍在，逐位一致。
        val safeDepthDp = max(sample.depthDp, 1e-6)
        val halfHeightG = info.hG / 2.0
        // 契约校验提到顶点循环外一次；数组是渲染器常驻字段，循环期间形状不变。
        FableSolDepthBaseline.requireValid(layerMeans, layerMeanTangents)
        // 首帧只能由 GL 所有者初始化这四个延迟数组，再把同一实例发布给行任务。
        // 在各 worker 内首次读 lazy(NONE) 会分配不同数组，丢失部分行并画出巨大三角形。
        val vertices = vertexData
        val projected = projectedX
        val sheenX = sheenSlopeX
        val sheenZ = sheenSlopeZ
        FableSolRowParallel.run(FableSolContinuousSurface.Z_ROWS) { startRow, endRow ->
            // 下面这批 local 只是把字段/表数组的装载从「每顶点一次」降为「每块一次」，
            // 表达式与访问的元素完全不变（debuggable ART 不做 LICM，这些 getfield
            // 全部真实执行）。
            val h00 = hermiteWeights.h00
            val h10 = hermiteWeights.h10
            val h01 = hermiteWeights.h01
            val h11 = hermiteWeights.h11
            val dh00 = hermiteWeights.dh00
            val dh10 = hermiteWeights.dh10
            val dh01 = hermiteWeights.dh01
            val dh11 = hermiteWeights.dh11
            val columnIndex = sourceIndex
            val columnFraction = sourceFraction
            val columnUDp = sourceUDp
            val anchors = layerMeans
            val anchorTangents = layerMeanTangents
            val anchor0 = layerMeans[0]
            val sampleZ01 = sample.z01
            val sampleZDp = sample.zDp
            var cursor = startRow * fillColumns * FableSolGlMeshLayout.COMPONENTS_PER_VERTEX
            for (row in startRow until endRow) {
                // 行级提升：内层每个顶点原本要对九个 [Z_ROWS][N_POINTS] 外层数组
                // 各做一次 aaload + 界检查，提成一维行引用后每行只做一次。
                val orbitZRow = sample.orbitZ[row]
                val orbitZSlopeRow = sample.orbitZSlope[row]
                val orbitXRow = sample.orbitX[row]
                val orbitXSlopeRow = sample.orbitXSlope[row]
                val worldEtaRow = sample.worldEta[row]
                val slopeXRow = sample.slopeX[row]
                val slopeZRow = sample.slopeZ[row]
                val rowZDp = sampleZDp[row]
                val rowZ01 = sampleZ01[row]
                val rowZ01Float = rowZ01.toFloat()
                for (column in 0 until fillColumns) {
                    val index = columnIndex[column]
                    val fraction = columnFraction[column]
                    val next = index + 1
                    val wh00 = h00[column]
                    val wh10 = h10[column]
                    val wh01 = h01[column]
                    val wh11 = h11[column]
                    val wdh00 = dh00[column]
                    val wdh10 = dh10[column]
                    val wdh01 = dh01[column]
                    val wdh11 = dh11[column]
                    // worldEta 与两路轨道已经是同一 fair cubic B-spline 的节点值；
                    // 用各自解析切线做 Hermite 重建，禁止 Catmull-Rom 超调或二次滤波。
                    val orbitZ =
                        orbitZRow[index] * wh00 +
                            orbitZSlopeRow[index] * wh10 +
                            orbitZRow[next] * wh01 +
                            orbitZSlopeRow[next] * wh11
                    // 下面四组元素在本顶点里各被读两次（一次配 h 权重出值，一次配
                    // dh 权重出导数）。提成元素级 local，二维数组的双重解引用与
                    // 边界检查各省一半；表达式形状不变，逐位一致。
                    val orbitXIndex = orbitXRow[index]
                    val orbitXNext = orbitXRow[next]
                    val orbitXSlopeIndex = orbitXSlopeRow[index]
                    val orbitXSlopeNext = orbitXSlopeRow[next]
                    val worldEtaIndex = worldEtaRow[index]
                    val worldEtaNext = worldEtaRow[next]
                    val slopeXIndex = slopeXRow[index]
                    val slopeXNext = slopeXRow[next]
                    val orbitX =
                        orbitXIndex * wh00 +
                            orbitXSlopeIndex * wh10 +
                            orbitXNext * wh01 +
                            orbitXSlopeNext * wh11
                    val worldEta =
                        worldEtaIndex * wh00 +
                            slopeXIndex * wh10 +
                            worldEtaNext * wh01 +
                            slopeXNext * wh11
                    val uDp = columnUDp[column]
                    // orbitZ 已在物理场中软限幅；保留真实外层坐标，让深度基线沿
                    // 端点切线延拓。再次 clamp 会把一侧导数归零并重新造出尖角。
                    val z01 = (rowZDp + orbitZ) / safeDepthDp
                    val layerPosition = z01 * (FableSolSpec.N_LAYERS - 1)
                    var baseHeight = FableSolDepthBaseline.valueUnchecked(
                        anchors,
                        anchorTangents,
                        layerPosition
                    )
                    baseHeight = anchor0 + (baseHeight - anchor0) * depthScale
                    val perspective = 1.0 / (1.0 + 0.16 * z01)
                    val slopeX = (
                        worldEtaIndex * wdh00 +
                            slopeXIndex * wdh10 +
                            worldEtaNext * wdh01 +
                            slopeXNext * wdh11
                        ).toFloat()
                    // slopeZ 是着色属性而非几何；线性采样保持形状，GPU 顶点插值
                    // 已能保证视觉连续，无需再用可能超调的四点三次式。
                    val slopeZ = lerp(
                        slopeZRow[index], slopeZRow[next], fraction
                    ).toFloat()
                    val gridIndex = row * fillColumns + column
                    val rawProjectedX = (uDp + orbitX) * density * perspective + offsetXPx
                    projected[gridIndex] = rawProjectedX
                    vertices[cursor++] = rawProjectedX.toFloat()
                    vertices[cursor++] =
                        ((halfHeightG - (baseHeight + worldEta)) * density + offsetYPx).toFloat()
                    vertices[cursor++] = slopeX
                    vertices[cursor++] = slopeZ
                    // `sample.z01[row]` 的定义就是 `row / (Z_ROWS - 1)`（见
                    // FableSolContinuousSurface.Sample），逐位相同，省一次逐顶点除法。
                    vertices[cursor++] = rowZ01Float
                    val orbitDerivative =
                        orbitXIndex * wdh00 +
                            orbitXSlopeIndex * wdh10 +
                            orbitXNext * wdh01 +
                            orbitXSlopeNext * wdh11
                    vertices[cursor++] =
                        FableSolDepthScatteringPolicy.crestPinch(orbitDerivative).toFloat()
                    sheenX[gridIndex] = slopeX
                    sheenZ[gridIndex] = slopeZ
                    // 分量 6/7 是 sheen slope、分量 8 是 |∇depth01|，都由下面的
                    // 写回循环无条件覆盖每一个顶点；这里的写入是死存储，只推进
                    // 游标即可。
                    cursor += 3
                }

                // 透视与纵向轨道叠加后仍可能让一行投影 X 局部回折。扫描整行得到
                // 唯一比例，再整体朝无轨道基线收回；这与 Python
                // blend_rows_to_monotone 同式，不会产生 accumulate 平台或小阶梯。
                val rowGridStart = row * fillColumns
                val rowVertexStart = rowGridStart * FableSolGlMeshLayout.COMPONENTS_PER_VERTEX
                val baselinePerspective = 1.0 / (1.0 + 0.16 * rowZ01)
                var rowScale = 1.0
                var previousBaseline = (
                    columnUDp[0] * density * baselinePerspective + offsetXPx
                    )
                var previousRaw = projected[rowGridStart]
                for (column in 1 until fillColumns) {
                    val baseline = (
                        columnUDp[column] * density * baselinePerspective + offsetXPx
                        )
                    val raw = projected[rowGridStart + column]
                    // `monotoneBlendBound` 在 rawStep ≥ ratio·baselineStep 时恒返回 1.0，
                    // 对 rowScale 的 min 没有影响。这里 baselineStep 逐列取值不同
                    // （两个乘积之差），不能像世界空间那样提成行常量，但可以把
                    // floor 的乘法与整个调用推进到实际发生回折的稀有分支：常态帧
                    // 内层只剩两次减法、一次乘法和一次比较。
                    val baselineStep = baseline - previousBaseline
                    val rawStep = raw - previousRaw
                    if (rawStep < PROJECTED_MINIMUM_SPACING_RATIO * baselineStep) {
                        rowScale = min(
                            rowScale,
                            FableSolCubicResampler.monotoneBlendBound(
                                rawStep,
                                baselineStep,
                                PROJECTED_MINIMUM_SPACING_RATIO
                            )
                        )
                    }
                    previousBaseline = baseline
                    previousRaw = raw
                }
                if (rowScale < 1.0) {
                    // 诊断：投影单调修复实际触发的行数。若常态帧恒为 0，说明这条
                    // 归约在真实参数下从不生效，可以进一步简化甚至前置跳过。
                    perfRepairRows.incrementAndGet()
                    for (column in 0 until fillColumns) {
                        val baseline = (
                            columnUDp[column] * density * baselinePerspective + offsetXPx
                            )
                        val gridIndex = rowGridStart + column
                        val repaired = baseline + rowScale * (projected[gridIndex] - baseline)
                        projected[gridIndex] = repaired
                        vertices[rowVertexStart +
                            column * FableSolGlMeshLayout.COMPONENTS_PER_VERTEX] =
                            repaired.toFloat()
                    }
                }
            }
        }
        var cursor = FableSolContinuousSurface.Z_ROWS * fillColumns *
            FableSolGlMeshLayout.COMPONENTS_PER_VERTEX
        val sheenStart = SystemClock.elapsedRealtimeNanos()
        perfVertexNs = sheenStart - vertexStart
        FableSolSheenSlopeFilter.smoothPair(
            sheenSlopeX,
            sheenSlopeScratchX,
            sheenSlopeZ,
            sheenSlopeScratchZ,
            FableSolContinuousSurface.Z_ROWS,
            columns
        )
        for (vertex in 0 until FableSolContinuousSurface.Z_ROWS * columns) {
            val offset = vertex * FableSolGlMeshLayout.COMPONENTS_PER_VERTEX
            vertices[offset + FableSolGlMeshLayout.SHEEN_SLOPE_X_OFFSET] = sheenX[vertex]
            vertices[offset + FableSolGlMeshLayout.SHEEN_SLOPE_Z_OFFSET] = sheenZ[vertex]
        }
        // 分量 8：到本层上轮廓的法向距离。必须排在投影单调修复之后（x 已定稿）。
        val rimStart = SystemClock.elapsedRealtimeNanos()
        perfSheenNs = rimStart - sheenStart
        FableSolGlMeshLayout.writeRimContourDistance(
            vertices, FableSolContinuousSurface.Z_ROWS, columns)
        perfRimNs = SystemClock.elapsedRealtimeNanos() - rimStart
        // D156 v17 银丝太阳柱：row 0 可见跨度（与 Python crest_rim_x0/span 一比一）。
        crestRimX0Px = vertices[0]
        crestRimSpanPx = (vertices[(columns - 1) *
            FableSolGlMeshLayout.COMPONENTS_PER_VERTEX] - vertices[0])
            .coerceAtLeast(1f)
        // D151 厚度透光：9 个锚行的可见列均值 y（与 aPositionPx 同空间，y 向下为正，
        // 波峰更小）。与 Python gl_scene 的 layer_mean_y_px 一比一。
        for (layer in 0 until FableSolSpec.N_LAYERS) {
            val row = layer * FableSolContinuousSurface.ROWS_PER_LAYER
            var sum = 0.0
            for (column in 0 until columns) {
                val offset = (row * columns + column) *
                    FableSolGlMeshLayout.COMPONENTS_PER_VERTEX
                sum += vertices[offset + 1]
            }
            layerMeanYPx[layer] = (sum / columns).toFloat()
        }
        vertexFloatCount = cursor

        val authoredFillBottom = (info.hG / 2.0 + FILL_EXTRA_DP) * density + offsetYPx
        // 水底也在旋转前坐标中，必须覆盖逆旋转后的视口四角。
        val fillBottom = if (overlayMode) sim.coveredFillBottomDp(authoredFillBottom / density) * density
            else authoredFillBottom
        cursor = 0
        // D155：fill 宏观坡度 x 恒 0，闲置的 aSlope.y（slopeZ 分量）改运本列
        // 水面 y（上下两排同值），供片元按"水面下深度"做 Beer–Lambert 衰减；
        // 顶边另继承 row 0 的 sheen slope，迎光门在水线接缝处连续（底边 0）。
        val stride = FableSolGlMeshLayout.COMPONENTS_PER_VERTEX
        val lastColumn = columns - 1
        for (column in 0 until columns) {
            val sourceOffset = column * stride
            // fill 到第 0 层水线的法向距离（D221）：顶排恒 0（它就是轮廓），底排取
            // 到底边的竖直跨度按轮廓法向折算。与 Python gl_scene 的 front 分量 8
            // 一比一。
            val topY = vertices[sourceOffset + 1]
            val spanY = (fillBottom - topY).coerceAtLeast(1.0)
            val columnPrev = (column - 1).coerceAtLeast(0)
            val columnNext = (column + 1).coerceAtMost(lastColumn)
            val columnSpan =
                if (columnNext == columnPrev) 1.0 else (columnNext - columnPrev).toDouble()
            val dxdc = (vertices[columnNext * stride] -
                vertices[columnPrev * stride]) / columnSpan
            val dydc = (vertices[columnNext * stride + 1] -
                vertices[columnPrev * stride + 1]) / columnSpan
            // 底排与顶排同 x，位移纯竖直，法向投影退化为 Δy×|dx|/|(dx,dy)|。
            val cosineTop = abs(dxdc) / sqrt(dxdc * dxdc + dydc * dydc).coerceAtLeast(1e-6)
            frontData[cursor++] = vertices[sourceOffset]
            frontData[cursor++] = topY
            frontData[cursor++] = 0f
            frontData[cursor++] = topY
            frontData[cursor++] = 0f
            frontData[cursor++] = vertices[sourceOffset + 5]
            frontData[cursor++] =
                vertices[sourceOffset + FableSolGlMeshLayout.SHEEN_SLOPE_X_OFFSET]
            frontData[cursor++] =
                vertices[sourceOffset + FableSolGlMeshLayout.SHEEN_SLOPE_Z_OFFSET]
            frontData[cursor++] = 0f
            frontData[cursor++] = vertices[sourceOffset]
            frontData[cursor++] = fillBottom.toFloat()
            frontData[cursor++] = 0f
            frontData[cursor++] = topY
            // front fill 顶边使用 depth=0，向水体内部递减；fragment shader 据此构造 1px coverage。
            frontData[cursor++] = -1f
            frontData[cursor++] = 0f
            frontData[cursor++] = 0f
            frontData[cursor++] = 0f
            frontData[cursor++] = (spanY * cosineTop).toFloat()
        }
        frontFloatCount = cursor
        val colorStart = SystemClock.elapsedRealtimeNanos()
        buildColors(fillBottom)
        val opticsStart = SystemClock.elapsedRealtimeNanos()
        perfColorNs = opticsStart - colorStart
        opticalFloatCount = optics.build(
            sim,
            params,
            columns,
            vertexData,
            layerStartRgb,
            layerEndRgb,
            environmentHorizonRgb,
            sourceIndex,
            sourceFraction,
            layerStop1 = layerStop1Rgb,
            layerStop2 = layerStop2Rgb,
            gradientOrigin = layerGradientOrigin,
            gradientDirection = layerGradientDirection,
            gradientDenominator = layerGradientDenominator,
            interfaceWeightStart = interfaceWeightStart,
            interfaceWeightStop1 = interfaceWeightStop1,
            interfaceWeightStop2 = interfaceWeightStop2,
            interfaceWeightEnd = interfaceWeightEnd
        )
        // 人眼眩光星光轨迹：银边辐亮度场的 CPU 复算 + 同步涨落 + 前层遮挡。
        // strength=0 时 update 内部清空轨迹并零输出，眩光 pass 不会介入。
        // D217：星振幅随银丝实际超白同步——银丝 shader 端超白 =
        // 标定超白 × excessScale × hdrGain，星芒出射振幅乘同一比值
        // （下限 1 = SDR/低强度锚定在标定观感，绝不暗于既有画面）。
        val starStart = SystemClock.elapsedRealtimeNanos()
        perfOpticsNs = starStart - opticsStart
        starField.update(
            sim,
            params,
            columns,
            vertexData,
            layerMeanYPx,
            22.0 * density,
            crestRimX0Px.toDouble(),
            crestRimSpanPx.toDouble(),
            0.30 + 0.70 * sim.sparkle01.coerceIn(0.0, 1.0),
            layerSubsurfaceStart,
            hdrAmplitudeScale = max(1.0, hdrExcessScale.toDouble() * hdrGain)
        )
        perfStarNs = SystemClock.elapsedRealtimeNanos() - starStart
    }

    private fun buildColors(fillBottom: Double) {
        lastFillBottom = fillBottom
        // 颜色过渡中：主遍（含环境与 optics 的取色数组）每帧用插值配色重建；
        // 目标配色的揭示遍在 drawColorRevealPass 里另行构建上传。
        val snapshot = if (transitionTo != null) {
            materialColorKey = null
            currentLerpSnapshot().also(::buildStaticMaterialColors)
        } else {
            val steady = background
            val key = MaterialColorKey(
                color = steady.color,
                endColor = if (steady.gradient) steady.endColor else steady.color,
                gradient = steady.gradient
            )
            if (materialColorKey != key) {
                buildStaticMaterialColors(steady)
                materialColorKey = key
            }
            steady
        }
        // 方向与轮廓会随背景设置、重力和波形变化；只有这部分需要逐帧更新。
        for (layer in 0 until FableSolSpec.N_LAYERS) {
            buildLayerGradientGeometry(layer, fillBottom, snapshot)
        }
    }

    private fun buildStaticMaterialColors(snapshot: BackgroundSnapshot) {
        val base = FableSolLayerColorPolicy.baseColors(
            FableSolColor.fromColor(snapshot.color),
            if (snapshot.gradient) FableSolColor.fromColor(snapshot.endColor) else null
        )
        val breath = params.get("color_breath") *
            (0.30 * (sim.colorBright01 - 0.45) + 0.18 * (sim.colorEnergy01 - 0.5))
        val palette = FableSolLayerColorPolicy.palette(
            base = base,
            lightenFar = params.get("lighten_far"),
            moodBright = sim.moodBright,
            breath = breath
        )
        // subsurface 只供局部透射/SSS，并在下方从每层四停靠点的最终主体色分别派生；
        // 不再把原始 Thing 的同一组散射色复制给九层。
        for (layer in 0 until FableSolSpec.N_LAYERS) {
            val stops = palette.layers[layer]
            val start = stops.start
            val stop1 = stops.stop1
            val stop2 = stops.stop2
            val end = stops.end
            for (channel in 0 until 3) {
                layerStartRgb[layer][channel] = start[channel]
                layerStop1Rgb[layer][channel] = stop1[channel]
                layerStop2Rgb[layer][channel] = stop2[channel]
                layerEndRgb[layer][channel] = end[channel]
            }
            putColor(layerStart, layer, start)
            putColor(layerStop1, layer, stop1)
            putColor(layerStop2, layer, stop2)
            putColor(layerEnd, layer, end)
            putSubsurfaceColor(
                layer, FableSolDepthScatteringPolicy.derive(start), layerSubsurfaceStart
            )
            putSubsurfaceColor(
                layer, FableSolDepthScatteringPolicy.derive(stop1), layerSubsurfaceStop1
            )
            putSubsurfaceColor(
                layer, FableSolDepthScatteringPolicy.derive(stop2), layerSubsurfaceStop2
            )
            putSubsurfaceColor(
                layer, FableSolDepthScatteringPolicy.derive(end), layerSubsurfaceEnd
            )
            layerAlpha[layer] = params.lget("alpha", layer).toFloat()
        }
        copyInterfaceWeights(palette.interfaceWeights.start, interfaceWeightStart)
        copyInterfaceWeights(palette.interfaceWeights.stop1, interfaceWeightStop1)
        copyInterfaceWeights(palette.interfaceWeights.stop2, interfaceWeightStop2)
        copyInterfaceWeights(palette.interfaceWeights.end, interfaceWeightEnd)
        val tint = params.get("environment_tint")
        val top = FableSolColor.mixOklab(
            environmentBase,
            FableSolColor.mixOklab(base.end, WHITE, 0.72),
            tint * 0.55
        )
        val horizon = FableSolColor.mixOklab(
            environmentBase,
            FableSolColor.mixOklab(base.start, WHITE, 0.78),
            tint
        )
        val bottom = FableSolColor.mixOklab(
            environmentBase,
            FableSolColor.mixOklab(base.end, WHITE, 0.84),
            tint * 0.42
        )
        putColor(environmentTop, top)
        putColor(environmentHorizon, horizon)
        putColor(environmentBottom, bottom)
        for (channel in 0 until 3) environmentHorizonRgb[channel] = horizon[channel]
        environmentUniformsDirty = true
        waterMaterialUniformsDirty = true
    }

    /** 界面肩权重由色板策略基于最终层色统一给出；Renderer 只负责上传。 */
    private fun copyInterfaceWeights(source: DoubleArray, target: FloatArray) {
        for (boundary in target.indices) target[boundary] = source[boundary].toFloat()
    }

    private fun buildLayerGradientGeometry(layer: Int, fillBottom: Double,
                                           snapshot: BackgroundSnapshot) {
        val row = layer * FableSolContinuousSurface.ROWS_PER_LAYER
        var x0 = Double.POSITIVE_INFINITY
        var x1 = Double.NEGATIVE_INFINITY
        var yTop = Double.POSITIVE_INFINITY
        for (column in 0 until columns) {
            val offset = (row * columns + column) * FableSolGlMeshLayout.COMPONENTS_PER_VERTEX
            val px = vertexData[offset].toDouble()
            val py = vertexData[offset + 1].toDouble()
            x0 = min(x0, px)
            x1 = max(x1, px)
            yTop = min(yTop, py)
        }
        val midX = (x0 + x1) * 0.5
        val midY = (yTop + fillBottom) * 0.5
        val orientation = if (snapshot.gradient) snapshot.orientation else
            ThingBackground.Orientation.T_B
        val ox: Double
        val oy: Double
        val dx: Double
        val dy: Double
        when (orientation) {
            ThingBackground.Orientation.L_R -> { ox = x0; oy = midY; dx = x1 - x0; dy = 0.0 }
            ThingBackground.Orientation.R_L -> { ox = x1; oy = midY; dx = x0 - x1; dy = 0.0 }
            ThingBackground.Orientation.T_B -> { ox = midX; oy = yTop; dx = 0.0; dy = fillBottom - yTop }
            ThingBackground.Orientation.B_T -> { ox = midX; oy = fillBottom; dx = 0.0; dy = yTop - fillBottom }
            ThingBackground.Orientation.LT_RB -> { ox = x0; oy = yTop; dx = x1 - x0; dy = fillBottom - yTop }
            ThingBackground.Orientation.RB_LT -> { ox = x1; oy = fillBottom; dx = x0 - x1; dy = yTop - fillBottom }
            ThingBackground.Orientation.LB_RT -> { ox = x0; oy = fillBottom; dx = x1 - x0; dy = yTop - fillBottom }
            ThingBackground.Orientation.RT_LB -> { ox = x1; oy = yTop; dx = x0 - x1; dy = fillBottom - yTop }
        }
        val offset = layer * 2
        layerGradientOrigin[offset] = ox.toFloat()
        layerGradientOrigin[offset + 1] = oy.toFloat()
        layerGradientDirection[offset] = dx.toFloat()
        layerGradientDirection[offset + 1] = dy.toFloat()
        layerGradientDenominator[layer] = max(dx * dx + dy * dy, 1e-6).toFloat()
    }

    private fun drawFrame(beforePresentation: (() -> Unit)?) {
        check(sceneFramebufferId != 0 && sceneTextureId != 0 &&
            preWaterFramebufferId != 0 && preWaterTextureId != 0
        ) { "Scene targets are unavailable" }
        GLES30.glBindVertexArray(vertexArrayId)

        // 折射必须采样不含水面的不可变背景。Android 常见 tile GPU 上，直接在 scene
        // 再画一次极简环境可留在 tile 内；从 FP16 pre-water Blit 反而可能强制外存 resolve。
        // MSAA 时几何画进多重采样目标；pre-water 始终单采样（只是平滑环境，且是折射采样源）。
        val sceneDrawFramebufferId =
            if (sceneSamples > 1) sceneMsaaFramebufferId else sceneFramebufferId
        // 折射背景只取环境配色；波形、倾角和声音不改变它。保留全分辨率纹理，
        // 只在配色、色彩空间或目标重建后重画，避免逐帧重复写回整屏背景。
        if (!preWaterEnvironmentValid || environmentUniformsDirty || forceRedrawEnvironmentForTest) {
            drawEnvironmentTo(preWaterFramebufferId)
            preWaterEnvironmentValid = true
        }
        drawEnvironmentTo(sceneDrawFramebufferId, transparent = overlayMode)
        if (vertexFloatCount > 0) {
            ensureIndexBuffer(columns)
            uploadBuffer(vertexBufferId, vertexData, vertexFloatCount, vertexUpload)
            uploadBuffer(frontBufferId, frontData, frontFloatCount, frontUpload)
            if (opticalFloatCount > 0) {
                uploadBuffer(opticalBufferId, optics.vertices, opticalFloatCount, opticalUpload)
                opticalUniformsDirty = true
            }
            waterProgram.use()
            bindPreWaterScene()
            uploadWaterUniforms()
            GLES30.glBindVertexArray(waterVaoId)
            GLES30.glUniform1i(waterProgram.uniform("uFrontFill"), 0)
            GLES30.glDisable(GLES30.GL_BLEND)
            for (group in 0 until FableSolGlMeshLayout.GROUP_COUNT) {
                val layer = 8 - group
                GLES30.glUniform1i(waterProgram.uniform("uStartLayer"), layer)
                GLES30.glDrawElements(
                    GLES30.GL_TRIANGLES,
                    indexBufferState.indexCountPerGroup,
                    GLES30.GL_UNSIGNED_SHORT,
                    group * indexBufferState.indexCountPerGroup * 2
                )
                if (drawOpticalLayer(layer)) {
                    // 光学遍切走了 program/VAO/混合状态，切回水体主遍。
                    waterProgram.use()
                    GLES30.glBindVertexArray(waterVaoId)
                    GLES30.glDisable(GLES30.GL_BLEND)
                }
            }

            GLES30.glBindVertexArray(frontVaoId)
            GLES30.glUniform1i(waterProgram.uniform("uFrontFill"), 1)
            GLES30.glUniform1i(waterProgram.uniform("uStartLayer"), 0)
            GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, columns * 2)
            if (drawOpticalLayer(0)) {
                waterProgram.use()
                GLES30.glDisable(GLES30.GL_BLEND)
            }
            if (transitionTo != null) {
                drawColorRevealPass()
            }
            unbindPreWaterScene()
            GLES30.glBindVertexArray(vertexArrayId)
        }
        if (sceneSamples > 1) resolveSceneMsaa()
        // 人眼眩光 pass：显示 cap SDR 态=1、录音态随增益过渡到 headroom
        // （与既有钳制一致）。pass 失败或未启用时回退原场景纹理。
        var presentSourceId = sceneTextureId
        if (params.get("glare_strength") > 1e-4) {
            val glareOutput = glarePass.render(
                sceneTextureId,
                width,
                height,
                sceneLinear,
                1f + (hdrHeadroom - 1f) * hdrGain,
                rotationRad,
                density,
                params.get("glare_strength").toFloat(),
                params.get("glare_halo").toFloat(),
                params.get("glare_needle_length").toFloat(),
                params.get("glare_needle_count").toInt(),
                params.get("glare_needle_variance").toFloat(),
                sim.t,
                starField
            )
            if (glareOutput != 0) presentSourceId = glareOutput
        }
        // 仅卓易通同缓冲前景使用：CPU 网格构建期间到达的 UI 也应进入本次呈现。
        beforePresentation?.invoke()
        val presenter = scenePresenter
        if (presenter != null) {
            presenter.present(presentSourceId, width, height, sceneLinear, hdrHeadroom)
        } else {
            presentScene(presentSourceId)
        }
        framesUntilGlErrorCheck--
        if (framesUntilGlErrorCheck <= 0) {
            checkGl("drawFrame sampled")
            framesUntilGlErrorCheck = GL_ERROR_CHECK_INTERVAL_FRAMES
        }
    }

    /**
     * 颜色过渡的揭示遍：以目标配色重建材质并把水体（九层 + front fill）再画一遍，
     * fragment 端 colorRevealAlpha 只在软带边界右侧显影——新颜色的波浪从右缘
     * 涌入、覆盖主遍的插值配色。optics 不重画（主遍已用插值色；被新色浪头
     * 盖过是"涌入"的一部分）。成员色数组被目标配色覆盖，下一帧 buildColors
     * 会以插值配色整体重建，环境与 optics 取色随之恢复。
     */
    private fun drawColorRevealPass() {
        val target = transitionTo ?: return
        buildStaticMaterialColors(target)
        for (layer in 0 until FableSolSpec.N_LAYERS) {
            buildLayerGradientGeometry(layer, lastFillBottom, target)
        }
        waterProgram.use()
        uploadWaterMaterialUniforms()
        waterMaterialUniformsDirty = false
        GLES30.glUniform2fv(
            waterProgram.uniform("uGradientOrigin[0]"),
            FableSolSpec.N_LAYERS,
            layerGradientOrigin,
            0
        )
        GLES30.glUniform2fv(
            waterProgram.uniform("uGradientDirection[0]"),
            FableSolSpec.N_LAYERS,
            layerGradientDirection,
            0
        )
        GLES30.glUniform1fv(
            waterProgram.uniform("uGradientDenominator[0]"),
            FableSolSpec.N_LAYERS,
            layerGradientDenominator,
            0
        )
        val softPx = (COLOR_REVEAL_SOFT_DP * density).toFloat()
        val sweepPx = width + 2f * softPx
        val edgePx = width + softPx - transitionEased * sweepPx
        GLES30.glUniform1f(waterProgram.uniform("uColorRevealEdgePx"), edgePx)
        GLES30.glUniform1f(waterProgram.uniform("uColorRevealSoftPx"), softPx)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glBindVertexArray(waterVaoId)
        GLES30.glUniform1i(waterProgram.uniform("uFrontFill"), 0)
        for (group in 0 until FableSolGlMeshLayout.GROUP_COUNT) {
            GLES30.glUniform1i(waterProgram.uniform("uStartLayer"), 8 - group)
            GLES30.glDrawElements(
                GLES30.GL_TRIANGLES,
                indexBufferState.indexCountPerGroup,
                GLES30.GL_UNSIGNED_SHORT,
                group * indexBufferState.indexCountPerGroup * 2
            )
        }
        GLES30.glBindVertexArray(frontVaoId)
        GLES30.glUniform1i(waterProgram.uniform("uFrontFill"), 1)
        GLES30.glUniform1i(waterProgram.uniform("uStartLayer"), 0)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, columns * 2)
        GLES30.glDisable(GLES30.GL_BLEND)
        // 复位揭示门：program 级状态会跨帧滞留，主遍必须恒 1。
        GLES30.glUniform1f(waterProgram.uniform("uColorRevealSoftPx"), 0f)
    }

    private fun drawEnvironmentTo(framebufferId: Int, transparent: Boolean = false) {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, framebufferId)
        GLES30.glViewport(0, 0, width, height)
        GLES30.glClearColor(0f, 0f, 0f, 0f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
        if (transparent) return
        environmentProgram.use()
        if (environmentUniformsDirty) {
            uploadEnvironmentUniforms(environmentProgram)
            environmentUniformsDirty = false
        }
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
    }

    private fun bindPreWaterScene() {
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, preWaterTextureId)
        GLES30.glUniform1i(waterProgram.uniform("uPreWaterScene"), 1)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
    }

    private fun unbindPreWaterScene() {
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
    }

    private fun ensureSceneTargets(width: Int, height: Int) {
        if (sceneFramebufferId != 0 && sceneTextureId != 0 &&
            preWaterFramebufferId != 0 && preWaterTextureId != 0 &&
            sceneTargetWidth == width && sceneTargetHeight == height
        ) return
        releaseSceneTargets()

        val requestedHdrTargets = hdrContentEnabled
        if (!createSceneTargets(width, height, requestedHdrTargets)) {
            releaseSceneTargets()
            if (requestedHdrTargets) {
                // 两个 FP16 目标必须一起成功；任一失败就原子回退到同格式 RGBA8。
                // sceneLinear 描述 EGL 输出/合成颜色空间，不得因离屏格式回退而改写。
                discardGlErrorsBeforeTargetFallback()
                hdrContentEnabled = false
                if (!createSceneTargets(width, height, hdrTargets = false)) {
                    releaseSceneTargets()
                    error("RGBA8 scene framebuffers are incomplete")
                }
            } else {
                error("RGBA8 scene framebuffers are incomplete")
            }
        }
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
        checkGl("ensureSceneTargets")
    }

    private fun createSceneTargets(width: Int, height: Int, hdrTargets: Boolean): Boolean {
        val textures = IntArray(2)
        GLES30.glGenTextures(2, textures, 0)
        sceneTextureId = textures[0]
        preWaterTextureId = textures[1]
        if (sceneTextureId == 0 || preWaterTextureId == 0) return false

        val internalFormat = if (hdrTargets) GLES30.GL_RGBA16F else GLES30.GL_RGBA8
        val componentType = if (hdrTargets) GLES30.GL_HALF_FLOAT else GLES30.GL_UNSIGNED_BYTE
        configureSceneTexture(sceneTextureId, width, height, internalFormat, componentType,
            GLES30.GL_NEAREST)
        configureSceneTexture(preWaterTextureId, width, height, internalFormat, componentType,
            GLES30.GL_LINEAR)

        val framebuffers = IntArray(2)
        GLES30.glGenFramebuffers(2, framebuffers, 0)
        sceneFramebufferId = framebuffers[0]
        preWaterFramebufferId = framebuffers[1]
        if (sceneFramebufferId == 0 || preWaterFramebufferId == 0) return false
        val sceneComplete = attachAndCheckSceneTarget(sceneFramebufferId, sceneTextureId)
        val preWaterComplete = attachAndCheckSceneTarget(
            preWaterFramebufferId,
            preWaterTextureId
        )
        if (!sceneComplete || !preWaterComplete) return false

        // MSAA 只是单采样目标之上的可选增益：建立失败仅退回单采样，不改变 HDR 精度回退契约。
        setupSceneMsaa(width, height, internalFormat)

        sceneTargetWidth = width
        sceneTargetHeight = height
        return true
    }

    /** 场景 MSAA renderbuffer 与 resolve FBO；不支持该格式采样时安静退回单采样。 */
    private fun setupSceneMsaa(width: Int, height: Int, internalFormat: Int) {
        sceneSamples = 1
        val samples = querySceneSamples(internalFormat)
        if (samples < 2) return
        val renderbuffers = IntArray(1)
        GLES30.glGenRenderbuffers(1, renderbuffers, 0)
        val framebuffers = IntArray(1)
        GLES30.glGenFramebuffers(1, framebuffers, 0)
        if (renderbuffers[0] == 0 || framebuffers[0] == 0) {
            deleteSceneMsaa(renderbuffers[0], framebuffers[0])
            discardGlErrorsBeforeTargetFallback()
            return
        }
        GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, renderbuffers[0])
        GLES30.glRenderbufferStorageMultisample(
            GLES30.GL_RENDERBUFFER, samples, internalFormat, width, height
        )
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, framebuffers[0])
        GLES30.glFramebufferRenderbuffer(
            GLES30.GL_FRAMEBUFFER,
            GLES30.GL_COLOR_ATTACHMENT0,
            GLES30.GL_RENDERBUFFER,
            renderbuffers[0]
        )
        val complete = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) ==
            GLES30.GL_FRAMEBUFFER_COMPLETE
        GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, 0)
        if (!complete) {
            deleteSceneMsaa(renderbuffers[0], framebuffers[0])
            discardGlErrorsBeforeTargetFallback()
            return
        }
        sceneMsaaRenderbufferId = renderbuffers[0]
        sceneMsaaFramebufferId = framebuffers[0]
        sceneSamples = samples
    }

    /** 查询该内部格式支持的采样数上限；查询本身失败或不支持多采样时返回 1。 */
    private fun querySceneSamples(internalFormat: Int): Int {
        val formatSamples = IntArray(1)
        GLES30.glGetInternalformativ(
            GLES30.GL_RENDERBUFFER,
            internalFormat,
            GLES30.GL_SAMPLES,
            1,
            formatSamples,
            0
        )
        // glGetInternalformativ 返回降序采样列表，首元素即最大值；FP16 在部分设备返回 0。
        discardGlErrorsBeforeTargetFallback()
        val supported = formatSamples[0]
        if (supported < 2) return 1
        return min(TARGET_MSAA_SAMPLES, supported).coerceAtLeast(1)
    }

    private fun deleteSceneMsaa(renderbufferId: Int, framebufferId: Int) {
        if (framebufferId != 0) {
            GLES30.glDeleteFramebuffers(1, intArrayOf(framebufferId), 0)
        }
        if (renderbufferId != 0) {
            GLES30.glDeleteRenderbuffers(1, intArrayOf(renderbufferId), 0)
        }
    }

    private fun configureSceneTexture(textureId: Int, width: Int, height: Int,
                                      internalFormat: Int, componentType: Int, filter: Int) {
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textureId)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, filter)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, filter)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S,
            GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T,
            GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D,
            0,
            internalFormat,
            width,
            height,
            0,
            GLES30.GL_RGBA,
            componentType,
            null
        )
    }

    private fun attachAndCheckSceneTarget(framebufferId: Int, textureId: Int): Boolean {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, framebufferId)
        GLES30.glFramebufferTexture2D(
            GLES30.GL_FRAMEBUFFER,
            GLES30.GL_COLOR_ATTACHMENT0,
            GLES30.GL_TEXTURE_2D,
            textureId,
            0
        )
        return GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) ==
            GLES30.GL_FRAMEBUFFER_COMPLETE
    }

    private fun discardGlErrorsBeforeTargetFallback() {
        repeat(8) {
            if (GLES30.glGetError() == GLES30.GL_NO_ERROR) return
            // 这里只丢弃已经确认失败的 FP16 目标尝试产生的错误，再独立验证 RGBA8 目标。
        }
    }

    /** 把多重采样场景 resolve 进单采样 sceneTexture。resolve 尺寸相同，滤波必须为 NEAREST。 */
    private fun resolveSceneMsaa() {
        GLES30.glBindFramebuffer(GLES30.GL_READ_FRAMEBUFFER, sceneMsaaFramebufferId)
        GLES30.glBindFramebuffer(GLES30.GL_DRAW_FRAMEBUFFER, sceneFramebufferId)
        GLES30.glBlitFramebuffer(
            0, 0, width, height,
            0, 0, width, height,
            GLES30.GL_COLOR_BUFFER_BIT,
            GLES30.GL_NEAREST
        )
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
    }

    private var foregroundTexture = 0
    internal fun setForegroundTexture(texture: Int) { foregroundTexture = texture }

    /** 只重做最终合成，不推进水体、音频、颜色或 HDR 过渡；普通设备不调用。 */
    internal fun presentCachedScene(): Boolean {
        if (homeSessionResetPending.get() || homeTiltNeedsFrame() || scenePresenter != null || lastPresentedTextureId == 0 ||
            sceneTargetWidth != width || sceneTargetHeight != height) return false
        GLES30.glBindVertexArray(vertexArrayId)
        presentScene(lastPresentedTextureId)
        // 重合成没有消费新音频；诊断不能把上一张水面帧的批次数误记为本次输入。
        perfAudioFrames = 0
        perfAudioEvents = 0
        if (BuildConfig.DEBUG) presentationObserver?.invoke(this)
        return true
    }

    internal fun preparedSceneMatchesBackground() = !homeSessionResetPending.get() && !homeTiltNeedsFrame() &&
        preparedSceneBackground == background && transitionTo == null

    private fun presentScene(sourceTextureId: Int, framebuffer: Int = 0, sdrSnapshot: Boolean = false) {
        if (!sdrSnapshot) lastPresentedTextureId = sourceTextureId
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, framebuffer)
        GLES30.glViewport(0, 0, width, height)
        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glClearColor(0f, 0f, 0f, 0f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
        presentationProgram.use()
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, sourceTextureId)
        GLES30.glUniform1i(presentationProgram.uniform("uScene"), 0)
        // 粒子快照会另外捕获真实控件；这里必须只返回海浪，避免文字/半透明边缘叠两次。
        val foreground = if (!sdrSnapshot) foregroundTexture else 0
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, foreground)
        GLES30.glUniform1i(presentationProgram.uniform("uForeground"), 1)
        GLES30.glUniform1i(presentationProgram.uniform("uHasForeground"), if (foreground != 0) 1 else 0)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glUniform3fv(
            presentationProgram.uniform("uBackdropColor"),
            1,
            presentationBackdrop,
            0
        )
        GLES30.glUniform1f(
            presentationProgram.uniform("uPresentationAlpha"),
            presentationAlpha
        )
        GLES30.glUniform2f(
            presentationProgram.uniform("uViewportPx"),
            width.toFloat(),
            height.toFloat()
        )
        GLES30.glUniform1i(presentationProgram.uniform("uTransparentBackground"), if (overlayMode) 1 else 0)
        GLES30.glUniform1f(presentationProgram.uniform("uCornerRadiusPx"), if (overlayMode) 0f else cornerRadiusPx)
        val bottomRadiusPx = if (bottomCornerRadiusPx >= 0f) bottomCornerRadiusPx else cornerRadiusPx
        GLES30.glUniform1f(
            presentationProgram.uniform("uCornerRadiusBottomDeltaPx"),
            bottomRadiusPx - cornerRadiusPx
        )
        GLES30.glUniform1i(
            presentationProgram.uniform("uSceneLinear"),
            if (sceneLinear) 1 else 0
        )
        GLES30.glUniform1i(presentationProgram.uniform("uOutputPq"),
            if (!sdrSnapshot && screenOutput == FableSolScreenOutput.PQ) 1 else 0)
        GLES30.glUniform1i(presentationProgram.uniform("uOutputSdr"), if (sdrSnapshot) 1 else 0)
        GLES30.glUniform1i(presentationProgram.uniform("uPqRgba8"), if (!sdrSnapshot) 1 else 0)
        GLES30.glUniform1f(
            presentationProgram.uniform("uHdrHeadroom"),
            hdrHeadroom
        )
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
    }

    /** 从同一帧线性场景生成完整 alpha 的 sRGB 快照，不读取／修改 PQ 窗口缓冲。 */
    internal fun copySdrSnapshot(): Bitmap? {
        if (lastPresentedTextureId == 0 || width <= 0 || height <= 0) return null
        val texture = IntArray(1)
        val framebuffer = IntArray(1)
        GLES30.glGenTextures(1, texture, 0)
        GLES30.glGenFramebuffers(1, framebuffer, 0)
        try {
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texture[0])
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_NEAREST)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_NEAREST)
            GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, width, height, 0,
                GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null)
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, framebuffer[0])
            GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0,
                GLES30.GL_TEXTURE_2D, texture[0], 0)
            check(GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) == GLES30.GL_FRAMEBUFFER_COMPLETE) {
                "SDR snapshot framebuffer incomplete"
            }
            presentScene(lastPresentedTextureId, framebuffer[0], sdrSnapshot = true)
            val stride = width * 4
            val pixels = ByteBuffer.allocateDirect(stride * height).order(ByteOrder.nativeOrder())
            GLES30.glReadPixels(0, 0, width, height, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, pixels)
            checkGl("SDR snapshot readback")
            // GL 原点在左下，Bitmap 在左上。字节顺序仍为 Android 原生 RGBA，内容已预乘。
            val upright = ByteBuffer.allocateDirect(stride * height).order(ByteOrder.nativeOrder())
            val row = ByteArray(stride)
            for (y in height - 1 downTo 0) {
                pixels.position(y * stride)
                pixels.get(row)
                upright.put(row)
            }
            upright.rewind()
            return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
                copyPixelsFromBuffer(upright)
            }
        } finally {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
            GLES30.glDeleteFramebuffers(1, framebuffer, 0)
            GLES30.glDeleteTextures(1, texture, 0)
        }
    }

    private fun releaseSceneTargets() {
        preWaterEnvironmentValid = false
        lastPresentedTextureId = 0
        if (sceneFramebufferId != 0 || preWaterFramebufferId != 0) {
            GLES30.glDeleteFramebuffers(
                2,
                intArrayOf(sceneFramebufferId, preWaterFramebufferId),
                0
            )
        }
        if (sceneTextureId != 0 || preWaterTextureId != 0) {
            GLES30.glDeleteTextures(2, intArrayOf(sceneTextureId, preWaterTextureId), 0)
        }
        deleteSceneMsaa(sceneMsaaRenderbufferId, sceneMsaaFramebufferId)
        sceneMsaaFramebufferId = 0
        sceneMsaaRenderbufferId = 0
        sceneSamples = 1
        sceneFramebufferId = 0
        sceneTextureId = 0
        preWaterFramebufferId = 0
        preWaterTextureId = 0
        sceneTargetWidth = 0
        sceneTargetHeight = 0
    }

    /** 画一层光学实体；返回是否真的切换了 program/VAO/混合状态（供主遍决定是否切回）。 */
    private fun drawOpticalLayer(layer: Int): Boolean {
        val count = optics.layerVertexCount[layer]
        if (count <= 0 || opticalFloatCount <= 0) return false
        opticalProgram.use()
        GLES30.glBindVertexArray(opticalVaoId)
        if (opticalUniformsDirty) {
            // 帧内全层共享的 uniform 只在本帧首个光学层上传一次。
            opticalUniformsDirty = false
            GLES30.glUniform2f(
                opticalProgram.uniform("uViewportPx"),
                width.toFloat(),
                height.toFloat()
            )
            GLES30.glUniform1f(opticalProgram.uniform("uRotationRad"), rotationRad)
            GLES30.glUniform1f(opticalProgram.uniform("uRasterScale"), 1f)
            GLES30.glUniform1i(opticalProgram.uniform("uSceneLinear"), if (sceneLinear) 1 else 0)
            GLES30.glUniform1f(opticalProgram.uniform("uHdrGain"), hdrGain)
            GLES30.glUniform1f(opticalProgram.uniform("uHdrHeadroom"), hdrHeadroom)
        }
        GLES30.glUniform1f(
            opticalProgram.uniform("uHdrCorePeak"),
            FableSolHdrPolicy.glintCorePeak(layer, hdrExcessScale)
        )
        GLES30.glUniform1f(
            opticalProgram.uniform("uHdrCrestPeak"),
            FableSolHdrPolicy.surfaceReflectionPeak(layer, hdrExcessScale)
        )
        GLES30.glUniform1f(
            opticalProgram.uniform("uHdrTransmissionPeak"),
            FableSolHdrPolicy.transmissionPeak(layer, hdrExcessScale)
        )
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFuncSeparate(
            FableSolGlOpticalBlendPolicy.RGB_SOURCE_FACTOR,
            FableSolGlOpticalBlendPolicy.RGB_DESTINATION_FACTOR,
            FableSolGlOpticalBlendPolicy.ALPHA_SOURCE_FACTOR,
            FableSolGlOpticalBlendPolicy.ALPHA_DESTINATION_FACTOR
        )
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, optics.layerFirstVertex[layer], count)
        GLES30.glDisable(GLES30.GL_BLEND)
        return true
    }

    private fun ensureIndexBuffer(columns: Int) {
        if (!indexBufferState.requiresUpload(columns)) return
        val indices = FableSolGlMeshLayout.buildIndices(columns)
        val upload = ByteBuffer.allocateDirect(indices.size * 2)
            .order(ByteOrder.nativeOrder()).asShortBuffer()
        upload.put(indices).position(0)
        // ELEMENT_ARRAY 绑定属于 VAO 状态；上传前先绑定水体 VAO，避免污染其它 VAO。
        GLES30.glBindVertexArray(waterVaoId)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, indexBufferId)
        GLES30.glBufferData(
            GLES30.GL_ELEMENT_ARRAY_BUFFER,
            indices.size * 2,
            upload,
            GLES30.GL_STATIC_DRAW
        )
        indexBufferState.onUploaded(columns)
    }

    private fun uploadBuffer(id: Int, values: FloatArray, count: Int, upload: FloatBuffer) {
        upload.clear()
        upload.put(values, 0, count)
        upload.position(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, id)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, count * 4, upload, GLES30.GL_STREAM_DRAW)
    }

    /** 只在 VAO 初始捕获时调用；布局与既有逐帧重设版本完全一致。 */
    private fun specifyWaterVertexLayout(id: Int) {
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, id)
        val stride = FableSolGlMeshLayout.COMPONENTS_PER_VERTEX * 4
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, stride, 8)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 1, GLES30.GL_FLOAT, false, stride, 16)
        GLES30.glEnableVertexAttribArray(3)
        GLES30.glVertexAttribPointer(3, 1, GLES30.GL_FLOAT, false, stride, 20)
        GLES30.glEnableVertexAttribArray(4)
        GLES30.glVertexAttribPointer(4, 2, GLES30.GL_FLOAT, false, stride, 24)
        GLES30.glEnableVertexAttribArray(5)
        GLES30.glVertexAttribPointer(5, 1, GLES30.GL_FLOAT, false, stride, 32)
    }

    private fun specifyOpticalVertexLayout() {
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, opticalBufferId)
        val stride = FableSolGlOptics.COMPONENTS_PER_VERTEX * 4
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, stride, 8)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 4, GLES30.GL_FLOAT, false, stride, 16)
        GLES30.glEnableVertexAttribArray(3)
        GLES30.glVertexAttribPointer(3, 1, GLES30.GL_FLOAT, false, stride, 32)
        GLES30.glEnableVertexAttribArray(4)
        GLES30.glVertexAttribPointer(4, 3, GLES30.GL_FLOAT, false, stride, 36)
        GLES30.glEnableVertexAttribArray(5)
        GLES30.glVertexAttribPointer(5, 1, GLES30.GL_FLOAT, false, stride, 48)
    }

    private fun uploadEnvironmentUniforms(program: FableSolGlProgram) {
        GLES30.glUniform3fv(program.uniform("uEnvironmentTop"), 1, environmentTop, 0)
        GLES30.glUniform3fv(program.uniform("uEnvironmentHorizon"), 1, environmentHorizon, 0)
        GLES30.glUniform3fv(program.uniform("uEnvironmentBottom"), 1, environmentBottom, 0)
        GLES30.glUniform1i(program.uniform("uSceneLinear"), if (sceneLinear) 1 else 0)
    }

    private fun uploadWaterUniforms() {
        GLES30.glUniform2f(waterProgram.uniform("uViewportPx"), width.toFloat(), height.toFloat())
        GLES30.glUniform1f(waterProgram.uniform("uRotationRad"), rotationRad)
        GLES30.glUniform1f(waterProgram.uniform("uRasterScale"), 1f)
        if (waterMaterialUniformsDirty) {
            uploadWaterMaterialUniforms()
            waterMaterialUniformsDirty = false
        }
        GLES30.glUniform2fv(
            waterProgram.uniform("uGradientOrigin[0]"),
            FableSolSpec.N_LAYERS,
            layerGradientOrigin,
            0
        )
        GLES30.glUniform2fv(
            waterProgram.uniform("uGradientDirection[0]"),
            FableSolSpec.N_LAYERS,
            layerGradientDirection,
            0
        )
        GLES30.glUniform1fv(
            waterProgram.uniform("uGradientDenominator[0]"),
            FableSolSpec.N_LAYERS,
            layerGradientDenominator,
            0
        )
        GLES30.glUniform1f(waterProgram.uniform("uViewElevationRad"), viewElevationRad)
        GLES30.glUniform1f(
            waterProgram.uniform("uLightAzimuthRad"),
            Math.toRadians(params.get("light_azimuth_deg")).toFloat()
        )
        // Step C：把 HDR 增益与实时 headroom 也喂给水面，用于掠射 Fresnel 超白光泽。
        GLES30.glUniform1f(waterProgram.uniform("uHdrGain"), hdrGain)
        GLES30.glUniform1f(waterProgram.uniform("uHdrHeadroom"), hdrHeadroom)
        // 用户强度只缩放超白增量（D204）：透射峰值表在增量倍率变化时重传，
        // 程序重建后由 initialize 置 NaN 强制重传；其余帧零上传成本。
        if (uploadedTransmissionScale != hdrExcessScale) {
            uploadedTransmissionScale = hdrExcessScale
            FableSolHdrPolicy.fillContinuousTransmissionPeaks(
                scaledTransmissionPeaks,
                hdrExcessScale
            )
            GLES30.glUniform1fv(
                waterProgram.uniform("uHdrTransmissionPeaks[0]"),
                FableSolSpec.N_LAYERS,
                scaledTransmissionPeaks,
                0
            )
        }
        // D151/D152 厚度透光（SDR 透光与 HDR 透射 excess 同源）。
        GLES30.glUniform1f(
            waterProgram.uniform("uThicknessGlowStrength"),
            params.get("uplift_thick_glow").toFloat()
        )
        GLES30.glUniform1f(
            waterProgram.uniform("uGlowDerivedBoost"),
            params.get("uplift_glow_boost").toFloat()
        )
        GLES30.glUniform1fv(
            waterProgram.uniform("uLayerMeanYPx[0]"),
            FableSolSpec.N_LAYERS,
            layerMeanYPx,
            0
        )
        GLES30.glUniform1f(
            waterProgram.uniform("uThicknessRangePx"),
            (22.0 * density).toFloat()
        )
        // D156 波峰银边：场强 = 参数 × 音频活跃度（0.30+0.70×sparkle01，
        // 沿用闪点 sparkle 前例、HDR 峰值预算不变）。与 Python gl_renderer
        // 一比一：粗细（dp→物理 px，片元另乘层级空气透视）、光晕幅度、
        // HDR 峰值增量（峰值−1）、滑动（恒速 64dp/s 沿 +x 右滑的逆流视差，
        // 相位为 sim.t 纯函数、对 λ=240dp 取模，冻结时静止）。
        val crestRimActivity = 0.30 + 0.70 * sim.sparkle01.coerceIn(0.0, 1.0)
        GLES30.glUniform1f(
            waterProgram.uniform("uCrestRimStrength"),
            (params.get("uplift_crest_rim") * crestRimActivity).toFloat()
        )
        GLES30.glUniform1f(
            waterProgram.uniform("uCrestRimWidthPx"),
            (params.get("uplift_rim_width") * density).toFloat()
        )
        GLES30.glUniform1f(
            waterProgram.uniform("uCrestRimHaloAmp"),
            params.get("uplift_rim_halo").toFloat()
        )
        GLES30.glUniform1f(
            waterProgram.uniform("uCrestRimPeakBoost"),
            // uplift_rim_peak 仍是 3.6 档下的相对预算锚点；用户强度经增量倍率相乘。
            ((params.get("uplift_rim_peak") - 1.0).coerceAtLeast(0.0) * hdrExcessScale).toFloat()
        )
        // v18：λ=360dp（取模必须等于波长，否则相位回绕跳变）；深度 0.60
        // （段间谷底 0.40，过渡更绵）。与 Python gl_renderer 一比一。
        GLES30.glUniform1f(
            waterProgram.uniform("uCrestRimSlidePhase"),
            ((64.0 * sim.t) % 360.0 * density).toFloat()
        )
        GLES30.glUniform1f(
            waterProgram.uniform("uCrestRimSlideScale"),
            (1.0 / (360.0 * density)).toFloat()
        )
        GLES30.glUniform1f(
            waterProgram.uniform("uCrestRimSlideDepth"),
            (0.60 * params.get("uplift_rim_slide")).toFloat()
        )
        // D156 v17 太阳柱：顶点高亮只在太阳柱内的波峰出现（每层 1~2 处）。
        GLES30.glUniform1f(
            waterProgram.uniform("uCrestRimSpanX0Px"), crestRimX0Px
        )
        GLES30.glUniform1f(
            waterProgram.uniform("uCrestRimSpanPx"), crestRimSpanPx
        )
    }

    /** Thing 色未变化时，逐层材质数组无需每帧重复跨 JNI 上传。 */
    private fun uploadWaterMaterialUniforms() {
        GLES30.glUniform3fv(waterProgram.uniform("uLayerStart[0]"), FableSolSpec.N_LAYERS, layerStart, 0)
        GLES30.glUniform3fv(waterProgram.uniform("uLayerStop1[0]"), FableSolSpec.N_LAYERS, layerStop1, 0)
        GLES30.glUniform3fv(waterProgram.uniform("uLayerStop2[0]"), FableSolSpec.N_LAYERS, layerStop2, 0)
        GLES30.glUniform3fv(waterProgram.uniform("uLayerEnd[0]"), FableSolSpec.N_LAYERS, layerEnd, 0)
        GLES30.glUniform3fv(
            waterProgram.uniform("uLayerSubsurfaceStart[0]"),
            FableSolSpec.N_LAYERS,
            layerSubsurfaceStart,
            0
        )
        GLES30.glUniform3fv(
            waterProgram.uniform("uLayerSubsurfaceStop1[0]"),
            FableSolSpec.N_LAYERS,
            layerSubsurfaceStop1,
            0
        )
        GLES30.glUniform3fv(
            waterProgram.uniform("uLayerSubsurfaceStop2[0]"),
            FableSolSpec.N_LAYERS,
            layerSubsurfaceStop2,
            0
        )
        GLES30.glUniform3fv(
            waterProgram.uniform("uLayerSubsurfaceEnd[0]"),
            FableSolSpec.N_LAYERS,
            layerSubsurfaceEnd,
            0
        )
        GLES30.glUniform1fv(waterProgram.uniform("uLayerAlpha[0]"), FableSolSpec.N_LAYERS, layerAlpha, 0)
        uploadEnvironmentUniforms(waterProgram)
    }

    /** 程序链接后不再变化的逐层曲线只上传一次，避免每帧重复 JNI/driver 调用。 */
    private fun uploadStaticWaterUniforms() {
        GLES30.glUniform1fv(
            waterProgram.uniform("uMacroLightWeights[0]"),
            FableSolSpec.N_LAYERS,
            FableSolMaterialPolicy.MACRO_LIGHT_WEIGHTS,
            0
        )
        GLES30.glUniform1fv(
            waterProgram.uniform("uMacroShadowWeights[0]"),
            FableSolSpec.N_LAYERS,
            FableSolMaterialPolicy.MACRO_SHADOW_WEIGHTS,
            0
        )
        // D154：厚度透光独立权重表。
        GLES30.glUniform1fv(
            waterProgram.uniform("uThicknessGlowWeights[0]"),
            FableSolSpec.N_LAYERS,
            FableSolMaterialPolicy.THICKNESS_GLOW_WEIGHTS,
            0
        )
        // D156 波峰银边逐层存在度。
        GLES30.glUniform1fv(
            waterProgram.uniform("uCrestRimWeights[0]"),
            FableSolSpec.N_LAYERS,
            FableSolMaterialPolicy.CREST_RIM_WEIGHTS,
            0
        )
        // uHdrTransmissionPeaks 随用户 HDR 强度缩放，改由 uploadWaterUniforms
        // 在增量倍率变化时重传（D204），不再属于链接后不变的静态曲线。
    }

    private fun putSubsurfaceColor(layer: Int, palette: FableSolDepthScatteringPolicy.Palette,
                                   subsurfaceTarget: FloatArray) {
        putColor(subsurfaceTarget, layer, palette.subsurface)
    }

    private fun putColor(target: FloatArray, index: Int, color: IntArray) {
        val offset = index * 3
        target[offset] = color[0] / 255f
        target[offset + 1] = color[1] / 255f
        target[offset + 2] = color[2] / 255f
    }

    private fun putColor(target: FloatArray, color: IntArray) {
        target[0] = color[0] / 255f
        target[1] = color[1] / 255f
        target[2] = color[2] / 255f
    }

    private fun lerp(a: Double, b: Double, fraction: Double): Double = a + (b - a) * fraction

    private fun checkGl(operation: String) {
        val error = GLES30.glGetError()
        check(error == GLES30.GL_NO_ERROR) {
            "$operation failed: GL 0x${Integer.toHexString(error)}"
        }
    }

    private companion object {
        const val TARGET_FRAME_SECONDS = 1.0 / 60.0
        const val MAX_DT_SECONDS = 0.05
        // 颜色过渡：总时长与揭示软带宽（新色从右缘推进到左缘）。
        const val COLOR_TRANSITION_MS = 1600f
        const val COLOR_REVEAL_SOFT_DP = 72.0
        const val IDLE_SILENCE_MS = 200L
        const val FILL_EXTRA_DP = 80.0
        const val PROJECTED_MINIMUM_SPACING_RATIO = 0.12
        const val GL_ERROR_CHECK_INTERVAL_FRAMES = 129
        const val TARGET_MSAA_SAMPLES = 4
        const val PREPARED_PRESENTATION_ALPHA = 0.16f
        val WHITE = intArrayOf(255, 255, 255)
    }
}

/** 光学 shader 输出预乘 RGB；覆盖只混合 RGB，保持环境/水面 framebuffer alpha。 */
internal object FableSolGlOpticalBlendPolicy {
    const val RGB_SOURCE_FACTOR = GLES30.GL_ONE
    const val RGB_DESTINATION_FACTOR = GLES30.GL_ONE_MINUS_SRC_ALPHA
    const val ALPHA_SOURCE_FACTOR = GLES30.GL_ZERO
    const val ALPHA_DESTINATION_FACTOR = GLES30.GL_ONE

    fun resultingAlpha(destinationAlpha: Double): Double = destinationAlpha
}
