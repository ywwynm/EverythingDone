package com.ywwynm.everythingdone.views.recording.fablesol

import android.content.Context
import android.opengl.GLES30
import org.json.JSONObject
import org.json.JSONArray
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

/** 同一帧、同一场景纹理和星表，对比优化与完整参考的 FP16 全分辨率输出。 */
internal class FableSolGlareComparison(context: Context, private val width: Int, private val height: Int) {
    private val reference = FableSolGlareReference(context.assets)
    private val pixels = width * height * 4
    private val actual = ByteBuffer.allocateDirect(pixels * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
    private val expected = ByteBuffer.allocateDirect(pixels * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
    private var frames = 0
    private var litFrames = 0
    private var different = 0L
    private var maxDifference = 0f
    private var peak = 0f
    private val timings = JSONArray()
    fun compare(renderer: FableSolGlRenderer) {
        compareOne(renderer, false)
        compareOne(renderer, true)
    }
    private fun compareOne(renderer: FableSolGlRenderer, synthetic: Boolean) {
        val pass = field<FableSolGlarePass>(renderer, "glarePass")
        val params = field<FableSolParams>(renderer, "params")
        val starField = field<FableSolStarField>(renderer, "starField")
        val oldCount = starField.starCount
        val oldData = if (synthetic) starField.starData.copyOf() else null
        if (synthetic) {
            val count = if (frames % 8 == 7) 0 else FableSolStarField.MAX_STARS
            starField.javaClass.getDeclaredField("starCount").also { it.isAccessible = true }.setInt(starField, count)
            val theta = field<Float>(renderer, "rotationRad").toDouble()
            for (i in 0 until count) {
                // 包含画外、四边、相隔较远的光源；下一次切回空表检查旧数据清除。
                val x = ((i % 3) * .5 * width - width * .5 + (frames - 8) * 7).toFloat()
                val y = ((i / 3) * .5 * height - height * .5 + (frames - 8) * 5).toFloat()
                val at = i * FableSolStarField.FLOATS_PER_STAR
                starField.starData[at] = (kotlin.math.cos(theta) * x - kotlin.math.sin(theta) * y).toFloat()
                starField.starData[at + 1] = (kotlin.math.sin(theta) * x + kotlin.math.cos(theta) * y).toFloat()
                starField.starData[at + 2] = 3.6f
                starField.starData[at + 3] = 1f; starField.starData[at + 4] = .81f; starField.starData[at + 5] = .6f
                starField.starData[at + 6] = i * 17f + 1f
            }
        }
        val scene = field<Int>(renderer, "sceneTextureId")
        val linear = field<Boolean>(renderer, "sceneLinear")
        val cap = 1f + (field<Float>(renderer, "hdrHeadroom") - 1f) * field<Float>(renderer, "hdrGain")
        val rotation = field<Float>(renderer, "rotationRad")
        val density = field<Double>(renderer, "density")
        val strength = params.get("glare_strength").toFloat()
        val halo = params.get("glare_halo").toFloat()
        val length = params.get("glare_needle_length").toFloat()
        val count = params.get("glare_needle_count").toInt()
        val variance = params.get("glare_needle_variance").toFloat()
        val time = field<FableSolSimulation>(renderer, "sim").t
        fun optimized() = pass.render(scene, width, height, linear, cap, rotation, density,
            strength, halo, length, count, variance, time, starField)
        fun original() = reference.render(scene, width, height, linear, cap, rotation, density,
            strength, halo, length, count, variance, time, starField)
        // 同帧交替顺序，排除程序建立／像素读回；这是驱动提交至 GPU 完成的墙钟耗时，
        // 不能当作整机帧率或纯 GPU 时间。先暖两次，再交替测六对。
        repeat(2) { optimized(); original(); GLES30.glFinish() }
        fun measure(draw: () -> Int): Double {
            GLES30.glFinish()
            val start = System.nanoTime()
            draw(); GLES30.glFinish()
            return (System.nanoTime() - start) / 1e6
        }
        val aTimes = mutableListOf<Double>(); val rTimes = mutableListOf<Double>()
        repeat(6) { i ->
            if (i % 2 == 0) { aTimes += measure(::optimized); rTimes += measure(::original) }
            else { rTimes += measure(::original); aTimes += measure(::optimized) }
        }
        timings.put(JSONObject().put("synthetic", synthetic).put("stars", starField.starCount)
            .put("optimizedMs", JSONArray(aTimes)).put("referenceMs", JSONArray(rTimes)))
        optimized()
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, field(pass, "outputFramebufferId"))
        GLES30.glReadPixels(0, 0, width, height, GLES30.GL_RGBA, GLES30.GL_FLOAT, actual)
        check(GLES30.glGetError() == GLES30.GL_NO_ERROR)
        original()
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, field(reference, "outputFramebufferId"))
        GLES30.glReadPixels(0, 0, width, height, GLES30.GL_RGBA, GLES30.GL_FLOAT, expected)
        check(GLES30.glGetError() == GLES30.GL_NO_ERROR)
        for (i in 0 until pixels) {
            val a = actual.get(i); val e = expected.get(i)
            if (a != e) { different++; maxDifference = maxOf(maxDifference, abs(a - e)) }
            if (i % 4 != 3) peak = maxOf(peak, e)
        }
        frames++
        if (starField.starCount > 0) litFrames++
        if (oldData != null) {
            oldData.copyInto(starField.starData)
            starField.javaClass.getDeclaredField("starCount").also { it.isAccessible = true }.setInt(starField, oldCount)
        }
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
    }
    fun result() = JSONObject().put("frames", frames).put("litFrames", litFrames)
        .put("comparedComponents", frames.toLong() * pixels).put("differentComponents", different)
        .put("maxDifference", maxDifference).put("peakLinear", peak).put("timings", timings)
    fun close() = reference.release()
    @Suppress("UNCHECKED_CAST")
    private fun <T> field(owner: Any, name: String): T {
        val direct = runCatching { owner.javaClass.getDeclaredField(name) }.getOrNull()
        if (direct != null) { direct.isAccessible = true; return direct.get(owner) as T }
        val lazy = owner.javaClass.getDeclaredField(name + "$" + "delegate").also { it.isAccessible = true }
        return (lazy.get(owner) as Lazy<*>).value as T
    }
}
