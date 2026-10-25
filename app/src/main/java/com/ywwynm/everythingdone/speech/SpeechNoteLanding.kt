package com.ywwynm.everythingdone.speech

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.graphics.*
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import androidx.cardview.widget.CardView
import androidx.core.view.doOnPreDraw
import androidx.recyclerview.widget.DefaultItemAnimator
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearSmoothScroller
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.StaggeredGridLayoutManager
import com.ywwynm.everythingdone.BuildConfig
import com.ywwynm.everythingdone.R
import com.ywwynm.everythingdone.activities.ThingsActivity
import com.ywwynm.everythingdone.adapters.ThingsAdapterWrapper
import com.ywwynm.everythingdone.adapters.ThingListPresentation
import com.ywwynm.everythingdone.interaction.UiInteractions
import com.ywwynm.everythingdone.managers.ThingManager
import com.ywwynm.everythingdone.model.ThingBackground
import com.ywwynm.everythingdone.utils.BackgroundUtil
import com.ywwynm.everythingdone.views.ThingDetailTransitionShadow
import com.ywwynm.everythingdone.views.particledismiss.ParticleHardwareSnapshot
import com.ywwynm.everythingdone.views.particledismiss.ParticleWindowFrameSwitch
import com.ywwynm.everythingdone.views.particledismiss.ThingListRemovalDiff
import kotlin.math.abs
import kotlin.math.roundToInt

/** 保存已经完成；本类只负责列表定位、覆盖层交接以及所有退出路径的恢复。 */
internal class SpeechNoteLanding(
    private val activity: ThingsActivity,
    private val list: RecyclerView,
    private val adapter: ThingsAdapterWrapper,
    private val source: CardView,
    private val thingId: Long,
    private val background: ThingBackground,
    private val refresh: () -> Unit,
    private val onFlying: () -> Unit,
    private val onFinished: () -> Unit
) {
    private val host = source.parent as ViewGroup
    private val manager = ThingManager.getInstance(activity)!!
    private val originalItemAnimator = list.itemAnimator
    private val listAnimation = (originalItemAnimator as? DefaultItemAnimator)?.let { SpeechLandingItemAnimator(it, thingId) }
    private var input: UiInteractions.Modal? = null
    private var animator: ValueAnimator? = null
    private var layer: LandingLayer? = null
    private var from: Frame? = null
    private var to: Frame? = null
    private var target: CardView? = null
    private var stableRect: RectF? = null
    private var stableFrames = 0
    private var repositioning = false
    private var capturing = false
    private var frozen = false
    private var started = false
    private var handingOff = false
    private var nativeFrameCallback: Runnable? = null
    private var nativeDrawListener: android.view.ViewTreeObserver.OnDrawListener? = null
    private val handoffTimeout = Runnable { if (isRunning && handingOff) finishNow("landed") }
    internal var isRunning = true
        private set
    internal var finishReason = "running"
        private set
    internal val progress get() = layer?.progress ?: 0f
    internal val currentBounds get() = layer?.rect?.let(::RectF)
    internal val targetBounds get() = to?.rect?.let(::RectF)
    internal val currentElevation get() = layer?.shadow?.elevation ?: source.cardElevation
    internal val targetElevation get() = to?.shadow?.elevation ?: 0f
    internal val preparationState get() = "position=${manager.getListPositionForThingId(thingId)}, " +
        "scroll=${list.scrollState}, pending=${list.hasPendingAdapterUpdates()}, layout=${list.isLayoutRequested}, " +
        "bound=${list.findViewHolderForAdapterPosition(manager.getListPositionForThingId(thingId))?.itemView?.getTag(R.id.tag_thing_card_bound_stable_id)}, " +
        "rect=$stableRect, stable=$stableFrames, capturing=$capturing"
    private val began = SystemClock.uptimeMillis()
    private val timeout = Runnable { finish("preparation-timeout") }
    private val prepareFrame = Runnable { prepareTarget() }
    private val sizeListener = View.OnLayoutChangeListener { _, l, t, r, b, ol, ot, or, ob ->
        if (or > ol && ob > ot && (l != ol || t != ot || r != or || b != ob)) finish("window-changed")
    }

    fun start() {
        if (!isRunning || started) return
        started = true
        input = UiInteractions.restore(activity, "speech-note-landing")
        host.addOnLayoutChangeListener(sizeListener)
        list.stopScroll()
        originalItemAnimator?.endAnimations()
        listAnimation?.let { list.itemAnimator = it }
        adapter.clearArmedNewItemAnimation()
        adapter.setThingHidden(thingId, true)
        val before = adapter.snapshotContentUpdateEntries()
        adapter.holdPresentation(before)
        try {
            // 沿用首页刷新状态／抽屉的流程，只把整表通知合并为逐项更新。
            refresh()
            val after = ThingListPresentation.snapshot(manager.getThingListEntries().orEmpty())
            adapter.publishPresentation(after, DiffUtil.calculateDiff(ThingListRemovalDiff(
                ThingListRemovalDiff.ids(before), ThingListRemovalDiff.ids(after))))
        } finally {
            adapter.releasePresentation()
        }
        host.postDelayed(timeout, 2400)
        mark("preparing")
        // 来源在录音子窗口，终点在 Activity 窗口；全部通过屏幕坐标转到同一宿主。
        source.animate().cancel()
        source.doOnPreDraw {
            if (isRunning) capture(source) { frame ->
                if (!isRunning) return@capture
                if (frame == null) finish("source-unavailable")
                else { from = frame; mark("source-ready"); list.postOnAnimation(prepareFrame) }
            }
        }
    }

    private fun prepareTarget() {
        if (!isRunning || capturing) return
        if (!host.isAttachedToWindow || activity.isFinishing || activity.isDestroyed) { finish("detached"); return }
        val position = manager.getListPositionForThingId(thingId)
        if (position == RecyclerView.NO_POSITION) { finish("target-removed"); return }
        val layout = list.layoutManager ?: run { finish("no-layout"); return }
        // 只等最终布局与滚动就绪；旧卡片保持原位置，移动与飞行在快照准备好后一起启动。
        if (list.isComputingLayout || list.hasPendingAdapterUpdates() || list.isLayoutRequested) {
            list.postOnAnimation(prepareFrame); return
        }
        val bound = list.findViewHolderForAdapterPosition(position)?.itemView
        val card = bound?.takeIf { it.getTag(R.id.tag_thing_card_bound_stable_id) == thingId }
            ?.findViewById<CardView>(R.id.cv_thing)
        if (card == null || list.scrollState != RecyclerView.SCROLL_STATE_IDLE) {
            stableFrames = 0
            if (list.scrollState == RecyclerView.SCROLL_STATE_IDLE) {
                repositioning = true
                // 极远位置先定位到目标附近，再平滑调整；不逐个滚过任意多条置顶记事。
                val first = list.getChildAt(0)?.let(layout::getPosition) ?: position
                if (abs(first - position) > 30 && layout is StaggeredGridLayoutManager) {
                    val nearby = (position + if (first > position) 3 * layout.spanCount else -3 * layout.spanCount)
                        .coerceIn(0, (list.adapter?.itemCount ?: 1) - 1)
                    layout.scrollToPositionWithOffset(nearby, 0)
                } else layout.startSmoothScroll(object : LinearSmoothScroller(activity) {
                    override fun getVerticalSnapPreference() = SNAP_TO_START
                    override fun calculateTimeForScrolling(dx: Int) = super.calculateTimeForScrolling(dx).coerceAtMost(160)
                    override fun calculateTimeForDeceleration(dx: Int) = super.calculateTimeForDeceleration(dx).coerceAtMost(220)
                }.apply { targetPosition = position })
            }
            list.postOnAnimation(prepareFrame); return
        }
        val rect = bounds(card)
        val viewport = bounds(list).apply {
            top += list.paddingTop; bottom -= list.paddingBottom
        }
        val margin = activity.resources.displayMetrics.density * 8
        val dy = if (repositioning) rect.top - viewport.top - margin
            else SpeechLandingGeometry.scrollDelta(rect.top, rect.bottom, viewport.top + margin, viewport.bottom - margin)
        if (abs(dy) > 1f && list.canScrollVertically(if (dy > 0) 1 else -1)) {
            stableFrames = 0
            list.smoothScrollBy(0, dy.roundToInt(), PathInterpolator(.2f, 0f, 0f, 1f), 180)
            list.postOnAnimation(prepareFrame); return
        }
        if (stableRect == rect) stableFrames++ else { stableRect = rect; stableFrames = 0 }
        if (stableFrames < 2) { list.postOnAnimation(prepareFrame); return }
        if (!ValueAnimator.areAnimatorsEnabled()) { finish("animations-disabled"); return }
        target = card
        list.suppressLayout(true); frozen = true; capturing = true
        capture(card) { frame ->
            if (!isRunning) return@capture
            if (frame == null || card.getTag(R.id.tag_thing_card_bound_stable_id) != thingId || bounds(card) != rect) {
                finish("target-changed"); return@capture
            }
            to = frame
            mark("target-ready")
            host.removeCallbacks(timeout)
            fly()
        }
    }

    private fun fly() {
        val from = from ?: return finish("source-unavailable")
        val to = to ?: return finish("target-unavailable")
        val flying = LandingLayer(from, to)
        layer = flying
        host.addView(flying, FrameLayout.LayoutParams(-1, -1))
        // 同一主线程提交隐藏来源、增加覆盖层；目标始终按 ID 隐藏，回收和重绑也不会闪现。
        source.visibility = View.INVISIBLE
        flying.update(0f)
        onFlying()
        listAnimation?.startWithFlight()
        mark("flying")
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = SpeechLandingItemAnimator.DURATION
            interpolator = PathInterpolator(.2f, 0f, 0f, 1f)
            addUpdateListener {
                if (manager.getListPositionForThingId(thingId) == RecyclerView.NO_POSITION || list.hasPendingAdapterUpdates() ||
                    target?.getTag(R.id.tag_thing_card_bound_stable_id) != thingId ||
                    target?.isAttachedToWindow != true || target?.let(::bounds) != to.rect) {
                    finish("target-changed")
                } else { flying.update(it.animatedValue as Float); mark("frame") }
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) { finish("landed") }
            })
            start()
        }
    }

    fun finish(reason: String = "interrupted") {
        if (!isRunning) return
        if (reason == "landed" && layer != null && target?.isAttachedToWindow == true && host.isAttachedToWindow) {
            if (!handingOff) handOffToNativeCard()
            return
        }
        finishNow(reason)
    }

    /** 预览和列表不在同一窗口；同一主线程修改可见性并不等于同一显示帧。 */
    private fun handOffToNativeCard() {
        handingOff = true
        animator?.removeAllListeners(); animator?.cancel(); animator = null
        val flying = layer ?: return finishNow("landed")
        flying.update(1f)
        mark("handoff-started")
        if (Build.VERSION.SDK_INT >= 34) {
            // 沿用粒子动画的跨窗口提交，让卡片和半透明阴影一起交接，避免空帧或双重投影。
            ParticleWindowFrameSwitch.runTogether(listOf(list, host), null, "speech-note-landing", {
                adapter.setThingHidden(thingId, false)
                flying.visibility = View.INVISIBLE
            }) { committed ->
                if (isRunning && handingOff) {
                    if (committed) { mark("handoff-committed"); finishNow("landed") }
                    else { flying.visibility = View.VISIBLE; awaitNativeFrame() }
                }
            }
        } else {
            adapter.setThingHidden(thingId, false)
            awaitNativeFrame()
        }
    }

    /** 旧系统／窗口同步失败时至少保留末帧，直到真实列表完成绘制；不按固定帧数提前撤层。 */
    private fun awaitNativeFrame() {
        val root = list.rootView
        val complete = Runnable {
            if (isRunning && handingOff) { mark("handoff-native-frame"); finishNow("landed") }
        }
        if (Build.VERSION.SDK_INT >= 29 && root.isHardwareAccelerated && root.viewTreeObserver.isAlive) {
            val callback = Runnable { root.post(complete) }
            nativeFrameCallback = callback
            root.viewTreeObserver.registerFrameCommitCallback(callback)
        } else if (root.viewTreeObserver.isAlive) {
            nativeDrawListener = android.view.ViewTreeObserver.OnDrawListener { root.post(complete) }.also {
                root.viewTreeObserver.addOnDrawListener(it)
            }
        }
        root.invalidate()
        host.postDelayed(handoffTimeout, 1200)
    }

    private fun finishNow(reason: String) {
        if (!isRunning) return
        isRunning = false; finishReason = reason
        animator?.removeAllListeners(); animator?.cancel(); animator = null
        host.removeCallbacks(handoffTimeout)
        val observer = list.rootView.viewTreeObserver
        if (observer.isAlive) {
            if (Build.VERSION.SDK_INT >= 29) nativeFrameCallback?.let(observer::unregisterFrameCommitCallback)
            nativeDrawListener?.let(observer::removeOnDrawListener)
        }
        nativeFrameCallback = null; nativeDrawListener = null
        host.removeCallbacks(timeout); list.removeCallbacks(prepareFrame)
        host.removeOnLayoutChangeListener(sizeListener)
        list.stopScroll()
        adapter.setThingHidden(thingId, false)
        layer?.let(host::removeView)
        if (frozen) { list.suppressLayout(false); frozen = false }
        if (started) {
            if (originalItemAnimator is DefaultItemAnimator && listAnimation != null) {
                originalItemAnimator.supportsChangeAnimations = listAnimation.supportsChangeAnimations
            }
            list.itemAnimator = originalItemAnimator
        }
        input?.release(); input = null
        mark("finished")
        layer = null; from = null; to = null; target = null
        onFinished()
    }

    private fun bounds(view: View): RectF {
        val at = IntArray(2); val origin = IntArray(2)
        view.getLocationOnScreen(at); host.getLocationOnScreen(origin)
        return RectF((at[0] - origin[0]).toFloat(), (at[1] - origin[1]).toFloat(),
            (at[0] - origin[0] + view.width).toFloat(), (at[1] - origin[1] + view.height).toFloat())
    }

    private data class Frame(val pixels: Bitmap, val rect: RectF, val radius: Float,
                             val shadow: ThingDetailTransitionShadow.Style?)

    private fun capture(view: CardView, done: (Frame?) -> Unit) {
        if (view.width <= 0 || view.height <= 0 || !view.isAttachedToWindow) { done(null); return }
        val rect = bounds(view)
        val visible = view.visibility
        // captureWithoutShadow 同步录制显示树，回调异步读回；真实窗口不会提交这一临时可见态。
        view.visibility = View.VISIBLE
        try {
            // 隐藏的回收卡片可能从未按新尺寸 draw：背景 bounds / outline 仍是旧值。
            // 先在独立节点完成 View 的绘制准备，不把目标暴露到真实窗口，随后才取投影和快照。
            var software: Bitmap? = null
            if (Build.VERSION.SDK_INT >= 29) {
                val preparation = RenderNode("speech-card-prepare")
                val canvas = preparation.beginRecording(view.width, view.height)
                try { view.draw(canvas) } finally { preparation.endRecording(); preparation.discardDisplayList() }
            } else software = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
            val style = ThingDetailTransitionShadow.Style.capture(view, view.rootView)
            val result: (Bitmap?) -> Unit = { pixels ->
                done(pixels?.let { Frame(it, rect, view.radius, style) })
            }
            if (Build.VERSION.SDK_INT >= 29) ParticleHardwareSnapshot.captureWithoutShadow(view, view, result)
            else result(software)
        } catch (_: Exception) { done(null) }
        finally { view.visibility = visible }
    }

    private inner class LandingLayer(private val start: Frame, private val end: Frame) : FrameLayout(activity) {
        val shadow = ThingDetailTransitionShadow(activity)
        val rect = RectF(start.rect)
        var progress = 0f
            private set
        private var radius = start.radius
        private val shape = Path()
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val colors = ArgbEvaluator()
        private val fill = BackgroundUtil.fillDrawable(this@SpeechNoteLanding.background)
        init { clipChildren = false; clipToPadding = false; addView(shadow, LayoutParams(1, 1)) }
        fun update(value: Float) {
            progress = value
            fun mix(a: Float, b: Float) = a + (b - a) * value
            rect.set(mix(start.rect.left, end.rect.left), mix(start.rect.top, end.rect.top),
                mix(start.rect.right, end.rect.right), mix(start.rect.bottom, end.rect.bottom))
            radius = mix(start.radius, end.radius)
            val a = start.shadow; val b = end.shadow
            val style = (a ?: b)?.copy(alpha = mix(a?.alpha ?: 0f, b?.alpha ?: 0f),
                ambient = colors.evaluate(value, a?.ambient ?: Color.BLACK, b?.ambient ?: Color.BLACK) as Int,
                spot = colors.evaluate(value, a?.spot ?: Color.BLACK, b?.spot ?: Color.BLACK) as Int)
            shadow.update(rect, radius, style, mix(a?.elevation ?: 0f, b?.elevation ?: 0f))
            invalidate()
        }
        override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) { update(progress) }
        override fun dispatchDraw(canvas: Canvas) {
            shape.reset(); shape.addRoundRect(rect, radius, radius, Path.Direction.CW)
            var save = canvas.save()
            canvas.clipOutPath(shape)
            super.dispatchDraw(canvas)
            canvas.restoreToCount(save)
            save = canvas.save(); canvas.clipPath(shape)
            fill.setBounds(rect.left.roundToInt(), rect.top.roundToInt(), rect.right.roundToInt(), rect.bottom.roundToInt())
            fill.draw(canvas)
            // 预览与列表字号、折行和截断不同：先退来源，再显终点，不叠画两份文字。
            val sourceAlpha = (1f - progress / .48f).coerceIn(0f, 1f)
            val targetAlpha = ((progress - .48f) / .52f).coerceIn(0f, 1f)
            drawFrame(canvas, start, sourceAlpha)
            drawFrame(canvas, end, targetAlpha)
            canvas.restoreToCount(save)
        }
        private fun drawFrame(canvas: Canvas, frame: Frame, alpha: Float) {
            if (alpha <= 0f) return
            val scale = rect.width() / frame.pixels.width
            val box = RectF(rect.left, rect.top, rect.right, rect.top + frame.pixels.height * scale)
            paint.alpha = (alpha * 255).roundToInt()
            canvas.drawBitmap(frame.pixels, null, box, paint)
        }
    }

    private fun mark(stage: String) {
        if (BuildConfig.DEBUG) diagnosticObserver?.invoke(this, stage, SystemClock.uptimeMillis() - began)
    }
    companion object {
        internal var diagnosticObserver: ((SpeechNoteLanding, String, Long) -> Unit)? = null
    }
}

/** 超高卡片对齐顶部；普通卡片仅滚动被裁掉的距离，两个方向采用相同规则。 */
internal object SpeechLandingGeometry {
    fun scrollDelta(top: Float, bottom: Float, viewportTop: Float, viewportBottom: Float): Float = when {
        bottom - top > viewportBottom - viewportTop || top < viewportTop -> top - viewportTop
        bottom > viewportBottom -> bottom - viewportBottom
        else -> 0f
    }
}
