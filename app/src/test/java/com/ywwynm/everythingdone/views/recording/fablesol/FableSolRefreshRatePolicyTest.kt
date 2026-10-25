package com.ywwynm.everythingdone.views.recording.fablesol

import org.junit.Assert.*
import org.junit.Test

class FableSolRefreshRatePolicyTest {
    @Test fun highestKeepsResolutionAndDoesNotStopAtNinetyOrOneTwenty() {
        val modes = listOf(
            FableSolRefreshRatePolicy.Mode(1, 1216, 2640, 60f),
            FableSolRefreshRatePolicy.Mode(2, 1216, 2640, 90f),
            FableSolRefreshRatePolicy.Mode(3, 1216, 2640, 120f),
            FableSolRefreshRatePolicy.Mode(4, 1216, 2640, 165f),
            FableSolRefreshRatePolicy.Mode(5, 1080, 2344, 240f),
            FableSolRefreshRatePolicy.Mode(6, 1216, 2640, Float.NaN))
        val best = requireNotNull(FableSolRefreshRatePolicy.highest(modes, 1216, 2640))
        assertEquals(4, best.id)
        val pacer = FableSolFramePacer(120.0)
        pacer.setTargetFps(best.hz.toDouble())
        val rendered = (0 until 330).count { pacer.shouldRender((it * 1e9 / 165).toLong()) }
        assertEquals("165 Hz 回调不能继续被固定 120 节拍器丢弃", 330, rendered)
    }

    @Test fun noMatchingModeDoesNotRequestAnotherResolution() {
        assertNull(FableSolRefreshRatePolicy.highest(listOf(
            FableSolRefreshRatePolicy.Mode(1, 1080, 2400, 144f)), 1440, 3200))
        assertNull(FableSolRefreshRatePolicy.highest(emptyList(), 1440, 3200))
    }
}
