package com.ywwynm.everythingdone.views.recording.fablesol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.floor
import kotlin.random.Random

class FableSolPixelBoundsTest {
    @Test fun `空光源不会凭空产生卷积范围`() {
        assertTrue(FableSolPixelBounds.EMPTY.expanded(27f, 9f, 100, 101).empty)
        assertTrue(FableSolPixelBounds.quad(-90f, -90f, 3f, 101, 201, 50, 100).empty)
    }

    @Test fun `小数卷积与边缘钳制的全部非零采样都在范围内`() {
        val random = Random(216)
        val width = 41; val height = 63
        repeat(120) {
            val cx = random.nextDouble(-12.0, 94.0).toFloat()
            val cy = random.nextDouble(-12.0, 138.0).toFloat()
            val radius = random.nextDouble(0.5, 12.0).toFloat()
            var bounds = FableSolPixelBounds.quad(cx, cy, radius, 83, 127, width, height)
            var values = Array(height) { y -> BooleanArray(width) { x ->
                val px = (x + .5) * 83 / width
                val py = 127 - (y + .5) * 127 / height
                px >= cx - radius && px <= cx + radius && py >= cy - radius && py <= cy + radius
            } }
            for ((horizontal, taps) in listOf(true to 4, false to 4, true to 12, false to 12)) {
                val spacing = random.nextDouble(1.0, 3.6).toFloat()
                bounds = bounds.expanded(if (horizontal) taps * spacing else 0f,
                    if (horizontal) 0f else taps * spacing, width, height)
                val input = values
                values = Array(height) { y -> BooleanArray(width) { x ->
                    (-taps..taps).any { tap ->
                        val source = (if (horizontal) x else y) + tap * spacing.toDouble()
                        val a = floor(source).toInt(); val b = a + 1
                        if (horizontal) input[y][a.coerceIn(0, width - 1)] || input[y][b.coerceIn(0, width - 1)]
                        else input[a.coerceIn(0, height - 1)][x] || input[b.coerceIn(0, height - 1)][x]
                    }
                } }
                for (y in 0 until height) for (x in 0 until width) if (values[y][x]) {
                    assertTrue("非零采样 ($x,$y) 被裁切：$bounds", x in bounds.left until bounds.right && y in bounds.bottom until bounds.top)
                }
            }
        }
    }

    @Test fun `并集保留分散光源且不扩展空区域`() {
        val a = FableSolPixelBounds(10, 20, 16, 27)
        val b = FableSolPixelBounds(60, 9, 72, 36)
        assertEquals(a, a.union(FableSolPixelBounds.EMPTY))
        assertEquals(FableSolPixelBounds(10, 9, 72, 36), a.union(b))
    }
}
