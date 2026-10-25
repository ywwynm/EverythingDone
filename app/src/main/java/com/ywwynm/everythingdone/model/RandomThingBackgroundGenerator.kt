package com.ywwynm.everythingdone.model

import com.ywwynm.everythingdone.utils.OklabColor
import java.util.ArrayDeque
import java.util.Random
import kotlin.math.sqrt

/**
 * 新建记事的有状态取色器：按 OKLCH 色系分层，纯色和渐变端点共享近期历史。
 * 调用一次只接受一个背景；候选重试不会额外消费色系名额或推进历史。
 */
class RandomThingBackgroundGenerator(private val random: Random = Random()) {
    /** 内部生成分类，与已持久化的 HSL 搜索分类无关；粉／品红跨过 360°。 */
    enum class Family(val startHue: Double, val endHue: Double) {
        RED(15.0, 45.0), ORANGE(45.0, 80.0), YELLOW(80.0, 115.0),
        GREEN(115.0, 165.0), CYAN(165.0, 220.0), BLUE(220.0, 275.0),
        PURPLE(275.0, 315.0), PINK(315.0, 375.0), NEUTRAL(0.0, 360.0);

        companion object {
            fun of(color: Int): Family = of(OklabColor.fromArgb(color))

            internal fun of(lab: DoubleArray): Family {
                if (OklabColor.chroma(lab) < NEUTRAL_CHROMA) return NEUTRAL
                val hue = OklabColor.hue(lab)
                return entries.firstOrNull { it != NEUTRAL && hue >= it.startHue && hue < it.endHue }
                    ?: PINK
            }
        }
    }

    private data class Endpoint(val color: Int, val family: Family, val lab: DoubleArray)

    private val remainingFamilies = ArrayList<Family>()
    private val recent = ArrayDeque<Endpoint>()

    /** 历史属于此实例／当前进程，不因重新读取缓存或取消保色而改变。 */
    @Synchronized
    fun next(neighbors: List<ThingBackground> = emptyList()): ThingBackground {
        val gradient = random.nextBoolean()
        val neighborLabs = neighbors.flatMap { background ->
            if (background.mode == ThingBackground.Mode.PURE) listOf(OklabColor.fromArgb(background.color))
            else listOf(OklabColor.fromArgb(background.color), OklabColor.fromArgb(background.endColor))
        }
        val start = nextEndpoint(neighborLabs)
        if (!gradient) return ThingBackground.pure(start.color)
        // 起点已经进入同一份历史，终点也会避开起点及近期其它端点的色系和颜色。
        val end = nextEndpoint(neighborLabs)
        val directions = ThingBackground.Orientation.entries
        return ThingBackground.gradient(start.color, end.color, directions[random.nextInt(directions.size)])
    }

    private fun nextEndpoint(neighborLabs: List<DoubleArray>): Endpoint {
        val family = takeFamily()
        val avoid = neighborLabs + recent.map { it.lab }
        var best: Endpoint? = null
        var bestDistance = -1.0
        // 固定色系重试，避免邻居与距离筛选改变色系配额或纯色／渐变比例。
        repeat(COLOR_ATTEMPTS) {
            val color = sampleColor(family)
            val lab = OklabColor.fromArgb(color)
            val distance = avoid.minOfOrNull { OklabColor.distanceSquared(lab, it) }
                ?: Double.POSITIVE_INFINITY
            val candidate = Endpoint(color, family, lab)
            if (distance >= MIN_DISTANCE_SQUARED) return remember(candidate)
            if (distance > bestDistance) {
                best = candidate
                bestDistance = distance
            }
        }
        // 极端邻居组合无法满足阈值时，使用已尝试候选中距离最大的一个，保证有界完成。
        return remember(best!!)
    }

    private fun takeFamily(): Family {
        val used = recent.mapTo(HashSet()) { it.family }
        // 中性色机会为 1/25，近期已有中性色时不重复；不占彩色色系的一轮配额。
        if (Family.NEUTRAL !in used && random.nextInt(25) == 0) return Family.NEUTRAL
        if (remainingFamilies.isEmpty()) remainingFamilies.addAll(Family.entries.filter { it != Family.NEUTRAL })
        val eligible = remainingFamilies.filter { it !in used }
        // 八个彩色色系、四个近期端点：每轮剩余项与本轮已用项互斥，始终有可选色系。
        val family = eligible[random.nextInt(eligible.size)]
        remainingFamilies.remove(family)
        return family
    }

    private fun remember(endpoint: Endpoint): Endpoint {
        recent.addLast(endpoint)
        while (recent.size > RECENT_ENDPOINTS) recent.removeFirst()
        return endpoint
    }

    /** 内部也供全色域回归验证；不更新色系轮次或近期历史。 */
    internal fun sampleColor(family: Family): Int {
        repeat(SAMPLE_ATTEMPTS) {
            val hue = family.startHue + random.nextDouble() * (family.endHue - family.startHue)
            // 延续原全范围 RGB 样本的感知明度分布，避免改成均匀 L 后大量变暗；不裁切 L。
            val lightness = OklabColor.rgbToOklab(intArrayOf(
                random.nextInt(256), random.nextInt(256), random.nextInt(256)))[0]
            val lower = if (family == Family.NEUTRAL) 0.0 else NEUTRAL_CHROMA
            val upper = if (family == Family.NEUTRAL) NEUTRAL_CHROMA else 1.0
            val ranges = OklabColor.srgbChromaRanges(lightness, hue).mapNotNull { range ->
                val start = maxOf(lower, range.start)
                val end = minOf(upper, range.endInclusive)
                if (end >= start) start..end else null
            }
            if (ranges.isEmpty()) return@repeat
            // 按色平面面积（C²）加权，减少低彩度过密；所有有效区间仍有机会被选中，
            // 包括再次进入色域的高彩度蓝色，不用固定下限把整套背景变成单一风格。
            var position = random.nextDouble() * ranges.sumOf {
                it.endInclusive * it.endInclusive - it.start * it.start
            }
            var chroma = ranges.last().endInclusive
            for (range in ranges) {
                val area = range.endInclusive * range.endInclusive - range.start * range.start
                if (position <= area) {
                    chroma = sqrt(range.start * range.start + position)
                    break
                }
                position -= area
            }
            val color = OklabColor.toArgb(OklabColor.fromLch(lightness, chroma, hue))
            // 8 位取整可能跨边界；按最终输出颜色确认分类，避免历史记录与显示颜色不符。
            if (Family.of(color) == family) return color
        }
        // 仅用于极端随机序列的有界后备，不限制正常抽样的明度和彩度范围。
        val hue = (family.startHue + family.endHue) / 2.0
        val maximum = OklabColor.maximumSrgbChroma(0.65, Math.toRadians(hue), 1.0)
        val chroma = if (family == Family.NEUTRAL) 0.0 else maximum * 0.75
        return OklabColor.toArgb(OklabColor.fromLch(0.65, chroma, hue))
    }

    companion object {
        private const val RECENT_ENDPOINTS = 4
        private const val COLOR_ATTEMPTS = 12
        private const val SAMPLE_ATTEMPTS = 32
        private const val NEUTRAL_CHROMA = 0.02
        private const val MIN_DISTANCE_SQUARED = 0.06 * 0.06
    }
}
