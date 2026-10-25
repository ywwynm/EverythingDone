package com.ywwynm.everythingdone.views.recording.fablesol

import android.graphics.Color
import com.ywwynm.everythingdone.utils.OklabColor
import kotlin.math.roundToInt

/**
 * 颜色工具（对应 canvas.py 的颜色函数）：sRGB↔线性、OKLab 感知混色、HLS 偏色。
 * rgb 统一用 IntArray(3)（r,g,b，0..255）表示，避免频繁装箱。
 */
object FableSolColor {

    fun rgb(r: Int, g: Int, b: Int): IntArray = intArrayOf(r, g, b)

    fun fromColor(c: Int): IntArray = intArrayOf(Color.red(c), Color.green(c), Color.blue(c))

    fun toColor(rgb: IntArray, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), rgb[0], rgb[1], rgb[2])

    /** 线性 RGB 插值（_mix / _lerp_rgb）。 */
    fun mix(c: IntArray, other: IntArray, f: Double): IntArray = intArrayOf(
        (c[0] + (other[0] - c[0]) * f).roundToInt(),
        (c[1] + (other[1] - c[1]) * f).roundToInt(),
        (c[2] + (other[2] - c[2]) * f).roundToInt()
    )

    fun rgbToOklab(c: IntArray): DoubleArray = OklabColor.rgbToOklab(c)

    fun oklabToRgb(lab: DoubleArray): IntArray = OklabColor.oklabToRgb(lab)

    /** 保持原有色域映射接口，数学实现与新建记事取色共用。 */
    fun gamutMappedOklab(lab: DoubleArray): DoubleArray = OklabColor.gamutMappedOklab(lab)

    fun oklabToRgbGamutMapped(lab: DoubleArray): IntArray = OklabColor.oklabToRgbGamutMapped(lab)

    fun isOklabInSrgbGamut(lab: DoubleArray): Boolean = OklabColor.isOklabInSrgbGamut(lab)

    fun maximumSrgbChroma(lightness: Double, hueRadians: Double, maximum: Double): Double =
        OklabColor.maximumSrgbChroma(lightness, hueRadians, maximum)

    /** OKLab 空间线性插值（_mix_oklab），避免透明叠层发灰。 */
    fun mixOklab(c1: IntArray, c2: IntArray, f: Double): IntArray {
        val t = f.coerceIn(0.0, 1.0)
        val a = rgbToOklab(c1)
        val b = rgbToOklab(c2)
        return oklabToRgb(doubleArrayOf(
            a[0] * (1.0 - t) + b[0] * t,
            a[1] * (1.0 - t) + b[1] * t,
            a[2] * (1.0 - t) + b[2] * t
        ))
    }

    /** 色相偏移（_shift_hue），单位度。经 HLS 空间旋转 hue。 */
    fun shiftHue(c: IntArray, degrees: Double): IntArray {
        val hls = rgbToHls(c[0] / 255.0, c[1] / 255.0, c[2] / 255.0)
        val h = (hls[0] + degrees / 360.0).let { it - Math.floor(it) }  // % 1.0
        val out = hlsToRgb(h, hls[1], hls[2])
        return intArrayOf(
            (out[0] * 255).roundToInt(), (out[1] * 255).roundToInt(), (out[2] * 255).roundToInt()
        )
    }

    /** 色相向 target 有界旋转（_hue_toward）：透射色偏移从本色出发、幅度设上限。 */
    fun hueToward(c: IntArray, targetDeg: Double, maxDeg: Double): IntArray {
        val hls = rgbToHls(c[0] / 255.0, c[1] / 255.0, c[2] / 255.0)
        if (hls[2] < 1e-4) return c  // 无彩色没有色相可言
        var delta = (targetDeg - hls[0] * 360.0 + 180.0) % 360.0
        if (delta < 0) delta += 360.0
        delta -= 180.0
        return shiftHue(c, delta.coerceIn(-maxDeg, maxDeg))
    }

    /** 固定 OKLab 色相、优先保持绝对彩度，在 sRGB 边界才压缩彩度。 */
    fun withOklabLightness(c: IntArray, lightness: Double): IntArray {
        val lab = rgbToOklab(c)
        lab[0] = lightness.coerceIn(0.0, 1.0)
        return oklabToRgbGamutMapped(lab)
    }

    /** OKLab 提亮，不向白点混色，也不会自动反向压暗。 */
    fun lightenOklab(c: IntArray, dl: Double): IntArray {
        if (dl <= 0.0) return c.copyOf()
        val lab = rgbToOklab(c)
        lab[0] = (lab[0] + dl).coerceIn(0.0, 1.0)
        return oklabToRgbGamutMapped(lab)
    }

    /** OKLab 降明度、固定色相并优先保持绝对彩度；近黑时安全收敛到黑。 */
    fun darkenOklab(c: IntArray, dl: Double): IntArray {
        if (dl <= 0.0) return c.copyOf()
        val lab = rgbToOklab(c)
        lab[0] = (lab[0] - dl).coerceIn(0.0, 1.0)
        return oklabToRgbGamutMapped(lab)
    }


    // ---- colorsys 端口（0..1） ----
    private fun rgbToHls(r: Double, g: Double, b: Double): DoubleArray {
        val maxc = maxOf(r, g, b)
        val minc = minOf(r, g, b)
        val sumc = maxc + minc
        val rangec = maxc - minc
        val l = sumc / 2.0
        if (minc == maxc) return doubleArrayOf(0.0, l, 0.0)
        val s = if (l <= 0.5) rangec / sumc else rangec / (2.0 - maxc - minc)
        val rc = (maxc - r) / rangec
        val gc = (maxc - g) / rangec
        val bc = (maxc - b) / rangec
        var h = when (maxc) {
            r -> bc - gc
            g -> 2.0 + rc - bc
            else -> 4.0 + gc - rc
        }
        h = (h / 6.0).let { it - Math.floor(it) }  // % 1.0
        return doubleArrayOf(h, l, s)
    }

    private fun hlsToRgb(h: Double, l: Double, s: Double): DoubleArray {
        if (s == 0.0) return doubleArrayOf(l, l, l)
        val m2 = if (l <= 0.5) l * (1.0 + s) else l + s - l * s
        val m1 = 2.0 * l - m2
        return doubleArrayOf(hlsV(m1, m2, h + 1.0 / 3.0), hlsV(m1, m2, h), hlsV(m1, m2, h - 1.0 / 3.0))
    }

    private fun hlsV(m1: Double, m2: Double, hueIn: Double): Double {
        val hue = hueIn.let { it - Math.floor(it) }  // % 1.0
        return when {
            hue < 1.0 / 6.0 -> m1 + (m2 - m1) * hue * 6.0
            hue < 0.5 -> m2
            hue < 2.0 / 3.0 -> m1 + (m2 - m1) * (2.0 / 3.0 - hue) * 6.0
            else -> m1
        }
    }
}
