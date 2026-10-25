package com.ywwynm.everythingdone.speechprototype

import android.app.Activity
import android.app.Instrumentation
import android.app.UiAutomation
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Bundle
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inspector.WindowInspector
import android.widget.TextView
import android.widget.ScrollView
import androidx.cardview.widget.CardView
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.Observer
import com.ywwynm.everythingdone.R
import com.ywwynm.everythingdone.activities.ThingsActivity
import com.ywwynm.everythingdone.speech.SpeechInput
import com.ywwynm.everythingdone.speech.SpeechPreferences
import com.ywwynm.everythingdone.views.recording.fablesol.WaveVisualizerFableSolHost
import org.json.JSONObject
import java.io.File

/** 用同一个 downTime 注入完整手势；失败时也取消收音，不创建或修改用户记事。设备需 API 29+。 */
class SpeechHomeUiProbe : Instrumentation() {
    private val report = JSONObject()
    private lateinit var output: File
    private lateinit var automation: UiAutomation
    private var downTime = 0L
    private var pressed = false
    private var x = 0f
    private var y = 0f
    private var fixtureObserver: Observer<SpeechInput.Snapshot>? = null
    private var compatibility = false
    private var checkComposition = false
    private var speechUi: Any? = null
    private fun previewCard(): CardView = speechUi!!.let {
        it.javaClass.getDeclaredField("card").apply { isAccessible = true }.get(it) as CardView
    }
    private fun previewScroll(): ScrollView = speechUi!!.let {
        it.javaClass.getDeclaredField("scroll").apply { isAccessible = true }.get(it) as ScrollView
    }

    override fun onCreate(arguments: Bundle?) {
        compatibility = arguments?.getString("compatibility") == "true"
        checkComposition = arguments?.getString("checkComposition") == "true"
        super.onCreate(arguments); start()
    }

    private fun <T> main(action: () -> T): T {
        var value: Result<T>? = null
        runOnMainSync { value = runCatching(action) }
        return value!!.getOrThrow()
    }

    private fun await(label: String, timeoutMs: Long = 5000, condition: () -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + timeoutMs
        while (SystemClock.uptimeMillis() < deadline) {
            if (main(condition)) return
            SystemClock.sleep(40)
        }
        error("等待超时：$label")
    }

    private fun views(view: View): Sequence<View> = sequence {
        yield(view)
        if (view is ViewGroup) for (index in 0 until view.childCount) yieldAll(views(view.getChildAt(index)))
    }

    private fun hint(resource: Int): TextView? = WindowInspector.getGlobalWindowViews()
        .asSequence().flatMap(::views).filterIsInstance<TextView>()
        .firstOrNull { it.isShown && it.text.toString() == targetContext.getString(resource) }

    private fun send(action: Int, nextY: Float = y) {
        y = nextY
        val properties = arrayOf(MotionEvent.PointerProperties().apply { id = 0; toolType = MotionEvent.TOOL_TYPE_FINGER })
        val coords = arrayOf(MotionEvent.PointerCoords().apply { x = this@SpeechHomeUiProbe.x; y = nextY; pressure = 1f; size = 1f })
        val event = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action, 1, properties, coords,
            0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0)
        try { check(automation.injectInputEvent(event, true)) } finally { event.recycle() }
    }

    private fun shot(name: String) {
        val bitmap = automation.takeScreenshot() ?: error("无法截屏")
        File(output, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }

    override fun onStart() {
        output = File(targetContext.getExternalFilesDir(null), "speech-home-ui-probe").apply { mkdirs() }
        automation = getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)
        var activity: ThingsActivity? = null
        try {
            main { WaveVisualizerFableSolHost.homeCompatibilityForDiagnostics = compatibility }
            check(SpeechPreferences.enabled(targetContext)) { "请先在语音设置启用功能" }
            activity = startActivitySync(Intent(targetContext, ThingsActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as ThingsActivity
            val page = activity
            await("首页识别器预加载", 45000) { SpeechInput.state.value?.ready == true }
            speechUi = main { page.javaClass.getDeclaredField("homeSpeech").apply { isAccessible = true }.get(page) }
            val fab = page.findViewById<View>(R.id.fab_create)
            val bounds = Rect()
            await("新建按钮可见") { fab.getGlobalVisibleRect(bounds) && bounds.height() > 0 && fab.alpha == 1f }
            val count = main { page.findViewById<TextView>(R.id.tv_header_subtitle).text.toString() }
            x = bounds.exactCenterX(); y = bounds.exactCenterY()
            val origin = y
            val cancelY = (y - 160f * targetContext.resources.displayMetrics.density).coerceAtLeast(1f)
            report.put("fab", bounds.toShortString())
            downTime = SystemClock.uptimeMillis(); pressed = true
            send(MotionEvent.ACTION_DOWN)
            await("长按开始收音") { SpeechInput.state.value?.phase == SpeechInput.Phase.LISTENING }
            await("听取提示显示") { hint(R.string.speech_listening) != null }
            await("水体首帧与入场结束", 10000) {
                val stage = speechUi!!.javaClass.getDeclaredField("waterStage").apply { isAccessible = true }.get(speechUi) as? View
                stage != null && stage.height > 0 && stage.translationY == 0f
            }
            SystemClock.sleep(600)
            val color = main { hint(R.string.speech_listening)!!.currentTextColor }
            main {
                val density = targetContext.resources.displayMetrics.density
                val instruction = hint(R.string.speech_listening)!!
                val card = previewCard()
                val water = WindowInspector.getGlobalWindowViews().asSequence().flatMap(::views).filterIsInstance<WaveVisualizerFableSolHost>().single()
                val content = page.findViewById<View>(android.R.id.content)
                val cardAt = IntArray(2); val contentAt = IntArray(2)
                card.getLocationOnScreen(cardAt); content.getLocationOnScreen(contentAt)
                report.put("layoutDp", JSONObject()
                    .put("contentWidth", content.width / density).put("contentHeight", content.height / density)
                    .put("waterContainerHeight", water.height / density)
                    .put("waterInternalWidth", water.width / density)
                    .put("waterDisplayedWidth", water.width * water.scaleX / density)
                    .put("cardTop", (cardAt[1] - contentAt[1]) / density)
                    .put("cardWidth", card.width / density).put("cardInitialHeight", card.height / density))
                check(card.width / density <= 561) { "卡片超出最大宽度" }
                if (compatibility) {
                    check(page.hasWindowFocus()) { "语音显示窗口抢走了 Activity 焦点" }
                    val previewParams = card.rootView.layoutParams as android.view.WindowManager.LayoutParams
                    check(previewParams.token == water.windowToken) { "预览没有附着于水体宿主窗口" }
                    report.put("activityKeptFocus", true).put("previewAttachedAboveWaterWindow", true)
                }
            }
            report.put("listeningVisible", true)
            shot("listening")
            if (checkComposition) {
                val water = main { WindowInspector.getGlobalWindowViews().asSequence().flatMap(::views).filterIsInstance<WaveVisualizerFableSolHost>().single() }
                report.put("composition", SpeechHomeCompositionProbe(this, automation, water, output, compatibility).run())
            }
            for (step in 1..8) { send(MotionEvent.ACTION_MOVE, origin + (cancelY - origin) * step / 8f); SystemClock.sleep(25) }
            await("上滑取消提示") { hint(R.string.speech_cancel_hint) != null }
            check(main { hint(R.string.speech_cancel_hint)!!.currentTextColor == color }) { "取消时提示变色" }
            report.put("cancelVisible", true).put("hintColorStable", true)
            shot("cancel")
            // 仅替换预览状态以检查长文本布局；真正识别会话仍在，结束必须走取消路径。
            var fixture = List(4) { "语音 preview" }.joinToString("\n")
            main {
                val state = SpeechInput.state as MutableLiveData<SpeechInput.Snapshot>
                // 固定这段 UI 样本，避免环境语音回调在测量前覆盖它；不改实际会话与保存结果。
                fixtureObserver = Observer<SpeechInput.Snapshot> { snapshot ->
                    if (snapshot.phase == SpeechInput.Phase.LISTENING &&
                        (snapshot.committed != fixture || snapshot.provisional.isNotEmpty())) {
                        state.value = snapshot.copy(committed = fixture, provisional = "")
                    }
                }.also(state::observeForever)
            }
            await("卡片样本完成布局") {
                val card = previewCard()
                !card.isLayoutRequested && views(card).filterIsInstance<TextView>().any { it.text.toString() == fixture }
            }
            main {
                val card = previewCard()
                val density = targetContext.resources.displayMetrics.density
                val at = IntArray(2); card.getLocationOnScreen(at)
                report.getJSONObject("layoutDp").put("cardGrowingTop", at[1] / density)
                    .put("cardGrowingHeight", card.height / density)
            }
            report.getJSONObject("layoutDp").let { layout ->
                val grew = layout.getDouble("cardGrowingHeight") > layout.getDouble("cardInitialHeight") + .5
                if (grew) check(layout.getDouble("cardGrowingTop") < layout.getDouble("cardTop"))
                report.put("growsUpward", grew)
            }
            shot("growing-text")
            main {
                fixture = "测试离线语音 preview，检查长文本自动跟随末尾。".repeat(60)
                val state = SpeechInput.state as MutableLiveData<SpeechInput.Snapshot>
                state.value = state.value!!.copy(committed = fixture, provisional = "")
            }
            await("长文本自动跟随末尾") {
                val instruction = hint(R.string.speech_cancel_hint) ?: return@await false
                val scroll = previewScroll()
                scroll.scrollY > 0 && scroll.scrollY + scroll.height >= scroll.getChildAt(0).height - 1
            }
            main {
                val card = previewCard()
                val density = targetContext.resources.displayMetrics.density
                val layout = report.getJSONObject("layoutDp")
                val at = IntArray(2); val contentAt = IntArray(2)
                card.getLocationOnScreen(at)
                page.findViewById<View>(android.R.id.content).getLocationOnScreen(contentAt)
                val top = (at[1] - contentAt[1]) / density
                val height = card.height / density
                val clearance = layout.getDouble("contentHeight") - layout.getDouble("waterContainerHeight") / 2 - top - height
                if (height > layout.getDouble("cardInitialHeight") + .5) {
                    check(top < layout.getDouble("cardTop")) { "长文卡片没有上移" }
                }
                layout.put("cardMaximumHeight", height).put("cardMaximumTop", top)
                    .put("clearanceAboveViewportCenter", clearance)
            }
            report.put("longTextFollowsTail", true)
            shot("long-text")
            if (!checkComposition) {
              val peakProbe = main {
                SpeechInput.visualizer = null
                val card = previewCard()
                val water = WindowInspector.getGlobalWindowViews().asSequence().flatMap(::views).filterIsInstance<WaveVisualizerFableSolHost>().single()
                val cardAt = IntArray(2); val waterAt = IntArray(2)
                card.getLocationOnScreen(cardAt); water.getLocationOnScreen(waterAt)
                val cardBounds = Rect(cardAt[0], cardAt[1], cardAt[0] + card.width, cardAt[1] + card.height)
                val waterBounds = Rect(waterAt[0], waterAt[1], waterAt[0] + (water.width * water.scaleX).toInt(), waterAt[1] + water.height)
                SpeechWavePeakProbe(water, cardBounds, waterBounds, targetContext.resources.displayMetrics.density, output)
            }
              report.put("wavePeaks", peakProbe.run { shot("wave-peak") })
            }
            // 用户以整体构图优先，允许高浪与卡片部分重叠；如实记录负间距，不改写成避让通过。
            main { fixtureObserver?.let(SpeechInput.state::removeObserver); fixtureObserver = null }
            send(MotionEvent.ACTION_MOVE, origin)
            await("下滑继续提示") { hint(R.string.speech_listening) != null }
            report.put("slideBackContinues", true)
            send(MotionEvent.ACTION_MOVE, cancelY)
            await("再次上滑取消") { hint(R.string.speech_cancel_hint) != null }
            val previousWaterWindow = if (compatibility) main {
                WindowInspector.getGlobalWindowViews().asSequence().flatMap(::views)
                    .filterIsInstance<WaveVisualizerFableSolHost>().single().rootView
            } else null
            send(MotionEvent.ACTION_UP); pressed = false
            await("取消结束", 10000) { SpeechInput.state.value?.phase == SpeechInput.Phase.IDLE }
            check(main { page.findViewById<TextView>(R.id.tv_header_subtitle).text.toString() == count })
            report.put("cancelKeptNoteCount", true)
            SystemClock.sleep(200); shot("idle")
            if (compatibility) {
                await("取消后移除语音窗口") { noCompatibilityWindows() }
                report.put("compatibilityWindowsRemovedAfterCancel", true)
                main { check(fab.getGlobalVisibleRect(bounds)) }
                x = bounds.exactCenterX(); y = bounds.exactCenterY()
                downTime = SystemClock.uptimeMillis(); pressed = true
                send(MotionEvent.ACTION_DOWN)
                await("重新创建窗口再次长按") { SpeechInput.state.value?.phase == SpeechInput.Phase.LISTENING }
                main {
                    val water = WindowInspector.getGlobalWindowViews().asSequence().flatMap(::views)
                        .filterIsInstance<WaveVisualizerFableSolHost>().single()
                    check(water.rootView !== previousWaterWindow && page.hasWindowFocus())
                    check((water.rootView.layoutParams as android.view.WindowManager.LayoutParams).dimAmount == .6f)
                }
                send(MotionEvent.ACTION_MOVE, cancelY)
                await("第二次上滑取消") { hint(R.string.speech_cancel_hint) != null }
                send(MotionEvent.ACTION_UP); pressed = false
                await("第二次取消结束") { SpeechInput.state.value?.phase == SpeechInput.Phase.IDLE }
                await("第二次取消移除窗口") { noCompatibilityWindows() }
                check(main { page.findViewById<TextView>(R.id.tv_header_subtitle).text.toString() == count })
                report.put("secondGestureRecreatedWindowAndCancelled", true)
            }
        } catch (failure: Throwable) {
            report.put("error", failure.stackTraceToString())
            runCatching { shot("failure") }
        } finally {
            main {
                fixtureObserver?.let(SpeechInput.state::removeObserver); fixtureObserver = null
                SpeechInput.finish(cancelled = true)
            }
            if (pressed) runCatching { send(MotionEvent.ACTION_CANCEL) }
            runCatching { await("清理收音", 10000) { SpeechInput.state.value?.phase == SpeechInput.Phase.IDLE } }
            activity?.let { page -> main { page.finish() } }
            if (compatibility) runCatching {
                await("独立窗口释放") { WindowInspector.getGlobalWindowViews().none {
                    (it.layoutParams as? android.view.WindowManager.LayoutParams)?.title == "HomeSpeechHdrWindow"
                } }
                report.put("compatibilityWindowReleased", true)
            }.onFailure { report.put("cleanupError", it.stackTraceToString()) }
            main { WaveVisualizerFableSolHost.homeCompatibilityForDiagnostics = false }
        }
        File(output, "report.json").writeText(report.toString(2))
        finish(if (report.has("error")) Activity.RESULT_CANCELED else Activity.RESULT_OK,
            Bundle().apply { putString("report", report.toString()) })
    }
    private fun noCompatibilityWindows() = WindowInspector.getGlobalWindowViews().none {
        (it.layoutParams as? android.view.WindowManager.LayoutParams)?.title in
            listOf("HomeSpeechHdrWindow", "FableSolMediaUnderlay")
    }
}
