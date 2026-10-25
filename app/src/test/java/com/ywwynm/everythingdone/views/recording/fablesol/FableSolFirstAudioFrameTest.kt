package com.ywwynm.everythingdone.views.recording.fablesol

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import org.junit.Assert.assertTrue
import org.junit.Test

class FableSolFirstAudioFrameTest {
    @Test fun silentFirstCaptureDoesNotChangeThePreparedWaterHeight() = checkFirstCapture(false)
    @Test fun audibleFirstCaptureDoesNotChangeThePreparedWaterHeight() = checkFirstCapture(true)

    private fun checkFirstCapture(audible: Boolean) {
        // 每次重新创建覆盖兼容窗口；使用与生产渲染器相同的工厂和真实 PCM 分析入口。
        repeat(3) { viewport ->
            val mapper = FableSolFeatureMapper(FableSolParams())
            val sim = mapper.createSimulation()
            if (viewport == 1) sim.setRenderViewportDp(384.0, 600.0, true)
            if (viewport == 2) sim.setRenderViewportDp(384.0, 824.0, true, 112.0)
            repeat(12) { sim.update(1.0 / 60) }
            val before = DoubleArray(FableSolSpec.N_LAYERS).also(sim::fillLayerDcDp)
            val analyzer = FableSolRealtimeAnalyzer(16000, FableSolCaptureProfile.PHONE_CAPTURE_V1)
            val pcm = DoubleArray(4096) { if (audible) .12 * sin(2 * PI * 220 * it / 16000) else 0.0 }
            val frames = analyzer.feed(pcm).first
            assertTrue("必须实际产出首批音频特征", frames.isNotEmpty())
            mapper.applyFrame(sim, frames.first())
            sim.update(1.0 / 60)
            val after = DoubleArray(FableSolSpec.N_LAYERS).also(sim::fillLayerDcDp)
            val jump = before.indices.maxOf { abs(after[it] - before[it]) }
            assertTrue("首批音频造成基础层高突变 $jump dp", jump < .5)
        }
    }
}
