package com.ywwynm.everythingdone.model

import com.ywwynm.everythingdone.model.RandomThingBackgroundGenerator.Family
import com.ywwynm.everythingdone.utils.OklabColor
import org.junit.Assert.*
import org.junit.Test
import java.io.DataOutputStream
import java.io.File
import java.util.ArrayDeque
import java.util.Random

class RandomThingBackgroundGeneratorTest {
    @Test fun `固定种子可复现且不同实例的历史互不影响`() {
        val first = RandomThingBackgroundGenerator(Random(129))
        val second = RandomThingBackgroundGenerator(Random(129))
        val unrelated = RandomThingBackgroundGenerator(Random(42))
        repeat(256) {
            unrelated.next()
            assertEquals(first.next(), second.next())
        }
    }

    @Test fun `混合背景在三个种子下保持配额且最近四个端点不重色系`() {
        for (seed in listOf(20261025L, 42L, 129L)) {
            val sampler = RandomThingBackgroundGenerator(Random(seed))
            val history = ArrayDeque<Family>()
            val counts = IntArray(Family.entries.size)
            val directions = HashSet<ThingBackground.Orientation>()
            var gradientCount = 0
            val count = 20_000
            // 归档真实生产生成器的输出，供功能目录中的统计工具复核；不进入 APK。
            val output = File("build/reports/random-backgrounds").apply { mkdirs() }
            DataOutputStream(File(output, "oklch-$seed.bin").outputStream().buffered()).use { stream ->
                repeat(count) {
                    val bg = sampler.next()
                    if (bg.mode == ThingBackground.Mode.GRADIENT) {
                        gradientCount++
                        directions.add(bg.orientation)
                    }
                    for (color in stops(bg)) {
                        assertEquals(255, color ushr 24)
                        val family = Family.of(color)
                        assertFalse("$seed 最近端点重复：$history -> $family", family in history)
                        counts[family.ordinal]++
                        history.addLast(family)
                        if (history.size > 4) history.removeFirst()
                    }
                    stream.writeBoolean(bg.mode == ThingBackground.Mode.GRADIENT)
                    stream.writeInt(bg.color)
                    stream.writeInt(bg.endColor)
                }
            }
            val chromaticCounts = counts.take(Family.NEUTRAL.ordinal)
            assertTrue(chromaticCounts.max() - chromaticCounts.min() <= 1)
            assertTrue(gradientCount.toDouble() / count in 0.48..0.52)
            assertEquals(ThingBackground.Orientation.entries.toSet(), directions)
            assertTrue(counts.last().toDouble() / counts.sum() in 0.02..0.05)
            File(output, "oklch-$seed.json").writeText(
                """{"count":$count,"seed":$seed,"scenario":"oklch","family_counts":${counts.contentToString()},"gradient_count":$gradientCount}""")
        }
    }

    @Test fun `固定邻居不会改变色系配额或背景类型概率`() {
        val neighbors = listOf(
            ThingBackground.gradient(0xff006400.toInt(), 0xff00ff80.toInt(), ThingBackground.Orientation.L_R),
            ThingBackground.gradient(0xffff0000.toInt(), 0xff0000ff.toInt(), ThingBackground.Orientation.T_B),
            ThingBackground.pure(0xff888888.toInt()), ThingBackground.pure(0xffffaa00.toInt()))
        val sampler = RandomThingBackgroundGenerator(Random(129))
        val counts = IntArray(8)
        var gradients = 0
        repeat(4_096) {
            val bg = sampler.next(neighbors)
            if (bg.mode == ThingBackground.Mode.GRADIENT) gradients++
            stops(bg).map(Family::of).filter { it != Family.NEUTRAL }.forEach { counts[it.ordinal]++ }
        }
        assertTrue(counts.max() - counts.min() <= 1)
        assertTrue(gradients.toDouble() / 4_096 in 0.47..0.53)
    }

    @Test fun `邻居渐变的任一端点都会被避让而非只比较平均色`() {
        val baseline = RandomThingBackgroundGenerator(Random(42)).next()
        assertEquals(ThingBackground.Mode.GRADIENT, baseline.mode)
        for (target in stops(baseline)) {
            for (targetFirst in listOf(true, false)) {
                val neighbor = ThingBackground.gradient(
                    if (targetFirst) target else 0xff000000.toInt(),
                    if (targetFirst) 0xff000000.toInt() else target,
                    ThingBackground.Orientation.L_R)
                val bg = RandomThingBackgroundGenerator(Random(42)).next(listOf(neighbor))
                for (color in stops(bg)) {
                    assertTrue(OklabColor.distanceSquared(OklabColor.fromArgb(target),
                        OklabColor.fromArgb(color)) >= 0.06 * 0.06)
                }
            }
        }
    }

    @Test fun `极端随机序列与无法避开的邻居也能有界完成`() {
        val zero = object : Random() {
            override fun nextInt(bound: Int) = 0
            override fun nextDouble() = 0.0
            override fun nextBoolean() = false
        }
        val sampler = RandomThingBackgroundGenerator(zero)
        val repeatedNeighbors = Family.entries.map { ThingBackground.pure(sampler.sampleColor(it)) }
        val recent = ArrayDeque<Family>()
        repeat(64) {
            val bg = sampler.next(repeatedNeighbors)
            val family = Family.of(bg.color)
            assertFalse(family in recent)
            recent.addLast(family)
            if (recent.size > 4) recent.removeFirst()
        }
    }

    @Test fun `全色域仍可取到黑白灰鲜艳边界及不同明暗彩度`() {
        val levels = listOf(0, 1, 16, 64, 128, 192, 254, 255)
        for (r in levels) for (g in levels) for (b in levels) {
            val target = (0xff shl 24) or (r shl 16) or (g shl 8) or b
            val lab = OklabColor.fromArgb(target)
            val family = Family.of(target)
            val hue = OklabColor.hue(lab).let { if (it < family.startHue) it + 360.0 else it }
            val hueFraction = (hue - family.startHue) / (family.endHue - family.startHue)
            val lower = if (family == Family.NEUTRAL) 0.0 else 0.02
            val upper = if (family == Family.NEUTRAL) 0.02 else 1.0
            val ranges = OklabColor.srgbChromaRanges(lab[0], hue).mapNotNull { range ->
                val start = maxOf(lower, range.start)
                val end = minOf(upper, range.endInclusive)
                if (end >= start) start..end else null
            }
            val chroma = OklabColor.chroma(lab)
            val total = ranges.sumOf { it.endInclusive * it.endInclusive - it.start * it.start }
            val before = ranges.sumOf {
                val end = minOf(chroma, it.endInclusive).coerceAtLeast(it.start)
                end * end - it.start * it.start
            }
            val fraction = if (total == 0.0) 0.0 else before / total
            val scripted = object : Random() {
                var channel = 0
                var parameter = 0
                override fun nextInt(bound: Int): Int {
                    assertEquals(256, bound)
                    return intArrayOf(r, g, b)[channel++ % 3]
                }
                override fun nextDouble(): Double =
                    (if (parameter++ % 2 == 0) hueFraction else fraction).coerceIn(0.0, Math.nextDown(1.0))
            }
            assertEquals("无法取回 ${Integer.toHexString(target)} / $family", target,
                RandomThingBackgroundGenerator(scripted).sampleColor(family))
        }
    }

    private fun stops(background: ThingBackground): List<Int> =
        if (background.mode == ThingBackground.Mode.PURE) listOf(background.color)
        else listOf(background.color, background.endColor)
}
