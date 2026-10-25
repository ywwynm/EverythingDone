package com.ywwynm.everythingdone.views.recording.fablesol

import android.content.Context
import android.graphics.Color
import android.opengl.GLES30
import com.ywwynm.everythingdone.model.ThingBackground
import org.json.JSONObject
import org.json.JSONArray
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.cos
import kotlin.math.sin

/** 同一 EGL 上逐帧比较旧采样＋每帧背景与批量采样＋缓存，含配色／尺寸／HDR 变化。 */
internal object FableSolSceneComparison {
    fun run(context: Context, width: Int, height: Int, hdr: Boolean, referenceOnly: Boolean = false,
            homeTiltParity: Boolean = false): JSONObject {
        if (!homeTiltParity) return compare(context, width, height, hdr, referenceOnly, true, null, false)
        // 首页固定倾角的音频画面应逐像素不变；弹窗连动态倾斜画面也必须逐像素不变。
        val density = context.resources.displayMetrics.density
        val scenes = JSONArray()
        for (angle in listOf(0.0, 60.0)) scenes.put(compare(context, width, height, hdr,
            false, true, angle, true))
        scenes.put(compare(context, (280 * density).toInt(), (420 * density).toInt(), hdr,
            false, false, null, true))
        return JSONObject().put("scenes", scenes).put("hdr", hdr).put("homeTiltParity", true)
    }

    private fun compare(context: Context, width: Int, height: Int, hdr: Boolean, referenceOnly: Boolean,
                        overlay: Boolean, staticAngle: Double?, homeTiltParity: Boolean): JSONObject {
        val density = context.resources.displayMetrics.density.toDouble()
        val reference = FableSolGlRenderer(context, density)
        val actual = FableSolGlRenderer(context, density)
        val a = ByteBuffer.allocateDirect(width * height * 16).order(ByteOrder.nativeOrder())
        val b = ByteBuffer.allocateDirect(width * height * 16).order(ByteOrder.nativeOrder())
        var compared = 0L
        var captures = 0
        var different = 0L
        var maximumByteDelta = 0
        fun read(renderer: FableSolGlRenderer, buffer: ByteBuffer): Int {
            val w = field<Int>(renderer, "width")
            val h = field<Int>(renderer, "height")
            val linear = field<Boolean>(renderer, "sceneLinear")
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, field(renderer, "sceneFramebufferId"))
            buffer.clear()
            GLES30.glReadPixels(0, 0, w, h, GLES30.GL_RGBA,
                if (linear) GLES30.GL_FLOAT else GLES30.GL_UNSIGNED_BYTE, buffer)
            check(GLES30.glGetError() == GLES30.GL_NO_ERROR) { "场景读回失败" }
            return w * h * 4 * if (linear) 4 else 1
        }
        try {
            for (renderer in listOf(reference, actual)) {
                renderer.initialize(hdr)
                renderer.setOverlayMode(overlay)
                if (homeTiltParity && renderer === reference)
                    field<FableSolSimulation>(renderer, "sim").homeTiltResponseEnabledForTest = false
                renderer.setPresentationAlpha(1f)
                renderer.resize(width, height)
                renderer.setOfflineTimebase(true)
                renderer.setOfflineFixedDt(1.0 / 30)
                renderer.setThingBackground(ThingBackground.pure(Color.rgb(38, 166, 154)))
                renderer.setTuningValue("demo_mode", 1.0)
                if (hdr) renderer.primeHdrForExport(3f)
            }
            reference.forceRedrawEnvironmentForTest = true
            field<FableSolSimulation>(reference, "sim").surface2d.forceKotlinFieldForTest = true
            if (referenceOnly) {
                actual.forceRedrawEnvironmentForTest = true
                field<FableSolSimulation>(actual, "sim").surface2d.forceKotlinFieldForTest = true
            }
            for (frame in 0 until 42) {
                for (renderer in listOf(reference, actual)) {
                    val angle = staticAngle?.let(Math::toRadians) ?: (frame * .21)
                    renderer.setGravity(sin(angle).toFloat(), cos(angle).toFloat(), .35f)
                    when (frame) {
                        6 -> renderer.setThingBackground(ThingBackground.gradient(Color.RED, Color.BLUE,
                            ThingBackground.Orientation.LB_RT))
                        12 -> renderer.beginBackgroundTransition(ThingBackground.pure(Color.rgb(95, 71, 159)))
                        20 -> renderer.resize(width - 7, height - 11)
                        25 -> renderer.resize(width, height)
                        30 -> renderer.setHdrStrength(1.25f)
                    }
                    renderer.render(1_000_000_000L + frame * 33_333_333L)
                    if (frame in (if (homeTiltParity) setOf(0, 7, 20, 41)
                                  else setOf(0, 1, 5, 6, 7, 12, 13, 19, 20, 25, 29, 30, 41))) {
                        val size = read(renderer, if (renderer === reference) a else b)
                        if (renderer === actual) {
                            val expectedVertices = field<FloatArray>(reference, "vertexData")
                            val actualVertices = field<FloatArray>(actual, "vertexData")
                            for (i in 0 until field<Int>(actual, "vertexFloatCount")) {
                                check(expectedVertices[i].toRawBits() == actualVertices[i].toRawBits()) {
                                    "顶点不同 frame=$frame index=$i ${expectedVertices[i]} != ${actualVertices[i]}"
                                }
                            }
                            for (i in 0 until size) if (a.get(i) != b.get(i)) {
                                different++
                                maximumByteDelta = maxOf(maximumByteDelta,
                                    kotlin.math.abs((a.get(i).toInt() and 255) - (b.get(i).toInt() and 255)))
                            }
                            compared += size
                            captures++
                        }
                    }
                }
            }
            return JSONObject().put("hdr", hdr).put("width", width).put("height", height)
                .put("captures", captures).put("comparedBytes", compared).put("differentBytes", different)
                .put("maximumByteDelta", maximumByteDelta).put("referenceOnly", referenceOnly)
                .put("overlay", overlay).put("staticAngle", staticAngle ?: JSONObject.NULL)
        } finally {
            actual.release()
            reference.release()
        }
    }

    @Suppress("UNCHECKED_CAST") private fun <T> field(owner: Any, name: String): T = try {
        owner.javaClass.getDeclaredField(name).apply { isAccessible = true }.get(owner) as T
    } catch (_: NoSuchFieldException) {
        (owner.javaClass.getDeclaredField(name + "$" + "delegate").apply { isAccessible = true }
            .get(owner) as Lazy<*>).value as T
    }
}
