package com.ywwynm.everythingdone.views.recording.fablesol

import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class FableSolViewportCoverageTest {
    @Test fun fullScreenWithPreservedWaterAnchorCoversAllInverseRotatedCorners() {
        for ((w, h) in listOf(384.0 to 823.467, 390.857 to 912.0, 347.429 to 754.286,
            1024.0 to 1366.0, 1366.0 to 1024.0)) for (sign in listOf(-1, 1)) {
            val dy = sign * (h - min(600.0, h * .85)) / 2
            val sim = FableSolFeatureMapper(FableSolParams()).createSimulation()
            sim.setRenderViewportDp(w, h, true, dy)
            val grid = sim.uGrid.copyOf()
            for (angle in -180..180 step 5) {
                sim.setTilt(angle.toDouble(), true)
                val info = sim.continuousRenderInfo()
                val dx = sin(info.thetaRad) * dy
                val left = (sim.uGrid[info.i0] + 10) / 1.176 + dx
                val right = (sim.uGrid[info.i1 - 1] - 10) / 1.176 + dx
                val bottom = sim.coveredFillBottomDp(info.hG / 2 + 80 + cos(info.thetaRad) * dy)
                for (x in listOf(-w / 2, w / 2)) for (y in listOf(-h / 2, h / 2)) {
                    val localX = cos(info.thetaRad) * x - sin(info.thetaRad) * y
                    val localY = sin(info.thetaRad) * x + cos(info.thetaRad) * y
                    assertTrue("全屏角点超出水面跨度：$w × $h，$angle°，偏移 $dy", localX in left..right)
                    assertTrue("全屏角点超出水底：$angle°", localY < bottom)
                }
                assertArrayEquals(grid, sim.uGrid, 0.0)
                assertEquals(196, sim.continuousRenderColumnCount(info.i1 - info.i0))
            }
        }
    }

    @Test fun homeSamplingCoversInverseRotatedViewportIncludingFarPerspectiveAndOrbit() {
        for ((width, height) in listOf(320.0 to 420.0, 384.0 to 600.0, 540.0 to 600.0, 1024.0 to 600.0)) {
            val sim = FableSolFeatureMapper(FableSolParams()).createSimulation()
            sim.setRenderViewportDp(width, height, true)
            val grid = sim.uGrid.copyOf()
            for (angle in -180..180 step 5) {
                sim.setTilt(angle.toDouble(), snap = true)
                val info = sim.continuousRenderInfo()
                val span = width * abs(cos(info.thetaRad)) + height * abs(sin(info.thetaRad))
                // 与 shader 的弱透视及轨道上界相同，检查两边而非只检查总宽。
                val left = (sim.uGrid[info.i0] + 10.0) / 1.176
                val right = (sim.uGrid[info.i1 - 1] - 10.0) / 1.176
                assertTrue("$width × $height dp, $angle° 左侧露边：$left > ${-span / 2}", left <= -span / 2)
                assertTrue("$width × $height dp, $angle° 右侧露边", right >= span / 2)
                assertEquals("扩大覆盖不能增加屏幕重建列数", 196, sim.continuousRenderColumnCount(info.i1 - info.i0))
                assertEquals("扩大覆盖不能增加物理节点数", 216, sim.uGrid.size)
                assertArrayEquals("倾斜不能重建或伸缩网格", grid, sim.uGrid, 0.0)
                val bottom = sim.coveredFillBottomDp(info.hG / 2 + 80)
                for (x in listOf(-width / 2, width / 2)) for (y in listOf(-height / 2, height / 2)) {
                    val localY = sin(info.thetaRad) * x + cos(info.thetaRad) * y
                    assertTrue("$width × $height dp, $angle° 底边不能留下空角", bottom > localY)
                }
            }
        }
    }

    @Test fun ordinaryRecordingKeepsItsAuthoredGridAndSampling() {
        val old = FableSolFeatureMapper(FableSolParams()).createSimulation()
        val actual = FableSolFeatureMapper(FableSolParams()).createSimulation()
        old.setContainerWidthDp(360.0)
        actual.setRenderViewportDp(360.0, 600.0, false)
        for (angle in -180..180 step 15) {
            old.setTilt(angle.toDouble(), true); actual.setTilt(angle.toDouble(), true)
            val a = old.continuousRenderInfo(); val b = actual.continuousRenderInfo()
            assertArrayEquals(old.uGrid, actual.uGrid, 0.0)
            assertEquals(a.i0, b.i0); assertEquals(a.i1, b.i1); assertEquals(a.hG, b.hG, 0.0)
        }
    }

    @Test fun resizingPreservesExistingWavesInWorldCoordinates() {
        val sim = FableSolFeatureMapper(FableSolParams()).createSimulation()
        val u = sim.layers[0].wave.u
        val envelope = sim.layers[0].heroBandFieldDp[0]
        for (i in u.indices) {
            u[i] = 7 * sin(sim.uGrid[i] / 30)
            envelope[i] = 4 + cos(sim.uGrid[i] / 45)
        }
        sim.setRenderViewportDp(384.0, 600.0, true)
        for (i in u.indices) if (abs(sim.uGrid[i]) < 300) {
            assertEquals(7 * sin(sim.uGrid[i] / 30), u[i], .012)
            assertEquals(4 + cos(sim.uGrid[i] / 45), envelope[i], .002)
        }
        val before = u.copyOf()
        sim.setRenderViewportDp(384.0, 600.0, true)
        assertSame(u, sim.layers[0].wave.u)
        assertArrayEquals("重复布局不能再次重采样", before, u, 0.0)
    }

    @Test fun expandedSamplingKeepsAuthoredWaterLevel() {
        // 比较基础水位时关闭环境波：不同长度区间内正弦波的有限域均值本来就不相等。
        val original = FableSolFeatureMapper(FableSolParams().apply { set("ambient_gain", 0.0) }).createSimulation()
        val expanded = FableSolFeatureMapper(FableSolParams().apply { set("ambient_gain", 0.0) }).createSimulation()
        original.setContainerWidthDp(384.0)
        expanded.setRenderViewportDp(384.0, 600.0, true)
        original.update(0.0); expanded.update(0.0)
        val a = DoubleArray(9).also(original::fillLayerDcDp)
        val b = DoubleArray(9).also(expanded::fillLayerDcDp)
        assertArrayEquals("扩大横向覆盖不改变竖直初始水位", a, b, .001)
    }

    @Test fun expandedGridDoesNotStretchVisibleAmbientWaves() {
        val original = FableSolFeatureMapper(FableSolParams()).createSimulation()
        val expanded = FableSolFeatureMapper(FableSolParams()).createSimulation()
        original.setContainerWidthDp(384.0)
        expanded.setRenderViewportDp(384.0, 600.0, true)
        original.update(0.0); expanded.update(0.0)
        fun height(sim: FableSolSimulation, layer: Int, x: Double): Double {
            val position = (x - sim.uGrid.first()) / (sim.uGrid[1] - sim.uGrid[0])
            val lo = position.toInt(); val fraction = position - lo
            return sim.heights[layer][lo] * (1 - fraction) + sim.heights[layer][lo + 1] * fraction
        }
        for (layer in 0..8) for (x in -160..160 step 20)
            assertEquals("水面世界坐标 $x dp 的波形被拉伸", height(original, layer, x.toDouble()),
                height(expanded, layer, x.toDouble()), .02)
    }
}
