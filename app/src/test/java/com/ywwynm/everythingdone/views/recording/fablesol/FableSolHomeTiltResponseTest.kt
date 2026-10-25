package com.ywwynm.everythingdone.views.recording.fablesol

import java.io.File
import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class FableSolHomeTiltResponseTest {
    private fun simulation(width: Double, height: Double, home: Boolean,
                           enabled: Boolean = true, quiet: Boolean = true): FableSolSimulation {
        val p = FableSolParams().apply {
            if (quiet) {
                set("ambient_gain", 0.0); set("wander_gain", 0.0)
                set("hero_gain", 0.0); set("surface_spectrum_gain", 0.0)
            }
        }
        return FableSolFeatureMapper(p).createSimulation().apply {
            homeTiltResponseEnabledForTest = enabled
            setRenderViewportDp(width, height, home, if (home) (height - min(600.0, height * .85)) / 2 else 0.0)
            setTilt(0.0, true); setPitch(0.0, true); update(0.0)
        }
    }

    private data class Response(val lagMs: Double, val amplitude: Double)
    private fun response(width: Double, height: Double, home: Boolean,
                         frequency: Double = .4, amplitude: Double = 30.0,
                         enabled: Boolean = true): Response {
        val sim = simulation(width, height, home, enabled)
        var sinSum = 0.0; var cosSum = 0.0; var count = 0
        // 预热后拟合两个完整周期，不能把非整周期的均值偏置当成相位。
        for (frame in 0 until 480 + (240 / frequency).roundToInt()) {
            val t = frame / 120.0
            val sensorTime = (frame * 50 / 120) / 50.0
            sim.setTilt(amplitude * sin(2 * PI * frequency * sensorTime))
            sim.update(if (frame == 0) 0.0 else 1.0 / 120)
            if (frame < 480) continue
            val angle = visibleAngle(sim)
            sinSum += angle * sin(2 * PI * frequency * t)
            cosSum += angle * cos(2 * PI * frequency * t)
            count++
        }
        return Response(-atan2(cosSum, sinSum) / (2 * PI * frequency) * 1000, hypot(sinSum, cosSum) * 2 / count)
    }

    private fun visibleAngle(sim: FableSolSimulation): Double {
        val sample = sim.surface2d.sample(sim, sim.continuousRenderInfo())
        fun heightAt(x: Double): Double {
            val pos = (x - sim.uGrid[0]) / sim.gridSpacingDp
            val lo = floor(pos).toInt(); val f = pos - lo
            return sample.worldEta[0][lo] * (1 - f) + sample.worldEta[0][lo + 1] * f
        }
        return sim.thetaDeg + Math.toDegrees(atan((heightAt(100.0) - heightAt(-100.0)) / 200))
    }

    @Test fun homeFinalSurfaceKeepsDialogLikeLagAcrossPhoneAndTabletWidths() {
        val dialog = response(280.0, 420.0, false)
        for ((width, height) in listOf(347.429 to 754.286, 384.0 to 823.467,
            390.857 to 912.0, 1024.0 to 1366.0, 1366.0 to 1024.0)) {
            val home = response(width, height, true)
            assertEquals("$width dp 首页最终水面跟随过快或过慢：$home / $dialog", dialog.lagMs, home.lagMs, 40.0)
            assertEquals("$width dp 首页整体摆幅不能因扩展域明显增大", dialog.amplitude, home.amplitude, dialog.amplitude * .15)
        }
    }

    @Test fun slowAndFastReversalsKeepDialogLikeResponse() {
        val report = StringBuilder("frequency_hz,amplitude_deg,width_dp,lag_ms,response_deg,dialog_lag_ms,dialog_response_deg\n")
        for ((frequency, amplitude) in listOf(.2 to 12.0, .4 to 30.0, .8 to 45.0)) {
            val dialog = response(280.0, 420.0, false, frequency, amplitude)
            for ((width, height) in listOf(384.0 to 823.467, 1024.0 to 1366.0, 1366.0 to 1024.0)) {
                val home = response(width, height, true, frequency, amplitude)
                report.appendLine("$frequency,$amplitude,$width,${home.lagMs},${home.amplitude},${dialog.lagMs},${dialog.amplitude}")
                assertEquals("$frequency Hz / $width dp 倾斜相位", dialog.lagMs, home.lagMs, 45.0)
                assertEquals("$frequency Hz / $width dp 倾斜摆幅", dialog.amplitude, home.amplitude, dialog.amplitude * .15)
            }
        }
        File("build/diagnostics/home-tilt-response.csv").apply { parentFile.mkdirs(); writeText(report.toString()) }
    }

    @Test fun staticTiltPreservesHomeAudioAndWaterLevelExactly() {
        for ((width, height) in listOf(384.0 to 823.467, 1366.0 to 1024.0)) {
            for (angle in listOf(0.0, 45.0, 90.0, 180.0)) {
                val before = simulation(width, height, true, enabled = false, quiet = false)
                val after = simulation(width, height, true, quiet = false)
                for (sim in listOf(before, after)) {
                    sim.setTilt(angle, snap = true)
                    sim.setTension01(.6); sim.flow01 = .7
                }
                repeat(180) { frame ->
                    for (sim in listOf(before, after)) {
                        if (frame % 30 == 0) sim.injectEvent(width / 3, 90.0, 15.0, -.8,
                            DoubleArray(9) { 1.0 - .05 * it }, true)
                        sim.update(1.0 / 120)
                    }
                    for (layer in 0..8) assertArrayEquals("$width dp / $angle° / $frame 层 $layer",
                        before.heights[layer], after.heights[layer], 0.0)
                    if (frame % 30 == 0) {
                        val oldSurface = before.surface2d.sample(before)
                        val newSurface = after.surface2d.sample(after)
                        for (row in oldSurface.worldEta.indices) assertArrayEquals(
                            oldSurface.worldEta[row], newSurface.worldEta[row], 0.0)
                    }
                }
            }
        }
    }

    @Test fun homeResponseDoesNotActivateForAudioDialogs() {
        val before = simulation(280.0, 420.0, false, enabled = false, quiet = false)
        val after = simulation(280.0, 420.0, false, quiet = false)
        repeat(360) { frame ->
            for (sim in listOf(before, after)) {
                sim.setTilt(80 * sin(frame * .03))
                sim.setPitch(30 * sin(frame * .02))
                if (frame % 40 == 0) sim.injectEvent(100.0, 85.0, 8.0, -.7, DoubleArray(9) { 1.0 }, true)
                sim.update(1.0 / 60)
            }
            for (layer in 0..8) assertArrayEquals(before.heights[layer], after.heights[layer], 0.0)
        }
    }

    @Test fun fullRotationAndResizeRemainFiniteWithParallelLayers() {
        val serial = simulation(384.0, 823.467, true, quiet = false).apply { parallelLayerLoopsEnabled = false }
        val parallel = simulation(384.0, 823.467, true, quiet = false)
        repeat(600) { frame ->
            for (sim in listOf(serial, parallel)) {
                if (frame == 240) sim.setRenderViewportDp(1366.0, 1024.0, true, 212.0)
                if (frame == 480) sim.setRenderViewportDp(384.0, 823.467, true, 111.7335)
                sim.setTilt(((frame * 2.0 + 180) % 360) - 180)
                sim.setPitch(70 * sin(frame * .01))
                sim.update(1.0 / 60)
            }
            for (layer in 0..8) {
                assertArrayEquals(serial.heights[layer], parallel.heights[layer], 0.0)
                for (value in parallel.heights[layer]) assertTrue("旋转或尺寸变化产生非有限值", value.isFinite())
            }
        }
    }
}
