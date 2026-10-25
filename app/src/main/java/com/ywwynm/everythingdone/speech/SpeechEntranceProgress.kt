package com.ywwynm.everythingdone.speech

/** 进退场只累计可绘制的帧步长；退场使用入场曲线的时间反向。 */
internal class SpeechEntranceProgress(durationScale: Float = 1f, private val reversing: Boolean = false) {
    private val durationNs = (180_000_000.0 * durationScale.coerceAtLeast(0f)).toLong()
    private var previousNs: Long? = null
    private var elapsedNs = 0L
    val finished: Boolean get() = elapsedNs >= durationNs

    fun advance(frameTimeNs: Long): Float {
        val previous = previousNs
        if (previous == null) previousNs = frameTimeNs
        else if (frameTimeNs > previous) {
            elapsedNs = (elapsedNs + (frameTimeNs - previous).coerceAtMost(16_666_667L)).coerceAtMost(durationNs)
            previousNs = frameTimeNs
        }
        val fraction = if (durationNs == 0L) 1f else elapsedNs.toFloat() / durationNs
        return if (reversing) fraction * fraction else 1f - (1f - fraction) * (1f - fraction)
    }
}
