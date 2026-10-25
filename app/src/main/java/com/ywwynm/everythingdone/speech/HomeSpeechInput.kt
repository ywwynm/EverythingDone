package com.ywwynm.everythingdone.speech

import android.animation.ValueAnimator
import android.content.Intent
import android.content.ComponentCallbacks2
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Handler
import android.os.Looper
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.*
import android.view.animation.DecelerateInterpolator
import android.widget.*
import androidx.activity.OnBackPressedCallback
import androidx.cardview.widget.CardView
import androidx.core.view.doOnPreDraw
import androidx.core.view.doOnAttach
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.ywwynm.everythingdone.App
import com.ywwynm.everythingdone.R
import com.ywwynm.everythingdone.activities.SpeechSettingsActivity
import com.ywwynm.everythingdone.activities.ThingsActivity
import com.ywwynm.everythingdone.model.ThingBackground
import com.ywwynm.everythingdone.utils.BackgroundUtil
import com.ywwynm.everythingdone.views.FloatingActionButton
import com.ywwynm.everythingdone.views.recording.fablesol.WaveVisualizerFableSolHost
import com.ywwynm.everythingdone.views.recording.fablesol.FableSolForegroundLayout

/** 只负责首页手势和呈现；输入及提交归应用所有，页面中断不会丢弃定稿。 */
class HomeSpeechInput(
    private val activity: ThingsActivity,
    private val fab: FloatingActionButton,
    private val canStart: () -> Boolean,
    private val folder: () -> Long?,
    private val changed: () -> Unit
) {
    private val main = Handler(Looper.getMainLooper())
    private val parent = activity.findViewById<FrameLayout>(android.R.id.content)
    private var overlay: FrameLayout? = null
    private var wave: WaveVisualizerFableSolHost? = null
    private var waterStage: View? = null
    private var presentationGeneration = 0L
    private var card: CardView? = null
    private var scroll: ScrollView? = null
    private var words: TextView? = null
    private var hint: TextView? = null
    private var previewWindow: PopupWindow? = null
    private var compatibilityWindow: HomeSpeechWindow? = null
    private var preparedCompatibilityWindow: HomeSpeechWindow? = null
    private var scrim: View? = null
    private var animator: ValueAnimator? = null
    private var entrance: SpeechWaterEntrance? = null
    private var exit: SpeechWaterEntrance? = null
    private var visible = false
    private var exiting = false
    private val tilt = HomeSpeechTilt(activity)
    private val refreshRate = HomeSpeechRefreshRate(activity)
    private var resumed = false
    private var disposed = false
    private var preparationAllowed = true
    private val prepareIdle = Runnable {
        if (resumed && !disposed && preparationAllowed && !holding && !exiting && landing == null &&
            SpeechInput.state.value?.phase == SpeechInput.Phase.IDLE &&
            SpeechPreferences.enabled(activity) && SpeechAssets.ready(activity) &&
            SpeechMicrophonePermission.granted(activity)) prepareVisuals()
    }
    private val memoryCallbacks = object : ComponentCallbacks2 {
        override fun onConfigurationChanged(configuration: Configuration) {}
        override fun onLowMemory() = trim()
        override fun onTrimMemory(level: Int) { if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) trim() }
        private fun trim() {
            preparationAllowed = false
            main.removeCallbacks(prepareIdle)
            if (SpeechInput.state.value?.phase == SpeechInput.Phase.IDLE && landing == null) releaseVisuals()
        }
    }
    private var holding = false
    private var cancelArmed = false
    private var originY = 0f
    private var shownBackground: ThingBackground? = null
    private var landing: SpeechNoteLanding? = null
    private val back = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            if (exiting) return
            holding = false
            landing?.let { it.finish("back"); return }
            cancelArmed = true
            SpeechInput.finish(cancelled = true)
            hide()
        }
    }
    init {
        activity.application.registerComponentCallbacks(memoryCallbacks)
        activity.onBackPressedDispatcher.addCallback(activity, back)
        fab.setOnLongClickListener {
            if (landing != null || exiting || !canStart()) return@setOnLongClickListener true
            if (!SpeechPreferences.enabled(activity) || !SpeechAssets.ready(activity)) {
                activity.startActivity(Intent(activity, SpeechSettingsActivity::class.java)); return@setOnLongClickListener true
            }
            if (!SpeechMicrophonePermission.granted(activity)) {
                SpeechMicrophonePermission.request(activity, granted = {
                    Toast.makeText(activity, R.string.speech_permission_ready, Toast.LENGTH_SHORT).show()
                })
                return@setOnLongClickListener true
            }
            App.ensureNewThingBackground()
            val background = App.newThingBackground ?: ThingBackground.pure(App.newThingColor)
            if (SpeechInput.start(background, folder())) {
                holding = true; cancelArmed = false
                activity.dismissSpeechSavedNotice()
                fab.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                show(background)
            } else SpeechInput.state.value?.error?.let { Toast.makeText(activity, it, Toast.LENGTH_LONG).show() }
            true
        }
        fab.setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> originY = event.rawY
                MotionEvent.ACTION_MOVE -> if (holding) {
                    cancelArmed = originY - event.rawY > dp(96)
                    hint?.setText(if (cancelArmed) R.string.speech_cancel_hint else R.string.speech_listening)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> if (holding) {
                    holding = false
                    val cancel = MotionEvent.obtain(event).apply { action = MotionEvent.ACTION_CANCEL }
                    view.onTouchEvent(cancel); cancel.recycle()
                    SpeechInput.finish(cancelled = cancelArmed, interrupted = event.actionMasked == MotionEvent.ACTION_CANCEL)
                    if (cancelArmed) hide()
                    return@setOnTouchListener true
                }
            }
            holding
        }
        SpeechInput.state.observe(activity) { snapshot ->
            back.isEnabled = snapshot.phase != SpeechInput.Phase.IDLE || landing != null || exiting
            if (snapshot.phase == SpeechInput.Phase.FINISHING && !cancelArmed) hint?.setText(R.string.speech_finalizing)
            if (snapshot.phase == SpeechInput.Phase.IDLE) {
                // 保存结果紧接 IDLE 同步发布，留到当前提交结束再决定是否收起预览。
                main.post {
                    if (landing == null && SpeechInput.state.value?.phase == SpeechInput.Phase.IDLE) {
                        hide()
                        if (!visible) finishHiding()
                    }
                }
                return@observe
            }
            val text = joinSpeechText(snapshot.committed, snapshot.provisional)
            words?.text = if (text.isEmpty()) activity.getString(R.string.speech_say_now) else SpannableString(text).apply {
                if (snapshot.provisional.isNotBlank()) {
                    val start = text.length - snapshot.provisional.trim().length
                    setSpan(ForegroundColorSpan((textColor() and 0x00ffffff) or 0x99000000.toInt()), start, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
            scroll?.post { scroll?.fullScroll(View.FOCUS_DOWN) }
        }
        SpeechInput.completion.observe(activity) { if (resumed && it != null) presentCompletion(it) }
    }
    fun onResume() {
        resumed = true
        preparationAllowed = true
        SpeechInput.refreshMicrophonePermission()
        parent.doOnPreDraw { parent.post {
            if (!resumed || disposed) return@post
            SpeechInput.preload()
            schedulePreparation()
            SpeechInput.completion.value?.let(::presentCompletion)
        } }
    }
    fun onPause() {
        resumed = false
        main.removeCallbacks(prepareIdle)
        if (SpeechInput.state.value?.phase == SpeechInput.Phase.LISTENING) SpeechInput.finish(cancelled = cancelArmed, interrupted = true)
        holding = false
        activity.dismissSpeechSavedNotice()
        releaseVisuals()
    }
    fun dispose() {
        disposed = true; onPause(); main.removeCallbacksAndMessages(null)
        activity.application.unregisterComponentCallbacks(memoryCallbacks)
    }
    private fun schedulePreparation() {
        main.removeCallbacks(prepareIdle)
        main.post(prepareIdle)
    }
    private fun prepareVisuals() {
        if (overlay != null || disposed || !resumed || activity.isFinishing || activity.isDestroyed) return
        App.ensureNewThingBackground()
        val root = FrameLayout(activity)
        var initialCardTop = dp(CARD_TOP_DP)
        var minimumCardTop = dp(24)
        var minimumCardHeight = dp(128)
        var cardBottomLimit = Int.MAX_VALUE
        val previewLayer = object : FrameLayout(activity) {
            override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
                super.onLayout(changed, left, top, right, bottom)
                val preview = getChildAt(0) ?: return
                // 增高时四分之一向上展开，保留卡片重心；不为极端浪峰把卡片推到屏幕顶部。
                val growth = (preview.height - minimumCardHeight).coerceAtLeast(0)
                val cardTop = maxOf(minimumCardTop, initialCardTop - growth / 4)
                preview.offsetTopAndBottom(cardTop - preview.top)
            }
        }
        val shade = View(activity).apply { setBackgroundColor(Color.argb(88, 0, 0, 0)); alpha = 0f }
        val needsCompatibilityWindow = WaveVisualizerFableSolHost.homeNeedsCompatibilityWindow()
        if (!needsCompatibilityWindow) root.addView(shade, FrameLayout.LayoutParams(-1, -1))
        scrim = shade.takeUnless { needsCompatibilityWindow }
        val water = WaveVisualizerFableSolHost.forHomeOverlay(activity).apply {
            setPresentationAlpha(0f); setFrozen(true); setContainerGravity(0f, 1f, 0f)
            translationY = this@HomeSpeechInput.parent.height.toFloat()
            setBottomCornerRadiusPx(0f)
            App.newThingBackground?.let(::setThingBackground)
        }
        // 卓易通把提示和海浪合成进同一输出缓冲，复用音频弹窗已验证的前景路径。
        val stage: View = if (needsCompatibilityWindow) FableSolForegroundLayout(activity).apply {
            automaticPixelDiagnostics = false
            addView(water, FrameLayout.LayoutParams(-1, -1))
            water.translationY = 0f
            translationY = this@HomeSpeechInput.parent.height.toFloat()
        } else water
        root.addView(stage, FrameLayout.LayoutParams(-1, parent.height.coerceAtLeast(1)))
        wave = water
        waterStage = stage
        val preview = CardView(activity).apply {
            radius = dp(16).toFloat(); cardElevation = dp(8).toFloat()
            visibility = View.INVISIBLE
        }
        var maxCardHeight = dp(320)
        val scroller = object : ScrollView(activity) {
            override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
                super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(maxCardHeight, MeasureSpec.AT_MOST))
            }
        }.apply {
            isVerticalScrollBarEnabled = false
            isFillViewport = true
            setOnTouchListener { _, _ -> true }
        }
        val body = TextView(activity).apply {
            textSize = 21f; setLineSpacing(dp(4).toFloat(), 1f)
            setPadding(dp(20), dp(20), dp(20), dp(20))
        }
        scroller.addView(body); preview.addView(scroller)
        previewLayer.addView(preview, FrameLayout.LayoutParams(-1, -2, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
            leftMargin = dp(24); rightMargin = dp(24)
        })
        val instruction = TextView(activity).apply {
            textSize = 15f; gravity = Gravity.CENTER; visibility = View.INVISIBLE
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        (if (needsCompatibilityWindow) stage as FableSolForegroundLayout else previewLayer)
            .addView(instruction, FrameLayout.LayoutParams(-1, dp(64), Gravity.BOTTOM))
        // 普通设备的提示和记事卡片放在不接收触摸／焦点的前景窗口。
        // 卓易通水体上的提示使用上面的同缓冲合成，记事卡片继续使用独立窗口。
        previewWindow = PopupWindow(previewLayer, parent.width, parent.height, false).apply {
            isTouchable = false
            isOutsideTouchable = false
            isClippingEnabled = false
            setIsLaidOutInScreen(true)
            setAttachedInDecor(false)
            inputMethodMode = PopupWindow.INPUT_METHOD_NOT_NEEDED
            animationStyle = 0
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        }
        fun updateLayout(height: Int) {
            if (height <= 0) return
            val insets = ViewCompat.getRootWindowInsets(activity.window.decorView)
                ?.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            minimumCardTop = (insets?.top ?: 0) + dp(24)
            val wideWindow = parent.width >= dp(600)
            // 保持较高基础水位与卡片构图；强输入的大浪允许从卡片后方经过。
            val compositionHeight = minOf(dp(WATER_COMPOSITION_DP), (height * .85f).toInt())
            // 全屏视口与构图分离。只平移水体内容，不移动／缩放视口，不裁掉倾斜后的顶部。
            val waterWidth = parent.width.coerceAtLeast(1)
            (stage.layoutParams as FrameLayout.LayoutParams).let {
                if (it.height != height || it.width != waterWidth) {
                    it.height = height; it.width = waterWidth; stage.layoutParams = it
                }
            }
            water.setContentVerticalOffsetDp((height - compositionHeight) * .5f / activity.resources.displayMetrics.density)
            val cardWidth = minOf(dp(CARD_MAX_WIDTH_DP), (parent.width - dp(48)).coerceAtLeast(1))
            val bottomInset = insets?.bottom ?: 0
            val hintBottom = bottomInset + dp(24)
            cardBottomLimit = maxOf(minimumCardTop + 1, height - compositionHeight / 2 - dp(84))
            minimumCardHeight = minOf(dp(128), cardBottomLimit - minimumCardTop)
            initialCardTop = minOf(dp(if (wideWindow) 108 else CARD_TOP_DP), (height * .20f).toInt())
                .coerceIn(minimumCardTop, cardBottomLimit - minimumCardHeight)
            // bottom(h) = max(顶部安全边界 + h, 初始顶部 + (3h + 默认高度) / 4)。
            maxCardHeight = minOf(dp(if (wideWindow) 180 else 320), cardBottomLimit - minimumCardTop,
                (4 * (cardBottomLimit - initialCardTop) - minimumCardHeight) / 3).coerceAtLeast(1)
            (preview.layoutParams as FrameLayout.LayoutParams).let {
                if (it.topMargin != initialCardTop || it.width != cardWidth) {
                    it.topMargin = initialCardTop; it.width = cardWidth; preview.layoutParams = it
                }
            }
            (instruction.layoutParams as FrameLayout.LayoutParams).let {
                if (it.bottomMargin != hintBottom) { it.bottomMargin = hintBottom; instruction.layoutParams = it }
            }
            body.minimumHeight = minimumCardHeight
            scroller.minimumHeight = minimumCardHeight
            scroller.requestLayout()
            scroller.post { scroller.fullScroll(View.FOCUS_DOWN) }
            if (previewWindow?.isShowing == true) positionPreviewWindow()
        }
        updateLayout(parent.height)
        root.addOnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
            if (bottom - top != oldBottom - oldTop || right - left != oldRight - oldLeft) updateLayout(bottom - top)
        }
        card = preview; scroll = scroller; words = body; hint = instruction; overlay = root
        // 兼容路径只准备未挂到任何窗口的缓冲；长按发生后才创建 Dialog 和媒体子窗口。
        if (needsCompatibilityWindow) {
            preparedCompatibilityWindow = HomeSpeechWindow(activity, parent, root)
            water.prepareHomeBuffers(stage.layoutParams.width, stage.layoutParams.height)
        }
        else parent.addView(root, FrameLayout.LayoutParams(-1, -1))
    }
    private fun show(background: ThingBackground) {
        prepareVisuals()
        if (WaveVisualizerFableSolHost.homeNeedsCompatibilityWindow() && compatibilityWindow == null) {
            compatibilityWindow = preparedCompatibilityWindow
            preparedCompatibilityWindow = null
            compatibilityWindow?.show()
        }
        val water = wave ?: return
        val stage = waterStage ?: return
        val generation = ++presentationGeneration
        exit?.cancel(); exit = null
        exiting = false; visible = true
        entrance?.cancel(); entrance = null
        animator?.cancel(); animator = null
        shownBackground = background
        refreshRate.start(compatibilityWindow?.refreshWindow)
        activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        overlay?.isClickable = true
        scrim?.alpha = 1f
        compatibilityWindow?.setProgress(1f)
        words?.let { BackgroundUtil.applyBackground(it, background); it.setTextColor(textColor()) }
        card?.setCardBackgroundColor(background.color)
        card?.visibility = View.VISIBLE
        card?.alpha = 0f
        card?.translationY = dp(24).toFloat()
        positionPreviewWindow()
        card?.animate()?.alpha(1f)?.translationY(0f)?.setInterpolator(DecelerateInterpolator())?.setDuration(180)?.start()
        hint?.setText(R.string.speech_listening); hint?.setTextColor(textColor()); hint?.alpha = 1f; hint?.visibility = View.VISIBLE
        // 初始化和首帧均留在屏幕下方，真实缓冲就绪后再计入 180 ms 入场时间。
        stage.translationY = stage.layoutParams.height.toFloat()
        water.clearPendingAudio(); water.setThingBackground(background)
        water.setPresentationAlpha(0f); water.setFrozen(true); water.setRecordingHdrActive(true)
        tilt.start(water)
        SpeechInput.visualizer = null
        stage.doOnPreDraw {
            if (generation != presentationGeneration || stage !== waterStage || !resumed || disposed) return@doOnPreDraw
            stage.translationY = stage.height.toFloat()
            water.setPresentationAlpha(1f)
            water.onNextBufferReady {
                if (generation == presentationGeneration && stage === waterStage && resumed && !disposed) {
                    val height = stage.height.toFloat()
                    tilt.onEntranceStarted()
                    entrance = SpeechWaterEntrance(stage, { progress ->
                        stage.translationY = height * (1f - progress)
                    }, {
                        entrance = null
                        water.setFrozen(false)
                        if (SpeechInput.state.value?.phase == SpeechInput.Phase.LISTENING)
                            SpeechInput.visualizer = water
                    }).also { it.start() }
                }
            }
        }
    }
    private fun hide() {
        if (!resumed || !visible || exiting || overlay == null) return
        val stage = waterStage ?: return
        val preview = card ?: return
        val generation = ++presentationGeneration
        entrance?.cancel(); entrance = null
        animator?.cancel(); animator = null
        preview.animate().cancel()
        SpeechInput.visualizer = null
        tilt.stop(restoreOrientation = false)
        wave?.apply { setFrozen(true); clearPendingAudio() }
        exiting = true
        back.isEnabled = true
        val fromWater = stage.translationY
        val fromCardY = preview.translationY
        val fromCardAlpha = preview.alpha
        val fromHintAlpha = hint?.alpha ?: 1f
        // 首缓冲之前取消也只退回已经出现的卡片，不让迟到的缓冲启动水体入场。
        // 新建的兼容 Dialog 可能尚未附着；以已附着的首页计时，不能让提前取消停在半途。
        exit = SpeechWaterEntrance(parent, { progress ->
            stage.translationY = fromWater + (stage.height - fromWater).coerceAtLeast(0f) * progress
            preview.translationY = fromCardY + (dp(24) - fromCardY) * progress
            preview.alpha = fromCardAlpha * (1f - progress)
            hint?.alpha = fromHintAlpha * (1f - progress)
            scrim?.alpha = 1f - progress
            compatibilityWindow?.setProgress(1f - progress)
        }, {
            if (generation == presentationGeneration) { hideImmediately(); finishHiding() }
        }, reversing = true).also { it.start() }
    }
    private fun finishHiding() {
        if (!preparationAllowed || !SpeechPreferences.enabled(activity)) releaseVisuals()
        if (resumed && !disposed) schedulePreparation()
    }
    private fun hideImmediately() {
        presentationGeneration++
        exit?.cancel(); exit = null
        exiting = false; visible = false
        tilt.stop()
        back.isEnabled = SpeechInput.state.value?.phase != SpeechInput.Phase.IDLE || landing != null
        entrance?.cancel(); entrance = null
        animator?.cancel(); animator = null
        SpeechInput.visualizer = null
        waterStage?.let { it.translationY = it.height.toFloat() }
        wave?.apply { setPresentationAlpha(0f); setFrozen(true); clearPendingAudio(); setRecordingHdrActive(false) }
        card?.animate()?.cancel(); card?.visibility = View.INVISIBLE
        hint?.visibility = View.INVISIBLE
        previewWindow?.dismiss()
        refreshRate.close()
        scrim?.alpha = 0f
        compatibilityWindow?.setProgress(0f)
        overlay?.isClickable = false
        activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // 清空像素／dim 并不会移除系统窗口。结束后真正关闭宿主及媒体子窗口，恢复首页触摸。
        if (compatibilityWindow != null) releaseVisuals()
        // 普通设备保留预热资源，但独立会话不能继承上一轮声音、事件浪及光效历史。
        // 退场完成、完全移出屏幕后再准备静音画面，避免破坏逆动画或增加下次长按等待。
        else if (resumed && !disposed) wave?.apply {
            setContainerGravity(0f, 1f, 0f)
            resetHomeSession()
        }
    }
    private fun releaseVisuals() {
        presentationGeneration++
        exit?.cancel(); exit = null
        exiting = false; visible = false
        tilt.stop()
        entrance?.cancel(); entrance = null
        landing?.finish("paused")
        animator?.cancel(); animator = null
        SpeechInput.visualizer = null
        wave?.setFrozen(true)
        previewWindow?.dismiss(); previewWindow = null
        refreshRate.close()
        if (compatibilityWindow != null) {
            compatibilityWindow?.close(); compatibilityWindow = null
        } else overlay?.let(parent::removeView)
        preparedCompatibilityWindow?.close(); preparedCompatibilityWindow = null
        wave?.releaseHomePreparation()
        overlay = null; wave = null; waterStage = null; words = null; card = null; scroll = null; hint = null; scrim = null
        back.isEnabled = SpeechInput.state.value?.phase != SpeechInput.Phase.IDLE || landing != null
        activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
    private fun positionPreviewWindow() {
        val popup = previewWindow ?: return
        val anchor = compatibilityWindow?.previewAnchor ?: parent
        if (anchor.windowToken == null) {
            // 按需创建 Dialog 时 show() 可能早于首次附着；否则 Popup 会错误地落到 Activity 下。
            anchor.doOnPreDraw {
                if (previewWindow === popup && compatibilityWindow?.previewAnchor === anchor &&
                    card?.visibility == View.VISIBLE) positionPreviewWindow()
            }
            return
        }
        val location = IntArray(2)
        parent.getLocationOnScreen(location)
        if (popup.isShowing) popup.update(location[0], location[1], parent.width, parent.height)
        else {
            popup.width = parent.width; popup.height = parent.height
            popup.showAtLocation(anchor,
                Gravity.TOP or Gravity.START, location[0], location[1])
        }
        // 部分系统 showAtLocation 返回时 Popup 尚未附着；此时 rootView 仍是内容本身。
        // 必须在附着后取得真正的窗口根，否则最上层卡片窗口仍投默认的低刷新率。
        popup.contentView.doOnAttach {
            if (previewWindow === popup && popup.isShowing) refreshRate.includePopup(it.rootView)
        }
    }
    private fun presentCompletion(completion: SpeechInput.Completion) {
        SpeechInput.acknowledgeCompletion()
        val thing = completion.thing
        if (thing == null) {
            completion.error?.let { Toast.makeText(activity, it, Toast.LENGTH_LONG).show() }; return
        }
        val preview = card
        if (!completion.interrupted && resumed && preview?.isShown == true && previewWindow?.isShowing == true) {
            words?.text = thing.content
            scroll?.post { scroll?.fullScroll(View.FOCUS_DOWN) }
            landing = activity.prepareSpeechNoteLanding(preview, thing, ::withdrawWater) {
                landing = null
                back.isEnabled = SpeechInput.state.value?.phase != SpeechInput.Phase.IDLE
                hideImmediately(); finishHiding()
                if (resumed && !disposed) showSavedNotice(completion)
            }
            back.isEnabled = true
            landing?.start()
        } else {
            changed()
            showSavedNotice(completion)
        }
    }
    private fun withdrawWater() {
        presentationGeneration++
        entrance?.cancel(); entrance = null
        SpeechInput.visualizer = null
        tilt.stop(restoreOrientation = false)
        hint?.visibility = View.INVISIBLE
        animator?.cancel()
        val from = waterStage?.translationY ?: 0f
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 240; interpolator = DecelerateInterpolator()
            addUpdateListener {
                val progress = it.animatedValue as Float
                waterStage?.let { water -> water.translationY = from + (water.height - from) * progress }
                scrim?.alpha = 1f - progress
                compatibilityWindow?.setProgress(1f - progress)
            }
            start()
        }
    }
    private fun showSavedNotice(completion: SpeechInput.Completion) {
        activity.showSpeechSavedNotice(completion)
    }
    private fun textColor() = shownBackground?.let { BackgroundUtil.onColor(it, BackgroundUtil.ON_ALPHA_PRIMARY) } ?: Color.WHITE
    private fun dp(value: Int) = (value * activity.resources.displayMetrics.density).toInt()

    private companion object {
        const val WATER_COMPOSITION_DP = 600
        const val CARD_TOP_DP = 144
        const val CARD_MAX_WIDTH_DP = 560
    }
}
