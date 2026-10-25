package com.ywwynm.everythingdone.views

import android.app.Application
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.View
import android.view.Gravity
import android.widget.TextView
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import com.ywwynm.everythingdone.R
import com.ywwynm.everythingdone.helpers.CoverGenerationState
import java.io.Closeable
import java.io.File
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.util.ReflectionHelpers

/** 使用真实 TextView 与生成绑定绘制像素；资源替身仅提供状态文案。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Suppress("DEPRECATION")
class CoverGenerationAlignmentTest {
    private val app = RuntimeEnvironment.getApplication()
    private val strings = mapOf(
        R.string.cover_generation_waiting to "等待生成动态封面",
        R.string.cover_generation_preparing to "准备动态封面",
        R.string.cover_generation_running to "动态封面生成中",
        R.string.cover_generation_finalizing to "正在编码动态封面",
        R.string.cover_generation_failed to "动态封面生成失败",
        R.string.cover_generation_retry to "重新生成动态封面"
    )
    private val context = object : ContextThemeWrapper(app, android.R.style.Theme_Material_Light) {
        private val testResources = object : Resources(app.assets, app.resources.displayMetrics,
            app.resources.configuration) {
            init { ReflectionHelpers.setField(this, "mClassLoader", javaClass.classLoader) }
            override fun getText(id: Int): CharSequence = strings[id] ?: super.getText(id)
            override fun getString(id: Int): String = strings[id] ?: super.getString(id)
            @Suppress("DEPRECATION")
            override fun getColor(id: Int): Int = when (id) {
                androidx.cardview.R.color.cardview_light_background -> Color.WHITE
                androidx.cardview.R.color.cardview_dark_background -> Color.BLACK
                else -> super.getColor(id)
            }
        }
        override fun getResources() = testResources
    }

    @Test fun `已有数量行切换生成状态后图标与文字实际像素居中`() {
        verifyAlignment(layoutBeforeDraw = true)
    }

    @Test fun `状态更新先绘制后重新布局时图标不能使用失效基线`() {
        for (size in listOf(22f, 33f, 44f)) verifyAlignment(layoutBeforeDraw = false, textSize = size)
    }

    @Test fun `背景封面的独立图标先于失效文字布局绘制也保持对齐`() {
        verifyAlignment(layoutBeforeDraw = false, inline = true)
    }

    private fun verifyAlignment(layoutBeforeDraw: Boolean, textSize: Float = 33f, inline: Boolean = false) {
        val text = TextView(context).apply {
            layoutParams = FrameLayout.LayoutParams(-2, -2)
            setSingleLine(true)
            ellipsize = TextUtils.TruncateAt.END
            setTextSize(TypedValue.COMPLEX_UNIT_PX, textSize)
            setPadding(12, 9, 12, 9)
            setTextColor(Color.BLACK)
            this.text = "1 张图片，1 个视频"
        }
        val originalIcon = ColorDrawable(Color.BLACK)
        val iconView = if (inline) ImageView(context).apply {
            layoutParams = LinearLayout.LayoutParams(48, 48).apply { gravity = Gravity.CENTER_VERTICAL }
            setPadding(3, 3, 0, 0)
            setImageDrawable(originalIcon)
        } else null
        val row = if (iconView == null) text else LinearLayout(context).apply {
            addView(iconView)
            addView(text, LinearLayout.LayoutParams(-2, -2).apply {
                gravity = Gravity.CENTER_VERTICAL
                leftMargin = 24
            })
        }
        layout(row)
        val originalHeight = text.height
        val count = text.text
        val binding = CoverGenerationBinding(InterceptTouchCardView(context), text, iconView,
            text.text, { _, _, _ -> Closeable {} }, { true }, {})
        val errors = mutableListOf<String>()
        try {
            for (state in listOf(CoverGenerationState.WAITING, CoverGenerationState.PREPARING,
                CoverGenerationState.framesProcessed(36, 75), CoverGenerationState.FINALIZING,
                CoverGenerationState.FAILED)) {
                binding.showState(state)
                if (layoutBeforeDraw) layout(row)
                val baselineBefore = text.baseline
                assertEquals("${state.phase} 不改变原行高", originalHeight, text.height)
                val bitmap = Bitmap.createBitmap(row.width, row.height, Bitmap.Config.ARGB_8888)
                row.draw(Canvas(bitmap))
                val icon = ink(bitmap, 0, iconView?.right ?: text.compoundPaddingLeft)
                val label = ink(bitmap, text.left + text.compoundPaddingLeft, bitmap.width)
                val diagnostic = "${state.phase}: icon=$icon label=$label baseline=$baselineBefore->${text.baseline} scroll=${text.scrollY}"
                println(diagnostic)
                if (icon.isEmpty || kotlin.math.abs(icon.exactCenterY() - label.exactCenterY()) > 1.5f) {
                    errors += diagnostic
                }
                val output = File("build/outputs/cover-alignment/$inline-$layoutBeforeDraw-$textSize-${state.phase}.png")
                requireNotNull(output.parentFile).mkdirs()
                output.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                bitmap.recycle()
            }
            assertTrue(errors.joinToString("\n"), errors.isEmpty())
            binding.showState(CoverGenerationState.READY)
            layout(row)
            assertEquals(count, text.text)
            assertEquals(originalHeight, text.height)
            if (iconView == null) assertNull(text.compoundDrawablesRelative[0])
            else assertSame(originalIcon, iconView.drawable)
        } finally { binding.close() }
    }

    private fun layout(view: View) {
        view.measure(View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        view.layout(0, 0, view.measuredWidth, view.measuredHeight)
    }

    private fun ink(bitmap: Bitmap, left: Int, right: Int): Rect {
        val bounds = Rect()
        for (y in 0 until bitmap.height) for (x in left until right) {
            if (Color.alpha(bitmap.getPixel(x, y)) >= 64) bounds.union(x, y, x + 1, y + 1)
        }
        return bounds
    }
}
