package com.ywwynm.everythingdone.views.recording.fablesol

import java.io.File
import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

/** 相同重力输入经过实际模拟及连续水面采样，区分惯性时间与视口尺寸。 */
class FableSolTiltResponseTest {
    private data class Scene(val name: String, val width: Double, val height: Double,
                             val cover: Boolean, val offset: Double = 0.0,
                             val physicsWidth: Double = width)

    private fun simulation(scene: Scene): FableSolSimulation {
        val params = FableSolParams().apply {
            set("ambient_gain", 0.0)
            set("wander_gain", 0.0)
            set("hero_gain", 0.0)
            set("surface_spectrum_gain", 0.0)
        }
        return FableSolFeatureMapper(params).createSimulation().apply {
            // 保留诊断时的旧实现，避免修复后覆盖历史报告时误标为旧响应。
            homeTiltResponseEnabledForTest = false
            setRenderViewportDp(scene.width, scene.height, scene.cover, scene.offset)
            setContainerWidthDp(scene.physicsWidth)
            setTilt(0.0, snap = true)
            setPitch(0.0, snap = true)
            update(0.0)
        }
    }

    @Test fun recordSameTiltAcrossDialogAndExpandedHome() {
        val scenes = listOf(
            Scene("dialog", 280.0, 420.0, false),
            Scene("home_original_grid", 384.0, 823.467, false),
            Scene("home_expanded_grid", 384.0, 823.467, true, 111.7335),
            Scene("home_expanded_physics_280", 384.0, 823.467, true, 111.7335, 280.0)
        )
        val sims = scenes.map(::simulation)
        val rows = mutableListOf("scene,time_s,input_deg,effective_front_deg,effective_back_deg,rendered_front_deg,rendered_back_deg,front_left_y_dp,front_right_y_dp,grid_dp")
        for (frame in 0..120) {
            val t = frame / 120.0
            val angle = 30.0
            sims.forEachIndexed { index, sim ->
                sim.setTilt(angle)
                sim.update(if (frame == 0) 0.0 else 1.0 / 120.0)
                val info = sim.continuousRenderInfo()
                val surface = sim.surface2d.sample(sim, info)
                val dc = DoubleArray(9).also(sim::fillLayerDcDp)
                fun point(row: Int, x: Double): Pair<Double, Double> {
                    val pos = (x - sim.uGrid[0]) / sim.gridSpacingDp
                    val lo = floor(pos).toInt().coerceIn(info.i0, info.i1 - 2)
                    val f = pos - lo
                    val eta = surface.worldEta[row][lo] * (1 - f) + surface.worldEta[row][lo + 1] * f
                    val z = row / 96.0
                    val px = x / (1 + .16 * z)
                    val py = info.hG / 2 - dc[(z * 8).roundToInt()] - eta
                    val th = -info.thetaRad
                    return (cos(th) * px - sin(th) * py) to
                        (sin(th) * px + cos(th) * py + scenes[index].offset)
                }
                fun angle(row: Int): Double {
                    val left = point(row, -100.0); val right = point(row, 100.0)
                    return -Math.toDegrees(atan2(right.second - left.second, right.first - left.first))
                }
                val left = point(0, -scenes[index].width / 2)
                val right = point(0, scenes[index].width / 2)
                rows += listOf(scenes[index].name, t, angle, Math.toDegrees(sim.layers[0].thetaEff),
                    Math.toDegrees(sim.layers[8].thetaEff), angle(0), angle(96), left.second,
                    right.second, sim.gridSpacingDp).joinToString(",")
            }
            // 时间常数的对照直接经过三种生产几何配置，而非抄写响应公式。
            for (layer in 0..8) for (sim in sims.drop(1)) {
                assertEquals("扩大视口不能加速倾斜惯性：frame=$frame, layer=$layer",
                    sims[0].layers[layer].thetaEff, sim.layers[layer].thetaEff, 0.0)
            }
        }
        val destination = File("build/diagnostics/tilt-response.csv")
        destination.parentFile.mkdirs()
        destination.writeText(rows.joinToString("\n"))
        println("倾斜对照：${destination.absolutePath}")
    }

    @Test fun replayFiftyHertzSensorAtDifferentRenderRates() {
        val rows = mutableListOf("scene,fps,time_s,input_deg,effective_front_deg,pitch_eff_deg,rendered_front_deg,rendered_back_deg,wave_front_slope,lag_plane_front_deg")
        for (fps in listOf(60, 120)) for (scene in listOf(
            Scene("dialog", 280.0, 420.0, false),
            Scene("home_original_grid", 384.0, 823.467, false),
            Scene("home_expanded_grid", 384.0, 823.467, true, 111.7335),
            Scene("home_expanded_physics_280", 384.0, 823.467, true, 111.7335, 280.0),
            Scene("tablet_expanded_grid", 1366.0, 1024.0, true, 212.0)
        )) {
            val sim = simulation(scene)
            for (frame in 0..fps * 9) {
                val timeTick = frame * (6000 / fps)
                // 相同的 50 Hz 传感器序列，渲染帧读取最后一份样本。
                val sampleTime = (timeTick / 120) / 50.0
                val target = 30 * sin(2 * PI * .4 * sampleTime)
                sim.setTilt(target)
                sim.setPitch(20 * sin(2 * PI * .4 * sampleTime))
                sim.update(if (frame == 0) 0.0 else 1.0 / fps)
                val info = sim.continuousRenderInfo()
                val surface = sim.surface2d.sample(sim, info)
                fun yAt(row: Int, x: Double): Double {
                    val position = (x - sim.uGrid[0]) / sim.gridSpacingDp
                    val lo = floor(position).toInt()
                    val fraction = position - lo
                    return surface.worldEta[row][lo] * (1 - fraction) + surface.worldEta[row][lo + 1] * fraction
                }
                fun visibleAngle(row: Int): Double {
                    val slope = (yAt(row, 100.0) - yAt(row, -100.0)) / (200.0 / (1 + .16 * row / 96.0))
                    return sim.thetaDeg + Math.toDegrees(atan(slope))
                }
                fun waveAt(x: Double): Double {
                    val position = (x - sim.uGrid[0]) / sim.gridSpacingDp
                    val lo = floor(position).toInt()
                    val f = position - lo
                    return sim.layers[0].wave.u[lo] * (1 - f) + sim.layers[0].wave.u[lo + 1] * f
                }
                rows += listOf(scene.name, fps, frame.toDouble() / fps, target,
                    Math.toDegrees(sim.layers[0].thetaEff), Math.toDegrees(sim.surface2d.pitchEffRad),
                    visibleAngle(0), visibleAngle(96), (waveAt(100.0) - waveAt(-100.0)) / 200,
                    sim.thetaDeg + Math.toDegrees(atan(sim.layers[0].thetaEff - info.thetaRad))).joinToString(",")
            }
        }
        val destination = File("build/diagnostics/tilt-replay.csv")
        destination.parentFile.mkdirs()
        destination.writeText(rows.joinToString("\n"))
    }
}
