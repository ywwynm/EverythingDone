package com.ywwynm.everythingdone.views.recording.fablesol

import kotlin.math.*

/** 可见覆盖范围与作者物理容器分离；缓冲尺寸由真实视口决定，构图偏移保持基础水位。 */
internal object FableSolViewportCoverage {
    const val PERSPECTIVE_DENOMINATOR = 1.0 + .16 * 1.1
    const val MAX_ORBIT_DP = 10.0
    private const val EDGE_GUARD_DP = 48.0

    fun gridSpacingDp(width: Double, height: Double): Double {
        // 任意倾角的投影跨度不超过对角线。再计入远层透视、轨道内移、采样边界和外侧余量。
        val required = hypot(width, height) * PERSPECTIVE_DENOMINATOR +
            2 * (MAX_ORBIT_DP + EDGE_GUARD_DP)
        return max(FableSolSpec.DX_DP, required /
            (FableSolSpec.N_POINTS - 1 - 4 * PERSPECTIVE_DENOMINATOR))
    }

    fun horizontalSpanDp(width: Double, height: Double, theta: Double): Double =
        width * abs(cos(theta)) + height * abs(sin(theta))

    fun bottomDp(width: Double, height: Double, theta: Double): Double =
        (width * abs(sin(theta)) + height * abs(cos(theta))) / 2 + 2
}
