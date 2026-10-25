package com.ywwynm.everythingdone.utils

import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * sRGB 与 OKLab／OKLCH 的公共数学实现，不依赖 Android。
 * 从 FableSolColor 提取，保留原矩阵、精度及色域映射行为。
 * 转换依据：https://bottosson.github.io/posts/oklab/
 */
object OklabColor {
    fun fromArgb(color: Int): DoubleArray = rgbToOklab(intArrayOf(
        (color ushr 16) and 255, (color ushr 8) and 255, color and 255))

    fun toArgb(lab: DoubleArray): Int {
        val rgb = oklabToRgb(lab)
        return (0xff shl 24) or (rgb[0] shl 16) or (rgb[1] shl 8) or rgb[2]
    }

    fun fromLch(lightness: Double, chroma: Double, hueDegrees: Double): DoubleArray {
        val radians = Math.toRadians(hueDegrees)
        return doubleArrayOf(lightness, chroma * cos(radians), chroma * sin(radians))
    }

    fun chroma(lab: DoubleArray): Double = hypot(lab[1], lab[2])

    fun hue(lab: DoubleArray): Double =
        (Math.toDegrees(atan2(lab[2], lab[1])) + 360.0) % 360.0

    fun distanceSquared(first: DoubleArray, second: DoubleArray): Double {
        val dl = first[0] - second[0]
        val da = first[1] - second[1]
        val db = first[2] - second[2]
        return dl * dl + da * da + db * db
    }

    /**
     * 固定 L/h 下全部有效 sRGB 彩度区间。蓝色附近的射线可能离开色域后再次进入，
     * 不能仅从 C=0 二分第一处边界，否则会丢失高彩度蓝色。
     * 线性 RGB 每个通道都是 C 的三次多项式；收集其与 0、1 的全部交点后分段判定。
     */
    fun srgbChromaRanges(lightness: Double, hueDegrees: Double): List<ClosedFloatingPointRange<Double>> {
        val radians = Math.toRadians(hueDegrees)
        val a = cos(radians)
        val b = sin(radians)
        val kl = 0.3963377774 * a + 0.2158037573 * b
        val km = -0.1055613458 * a - 0.0638541728 * b
        val ks = -0.0894841775 * a - 1.2914855480 * b
        fun channel(wl: Double, wm: Double, ws: Double): DoubleArray = doubleArrayOf(
            (wl + wm + ws) * lightness * lightness * lightness,
            3 * lightness * lightness * (wl * kl + wm * km + ws * ks),
            3 * lightness * (wl * kl * kl + wm * km * km + ws * ks * ks),
            wl * kl * kl * kl + wm * km * km * km + ws * ks * ks * ks)
        val channels = listOf(
            channel(4.0767416621, -3.3077115913, 0.2309699292),
            channel(-1.2684380046, 2.6097574011, -0.3413193965),
            channel(-0.0041960863, -0.7034186147, 1.7076147010))
        // sRGB 的 OKLCH 彩度低于 1；只作为根搜索包围范围，不是对有效色域的风格裁切。
        val cuts = arrayListOf(0.0, 1.0)
        channels.forEach { coefficients ->
            cuts.addAll(channelRoots(coefficients, 0.0))
            cuts.addAll(channelRoots(coefficients, 1.0))
        }
        val sorted = cuts.distinct().sorted()
        val ranges = ArrayList<ClosedFloatingPointRange<Double>>()
        for (i in 0 until sorted.lastIndex) {
            val start = sorted[i]
            val end = sorted[i + 1]
            val middle = (start + end) * 0.5
            if (channels.all { polynomial(it, middle) in 0.0..1.0 }) {
                if (ranges.isNotEmpty() && ranges.last().endInclusive == start) {
                    val previousStart = ranges.removeAt(ranges.lastIndex).start
                    ranges.add(previousStart..end)
                } else ranges.add(start..end)
            }
        }
        // 纯黑／纯白可能只剩 C=0 一个可表示点。
        if (ranges.isEmpty()) ranges.add(0.0..0.0)
        return ranges
    }

    private fun polynomial(coefficients: DoubleArray, x: Double): Double =
        ((coefficients[3] * x + coefficients[2]) * x + coefficients[1]) * x + coefficients[0]

    private fun channelRoots(coefficients: DoubleArray, target: Double): List<Double> {
        val partitions = arrayListOf(0.0, 1.0)
        val a = 3 * coefficients[3]
        val b = 2 * coefficients[2]
        val c = coefficients[1]
        fun addStationary(point: Double) { if (point > 0.0 && point < 1.0) partitions.add(point) }
        if (abs(a) < 1e-14) {
            if (abs(b) >= 1e-14) addStationary(-c / b)
        } else {
            val discriminant = b * b - 4 * a * c
            if (discriminant >= 0.0) {
                val root = sqrt(discriminant)
                // 稳定二次求根，避免 b 与 sqrt(discriminant) 接近时相减损失精度。
                val q = -0.5 * (b + Math.copySign(root, b))
                addStationary(q / a)
                if (q != 0.0) addStationary(c / q)
            }
        }
        partitions.sort()
        val roots = ArrayList<Double>()
        for (i in 0 until partitions.lastIndex) {
            var low = partitions[i]
            var high = partitions[i + 1]
            val lowValue = polynomial(coefficients, low) - target
            val highValue = polynomial(coefficients, high) - target
            if (lowValue == 0.0) roots.add(low)
            if (highValue == 0.0) roots.add(high)
            if ((lowValue < 0.0 && highValue > 0.0) || (lowValue > 0.0 && highValue < 0.0)) {
                repeat(40) {
                    val mid = (low + high) * 0.5
                    val value = polynomial(coefficients, mid) - target
                    if ((value < 0.0) == (lowValue < 0.0)) low = mid else high = mid
                }
                roots.add((low + high) * 0.5)
            }
        }
        return roots
    }

    private fun linearChannel(v: Double): Double {
        val x = v / 255.0
        return if (x <= 0.04045) x / 12.92 else ((x + 0.055) / 1.055).pow(2.4)
    }

    private fun srgbChannel(v: Double): Int {
        val x = v.coerceIn(0.0, 1.0)
        val y = if (x <= 0.0031308) 12.92 * x else 1.055 * x.pow(1.0 / 2.4) - 0.055
        return (y.coerceIn(0.0, 1.0) * 255.0).roundToInt()
    }

    fun rgbToOklab(c: IntArray): DoubleArray {
        val r = linearChannel(c[0].toDouble())
        val g = linearChannel(c[1].toDouble())
        val b = linearChannel(c[2].toDouble())
        val l = 0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b
        val m = 0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b
        val s = 0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b
        val l_ = cbrt(l); val m_ = cbrt(m); val s_ = cbrt(s)
        return doubleArrayOf(
            0.2104542553 * l_ + 0.7936177850 * m_ - 0.0040720468 * s_,
            1.9779984951 * l_ - 2.4285922050 * m_ + 0.4505937099 * s_,
            0.0259040371 * l_ + 0.7827717662 * m_ - 0.8086757660 * s_
        )
    }

    fun oklabToRgb(lab: DoubleArray): IntArray {
        val linear = oklabToLinearRgb(lab)
        return intArrayOf(srgbChannel(linear[0]), srgbChannel(linear[1]), srgbChannel(linear[2]))
    }

    /** 保持 OKLab 明度与色相，把超出 sRGB 的彩度沿同一色相压回色域。 */
    fun gamutMappedOklab(lab: DoubleArray): DoubleArray {
        val source = lab.copyOf()
        source[0] = source[0].coerceIn(0.0, 1.0)
        if (isOklabInSrgbGamut(source[0], source[1], source[2])) return source
        val chroma = hypot(source[1], source[2])
        if (chroma <= ACHROMATIC_EPSILON) {
            return doubleArrayOf(source[0], 0.0, 0.0)
        }
        var low = 0.0
        var high = 1.0
        repeat(GAMUT_SEARCH_ITERATIONS) {
            val scale = (low + high) * 0.5
            if (isOklabInSrgbGamut(
                    source[0],
                    source[1] * scale,
                    source[2] * scale
                )
            ) low = scale else high = scale
        }
        return doubleArrayOf(source[0], source[1] * low, source[2] * low)
    }

    fun oklabToRgbGamutMapped(lab: DoubleArray): IntArray =
        oklabToRgb(gamutMappedOklab(lab))

    /** 判断给定 OKLab 坐标是否无需裁切即可落在 sRGB 色域内。 */
    fun isOklabInSrgbGamut(lab: DoubleArray): Boolean =
        isOklabInSrgbGamut(lab[0], lab[1], lab[2])

    /** 既有映射使用：从中性色向外二分第一段的彩度上界；完整取色应使用 [srgbChromaRanges]。 */
    fun maximumSrgbChroma(lightness: Double, hueRadians: Double, maximum: Double): Double {
        var low = 0.0
        var high = maximum.coerceAtLeast(0.0)
        if (high <= ACHROMATIC_EPSILON) return 0.0
        val hueCos = cos(hueRadians)
        val hueSin = sin(hueRadians)
        repeat(GAMUT_SEARCH_ITERATIONS) {
            val chroma = (low + high) * 0.5
            if (isOklabInSrgbGamut(
                    lightness,
                    chroma * hueCos,
                    chroma * hueSin
                )
            ) low = chroma else high = chroma
        }
        return low
    }

    private fun isOklabInSrgbGamut(lightness: Double, a: Double, b: Double): Boolean {
        val l_ = lightness + 0.3963377774 * a + 0.2158037573 * b
        val m_ = lightness - 0.1055613458 * a - 0.0638541728 * b
        val s_ = lightness - 0.0894841775 * a - 1.2914855480 * b
        val l = l_ * l_ * l_; val m = m_ * m_ * m_; val s = s_ * s_ * s_
        val red = 4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s
        val green = -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s
        val blue = -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s
        return red >= -GAMUT_EPSILON && red <= 1.0 + GAMUT_EPSILON &&
            green >= -GAMUT_EPSILON && green <= 1.0 + GAMUT_EPSILON &&
            blue >= -GAMUT_EPSILON && blue <= 1.0 + GAMUT_EPSILON
    }

    private fun oklabToLinearRgb(lab: DoubleArray): DoubleArray {
        val bigL = lab[0]; val a = lab[1]; val b = lab[2]
        val l_ = bigL + 0.3963377774 * a + 0.2158037573 * b
        val m_ = bigL - 0.1055613458 * a - 0.0638541728 * b
        val s_ = bigL - 0.0894841775 * a - 1.2914855480 * b
        val l = l_ * l_ * l_; val m = m_ * m_ * m_; val s = s_ * s_ * s_
        val r = 4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s
        val g = -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s
        val bb = -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s
        return doubleArrayOf(r, g, bb)
    }

    private const val GAMUT_SEARCH_ITERATIONS = 22
    private const val GAMUT_EPSILON = 1e-9
    private const val ACHROMATIC_EPSILON = 1e-9
}
