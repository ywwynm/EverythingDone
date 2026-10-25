@file:Suppress("DEPRECATION", "UNCHECKED_CAST", "OVERRIDE_DEPRECATION")

package com.ywwynm.everythingdone.activities

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.content.res.Resources
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.AsyncTask
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.graphics.drawable.Drawable
import androidx.annotation.StringRes
import androidx.appcompat.app.ActionBar
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.widget.Toolbar
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.fragment.app.DialogFragment
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.CompoundButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RelativeLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

import com.google.android.material.snackbar.Snackbar
import com.ywwynm.everythingdone.BuildConfig
import com.ywwynm.everythingdone.taptransfer.TapTransfer
import com.ywwynm.everythingdone.taptransfer.diagnostics.TapDiagnosticsDialog
import com.ywwynm.everythingdone.App
import com.ywwynm.everythingdone.views.GradientRippleDrawable
import com.ywwynm.everythingdone.Def
import com.ywwynm.everythingdone.FrequentSettings
import com.ywwynm.everythingdone.R
import com.ywwynm.everythingdone.utils.LocalizedText
import com.ywwynm.everythingdone.appwidgets.AppWidgetHelper
import com.ywwynm.everythingdone.database.HabitDAO
import com.ywwynm.everythingdone.database.ThingDAO
import com.ywwynm.everythingdone.fragments.AlertDialogFragment
import com.ywwynm.everythingdone.fragments.BaseDialogFragment
import com.ywwynm.everythingdone.fragments.ChooserDialogFragment
import com.ywwynm.everythingdone.fragments.DoingDigitStyleDialogFragment
import com.ywwynm.everythingdone.fragments.FableSolTuningDialogFragment
import com.ywwynm.everythingdone.fragments.LoadingDialogFragment
import com.ywwynm.everythingdone.fragments.PatternLockDialogFragment
import com.ywwynm.everythingdone.fragments.TwoOptionsDialogFragment
import com.ywwynm.everythingdone.helpers.AlarmHelper
import com.ywwynm.everythingdone.helpers.AttachmentHelper
import com.ywwynm.everythingdone.helpers.AuthenticationHelper
import com.ywwynm.everythingdone.helpers.AutoNotifyHelper
import com.ywwynm.everythingdone.helpers.BackupHelper
import com.ywwynm.everythingdone.helpers.DailyTodoHelper
import com.ywwynm.everythingdone.helpers.DoingBackgroundSettingsController
import com.ywwynm.everythingdone.helpers.FingerprintHelper
import com.ywwynm.everythingdone.helpers.NotificationReliabilityHelper
import com.ywwynm.everythingdone.model.DetailAutoplayMode
import com.ywwynm.everythingdone.helpers.ThingDoingHelper
import com.ywwynm.everythingdone.model.DoingRecord
import com.ywwynm.everythingdone.model.HabitReminder
import com.ywwynm.everythingdone.model.Thing
import com.ywwynm.everythingdone.model.ThingBackground
import com.ywwynm.everythingdone.permission.SimplePermissionCallback
import com.ywwynm.everythingdone.receivers.LocaleChangeReceiver
import com.ywwynm.everythingdone.services.DoingService
import com.ywwynm.everythingdone.utils.AppearanceUtil
import com.ywwynm.everythingdone.utils.BackgroundUtil
import com.ywwynm.everythingdone.utils.DateTimeUtil
import com.ywwynm.everythingdone.utils.DisplayUtil
import com.ywwynm.everythingdone.utils.EdgeEffectUtil
import com.ywwynm.everythingdone.utils.FileUtil
import com.ywwynm.everythingdone.utils.LocaleUtil
import com.ywwynm.everythingdone.utils.StringUtil
import com.ywwynm.everythingdone.utils.SystemNotificationUtil
import com.ywwynm.everythingdone.utils.UriPathConverter
import com.ywwynm.everythingdone.fragments.MediaCropAppearanceDialogFragment
import com.ywwynm.everythingdone.fragments.ThreeOptionsDialogFragment
import com.ywwynm.everythingdone.model.DrawerHeaderImageCrop
import com.ywwynm.everythingdone.utils.BitmapUtil
import com.ywwynm.everythingdone.utils.ThingAnimationPreferences
import com.ywwynm.everythingdone.views.ThingCardCropEditorView
import android.graphics.Typeface
import android.util.TypedValue
import android.widget.SeekBar
import android.widget.FrameLayout
import com.ywwynm.everythingdone.views.RatioSlider
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.ArrayList

@SuppressLint("CommitPrefEdits")
class SettingsActivity : EverythingDoneBaseActivity(), MediaCropAppearanceDialogFragment.Host {

    private var mPreferences: SharedPreferences? = null

    private val doingBackgroundPicker: androidx.activity.result.ActivityResultLauncher<String> =
        registerForActivityResult(ActivityResultContracts.GetContent()) {
            doingBackgroundSettings.onImagePicked(it)
        }
    private val doingBackgroundSettings: DoingBackgroundSettingsController by lazy {
        DoingBackgroundSettingsController(this) { doingBackgroundPicker.launch("image/*") }
    }

    private var mNightModeMask: Int = 0

    private var mTvDrawerHeader: TextView? = null
    private var mDrawerHeaderCrop: DrawerHeaderImageCrop = DrawerHeaderImageCrop.default()
    private var mTvLanguage: TextView? = null
    private var mCbFollowSystemDarkMode: CheckBox? = null
    private var mRlForceDarkModeAsBt: RelativeLayout? = null
    private var mCbForceDarkMode: CheckBox? = null
    private var mCbNn: CheckBox? = null

    private var mLlBatteryOptimization: LinearLayout? = null
    private var mTvBatteryOptimizationStatus: TextView? = null
    private var mLlAutostart: LinearLayout? = null
    private var mTvAutostartStatus: TextView? = null
    private var mLlPostNotifications: LinearLayout? = null
    private var mTvPostNotificationsStatus: TextView? = null
    private var mLlChannelsStatus: LinearLayout? = null
    private var mTvChannelsStatus: TextView? = null
    private var mLlFullScreenIntent: LinearLayout? = null
    private var mTvFullScreenIntentStatus: TextView? = null

    private var mCbToggleCli: CheckBox? = null
    private var mToggleCliOtc: Boolean = false

    private var mCbSimpleFCli: CheckBox? = null
    private var mSimpleFCli: Boolean = false

    private var mCbAutoLink: CheckBox? = null
    private var mCbAutoplayCoverDynamic: CheckBox? = null
    private var mAutoplayCoverDynamic: Boolean = false
    private var mCbTwiceBack: CheckBox? = null
    private var mCbReselectRandomColorAfterCancel: CheckBox? = null

    private var mRingtoneManager: RingtoneManager? = null
    private var mChosenRingtoneUris: Array<Uri?>? = null
    private var mChosenRingtoneTitles: Array<String?>? = null
    private var mChoosingIndex: Int = 0
    private var mPlayingRingtone: Ringtone? = null
    private var mLlsRingtone: Array<LinearLayout?>? = null
    private var mTvsRingtone: Array<TextView?>? = null
    private var mCdfsRingtone: Array<ChooserDialogFragment?>? = null

    private var mTvASE: TextView? = null
    private var mAutoSaveEdits: Boolean = false

    private var mTvRestoreLastInfo: TextView? = null
    private var mLdfBackup: LoadingDialogFragment? = null
    private var mLdfRestore: LoadingDialogFragment? = null

    private var mRlFgprtAsBt: RelativeLayout? = null
    private var mCbFgprt: CheckBox? = null

    private var mTvASD: TextView? = null
    private var mASDPicked: Int = 0

    private var mLlASDTimes: Array<LinearLayout?>? = null
    private var mTvASDTimeTitles: Array<TextView?>? = null
    private var mTvASDTimes: Array<TextView?>? = null
    private var mASDTimesPicked: IntArray = intArrayOf(0, 0)

    private var mTvASM: TextView? = null
    private var mASMPicked: Int = 0

    private var mCbQuickCreate: CheckBox? = null
    private var mCbCloseNotificationLater: CheckBox? = null
    private var mCbOngoingLockscreen: CheckBox? = null

    private var mDTPicked: Int = 0
    private var mTvDT: TextView? = null

    private var mANPicked: Int = 0
    private var mTvAN: TextView? = null
    private var mCdfAN: ChooserDialogFragment? = null

    private var mLlANRingtoneAsBt: LinearLayout? = null
    private var mTvANRingtoneTitle: TextView? = null
    private var mTvANRingtone: TextView? = null

    private fun initSystemRingtoneList(ldf: LoadingDialogFragment, index: Int) {
        sRingtoneTitleList = ArrayList()
        sRingtoneUriList   = ArrayList()
        object : Thread() {
            override fun run() {
                val context: Context = App.getApp()!!
                val manager = RingtoneManager(context)
                manager.setType(RingtoneManager.TYPE_NOTIFICATION)

                val defaultUri: Uri? = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                if (defaultUri != null) {
                    val dr: Ringtone? = RingtoneManager.getRingtone(context, defaultUri)
                    if (dr != null) {
                        sRingtoneUriList!!.add(defaultUri)
                        sRingtoneTitleList!!.add(StringUtil.replaceChineseBrackets(dr.getTitle(context)))
                    }
                }

                val preferences: SharedPreferences = context.getSharedPreferences(
                    Def.Meta.PREFERENCES_NAME, MODE_PRIVATE
                )
                for (key in sKeysRingtone) {
                    val uriStr: String = preferences.getString(key, FOLLOW_SYSTEM)!!
                    if (FOLLOW_SYSTEM == uriStr) continue

                    val uri: Uri = Uri.parse(uriStr)
                    if (manager.getRingtonePosition(uri) != -1) continue

                    val pathName: String? = UriPathConverter.getLocalPathName(context, uri)
                    if (pathName == null) {
                        preferences.edit().putString(key, FOLLOW_SYSTEM).apply()
                        continue
                    }

                    val file = File(pathName)
                    if (!file.exists()) {
                        preferences.edit().putString(key, FOLLOW_SYSTEM).apply()
                    } else if (!sRingtoneUriList!!.contains(uri)) {
                        sRingtoneUriList!!.add(uri)
                        sRingtoneTitleList!!.add(getRingtoneTitle(context, manager, uri))
                    }
                }

                val cursor = manager.cursor
                val count = cursor.count
                for (i in 0 until count) {
                    sRingtoneUriList!!.add(manager.getRingtoneUri(i))
                    sRingtoneTitleList!!.add(
                        StringUtil.replaceChineseBrackets(manager.getRingtone(i).getTitle(context))
                    )
                }
                cursor.close()

                val handler = Handler(Looper.getMainLooper())
                handler.post {
                    ldf.dismiss()
                    showRingtoneDialog(index)
                }
            }
        }.start()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        // super 链是 androidx ActivityResult API 的分发入口；registry 的 requestCode 从
        // 0x10000 起，与旧式常量不冲突（DetailActivity 曾因缺 super 丢过 MediaProjection 结果）。
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode == RESULT_OK) {
            val uri: Uri = data?.data ?: return

            if (requestCode == Def.Communication.REQUEST_CREATE_BACKUP_FILE) {
                showBackupLoadingDialog()
                BackupTask().execute(uri)
                return
            }

            if (requestCode == Def.Communication.REQUEST_CHOOSE_BACKUP_FILE) {
                startToRestore(uri)
                return
            }

            if (requestCode == Def.Communication.REQUEST_CHOOSE_THING_FILE) {
                val importIntent = Intent(this, ThingFileImportActivity::class.java)
                importIntent.setAction(Intent.ACTION_VIEW)
                importIntent.setData(uri)
                startActivity(importIntent)
                return
            }

            val root: View = f(R.id.rl_settings_root)!!

            if (requestCode == Def.Communication.REQUEST_CHOOSE_IMAGE_FILE) {
                // Reuse DetailActivity's robust pick: reference the original path, and
                // only copy as a fallback when a content URI can't be resolved to a path.
                // That fallback is exactly the case that used to false-report
                // "cannot add from network". See docs/features/drawer-header-image.
                var imagePath: String? = UriPathConverter.getLocalPathName(this, uri)
                if (imagePath == null) {
                    val mimePostfix: String? = FileUtil.getPostfixFromMimeType(this, uri)
                    if (mimePostfix != null) {
                        imagePath = FileUtil.copyUriToFile(this, uri, mimePostfix)
                    }
                }
                if (imagePath == null) {
                    Snackbar.make(root, R.string.error_cannot_add_from_network, Snackbar.LENGTH_SHORT).show()
                    return
                }
                if (!AttachmentHelper.isImageFile(FileUtil.getPostfix(imagePath))) {
                    Snackbar.make(root, R.string.error_unsupported_file_type, Snackbar.LENGTH_SHORT).show()
                    return
                }
                onDrawerHeaderImagePicked(imagePath)
                return
            }

            // 其余旧式文件校验只属于铃声选择；新式选择器已由 super 分发，不能再校验一次。
            if (requestCode != Def.Communication.REQUEST_CHOOSE_AUDIO_FILE) return

            val pathName: String? = UriPathConverter.getLocalPathName(this, uri)
            if (pathName == null) {
                Snackbar.make(root, R.string.error_cannot_add_from_network, Snackbar.LENGTH_SHORT).show()
                return
            }

            val postfix: String? = FileUtil.getPostfix(pathName)
            if (!isSupportedFilePostfix(requestCode, postfix)) {
                Snackbar.make(root, R.string.error_unsupported_file_type, Snackbar.LENGTH_SHORT).show()
                return
            }

            if (requestCode == Def.Communication.REQUEST_CHOOSE_AUDIO_FILE) {
                setFileRingtone(pathName)
            }
        }
    }

    private fun isSupportedFilePostfix(requestCode: Int, postfix: String?): Boolean {
        return when (requestCode) {
            Def.Communication.REQUEST_CHOOSE_IMAGE_FILE -> AttachmentHelper.isImageFile(postfix)
            Def.Communication.REQUEST_CHOOSE_AUDIO_FILE -> AttachmentHelper.isAudioFile(postfix)
            Def.Communication.REQUEST_CHOOSE_BACKUP_FILE -> BackupHelper.isSupportedBackupFilePostfix(postfix)
            else -> false
        }
    }

    private fun setFileRingtone(pathName: String) {
        val audioName: String = FileUtil.getNameWithoutPostfix(pathName)!!
        val srcFile = File(pathName)
        val dstFile: File = FileUtil.createFile(
            Def.getAppFileDir(this) + "/ringtone", srcFile.name
        )!!
        try {
            FileUtil.copyFile(srcFile, dstFile)
        } catch (e: IOException) {
            e.printStackTrace()
        }
        val uri: Uri = FileProvider.getUriForFile(this, "com.ywwynm.everythingdone", dstFile)
        if (!sRingtoneUriList!!.contains(uri)) {
            sRingtoneTitleList!!.add(1, audioName)
            sRingtoneUriList!!.add(1, uri)
        }
        mCdfsRingtone!![mChoosingIndex]!!.pick(1)
        mCdfsRingtone!![mChoosingIndex]!!.notifyDataSetChanged()

        val ringtone: Ringtone = RingtoneManager.getRingtone(this, uri)!!
        ringtone.play()
        mPlayingRingtone = ringtone
        f<View>(R.id.rl_settings_root).postDelayed({
            if (ringtone.isPlaying) {
                ringtone.stop()
            }
        }, 6000)
    }

    override fun getLayoutResource(): Int = R.layout.activity_settings

    override fun onResume() {
        super.onResume()
        initUiPrivacy()
        updateNotificationReliabilityUi()
    }

    private fun updateNotificationReliabilityUi() {
        if (mTvBatteryOptimizationStatus == null) return

        val notif: Boolean = NotificationReliabilityHelper.areNotificationsEnabled(this)
        mTvPostNotificationsStatus!!.setText(
            if (notif) R.string.settings_notifications_enabled_on
            else R.string.settings_notifications_enabled_off
        )

        val disabled: List<String?> = NotificationReliabilityHelper.getDisabledCriticalChannels(this)
        val total: Int = NotificationReliabilityHelper.CRITICAL_CHANNEL_IDS.size
        if (disabled.isEmpty()) {
            mTvChannelsStatus!!.text = getString(R.string.settings_channels_all_on, total)
        } else {
            mTvChannelsStatus!!.text = getString(
                R.string.settings_channels_some_off, disabled.size, total
            )
        }

        val fsi: Boolean = NotificationReliabilityHelper.canUseFullScreenIntent(this)
        mTvFullScreenIntentStatus!!.setText(
            if (fsi) R.string.settings_full_screen_intent_on
            else R.string.settings_full_screen_intent_off
        )

        val ignored: Boolean = NotificationReliabilityHelper.isBatteryOptimizationIgnored(this)
        mTvBatteryOptimizationStatus!!.setText(
            if (ignored) R.string.settings_battery_optimization_on
            else R.string.settings_battery_optimization_off
        )

        mTvAutostartStatus!!.setText(
            if (NotificationReliabilityHelper.needsVendorAutostartHint())
                R.string.settings_autostart_desc
            else R.string.settings_autostart_not_needed
        )
    }

    override fun onStop() {
        super.onStop()
        if (mPlayingRingtone != null && mPlayingRingtone!!.isPlaying) {
            mPlayingRingtone!!.stop()
        }
    }

    override fun initMembers() {
        initStaticVariables()

        mPreferences = getSharedPreferences(Def.Meta.PREFERENCES_NAME, MODE_PRIVATE)
        mNightModeMask = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK

        initMembersRingtone()

        mASDTimesPicked = IntArray(2)
    }

    private fun initStaticVariables() {
        if (sANItems == null) {
            sANItems = ArrayList()
            sANItems!!.add(getString(R.string.disable))
            for (i in AutoNotifyHelper.AUTO_NOTIFY_TIMES.indices) {
                sANItems!!.add(
                    DateTimeUtil.getDateTimeStr(
                        AutoNotifyHelper.AUTO_NOTIFY_TYPES[i],
                        AutoNotifyHelper.AUTO_NOTIFY_TIMES[i], this
                    )
                )
            }
        }

        if (sDTItems == null) {
            sDTItems = DailyTodoHelper.getDailyTodoItems(this).toMutableList()
        }
    }

    private fun initMembersRingtone() {
        mRingtoneManager = RingtoneManager(this)
        mRingtoneManager!!.setType(RingtoneManager.TYPE_NOTIFICATION)

        mChosenRingtoneUris   = arrayOfNulls(4)
        mChosenRingtoneTitles = arrayOfNulls(4)
        mCdfsRingtone         = arrayOfNulls(4)

        var defaultUri: Uri? = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        if (defaultUri == null) defaultUri = sRingtoneUriList!![0]
        for (i in mChosenRingtoneUris!!.indices) {
            val value: String = mPreferences!!.getString(sKeysRingtone[i], FOLLOW_SYSTEM)!!
            if (FOLLOW_SYSTEM == value) {
                mChosenRingtoneUris!![i] = defaultUri
            } else {
                val uri: Uri = Uri.parse(value)
                mChosenRingtoneUris!![i] = uri
                if (isFileRingtone(mRingtoneManager!!, uri)) {
                    val pathName: String? = UriPathConverter.getLocalPathName(this, uri)
                    if (pathName == null || !File(pathName).exists()) {
                        mChosenRingtoneUris!![i] = defaultUri
                    }
                }
            }

            mChosenRingtoneTitles!![i] = getRingtoneTitle(
                this, mRingtoneManager!!, mChosenRingtoneUris!![i]!!
            )
        }
    }

    override fun findViews() {
        mTvDrawerHeader = f(R.id.tv_drawer_header_path)
        mTvLanguage     = f(R.id.tv_app_language)
        mCbFollowSystemDarkMode = f(R.id.cb_follow_system_dark_mode)
        mRlForceDarkModeAsBt    = f(R.id.rl_force_dark_mode_as_bt)
        mCbForceDarkMode        = f(R.id.cb_force_dark_mode)
        mCbNn           = f(R.id.cb_noticeable_notification)

        mLlBatteryOptimization       = f(R.id.ll_battery_optimization_as_bt)
        mTvBatteryOptimizationStatus = f(R.id.tv_battery_optimization_status)
        mLlAutostart                 = f(R.id.ll_autostart_as_bt)
        mTvAutostartStatus           = f(R.id.tv_autostart_status)
        mLlPostNotifications         = f(R.id.ll_post_notifications_as_bt)
        mTvPostNotificationsStatus   = f(R.id.tv_post_notifications_status)
        mLlChannelsStatus            = f(R.id.ll_channels_status_as_bt)
        mTvChannelsStatus            = f(R.id.tv_channels_status)
        mLlFullScreenIntent          = f(R.id.ll_full_screen_intent_as_bt)
        mTvFullScreenIntentStatus    = f(R.id.tv_full_screen_intent_status)

        mCbToggleCli  = f(R.id.cb_toggle_checklist)
        mCbSimpleFCli = f(R.id.cb_simple_finished_checklist)
        mCbAutoLink   = f(R.id.cb_auto_link)
        mCbAutoplayCoverDynamic = f(R.id.cb_autoplay_cover_dynamic)
        mCbTwiceBack  = f(R.id.cb_twice_back)
        mCbReselectRandomColorAfterCancel = f(R.id.cb_reselect_random_color_after_cancel)

        mLlsRingtone    = arrayOfNulls(4)
        mLlsRingtone!![0] = f(R.id.ll_ringtone_reminder_as_bt)
        mLlsRingtone!![1] = f(R.id.ll_ringtone_habit_as_bt)
        mLlsRingtone!![2] = f(R.id.ll_ringtone_goal_as_bt)

        mTvsRingtone    = arrayOfNulls(4)
        mTvsRingtone!![0] = f(R.id.tv_ringtone_reminder)
        mTvsRingtone!![1] = f(R.id.tv_ringtone_habit)
        mTvsRingtone!![2] = f(R.id.tv_ringtone_goal)

        mTvASE             = f(R.id.tv_auto_save_edits)
        mTvRestoreLastInfo = f(R.id.tv_restore_last_info)

        mRlFgprtAsBt = f(R.id.rl_use_fingerprint_as_bt)
        mCbFgprt     = f(R.id.cb_use_fingerprint)

        mTvASD = f(R.id.tv_auto_start_doing)

        mLlASDTimes    = arrayOfNulls(2)
        mLlASDTimes!![0] = f(R.id.ll_asd_time_reminder_as_bt)
        mLlASDTimes!![1] = f(R.id.ll_asd_time_habit_as_bt)

        mTvASDTimeTitles    = arrayOfNulls(2)
        mTvASDTimeTitles!![0] = f(R.id.tv_asd_time_reminder_title)
        mTvASDTimeTitles!![1] = f(R.id.tv_asd_time_habit_title)

        mTvASDTimes    = arrayOfNulls(2)
        mTvASDTimes!![0] = f(R.id.tv_asd_time_reminder)
        mTvASDTimes!![1] = f(R.id.tv_asd_time_habit)

        mTvASM = f(R.id.tv_auto_strict_mode)

        mCbQuickCreate            = f(R.id.cb_quick_create)
        mCbCloseNotificationLater = f(R.id.cb_close_notification_later)
        mCbOngoingLockscreen      = f(R.id.cb_ongoing_lockscreen)

        mTvDT = f(R.id.tv_daily_todo)
        mTvAN = f(R.id.tv_advanced_auto_notify_time)

        mLlANRingtoneAsBt  = f(R.id.ll_ringtone_auto_notify_as_bt)
        mTvANRingtoneTitle = f(R.id.tv_ringtone_auto_notify_title)
        mTvANRingtone      = f(R.id.tv_ringtone_auto_notify)

        mLlsRingtone!![3] = mLlANRingtoneAsBt
        mTvsRingtone!![3] = mTvANRingtone
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 导出失败的「调整导出设置」入口（D107）：打开设置页后直接进 FableSol 调参 Dialog
        // 并定位到「视频导出」组。只在首次创建时触发；旋转重建由 FragmentManager 自行恢复
        // Dialog，不得再叠开一个。
        if (savedInstanceState == null &&
            intent?.getBooleanExtra(EXTRA_SHOW_FABLESOL_EXPORT, false) == true
        ) {
            showFableSolTuningDialog(scrollToExport = true)
        }
    }

    override fun initUI() {
        DisplayUtil.expandLayoutToStatusBarAboveLollipop(this)
        DisplayUtil.expandStatusBarViewAboveKitkat(f(R.id.view_status_bar))
        DisplayUtil.darkStatusBar(this)

        val accentBg = App.defaultAccentBackground
        BackgroundUtil.applyBackground(f<View>(R.id.view_status_bar), accentBg)
        BackgroundUtil.applyBackground(f<View>(R.id.actionbar), accentBg)
        applyGradientCheckBoxes()

        val svSettings: ScrollView = f(R.id.sv_settings)!!
        EdgeEffectUtil.forScrollView(svSettings, App.defaultAccentBackground.color)
        DisplayUtil.applyBottomInsetAsScrollPadding(svSettings)
        tintSettingsIconsForAppearance()
        applySettingsGroupTitleAccents()
        installLocalButtonRipples()

        initUiUserInterface()
        initUiRingtone()
        initUiData()
        initUiStartDoing()
        doingBackgroundSettings.bind()
        initUiAdvanced()
    }

    private fun installLocalButtonRipples() {
        val root = f<View>(R.id.sv_settings) ?: return
        applySettingsItemRipples(root)
    }

    /**
     * 设置页所有可点 item（id 以 `_as_bt` 结尾）触摸 ripple 改为 accent+accent2 渐变：
     * 行容器替换 background（原 selectable_item_background），help 图标设圆形 foreground。
     */
    private fun applySettingsItemRipples(view: View) {
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                applySettingsItemRipples(view.getChildAt(i))
            }
        }
        if (view is CompoundButton) {
            // 右侧 checkbox 的圆形 ripple → accent+accent2 渐变；半径略大、贴近系统原生尺寸
            // （内部会关掉所在行的 clipChildren，让波纹能画到 checkbox bounds 之外）。
            GradientRippleDrawable.applyCheckboxRipple(view, App.defaultAccentBackground)
            return
        }
        if (view.id == View.NO_ID) return
        val name = try {
            resources.getResourceEntryName(view.id)
        } catch (e: Resources.NotFoundException) {
            return
        }
        if (!name.endsWith("_as_bt")) return
        val accent = App.defaultAccentBackground
        if (view is ImageView) {
            view.foreground = GradientRippleDrawable(accent, shapeOval = true)
        } else {
            view.background = GradientRippleDrawable(accent, shapeOval = false, cornerRadiusPx = 0f)
        }
    }

    private fun applySettingsGroupTitleAccents() {
        val bg = App.defaultAccentBackground
        applySettingsGroupTitleAccent(R.id.tv_title_group_ui_settings, bg)
        applySettingsGroupTitleAccent(
            R.id.tv_title_group_notification_reliability_settings,
            bg,
            iconOffsetXDp = -2
        )
        applySettingsGroupTitleAccent(R.id.tv_title_group_ringtone_settings, bg)
        applySettingsGroupTitleAccent(R.id.tv_title_group_data_settings, bg)
        applySettingsGroupTitleAccent(R.id.tv_title_group_privacy_settings, bg)
        applySettingsGroupTitleAccent(
            R.id.tv_title_group_start_doing_settings,
            bg,
            ContextCompat.getDrawable(this, R.drawable.vec_ic_start_thing),
            22
        )
        applySettingsGroupTitleAccent(R.id.tv_title_group_advanced_settings, bg)
    }

    private fun applySettingsGroupTitleAccent(
        textViewId: Int,
        bg: ThingBackground,
        iconOverride: Drawable? = null,
        iconSizeDp: Int = 20,
        iconOffsetXDp: Int = 0
    ) {
        val tv: TextView = f(textViewId) ?: return
        BackgroundUtil.applyTextBackground(tv, bg)
        val source = iconOverride
            ?: tv.compoundDrawablesRelative[0]
            ?: tv.compoundDrawables[0]
            ?: return
        val icon = BackgroundUtil.tintDrawable(resources, source, bg) ?: return
        val size = (iconSizeDp * resources.displayMetrics.density).toInt()
        val offsetX = (iconOffsetXDp * resources.displayMetrics.density).toInt()
        icon.setBounds(offsetX, 0, offsetX + size, size)
        tv.setCompoundDrawablesRelative(icon, null, null, null)
    }

    private fun tintSettingsIconsForAppearance() {
        val tint = ContextCompat.getColor(this, R.color.app_chrome_control_unchecked)
        tintSettingsIcons(f(R.id.sv_settings), tint)
    }

    private fun tintSettingsIcons(view: View?, tint: Int) {
        when (view) {
            is TextView -> tintTextViewCompoundDrawables(view)
            is ImageView -> {
                if (AppearanceUtil.isDarkMode(this)) {
                    view.setImageDrawable(
                        DisplayUtil.opaqueTintDrawable(this, view.drawable, tint)
                    )
                }
            }
            is ViewGroup -> {
                for (i in 0 until view.childCount) {
                    tintSettingsIcons(view.getChildAt(i), tint)
                }
            }
        }
    }

    private fun tintTextViewCompoundDrawables(view: TextView) {
        val drawables = view.compoundDrawablesRelative
        var changed = false
        for (i in drawables.indices) {
            val drawable = drawables[i]
            if (drawable != null) {
                drawables[i] = DisplayUtil.opaqueTintDrawable(
                    this, drawable, view.currentTextColor
                )
                changed = true
            }
        }
        if (changed) {
            view.setCompoundDrawablesRelativeWithIntrinsicBounds(
                drawables[0], drawables[1], drawables[2], drawables[3]
            )
        }
    }

    private fun applyGradientCheckBoxes() {
        val bg = App.defaultAccentBackground
        listOf(
            mCbFollowSystemDarkMode, mCbForceDarkMode, mCbNn,
            mCbToggleCli, mCbSimpleFCli, mCbAutoLink, mCbAutoplayCoverDynamic, mCbTwiceBack,
            mCbReselectRandomColorAfterCancel,
            mCbFgprt, mCbQuickCreate,
            mCbCloseNotificationLater, mCbOngoingLockscreen
        ).forEach {
            if (it != null) {
                BackgroundUtil.applyCheckboxAccent(
                    it, bg,
                    footprintDp = BackgroundUtil.CHECKBOX_LABEL_ROW_FOOTPRINT_DP,
                    // 未选中的方框同样用完整强调渐变描边，不退回中性灰：整页的勾选框在两种
                    // 状态下都跟着强调色走（2026-07-27 用户裁定）。
                    uncheckedGradient = true
                )
            }
        }
    }

    private fun initUiUserInterface() {
        val header: String = mPreferences!!.getString(
            Def.Meta.KEY_DRAWER_HEADER, DEFAULT_DRAWER_HEADER
        )!!
        if (DEFAULT_DRAWER_HEADER == header) {
            mTvDrawerHeader!!.textSize = 14f
            mTvDrawerHeader!!.setText(R.string.default_drawer_header)
        } else {
            mTvDrawerHeader!!.textSize = 12f
            mTvDrawerHeader!!.text = header
        }
        mDrawerHeaderCrop = DrawerHeaderImageCrop.fromJson(
            mPreferences!!.getString(Def.Meta.KEY_DRAWER_HEADER_CROP, null)
        )

        val languageCode: String = FrequentSettings.getString(
            Def.Meta.KEY_LANGUAGE_CODE, LocaleUtil.LANGUAGE_CODE_FOLLOW_SYSTEM + "_"
        )!!
        mTvLanguage!!.text = LocaleUtil.getLanguageDescription(languageCode)

        mCbFollowSystemDarkMode!!.isChecked = mPreferences!!.getBoolean(
            Def.Meta.KEY_FOLLOW_SYSTEM_DARK_MODE, false
        )
        mCbForceDarkMode!!.isChecked = mPreferences!!.getBoolean(
            Def.Meta.KEY_FORCE_DARK_MODE, false
        )
        updateUiAppearanceMode()

        val nn: Boolean = mPreferences!!.getBoolean(Def.Meta.KEY_NOTICEABLE_NOTIFICATION, true)
        mCbNn!!.isChecked = nn
        updateNotificationOpenValue()

        mToggleCliOtc = mPreferences!!.getBoolean(Def.Meta.KEY_TOGGLE_CLI_OTC, false)
        mCbToggleCli!!.isChecked = mToggleCliOtc

        mSimpleFCli = mPreferences!!.getBoolean(Def.Meta.KEY_SIMPLE_FCLI, false)
        mCbSimpleFCli!!.isChecked = mSimpleFCli

        val autoLink: Boolean = mPreferences!!.getBoolean(Def.Meta.KEY_AUTO_LINK, true)
        mCbAutoLink!!.isChecked = autoLink

        mAutoplayCoverDynamic = mPreferences!!.getBoolean(
            Def.Meta.KEY_AUTOPLAY_COVER_DYNAMIC, true
        )
        mCbAutoplayCoverDynamic!!.isChecked = mAutoplayCoverDynamic

        val twiceBack: Boolean = mPreferences!!.getBoolean(Def.Meta.KEY_TWICE_BACK, false)
        mCbTwiceBack!!.isChecked = twiceBack

        mCbReselectRandomColorAfterCancel!!.isChecked = mPreferences!!.getBoolean(
            Def.Meta.KEY_RESELECT_RANDOM_COLOR_AFTER_CANCEL, true
        )

        updateThingAnimationValues()
    }

    private fun initUiRingtone() {
        for (i in 0 until 3) {
            mTvsRingtone!![i]!!.text = mChosenRingtoneTitles!![i]
        }
    }

    private fun initUiData() {
        mAutoSaveEdits = FrequentSettings.getBoolean(Def.Meta.KEY_AUTO_SAVE_EDITS)
        mTvASE!!.setText(if (mAutoSaveEdits) R.string.enabled else R.string.disabled)

        updateUiRestore()
    }

    private fun updateUiRestore() {
        mTvRestoreLastInfo!!.text = BackupHelper.getLastBackupTimeString()
    }

    private fun initUiPrivacy() {
        val password: String? = mPreferences!!.getString(Def.Meta.KEY_PRIVATE_PASSWORD, null)
        val tv: TextView = f(R.id.tv_set_password_title)!!
        if (password == null) {
            tv.setText(R.string.set_app_password)
        } else {
            tv.setText(R.string.change_app_password)
        }

        initUiFingerprint()
    }

    private fun initUiFingerprint() {
        val tvTitle: TextView  = f(R.id.tv_use_fingerprint_title)!!
        val tvDscrpt: TextView = f(R.id.tv_use_fingerprint_description)!!

        val fph: FingerprintHelper = FingerprintHelper.getInstance()!!
        val password: String? = mPreferences!!.getString(Def.Meta.KEY_PRIVATE_PASSWORD, null)
        if (password == null || !fph.isFingerprintReady()) {
            mRlFgprtAsBt!!.isEnabled = false
            mCbFgprt!!.isEnabled = false
            tvTitle.setTextColor(ContextCompat.getColor(this, R.color.app_chrome_divider))
            tvDscrpt.setTextColor(ContextCompat.getColor(this, R.color.app_chrome_ripple))

            if (password == null) {
                tvDscrpt.setText(R.string.password_not_set)
            } else {
                tvDscrpt.textSize = if (LocaleUtil.isChinese(this)) 14f else 12f
                if (!fph.supportFingerprint()) {
                    tvDscrpt.setText(R.string.not_support_fgprt)
                } else if (!fph.hasSystemFingerprintSet()) {
                    tvDscrpt.setText(R.string.system_fgprt_not_set)
                } else if (!fph.hasFingerprintRegistered()) {
                    tvDscrpt.setText(R.string.fgprt_not_enrolled)
                }
            }
        } else {
            mRlFgprtAsBt!!.isEnabled = true
            mCbFgprt!!.isEnabled = true
            tvTitle.setTextColor(ContextCompat.getColor(this, R.color.app_chrome_on_surface_secondary))
            tvDscrpt.setTextColor(ContextCompat.getColor(this, R.color.app_chrome_on_surface_hint))
            tvDscrpt.setText(R.string.use_fingerprint_to_verify)
        }

        val useFingerprint: Boolean = mPreferences!!.getBoolean(Def.Meta.KEY_USE_FINGERPRINT, false)
        mCbFgprt!!.isChecked = useFingerprint
    }

    private fun initUiStartDoing() {
        mASDPicked = mPreferences!!.getInt(Def.Meta.KEY_AUTO_START_DOING, 0)
        val options: Array<String> = resources.getStringArray(R.array.auto_start_doing_states)
        mTvASD!!.text = options[mASDPicked]

        enableOrDisableASDTimesUi()

        val pickedStr = arrayOfNulls<String>(2)
        pickedStr[0] = mPreferences!!.getString(
            Def.Meta.KEY_ASD_TIME_REMINDER,
            ThingDoingHelper.START_DOING_TIME_FOLLOW_GENERAL_PICKED
        )
        pickedStr[1] = mPreferences!!.getString(
            Def.Meta.KEY_ASD_TIME_HABIT,
            ThingDoingHelper.START_DOING_TIME_FOLLOW_GENERAL_PICKED
        )
        mASDTimesPicked[0] = ThingDoingHelper.getStartDoingTimeIndex(pickedStr[0], false)
        mASDTimesPicked[1] = ThingDoingHelper.getStartDoingTimeIndex(pickedStr[1], false)

        val items: List<String?> = ThingDoingHelper.getStartDoingTimeItems(this)
        mTvASDTimes!![0]!!.text = items[mASDTimesPicked[0]]
        mTvASDTimes!![1]!!.text = items[mASDTimesPicked[1]]

        mASMPicked = mPreferences!!.getInt(Def.Meta.KEY_AUTO_STRICT_MODE, 0)
        mTvASM!!.text = options[mASMPicked]
    }

    private fun enableOrDisableASDTimesUi() {
        val black_54p = ContextCompat.getColor(this, R.color.app_chrome_on_surface_secondary)
        val black_26p = ContextCompat.getColor(this, R.color.app_chrome_on_surface_hint)
        val black_14p = ContextCompat.getColor(this, R.color.app_chrome_divider)
        val black_10p = ContextCompat.getColor(this, R.color.app_chrome_ripple)

        val enabled = booleanArrayOf(mASDPicked % 2 != 0, mASDPicked >= 2)
        for (i in enabled.indices) {
            if (enabled[i]) {
                mLlASDTimes!![i]!!.isEnabled = true
                mTvASDTimeTitles!![i]!!.setTextColor(black_54p)
                mTvASDTimes!![i]!!.setTextColor(black_26p)
            } else {
                mLlASDTimes!![i]!!.isEnabled = false
                mTvASDTimeTitles!![i]!!.setTextColor(black_14p)
                mTvASDTimes!![i]!!.setTextColor(black_10p)
            }
        }
    }

    private fun initUiAdvanced() {
        val qc: Boolean = mPreferences!!.getBoolean(Def.Meta.KEY_QUICK_CREATE, false)
        mCbQuickCreate!!.isChecked = qc

        val closeLater: Boolean = mPreferences!!.getBoolean(Def.Meta.KEY_CLOSE_NOTIFICATION_LATER, false)
        mCbCloseNotificationLater!!.isChecked = closeLater

        val ongoingLockscreen: Boolean = FrequentSettings.getBoolean(Def.Meta.KEY_ONGOING_LOCKSCREEN)
        mCbOngoingLockscreen!!.isChecked = ongoingLockscreen

        mDTPicked = mPreferences!!.getInt(Def.Meta.KEY_DAILY_TODO, 0)
        updateUiDailyTodo()

        mANPicked = mPreferences!!.getInt(Def.Meta.KEY_AUTO_NOTIFY, 0)
        updateUiAutoNotifyRingtone()
    }

    private fun updateUiDailyTodo() {
        if (mDTPicked == 0) {
            mTvDT!!.setText(R.string.disabled)
        } else {
            mTvDT!!.text = sDTItems!![mDTPicked]
        }
    }

    private fun updateUiAutoNotifyRingtone() {
        if (mANPicked == 0) {
            mTvAN!!.setText(R.string.disabled)
            mLlANRingtoneAsBt!!.isEnabled = false
            mTvANRingtoneTitle!!.setTextColor(ContextCompat.getColor(this, R.color.app_chrome_divider))
            mTvANRingtone!!.text = ""
        } else {
            mTvAN!!.text = sANItems!![mANPicked - 1]
            mLlANRingtoneAsBt!!.isEnabled = true
            mTvANRingtoneTitle!!.setTextColor(ContextCompat.getColor(this, R.color.app_chrome_on_surface_secondary))
            mTvANRingtone!!.text = mChosenRingtoneTitles!![mChosenRingtoneTitles!!.size - 1]
        }
    }

    override fun setActionbar() {
        val toolbar: Toolbar = f(R.id.actionbar)!!
        setSupportActionBar(toolbar)
        val actionBar: ActionBar? = supportActionBar
        actionBar?.setDisplayHomeAsUpEnabled(true)
        toolbar.setNavigationOnClickListener {
            finish()
        }
        // 顶栏背景为 accent+accent2 渐变，标题文字 / 返回图标改为偏白以保证可读。
        val fg = BackgroundUtil.onColor(App.defaultAccentBackground, BackgroundUtil.ON_ALPHA_PRIMARY)
        toolbar.setTitleTextColor(fg)
        toolbar.navigationIcon?.let {
            toolbar.navigationIcon = DisplayUtil.opaqueTintDrawable(this, it, fg)
        }
        toolbar.overflowIcon?.let {
            toolbar.overflowIcon = DisplayUtil.opaqueTintDrawable(this, it, fg)
        }
        // 顶栏图标触摸 ripple 偏白（背景为 accent 渐变）。
        val adaptive = BackgroundUtil.adaptiveRippleColor(App.defaultAccentBackground)
        val rippleBg = ThingBackground.pure(adaptive or 0xFF000000.toInt())
        val peak = ((adaptive ushr 24) and 0xFF) / 255f
        BackgroundUtil.applyToolbarIconRipples(toolbar) { r ->
            GradientRippleDrawable(
                rippleBg, shapeOval = false, fixedRadiusPx = r, centered = true, peakAlphaOverride = peak
            )
        }
    }

    override fun setEvents() {
        setUiEvents()
        setRingtoneEvents()
        setDataEvents()
        setPrivacyEvents()
        setStartDoingEvents()
        setAdvancedEvents()
    }

    private fun setUiEvents() {
        f<View>(R.id.ll_change_drawer_header_as_bt).setOnClickListener {
            showChangeDrawerHeaderDialog()
        }

        f<View>(R.id.ll_app_language_as_bt).setOnClickListener {
            showChooseLanguageDialog()
        }

        f<View>(R.id.rl_follow_system_dark_mode_as_bt).setOnClickListener {
            mCbFollowSystemDarkMode!!.isChecked = !mCbFollowSystemDarkMode!!.isChecked
            persistAppearanceModeAndApply()
        }

        mRlForceDarkModeAsBt!!.setOnClickListener {
            if (!mRlForceDarkModeAsBt!!.isEnabled) return@setOnClickListener
            mCbForceDarkMode!!.isChecked = !mCbForceDarkMode!!.isChecked
            persistAppearanceModeAndApply()
        }

        f<View>(R.id.rl_noticeable_notification_as_bt).setOnClickListener {
            mCbNn!!.isChecked = !mCbNn!!.isChecked
        }

        f<View>(R.id.rl_notification_open_as_bt).setOnClickListener {
            showNotificationOpenDialog()
        }

        mLlPostNotifications!!.setOnClickListener {
            if (NotificationReliabilityHelper.areNotificationsEnabled(this@SettingsActivity)) {
                NotificationReliabilityHelper.openAppNotificationSettings(this@SettingsActivity)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(
                    this@SettingsActivity, Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                doWithPermissionChecked(
                    object : SimplePermissionCallback(this@SettingsActivity) {
                        override fun onDenied() {
                            super.onDenied()
                            NotificationReliabilityHelper.openAppNotificationSettings(this@SettingsActivity)
                        }
                    },
                    Def.Communication.REQUEST_PERMISSION_NOTIFICATION,
                    Manifest.permission.POST_NOTIFICATIONS
                )
            } else {
                NotificationReliabilityHelper.openAppNotificationSettings(this@SettingsActivity)
            }
        }

        mLlChannelsStatus!!.setOnClickListener {
            val disabled: List<String?> = NotificationReliabilityHelper
                .getDisabledCriticalChannels(this@SettingsActivity)
            if (!disabled.isEmpty()) {
                NotificationReliabilityHelper.openChannelSettings(
                    this@SettingsActivity, disabled[0]!!
                )
            } else {
                NotificationReliabilityHelper.openAppNotificationSettings(this@SettingsActivity)
            }
        }

        mLlFullScreenIntent!!.setOnClickListener {
            NotificationReliabilityHelper.openFullScreenIntentSettings(this@SettingsActivity)
        }

        mLlBatteryOptimization!!.setOnClickListener {
            if (NotificationReliabilityHelper.isBatteryOptimizationIgnored(this@SettingsActivity)) {
                NotificationReliabilityHelper.openAppDetailsSettings(this@SettingsActivity)
            } else {
                NotificationReliabilityHelper.requestIgnoreBatteryOptimization(this@SettingsActivity)
            }
        }

        mLlAutostart!!.setOnClickListener {
            val opened: Boolean = NotificationReliabilityHelper
                .openVendorAutostartSettings(this@SettingsActivity)
            if (!opened) {
                Toast.makeText(
                    this@SettingsActivity, R.string.settings_autostart_unavailable, Toast.LENGTH_LONG
                ).show()
            }
        }

        f<View>(R.id.rl_toggle_checklist_as_bt).setOnClickListener {
            mCbToggleCli!!.isChecked = !mCbToggleCli!!.isChecked
        }
        f<View>(R.id.rl_simple_finished_checklist_as_bt).setOnClickListener {
            mCbSimpleFCli!!.isChecked = !mCbSimpleFCli!!.isChecked
        }
        f<View>(R.id.rl_auto_link_as_bt).setOnClickListener {
            mCbAutoLink!!.isChecked = !mCbAutoLink!!.isChecked
        }
        f<View>(R.id.rl_autoplay_cover_dynamic_as_bt).setOnClickListener {
            mCbAutoplayCoverDynamic!!.isChecked = !mCbAutoplayCoverDynamic!!.isChecked
        }
        f<View>(R.id.ll_autoplay_detail_dynamic_as_bt).setOnClickListener {
            showChooseDetailAutoplayModeDialog()
        }
        f<View>(R.id.rl_twice_back_as_bt).setOnClickListener {
            mCbTwiceBack!!.isChecked = !mCbTwiceBack!!.isChecked
        }
        f<View>(R.id.rl_create_animation_style_as_bt).setOnClickListener {
            showThingAnimationChooser(true)
        }
        f<View>(R.id.rl_reselect_random_color_after_cancel_as_bt).setOnClickListener {
            mCbReselectRandomColorAfterCancel!!.isChecked = !mCbReselectRandomColorAfterCancel!!.isChecked
        }
        f<View>(R.id.rl_swipe_complete_animation_as_bt).setOnClickListener {
            showThingAnimationChooser(false)
        }
        f<View>(R.id.rl_doing_digit_style_as_bt).setOnClickListener {
            val df = DoingDigitStyleDialogFragment()
            df.setOnChosen { updateDoingDigitStyleValue() }
            df.show(supportFragmentManager, DoingDigitStyleDialogFragment.TAG)
        }
        f<View>(R.id.rl_dialog_particle_animation_as_bt).setOnClickListener {
            showDialogParticleAnimationChooser()
        }
        f<View>(R.id.rl_thing_card_appearance_settings_as_bt).setOnClickListener {
            startActivity(Intent(this, ThingCardAppearanceSettingsActivity::class.java))
        }
        f<View>(R.id.rl_spatial_photo_settings_as_bt).setOnClickListener {
            startActivity(Intent(this, SpatialPhotoSettingsActivity::class.java))
        }
        f<View>(R.id.rl_fablesol_tuning_as_bt).setOnClickListener {
            showFableSolTuningDialog(scrollToExport = false)
        }
        f<View>(R.id.rl_particle_tuning_as_bt).setOnClickListener {
            startActivity(Intent(this, ParticleTuningActivity::class.java))
        }
        updateDoingDigitStyleValue()
        updateDialogParticleAnimationValue()
        updateAutoplayDetailDynamicValue()
    }

    private fun thingAnimationItems(creation: Boolean): MutableList<String?> =
        (if (creation) listOf(R.string.thing_animation_ripple, R.string.thing_animation_border,
            R.string.thing_animation_particle)
        else listOf(R.string.thing_animation_slide, R.string.thing_animation_particle))
            .map { getString(it) as String? }.toMutableList()

    private fun notificationOpenItems(): MutableList<String?> = mutableListOf(
        getString(R.string.notification_open_detail),
        getString(R.string.notification_open_noticeable)
    )

    private fun updateNotificationOpenValue() {
        val noticeable = mPreferences!!.getBoolean(Def.Meta.KEY_NOTIFICATION_OPEN_NOTICEABLE, false)
        f<TextView>(R.id.tv_notification_open_value).text = notificationOpenItems()[if (noticeable) 1 else 0]
    }

    private fun showNotificationOpenDialog() {
        val cdf = ChooserDialogFragment()
        cdf.setAccentBackground(App.defaultAccentBackground)
        cdf.setTitle(getString(R.string.settings_notification_open))
        cdf.setShouldShowMore(false)
        cdf.setItems(notificationOpenItems())
        cdf.setInitialIndex(if (mPreferences!!.getBoolean(Def.Meta.KEY_NOTIFICATION_OPEN_NOTICEABLE, false)) 1 else 0)
        cdf.setConfirmListener {
            mPreferences!!.edit().putBoolean(
                Def.Meta.KEY_NOTIFICATION_OPEN_NOTICEABLE, cdf.getPickedIndex() == 1
            ).apply()
            updateNotificationOpenValue()
        }
        cdf.show(supportFragmentManager, ChooserDialogFragment.TAG)
    }

    private fun showThingAnimationChooser(creation: Boolean) {
        val preferences = ThingAnimationPreferences
        val cdf = ChooserDialogFragment()
        cdf.setAccentBackground(App.defaultAccentBackground)
        cdf.setShouldShowMore(false)
        cdf.setTitle(getString(if (creation) R.string.settings_create_animation_style
            else R.string.settings_swipe_complete_animation))
        cdf.setItems(thingAnimationItems(creation))
        cdf.setInitialIndex(if (creation) preferences.creation(this) else preferences.swipe(this))
        cdf.setConfirmListener {
            mPreferences!!.edit().putInt(if (creation) preferences.CREATE_KEY else preferences.SWIPE_KEY,
                cdf.getPickedIndex()).apply()
            updateThingAnimationValues()
        }
        cdf.show(supportFragmentManager, ChooserDialogFragment.TAG)
    }

    private fun updateThingAnimationValues() {
        val preferences = ThingAnimationPreferences
        f<TextView>(R.id.tv_create_animation_value).text = thingAnimationItems(true)[preferences.creation(this)]
        f<TextView>(R.id.tv_swipe_complete_animation_value).text = thingAnimationItems(false)[preferences.swipe(this)]
    }

    private fun dialogParticleAnimationItems(): MutableList<String?> = mutableListOf(
        getString(R.string.dialog_particle_animation_none),
        getString(R.string.dialog_particle_animation_show_only),
        getString(R.string.dialog_particle_animation_dismiss_only),
        getString(R.string.dialog_particle_animation_both)
    )

    private fun showDialogParticleAnimationChooser() {
        val cdf = ChooserDialogFragment()
        cdf.setAccentBackground(App.defaultAccentBackground)
        cdf.setShouldShowMore(false)
        cdf.setTitle(getString(R.string.settings_dialog_particle_animation))
        cdf.setItems(dialogParticleAnimationItems())
        cdf.setInitialIndex(
            mPreferences!!.getInt(
                Def.Meta.KEY_DIALOG_PARTICLE_ANIMATION,
                BaseDialogFragment.PARTICLE_ANIMATION_DEFAULT
            )
        )
        cdf.setConfirmListener {
            // 立即写入：BaseDialogFragment 在 show/dismiss 时实时读取该档位，
            // 不能等设置页退出时的统一 storeConfiguration
            mPreferences!!.edit()
                .putInt(Def.Meta.KEY_DIALOG_PARTICLE_ANIMATION, cdf.getPickedIndex())
                .apply()
            updateDialogParticleAnimationValue()
        }
        cdf.show(supportFragmentManager, ChooserDialogFragment.TAG)
    }

    private fun updateDialogParticleAnimationValue() {
        val picked = mPreferences!!.getInt(
            Def.Meta.KEY_DIALOG_PARTICLE_ANIMATION,
            BaseDialogFragment.PARTICLE_ANIMATION_DEFAULT
        )
        f<TextView>(R.id.tv_dialog_particle_animation_value).text =
            dialogParticleAnimationItems()[picked.coerceIn(0, 3)]
    }

    /**
     * 打开 FableSol 调参 Dialog。实时预览由麦克风驱动，须先拿到录音权限。
     *
     * @param scrollToExport 打开后直接滚动到「视频导出」组；导出失败通知与失败 Dialog 的
     *   「调整导出设置」入口经 [EXTRA_SHOW_FABLESOL_EXPORT] 走这条路（D107）。
     */
    private fun showFableSolTuningDialog(scrollToExport: Boolean) {
        doWithPermissionChecked(
            object : SimplePermissionCallback(this@SettingsActivity) {
                override fun onGranted() {
                    val df = if (scrollToExport) {
                        FableSolTuningDialogFragment
                            .newInstanceScrolledToExport()
                    } else {
                        FableSolTuningDialogFragment()
                    }
                    df.show(
                        supportFragmentManager,
                        FableSolTuningDialogFragment.TAG
                    )
                }
            },
            Def.Communication.REQUEST_PERMISSION_RECORD_AUDIO,
            Manifest.permission.RECORD_AUDIO
        )
    }

    /**
     * Detail Autoplay 四档选择。与语言项一致，确认后**立即**落盘，不走 [saveSettings] 的批量
     * 路径——那条路径只在退出设置页时跑，而详情页可能在设置页之前就被打开着。见 ADR-0017。
     */
    private fun showChooseDetailAutoplayModeDialog() {
        val cdf = ChooserDialogFragment()
        cdf.setAccentBackground(App.defaultAccentBackground)
        cdf.setTitle(getString(R.string.detail_autoplay_title))
        cdf.setShouldShowMore(false)
        val items: MutableList<String?> = DetailAutoplayMode.ALL_MODES
            .map { getString(DetailAutoplayMode.labelResOf(it)) as String? }
            .toMutableList()
        cdf.setItems(items)
        // 档位值即选项索引（DetailAutoplayMode.ALL_MODES 按值升序），无需来回换算。
        val initialIndex: Int = DetailAutoplayMode.current()
        cdf.setInitialIndex(initialIndex)
        cdf.setConfirmListener(View.OnClickListener {
            val picked: Int = DetailAutoplayMode.fromValue(cdf.getPickedIndex())
            if (picked == initialIndex) {
                return@OnClickListener
            }
            FrequentSettings.put(Def.Meta.KEY_AUTOPLAY_DETAIL_DYNAMIC, picked)
            mPreferences!!.edit().putInt(Def.Meta.KEY_AUTOPLAY_DETAIL_DYNAMIC, picked).apply()
            updateAutoplayDetailDynamicValue()
        })
        cdf.show(supportFragmentManager, ChooserDialogFragment.TAG)
    }

    private fun updateAutoplayDetailDynamicValue() {
        f<TextView>(R.id.tv_autoplay_detail_dynamic_value).text =
            getString(DetailAutoplayMode.labelResOf(DetailAutoplayMode.current()))
    }

    private fun updateDoingDigitStyleValue() {
        val id = mPreferences!!.getString(Def.Meta.KEY_DOING_DIGIT_STYLE, "poppins")
        val label = DoingDigitStyleDialogFragment.STYLES
            .firstOrNull { it.first == id }?.second ?: "Poppins"
        f<TextView>(R.id.tv_doing_digit_style_value).text = label
    }

    private fun updateUiAppearanceMode() {
        val followSystem = mCbFollowSystemDarkMode!!.isChecked
        mRlForceDarkModeAsBt!!.visibility = if (followSystem) View.GONE else View.VISIBLE
    }

    private fun persistAppearanceModeAndApply() {
        updateUiAppearanceMode()
        storeConfiguration(false)
        AppearanceUtil.applyDefaultNightMode()
    }

    private fun setRingtoneEvents() {
        for (i in 0 until 4) {
            val j = i
            mLlsRingtone!![j]!!.setOnClickListener {
                if (sRingtoneTitleList == null) {
                    val ldf: LoadingDialogFragment = createLoadingDialog(
                        R.string.please_wait, R.string.ringtone_loading
                    )
                    ldf.show(supportFragmentManager, LoadingDialogFragment.TAG)
                    initSystemRingtoneList(ldf, j)
                } else {
                    showRingtoneDialog(j)
                }
            }
        }
    }

    private fun showRingtoneDialog(index: Int) {
        if (mCdfsRingtone!![index] == null) {
            initRingtoneFragment(index)
        }
        mCdfsRingtone!![index]!!.show(supportFragmentManager, ChooserDialogFragment.TAG)
    }

    private fun setDataEvents() {
        f<View>(R.id.rl_auto_save_edits_as_bt).setOnClickListener {
            val cdf = ChooserDialogFragment()
            cdf.setAccentBackground(App.defaultAccentBackground)
            cdf.setTitle(getString(R.string.auto_save_edits_title))
            val items: MutableList<String?> = mutableListOf(
                getString(R.string.enable), getString(R.string.disable)
            )
            cdf.setItems(items)
            cdf.setShouldShowMore(false)
            cdf.setInitialIndex(if (mAutoSaveEdits) 0 else 1)
            cdf.setConfirmListener {
                val picked = cdf.getPickedIndex()
                mAutoSaveEdits = picked == 0
                mTvASE!!.setText(if (mAutoSaveEdits) R.string.enabled else R.string.disabled)
            }
            cdf.show(supportFragmentManager, ChooserDialogFragment.TAG)
        }
        f<View>(R.id.iv_auto_save_edits_help_as_bt).setOnClickListener {
            createAlertDialog(
                false, R.string.auto_save_edits_title, R.string.auto_save_edits_help_info,
                R.string.act_get_it
            ).show(supportFragmentManager, AlertDialogFragment.TAG)
        }

        f<View>(R.id.tv_backup_as_bt).setOnClickListener {
            showBackupDialog()
        }
        f<View>(R.id.ll_import_thing_file_as_bt).setOnClickListener {
            startChooseThingFile()
        }
        setTapTransferSimulateEvents()
        TapDiagnosticsDialog.bind(f<View>(R.id.ll_tap_transfer_diagnostics_as_bt), this)
        f<View>(R.id.ll_restore_as_bt).setOnClickListener {
            showRestoreDialog()
        }
    }

    private fun setPrivacyEvents() {
        f<View>(R.id.ll_set_password_as_bt).setOnClickListener {
            val passwordBefore: String? = mPreferences!!.getString(Def.Meta.KEY_PRIVATE_PASSWORD, null)
            if (passwordBefore == null) {
                beginSetPassword()
            } else {
                beginChangePassword(passwordBefore)
            }
        }

        mRlFgprtAsBt!!.setOnClickListener {
            val toUseFingerprint: Boolean = !mCbFgprt!!.isChecked
            if (!toUseFingerprint) {
                val pldf = PatternLockDialogFragment()
                pldf.setValidateTitle(getString(R.string.use_fingerprint))
                pldf.setCorrectPassword(
                    mPreferences!!.getString(Def.Meta.KEY_PRIVATE_PASSWORD, null)
                )
                pldf.setAuthenticationCallback(object : AuthenticationHelper.AuthenticationCallback {
                    override fun onAuthenticated() {
                        mCbFgprt!!.isChecked = false
                    }

                    override fun onCancel() {}
                })
                pldf.setAccentBackground(App.defaultAccentBackground)
                pldf.setType(PatternLockDialogFragment.TYPE_VALIDATE)
                pldf.show(supportFragmentManager, PatternLockDialogFragment.TAG)
            } else {
                mCbFgprt!!.isChecked = true
            }
        }
    }

    private fun beginSetPassword() {
        val pldf = PatternLockDialogFragment()
        pldf.setType(PatternLockDialogFragment.TYPE_SET)
        pldf.setAccentBackground(App.defaultAccentBackground)
        pldf.setPasswordSetDoneListener {
            mPreferences!!.edit()
                .putString(Def.Meta.KEY_PRIVATE_PASSWORD, pldf.getPassword()).apply()
            initUiPrivacy()
        }
        pldf.show(supportFragmentManager, PatternLockDialogFragment.TAG)
    }

    private fun beginChangePassword(passwordBefore: String) {
        val pldf = PatternLockDialogFragment()
        pldf.setType(PatternLockDialogFragment.TYPE_VALIDATE)
        pldf.setAccentBackground(App.defaultAccentBackground)
        pldf.setCorrectPassword(passwordBefore)
        pldf.setValidateTitle(getString(R.string.change_app_password))
        pldf.setAuthenticationCallback(object : AuthenticationHelper.AuthenticationCallback {
            override fun onAuthenticated() {
                beginSetPassword()
            }

            override fun onCancel() {}
        })
        pldf.show(supportFragmentManager, PatternLockDialogFragment.TAG)
    }

    private fun setStartDoingEvents() {
        f<View>(R.id.ll_auto_start_doing_as_bt).setOnClickListener {
            showAutoStartDoingDialog()
        }

        for (i in mLlASDTimes!!.indices) {
            val index = i
            mLlASDTimes!![i]!!.setOnClickListener {
                showAutoStartDoingTimeDialog(index)
            }
        }

        f<View>(R.id.rl_auto_strict_mode_as_bt).setOnClickListener {
            showAutoStrictModeDialog()
        }
        f<View>(R.id.iv_auto_strict_mode_help_as_bt).setOnClickListener {
            val adf: AlertDialogFragment = createAlertDialog(
                false, R.string.doing_alert_first_strict_mode_title,
                R.string.auto_strict_mode_help_content, R.string.act_get_it
            )
            adf.show(supportFragmentManager, AlertDialogFragment.TAG)
        }
    }

    private fun showAutoStartDoingTimeDialog(index: Int) {
        val cdf = ChooserDialogFragment()
        cdf.setAccentBackground(App.defaultAccentBackground)
        cdf.setShouldShowMore(false)
        @StringRes val titleRes = if (index == 0)
            R.string.auto_start_doing_time_reminder_title
        else R.string.auto_start_doing_time_habit_title
        cdf.setTitle(getString(titleRes))
        cdf.setItems(ThingDoingHelper.getStartDoingTimeItems(this).toMutableList())
        cdf.setInitialIndex(mASDTimesPicked[index])
        cdf.setConfirmListener {
            val picked = cdf.getPickedIndex()
            mASDTimesPicked[index] = picked
            val items: List<String?> = ThingDoingHelper.getStartDoingTimeItems(applicationContext)
            mTvASDTimes!![index]!!.text = items[picked]
        }
        cdf.show(supportFragmentManager, ChooserDialogFragment.TAG)
    }

    private fun showAutoStartDoingDialog() {
        val cdf: ChooserDialogFragment = createChooserDialogForStartDoing()
        cdf.setTitle(getString(R.string.auto_start_doing_title))
        cdf.setInitialIndex(mASDPicked)
        cdf.setConfirmListener {
            mASDPicked = cdf.getPickedIndex()
            val states: Array<String> = resources.getStringArray(R.array.auto_start_doing_states)
            mTvASD!!.text = states[mASDPicked]
            enableOrDisableASDTimesUi()
        }
        cdf.show(supportFragmentManager, ChooserDialogFragment.TAG)
    }

    private fun showAutoStrictModeDialog() {
        val cdf: ChooserDialogFragment = createChooserDialogForStartDoing()
        cdf.setTitle(getString(R.string.auto_strict_mode_title))
        cdf.setInitialIndex(mASMPicked)
        cdf.setConfirmListener {
            val states: Array<String> = resources.getStringArray(R.array.auto_start_doing_states)
            mASMPicked = cdf.getPickedIndex()
            mTvASM!!.text = states[mASMPicked]
        }
        cdf.show(supportFragmentManager, ChooserDialogFragment.TAG)
    }

    private fun createChooserDialogForStartDoing(): ChooserDialogFragment {
        val cdf = ChooserDialogFragment()
        cdf.setAccentBackground(App.defaultAccentBackground)
        cdf.setShouldShowMore(false)
        val options: Array<String> = resources.getStringArray(R.array.auto_start_doing_options)
        cdf.setItems(options.toMutableList() as MutableList<String?>)
        return cdf
    }

    private fun setAdvancedEvents() {
        setQuickCreateEvents()
        f<View>(R.id.rl_speech_settings_as_bt).setOnClickListener {
            startActivity(Intent(this, SpeechSettingsActivity::class.java))
        }

        f<View>(R.id.rl_close_notification_later_as_bt).setOnClickListener {
            mCbCloseNotificationLater!!.isChecked = !mCbCloseNotificationLater!!.isChecked
        }
        f<View>(R.id.rl_ongoing_lockscreen_as_bt).setOnClickListener {
            val ongoingLockscreen: Boolean = !mCbOngoingLockscreen!!.isChecked
            mCbOngoingLockscreen!!.isChecked = ongoingLockscreen
            FrequentSettings.put(Def.Meta.KEY_ONGOING_LOCKSCREEN, ongoingLockscreen)
            SystemNotificationUtil.tryToCreateThingOngoingNotification(App.getApp())
        }

        f<View>(R.id.ll_daily_todo_as_bt).setOnClickListener {
            showDailyTodoFragment()
        }
        f<View>(R.id.iv_daily_todo_help_as_bt).setOnClickListener {
            val adf: AlertDialogFragment = createAlertDialog(
                false, R.string.create_daily_todo_automatically,
                R.string.create_daily_todo_help_info, R.string.act_get_it
            )
            if (!LocaleUtil.isChinese(this)) adf.setContent(getString(R.string.create_daily_todo_help_info,
                LocalizedText.dailyTodoTitle(this)))
            adf.show(supportFragmentManager, AlertDialogFragment.TAG)
        }

        f<View>(R.id.ll_advanced_auto_notify_as_bt).setOnClickListener {
            if (mCdfAN == null) {
                initAutoNotifyFragment()
            }
            mCdfAN!!.show(supportFragmentManager, ChooserDialogFragment.TAG)
        }
        f<View>(R.id.iv_auto_notify_help_as_bt).setOnClickListener {
            val adf: AlertDialogFragment = createAlertDialog(
                false, R.string.auto_notify, R.string.auto_notify_help_info, R.string.act_get_it
            )
            adf.show(supportFragmentManager, AlertDialogFragment.TAG)
        }
    }

    private fun showDailyTodoFragment() {
        val cdf = ChooserDialogFragment()
        cdf.setAccentBackground(App.defaultAccentBackground)
        cdf.setShouldShowMore(false)
        cdf.setTitle(getString(R.string.daily_todo_set_time_title))
        cdf.setItems(sDTItems)
        cdf.setInitialIndex(mDTPicked)
        cdf.setConfirmListener {
            mDTPicked = cdf.getPickedIndex()
            updateUiDailyTodo()
        }
        cdf.show(supportFragmentManager, ChooserDialogFragment.TAG)
    }

    private fun setQuickCreateEvents() {
        f<View>(R.id.rl_quick_create_as_bt).setOnClickListener {
            mCbQuickCreate!!.toggle()
        }

        mCbQuickCreate!!.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    && ContextCompat.checkSelfPermission(
                        this@SettingsActivity, Manifest.permission.POST_NOTIFICATIONS
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    doWithPermissionChecked(
                        object : SimplePermissionCallback(this@SettingsActivity) {
                            override fun onGranted() {
                                SystemNotificationUtil.createQuickCreateNotification(App.getApp())
                            }
                            override fun onDenied() {
                                super.onDenied()
                                mCbQuickCreate!!.isChecked = false
                            }
                        },
                        Def.Communication.REQUEST_PERMISSION_NOTIFICATION,
                        Manifest.permission.POST_NOTIFICATIONS
                    )
                    return@setOnCheckedChangeListener
                }
                SystemNotificationUtil.createQuickCreateNotification(App.getApp())
            } else {
                NotificationManagerCompat.from(App.getApp()!!).cancel(Def.Meta.ONGOING_NOTIFICATION_ID)
            }
        }
    }

    private fun showChangeDrawerHeaderDialog() {
        val todf = ThreeOptionsDialogFragment()
        todf.setStartAction(
            R.drawable.act_default_drawer_header, R.string.default_drawer_header
        ) {
            mTvDrawerHeader!!.textSize = 14f
            mTvDrawerHeader!!.setText(R.string.default_drawer_header)
            mDrawerHeaderCrop = DrawerHeaderImageCrop.default()
            todf.dismiss()
        }
        todf.setMiddleAction(
            R.drawable.act_select_image_as_drawer_header, R.string.settings_drawer_header_choose_image
        ) {
            todf.dismiss()
            startChooseImageAsDrawerHeader()
        }
        // "Adjust crop" only when a custom image is set.
        if (currentDrawerHeaderPath() != null) {
            todf.setEndAction(
                R.drawable.act_adjust_drawer_header, R.string.settings_drawer_header_adjust_crop
            ) {
                todf.dismiss()
                showDrawerHeaderCropEditor()
            }
        }
        todf.show(supportFragmentManager, ThreeOptionsDialogFragment.TAG)
    }

    private fun startChooseImageAsDrawerHeader() {
        val intent = Intent(Intent.ACTION_GET_CONTENT)
        intent.setType("image/*")
        startActivityForResult(
            Intent.createChooser(intent, getString(R.string.act_choose_image_as_drawer_header)),
            Def.Communication.REQUEST_CHOOSE_IMAGE_FILE
        )
    }

    private fun onDrawerHeaderImagePicked(pathName: String) {
        mTvDrawerHeader!!.textSize = 12f
        mTvDrawerHeader!!.text = pathName
        // A newly chosen image starts from a default 16:9 crop.
        mDrawerHeaderCrop = DrawerHeaderImageCrop.default()
        showDrawerHeaderCropEditor()
    }

    private fun currentDrawerHeaderPath(): String? {
        val tv = mTvDrawerHeader ?: return null
        val str = tv.text.toString()
        return if (str == getString(R.string.default_drawer_header)) null else str
    }

    private fun showDrawerHeaderCropEditor() {
        if (currentDrawerHeaderPath() == null) return
        (supportFragmentManager.findFragmentByTag(MediaCropAppearanceDialogFragment.TAG)
                as? DialogFragment)?.dismissAllowingStateLoss()
        MediaCropAppearanceDialogFragment.newInstance(
            MediaCropAppearanceDialogFragment.REQUEST_DRAWER_HEADER
        ).show(supportFragmentManager, MediaCropAppearanceDialogFragment.TAG)
    }

    override fun getMediaCropAppearanceDialogWidthPx(
        fragment: MediaCropAppearanceDialogFragment,
        requestKey: String,
        position: Int
    ): Int {
        if (requestKey == MediaCropAppearanceDialogFragment.REQUEST_DOING_BACKGROUND) {
            return doingBackgroundSettings.dialogWidth()
        }
        if (requestKey != MediaCropAppearanceDialogFragment.REQUEST_DRAWER_HEADER) {
            return ViewGroup.LayoutParams.WRAP_CONTENT
        }
        val screenWidth = DisplayUtil.getScreenSize(this).x
        val maxWidth = resources.getDimensionPixelSize(R.dimen.thing_card_appearance_max_width)
        val horizontalInset = (resources.displayMetrics.density * 32).toInt()
        return min(max(1, screenWidth - horizontalInset), maxWidth)
    }

    override fun createMediaCropAppearanceDialogContent(
        fragment: MediaCropAppearanceDialogFragment,
        requestKey: String,
        position: Int
    ): MediaCropAppearanceDialogFragment.Content? {
        if (requestKey == MediaCropAppearanceDialogFragment.REQUEST_DOING_BACKGROUND) {
            return doingBackgroundSettings.createContent(fragment)
        }
        if (requestKey != MediaCropAppearanceDialogFragment.REQUEST_DRAWER_HEADER) return null
        val path = currentDrawerHeaderPath() ?: return null

        val density = resources.displayMetrics.density
        val dialogWidth = getMediaCropAppearanceDialogWidthPx(fragment, requestKey, position)
        val contentHorizontalMargin = resources.getDimensionPixelSize(
            R.dimen.app_chrome_dialog_title_margin_horizontal
        )
        val contentWidth = max(1, dialogWidth - contentHorizontalMargin * 2)
        val screenHeight = DisplayUtil.getScreenSize(this).y
        val bitmap = BitmapUtil.decodeFileWithRequiredSize(
            path, contentWidth, (screenHeight * 0.52f).toInt()
        ) ?: return null

        val accent = App.defaultAccentBackground
        val crop = mDrawerHeaderCrop.normalized()

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.clipChildren = false
        root.clipToPadding = false
        root.setBackgroundResource(R.drawable.bg_app_chrome_surface_elevated_rounded)

        val title = TextView(this)
        title.setText(R.string.settings_change_drawer_header)
        BackgroundUtil.applyTextBackground(title, accent)
        title.setTextSize(
            TypedValue.COMPLEX_UNIT_PX,
            resources.getDimension(R.dimen.app_chrome_dialog_title_text_size)
        )
        title.setTypeface(title.typeface, Typeface.BOLD)
        title.includeFontPadding = false
        root.addView(
            title,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(
                    contentHorizontalMargin,
                    resources.getDimensionPixelSize(R.dimen.app_chrome_dialog_title_margin_top),
                    contentHorizontalMargin,
                    0
                )
            }
        )

        val cropEditorView = ThingCardCropEditorView(this)
        cropEditorView.setCropBitmap(bitmap, crop.ratio, crop.centerX, crop.centerY, crop.scale)
        cropEditorView.setOnTouchListener { v, _ ->
            v.parent?.requestDisallowInterceptTouchEvent(true)
            false
        }
        val rawHeight = (contentWidth * bitmap.height.toDouble() / max(1, bitmap.width).toDouble()).toInt()
        val previewHeight = max(
            (density * 160).toInt(),
            min((screenHeight * 0.52f).toInt(), rawHeight)
        )
        root.addView(
            cropEditorView,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, previewHeight).apply {
                setMargins(contentHorizontalMargin, (density * 6).toInt(), contentHorizontalMargin, 0)
            }
        )

        val ratioLabel = TextView(this)
        ratioLabel.setText(R.string.drawer_header_ratio)
        ratioLabel.setTextColor(ContextCompat.getColor(this, R.color.app_chrome_on_surface_hint))
        ratioLabel.textSize = 13f
        root.addView(
            ratioLabel,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (density * 22).toInt()
            ).apply {
                setMargins(contentHorizontalMargin, (density * 6).toInt(), contentHorizontalMargin, 0)
            }
        )

        // 统一的比例滑条：档位 + 对数映射 + snapping 全部封装在 RatioSlider 内。
        val ratioSlider = RatioSlider(this)
        ratioSlider.setAccentBackground(
            accent, ContextCompat.getColor(this, R.color.app_chrome_on_surface_hint)
        )
        ratioSlider.setRange(DrawerHeaderImageCrop.MIN_RATIO, DrawerHeaderImageCrop.MAX_RATIO)
        ratioSlider.setRatio(DrawerHeaderImageCrop.normalizeRatio(crop.ratio))
        ratioSlider.onRatioChanged = { snapped ->
            cropEditorView.setTargetAspectRatio(snapped)
        }
        root.addView(
            ratioSlider,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (density * 52).toInt()
            ).apply {
                setMargins(contentHorizontalMargin, 0, contentHorizontalMargin, 0)
            }
        )

        val buttons = LinearLayout(this)
        buttons.gravity = Gravity.END or Gravity.CENTER_VERTICAL
        buttons.orientation = LinearLayout.HORIZONTAL
        buttons.addView(createDrawerHeaderAppearanceButton(R.string.cancel, false) {
            fragment.dismiss()
        })
        buttons.addView(createDrawerHeaderAppearanceButton(R.string.confirm, true) {
            mDrawerHeaderCrop = DrawerHeaderImageCrop(
                ratio = cropEditorView.getTargetAspectRatio(),
                centerX = cropEditorView.getCropCenterX(),
                centerY = cropEditorView.getCropCenterY(),
                scale = cropEditorView.getCropUserScale()
            ).normalized()
            fragment.dismiss()
        })
        root.addView(
            buttons,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(
                    resources.getDimensionPixelSize(R.dimen.app_chrome_dialog_action_row_margin_horizontal),
                    resources.getDimensionPixelSize(R.dimen.app_chrome_dialog_action_row_margin_top),
                    resources.getDimensionPixelSize(R.dimen.app_chrome_dialog_action_row_margin_horizontal),
                    resources.getDimensionPixelSize(R.dimen.app_chrome_dialog_action_row_margin_bottom)
                )
            }
        )

        return MediaCropAppearanceDialogFragment.Content(root)
    }

    private fun createDrawerHeaderAppearanceButton(
        @StringRes textRes: Int,
        useAccent: Boolean,
        onClick: () -> Unit
    ): TextView {
        val button = TextView(this)
        button.setText(textRes)
        button.setTextColor(
            if (useAccent) App.defaultAccentBackground.color
            else ContextCompat.getColor(this, R.color.app_chrome_dialog_cancel)
        )
        button.gravity = Gravity.CENTER
        button.includeFontPadding = false
        button.setAllCaps(true)
        button.setBackgroundResource(R.drawable.selectable_item_background)
        val hPad = (resources.displayMetrics.density * 16).toInt()
        button.setPadding(hPad, 0, hPad, 0)
        button.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            resources.getDimensionPixelSize(R.dimen.app_chrome_dialog_action_button_height)
        ).apply {
            marginStart = (resources.displayMetrics.density * 8).toInt()
        }
        button.setOnClickListener { onClick() }
        return button
    }

    private fun showChooseLanguageDialog() {
        val cdf = ChooserDialogFragment()
        cdf.setAccentBackground(App.defaultAccentBackground)
        cdf.setTitle(getString(R.string.change_app_language))
        cdf.setShouldShowMore(false)
        val resources: Resources = resources
        val languages: Array<String> = resources.getStringArray(R.array.languages)
        val languageCodes: Array<String> = resources.getStringArray(R.array.language_codes)
        cdf.setItems(languages.toMutableList() as MutableList<String?>)

        val currentLanguageCode: String = FrequentSettings.getString(
            Def.Meta.KEY_LANGUAGE_CODE, LocaleUtil.LANGUAGE_CODE_FOLLOW_SYSTEM + "_"
        )!!
        var index = 0
        for (i in languageCodes.indices) {
            if (LocaleUtil.sameLanguageCode(languageCodes[i], currentLanguageCode)) {
                index = i
                break
            }
        }
        val initialIndex = index
        cdf.setInitialIndex(initialIndex)
        cdf.setConfirmListener(View.OnClickListener {
            val pickedIndex = cdf.getPickedIndex()
            if (pickedIndex == initialIndex) {
                return@OnClickListener
            }
            val context: Context = this@SettingsActivity
            val newLanguageCode: String = languageCodes[pickedIndex]
            FrequentSettings.put(Def.Meta.KEY_LANGUAGE_CODE, newLanguageCode)
            @SuppressLint("ApplySharedPref")
            mPreferences!!.edit().putString(Def.Meta.KEY_LANGUAGE_CODE, newLanguageCode).commit()
            LocaleUtil.applyStoredLanguageToAppCompat(context)
            if (App.getDoingThingId() != -1L) {
                Toast.makeText(context, R.string.doing_failed_change_language, Toast.LENGTH_LONG).show()
                DoingService.sStopReason = DoingRecord.STOP_REASON_CANCEL_OTHER
                stopService(Intent(context, DoingService::class.java))
            }
            App.killMeAndRestart(context, null, 0)

            val intent = Intent(context, LocaleChangeReceiver::class.java)
            intent.setAction(Def.Communication.BROADCAST_ACTION_RESP_LOCALE_CHANGE)
            val pendingIntent: PendingIntent = PendingIntent.getBroadcast(
                context, 0, intent,
                PendingIntent.FLAG_CANCEL_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val am: AlarmManager = context.getSystemService(ALARM_SERVICE) as AlarmManager
            AlarmHelper.setExactAllowWhileIdleSafe(
                am, System.currentTimeMillis() + 1600, pendingIntent
            )
        })
        cdf.show(supportFragmentManager, ChooserDialogFragment.TAG)
    }

    private fun showBackupDialog() {
        val adf: AlertDialogFragment = createAlertDialog(
            true, R.string.backup, R.string.backup_content
        )
        adf.setConfirmText(getString(R.string.backup_start))
        adf.setConfirmListener(object : AlertDialogFragment.ConfirmListener {
            override fun onConfirm() {
                authenticateToBackup()
            }
        })
        adf.show(supportFragmentManager, AlertDialogFragment.TAG)
    }

    private fun authenticateToBackup() {
        val password: String? = mPreferences!!.getString(Def.Meta.KEY_PRIVATE_PASSWORD, null)
        AuthenticationHelper.authenticate(
            this, App.defaultAccentBackground, getString(R.string.backup_start), password,
            object : AuthenticationHelper.AuthenticationCallback {
                override fun onAuthenticated() {
                    startCreateBackupFile()
                }

                override fun onCancel() {}
            }
        )
    }

    /**
     * 调试包里的「碰一碰模拟」（决策 2026-09-24「开发阶段用调试包里的模拟开关代替真的贴」）。
     * 即时生效，不跟随设置页的保存：它只影响下一次打开分享界面或进入接收状态。
     */
    private fun setTapTransferSimulateEvents() {
        if (!BuildConfig.DEBUG) {
            return
        }
        val row = f<View>(R.id.rl_tap_transfer_simulate_as_bt)
        val checkBox = f<CheckBox>(R.id.cb_tap_transfer_simulate)
        row.visibility = View.VISIBLE
        // 与整页其他勾选框同一种强调色样式（见 applyGradientCheckBoxes）
        BackgroundUtil.applyCheckboxAccent(
            checkBox, App.defaultAccentBackground,
            footprintDp = BackgroundUtil.CHECKBOX_LABEL_ROW_FOOTPRINT_DP,
            uncheckedGradient = true
        )
        checkBox.isChecked = TapTransfer.isSimulationEnabled(this)
        row.setOnClickListener {
            checkBox.isChecked = !checkBox.isChecked
            TapTransfer.setSimulationEnabled(this, checkBox.isChecked)
        }
    }

    /**
     * 记事文件用的是自定义扩展名，系统的 MimeTypeMap 认不出，所以选择器不能按具体
     * MIME 过滤（那样文件会被灰掉选不中），只能开成 * / * 由用户自己找。
     * 选中之后交给 ThingFileImportActivity 校验，不是记事文件会明确提示。
     */
    private fun startChooseThingFile() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
        intent.addCategory(Intent.CATEGORY_OPENABLE)
        intent.setType("*/*")
        startActivityForResult(intent, Def.Communication.REQUEST_CHOOSE_THING_FILE)
    }

    private fun startCreateBackupFile() {
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT)
        intent.setType("*/*")
        val timeStr: String = ZonedDateTime.now().format(
            DateTimeFormatter.ofPattern("yyyyMMddHHmmss")
        )
        intent.putExtra(Intent.EXTRA_TITLE, "ED_backup_$timeStr.bak")
        startActivityForResult(intent, Def.Communication.REQUEST_CREATE_BACKUP_FILE)
    }

    private fun showBackupLoadingDialog() {
        if (mLdfBackup == null) {
            mLdfBackup = createLoadingDialog(
                R.string.backup_loading_title, R.string.backup_loading_content
            )
        }
        mLdfBackup!!.show(supportFragmentManager, LoadingDialogFragment.TAG)
    }

    private fun showRestoreDialog() {
        val adf: AlertDialogFragment = createAlertDialog(
            true, R.string.restore, R.string.restore_content
        )
        adf.setConfirmText(getString(R.string.restore_choose_backup_file))
        adf.setConfirmListener(object : AlertDialogFragment.ConfirmListener {
            override fun onConfirm() {
                authenticateToRestore()
            }
        })
        adf.show(supportFragmentManager, AlertDialogFragment.TAG)
    }

    private fun authenticateToRestore() {
        val password: String? = mPreferences!!.getString(Def.Meta.KEY_PRIVATE_PASSWORD, null)
        AuthenticationHelper.authenticate(
            this, App.defaultAccentBackground, getString(R.string.restore_choose_backup_file), password,
            object : AuthenticationHelper.AuthenticationCallback {
                override fun onAuthenticated() {
                    startChooseBackupFile()
                }

                override fun onCancel() {}
            }
        )
    }

    private fun startChooseBackupFile() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
        intent.setType("*/*")
        startActivityForResult(
            Intent.createChooser(intent, getString(R.string.restore_choose_backup_file)),
            Def.Communication.REQUEST_CHOOSE_BACKUP_FILE
        )
    }

    private fun startToRestore(uri: Uri) {
        showRestoreLoadingDialog()
        RestoreTask().execute(uri)
    }

    private fun showRestoreLoadingDialog() {
        if (mLdfRestore == null) {
            mLdfRestore = createLoadingDialog(
                R.string.restore_loading_title, R.string.restore_loading_content
            )
        }
        mLdfRestore!!.show(supportFragmentManager, LoadingDialogFragment.TAG)
    }

    private fun initRingtoneFragment(index: Int) {
        mCdfsRingtone!![index] = ChooserDialogFragment()
        val cdf: ChooserDialogFragment = mCdfsRingtone!![index]!!
        cdf.setAccentBackground(App.defaultAccentBackground)
        cdf.setTitle(getString(R.string.chooser_ringtone))
        cdf.setItems(sRingtoneTitleList)
        cdf.setInitialIndex(sRingtoneUriList!!.indexOf(mChosenRingtoneUris!![index]))
        cdf.setShouldOverScroll(true)
        cdf.setConfirmListener {
            val pickedIndex = cdf.getPickedIndex()
            mTvsRingtone!![index]!!.text = sRingtoneTitleList!![pickedIndex]
            cdf.setInitialIndex(pickedIndex)
            mChosenRingtoneUris!![index] = sRingtoneUriList!![pickedIndex]
            mChosenRingtoneTitles!![index] = sRingtoneTitleList!![pickedIndex]
        }
        cdf.setMoreListener {
            mChoosingIndex = index
            startChooseRingtoneFromStorage()
        }
        cdf.setOnItemClickListener(View.OnClickListener {
            if (mPlayingRingtone != null) {
                mPlayingRingtone!!.stop()
            }

            val pickedIndex = cdf.getPickedIndex()
            if (pickedIndex == -1) {
                throw IllegalStateException(
                    "user picked a ringtone but getPickedIndex returned -1"
                )
            }
            var uri: Uri = sRingtoneUriList!![pickedIndex]
            val context: Context = this@SettingsActivity
            if (isFileRingtone(mRingtoneManager!!, uri)) {
                val pathName: String =
                    UriPathConverter.getLocalPathName(context, uri) ?: return@OnClickListener
                uri = FileProvider.getUriForFile(
                    context, "com.ywwynm.everythingdone", File(pathName)
                )
            }
            val ringtone: Ringtone = RingtoneManager.getRingtone(context, uri)!!
            ringtone.play()
            mPlayingRingtone = ringtone
        })
        cdf.setOnDismissListener(object : ChooserDialogFragment.OnDismissListener {
            override fun onDismiss() {
                if (mPlayingRingtone != null) {
                    mPlayingRingtone!!.stop()
                }
            }
        })
    }

    private fun startChooseRingtoneFromStorage() {
        val intent = Intent(Intent.ACTION_GET_CONTENT)
        intent.setType("audio/*")
        startActivityForResult(
            Intent.createChooser(intent, getString(R.string.chooser_ringtone)),
            Def.Communication.REQUEST_CHOOSE_AUDIO_FILE
        )
    }

    private fun initAutoNotifyFragment() {
        mCdfAN = ChooserDialogFragment()
        mCdfAN!!.setAccentBackground(App.defaultAccentBackground)
        mCdfAN!!.setShouldShowMore(false)
        mCdfAN!!.setTitle(getString(R.string.auto_notify_set_time))
        mCdfAN!!.setItems(sANItems)
        mCdfAN!!.setInitialIndex(mANPicked)
        mCdfAN!!.setConfirmListener {
            mANPicked = mCdfAN!!.getPickedIndex()
            updateUiAutoNotifyRingtone()
        }
    }

    private fun storeConfiguration(requestNotificationPermission: Boolean = true) {
        val editor: SharedPreferences.Editor = mPreferences!!.edit()

        val headerBefore: String = mPreferences!!.getString(
            Def.Meta.KEY_DRAWER_HEADER, DEFAULT_DRAWER_HEADER
        )!!
        var header: String = DEFAULT_DRAWER_HEADER
        val str: String = mTvDrawerHeader!!.text.toString()
        if (str != getString(R.string.default_drawer_header)) {
            header = str
        }
        editor.putString(Def.Meta.KEY_DRAWER_HEADER, header)
        val cropBefore: String? = mPreferences!!.getString(Def.Meta.KEY_DRAWER_HEADER_CROP, null)
        val cropJson: String = if (header == DEFAULT_DRAWER_HEADER) {
            DrawerHeaderImageCrop.DEFAULT_JSON
        } else {
            mDrawerHeaderCrop.normalized().toJson()
        }
        editor.putString(Def.Meta.KEY_DRAWER_HEADER_CROP, cropJson)
        if (headerBefore != header || cropBefore != cropJson) {
            setResult(Def.Communication.RESULT_UPDATE_DRAWER_HEADER_DONE)
        }

        editor.putBoolean(Def.Meta.KEY_NOTICEABLE_NOTIFICATION, mCbNn!!.isChecked)

        val toggleCliOtc: Boolean = mCbToggleCli!!.isChecked
        editor.putBoolean(Def.Meta.KEY_TOGGLE_CLI_OTC, toggleCliOtc)
        FrequentSettings.put(Def.Meta.KEY_TOGGLE_CLI_OTC, toggleCliOtc)
        if (toggleCliOtc != mToggleCliOtc) {
            App.setJustNotifyAll(true)
        }

        val simpleFCli: Boolean = mCbSimpleFCli!!.isChecked
        editor.putBoolean(Def.Meta.KEY_SIMPLE_FCLI, simpleFCli)
        FrequentSettings.put(Def.Meta.KEY_SIMPLE_FCLI, simpleFCli)
        if (simpleFCli != mSimpleFCli) {
            App.setJustNotifyAll(true)
        }

        val autoLink: Boolean = mCbAutoLink!!.isChecked
        FrequentSettings.put(Def.Meta.KEY_AUTO_LINK, autoLink)
        editor.putBoolean(Def.Meta.KEY_AUTO_LINK, autoLink)

        val autoplayCoverDynamic: Boolean = mCbAutoplayCoverDynamic!!.isChecked
        FrequentSettings.put(Def.Meta.KEY_AUTOPLAY_COVER_DYNAMIC, autoplayCoverDynamic)
        editor.putBoolean(Def.Meta.KEY_AUTOPLAY_COVER_DYNAMIC, autoplayCoverDynamic)
        if (autoplayCoverDynamic != mAutoplayCoverDynamic) {
            App.setJustNotifyAll(true)
        }

        val twiceBack: Boolean = mCbTwiceBack!!.isChecked
        FrequentSettings.put(Def.Meta.KEY_TWICE_BACK, twiceBack)
        editor.putBoolean(Def.Meta.KEY_TWICE_BACK, twiceBack)

        val reselectRandomColor = mCbReselectRandomColorAfterCancel!!.isChecked
        FrequentSettings.put(Def.Meta.KEY_RESELECT_RANDOM_COLOR_AFTER_CANCEL, reselectRandomColor)
        editor.putBoolean(Def.Meta.KEY_RESELECT_RANDOM_COLOR_AFTER_CANCEL, reselectRandomColor)

        val followSystemDarkMode: Boolean = mCbFollowSystemDarkMode!!.isChecked
        FrequentSettings.put(Def.Meta.KEY_FOLLOW_SYSTEM_DARK_MODE, followSystemDarkMode)
        editor.putBoolean(Def.Meta.KEY_FOLLOW_SYSTEM_DARK_MODE, followSystemDarkMode)

        val forceDarkMode: Boolean = mCbForceDarkMode!!.isChecked
        FrequentSettings.put(Def.Meta.KEY_FORCE_DARK_MODE, forceDarkMode)
        editor.putBoolean(Def.Meta.KEY_FORCE_DARK_MODE, forceDarkMode)


        for (i in mChosenRingtoneUris!!.indices) {
            editor.putString(sKeysRingtone[i], mChosenRingtoneUris!![i]!!.toString())
        }

        FrequentSettings.put(Def.Meta.KEY_AUTO_SAVE_EDITS, mAutoSaveEdits)
        editor.putBoolean(Def.Meta.KEY_AUTO_SAVE_EDITS, mAutoSaveEdits)

        val isChecked: Boolean = mCbFgprt!!.isChecked
        if (isChecked) {
            FingerprintHelper.getInstance()!!.createFingerprintKeyForEverythingDone()
        }
        editor.putBoolean(Def.Meta.KEY_USE_FINGERPRINT, isChecked)

        editor.putInt(Def.Meta.KEY_AUTO_START_DOING, mASDPicked)
        editor.putString(
            Def.Meta.KEY_ASD_TIME_REMINDER,
            ThingDoingHelper.getStartDoingTimePickedStr(mASDTimesPicked[0], false)
        )
        editor.putString(
            Def.Meta.KEY_ASD_TIME_HABIT,
            ThingDoingHelper.getStartDoingTimePickedStr(mASDTimesPicked[1], false)
        )
        editor.putInt(Def.Meta.KEY_AUTO_STRICT_MODE, mASMPicked)

        editor.putBoolean(Def.Meta.KEY_QUICK_CREATE, mCbQuickCreate!!.isChecked)

        val closeLater: Boolean = mCbCloseNotificationLater!!.isChecked
        FrequentSettings.put(Def.Meta.KEY_CLOSE_NOTIFICATION_LATER, closeLater)
        editor.putBoolean(Def.Meta.KEY_CLOSE_NOTIFICATION_LATER, closeLater)

        val ongoingLockscreen: Boolean = mCbOngoingLockscreen!!.isChecked
        editor.putBoolean(Def.Meta.KEY_ONGOING_LOCKSCREEN, ongoingLockscreen)

        editor.putInt(Def.Meta.KEY_DAILY_TODO, mDTPicked)
        AlarmHelper.cancelDailyTodoAlarm(this)

        editor.putInt(Def.Meta.KEY_AUTO_NOTIFY, mANPicked)

        editor.apply()

        if (mDTPicked != 0) {
            AlarmHelper.tryToCreateDailyTodoAlarm(this)
        }

        val anyNotificationFeatureEnabled: Boolean = mCbNn!!.isChecked
            || mCbQuickCreate!!.isChecked
            || mCbCloseNotificationLater!!.isChecked
            || mCbOngoingLockscreen!!.isChecked
            || mANPicked != 0
        if (requestNotificationPermission && anyNotificationFeatureEnabled
            && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
        ) {
            doWithPermissionChecked(
                object : SimplePermissionCallback(this) {
                },
                Def.Communication.REQUEST_PERMISSION_NOTIFICATION,
                Manifest.permission.POST_NOTIFICATIONS
            )
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val newNightModeMask = newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK
        if (newNightModeMask != mNightModeMask) {
            mNightModeMask = newNightModeMask
            storeConfiguration(false)
            recreate()
        }
    }

    override fun finish() {
        mRingtoneManager!!.stopPreviousRingtone()
        storeConfiguration()
        super.finish()
    }

    private fun createAlertDialog(
        showCancel: Boolean, @StringRes titleRes: Int, @StringRes contentRes: Int
    ): AlertDialogFragment {
        return createAlertDialog(showCancel, titleRes, contentRes, R.string.confirm)
    }

    private fun createAlertDialog(
        showCancel: Boolean, @StringRes titleRes: Int,
        @StringRes contentRes: Int, @StringRes confirmRes: Int
    ): AlertDialogFragment {
        val adf = AlertDialogFragment()
        adf.setShowCancel(showCancel)
        adf.setTitleBackground(App.defaultAccentBackground)
        adf.setConfirmBackground(App.defaultAccentBackground)
        adf.setTitle(getString(titleRes))
        adf.setContent(getString(contentRes))
        adf.setConfirmText(getString(confirmRes))
        return adf
    }

    private fun createLoadingDialog(
        @StringRes titleRes: Int, @StringRes contentRes: Int
    ): LoadingDialogFragment {
        val ldf = LoadingDialogFragment()
        ldf.setAccentBackground(App.defaultAccentBackground)
        ldf.setTitle(getString(titleRes))
        ldf.setContent(getString(contentRes))
        return ldf
    }

    private inner class BackupTask : AsyncTask<Any?, Any?, Boolean>() {

        override fun doInBackground(vararg params: Any?): Boolean {
            return BackupHelper.backup(this@SettingsActivity, params[0] as Uri)
        }

        override fun onPostExecute(success: Boolean) {
            mLdfBackup!!.dismiss()
            val titleRes: Int
            val contentRes: Int
            if (success) {
                titleRes = R.string.backup_success_title
                contentRes = R.string.backup_success_content
                updateUiRestore()
            } else {
                titleRes = R.string.backup_failed_title
                contentRes = R.string.backup_failed_content
            }
            val adf: AlertDialogFragment = createAlertDialog(false, titleRes, contentRes)
            adf.show(supportFragmentManager, AlertDialogFragment.TAG)
        }
    }

    private inner class RestoreTask : AsyncTask<Any?, Any?, Boolean>() {

        override fun doInBackground(vararg params: Any?): Boolean {
            val thingIds: MutableList<Long> = ArrayList()
            val reminderIds: MutableList<Long> = ArrayList()
            val habitReminderIds: MutableList<Long> = ArrayList()
            val context: Context = applicationContext
            val thingDAO: ThingDAO = ThingDAO.getInstance(context)!!
            val cursor = thingDAO.getAllThingsCursor()!!
            while (cursor.moveToNext()) {
                val id = cursor.getLong(cursor.getColumnIndex(Def.Database.COLUMN_ID_THINGS))
                @Thing.Type val type = cursor.getInt(cursor.getColumnIndex(Def.Database.COLUMN_TYPE_THINGS))
                val state = cursor.getInt(cursor.getColumnIndex(Def.Database.COLUMN_STATE_THINGS))
                if (state != Thing.UNDERWAY) continue
                thingIds.add(id)
                if (type == Thing.REMINDER || type == Thing.HABIT || type == Thing.GOAL) {
                    if (Thing.isReminderType(type)) {
                        reminderIds.add(id)
                    } else {
                        val habitReminders: List<HabitReminder?> = HabitDAO.getInstance(context)!!
                            .getHabitRemindersByHabitId(id)!!
                        for (habitReminder in habitReminders) {
                            habitReminderIds.add(habitReminder!!.id)
                        }
                    }
                }
            }
            cursor.close()

            val backupUri: Uri = params[0] as Uri
            if (BackupHelper.restore(context, backupUri)) {
                AlarmHelper.cancelAlarms(context, thingIds, reminderIds, habitReminderIds)
                try {
                    val fos: FileOutputStream = this@SettingsActivity.openFileOutput(
                        Def.Meta.RESTORE_DONE_FILE_NAME, MODE_PRIVATE
                    )
                    fos.write(getString(R.string.qq_my_love).toByteArray())
                    return true
                } catch (e: IOException) {
                    e.printStackTrace()
                }
            }
            return false
        }

        override fun onPostExecute(restoreSuccessfully: Boolean) {
            mLdfRestore!!.dismiss()
            val title: String
            val content: String
            if (restoreSuccessfully) {
                title = getString(R.string.restore_success_title)
                content = getString(R.string.restore_success_content)
            } else {
                title = getString(R.string.restore_failed_title)
                content = getString(R.string.restore_failed_other)
            }
            val adf = AlertDialogFragment()
            adf.setShowCancel(false)
            adf.setTitleBackground(App.defaultAccentBackground)
            adf.setConfirmBackground(App.defaultAccentBackground)
            adf.setTitle(title)
            adf.setContent(content)
            adf.show(supportFragmentManager, AlertDialogFragment.TAG)

            val context: Context = this@SettingsActivity
            if (restoreSuccessfully) {
                if (App.getDoingThingId() != -1L) {
                    Toast.makeText(context, R.string.doing_failed_restore, Toast.LENGTH_LONG).show()
                    DoingService.sStopReason = DoingRecord.STOP_REASON_CANCEL_OTHER
                    stopService(Intent(context, DoingService::class.java))
                    App.setDoingThingId(-1L)
                    AppWidgetHelper.updateAllAppWidgets(context)
                }
                App.killMeAndRestart(context, null, 1200)
            }
        }
    }

    companion object {
        const val TAG: String = "SettingsActivity"

        /** 打开设置页后直接进入 FableSol 调参 Dialog 的导出组；导出失败入口用（D107）。 */
        const val EXTRA_SHOW_FABLESOL_EXPORT: String = "show_fablesol_export_settings"

        const val DEFAULT_DRAWER_HEADER: String = "default_drawer_header"
        const val FOLLOW_SYSTEM: String = "follow_system"

        private val sKeysRingtone: Array<String> = arrayOf(
            Def.Meta.KEY_RINGTONE_REMINDER,
            Def.Meta.KEY_RINGTONE_HABIT,
            Def.Meta.KEY_RINGTONE_GOAL,
            Def.Meta.KEY_RINGTONE_AUTO_NOTIFY
        )

        private var sRingtoneTitleList: MutableList<String?>? = null
        private var sRingtoneUriList: MutableList<Uri>? = null
        private var sDTItems: MutableList<String?>? = null
        private var sANItems: MutableList<String?>? = null

        private fun getRingtoneTitle(
            context: Context, ringtoneManager: RingtoneManager, uri: Uri
        ): String? {
            return if (isFileRingtone(ringtoneManager, uri)) {
                val pathName: String? = UriPathConverter.getLocalPathName(context, uri)
                StringUtil.replaceChineseBrackets(FileUtil.getNameWithoutPostfix(pathName))
            } else {
                val ringtone: Ringtone = RingtoneManager.getRingtone(context, uri)
                StringUtil.replaceChineseBrackets(ringtone.getTitle(context))
            }
        }

        private fun isFileRingtone(ringtoneManager: RingtoneManager, uri: Uri): Boolean {
            return uri != RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                && ringtoneManager.getRingtonePosition(uri) == -1
        }
    }
}
