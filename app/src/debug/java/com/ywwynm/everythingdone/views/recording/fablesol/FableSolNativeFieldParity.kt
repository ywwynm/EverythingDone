package com.ywwynm.everythingdone.views.recording.fablesol

import org.json.JSONObject
import org.json.JSONArray

/** 真机执行 JNI 和 Kotlin 两条生产采样路径，比较全部下游几何与坡度的原始位。 */
internal object FableSolNativeFieldParity {
    fun run(): JSONObject {
        check(FableSolFieldNative.available) { "本地库未加载，不能用 Kotlin 回退冒充 JNI 通过" }
        var count = 0L
        var cases = 0
        for ((width, height) in listOf(384.0 to 823.0, 960.0 to 640.0, 640.0 to 960.0)) {
            for (angle in listOf(0.0, 75.0, -135.0, 35.0, 89.0)) {
                val params = FableSolParams()
                val stress = angle == 35.0 || angle == 89.0
                if (stress) {
                    params.setForTest("surface_spectrum_gain", 2.4)
                    params.setForTest("ambient_gain", 1.2)
                    params.setForTest("surface_spread_deg", 52.0)
                }
                val sim = FableSolSimulation(params)
                sim.setRenderViewportDp(width, height, true, (height - 600.0).coerceAtLeast(0.0) * .5)
                sim.setTilt(angle, snap = true)
                sim.setPitch(if (angle == 0.0) -32.0 else 47.0, snap = true)
                sim.surface2d.clearPacketsForTest()
                repeat(if (angle == 0.0) 0 else if (stress) 24 else 7) { i ->
                    sim.surface2d.injectPacket(sim, .35 + .08 * i, .1 + .12 * i, i % 2 == 0)
                }
                repeat(31) { sim.update(FableSolSpec.PHYSICS_DT) }
                if (stress) sim.surface2d.setEnergyBandsForTest(.9, .85, .8)
                for (full in listOf(false, true)) {
                    val info = sim.continuousRenderInfo().let {
                        if (full) FableSolRenderInfo(0, FableSolSpec.N_POINTS, it.thetaRad, it.hG) else it
                    }
                    sim.surface2d.forceKotlinFieldForTest = true
                    val reference = snapshot(sim.surface2d.sample(sim, info))
                    val repaired = sim.surface2d.perfWorldRepairRows
                    sim.surface2d.forceKotlinFieldForTest = false
                    val actual = snapshot(sim.surface2d.sample(sim, info))
                    check(repaired == sim.surface2d.perfWorldRepairRows) { "JNI 单调修复计数不同" }
                    check(reference.size == actual.size)
                    for (i in reference.indices) check(reference[i] == actual[i]) {
                        "JNI 不逐位一致：${width}x$height angle=$angle full=$full index=$i " +
                            "${reference[i]} != ${actual[i]}"
                    }
                    count += actual.size
                    cases++
                }
            }
        }
        val benchmark = JSONArray()
        val sim = FableSolSimulation(FableSolParams())
        sim.setRenderViewportDp(384.0, 823.0, true, 111.5)
        sim.setTilt(75.0, snap = true)
        repeat(7) { sim.surface2d.injectPacket(sim, .7, .2 + it * .1, it % 2 == 0) }
        repeat(31) { sim.update(FableSolSpec.PHYSICS_DT) }
        val info = sim.continuousRenderInfo()
        repeat(4) { round ->
            for (kotlin in if (round % 2 == 0) listOf(true, false) else listOf(false, true)) {
                val totals = ArrayList<Double>()
                val fields = ArrayList<Double>()
                sim.surface2d.forceKotlinFieldForTest = kotlin
                repeat(80) { iteration ->
                    val start = System.nanoTime()
                    sim.surface2d.sample(sim, info)
                    val end = System.nanoTime()
                    if (iteration >= 20) {
                        totals.add((end - start) / 1e6)
                        fields.add(sim.surface2d.perfFieldNs / 1e6)
                    }
                }
                benchmark.put(JSONObject().put("round", round).put("kotlin", kotlin)
                    .put("sampleP50Ms", totals.sorted()[totals.size / 2])
                    .put("fieldP50Ms", fields.sorted()[fields.size / 2]))
            }
        }
        return JSONObject().put("nativeAvailable", true).put("cases", cases).put("benchmark", benchmark)
            .put("comparedComponents", count).put("differentComponents", 0)
    }

    private fun snapshot(sample: FableSolContinuousSurface.Sample): LongArray {
        val sources = listOf(sample.eta, sample.worldEta, sample.orbitX, sample.orbitZ,
            sample.orbitXSlope, sample.orbitZSlope, sample.slopeX, sample.slopeZ)
        val out = LongArray(sources.size * FableSolContinuousSurface.Z_ROWS * (sample.windowHi - sample.windowLo + 1))
        var at = 0
        for (source in sources) for (row in source) for (x in sample.windowLo..sample.windowHi) {
            out[at++] = java.lang.Double.doubleToRawLongBits(row[x])
        }
        return out
    }
}
