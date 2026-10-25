package com.ywwynm.everythingdone.speechprototype

import android.animation.ValueAnimator
import android.app.Instrumentation
import android.app.Activity
import android.app.UiAutomation
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.ScrollView
import android.widget.TextView
import androidx.cardview.widget.CardView
import androidx.lifecycle.MutableLiveData
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.StaggeredGridLayoutManager
import com.ywwynm.everythingdone.App
import com.ywwynm.everythingdone.Def
import com.ywwynm.everythingdone.R
import com.ywwynm.everythingdone.activities.ThingsActivity
import com.ywwynm.everythingdone.database.DBHelper
import com.ywwynm.everythingdone.database.ThingFolderDAO
import com.ywwynm.everythingdone.interaction.UiInteractions
import com.ywwynm.everythingdone.interaction.UiTransitionState
import com.ywwynm.everythingdone.managers.ThingManager
import com.ywwynm.everythingdone.model.*
import com.ywwynm.everythingdone.speech.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/** 仅使用独立文件夹和模拟正文；走正式创建、Completion、刷新、转场和撤销，原记录只读。 */
class SpeechNoteLandingProbe : Instrumentation() {
    private lateinit var home: ThingsActivity
    @Volatile private var resumedHome: ThingsActivity? = null
    private lateinit var list: RecyclerView
    private lateinit var manager: ThingManager
    private lateinit var ui: HomeSpeechInput
    private lateinit var automation: UiAutomation
    private lateinit var output: File
    private val created = linkedMapOf<Long, Long>()
    private val folders = mutableListOf<Long>()
    private val fixtureTime = System.currentTimeMillis()
    private val results = JSONArray()
    private val report = JSONObject()
    private var projection: ThingListProjection? = null
    private var layoutState: android.os.Parcelable? = null
    private var span = 2
    private var background = ThingBackground.pure(Color.rgb(47, 107, 102))
    private var undoSuite = false
    private var touchSuite = false
    private var handoffSuite = false
    private var insertionSuite = false
    private var diagnostics = false
    private val particleEvents = java.util.Collections.synchronizedList(mutableListOf<JSONObject>())
    private var compatibility = false

    override fun onCreate(arguments: Bundle?) {
        touchSuite = arguments?.getString("suite") == "touch"
        handoffSuite = arguments?.getString("suite") == "handoff"
        insertionSuite = arguments?.getString("suite") == "insertion"
        diagnostics = arguments?.getString("diagnostics") == "true"
        undoSuite = touchSuite || arguments?.getString("suite") == "undo"
        compatibility = arguments?.getString("compatibility") == "true"
        super.onCreate(arguments); start()
    }
    override fun callActivityOnResume(activity: Activity) {
        super.callActivityOnResume(activity)
        if (activity is ThingsActivity) resumedHome = activity
    }
    private fun <T> main(action: () -> T): T {
        var value: Result<T>? = null
        runOnMainSync { value = runCatching(action) }
        return value!!.getOrThrow()
    }
    private fun await(label: String, timeout: Long = 6000, test: () -> Boolean) {
        val until = SystemClock.uptimeMillis() + timeout
        while (SystemClock.uptimeMillis() < until) {
            if (main(test)) return
            SystemClock.sleep(25)
        }
        error("等待超时：$label")
    }
    @Suppress("UNCHECKED_CAST") private fun <T> field(owner: Any, name: String): T =
        owner.javaClass.getDeclaredField(name).apply { isAccessible = true }.get(owner) as T
    private fun method(owner: Any, name: String) = owner.javaClass.getDeclaredMethod(name).apply { isAccessible = true }.invoke(owner)

    override fun onStart() {
        output = File(targetContext.getExternalFilesDir(null), "speech-note-landing-probe").apply { mkdirs() }
        automation = getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)
        val app = targetContext.applicationContext as App
        val counts = targetContext.getSharedPreferences(Def.Meta.THINGS_COUNTS_NAME, Context.MODE_PRIVATE)
        val originalCounts = counts.all.mapValues { it.value as Int }
        val animationPreferences = com.ywwynm.everythingdone.utils.ThingAnimationPreferences.preferences(targetContext)
        val animationKey = com.ywwynm.everythingdone.utils.ThingAnimationPreferences.SWIPE_KEY
        val originalAnimation = animationPreferences.all[animationKey] as? Int
        val before = fingerprint()
        File(output, "baseline.json").writeText(JSONObject().put("hashes", JSONObject(before)).put("counts", JSONObject(originalCounts)).toString(2))
        try {
            main { com.ywwynm.everythingdone.views.recording.fablesol.WaveVisualizerFableSolHost.homeCompatibilityForDiagnostics = compatibility }
            home = startActivitySync(Intent(targetContext, ThingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as ThingsActivity
            await("首页布局") {
                resumedHome?.let { home = it }
                report.put("startup", JSONObject().put("focus", home.hasWindowFocus()).put("destroyed", home.isDestroyed)
                    .put("lifecycle", home.lifecycle.currentState.toString()).put("decorShown", home.window.decorView.isShown)
                    .put("adapter", home.findViewById<RecyclerView>(R.id.rv_things).adapter != null)
                    .put("views", android.view.inspector.WindowInspector.getGlobalWindowViews().size))
                home.hasWindowFocus() && home.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED) &&
                    home.window.decorView.isShown && home.findViewById<RecyclerView>(R.id.rv_things).let { it.isAttachedToWindow && it.adapter != null }
            }
            main {
                manager = ThingManager.getInstance(home)!!
                projection = manager.getProjection()
                list = home.findViewById(R.id.rv_things)
                span = (list.layoutManager as StaggeredGridLayoutManager).spanCount
                layoutState = list.layoutManager?.onSaveInstanceState()
                ui = field(home, "homeSpeech")
                report.put("initialDialogs", JSONArray(home.supportFragmentManager.fragments.map { "${it.javaClass.simpleName}:${it.tag}:${it.isVisible}" }))
                val inputSession = field<Map<Activity, Any>>(UiInteractions, "sessions")[home]!!
                val inputState = field<UiTransitionState>(inputSession, "state")
                report.put("initialInputLayers", field<List<Any>>(inputState, "layers").toString())
                    .put("initialDeparture", field<Any?>(inputState, "departure") != null)
                check(inputReady()) { "开始测试前已有弹层或导航占用输入：${report.optString("initialInputLayers")}" }
                if (diagnostics) com.ywwynm.everythingdone.views.particledismiss.ParticlePresentationDiagnostics.bind(home,
                    object : com.ywwynm.everythingdone.views.particledismiss.ParticlePresentationDiagnostics.Run {
                        override val options = com.ywwynm.everythingdone.views.particledismiss.ParticlePresentationPolicy.debugOptions(false)
                        override fun event(name: String, values: Map<String, Any?>) {
                            val event = JSONObject(values).put("event", name).put("time", SystemClock.uptimeMillis())
                            particleEvents += event
                        }
                        override fun claimImage(name: String) = false
                        override fun image(name: String, producer: () -> Bitmap?) = Unit
                    })
            }
            val empty = folder("语音落位验证·空列表")
            val dense = folder("语音落位验证·置顶与滚动")
            repeat(120) { fixture(dense, it, it < 48) }
            // SQL 夹具推进数据库头部后，同步仅在内存中的发号位置，再测试正式创建链路。
            main { manager.javaClass.getDeclaredField("mHeaderId").apply { isAccessible = true }
                .setLong(manager, com.ywwynm.everythingdone.database.ThingDAO.getInstance(home)!!.getHeaderId()) }
            val short = "明天 review 一下 EverythingDone 的 PR，确认动画和阴影。"
            val long = List(24) { "第 ${it + 1} 段语音内容，检查中英混说、自动跟随末尾、卡片缩放和目标布局。" }.joinToString("")
            if (insertionSuite) {
                val moving = folder("语音落位验证·旧卡片腾位")
                repeat(12) { fixture(moving, it, false) }
                val pinned = folder("语音落位验证·两条置顶腾位")
                repeat(14) { fixture(pinned, it, it < 2) }
                main { manager.javaClass.getDeclaredField("mHeaderId").apply { isAccessible = true }
                    .setLong(manager, com.ywwynm.everythingdone.database.ThingDAO.getInstance(home)!!.getHeaderId()) }
                runCase("insertion-two-columns", moving, short, 2, false)
                runCase("insertion-one-column", moving, short, 1, false)
                runCase("insertion-after-pinned", pinned, short, 2, false)
                check((0 until results.length()).all { results.getJSONObject(it).optBoolean("existingCardsAnimated") }) {
                    "已有卡片直接换位，未观察到连续移动，详见 insertionFrames"
                }
                check((0 until results.length()).all { results.getJSONObject(it).optInt("concurrentMovementFrames") >= 2 }) {
                    "旧卡片移动没有与新卡片飞入同时进行，详见 insertionFrames"
                }
            } else if (handoffSuite) {
                runCase("handoff-short", empty, short, 2, false)
                runCase("handoff-pinned-long", dense, long, 2, true)
                runCase("handoff-gradient", dense, short, 1, true, gradient = true)
                runCase("handoff-back", dense, short, 2, false, interrupt = "back")
                runCase("handoff-pause", dense, short, 2, false, interrupt = "pause")
                runCase("handoff-window-change", dense, short, 2, false, interrupt = "window")
                check((0 until results.length()).all { results.getJSONObject(it).optBoolean("coveredWhileNativePending") }) {
                    "原生窗口尚未提交时卡片出现空帧，详见交接截图"
                }
            } else if (touchSuite) {
                for (style in listOf(0, 1)) {
                    animationPreferences.edit().putInt(animationKey, style).commit()
                    runCase("undo-style-$style", dense, short, 2, true)
                    check(results.getJSONObject(results.length() - 1).optBoolean("undoUiPassed")) {
                        "真实触摸后的撤销动画未完成，详见 cases"
                    }
                    val windows = main { android.view.inspector.WindowInspector.getGlobalWindowViews().map {
                        val params = it.layoutParams as android.view.WindowManager.LayoutParams
                        JSONObject().put("title", params.title).put("shown", it.isShown).put("flags", params.flags)
                    } }
                    report.put("windowsAfterCreation", JSONArray(windows))
                    check(windows.none { it.getString("title") in listOf("HomeSpeechHdrWindow", "FableSolMediaUnderlay") }) {
                        "创建结束后仍附着语音透明窗口"
                    }
                    val toolbar = main { field<androidx.appcompat.widget.Toolbar>(home, "mActionbar") }
                    val navigation = main { (0 until toolbar.childCount).map(toolbar::getChildAt)
                        .filterIsInstance<android.widget.ImageButton>().single() }
                    val drawer = home.findViewById<androidx.drawerlayout.widget.DrawerLayout>(R.id.drawer_layout)
                    tap(navigation)
                    await("真实点击打开首页导航") { drawer.isDrawerOpen(androidx.core.view.GravityCompat.START) }
                    sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
                    await("导航退出恢复") { !drawer.isDrawerVisible(androidx.core.view.GravityCompat.START) }
                    results.getJSONObject(results.length() - 1).put("systemTouchOpenedNavigation", true)
                }
            } else if (undoSuite) {
                for (style in listOf(0, 1)) {
                    animationPreferences.edit().putInt(animationKey, style).commit()
                    runCase("undo-style-$style", dense, short, 2, true)
                }
                runCase("undo-particle-empty", empty, short, 1, false)
                runCase("undo-particle-back", dense, long, 2, true, fullSpan = true, gradient = true)
                replacementNoticeCase(empty, short)
                changedNoteCase(empty, short)
                check((0 until results.length()).all { results.getJSONObject(it).optBoolean("undoUiPassed") }) {
                    "实际撤销提示／退场行为未通过，详见 cases"
                }
            } else {
            runCase("empty-two-columns", empty, short, 2, false, visual = true)
            runCase("pinned-from-top", dense, short, 2, false)
            runCase("pinned-from-bottom-long", dense, long, 2, true, visual = true)
            runCase("pinned-one-column", dense, short, 1, false)
            runCase("full-span-from-bottom", dense, long, 2, true, fullSpan = true, gradient = true)
            runCase("root-with-folders", null, short, 2, true)
            runCase("back-during-flight", dense, short, 2, true, interrupt = "back")
            runCase("pause-during-flight", dense, short, 2, false, interrupt = "pause")
            runCase("window-change-during-flight", dense, short, 2, false, interrupt = "window")
            queuedMoveBackCase(short)
            preparationAndEmptyCases(empty, short)
            interruptedCase(empty, short)
            }
            report.put("passed", true)
        } catch (failure: Throwable) { report.put("error", failure.stackTraceToString()) }
        finally {
            runCatching {
                main {
                    SpeechNoteLanding.diagnosticObserver = null
                    if (::home.isInitialized) field<com.ywwynm.everythingdone.views.particledismiss.ThingListRemovalAnimator?>(home, "mListRemovalAnimator")?.finish()
                    if (::ui.isInitialized) {
                        field<SpeechNoteLanding?>(ui, "landing")?.finish("probe-cleanup")
                        ui.onPause()
                    }
                    (SpeechInput.state as MutableLiveData).value = SpeechInput.Snapshot()
                    (SpeechInput.completion as MutableLiveData).value = null
                    if (diagnostics && ::home.isInitialized)
                        com.ywwynm.everythingdone.views.particledismiss.ParticlePresentationDiagnostics.unbind(home)
                }
                val db = DBHelper(targetContext).writableDatabase
                created.forEach { (id, time) -> db.delete("things", "id=? AND create_time=?", arrayOf(id.toString(), time.toString())) }
                folders.forEach { db.delete("thing_folders", "id=? AND create_time=?", arrayOf(it.toString(), fixtureTime.toString())) }
                if (::manager.isInitialized) main {
                    manager.navigateToFolderPathIndex(-1, false)
                    projection?.let {
                        it.currentFolderId?.let { id -> manager.openFolderPath(id, false, false) }
                        manager.setTypeFilterMask(it.typeFilterMask, false)
                        app.setStatus(it.status, true)
                    }
                    (list.layoutManager as StaggeredGridLayoutManager).spanCount = span
                    manager.loadThings()
                    method(home, "refreshAfterSpeechNote")
                    // refreshAfterSpeechNote 专用的状态重置不作为测试结束后的用户状态。
                    projection?.let {
                        manager.setTypeFilterMask(it.typeFilterMask, false); app.setStatus(it.status, true)
                    }
                    manager.loadThings(); list.adapter?.notifyDataSetChanged()
                    list.layoutManager?.onRestoreInstanceState(layoutState)
                    com.ywwynm.everythingdone.views.recording.fablesol.WaveVisualizerFableSolHost.homeCompatibilityForDiagnostics = false
                    ui.onResume()
                }
                val after = fingerprint()
                report.put("changedOriginalKeys", JSONArray(before.keys.filter { after[it] != before[it] }))
                    .put("unexpectedKeys", JSONArray(after.keys - before.keys))
                report.put("originalDatabaseUnchanged", before == after).put("originalRowCount", before.size)
                check(before == after) { "原始业务记录发生变化" }
                counts.edit().clear().apply { originalCounts.forEach { (key, value) -> putInt(key, value) } }.commit()
                animationPreferences.edit().apply {
                    if (originalAnimation == null) remove(animationKey) else putInt(animationKey, originalAnimation)
                }.commit()
                report.put("originalCountCacheUnchanged", counts.all == originalCounts)
            }.onFailure { report.put("cleanupError", it.stackTraceToString()) }
            report.put("cases", results)
            if (diagnostics) report.put("particleEvents", JSONArray(synchronized(particleEvents) { particleEvents.toList() }))
            File(output, "report.json").writeText(report.toString(2))
            finish(if (report.has("error") || report.has("cleanupError")) -1 else 0, Bundle().apply { putString("report", report.toString()) })
        }
    }

    private fun runCase(name: String, folder: Long?, text: String, columns: Int, bottom: Boolean,
                        visual: Boolean = false, fullSpan: Boolean = false, interrupt: String? = null, gradient: Boolean = false) {
        background = if (gradient) ThingBackground.gradient(Color.rgb(47, 107, 102), Color.rgb(105, 60, 100),
            ThingBackground.Orientation.LT_RB) else ThingBackground.pure(Color.rgb(47, 107, 102))
        enter(folder, columns, bottom)
        showPreview(text)
        val sample = JSONObject().put("name", name).put("columns", columns).put("startAtBottom", bottom)
        results.put(sample)
        val insertionFrames = JSONArray()
        val beforePositions = main {
            (0 until list.childCount).map(list::getChildAt).mapNotNull { view ->
                val id = view.getTag(R.id.tag_thing_card_bound_stable_id) as? Long ?: return@mapNotNull null
                if (id == manager.getHeaderId()) return@mapNotNull null
                id to (view.left to view.top)
            }.toMap()
        }
        var animatedFrames = 0
        var maxMovement = 0f
        var lowestMovingAlpha = 1f
        var concurrentMovementFrames = 0
        var landing: SpeechNoteLanding? = null
        val previousTranslations = mutableMapOf<Long, Pair<Float, Float>>()
        val motionObserver = android.view.ViewTreeObserver.OnPreDrawListener {
            var moving = 0
            var changed = false
            val flightProgress = landing?.progress ?: 0f
            for (index in 0 until list.childCount) {
                val view = list.getChildAt(index)
                val id = view.getTag(R.id.tag_thing_card_bound_stable_id) as? Long ?: continue
                if (id !in beforePositions) continue
                val previous = previousTranslations.put(id, view.translationX to view.translationY)
                val distance = kotlin.math.abs(view.translationX) + kotlin.math.abs(view.translationY)
                if (distance > 1f) {
                    moving++; maxMovement = maxOf(maxMovement, distance)
                    if (previous != null && (kotlin.math.abs(previous.first - view.translationX) > .1f ||
                            kotlin.math.abs(previous.second - view.translationY) > .1f)) changed = true
                    lowestMovingAlpha = minOf(lowestMovingAlpha, view.alpha)
                    insertionFrames.put(JSONObject().put("id", id).put("x", view.x).put("y", view.y)
                        .put("translationX", view.translationX).put("translationY", view.translationY)
                        .put("alpha", view.alpha).put("time", SystemClock.uptimeMillis()).put("flightProgress", flightProgress))
                }
            }
            if (moving > 0) animatedFrames++
            if (changed && flightProgress > 0f && flightProgress < 1f) concurrentMovementFrames++
            true
        }
        if (insertionSuite) main { list.viewTreeObserver.addOnPreDrawListener(motionObserver) }
        val frames = JSONArray()
        main {
            SpeechNoteLanding.diagnosticObserver = { current, stage, elapsed ->
                landing = current
                if (stage == "source-ready" || stage == "target-ready") sample.put(stage, elapsed)
                if (stage == "flying") sample.put("preparationMs", elapsed)
                    .put("itemAnimationRunningAtFlight", list.itemAnimator?.isRunning == true)
                if (stage.startsWith("handoff-")) sample.put(stage, elapsed)
                if (stage == "frame") frames.put(JSONObject().put("elapsedMs", elapsed).put("progress", current.progress)
                    .put("bounds", current.currentBounds.toString()).put("elevation", current.currentElevation))
                if (stage == "finished") sample.put("finishReason", current.finishReason).put("totalMs", elapsed)
                    .put("preparationState", current.preparationState).put("finishCallbacks", sample.optInt("finishCallbacks") + 1)
            }
        }
        val note = create(text, folder, fullSpan)
        main { complete(note, false) }
        await("$name 飞行或结束") { landing?.let { it.progress > 0f || !it.isRunning } == true }
        check(main { landing!!.isRunning }) { "$name 未开始飞行：${landing!!.finishReason}" }
        val active = landing!!
        if (handoffSuite) verifyWindowHandoff(active, sample, interrupt)
        else if (visual || interrupt != null) {
            val animator = main { field<ValueAnimator>(active, "animator").also { it.pause() } }
            if (visual) {
                for (time in listOf(0L, 100L, 220L, 379L)) {
                    main { animator.currentPlayTime = time }
                    SystemClock.sleep(90)
                    shot("$name-$time")
                    main {
                        check(field<CardView>(ui, "card").visibility == View.INVISIBLE)
                        val position = manager.getListPositionForThingId(note.id)
                        check(list.findViewHolderForAdapterPosition(position)!!.itemView.visibility == View.INVISIBLE)
                        check(active.currentElevation > 0f) { "飞行阴影丢失" }
                    }
                }
                main {
                    sample.put("targetBounds", active.targetBounds.toString()).put("targetElevation", active.targetElevation)
                    check(active.targetElevation == field<CardView>(active, "target").z) { "阴影没有沿用真实目标高度" }
                    check(kotlin.math.abs(active.currentElevation - active.targetElevation) < .1f)
                }
            }
            main {
                when (interrupt) {
                    "back" -> home.onBackPressedDispatcher.onBackPressed()
                    "pause" -> ui.onPause()
                    "window" -> (field<CardView>(ui, "card").parent as ViewGroup).let { it.layout(it.left, it.top, it.right - 1, it.bottom) }
                    else -> animator.end()
                }
            }
        }
        await("$name 交接结束") { !active.isRunning && field<SpeechNoteLanding?>(ui, "landing") == null }
        main {
            if (insertionSuite) {
                list.viewTreeObserver.removeOnPreDrawListener(motionObserver)
                val changed = (0 until list.childCount).map(list::getChildAt).count { view ->
                    val previous = beforePositions[view.getTag(R.id.tag_thing_card_bound_stable_id)]
                    previous != null && previous != (view.left to view.top)
                }
                sample.put("changedExistingCards", changed).put("animatedExistingFrames", animatedFrames)
                    .put("concurrentMovementFrames", concurrentMovementFrames)
                    .put("maximumExistingTranslation", maxMovement).put("lowestMovingAlpha", lowestMovingAlpha)
                    .put("insertionFrames", insertionFrames)
                    .put("existingCardsAnimated", changed > 0 && animatedFrames >= 2 && maxMovement > 1f &&
                        lowestMovingAlpha >= .99f)
            }
            check(active.finishReason == when (interrupt) { "back" -> "back"; "pause" -> "paused"; "window" -> "window-changed"; else -> "landed" })
            check(!list.isLayoutSuppressed && list.itemAnimator != null)
            check(inputReady()) { "输入租约未释放" }
            check(sample.optInt("finishCallbacks") == 1) { "转场重复结束" }
            val position = manager.getListPositionForThingId(note.id)
            val card = list.findViewHolderForAdapterPosition(position)!!.itemView
            check(card.getTag(R.id.tag_thing_card_bound_stable_id) == note.id && card.visibility == View.VISIBLE)
            val at = IntArray(2); card.getLocationOnScreen(at)
            sample.put("nativeBounds", "${at[0]},${at[1]},${card.width},${card.height}")
                .put("destinationPosition", position).put("frames", frames)
            check(card.top >= list.paddingTop - 2 && card.bottom <= list.height - list.paddingBottom + 2)
            check(DBHelper(targetContext).readableDatabase.rawQuery("SELECT content FROM things WHERE id=?", arrayOf(note.id.toString())).use {
                it.moveToFirst() && it.getString(0) == text
            })
            check(com.ywwynm.everythingdone.database.ThingDAO.getInstance(home)!!.getThingById(note.id)?.folderId == folder)
            if (interrupt == "pause") ui.onResume()
        }
        if (visual) { SystemClock.sleep(120); shot("$name-native") }
        if (undoSuite) verifyUndoUi(note, sample)
        else main { check(SpeechInput.undoCreated(note)); method(home, "refreshAfterSpeechNote") }
        sample.put("undoRemovedOnlyNewNote", true)
        SystemClock.sleep(120)
    }

    /** 只延后 Activity 的绘制，不阻塞主线程；放大不同窗口提交之间的真实竞争。 */
    private fun verifyWindowHandoff(active: SpeechNoteLanding, sample: JSONObject, interrupt: String?) {
        val animator = main { field<ValueAnimator>(active, "animator").also { it.pause(); it.currentPlayTime = 379L } }
        await("交接截图前列表移动结束") { list.itemAnimator?.isRunning != true }
        SystemClock.sleep(300) // 水体的独立退场结束，固定最终几何后再比较交接。
        val card = main { field<CardView>(active, "target") }
        val rect = main {
            val at = IntArray(2).also(card::getLocationOnScreen)
            android.graphics.Rect(at[0], at[1], at[0] + card.width, at[1] + card.height)
        }
        fun capture(suffix: String): Bitmap = (automation.takeScreenshot() ?: error("无法截屏")).also { bitmap ->
            File(output, "${sample.getString("name")}-$suffix.png").outputStream().use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        }
        val before = capture("before")
        val root = home.window.decorView
        var blocked = 0
        val deadline = SystemClock.uptimeMillis() + 2500L
        val gate = android.view.ViewTreeObserver.OnPreDrawListener {
            if (SystemClock.uptimeMillis() < deadline) { blocked++; false } else true
        }
        var pending: Bitmap? = null
        try {
            main { root.viewTreeObserver.addOnPreDrawListener(gate); animator.end(); root.invalidate() }
            await("Activity 绘制延后") { blocked > 0 }
            SystemClock.sleep(90)
            pending = capture("pending")
            sample.put("nativeFramesWithheld", main { blocked })
                .put("runningBeforeNativeCommit", main { active.isRunning })
            var error = 0L
            var count = 0
            // 避开圆角边缘，颜色、文字都必须持续存在，不能只判断 View.visibility。
            val inset = (24 * targetContext.resources.displayMetrics.density).toInt()
            for (y in rect.top + inset until rect.bottom - inset step 3) {
                for (x in rect.left + inset until rect.right - inset step 3) {
                    val a = before.getPixel(x, y); val b = pending.getPixel(x, y)
                    error += kotlin.math.abs(Color.red(a) - Color.red(b)) +
                        kotlin.math.abs(Color.green(a) - Color.green(b)) + kotlin.math.abs(Color.blue(a) - Color.blue(b))
                    count += 3
                }
            }
            check(count > 0)
            val difference = error.toDouble() / count
            sample.put("pendingPixelDifference", difference).put("coveredWhileNativePending", difference < 3.0)
            if (interrupt != null) main {
                check(active.isRunning) { "未进入交接等待阶段" }
                when (interrupt) {
                    "back" -> home.onBackPressedDispatcher.onBackPressed()
                    "pause" -> ui.onPause()
                    "window" -> (field<CardView>(ui, "card").parent as ViewGroup).let {
                        it.layout(it.left, it.top, it.right - 1, it.bottom)
                    }
                }
                sample.put("interruptedDuringHandoff", true)
            }
        } finally {
            main { root.viewTreeObserver.removeOnPreDrawListener(gate); root.invalidate() }
            before.recycle(); pending?.recycle()
        }
        await("交接等待真实窗口提交后结束") { !active.isRunning && field<SpeechNoteLanding?>(ui, "landing") == null }
        SystemClock.sleep(60)
        capture("native").recycle()
    }

    private fun verifyUndoUi(note: Thing, sample: JSONObject) {
        val fab = main { field<com.ywwynm.everythingdone.views.FloatingActionButton>(home, "mFab") }
        val notice = main {
            if (home.javaClass.declaredFields.any { it.name == "mSpeechUndoSnackbar" })
                field<com.ywwynm.everythingdone.views.Snackbar>(home, "mSpeechUndoSnackbar")
            else field<com.ywwynm.everythingdone.views.Snackbar>(ui, "snackbar")
        }
        SystemClock.sleep(260)
        sample.put("initialFabY", main { fab.translationY }).put("snackbarHeight", notice.getHeight())
        // 走真实列表滚动回调，验证 FAB 再次出现时仍避开提示。
        main { list.scrollBy(0, 160) }
        SystemClock.sleep(240)
        main { list.scrollBy(0, -160) }
        SystemClock.sleep(240)
        val raised = main { notice.isShowing() && kotlin.math.abs(fab.translationY + notice.getHeight()) < 1f }
        sample.put("scrolledFabY", main { fab.translationY }).put("fabRaisedAfterScroll", raised)
        shot("${sample.getString("name")}-notice")
        val target = main { list.findViewHolderForAdapterPosition(manager.getListPositionForThingId(note.id))!!.itemView }
        var removal: com.ywwynm.everythingdone.views.particledismiss.ThingListRemovalAnimator? = null
        tap(main { field<android.widget.Button>(notice, "mBtUndo") })
        await("系统触摸启动撤销") {
            removal = field(home, "mListRemovalAnimator")
            removal?.isRunning == true
        }
        main {
            sample.put("systemTouchReachedUndo", true)
            sample.put("removalRunningAtClick", removal?.isRunning == true)
        }
        var sawParticle = false
        var sawFade = false
        var lastParticle: Any? = null
        val until = SystemClock.uptimeMillis() + 10000
        var captured = false
        while (SystemClock.uptimeMillis() < until && main { removal?.isRunning == true }) {
            main {
                val session: Any? = removal?.let { field(it, "current") }
                if (session != null) {
                    val overlay: Any? = field(session, "overlay")
                    if (overlay != null) {
                        lastParticle = overlay
                        val progress = field<Float>(overlay, "presentedProgress")
                        sample.put("maxPresentedProgress", maxOf(sample.optDouble("maxPresentedProgress", 0.0), progress.toDouble()))
                        sawParticle = sawParticle || (field<Boolean>(overlay, "firstFramePresented") && progress > .18f)
                    }
                    sawFade = sawFade || (target.alpha > 0f && target.alpha < 1f && target.translationX < 0f)
                }
            }
            if (!captured && (sawParticle || sawFade)) {
                shot("${sample.getString("name")}-removing"); captured = true
                if (sample.getString("name") == "undo-particle-back") main { home.onBackPressedDispatcher.onBackPressed() }
            }
            SystemClock.sleep(16)
        }
        await("撤销补位结束") { removal?.isRunning != true && !list.isLayoutSuppressed && !list.hasPendingAdapterUpdates() }
        lastParticle?.let { overlay ->
            sample.put("maxPresentedProgress", maxOf(sample.optDouble("maxPresentedProgress", 0.0),
                main { field<Float>(overlay, "presentedProgress") }.toDouble()))
        }
        val expectedParticle = com.ywwynm.everythingdone.utils.ThingAnimationPreferences.swipe(targetContext) == 1
        val deleted = main { com.ywwynm.everythingdone.database.ThingDAO.getInstance(home)!!.getThingById(note.id) == null }
        sample.put("sawParticle", sawParticle).put("sawFade", sawFade).put("deleted", deleted)
            .put("undoUiPassed", raised && deleted && if (expectedParticle) sawParticle &&
                (sample.getString("name") == "undo-particle-back" || sample.optDouble("maxPresentedProgress") >= .99)
                else sawFade)
        check(deleted) { "撤销没有删除本次记事" }
        if (!sample.optBoolean("removalRunningAtClick")) main { method(home, "refreshAfterSpeechNote") }
    }

    private fun replacementNoticeCase(folder: Long, text: String) {
        enter(folder, 2, false)
        val first = create(text, folder, false)
        val started = SystemClock.uptimeMillis()
        main { complete(first, true) }
        SystemClock.sleep(4500)
        val second = create(text + "第二条。", folder, false)
        main {
            complete(second, true)
            field<com.ywwynm.everythingdone.views.Snackbar>(home, "mNormalSnackbar").apply {
                setMessage(R.string.speech_saved); show()
            }
        }
        // 跨过第一条的 8 秒期限，第二条仍在自己的撤销窗口内；普通提示的结束也不能拉低 FAB。
        while (SystemClock.uptimeMillis() - started < 8500) SystemClock.sleep(25)
        main {
            val notice = field<com.ywwynm.everythingdone.views.Snackbar>(home, "mSpeechUndoSnackbar")
            val fab = field<com.ywwynm.everythingdone.views.FloatingActionButton>(home, "mFab")
            check(notice.isShowing() && kotlin.math.abs(fab.translationY + notice.getHeight()) < 1f)
            check(field<View>(notice, "mContentView").parent === home.findViewById<View>(R.id.fl_things))
            check(field<android.widget.Button>(notice, "mBtUndo").performClick())
        }
        await("连续创建后撤销第二条", 10000) {
            field<com.ywwynm.everythingdone.views.particledismiss.ThingListRemovalAnimator?>(home, "mListRemovalAnimator")?.isRunning != true
        }
        main {
            val dao = com.ywwynm.everythingdone.database.ThingDAO.getInstance(home)!!
            check(dao.getThingById(second.id) == null && dao.getThingById(first.id)?.content == text)
            check(SpeechInput.undoCreated(first)); method(home, "refreshAfterSpeechNote")
        }
        results.put(JSONObject().put("name", "replacement-timeout-and-normal-notice").put("undoUiPassed", true))
    }

    private fun changedNoteCase(folder: Long, text: String) {
        enter(folder, 2, false)
        val note = create(text, folder, false)
        main { complete(note, true) }
        val edited = text + "测试期间修改正文。"
        check(DBHelper(targetContext).writableDatabase.update("things", ContentValues().apply { put("content", edited) },
            "id=? AND create_time=?", arrayOf(note.id.toString(), note.createTime.toString())) == 1)
        main {
            val notice = field<com.ywwynm.everythingdone.views.Snackbar>(home, "mSpeechUndoSnackbar")
            check(field<android.widget.Button>(notice, "mBtUndo").performClick())
        }
        await("已修改记事的保护") {
            field<com.ywwynm.everythingdone.views.particledismiss.ThingListRemovalAnimator?>(home, "mListRemovalAnimator")?.isRunning != true
        }
        main { check(com.ywwynm.everythingdone.database.ThingDAO.getInstance(home)!!.getThingById(note.id)?.content == edited) }
        results.put(JSONObject().put("name", "changed-note-not-deleted").put("undoUiPassed", true))
    }

    private fun interruptedCase(folder: Long, text: String) {
        enter(folder, 2, false)
        var animated = false
        main { SpeechNoteLanding.diagnosticObserver = { _, _, _ -> animated = true } }
        val note = create(text, folder, false)
        main { complete(note, true) }
        waitForIdleSync()
        check(!animated)
        main { check(SpeechInput.undoCreated(note)); method(home, "refreshAfterSpeechNote") }
        results.put(JSONObject().put("name", "interrupted-saves-without-flight").put("passed", true))
    }

    private fun enter(folder: Long?, columns: Int, bottom: Boolean) {
        main {
            manager.navigateToFolderPathIndex(-1, false)
            folder?.let { manager.openFolderPath(it, false, false) }
            (list.layoutManager as StaggeredGridLayoutManager).spanCount = columns
            method(home, "refreshAfterSpeechNote")
            list.scrollToPosition(if (bottom) (list.adapter!!.itemCount - 1).coerceAtLeast(0) else 0)
        }
        await("测试列表稳定") { !list.hasPendingAdapterUpdates() && !list.isLayoutRequested && list.scrollState == RecyclerView.SCROLL_STATE_IDLE }
        SystemClock.sleep(160)
    }
    private fun showPreview(text: String) {
        main {
            ui.javaClass.getDeclaredMethod("show", ThingBackground::class.java).apply { isAccessible = true }.invoke(ui, background)
            (SpeechInput.state as MutableLiveData).value = SpeechInput.Snapshot(SpeechInput.Phase.LISTENING, text, ready = true)
            field<ScrollView>(ui, "scroll").post { field<ScrollView>(ui, "scroll").fullScroll(View.FOCUS_DOWN) }
        }
        await("语音预览卡片") { field<CardView>(ui, "card").let { it.isShown && it.alpha == 1f && it.height > 0 } }
        SystemClock.sleep(100)
    }
    private fun create(text: String, folder: Long?, fullSpan: Boolean): Thing = main {
        check(com.ywwynm.everythingdone.database.ThingDAO.getInstance(home)!!.getThingById(manager.getHeaderId())
            ?.let { it.type == Thing.HEADER } != false) { "夹具发号位置与已有记事碰撞" }
        SpeechNotes.create(text, background, folder, null).also {
            created[it.id] = it.createTime
            if (fullSpan) {
                it.thingCardAppearance = ThingCardAppearance(spanMode = Thing.THING_CARD_SPAN_FULL)
                DBHelper(targetContext).writableDatabase.update("things", ContentValues().apply {
                    put("thing_card_appearance", it.thingCardAppearance.toJson())
                }, "id=? AND create_time=?", arrayOf(it.id.toString(), it.createTime.toString()))
            }
            saveManifest()
        }
    }
    private fun complete(note: Thing, interrupted: Boolean) {
        (SpeechInput.state as MutableLiveData).value = SpeechInput.Snapshot(ready = true)
        (SpeechInput.completion as MutableLiveData).value = SpeechInput.Completion(note, interrupted, null)
    }
    private fun folder(title: String): Long {
        val db = DBHelper(targetContext).writableDatabase
        val id = db.rawQuery("SELECT COALESCE(MAX(id),0)+1 FROM thing_folders", null).use { it.moveToFirst(); it.getLong(0) }
        check(ThingFolderDAO.getInstance(targetContext)!!.create(ThingFolder(id, null, title, Thing.UNDERWAY,
            Color.GRAY, fixtureTime, createTime = fixtureTime)) != -1L)
        folders += id; saveManifest(); return id
    }
    private fun fixture(folder: Long, index: Int, pinned: Boolean) {
        val db = DBHelper(targetContext).writableDatabase
        val id = db.rawQuery("SELECT MAX(id)+1 FROM things", null).use { it.moveToFirst(); it.getLong(0) }
        db.execSQL("UPDATE things SET id=?, location=? WHERE type=-1", arrayOf(id + 1, id + 1))
        db.insertOrThrow("things", null, ContentValues().apply {
            put("id", id); put("type", Thing.NOTE); put("state", Thing.UNDERWAY); put("color", Color.rgb(90, 105, 122))
            put("title", "落位专用模拟 $index"); put("content", List(index % 5 + 1) { "测试正文，不涉及已有记事。" }.joinToString("\n"))
            put("attachment", ""); put("location", if (pinned) -id else id); put("folder_id", folder)
            put("create_time", fixtureTime); put("update_time", fixtureTime); put("finish_time", 0L)
        })
        created[id] = fixtureTime; saveManifest()
    }
    private fun saveManifest() {
        File(output, "fixtures.json").writeText(JSONObject().put("time", fixtureTime).put("notes", JSONObject(created.mapKeys { it.key.toString() }))
            .put("folders", JSONArray(folders)).toString(2))
    }
    private fun fingerprint(): Map<String, String> {
        val db = DBHelper(targetContext).readableDatabase
        return buildMap {
            for (table in listOf("things", "thing_folders", "reminders", "doing_records")) {
                db.rawQuery("SELECT * FROM $table ${if (table == "things") "WHERE type<>-1" else ""} ORDER BY id", null).use { cursor ->
                    while (cursor.moveToNext()) {
                        val digest = MessageDigest.getInstance("SHA-256")
                        for (i in 0 until cursor.columnCount) {
                            digest.update((if (cursor.isNull(i)) "<null>" else cursor.getString(i)).toByteArray()); digest.update(0.toByte())
                        }
                        put("$table:${cursor.getLong(cursor.getColumnIndexOrThrow("id"))}", digest.digest().joinToString("") { "%02x".format(it) })
                    }
                }
            }
        }
    }
    private fun inputReady(): Boolean {
        val session = field<Map<android.app.Activity, Any>>(UiInteractions, "sessions")[home] ?: return true
        val state = field<UiTransitionState>(session, "state")
        return state.canInteract(state.root)
    }
    private fun tap(view: View) {
        val at = main {
            check(view.isShown && view.isEnabled && view.width > 0 && view.height > 0)
            IntArray(2).also(view::getLocationOnScreen).let {
                floatArrayOf(it[0] + view.width / 2f, it[1] + view.height / 2f)
            }
        }
        val down = SystemClock.uptimeMillis()
        for (action in listOf(android.view.MotionEvent.ACTION_DOWN, android.view.MotionEvent.ACTION_UP)) {
            val event = android.view.MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, at[0], at[1], 0)
            event.source = android.view.InputDevice.SOURCE_TOUCHSCREEN
            try { check(automation.injectInputEvent(event, true)) } finally { event.recycle() }
            if (action == android.view.MotionEvent.ACTION_DOWN) SystemClock.sleep(60)
        }
    }
    private fun shot(name: String) {
        val bitmap = automation.takeScreenshot() ?: error("无法截屏")
        File(output, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }

    private fun queuedMoveBackCase(text: String) {
        val folder = folder("语音落位验证·已有移动待启动时返回")
        repeat(12) { fixture(folder, it, false) }
        main { manager.javaClass.getDeclaredField("mHeaderId").apply { isAccessible = true }
            .setLong(manager, com.ywwynm.everythingdone.database.ThingDAO.getInstance(home)!!.getHeaderId()) }
        enter(folder, 2, false)
        showPreview(text)
        val originalAnimator = main { list.itemAnimator }
        var transition: SpeechNoteLanding? = null
        var requested = false
        var flew = false
        var cancelledWhileQueued = false
        val observer = android.view.ViewTreeObserver.OnPreDrawListener {
            if (!requested && list.itemAnimator is SpeechLandingItemAnimator && list.itemAnimator!!.isRunning &&
                (0 until list.childCount).any { index -> list.getChildAt(index).let {
                    kotlin.math.abs(it.translationX) + kotlin.math.abs(it.translationY) > 1f } }) {
                requested = true
                list.post {
                    cancelledWhileQueued = !flew && transition?.isRunning == true
                    home.onBackPressedDispatcher.onBackPressed()
                }
            }
            true
        }
        val note = create(text, folder, false)
        try {
            main {
                SpeechNoteLanding.diagnosticObserver = { value, stage, _ ->
                    transition = value
                    if (stage == "flying") flew = true
                }
                list.viewTreeObserver.addOnPreDrawListener(observer)
                complete(note, false)
            }
            await("已有移动待启动时返回") { transition?.isRunning == false && !list.isLayoutRequested }
            main {
                check(cancelledWhileQueued && transition!!.finishReason == "back")
                check(list.itemAnimator === originalAnimator && !list.isLayoutSuppressed && inputReady())
                check((0 until list.childCount).all { index -> list.getChildAt(index).let {
                    it.translationX == 0f && it.translationY == 0f && it.alpha == 1f } })
                check(SpeechInput.undoCreated(note)); method(home, "refreshAfterSpeechNote")
            }
            results.put(JSONObject().put("name", "back-with-queued-moves").put("passed", true))
        } finally { main { list.viewTreeObserver.removeOnPreDrawListener(observer) } }
    }

    private fun preparationAndEmptyCases(folder: Long, text: String) {
        enter(folder, 2, false)
        showPreview(text)
        val note = create(text, folder, false)
        var transition: SpeechNoteLanding? = null
        main {
            SpeechNoteLanding.diagnosticObserver = { value, _, _ -> transition = value }
            complete(note, false)
            home.onBackPressedDispatcher.onBackPressed()
        }
        await("准备期间返回后恢复") { transition?.isRunning == false && !list.isLayoutRequested }
        main {
            check(transition!!.finishReason == "back" && inputReady() && !list.isLayoutSuppressed)
            check(SpeechInput.undoCreated(note)); method(home, "refreshAfterSpeechNote")
        }
        results.put(JSONObject().put("name", "back-during-preparation").put("passed", true))
        showPreview("")
        val before = fingerprint()
        main {
            SpeechNoteLanding.diagnosticObserver = null
            (SpeechInput.state as MutableLiveData).value = SpeechInput.Snapshot(ready = true)
            (SpeechInput.completion as MutableLiveData).value = SpeechInput.Completion(null, false, null)
        }
        await("空结果关闭预览") { field<CardView?>(ui, "card")?.isShown != true }
        check(before == fingerprint())
        results.put(JSONObject().put("name", "empty-result-no-note").put("passed", true))
    }
}
