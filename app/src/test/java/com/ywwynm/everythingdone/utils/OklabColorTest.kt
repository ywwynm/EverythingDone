package com.ywwynm.everythingdone.utils

import org.junit.Assert.*
import org.junit.Test

class OklabColorTest {
    @Test fun `完整彩度区间保留离开色域后再次进入的蓝色`() {
        for (blue in listOf(1, 16, 64, 128, 192, 255)) {
            val lab = OklabColor.fromArgb((0xff shl 24) or blue)
            val ranges = OklabColor.srgbChromaRanges(lab[0], OklabColor.hue(lab))
            assertTrue("应包含蓝色的第二段有效彩度：$ranges", ranges.size >= 2)
            val chroma = OklabColor.chroma(lab)
            assertTrue(ranges.any { chroma >= it.start - 1e-8 && chroma <= it.endInclusive + 1e-8 })
            for (range in ranges) {
                val middle = (range.start + range.endInclusive) / 2
                assertTrue(OklabColor.isOklabInSrgbGamut(OklabColor.fromLch(lab[0], middle, OklabColor.hue(lab))))
            }
        }
    }

    @Test fun `sRGB 三原色符合 Oklab 参考坐标`() {
        assertArrayEquals(doubleArrayOf(0.62795536, 0.22486306, 0.12584630),
            OklabColor.fromArgb(0xffff0000.toInt()), 1e-7)
        assertArrayEquals(doubleArrayOf(0.86643961, -0.23388757, 0.17949848),
            OklabColor.fromArgb(0xff00ff00.toInt()), 1e-7)
        assertArrayEquals(doubleArrayOf(0.45201372, -0.03245698, -0.31152815),
            OklabColor.fromArgb(0xff0000ff.toInt()), 1e-7)
    }

    @Test fun `全 RGB 网格及黑白边界往返不损失八位颜色`() {
        for (r in 0..255 step 17) for (g in 0..255 step 17) for (b in 0..255 step 17) {
            val color = (0xff shl 24) or (r shl 16) or (g shl 8) or b
            assertEquals(color, OklabColor.toArgb(OklabColor.fromArgb(color)))
        }
        assertEquals(0xff000000.toInt(), OklabColor.toArgb(OklabColor.fromLch(0.0, 0.0, 129.0)))
        assertEquals(0xffffffff.toInt(), OklabColor.toArgb(OklabColor.fromLch(1.0, 0.0, 129.0)))
    }

    @Test fun `每种色相和明度都查找到自身的 sRGB 彩度边界`() {
        for (step in 1..9) for (hue in 0 until 360 step 15) {
            val lightness = step / 10.0
            val maximum = OklabColor.maximumSrgbChroma(lightness, Math.toRadians(hue.toDouble()), 1.0)
            assertTrue(maximum > 0.0)
            assertTrue(OklabColor.isOklabInSrgbGamut(OklabColor.fromLch(lightness, maximum, hue.toDouble())))
            assertFalse(OklabColor.isOklabInSrgbGamut(OklabColor.fromLch(lightness, maximum + 0.001, hue.toDouble())))
        }
    }

    @Test fun `越界颜色压缩彩度时保留明度及色相`() {
        val source = OklabColor.fromLch(0.65, 0.8, 129.0)
        val mapped = OklabColor.gamutMappedOklab(source)
        assertEquals(0.65, mapped[0], 1e-12)
        assertEquals(129.0, OklabColor.hue(mapped), 1e-9)
        assertTrue(OklabColor.isOklabInSrgbGamut(mapped))
        assertTrue(OklabColor.chroma(mapped) < OklabColor.chroma(source))
    }
}
