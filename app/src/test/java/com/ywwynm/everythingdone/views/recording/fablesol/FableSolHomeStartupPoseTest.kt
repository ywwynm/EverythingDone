package com.ywwynm.everythingdone.views.recording.fablesol

import android.app.Application
import android.content.ContextWrapper
import android.content.res.Resources
import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE, application = Application::class)
class FableSolHomeStartupPoseTest {
    @Suppress("DEPRECATION")
    private class Dimensions(base: Resources) : Resources(base.assets, base.displayMetrics, base.configuration) {
        override fun getDimension(id: Int) = 24f
    }
    private fun renderer(): FableSolGlRenderer = FableSolGlRenderer(object : ContextWrapper(RuntimeEnvironment.getApplication()) {
        override fun getResources() = Dimensions(super.getResources())
    }, 1.0)
    @Suppress("UNCHECKED_CAST")
    private fun <T> field(renderer: FableSolGlRenderer, name: String): T = renderer.javaClass.getDeclaredField(name)
        .apply { isAccessible = true }.get(renderer) as T
    private fun sim(renderer: FableSolGlRenderer) = field<Lazy<FableSolSimulation>>(renderer, "sim\$delegate").value
    private fun consume(renderer: FableSolGlRenderer) = renderer.javaClass.getDeclaredMethod("applyLatestGravity")
        .apply { isAccessible = true }.invoke(renderer)
    private fun frame(renderer: FableSolGlRenderer, ns: Long) = renderer.javaClass.getDeclaredMethod("applyGravity", Long::class.javaPrimitiveType)
        .apply { isAccessible = true }.invoke(renderer, ns)
    private fun offer(source: FableSolHomeTiltSession, rollDeg: Double, pitchDeg: Double) {
        val roll = Math.toRadians(rollDeg); val pitch = Math.toRadians(pitchDeg)
        source.offer((sin(roll) * cos(pitch)).toFloat(), (cos(roll) * cos(pitch)).toFloat(), sin(pitch).toFloat())
    }

    @Test fun firstRealHomePoseDoesNotInjectMotionAfterNeutralPrewarm() {
        val renderer = renderer()
        renderer.setOverlayMode(true)
        renderer.setGravity(0f, 1f, 0f)
        consume(renderer)
        sim(renderer).update(0.0)
        val source = FableSolHomeTiltSession()
        renderer.setHomeTiltSession(source)
        renderer.setFrozen(true)
        offer(source, 10.0, 30.0)
        assertTrue(renderer.homeTiltNeedsFrame())
        frame(renderer, 1_000_000_000)
        val sim = sim(renderer)
        assertEquals("中性预热不能给真实首姿态注入俯仰回弹", sim.motionPitchDeg,
            Math.toDegrees(sim.surface2d.pitchEffRad), 1e-6)
        assertEquals("中性预热不能给真实首姿态注入滚转回弹", sim.thetaDeg,
            Math.toDegrees(sim.layers[0].thetaEff), 1e-6)
        assertTrue(source.initialized)
        assertFalse(renderer.homeTiltNeedsFrame())
        source.startPresentation()
        renderer.setFrozen(false)
        repeat(120) { frame(renderer, 1_000_000_000 + it * 8_333_333L); sim.update(1.0 / 120) }
        assertEquals(sim.motionPitchDeg, Math.toDegrees(sim.surface2d.pitchEffRad), 1e-6)
    }

    @Test fun lateFirstPoseAlignsContinuouslyWithoutExcitingWavesEvenWhileFrozen() {
        for ((roll, pitch) in listOf(10.0 to 30.0, -30.0 to -60.0, 179.0 to 80.0)) {
            val renderer = renderer()
            val source = FableSolHomeTiltSession()
            renderer.setHomeTiltSession(source)
            renderer.setFrozen(true)
            source.startPresentation()
            frame(renderer, 1_000_000_000)
            assertFalse(renderer.homeTiltNeedsFrame()) // 等样本不空转，也不增加入场等待。
            offer(source, roll, pitch)
            frame(renderer, 2_000_000_000)
            assertEquals(0.0, sim(renderer).pitchDeg, 0.0)
            assertTrue(renderer.homeTiltNeedsFrame())
            var previousPitch = 0.0
            for (i in 1..36) {
                frame(renderer, 2_000_000_000 + i * 8_333_334L)
                val sim = sim(renderer)
                assertTrue(abs(sim.pitchDeg - previousPitch) < 6.0)
                assertEquals(sim.motionPitchDeg, Math.toDegrees(sim.surface2d.pitchEffRad), 1e-6)
                assertEquals(sim.thetaDeg, Math.toDegrees(sim.layers[8].thetaEff), 1e-6)
                sim.update(1.0 / 120)
                previousPitch = sim.pitchDeg
            }
            assertEquals(pitch, sim(renderer).pitchDeg, 1e-5)
            assertEquals(roll, sim(renderer).thetaDeg, 1e-5)
            assertTrue(source.initialized)
            assertFalse(renderer.homeTiltNeedsFrame())
        }
    }

    @Test fun realMovementAfterInitializationKeepsExistingInertiaAndFreeze() {
        val renderer = renderer()
        val source = FableSolHomeTiltSession()
        renderer.setHomeTiltSession(source)
        renderer.setFrozen(true)
        offer(source, 10.0, 30.0); frame(renderer, 1_000_000_000)
        source.startPresentation()
        offer(source, 20.0, 45.0); frame(renderer, 1_100_000_000)
        assertEquals(30.0, sim(renderer).pitchDeg, 1e-5)
        renderer.setFrozen(false)
        frame(renderer, 1_200_000_000)
        assertEquals(45.0, sim(renderer).pitchDeg, 1e-5)
        assertTrue(abs(sim(renderer).motionPitchDeg - Math.toDegrees(sim(renderer).surface2d.pitchEffRad)) > 1.0)
    }

    @Test fun repeatedSessionAndClosedSensorCannotReuseOldPoseOrDelayNewInitialization() {
        val renderer = renderer()
        val first = FableSolHomeTiltSession()
        renderer.setHomeTiltSession(first); first.startPresentation()
        offer(first, 25.0, 40.0); frame(renderer, 1_000_000_000)
        assertTrue(renderer.homeTiltNeedsFrame())
        first.close()
        assertFalse(renderer.homeTiltNeedsFrame())
        renderer.resetHomeSession()
        val second = FableSolHomeTiltSession()
        renderer.setHomeTiltSession(second)
        offer(second, -12.0, -35.0)
        renderer.javaClass.getDeclaredMethod("applyHomeSessionReset").apply { isAccessible = true }.invoke(renderer)
        offer(first, 90.0, 80.0)
        frame(renderer, 2_000_000_000)
        assertEquals(-35.0, sim(renderer).pitchDeg, 1e-5)
        assertEquals(sim(renderer).motionPitchDeg, Math.toDegrees(sim(renderer).surface2d.pitchEffRad), 1e-6)
        assertEquals(0.0, sim(renderer).visualWaterDrive01, 0.0)
    }

    @Test fun dialogGravityPathIsUnchanged() {
        val renderer = renderer()
        renderer.setGravity(0f, 1f, 1f); frame(renderer, 1_000_000_000)
        assertEquals(45.0, sim(renderer).pitchDeg, 1e-6)
        assertEquals(sim(renderer).motionPitchDeg, Math.toDegrees(sim(renderer).surface2d.pitchEffRad), 1e-6)
        renderer.setGravity(0f, 1f, 0f); frame(renderer, 1_100_000_000)
        assertTrue(abs(Math.toDegrees(sim(renderer).surface2d.pitchEffRad)) > 30)
    }

    @Test fun lateAlignmentTracksContinuousRollAcrossTheAngleBoundary() {
        val renderer = renderer()
        val source = FableSolHomeTiltSession()
        renderer.setHomeTiltSession(source); source.startPresentation()
        offer(source, 179.0, 30.0); frame(renderer, 1_000_000_000)
        frame(renderer, 1_120_000_000)
        val before = sim(renderer).thetaDeg
        offer(source, -179.0, 30.0); frame(renderer, 1_128_333_333)
        assertTrue("跨 ±180° 不能在对齐中反向跳转", sim(renderer).thetaDeg > before)
        assertTrue(sim(renderer).thetaDeg - before < 20)
        frame(renderer, 1_300_000_000)
        assertEquals(181.0, sim(renderer).thetaDeg, 1e-5)
        source.close()
        offer(source, 45.0, 0.0)
        assertFalse(renderer.homeTiltNeedsFrame())
    }

    @Test fun fixedInitialPitchKeepsActualMeshDepthStableAfterEntrance() {
        val renderer = renderer()
        val params = field<FableSolParams>(renderer, "params")
        for (key in listOf("ambient_gain", "wander_gain", "hero_gain", "surface_spectrum_gain")) params.set(key, 0.0)
        val sim = sim(renderer)
        renderer.setOverlayMode(true)
        sim.setRenderViewportDp(384.0, 824.0, true, 112.0)
        for ((name, value) in listOf("width" to 384, "height" to 824, "appliedContentOffsetYPx" to 112f))
            renderer.javaClass.getDeclaredField(name).apply { isAccessible = true }.set(renderer, value)
        renderer.setContentVerticalOffsetDp(112f)
        renderer.setGravity(0f, 1f, 0f); consume(renderer); sim.update(0.0)
        val source = FableSolHomeTiltSession()
        renderer.setHomeTiltSession(source)
        offer(source, 0.0, 30.0); frame(renderer, 1_000_000_000)
        source.startPresentation()
        val spans = (0..120).map { i ->
            frame(renderer, 1_000_000_000 + i * 8_333_334L)
            sim.update(1.0 / 120); sim.surface2d.clearPacketsForTest()
            renderer.javaClass.getDeclaredMethod("buildFrame").apply { isAccessible = true }.invoke(renderer)
            val vertices = field<Lazy<FloatArray>>(renderer, "vertexData\$delegate").value
            val cols = field<Int>(renderer, "columns")
            val stride = FableSolGlMeshLayout.COMPONENTS_PER_VERTEX
            val front = vertices[(cols / 2) * stride + 1]
            val back = vertices[((FableSolContinuousSurface.Z_ROWS - 1) * cols + cols / 2) * stride + 1]
            front - back
        }
        assertEquals(66.01, spans.first().toDouble(), .02)
        assertTrue("首姿态产生额外分层：${spans.minOrNull()}..${spans.maxOrNull()}", spans.maxOrNull()!! - spans.minOrNull()!! < .01)
    }
}
