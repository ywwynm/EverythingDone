package com.ywwynm.everythingdone.speech

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.core.view.WindowCompat
import com.ywwynm.everythingdone.activities.ThingsActivity
import com.ywwynm.everythingdone.views.particledismiss.DialogSystemDim

/** 卓易通首页复用音频弹窗的 C 系统暗层；原长按手势仍由 Activity 的 FAB 接收。 */
internal class HomeSpeechWindow(activity: ThingsActivity, private val parent: FrameLayout,
                                content: FrameLayout) : AutoCloseable {
    private val dialog = Dialog(activity)
    private val window: Window = checkNotNull(dialog.window)
    private val dim: DialogSystemDim
    private var shown = false
    val previewAnchor: View get() = window.decorView
    val refreshWindow: Window get() = window
    private val layout = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> updateBounds() }

    init {
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        window.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.attributes = window.attributes.apply {
            gravity = Gravity.TOP or Gravity.LEFT
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            setFitInsetsTypes(0)
            title = "HomeSpeechHdrWindow"
        }
        dim = DialogSystemDim(window, activity, "HomeSpeechInput")
        dialog.setContentView(content)
        window.decorView.setPadding(0, 0, 0, 0)
        window.decorView.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        updateBounds()
    }

    fun show() {
        if (shown) return
        shown = true
        updateBounds()
        dialog.show()
        dim.show(appearanceAnimated = true)
        parent.addOnLayoutChangeListener(layout)
    }

    /** 录音时沿用音频弹窗的系统暗层，退场跟随水体收回；结束后必须 close，不能仅设为 0。 */
    fun setProgress(progress: Float) { dim.appearanceProgress(progress) }

    private fun updateBounds() {
        val at = IntArray(2).also(parent::getLocationOnScreen)
        val params = window.attributes
        val width = parent.width.coerceAtLeast(1)
        val height = parent.height.coerceAtLeast(1)
        if (params.width == width && params.height == height && params.x == at[0] && params.y == at[1]) return
        window.attributes = params.apply { this.width = width; this.height = height; x = at[0]; y = at[1] }
    }

    override fun close() {
        parent.removeOnLayoutChangeListener(layout)
        dim.removeImmediately()
        dialog.dismiss()
        shown = false
    }
}
