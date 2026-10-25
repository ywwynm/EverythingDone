package com.ywwynm.everythingdone.views.recording.fablesol

import kotlin.math.atan2
import kotlin.math.hypot

/** 每次首页录入独立的真实姿态通道，中性预热值和已结束会话不能进入这里。 */
internal class FableSolHomeTiltSession(private val requestFrame: () -> Unit = {}) {
    internal val inbox = FableSolGravityInbox()
    @Volatile internal var visible = false
        private set
    @Volatile internal var closed = false
        private set
    @Volatile internal var initialized = false

    fun offer(x: Float, y: Float, z: Float) {
        if (closed || !x.isFinite() || !y.isFinite() || !z.isFinite() ||
            x * x + y * y + z * z < 1e-6f) return
        inbox.offer(x, y, z)
        // 冻结预备帧也要能对齐首姿态。稳态仍由既有高刷循环消费，不逐样本调度绘制。
        if (!visible || !initialized) requestFrame()
    }

    fun startPresentation() { visible = true }
    fun close() { closed = true }
}

/** 渲染线程拥有的初始化状态；GL / Canvas 使用相同规则，声音与常规倾斜物理不在此重置。 */
internal class FableSolHomeTiltState {
    private var session: FableSolHomeTiltSession? = null
    private val scratch = FloatArray(3)
    private var consumed = 0
    private var ready = false
    private var alignmentStartNs = 0L
    private var fromRoll = 0.0
    private var fromPitch = 0.0
    private var targetRoll = 0.0
    private var targetPitch = 0.0

    fun reset() {
        session = null; consumed = 0; ready = false; alignmentStartNs = 0L
    }

    fun needsFrame(source: FableSolHomeTiltSession?): Boolean {
        if (source == null || source.closed) return false
        if (source !== session) return source.inbox.hasUpdateAfter(0)
        return alignmentStartNs != 0L ||
            ((!source.visible || !ready) && source.inbox.hasUpdateAfter(consumed))
    }

    /** 返回是否改变了姿态；冻结时也要重新合成静止水面，不能继续呈现中性缓存。 */
    fun apply(sim: FableSolSimulation, source: FableSolHomeTiltSession, timeNs: Long, paused: Boolean): Boolean {
        if (source.closed) return false
        if (source !== session) {
            reset(); session = source
        }
        // 既有冻结仍冻结运动；唯一例外是尚未建立的首页初始姿态。
        if (ready && source.visible && paused) return false
        val sequence = source.inbox.drainLatest(consumed, scratch)
        val updated = sequence != consumed
        if (updated) {
            val rawRoll = Math.toDegrees(atan2(scratch[0].toDouble(), scratch[1].toDouble()))
            val reference = if (consumed == 0) sim.thetaDeg else targetRoll
            targetRoll = reference + nearestDelta(rawRoll - reference)
            targetPitch = Math.toDegrees(atan2(scratch[2].toDouble(), hypot(scratch[0].toDouble(), scratch[1].toDouble())))
            consumed = sequence
        }
        if (consumed == 0) return false
        if (!source.visible) {
            if (!updated) return false
            sim.setTilt(targetRoll, snap = true)
            sim.setPitch(targetPitch, snap = true)
            ready = true; source.initialized = true
            return true
        }
        if (ready) {
            if (!updated) return false
            sim.setTilt(targetRoll)
            sim.setPitch(targetPitch)
            return true
        }
        // 首样本迟到：视角和物理平衡一起平滑对齐，整个过程不注入虚构的转动冲量。
        if (alignmentStartNs == 0L) {
            alignmentStartNs = timeNs.coerceAtLeast(1L)
            fromRoll = sim.thetaDeg; fromPitch = sim.pitchDeg
        }
        val q = ((timeNs - alignmentStartNs).toDouble() / ALIGNMENT_NS).coerceIn(0.0, 1.0)
        val eased = q * q * q * (q * (q * 6 - 15) + 10)
        sim.setTilt(fromRoll + (targetRoll - fromRoll) * eased, snap = true)
        sim.setPitch(fromPitch + (targetPitch - fromPitch) * eased, snap = true)
        if (q >= 1.0) {
            ready = true; source.initialized = true; alignmentStartNs = 0L
        }
        return true
    }

    private fun nearestDelta(value: Double): Double {
        val delta = value % 360.0
        return if (delta <= -180) delta + 360 else if (delta > 180) delta - 360 else delta
    }

    companion object { internal const val ALIGNMENT_NS = 240_000_000L }
}
