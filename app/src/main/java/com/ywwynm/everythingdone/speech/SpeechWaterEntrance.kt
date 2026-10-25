package com.ywwynm.everythingdone.speech

import android.provider.Settings
import android.view.Choreographer
import android.view.View

/** 水体进退场的帧时钟；录音从长按起立即开始，卡片飞入列表仍由落位动画负责。 */
internal class SpeechWaterEntrance(
    private val view: View,
    private val update: (Float) -> Unit,
    private val done: () -> Unit,
    reversing: Boolean = false
) : Choreographer.FrameCallback {
    private val choreographer = Choreographer.getInstance()
    private val progress = SpeechEntranceProgress(Settings.Global.getFloat(
        view.context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f), reversing)
    private var running = false

    fun start() {
        running = true
        choreographer.postFrameCallback(this)
    }
    fun cancel() {
        running = false
        choreographer.removeFrameCallback(this)
    }
    override fun doFrame(frameTimeNanos: Long) {
        if (!running) return
        if (!view.isAttachedToWindow) { cancel(); return }
        update(progress.advance(frameTimeNanos))
        if (!running) return
        if (progress.finished) { running = false; done() }
        else choreographer.postFrameCallback(this)
    }
}
