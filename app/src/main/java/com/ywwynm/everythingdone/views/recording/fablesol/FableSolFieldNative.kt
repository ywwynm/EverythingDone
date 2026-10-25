package com.ywwynm.everythingdone.views.recording.fablesol

import java.nio.ByteBuffer

/** 方向场采样：按行块批量执行，保留 Kotlin 物理状态及加载失败时的原计算路径。 */
internal object FableSolFieldNative {
    val available: Boolean = try {
        System.loadLibrary("particle_material")
        true
    } catch (_: LinkageError) { false } catch (_: SecurityException) { false }

    external fun sample(
        coefficients: ByteBuffer,
        output: ByteBuffer,
        modes: Int,
        packets: Int,
        points: Int,
        rows: Int,
        startRow: Int,
        endRow: Int,
        lo: Int,
        hi: Int,
        lag: Double,
        depth: Double,
        gridSpacing: Double
    ): Int
}
