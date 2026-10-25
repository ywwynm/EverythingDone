@file:Suppress("DEPRECATION")

package com.ywwynm.everythingdone

import android.app.Activity
import com.ywwynm.everythingdone.interaction.UiInteractions
import android.app.AlarmManager
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import androidx.core.content.ContextCompat
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.database.Cursor
import android.graphics.Color
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import androidx.core.util.Pair
import androidx.core.view.doOnPreDraw
import android.util.Log


import com.github.adnansm.timelytextview.TimelyClockView
import com.ywwynm.everythingdone.database.ReminderDAO
import com.ywwynm.everythingdone.database.ThingDAO
import com.ywwynm.everythingdone.helpers.AlarmHelper
import com.ywwynm.everythingdone.helpers.AppUpdateHelper
import com.ywwynm.everythingdone.helpers.AttachmentHelper
import com.ywwynm.everythingdone.helpers.CrashHelper
import com.ywwynm.everythingdone.helpers.FingerprintHelper
import com.ywwynm.everythingdone.managers.ThingManager
import com.ywwynm.everythingdone.model.Thing
import com.ywwynm.everythingdone.model.ThingBackground
import com.ywwynm.everythingdone.model.ThingListProjection
import com.ywwynm.everythingdone.speech.SpeechInput
import com.ywwynm.everythingdone.services.AlarmHealthWorker
import com.ywwynm.everythingdone.services.PullAliveJobService
import com.ywwynm.everythingdone.utils.AnimatorDurationScale
import com.ywwynm.everythingdone.utils.FileUtil
import com.ywwynm.everythingdone.utils.AppearanceUtil
import com.ywwynm.everythingdone.utils.LocaleUtil
import com.ywwynm.everythingdone.utils.SystemNotificationUtil
import com.ywwynm.everythingdone.utils.ThingAnimationPreferences
import com.ywwynm.everythingdone.fragments.BaseDialogFragment
import com.ywwynm.everythingdone.views.particledismiss.ParticleCreationPrewarm
import com.ywwynm.everythingdone.views.particledismiss.ParticleTuning
import com.ywwynm.everythingdone.views.particledismiss.ParticleDismissController
import com.ywwynm.everythingdone.views.particledismiss.ParticleGl

import java.io.File
import java.util.ArrayList
import java.util.Random
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.system.exitProcess

/**
 * Created by ywwynm on 2015/6/24.
 * Translated to Kotlin by ywwynm and Claude Opus 4.7 on 2026/5/20.
 * Application class of EverythingDone.
 * This class has many Managers to help app control database/UI in any classes
 * having a [android.content.Context] member.
 */
open class App : Application() {

    /**
     * Flyme 的 Context 扩展回调：0 表示由应用处理深色配色。
     * 应用已有完整深色资源；系统二次反色会让选择淡化的背景在动画首帧突然变色，
     * 并改写离屏 Canvas。该回调不在标准 SDK 中，因此不能写 override；保留 JVM 方法名。
     */
    @androidx.annotation.Keep
    fun mzNightModeUseOf(): Int = 0

    private var mThingManager: ThingManager? = null

    private var mThingsToDeleteForever: MutableList<Thing?>? = null
    private var mAttachmentsToDeleteFile: MutableList<String?>? = null

    /**
     * Current status projection shown by the main Things UI.
     */
    private var mStatus: Int = Def.ThingStatus.UNDERWAY

    private var mExecutor: ExecutorService? = null

    private var detailActivityRun: Boolean = false

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(LocaleUtil.getContextForLanguage(base))
    }

    /**
     * 粒子渲染按 D4 把上下文、程序、累积纹理、流场纹理与历史缓冲全部常驻；历史缓冲一次
     * 可达数十 MB，所以约定「只在内存告警时释放」——这里就是那个口子。
     */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_RUNNING_LOW) {
            SpeechInput.memoryPressure()
            com.ywwynm.everythingdone.helpers.MediaPreviewThumbnail.clear()
            com.ywwynm.everythingdone.helpers.DetailViewPreparation.clear()
            ParticleGl.trimMemory()
            // 退后台（界面不可见）与任何内存告警都放掉提前算好的创建页轨迹与预测素材：
            // 它占着一块历史缓冲、一张全屏前景纹理与一份 ARGB 像素（第四批 ②）。
            ParticleCreationPrewarm.trimMemory()
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        SpeechInput.memoryPressure()
        com.ywwynm.everythingdone.helpers.MediaPreviewThumbnail.clear()
        com.ywwynm.everythingdone.helpers.DetailViewPreparation.clear()
        ParticleGl.trimMemory()
        ParticleCreationPrewarm.trimMemory()
    }

    override fun onCreate() {
        super.onCreate()

        app = this
        AppearanceUtil.applyDefaultNightMode()

        // 粒子调参页的两项设置：进程里唯一的读点是 ParticlePerfTuning，这里推一次。
        ParticleTuning.apply(this)

        createNotificationChannels()

        CrashHelper.getInstance()!!.init(this)

        firstLaunch()

        AppUpdateHelper.getInstance(this)!!.handleAppUpdate()

        val file = File(filesDir, Def.Meta.RESTORE_DONE_FILE_NAME)
        if (file.exists()) {
            AlarmHelper.createAllAlarms(this, false)
            val fingerprintHelper: FingerprintHelper = FingerprintHelper.getInstance()!!
            if (fingerprintHelper.isFingerprintEnabledInEverythingDone()
                    && fingerprintHelper.isFingerprintReady()) {
                fingerprintHelper.createFingerprintKeyForEverythingDone()
            }
            FileUtil.deleteFile(file)
        }

        mThingManager = ThingManager.getInstance(this)
        SpeechInput.install(this)
        // P1：私密文件夹认证为会话级——app 切到后台即清空已认证集合，回前台需重新认证。
        // 用前台 Activity 计数判定"真正后台"，并用 isChangingConfigurations 排除旋转等配置变更。
        registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            private var startedActivities = 0
            override fun onActivityStarted(activity: Activity) {
                startedActivities++
            }
            override fun onActivityStopped(activity: Activity) {
                startedActivities--
                // 因启动外部 Activity（选图/拍照/查看器等）等待结果而临时切后台时，不清认证——
                // 这是"临时离开取结果"而非用户真正离开。该抑制标志在回前台（onActivityResumed）解除。
                if (startedActivities <= 0 && !activity.isChangingConfigurations
                    && !sSuppressAuthClearOnBackground) {
                    mThingManager?.clearAuthenticatedPrivateFolders()
                    mThingManager?.clearAuthenticatedPrivateThings()
                }
            }
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
                UiInteractions.attach(activity)
            }
            override fun onActivityResumed(activity: Activity) {
                UiInteractions.resumed(activity)
                // 回到前台（含从外部选图/拍照/查看器返回）：解除抑制，之后真正切后台照常清空认证。
                sSuppressAuthClearOnBackground = false
                // 首个可见界面绘制后异步预热，不等到用户打开首个弹窗才加载共同资源。
                // 控制器在进程内只执行一次，不缓存用户快照或整段动画。
                activity.window.decorView.doOnPreDraw { decor ->
                    decor.post {
                        // 全应用共用一条动画时间基准：API 33+ 读 ValueAnimator.getDurationScale()
                        // 并跟随其变化，以下回退 Settings.Global（见 AnimatorDurationScale）。
                        AnimatorDurationScale.attach(this@App)
                        if (BaseDialogFragment.particleAnimationMode(this@App) != 0 ||
                            ThingAnimationPreferences.creation(this@App) ==
                                ThingAnimationPreferences.PARTICLE ||
                            ThingAnimationPreferences.swipe(this@App) ==
                                ThingAnimationPreferences.SWIPE_PARTICLE) {
                            ParticleDismissController.warmDismissModel(this@App)
                        }
                        TimelyClockView.prewarmStyle(this@App,
                            getSharedPreferences(Def.Meta.PREFERENCES_NAME, 0)
                                .getString(Def.Meta.KEY_DOING_DIGIT_STYLE, "poppins"))
                    }
                }
            }
            override fun onActivityPaused(activity: Activity) {
                UiInteractions.paused(activity)
            }
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {
                UiInteractions.destroyed(activity)
            }
        })

        SystemNotificationUtil.tryToCreateQuickCreateNotification(this)
        SystemNotificationUtil.tryToCreateThingOngoingNotification(this)

        mThingsToDeleteForever   = ArrayList()
        mAttachmentsToDeleteFile = ArrayList()

        mStatus = Def.ThingStatus.UNDERWAY

        updateNewThingColor()

        mExecutor = Executors.newSingleThreadExecutor()

        AlarmHelper.createDailyUpdateHabitAlarm(this)

        startPullAliveJob()
        AlarmHealthWorker.schedule(this)

        selfHealAlarmsIfStale()
    }

    /**
     * Recover alarms after the app is force-stopped (system Settings, "彻底清理"
     * on aggressive ROMs, etc) — those code paths cancel every alarm registered
     * by this package without notice. The DB is intact, so we just rebuild from
     * it. Throttled to [ALARM_SELF_HEAL_INTERVAL_MS] via SharedPreferences
     * so normal launches don't burn cycles, and run on a worker thread so it
     * doesn't slow down cold starts.
     */
    private fun selfHealAlarmsIfStale() {
        val sp: SharedPreferences = getSharedPreferences(
                Def.Meta.PREFERENCES_NAME, MODE_PRIVATE)
        val lastRebuild: Long = sp.getLong(Def.Meta.KEY_LAST_ALARM_REBUILD, 0L)
        val now: Long = System.currentTimeMillis()
        if (now - lastRebuild < ALARM_SELF_HEAL_INTERVAL_MS) {
            return
        }
        Log.i(TAG, "Self-healing alarms (last rebuild " +
                (if (lastRebuild == 0L) "never" else ((now - lastRebuild) / 60000).toString() + " min ago") + ")")
        Thread({
            try {
                AlarmHelper.createAllAlarms(this@App, false)
                sp.edit().putLong(Def.Meta.KEY_LAST_ALARM_REBUILD,
                        System.currentTimeMillis()).apply()
            } catch (t: Throwable) {
                Log.e(TAG, "Self-heal alarm rebuild failed", t)
            }
        }, "alarm-self-heal").start()
    }

    private fun createNotificationChannels() {
        val nm: NotificationManager = getSystemService(NotificationManager::class.java)

        val reminderChannel = NotificationChannel(
                "reminder", getString(R.string.channel_reminder),
                NotificationManager.IMPORTANCE_HIGH)
        reminderChannel.enableVibration(true)
        reminderChannel.enableLights(true)

        val habitChannel = NotificationChannel(
                "habit", getString(R.string.channel_habit),
                NotificationManager.IMPORTANCE_HIGH)
        habitChannel.enableVibration(true)
        habitChannel.enableLights(true)

        val goalChannel = NotificationChannel(
                "goal", getString(R.string.channel_goal),
                NotificationManager.IMPORTANCE_HIGH)
        goalChannel.enableVibration(true)
        goalChannel.enableLights(true)

        val doingChannel = NotificationChannel(
                "doing", getString(R.string.channel_doing),
                NotificationManager.IMPORTANCE_LOW)

        val quickCreateChannel = NotificationChannel(
                "quick_create", getString(R.string.channel_quick_create),
                NotificationManager.IMPORTANCE_MIN)

        val ongoingChannel = NotificationChannel(
                "ongoing", getString(R.string.channel_ongoing),
                NotificationManager.IMPORTANCE_LOW)

        val autoNotifyChannel = NotificationChannel(
                "auto_notify", getString(R.string.channel_auto_notify),
                NotificationManager.IMPORTANCE_DEFAULT)

        nm.createNotificationChannels(
            listOf(
                reminderChannel, habitChannel, goalChannel,
                doingChannel, quickCreateChannel, ongoingChannel,
                autoNotifyChannel
            )
        )
    }

    private fun firstLaunch() {
        val metaData: SharedPreferences = getSharedPreferences(
                Def.Meta.META_DATA_NAME, MODE_PRIVATE)
        if (metaData.getLong(Def.Meta.KEY_START_USING_TIME, 0) == 0L) {
            metaData.edit().putLong(Def.Meta.KEY_START_USING_TIME,
                    System.currentTimeMillis()).apply()
        }
    }

    private fun startPullAliveJob() {
        val componentName = ComponentName(this, PullAliveJobService::class.java)
        val builder: JobInfo.Builder = JobInfo.Builder(Int.MAX_VALUE, componentName)
        //builder.setPeriodic(10 * 1000);
        builder.setPeriodic((30 * 60 * 1000).toLong()) // half an hour
        builder.setPersisted(true)
        val jobScheduler: JobScheduler = getSystemService(JOB_SCHEDULER_SERVICE) as JobScheduler
        jobScheduler.schedule(builder.build())
    }

    open fun getThingsToDeleteForever(): MutableList<Thing?>? {
        return mThingsToDeleteForever
    }

    open fun getStatus(): Int = mStatus

    open fun setStatus(status: Int, loadThingsNow: Boolean) {
        val normalizedStatus = ThingListProjection.normalizeStatus(status)
        mStatus = normalizedStatus
        mThingManager!!.setStatus(normalizedStatus, loadThingsNow)
    }

    open fun setDetailActivityRun(detailActivityRun: Boolean) {
        this.detailActivityRun = detailActivityRun
    }

    open fun hasDetailActivityRun(): Boolean {
        return detailActivityRun
    }

    open fun releaseResourcesAfterDeleteForever() {
        if (!mThingsToDeleteForever!!.isEmpty()) {
            val r = Runnable {
                val appDir: String = Def.getAppFileDir(this@App)!!
                val oldAppDir: String = Environment.getExternalStorageDirectory().absolutePath + "/EverythingDone"
                val dao: ReminderDAO = ReminderDAO.getInstance(this@App)!!
                    for (thing in mThingsToDeleteForever!!) {
                        val attachment: String = thing!!.attachment!!
                        if (AttachmentHelper.isValidForm(attachment)) {
                            val attachments: Array<String> = attachment.split(AttachmentHelper.SIGNAL.toRegex()).toTypedArray()
                            for (i in 1 until attachments.size) {
                                val pathName: String = attachments[i].substring(1, attachments[i].length)
                                if (pathName.startsWith(appDir) || pathName.startsWith(oldAppDir)) {
                                    addAttachmentsToDeleteFile(listOf(pathName))
                                }
                            }
                        }
                        dao.delete(thing.id)
                    }
                    mThingsToDeleteForever!!.clear()
            }
            mExecutor!!.execute(r)
        }
    }

    open fun addAttachmentsToDeleteFile(attachments: List<String?>?) {
        synchronized(mAttachmentsToDeleteFile!!) {
            for (attachment in attachments.orEmpty()) {
                if (!mAttachmentsToDeleteFile!!.contains(attachment)) {
                    mAttachmentsToDeleteFile!!.add(attachment)
                }
            }
        }
    }

    private val attachmentHistoryOwners = java.util.concurrent.ConcurrentHashMap<Any, Set<String>>()

    /** 详情页的整次接收撤销仍可能引用旧附件；后台清理不得提前删除。 */
    fun retainAttachmentsForHistory(owner: Any, paths: Set<String>) {
        attachmentHistoryOwners[owner] = paths.toSet()
    }

    fun releaseAttachmentsForHistory(owner: Any) {
        val paths = attachmentHistoryOwners.remove(owner) ?: return
        addAttachmentsToDeleteFile(paths.toList())
    }

    open fun deleteAttachmentFiles() {
        if (synchronized(mAttachmentsToDeleteFile!!) { mAttachmentsToDeleteFile!!.isNotEmpty() }) {
            val r = Runnable {
                val candidates = synchronized(mAttachmentsToDeleteFile!!) {
                    mAttachmentsToDeleteFile!!.toList().also { mAttachmentsToDeleteFile!!.clear() }
                }
                // 本轮查询期间可能发生撤销并关闭详情；查询前仍被历史持有的文件留到下一轮再判定。
                val historyAttachments = attachmentHistoryOwners.values.flatMap { it }.toSet()
                val appDir: String = Def.getAppFileDir(this@App)!!
                val oldAppDir: String = Environment.getExternalStorageDirectory().absolutePath + "/EverythingDone"
                val usedAttachments: MutableList<String?> = ArrayList()
                val dao: ThingDAO = ThingDAO.getInstance(this@App)!!
                    val cursor: Cursor = dao.getAllThingsCursor()!!
                    while (cursor.moveToNext()) {
                        val attachment: String = cursor.getString(cursor.getColumnIndexOrThrow(
                                Def.Database.COLUMN_ATTACHMENT_THINGS))
                        if (AttachmentHelper.isValidForm(attachment)) {
                            val attachments: Array<String> = attachment.split(AttachmentHelper.SIGNAL.toRegex()).toTypedArray()
                            for (i in 1 until attachments.size) {
                                val pathName: String = attachments[i].substring(
                                        1, attachments[i].length)
                                if ((pathName.startsWith(appDir) || pathName.startsWith(oldAppDir))
                                        && !usedAttachments.contains(pathName)) {
                                    usedAttachments.add(pathName)
                                }
                            }
                        }
                    }
                    cursor.close()
                    for (path in candidates) {
                        if (!usedAttachments.contains(path) && !historyAttachments.contains(path) &&
                            attachmentHistoryOwners.values.none { it.contains(path) }) {
                            FileUtil.deleteFile(path)
                        }
                    }
            }
            mExecutor!!.execute(r)
        }
    }

    companion object {
        const val TAG: String = "EverythingDone"

        private var app: App? = null

        @JvmField
        var isSearching: Boolean = false

        @JvmField
        var runningDetailActivities: MutableList<Long?> = ArrayList()

        private var visibleDetailActivities: MutableList<Long?> = ArrayList()

        private var somethingUpdatedSpecially: Boolean = false
        private var justNotifyAll: Boolean = false

        // P1 配套：因启动外部 Activity 等待结果（选图/拍照/选媒体/图片查看器等）而临时切后台时，抑制
        // 对私密会话认证的清空——这是"临时离开取结果"而非用户真正离开。由各入口在 startActivityForResult
        // 前调 [suppressPrivacyAuthClearForActivityResult] 置位，ActivityLifecycleCallbacks 回前台
        // （onActivityResumed）解除。
        @Volatile
        private var sSuppressAuthClearOnBackground: Boolean = false

        @JvmStatic
        fun suppressPrivacyAuthClearForActivityResult() {
            sSuppressAuthClearOnBackground = true
        }

        /**
         * The randomly-chosen background for the next new thing the user creates.
         *
         * Phase 2 of the color-system migration introduces this [ThingBackground]
         * field alongside the legacy [newThingColor] int (kept in sync). Phase 3
         * will switch new-thing creation to draw from this field; Phase 4 will let it
         * randomly be a GRADIENT background.
         */
        @JvmField
        var newThingBackground: ThingBackground? = null

        /**
         * Legacy single-int companion of [newThingBackground] — kept in sync
         * as `newThingBackground.representativeColor()` so existing call sites
         * that just need an int (intent extras, FAB ripple, etc.) keep working
         * unchanged through Phase 2 / 3.
         */
        @JvmField
        var newThingColor: Int = 0

        /**
         * 预先选取的背景是否已经由一次创建结果消费。
         * 成功创建始终消费；取消时按设置决定。打开编辑页不提前消费，避免快速新建通知等
         * 读取入口在结果确定前换色。下一次读取仍通过 [ensureNewThingBackground] 按需生成，
         * 保留首页空闲时准备粒子动画的机制。
         */
        @Volatile
        @JvmStatic
        var newThingBackgroundConsumed = false
            private set

        /** 消费当前随机背景：只标记，不立即重新生成。 */
        @JvmStatic
        fun consumeNewThingBackground() {
            newThingBackgroundConsumed = true
        }

        /** 普通编辑与语音输入共用的创建结果处理；已保存后撤销不再次消费颜色。 */
        @JvmStatic
        fun onNewThingCreationFinished(created: Boolean) {
            if (created || FrequentSettings.getBoolean(
                    Def.Meta.KEY_RESELECT_RANDOM_COLOR_AFTER_CANCEL, true)) {
                consumeNewThingBackground()
                // 常驻通知持有创建 Intent 的背景，也要跟随下一次新建的颜色。
                SystemNotificationUtil.tryToCreateQuickCreateNotification(getApp())
            }
        }

        /** 读预掷值之前调一次：已被消费而尚未重掷时立刻补掷。 */
        @JvmStatic
        fun ensureNewThingBackground() {
            if (newThingBackgroundConsumed || newThingBackground == null) updateNewThingColor()
        }

        /**
         * The default accent background for the app — a two-colour linear gradient
         * from [R.color.app_accent] (bottom-left) to [R.color.app_accent2] (top-right).
         * Used as a fallback wherever a Thing/ThingFolder does not supply its own
         * background (FAB, contextual toolbar, widget header, etc.).
         */
        val defaultAccentBackground: ThingBackground by lazy {
            val app = getApp()!!
            ThingBackground.gradient(
                ContextCompat.getColor(app, R.color.app_accent),
                ContextCompat.getColor(app, R.color.app_accent2),
                ThingBackground.Orientation.LB_RT
            )
        }

        private var doingThingId: Long = -1

        private const val ALARM_SELF_HEAL_INTERVAL_MS: Long = 6L * 60 * 60 * 1000

        @JvmStatic
        fun getApp(): App? {
            return app
        }

        @JvmStatic
        fun getRunningDetailActivities(): MutableList<Long?> {
            return runningDetailActivities
        }

        @JvmStatic
        fun setDetailActivityVisible(id: Long, visible: Boolean) {
            visibleDetailActivities.remove(id)
            if (visible) {
                visibleDetailActivities.add(id)
            }
        }

        @JvmStatic
        fun isDetailActivityVisible(id: Long): Boolean {
            return visibleDetailActivities.contains(id)
        }

        @JvmStatic
        fun isSomethingUpdatedSpecially(): Boolean {
            return somethingUpdatedSpecially
        }

        @JvmStatic
        fun setSomethingUpdatedSpecially(somethingUpdatedSpecially: Boolean) {
            this.somethingUpdatedSpecially = somethingUpdatedSpecially
        }

        @JvmStatic
        fun justNotifyAll(): Boolean {
            return justNotifyAll
        }

        @JvmStatic
        fun setJustNotifyAll(justNotifyAll: Boolean) {
            this.justNotifyAll = justNotifyAll
        }

        private var sLastUpdateUiIntent: Intent? = null

        @JvmStatic
        fun setLastUpdateUiIntent(lastUpdateUiIntent: Intent?) {
            sLastUpdateUiIntent = lastUpdateUiIntent
        }

        @JvmStatic
        fun tryToSetNotifyAllToTrue(thing: Thing?, resultCode: Int) {
            if (shouldSetNotifyAllToTrue(thing, resultCode)) {
                justNotifyAll = true
            }
        }

        private fun shouldSetNotifyAllToTrue(thing: Thing?, resultCode: Int): Boolean {
            if (sLastUpdateUiIntent == null) {
                Log.i(TAG, "should set notifyAll to true because sLastUpdateUiIntent is null")
                return true
            }

            val thingBefore: Thing? = sLastUpdateUiIntent!!.getParcelableExtra(Def.Communication.KEY_THING)
            if (thingBefore == null) {
                Log.i(TAG, "should set notifyAll to true because thingBefore is null")
                return true
            }

            if (thingBefore.id != thing!!.id) {
                Log.i(TAG, "should set notifyAll to true because ids are different")
                return true
            }

            val resultCodeBefore: Int = sLastUpdateUiIntent!!.getIntExtra(
                    Def.Communication.KEY_RESULT_CODE, Def.Communication.RESULT_NO_UPDATE)
            if (resultCode == resultCodeBefore) {
                Log.i(TAG, "should not set notifyAll to true because resultCodes are same")
                return false
            }

            if (resultCodeBefore == Def.Communication.RESULT_UPDATE_THING_DONE_TYPE_SAME) {
                Log.i(TAG, "should not set notifyAll to true because resultCodeBefore is UPDATE_TYPE_SAME")
                return false
            }

            Log.i(TAG, "should set notifyAll to true")
            return true
        }

        @JvmStatic
        fun getDoingThingId(): Long {
            return doingThingId
        }

        @JvmStatic
        fun setDoingThingId(doingThingId: Long) {
            this.doingThingId = doingThingId
        }

        @JvmStatic
        fun killMeAndRestart(context: Context?, toLaunch: Class<*>?, time: Long) {
            val intent = if (toLaunch == null) {
                context!!.packageManager.getLaunchIntentForPackage(
                    context.packageName
                )!!
            } else {
                Intent(context, toLaunch)
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            val pendingIntent: PendingIntent = PendingIntent.getActivity(context,
                    0, intent, PendingIntent.FLAG_CANCEL_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val am: AlarmManager = context!!.getSystemService(ALARM_SERVICE) as AlarmManager
            AlarmHelper.setExactAllowWhileIdleSafe(
                    am, System.currentTimeMillis() + time + 100, pendingIntent)
            val handler = Handler(Looper.getMainLooper())
            handler.postDelayed({
                exitProcess(0)
            }, time)
        }

        @JvmStatic
        fun getThingAndPosition(context: Context?, id: Long, knownPos: Int): Pair<Thing, Int> {
            val thingManager: ThingManager = ThingManager.getInstance(context)!!
            val thingDAO: ThingDAO = ThingDAO.getInstance(context)!!
            var thing: Thing? = null
            var correctPos: Int = knownPos
            if (knownPos == -1) {
                correctPos = thingManager.getPosition(id)
                thing = if (correctPos == -1) {
                    thingDAO.getThingById(id)
                } else {
                    thingManager.getThings()!![correctPos]
                }
            } else {
                val things: List<Thing?> = thingManager.getThings()!!
                val size: Int = things.size
                if (knownPos >= size || things[knownPos]!!.id != id) {
                    for (i in 0 until size) {
                        val temp: Thing = things[i]!!
                        if (temp.id == id) {
                            thing = temp
                            correctPos = i
                            break
                        }
                    }
                    if (thing == null) {
                        thing = thingDAO.getThingById(id)
                        correctPos = -1
                    }
                } else {
                    thing = things[knownPos]
                }
            }
            return Pair(thing, correctPos)
        }

        /**
         * Roll a random background for the next new-thing creation.
         *
         * Phase 3 of color migration:
         * - Generates a PURE-mode [ThingBackground] with completely random RGB
         *   (per Q5 of docs/features/color-system-migration/plan.md: full
         *   spectrum, no HSL clamp).
         * - Avoids landing on the same color as the previous [newThingColor],
         *   or any of the colors in the up-to-4 neighbouring rows around the
         *   prospective insertion point (so a new card doesn't sit next to a
         *   perceptually-identical sibling).
         *
         * Phase 4 will extend this to a 50/50 PURE-vs-GRADIENT roll.
         *
         * Method name kept as-is for source compat — the field it ultimately writes
         * is now [newThingBackground] (with [newThingColor] kept as the
         * representative-int companion).
         */
        @JvmStatic
        fun updateNewThingColor() {
            var bg: ThingBackground = rollBackground()

            // Phase 3 logic preserved: try not to repeat the previous new-thing colour
            // and any of the up-to-4 neighbouring cards by RGB-distance on the
            // representative.
            var representative: Int = bg.representativeColor()
            while (ThingManager.isTotallyInitialized() && app!!.mThingManager != null
                    && app!!.mStatus == Def.ThingStatus.UNDERWAY) {
                val things: MutableList<Thing?> = app!!.mThingManager!!.getThings() ?: break

                val size: Int = things.size
                if (size <= 1) {
                    break
                }

                val index: Int = app!!.mThingManager!!.getPositionToInsertNewThing()
                val existedColors = IntArray(4)
                var start: Int = index - 2
                var end: Int = index + 1
                while (start < 1) {
                    start++
                    end++
                }
                if (start in 1..<size) {
                    var i: Int = start
                    var j = 0
                    while (i <= end) {
                        if (i < size) {
                            val temp: Thing? = things[i]
                            if (temp != null) {
                                existedColors[j++] = temp.getBackground()!!.representativeColor()
                            }
                        }
                        i++
                    }
                }

                var spins = 0
                while ((isInsideNear(existedColors, representative) || tooClose(representative, newThingColor))
                        && spins++ < 32) {
                    bg             = rollBackground()
                    representative = bg.representativeColor()
                }

                break
            }

            newThingBackground = bg
            newThingColor      = representative
            newThingBackgroundConsumed = false
        }

        /**
         * Phase 4.e: 50/50 PURE vs two-colour linear-gradient background, matching
         * Everything-Android's reference. Random RGB throughout (per Q5 of the plan —
         * no HSL clamp).
         */
        private fun rollBackground(): ThingBackground {
            if (sRandom.nextBoolean()) {
                return ThingBackground.pure(randomColor())
            }
            val s: Int = randomColor()
            var e: Int = randomColor()
            // Avoid degenerate gradient stops feeling identical — re-roll the end colour
            // a few times if it's too close to the start.
            var i = 0
            while (i < 4 && tooClose(s, e)) {
                e = randomColor()
                i++
            }
            val orientations: Array<ThingBackground.Orientation> =
                ThingBackground.Orientation.entries.toTypedArray()
            val o: ThingBackground.Orientation = orientations[sRandom.nextInt(orientations.size)]
            return ThingBackground.gradient(s, e, o)
        }

        /** Full-spectrum random RGB — matches Everything-Android's `newRandomColor()`. */
        private fun randomColor(): Int {
            return Color.rgb(
                    sRandom.nextInt(256), sRandom.nextInt(256), sRandom.nextInt(256))
        }

        /** Perceptual-ish RGB distance threshold for "feels like the same color". */
        private const val NEAR_THRESHOLD: Int = 60

        private fun tooClose(a: Int, b: Int): Boolean {
            if (a == 0 || b == 0) return false // 0 used as "unset" sentinel
            val dr: Int = Color.red(a)   - Color.red(b)
            val dg: Int = Color.green(a) - Color.green(b)
            val db: Int = Color.blue(a)  - Color.blue(b)
            // Cheap approximation: sum of |Δ| rather than Euclidean — fine for "avoid duplicates".
            return abs(dr) + abs(dg) + abs(db) < NEAR_THRESHOLD
        }

        private fun isInsideNear(arr: IntArray, color: Int): Boolean {
            for (c in arr) {
                if (tooClose(color, c)) return true
            }
            return false
        }

        private val sRandom: Random = Random()

        private fun isInside(arr: IntArray, value: Int): Boolean {
            for (elem in arr) {
                if (elem == value) {
                    return true
                }
            }
            return false
        }
    }

}
