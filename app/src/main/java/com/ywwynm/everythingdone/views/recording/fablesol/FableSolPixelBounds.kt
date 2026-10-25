package com.ywwynm.everythingdone.views.recording.fablesol

import kotlin.math.ceil
import kotlin.math.floor

/** 半开像素范围，坐标从左下角起算；只裁去有限卷积核不可能采到非零值的区域。 */
internal data class FableSolPixelBounds(val left: Int, val bottom: Int, val right: Int, val top: Int) {
    val width: Int get() = (right - left).coerceAtLeast(0)
    val height: Int get() = (top - bottom).coerceAtLeast(0)
    val empty: Boolean get() = width == 0 || height == 0

    fun clipped(width: Int, height: Int) = FableSolPixelBounds(
        left.coerceIn(0, width), bottom.coerceIn(0, height),
        right.coerceIn(0, width), top.coerceIn(0, height))

    fun union(other: FableSolPixelBounds): FableSolPixelBounds = when {
        empty -> other
        other.empty -> this
        else -> FableSolPixelBounds(minOf(left, other.left), minOf(bottom, other.bottom),
            maxOf(right, other.right), maxOf(top, other.top))
    }

    /** LINEAR 采样额外留一个完整纹素；向外取整，不能裁掉小数间隔核的末端。 */
    fun expanded(x: Float, y: Float, width: Int, height: Int): FableSolPixelBounds {
        if (empty) return this
        val dx = ceil(x.toDouble()).toInt() + 1
        val dy = ceil(y.toDouble()).toInt() + 1
        return FableSolPixelBounds(left - dx, bottom - dy, right + dx, top + dy).clipped(width, height)
    }

    companion object {
        val EMPTY = FableSolPixelBounds(0, 0, 0, 0)
        fun quad(centerX: Float, centerY: Float, extent: Float,
                 viewportWidth: Int, viewportHeight: Int, targetWidth: Int, targetHeight: Int): FableSolPixelBounds {
            val sx = targetWidth.toDouble() / viewportWidth
            val sy = targetHeight.toDouble() / viewportHeight
            // 与精灵顶点相同的 Float 加减；额外两像素涵盖投影及光栅化舍入。
            return FableSolPixelBounds(
                floor((centerX - extent) * sx).toInt() - 2,
                floor((viewportHeight - (centerY + extent)) * sy).toInt() - 2,
                ceil((centerX + extent) * sx).toInt() + 2,
                ceil((viewportHeight - (centerY - extent)) * sy).toInt() + 2
            ).clipped(targetWidth, targetHeight)
        }
    }
}
