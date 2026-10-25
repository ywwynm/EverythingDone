package com.ywwynm.everythingdone.speech

import androidx.recyclerview.widget.DefaultItemAnimator
import androidx.recyclerview.widget.RecyclerView
import com.ywwynm.everythingdone.R

/** 一次语音落位期间保留 RecyclerView 的旧位置，等飞行就绪再一起启动移动。 */
internal class SpeechLandingItemAnimator(original: DefaultItemAnimator, private val targetId: Long) : DefaultItemAnimator() {
    private var released = false

    init {
        addDuration = original.addDuration
        removeDuration = original.removeDuration
        moveDuration = DURATION
        changeDuration = original.changeDuration
        supportsChangeAnimations = original.supportsChangeAnimations
    }

    override fun runPendingAnimations() {
        if (released) super.runPendingAnimations()
    }

    fun startWithFlight() {
        released = true
        super.runPendingAnimations()
    }

    private fun isTarget(holder: RecyclerView.ViewHolder) =
        holder.itemView.getTag(R.id.tag_thing_card_bound_stable_id) == targetId

    private fun resetTarget(holder: RecyclerView.ViewHolder) {
        endAnimation(holder)
        holder.itemView.apply { alpha = 1f; translationX = 0f; translationY = 0f }
    }

    // 新卡片由预览层完成入场；原生目标始终使用最终布局，避免重复淡入或捕获临时位置。
    override fun animateAdd(holder: RecyclerView.ViewHolder): Boolean {
        if (!isTarget(holder)) return super.animateAdd(holder)
        resetTarget(holder)
        dispatchAddFinished(holder)
        return false
    }

    override fun animateMove(holder: RecyclerView.ViewHolder, fromX: Int, fromY: Int, toX: Int, toY: Int): Boolean {
        if (!isTarget(holder)) return super.animateMove(holder, fromX, fromY, toX, toY)
        resetTarget(holder)
        dispatchMoveFinished(holder)
        return false
    }

    companion object { const val DURATION = 380L }
}
