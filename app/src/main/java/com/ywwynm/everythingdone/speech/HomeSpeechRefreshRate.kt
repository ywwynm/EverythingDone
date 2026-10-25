package com.ywwynm.everythingdone.speech

import android.app.Activity
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.Window
import android.view.WindowManager
import com.ywwynm.everythingdone.views.recording.fablesol.FableSolRefreshRatePolicy

/** 只在首页语音交互可见期间持有窗口请求，退出／中断后恢复原值。Surface 另行投票。 */
internal class HomeSpeechRefreshRate(private val activity: Activity) : AutoCloseable {
    private data class Saved(val hz: Float, val mode: Int, val balanced: Boolean?)
    private val windows = linkedMapOf<Window, Saved>()
    private val displays = activity.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    private var popup: View? = null
    private val listener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = refresh()
        override fun onDisplayRemoved(displayId: Int) = refresh()
        override fun onDisplayChanged(displayId: Int) = refresh()
    }

    fun start(compatibilityWindow: Window?) {
        if (windows.isEmpty()) displays.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
        for (window in listOfNotNull(activity.window, compatibilityWindow)) {
            windows.getOrPut(window) {
                Saved(window.attributes.preferredRefreshRate, window.attributes.preferredDisplayModeId,
                    if (Build.VERSION.SDK_INT >= 35) window.isFrameRatePowerSavingsBalanced else null)
            }
        }
        refresh()
    }

    fun includePopup(root: View) { popup = root; refresh() }

    private fun refresh() {
        if (windows.isEmpty()) return
        val display = activity.window.decorView.display ?: return
        val current = display.mode
        val best = FableSolRefreshRatePolicy.highest(display.supportedModes.map {
            FableSolRefreshRatePolicy.Mode(it.modeId, it.physicalWidth, it.physicalHeight, it.refreshRate)
        }, current.physicalWidth, current.physicalHeight) ?: return
        for (window in windows.keys) {
            val attributes = window.attributes
            if (attributes.preferredRefreshRate != best.hz || attributes.preferredDisplayModeId != best.id) {
                attributes.preferredRefreshRate = best.hz
                attributes.preferredDisplayModeId = best.id
                window.attributes = attributes
            }
            if (Build.VERSION.SDK_INT >= 35 && window.isFrameRatePowerSavingsBalanced)
                window.isFrameRatePowerSavingsBalanced = false
        }
        popup?.takeIf { it.isAttachedToWindow }?.let { view ->
            val attributes = view.layoutParams as? WindowManager.LayoutParams ?: return@let
            val balanced = Build.VERSION.SDK_INT >= 35 && attributes.isFrameRatePowerSavingsBalanced
            if (attributes.preferredRefreshRate != best.hz || attributes.preferredDisplayModeId != best.id || balanced) {
                attributes.preferredRefreshRate = best.hz
                attributes.preferredDisplayModeId = best.id
                if (Build.VERSION.SDK_INT >= 35) attributes.isFrameRatePowerSavingsBalanced = false
                (activity.getSystemService(Context.WINDOW_SERVICE) as WindowManager).updateViewLayout(view, attributes)
            }
        }
    }

    override fun close() {
        if (windows.isEmpty()) return
        displays.unregisterDisplayListener(listener)
        popup = null
        for ((window, saved) in windows) {
            window.attributes = window.attributes.apply {
                preferredRefreshRate = saved.hz; preferredDisplayModeId = saved.mode
            }
            if (Build.VERSION.SDK_INT >= 35 && saved.balanced != null)
                window.isFrameRatePowerSavingsBalanced = saved.balanced
        }
        windows.clear()
    }
}
