package com.ywwynm.everythingdone.views.recording.fablesol

import com.ywwynm.everythingdone.views.recording.fablesol.FableSolSpec.DX_DP
import com.ywwynm.everythingdone.views.recording.fablesol.FableSolSpec.HEIGHT_DP
import com.ywwynm.everythingdone.views.recording.fablesol.FableSolSpec.MARGIN_DP
import com.ywwynm.everythingdone.views.recording.fablesol.FableSolSpec.N_LAYERS
import com.ywwynm.everythingdone.views.recording.fablesol.FableSolSpec.N_POINTS
import com.ywwynm.everythingdone.views.recording.fablesol.FableSolSpec.PHYSICS_DT
import kotlin.math.*

/**
 * 首页独立的倾斜回弹场。参考音频弹窗的尺度推进原波动方程，再按横向比例映射回首页。
 * 真实容器的体积、声音波、全屏覆盖和光学采样均不改；扩大画外网格不再改写倾斜边界。
 * 每层只由原有层 worker 访问；边界更新与映射参数只在模拟所有者线程写入。
 */
internal class FableSolHomeTiltResponse(private val layers: Array<FableSolLayerSim>) {
    private val grid = DoubleArray(N_POINTS) { (it - (N_POINTS - 1) / 2.0) * DX_DP }
    private val waves = Array(N_LAYERS) { FableSolDynamicWave(N_POINTS, DX_DP) }
    private val shapes = Array(N_LAYERS) { layer ->
        val rng = FableSolRng(4200L + layer * 17)
        val length = rng.uniform(220.0, 420.0); val phase = rng.uniform(0.0, 2.0 * PI)
        DoubleArray(N_POINTS) { 1.0 + .14 * sin(2 * PI * grid[it] / length + phase) }
    }
    private val sponge = Array(N_LAYERS) { DoubleArray(N_POINTS) { 1.0 } }
    private val speed = Array(N_LAYERS) { DoubleArray(N_POINTS) { 1.0 } }
    private val friction = Array(N_LAYERS) { DoubleArray(N_POINTS) { 1.0 } }
    private val viscosity = Array(N_LAYERS) { DoubleArray(N_POINTS) }
    private val taper = Array(N_LAYERS) { DoubleArray(N_POINTS) { 1.0 } }
    private val mapped = Array(N_LAYERS) { DoubleArray(N_POINTS) }
    private val sourceIndex = IntArray(N_POINTS)
    private val sourceFraction = DoubleArray(N_POINTS)
    private val sourceGain = DoubleArray(N_POINTS)
    private var mappedWidth = Double.NaN
    private var mappedSpacing = Double.NaN
    private var scale = 1.0
    private var lastUpdate = Double.NEGATIVE_INFINITY
    private var revision = 0
    private var nextLayer = N_LAYERS
    private var keySpan = Double.NaN
    private var keyBlend = Double.NaN
    private var keySoft = Double.NaN
    private var keyAgitation = Double.NaN
    private var span = 0.0
    private var blend = 0.0
    private var soft = 0.0
    private var agitation = 0.0

    fun setSampling(actualGrid: DoubleArray, widthDp: Double) {
        val spacing = actualGrid[1] - actualGrid[0]
        if (mappedWidth == widthDp && mappedSpacing == spacing) return
        mappedWidth = widthDp; mappedSpacing = spacing
        scale = widthDp / REFERENCE_WIDTH_DP
        val half = grid.last()
        for (n in 0 until N_POINTS) {
            val u = actualGrid[n] / scale
            val position = ((u + half) / DX_DP).coerceIn(0.0, N_POINTS - 1.0)
            val lo = position.toInt().coerceAtMost(N_POINTS - 2)
            sourceIndex[n] = lo
            sourceFraction[n] = position - lo
            // 画外尾端连续归零；仅影响参考网格以外，不截断首页水体或改变渲染范围。
            val edge = ((abs(u) - half) / 48.0).coerceIn(0.0, 1.0)
            sourceGain[n] = scale * (1 - edge * edge * (3 - 2 * edge))
        }
    }

    /** 与原模拟相同的边界更新节拍和系数；参考尺寸只用于这份倾斜回弹场。 */
    fun updateBoundary(theta: Double, wallBlend: Double, wallSoft: Double,
                       agit: Double, time: Double, budget: Int): Int {
        if (budget <= 0) return 0
        if (nextLayer == N_LAYERS) {
            val nextSpan = REFERENCE_WIDTH_DP * abs(cos(theta)) + HEIGHT_DP * abs(sin(theta))
            val ks = round(nextSpan, 1); val kb = round(wallBlend, 2)
            val kw = round(wallSoft, 2); val ka = round(agit, 1)
            if (ks == keySpan && kb == keyBlend && kw == keySoft && ka == keyAgitation) return 0
            if (revision > 0 && time - lastUpdate < FableSolSimulation.BOUNDARY_PROFILE_DT) return 0
            keySpan = ks; keyBlend = kb; keySoft = kw; keyAgitation = ka
            span = nextSpan; blend = wallBlend; soft = wallSoft; agitation = ka
            lastUpdate = time; revision++; nextLayer = 0
        }
        val start = nextLayer
        val end = min(N_LAYERS, start + if (revision == 1) N_LAYERS else budget)
        val edge = span / 2
        val effectiveSoft = min(soft * (1 + .9 * agitation), 1.0)
        for (i in start until end) {
            val ls = layers[i]
            val wall = edge + 2 * DX_DP + ls.wallOff * blend
            for (n in 0 until (N_POINTS + 1) / 2) {
                val u = abs(grid[n])
                val q = ((u - edge - FableSolSimulation.SPONGE_FREE_DP) / MARGIN_DP).coerceIn(0.0, 1.0)
                val approach = ((u - (wall - ls.wallRamp)) / ls.wallRamp).coerceIn(0.0, 1.0)
                val profile = q * q * (1 - blend) + ((u - wall) / 24).coerceIn(0.0, 1.0) * 2 * blend
                val absorb = approach * approach * (7 * ls.wallAbsorb * effectiveSoft) * blend
                val sp = exp(-PHYSICS_DT * FableSolSimulation.SPONGE_RATE * profile)
                val fr = exp(-PHYSICS_DT * absorb)
                val vi = (approach * approach * ls.wallVisc * (.4 + effectiveSoft) * blend + .055 * agitation).coerceIn(0.0, .30)
                val cs = 1 - blend * ((u - wall) / (2 * DX_DP)).coerceIn(0.0, 1.0)
                val ct = ((u - wall) / 24).coerceIn(0.0, 1.0)
                val lt = (1 - .7 * approach * blend) * (1 - ct * ct * blend)
                val mirror = N_POINTS - 1 - n
                sponge[i][n] = sp; sponge[i][mirror] = sp
                friction[i][n] = fr; friction[i][mirror] = fr
                viscosity[i][n] = vi; viscosity[i][mirror] = vi
                speed[i][n] = cs; speed[i][mirror] = cs
                taper[i][n] = lt; taper[i][mirror] = lt
            }
        }
        nextLayer = end
        return end - start
    }

    fun advanceLayer(layer: Int, impulse: Double, waveSpeed: Double, halfLife: Double, flow: Double) {
        val wave = waves[layer]
        if (abs(impulse) > 1e-9) {
            val weights = taper[layer]; val shape = shapes[layer]
            for (n in 0 until N_POINTS) wave.u[n] -= impulse * grid[n] * weights[n] * shape[n]
        }
        wave.step(PHYSICS_DT, waveSpeed, halfLife, sponge[layer], speed[layer],
            friction[layer], viscosity[layer], flow)
    }

    fun sampleLayer(layer: Int): DoubleArray {
        val source = waves[layer].u
        val output = mapped[layer]
        var mean = 0.0
        for (n in 0 until N_POINTS) {
            val lo = sourceIndex[n]; val f = sourceFraction[n]
            output[n] = (source[lo] * (1 - f) + source[lo + 1] * f) * sourceGain[n]
            mean += output[n]
        }
        // 倾斜回弹只改变轮廓，不能因全屏采样范围不同抬高或降低基础水位。
        mean /= N_POINTS
        for (n in 0 until N_POINTS) output[n] -= mean
        return output
    }

    private fun round(value: Double, decimals: Int): Double {
        val factor = 10.0.pow(decimals)
        return Math.round(value * factor) / factor
    }

    companion object {
        // 沿用音频弹窗的 280 dp 参考尺度（实际弹窗仍随测量尺寸变化），不替代首页容器宽度。
        private const val REFERENCE_WIDTH_DP = 280.0
    }
}
