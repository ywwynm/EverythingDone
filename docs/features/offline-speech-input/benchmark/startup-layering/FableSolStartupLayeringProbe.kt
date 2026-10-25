package com.ywwynm.everythingdone.views.recording.fablesol

import android.app.Application
import android.content.ContextWrapper
import android.content.res.Resources
import java.io.File
import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * 诊断启动姿态：调用生产重力信箱消费、模拟和 GL 顶点构造，不执行 GPU 绘制。
 * 冻结/入场的调用时机按 HomeSpeechInput 与 render() 重放，不伪称真实 View 生命周期测试。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE, application = Application::class)
class FableSolStartupLayeringProbe {
    @Suppress("DEPRECATION")
    private class ProbeResources(base: Resources) : Resources(base.assets, base.displayMetrics, base.configuration) {
        override fun getDimension(id: Int) = 24f
    }

    private class Rig(val home: Boolean, val quiet: Boolean = false, val physicsWidth: Double? = null,
                      expanded: Boolean = home) {
        private val context = object : ContextWrapper(RuntimeEnvironment.getApplication()) {
            override fun getResources() = ProbeResources(super.getResources())
        }
        val renderer = FableSolGlRenderer(context, 1.0)
        val params = field<FableSolParams>("params")
        val sim: FableSolSimulation
        init {
            if (quiet) for (key in listOf("ambient_gain", "wander_gain", "hero_gain", "surface_spectrum_gain"))
                params.set(key, 0.0)
            val delegate = field<FableSolMutableLazy<FableSolSimulation>>("sim\$delegate")
            sim = delegate.value
            val width = if (home) 384.0 else 280.0
            val height = if (home) 824.0 else 420.0
            renderer.setOverlayMode(expanded)
            sim.setRenderViewportDp(width, height, expanded, if (home) 112.0 else 0.0)
            physicsWidth?.let(sim::setContainerWidthDp)
            setField("width", width.toInt()); setField("height", height.toInt())
            setField("appliedContentOffsetYPx", if (home) 112f else 0f)
            renderer.setContentVerticalOffsetDp(if (home) 112f else 0f)
        }
        fun gravity(roll: Double, pitch: Double, consume: Boolean = true) {
            val r = Math.toRadians(roll); val p = Math.toRadians(pitch)
            renderer.setGravity((sin(r) * cos(p)).toFloat(), (cos(r) * cos(p)).toFloat(), sin(p).toFloat())
            if (consume) call("applyLatestGravity")
        }
        fun consumeGravity() = call("applyLatestGravity")
        fun step(dt: Double, neutralCamera: Boolean = false): Snapshot {
            sim.update(dt)
            // 初生的方向波包不受上述四个 gain 控制；控制组每帧显式移除，基线保留。
            if (quiet) sim.surface2d.clearPacketsForTest()
            val rawPitch = sim.pitchDeg
            if (neutralCamera) sim.pitchDeg = 0.0 // 仅投影对照，物理目标仍使用真实俯仰。
            call("buildFrame")
            sim.pitchDeg = rawPitch
            val vertices = field<Lazy<FloatArray>>("vertexData\$delegate").value
            val cols = field<Int>("columns")
            val stride = FableSolGlMeshLayout.COMPONENTS_PER_VERTEX
            // 在实际顶点中按 X=0 插值，读前/后锚行的 Y；不使用 layerSpread 代替可见层距。
            fun yAt(row: Int, x: Double): Double {
                val start = row * cols * stride
                var col = 0
                while (col < cols - 2 && vertices[start + (col + 1) * stride] < x) col++
                val at = start + col * stride
                val fraction = (x - vertices[at]) / (vertices[at + stride] - vertices[at])
                return vertices[at + 1] + fraction * (vertices[at + stride + 1] - vertices[at + 1])
            }
            val front = yAt(0, 0.0); val back = yAt(FableSolContinuousSurface.Z_ROWS - 1, 0.0)
            val maxSpan = (-100..100 step 20).maxOf { x ->
                abs(yAt(0, x.toDouble()) - yAt(FableSolContinuousSurface.Z_ROWS - 1, x.toDouble()))
            }
            val lag = Math.toDegrees(sim.surface2d.pitchEffRad) - sim.motionPitchDeg
            return Snapshot(front - back, maxSpan, lag, field<Float>("viewElevationRad").toDouble() * 180 / PI,
                sim.layerSpread, sim.visualWaterDrive01, sim.thetaDeg,
                Math.toDegrees(sim.layers[0].thetaEff))
        }
        @Suppress("UNCHECKED_CAST")
        private fun <T> field(name: String): T = FableSolGlRenderer::class.java.getDeclaredField(name)
            .apply { isAccessible = true }.get(renderer) as T
        private fun setField(name: String, value: Any) = FableSolGlRenderer::class.java.getDeclaredField(name)
            .apply { isAccessible = true }.set(renderer, value)
        private fun call(name: String) = FableSolGlRenderer::class.java.getDeclaredMethod(name)
            .apply { isAccessible = true }.invoke(renderer)
    }
    private data class Snapshot(val centerSpan: Double, val maxSpan: Double, val pitchLag: Double,
                                val viewDeg: Double, val layerSpread: Double, val waterDrive: Double,
                                val roll: Double, val frontRoll: Double) {
        fun csv() = listOf(centerSpan, maxSpan, pitchLag, viewDeg, layerSpread, waterDrive, roll, frontRoll).joinToString(",")
    }
    private val header = "scene,time_s,center_span_dp,max_span_dp,pitch_lag_deg,view_deg,layer_spread,water_drive,roll_deg,front_roll_deg"

    @Test fun reproduceNeutralPrewarmThenHeldPose() {
        val rows = mutableListOf(header)
        for ((name, home) in listOf("home_neutral_seed" to true, "dialog_first_real_sample" to false)) {
            val rig = Rig(home)
            if (home) rig.gravity(0.0, 0.0)
            rows += "$name,-0.18,${rig.step(0.0).csv()}"
            rig.gravity(10.0, 30.0, consume = false)
            // 首页冻结入场时信箱已有真实样本，render() 仍不消费；弹窗首样本尚未 seed。
            rig.consumeGravity()
            for (frame in 0..240) {
                val snapshot = rig.step(if (frame == 0) 0.0 else 1.0 / 120)
                if (frame % 6 == 0) rows += "$name,${frame / 120.0},${snapshot.csv()}"
                assertEquals(0.0, snapshot.waterDrive, 0.0)
                assertEquals(.70, snapshot.layerSpread, 1e-12)
            }
        }
        write("baseline.csv", rows)
    }

    @Test fun isolateSeedCameraAndWidth() {
        data class Case(val name: String, val home: Boolean = true, val neutralSeed: Boolean = true,
                        val width: Double? = null, val expanded: Boolean = home,
                        val neutralCamera: Boolean = false)
        val cases = listOf(
            Case("home"),
            Case("home_first_real", neutralSeed = false),
            Case("home_physics_280", width = 280.0),
            Case("home_unexpanded", expanded = false),
            Case("dialog", home = false, neutralSeed = false),
            Case("dialog_neutral_seed", home = false),
            Case("home_neutral_camera", neutralCamera = true)
        )
        val rows = mutableListOf("roll_input,pitch_input,$header")
        val samples = mutableMapOf<String, List<Snapshot>>()
        for ((roll, pitch) in listOf(0.0 to 30.0, 10.0 to 30.0, 30.0 to 0.0, 0.0 to -30.0)) {
            for (case in cases) {
                val rig = Rig(case.home, quiet = true, physicsWidth = case.width, expanded = case.expanded)
                if (case.neutralSeed) rig.gravity(0.0, 0.0)
                rig.step(0.0, case.neutralCamera)
                rig.gravity(roll, pitch)
                val snapshots = (0..240).map { frame ->
                    rig.step(if (frame == 0) 0.0 else 1.0 / 120, case.neutralCamera).also {
                        if (frame % 6 == 0) rows += "$roll,$pitch,${case.name},${frame / 120.0},${it.csv()}"
                        assertEquals(.70, it.layerSpread, 1e-12)
                        assertEquals(0.0, it.waterDrive, 0.0)
                    }
                }
                samples["$roll/$pitch/${case.name}"] = snapshots
            }
        }
        write("controlled.csv", rows)
        val home = samples.getValue("0.0/30.0/home")
        val seeded = samples.getValue("0.0/30.0/home_first_real")
        // 诊断断言：当前代码确实产生无声音的启动额外回弹，并由首样本初始化对照消除。
        assertTrue(home.maxOf { it.centerSpan } - home.first().centerSpan > 25)
        assertTrue(home.first().pitchLag < -29)
        assertTrue(seeded.all { abs(it.pitchLag) < 1e-6 })
        assertTrue(seeded.maxOf { it.centerSpan } - seeded.minOf { it.centerSpan } < .01)
        for (name in listOf("home_physics_280", "home_unexpanded", "dialog_neutral_seed")) {
            val widthControl = samples.getValue("0.0/30.0/$name")
            assertTrue("俯仰启动回弹不依赖加宽：$name",
                home.indices.maxOf { abs(home[it].centerSpan - widthControl[it].centerSpan) } < .01)
        }
    }
    private fun write(name: String, rows: List<String>) {
        File("build/diagnostics/startup-layering/$name").apply { parentFile.mkdirs(); writeText(rows.joinToString("\n")) }
    }
}
