package com.ywwynm.everythingdone.views.recording.fablesol

/** 首页连续交互取同分辨率的最高可用模式；不把当前低刷新率或固定 120 当作上限。 */
internal object FableSolRefreshRatePolicy {
    data class Mode(val id: Int, val width: Int, val height: Int, val hz: Float)

    fun highest(modes: List<Mode>, width: Int, height: Int): Mode? = modes
        .filter { it.width == width && it.height == height && it.hz.isFinite() && it.hz > 0f }
        .maxByOrNull { it.hz }
}
