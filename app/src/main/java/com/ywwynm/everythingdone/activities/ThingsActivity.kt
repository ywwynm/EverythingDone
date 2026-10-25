@file:Suppress("DEPRECATION")

package com.ywwynm.everythingdone.activities

import android.Manifest
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.app.ActivityManager
import android.os.Build
import android.os.SystemClock
import androidx.activity.OnBackPressedCallback
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.PointF
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.media.MediaMetadataRetriever
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Parcelable
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.GravityCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.NestedScrollView
import androidx.core.widget.TextViewCompat
import androidx.drawerlayout.widget.DrawerLayout
import androidx.appcompat.app.ActionBar
import androidx.appcompat.app.ActionBarDrawerToggle
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.graphics.drawable.DrawerArrowDrawable
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.StaggeredGridLayoutManager
import androidx.recyclerview.widget.LinearSmoothScroller
import android.graphics.drawable.RippleDrawable
import android.widget.ImageButton
import androidx.appcompat.widget.ActionMenuView
import androidx.appcompat.widget.Toolbar
import com.ywwynm.everythingdone.database.ThingFolderDAO
import com.ywwynm.everythingdone.thingfile.ThingShareContentBuilder
import com.ywwynm.everythingdone.thingfile.ThingShareContent
import com.ywwynm.everythingdone.views.GradientRippleDrawable
import androidx.recyclerview.widget.ItemTouchHelper
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.Menu
import android.view.MenuItem
import android.view.MotionEvent
import android.view.View
import android.view.ViewAnimationUtils
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RelativeLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.appcompat.content.res.AppCompatResources
import androidx.cardview.widget.CardView

import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.VideoDecoder
import com.bumptech.glide.request.RequestOptions
import com.bumptech.glide.signature.ObjectKey
import com.ywwynm.everythingdone.App
import com.ywwynm.everythingdone.BuildConfig
import com.ywwynm.everythingdone.Def
import com.ywwynm.everythingdone.FrequentSettings
import com.ywwynm.everythingdone.R
import com.ywwynm.everythingdone.utils.LocalizedText
import com.ywwynm.everythingdone.interaction.UiInteractions
import com.ywwynm.everythingdone.views.ThingDetailTransition
import com.ywwynm.everythingdone.views.ThingDetailReturnTransition
import com.ywwynm.everythingdone.adapters.ThingListPresentation
import com.ywwynm.everythingdone.adapters.BaseThingsAdapter
import com.ywwynm.everythingdone.adapters.ThingsAdapter
import com.ywwynm.everythingdone.adapters.ThingsAdapterWrapper
import com.ywwynm.everythingdone.appwidgets.AppWidgetHelper
import com.ywwynm.everythingdone.database.HabitDAO
import com.ywwynm.everythingdone.database.ReminderDAO
import com.ywwynm.everythingdone.fragments.AlertDialogFragment
import com.ywwynm.everythingdone.fragments.CameraColorSamplingDialogFragment
import com.ywwynm.everythingdone.fragments.ColorInfoDialogFragment
import com.ywwynm.everythingdone.views.ThingBackgroundEditor
import com.ywwynm.everythingdone.fragments.LongTextDialogFragment
import com.ywwynm.everythingdone.fragments.MediaCropAppearanceDialogFragment
import com.ywwynm.everythingdone.fragments.MoveToThingFolderDialogFragment
import com.ywwynm.everythingdone.fragments.ThreeActionsAlertDialogFragment
import com.ywwynm.everythingdone.fragments.ThingFolderNameDialogFragment
import com.ywwynm.everythingdone.helpers.AlarmHelper
import com.ywwynm.everythingdone.helpers.AppUpdateHelper
import com.ywwynm.everythingdone.helpers.AttachmentHelper
import com.ywwynm.everythingdone.helpers.AuthenticationHelper
import com.ywwynm.everythingdone.helpers.CheckListHelper
import com.ywwynm.everythingdone.helpers.HomeActionWordingHelper
import com.ywwynm.everythingdone.helpers.ThingCardContentLimitsHelper
import com.ywwynm.everythingdone.helpers.ThingCardMediaHelper
import com.ywwynm.everythingdone.helpers.SendInfoHelper
import com.ywwynm.everythingdone.helpers.ThingDoingHelper
import com.ywwynm.everythingdone.helpers.ThingExporter
import com.ywwynm.everythingdone.helpers.ThingPrivacyResolver
import com.ywwynm.everythingdone.managers.ModeManager
import com.ywwynm.everythingdone.managers.ThingListOverlayDragController
import com.ywwynm.everythingdone.managers.ThingManager
import com.ywwynm.everythingdone.model.DoingRecord
import com.ywwynm.everythingdone.model.Habit
import com.ywwynm.everythingdone.model.HabitRecord
import com.ywwynm.everythingdone.model.HomeEmptyStateHistory
import com.ywwynm.everythingdone.model.Reminder
import com.ywwynm.everythingdone.model.Thing
import com.ywwynm.everythingdone.model.ThingCardAppearance
import com.ywwynm.everythingdone.model.ThingBackground
import com.ywwynm.everythingdone.model.ThingFolder
import com.ywwynm.everythingdone.model.ThingFolderCardPresentation
import com.ywwynm.everythingdone.model.ThingListEntry
import com.ywwynm.everythingdone.adapters.ThingListContentDiff
import androidx.recyclerview.widget.DiffUtil
import com.ywwynm.everythingdone.model.ThingWidgetInfo
import com.ywwynm.everythingdone.model.ThingsCounts
import com.ywwynm.everythingdone.permission.PermissionUtil
import com.ywwynm.everythingdone.permission.SimplePermissionCallback
import com.ywwynm.everythingdone.services.AudioRecordingService
import com.ywwynm.everythingdone.services.DoingService
import com.ywwynm.everythingdone.taptransfer.TapTransfer
import com.ywwynm.everythingdone.taptransfer.transport.TapPayloadWriter
import com.ywwynm.everythingdone.taptransfer.ui.receive.TapReceiveController
import com.ywwynm.everythingdone.taptransfer.ui.share.TapShareOverlay
import com.ywwynm.everythingdone.thingfile.ThingFileSharer
import com.ywwynm.everythingdone.utils.AppearanceUtil
import com.ywwynm.everythingdone.utils.BackgroundUtil
import com.ywwynm.everythingdone.utils.BitmapUtil
import com.ywwynm.everythingdone.utils.DisplayUtil
import com.ywwynm.everythingdone.utils.EdgeEffectUtil
import com.ywwynm.everythingdone.utils.FileUtil
import com.ywwynm.everythingdone.utils.KeyboardUtil
import com.ywwynm.everythingdone.utils.LocaleUtil
import com.ywwynm.everythingdone.utils.SystemNotificationUtil
import com.ywwynm.everythingdone.utils.ThingAnimationPreferences
import com.ywwynm.everythingdone.utils.ThingsSorter
import com.ywwynm.everythingdone.views.ActivityHeader
import com.ywwynm.everythingdone.views.DrawerHeader
import com.ywwynm.everythingdone.views.DrawerNavigationView
import com.ywwynm.everythingdone.views.FloatingActionButton
import com.ywwynm.everythingdone.views.Snackbar
import com.ywwynm.everythingdone.views.ScrollAwareColumn
import com.ywwynm.everythingdone.views.ThingsStaggeredLayoutManager
import com.ywwynm.everythingdone.views.ThingCardCropEditorController
import com.ywwynm.everythingdone.views.ThingCardCropEditorView
import com.ywwynm.everythingdone.views.RatioSlider
import com.ywwynm.everythingdone.views.ThingCardVideoCropEditorView
import com.ywwynm.everythingdone.views.particledismiss.ParticleCreationKey
import com.ywwynm.everythingdone.views.particledismiss.ParticleCreationPrewarm
import com.ywwynm.everythingdone.views.particledismiss.ParticleDismissController
import com.ywwynm.everythingdone.views.particledismiss.ParticleDismissOverlay
import com.ywwynm.everythingdone.views.particledismiss.ParticleLaunchTrace
import com.ywwynm.everythingdone.views.particledismiss.ParticlePanelAnimator
import com.ywwynm.everythingdone.views.particledismiss.ParticleSwipeAnimator
import com.ywwynm.everythingdone.views.particledismiss.ThingListRemovalAnimator
import com.ywwynm.everythingdone.views.particledismiss.ThingListRemovalDiff
import com.ywwynm.everythingdone.views.particledismiss.ThingCreationTransition
import com.ywwynm.everythingdone.views.particledismiss.ThingSwipeReturn
import com.ywwynm.everythingdone.views.pickers.ThingCardAppearanceSourcePicker
import com.ywwynm.everythingdone.views.pickers.ColorPicker
import com.ywwynm.everythingdone.views.reveal.RevealLayout
import com.ywwynm.everythingdone.views.reveal.ShiningBorder

import java.io.File
import java.util.ArrayList
import java.util.HashMap
import java.util.HashSet
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import androidx.core.view.get
import androidx.core.graphics.toColorInt
import androidx.fragment.app.DialogFragment

class ThingsActivity :
    EverythingDoneBaseActivity(),
    MediaCropAppearanceDialogFragment.Host,
    ThingListOverlayDragController.Host {

    private var mApp: App? = null

    private var mThingManager: ThingManager? = null

    private var mRevealLayout: RevealLayout? = null
    private var mShiningBorder: ShiningBorder? = null
    private val mSwipeParticleAnimator by lazy {
        ParticleSwipeAnimator(this)
    }
    /** 滑走之后仍留在列表里的卡片（习惯、目标、需要认证的私密记事等）怎么回到原位。 */
    private var mSwipeReturnOrNull: ThingSwipeReturn? = null
    private val mSwipeReturn: ThingSwipeReturn
        get() = mSwipeReturnOrNull
            ?: ThingSwipeReturn(this, mRecyclerView!!).also { mSwipeReturnOrNull = it }
    private var mNewItemParticleOverlay: ParticleDismissOverlay? = null
    private var mListRemovalAnimator: ThingListRemovalAnimator? = null
    private var mCreationLaunchPending = false
    // Cached "full-screen" defaults set in findViews() — used to restore mShiningBorder
    // after a card-scoped animation overrode them.
    private var mShiningBorderDefaultStroke: Float = 0f
    private var mShiningBorderDefaultCornerRadius: Float = 0f
    private var mShiningBorderDefaultDuration: Long = 0L
    private var mShiningBorderDefaultParticleBaseSize: Float = 0f
    private var mShiningBorderDefaultMaxParticles: Int = 160
    private var mViewToReveal: View? = null
    private var mTvNoResult: TextView? = null
    private var mHomeEmptyState: View? = null
    private var mIvHomeEmptyState: ImageView? = null
    private var mTvHomeEmptyState: TextView? = null
    private var mOperationEmptyProjectionKey: String? = null

    private var mActionbar: Toolbar? = null
    private var mViewInsideActionbar: View? = null

    private var mEtSearch: EditText? = null
    private var mColorPicker: ColorPicker? = null

    private var mModeManager: ModeManager? = null

    private var mDrawerLayout: DrawerLayout? = null
    private var mDrawer: DrawerNavigationView? = null
    private var mDrawerHeader: DrawerHeader? = null
    private val mExpandedDrawerFolderIds = HashSet<Long>()
    private var mCurrentDrawerSelectionKey: DrawerNavigationView.ItemKey? = null
    private var mInitialExternalFolderId: Long? = null
    private var mInitialExternalFolderAuthenticated: Boolean = false
    // 上次所见的会话私密认证代次（见 ThingManager.getPrivacyAuthGeneration）：onResume 比较，发现后台
    // 清过认证就重绑列表 / Drawer，把揭示态私密文件夹 / 记事恢复为锁态（问题4）。
    private var mLastSeenPrivacyAuthGeneration: Long = 0
    private var mInitialExternalTypeFilterMask: Int? = null

    private var mActivityHeader: ActivityHeader? = null
    private var mPendingActivityHeaderSpacerHeightPx: Int? = null
    private var mActivityHeaderSpacerApplyPosted: Boolean = false
    private val mProjectionScrollStates = HashMap<String, Parcelable>()
    // Immersive Thing List：随滚动位置一起、按投影记忆的 Home Chrome Retraction 位移，
    // 使"进文件夹再返回"时若之前处于沉浸态，返回后仍保持沉浸。
    private val mProjectionRetractionStates = HashMap<String, Float>()

    private var mFab: FloatingActionButton? = null
    private var homeSpeech: com.ywwynm.everythingdone.speech.HomeSpeechInput? = null

    private var mRecyclerView: RecyclerView? = null
    private var mAdapter: ThingsAdapterWrapper? = null

    // 应用内碰一碰（二期）：首页下拉接收，选择模式的分享界面
    private var mTapReceive: TapReceiveController? = null
    private var mTapShareOverlay: TapShareOverlay? = null
    private var mThingsTouchHelper: ItemTouchHelper? = null
    private var mThingsTouchCallback: ThingsTouchCallback? = null
    private var mOverlayDragController: ThingListOverlayDragController? = null
    private var mStaggeredGridLayoutManager: ThingsStaggeredLayoutManager? = null
    private var mThingListPointerDown: Boolean = false
    private var mThingListTouchSequence: Long = 0L
    private var mThingListLastRawX: Float = 0f
    private var mThingListLastRawY: Float = 0f
    private var mOverlayDragActive: Boolean = false
    private var mPendingOverlayDragModeExitRebindReason: String? = null
    private var mThingCardAppearancePanel: View? = null
    private var mAppearancePanelInteraction: UiInteractions.Modal? = null
    private val mAppearancePanelAnimator by lazy {
        ParticlePanelAnimator(this)
    }
    private var mTvThingCardAppearanceTitle: TextView? = null
    private var mEtFolderCardAppearanceName: EditText? = null
    private var mBtThingCardAppearanceChangeColor: ImageView? = null

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (mListRemovalAnimator?.isRunning == true) return true
        mSwipeParticleAnimator.recordTouch(ev)
        mAppearancePanelAnimator.recordTouch(ev)
        updateThingListPointerState(ev, "activity")
        if (mOverlayDragController?.handleTouchEvent(ev) == true) {
            return true
        }
        return super.dispatchTouchEvent(ev)
    }

    override val recyclerView: RecyclerView
        get() = mRecyclerView!!

    override val overlayParent: ViewGroup
        get() = findViewById(android.R.id.content)
    private var mLlThingCardAppearanceSource: View? = null
    private var mTvThingCardAppearanceSource: TextView? = null
    private var mLlThingCardAppearanceVideoFrame: View? = null
    private var mIvThingCardAppearanceVideoFramePreview: ImageView? = null
    private var mBtThingCardAppearanceVideoFramePrevious: TextView? = null
    private var mBtThingCardAppearanceVideoFrameNext: TextView? = null
    private var mSeekThingCardAppearanceVideoFrame: SeekBar? = null
    private var mLlThingCardAppearanceSpanControls: View? = null
    private var mBtThingCardAppearanceSpanNormal: TextView? = null
    private var mBtThingCardAppearanceSpanFull: TextView? = null
    private var mTvThingCardAppearanceMediaPosition: TextView? = null
    private var mTvFolderCardAppearanceSizeLabel: TextView? = null
    private var mLlThingCardAppearancePlacementControls: View? = null
    private var mBtThingCardAppearancePlacementTop: TextView? = null
    private var mBtThingCardAppearancePlacementBottom: TextView? = null
    private var mBtThingCardAppearancePlacementLeft: TextView? = null
    private var mBtThingCardAppearancePlacementRight: TextView? = null
    private var mBtThingCardAppearancePlacementBackground: TextView? = null
    private var mLlThingCardAppearanceSideWidth: View? = null
    private var mTvThingCardAppearanceSideWidth: TextView? = null
    private var mSeekThingCardAppearanceSideWidth: SeekBar? = null
    private var mLlThingCardAppearanceContentLimit: View? = null
    private var mTvThingCardAppearanceContentLimit: TextView? = null
    private var mSeekThingCardAppearanceContentLimit: SeekBar? = null
    private var mBtThingCardAppearancePreciseCrop: TextView? = null
    private var mLlThingCardAppearanceThumbnailRatio: View? = null
    private var mThingCardAppearanceRatioSlider: RatioSlider? = null
    private var mTvThingCardAppearanceRatioOverriddenHint: TextView? = null
    private var mLlThingCardAppearanceBackgroundControls: View? = null
    private var mSeekThingCardAppearanceBackgroundMask: SeekBar? = null
    private var mSeekThingCardAppearanceBackgroundHeight: SeekBar? = null
    private var mBtCancelThingCardAppearance: TextView? = null
    private var mBtConfirmThingCardAppearance: TextView? = null
    private var mThingCardAppearancePanelOriginalPaddingBottom: Int = 0
    private var mThingCardAppearancePanelThing: Thing? = null
    private var mThingCardAppearanceOriginal: ThingCardAppearance? = null
    private var mThingCardAppearanceDraft: ThingCardAppearance? = null
    private var mThingCardAppearanceOriginalBackground: ThingBackground? = null
    private var mFolderCardAppearancePanelFolder: ThingFolder? = null
    private var mFolderCardAppearanceOriginalTitle: String? = null
    private var mFolderCardAppearanceOriginalPresentation: ThingFolderCardPresentation? = null
    private var mFolderCardAppearanceOriginalBackground: ThingBackground? = null
    private var mFolderCardAppearanceDraftPresentation: ThingFolderCardPresentation? = null
    private var mThingCardAppearanceSelectedListPosition: Int = -1
    private var mThingCardAppearanceMediaSources: List<ThingCardMediaHelper.MediaSource> =
            emptyList()
    private var mThingCardAppearanceSourcePicker: ThingCardAppearanceSourcePicker? = null
    private var mThingCardAppearanceEditor: ThingBackgroundEditor? = null
    private var mScrollTcaColorPage: NestedScrollView? = null
    private var mSepTcaTop: View? = null
    private var mSepTcaBottom: View? = null
    private var mLlTcaAppearanceBody: View? = null
    private var mLlTcaTitleRow: View? = null
    private var mLlTcaColorPageTitle: View? = null
    private var mBtTcaColorPageBack: ImageView? = null
    private var mTcaOnColorPage: Boolean = false
    private var mTcaPreciseCropWasVisible: Boolean = false
    private var mTcaPendingWorldSlot: Int = ThingBackgroundEditor.SLOT_PURE
    private var mThingCardAppearanceVideoDurationCache: MutableMap<String, Int> = HashMap()
    private var mBindingThingCardAppearancePanel: Boolean = false
    private var mBindingFolderCardAppearancePanel: Boolean = false
    private var mThingCardAppearancePreviewRefreshPosted: Boolean = false
    private var mThingCardAppearancePanelSpaceUpdateToken: Int = 0
    private var mThingCardAppearancePanelVisibilityToken: Int = 0
    private var mThingCardAppearanceVisibilityScrolling: Boolean = false
    private var mThingCardAppearanceVisibilityScrollToken: Int = 0
    private var mThingCardAppearanceVisibilityCheckToken: Int = 0
    private var mThingCardAppearancePaddingAnimator: ValueAnimator? = null
    private var mThingCardAppearanceBackgroundHeightSliderMinPercent: Int = 0
    private var mThingCardActiveRatioDragRange: ThingCardRatioRange? = null

    private var mSpan: Int = 0

    private var mNormalSnackbar: Snackbar? = null
    private var mSpeechUndoSnackbar: Snackbar? = null
    private val mSpeechUndoTimeout = Runnable { dismissSpeechSavedNotice() }
    private var mUndoThings: MutableList<Thing>? = null
    private var mUndoPositions: MutableList<Int>? = null
    private var mUndoLocations: MutableList<Long>? = null
    private var mUndoHabitRecords: MutableList<HabitRecord>? = null
    private var mThingsIdsToUpdateWidget: HashSet<Long>? = null
    private var mStateToUndoFrom: Int = 0

    /**
     * Used to know whether scrolling of mRecyclerView is caused by swipe-to-dismiss
     * or user's touch event.
     */
    private var mScrollCausedByFinger: Boolean = true

    /**
     * Used to know whether reveal animation for entering DetailActivity with type CREATE
     * is playing or not.
     */
    private var mIsRevealAnimPlaying: Boolean = false
    private var mIsNewItemShiningBorderActive: Boolean = false
    private var mIsNewItemShiningBorderAnimating: Boolean = false
    private var mNewItemShiningBorderCard: View? = null
    private var mNewItemShiningBorderToken: Int = 0

    /**
     * Gate for the post-create new-item entry animation: after inserting a new
     * Thing we first scroll it fully into view (just below the toolbar), then
     * reveal. The reveal is held until the card is bound/laid out AND the
     * programmatic scroll has settled, so it is never played half-hidden and the
     * shining-border path never stops a still-running scroll.
     */
    private var mNewItemRevealGating: Boolean = false
    private var mNewItemRevealScrolling: Boolean = false
    private var mNewItemRevealPosition: Int = -1
    private var mNewItemRevealBg: ThingBackground? = null
    private var mNewItemRevealHolder: BaseThingsAdapter.BaseThingViewHolder? = null
    private var mNewItemRevealWatchdogGeneration: Int = 0

    private var mCanSeeUi: Boolean = false
    private var mUpdateMainUiInOnResume: Boolean = true
    private var mRestoredFromSavedState: Boolean = false

    private val initRecyclerViewRunnable: Runnable = Runnable {
        if (mAdapter!!.getItemCount() <=
            ThingsCounts.getInstance(mApp)!!.getThingsCountForStatus(mApp!!.getStatus(), ThingWidgetInfo.TYPE_FILTER_ALL)
        ) {
            mThingManager!!.loadThings()
        }
        mAdapter!!.setShouldThingsAnimWhenAppearing(!mRestoredFromSavedState)
        mAdapter!!.attachToRecyclerView(mRecyclerView)
        mStaggeredGridLayoutManager = ThingsStaggeredLayoutManager(
            mSpan, StaggeredGridLayoutManager.VERTICAL
        )
        mRecyclerView!!.layoutManager = mStaggeredGridLayoutManager
        updateHomeEmptyState()
    }

    private var mRemoteIntent: Intent? = null

    private data class ContentReturnProjection(val scope: String, val searching: Boolean, val keyword: String, val color: Int)
    private data class ContentReturnSnapshot(val entries: List<ThingListEntry>, val projection: ContentReturnProjection)
    private class ReceivedContentUpdate(val before: ContentReturnSnapshot) {
        val changedIds = mutableSetOf<Long>()
        var revision: Pair<String, Int>? = null
        var scheduled = false
    }
    private var mStoppedContentSnapshot: ContentReturnSnapshot? = null
    private var mReceivedContentUpdate: ReceivedContentUpdate? = null
    private var mConsumedContentRevision: Pair<String, Int>? = null

    private var detailReturnTransition: ThingDetailReturnTransition? = null
    private var returnPresentation: List<ThingListEntry>? = null
    private var publishingReturn = false
    private var returnDrawerRefreshPending = false
    private var returnNeedsRefresh = false
    private val returnResults = mutableListOf<Pair<Intent, Int>>()
    private val listResultTasks = linkedMapOf<Runnable, () -> Unit>()
    private val returnFeedback = mutableListOf<() -> Unit>()
    private var returnAnimatorDurations: LongArray? = null

    internal fun acceptDetailReturn(frame: ThingDetailReturnTransition.Frame, origin: ThingDetailReturnTransition.Origin) {
        detailReturnTransition?.finish("replaced")
        val recycler = mRecyclerView ?: run { frame.release(); return }
        val adapter = mAdapter ?: run { frame.release(); return }
        val before = mStoppedContentSnapshot?.takeIf { it.projection == contentReturnProjection() }?.entries
            ?: adapter.snapshotContentUpdateEntries()
        returnPresentation = before
        adapter.holdPresentation(before)
        recycler.stopScroll()
        recycler.itemAnimator?.let {
            it.endAnimations()
            returnAnimatorDurations = longArrayOf(it.addDuration, it.removeDuration, it.moveDuration, it.changeDuration)
            it.addDuration = 0; it.removeDuration = 0; it.moveDuration = 0; it.changeDuration = 0
        }
        detailReturnTransition = ThingDetailReturnTransition(this, recycler, frame, origin) {
            finishDetailReturnPresentation()
        }
    }

    /** 旧返回路径仍计算撤销／计数等语义；本批通知统一由最终展示差异替代。 */
    private fun publishDetailReturnList(forceRebind: Boolean = false) {
        val before = returnPresentation ?: return
        val rebindAll = forceRebind || App.justNotifyAll() || mAdapter?.presentationDirty == true
        val receivedChanges = mReceivedContentUpdate?.changedIds.orEmpty().toSet()
        publishingReturn = true
        try {
            val remote = mRemoteIntent
            mRemoteIntent = null
            if (remote != null) updateMainUi(remote)
            val events = returnResults.toList()
            returnResults.clear()
            events.forEach { (intent, result) -> updateMainUi(intent, result) }
            val pending = listResultTasks.toMap()
            listResultTasks.clear()
            pending.forEach { (task, action) -> mDrawerLayout!!.removeCallbacks(task); action() }
            mReceivedContentUpdate?.let {
                it.scheduled = false
                publishReceivedContentUpdateWhenVisible()
            }
            // 只提交一次最终投影；所有通知仍被 holdPresentation 合并，业务数据无需回滚或冻结。
            justNotifyAll(false)
            val after = ThingListPresentation.snapshot(mThingManager!!.getThingListEntries().orEmpty())
            val changed = ThingListPresentation.changedIds(before, after).toMutableSet()
            changed += receivedChanges
            if (rebindAll) changed += after.map { it.stableId }
            (events.map { it.first } + listOfNotNull(remote)).forEach { intent ->
                val id = getRemoteIntentThingId(intent)
                if (id >= 0) {
                    changed += id
                    (intent.getParcelableExtra<Thing>(Def.Communication.KEY_THING)
                        ?: mThingManager!!.getThingById(id))?.let { thing ->
                        changed += mThingManager!!.getFolderPath(thing.folderId).map { -it.id }
                    }
                }
            }
            val diff = DiffUtil.calculateDiff(ThingListContentDiff(before.map { it.stableId },
                after.map { it.stableId }, changed))
            returnPresentation = after
            mAdapter!!.publishPresentation(after, diff, immediateRebind = forceRebind)
            mUpdateMainUiInOnResume = false
            returnNeedsRefresh = false
        } finally {
            publishingReturn = false
        }
    }

    private fun finishDetailReturnPresentation() {
        val completedTransition = detailReturnTransition
        val reason = completedTransition?.finishReason
        detailReturnTransition = null
        val completedPresentation = returnPresentation
        mRecyclerView?.itemAnimator?.let { animator -> returnAnimatorDurations?.let {
            animator.addDuration = it[0]; animator.removeDuration = it[1]
            animator.moveDuration = it[2]; animator.changeDuration = it[3]
        } }
        returnAnimatorDurations = null
        if (reason == "invalid-window-or-auth") {
            mRecyclerView?.itemAnimator?.endAnimations()
            mAdapter?.rebindPrivacy()
        }
        // 先呈现动画末帧对应的真实列表，下一帧才发布运动中到来的更新。
        val complete = Runnable {
            if (returnPresentation == null || returnPresentation !== completedPresentation) {
                completedTransition?.releaseInput()
                return@Runnable
            }
            try {
                if (!isDestroyed && (returnResults.isNotEmpty() || listResultTasks.isNotEmpty() ||
                        returnNeedsRefresh || mAdapter?.presentationDirty == true || reason == "invalid-window-or-auth")) {
                    publishDetailReturnList(forceRebind = reason == "invalid-window-or-auth")
                }
            } finally {
                mAdapter?.releasePresentation()
                returnPresentation = null
                try {
                    // 关闭的抽屉不参与收回画面；合并到交接后更新，恢复输入前必须完成。
                    if (returnDrawerRefreshPending) {
                        returnDrawerRefreshPending = false
                        if (!isDestroyed) {
                            mDrawerHeader?.updateCompletionRate()
                            updateDrawerFolderItems()
                        }
                    }
                } finally {
                    completedTransition?.releaseInput()
                }
                mUpdateMainUiInOnResume = true
                val feedback = returnFeedback.toList()
                returnFeedback.clear()
                if (!isDestroyed && !isFinishing && mCanSeeUi) feedback.forEach { it() }
                if (!isDestroyed && !isFinishing && mCanSeeUi)
                    com.ywwynm.everythingdone.helpers.DetailViewPreparation.prepare(this)
            }
        }
        // 取消动画只取消画面，不能取消保存顺序。超时／后台时也须等待保存，
        // 否则立即重载会用旧数据库内容覆盖 Manager，并提前释放输入。
        val awaitWrites = Runnable { mThingManager!!.afterPendingWrites { complete.run() } }
        if (reason == "finished") mRecyclerView?.postOnAnimation(awaitWrites)
        else awaitWrites.run()
    }

    /** 只有这一个入口负责返回结果的呈现时机，避免散落的 540/560ms 回调修改动画终点。 */
    private fun postListResult(action: () -> Unit, delay: Long) {
        if (publishingReturn) { action(); return }
        lateinit var task: Runnable
        task = Runnable {
            if (returnPresentation != null) return@Runnable
            listResultTasks.remove(task)
            action()
        }
        listResultTasks[task] = action
        if (returnPresentation == null) mDrawerLayout!!.postDelayed(task, delay)
    }

    private fun contentReturnProjection() = ContentReturnProjection(
        mThingManager!!.getProjection().key(), App.isSearching,
        mEtSearch!!.text.toString(), mColorPicker!!.getPickedColor()
    )

    private fun collectReceivedContentUpdate(intent: Intent): Boolean {
        val origin = intent.getStringExtra("tap_update_origin") ?: return false
        val revision = origin to intent.getIntExtra("tap_update_revision", 0)
        if (mConsumedContentRevision == revision) return true
        val thing: Thing = intent.getParcelableExtra(Def.Communication.KEY_THING) ?: return false
        var pending = mReceivedContentUpdate
        if (pending == null) {
            val before = mStoppedContentSnapshot
            if (before == null || before.projection != contentReturnProjection() || App.justNotifyAll()) {
                App.setJustNotifyAll(true)
                return false
            }
            pending = ReceivedContentUpdate(before)
            mReceivedContentUpdate = pending
            mAdapter!!.holdContentUpdateEntries(before.entries)
        }
        pending.changedIds += thing.id
        // 文件夹卡片可能显示这条记事的预览或筛选计数，也必须更新。
        mThingManager!!.getFolderPath(thing.folderId).forEach { pending.changedIds += -it.id }
        pending.revision = revision
        mRemoteIntent = intent
        if (mCanSeeUi) publishReceivedContentUpdateWhenVisible()
        return true
    }

    private fun clearReceivedContentUpdate() {
        mAdapter?.holdContentUpdateEntries(null)
        mReceivedContentUpdate = null
        mStoppedContentSnapshot = null
    }

    private fun publishReceivedContentUpdateWhenVisible() {
        val pending = mReceivedContentUpdate ?: return
        if (pending.scheduled) return
        pending.scheduled = true
        mUpdateMainUiInOnResume = false
        postListResult({
            if (mReceivedContentUpdate !== pending || isDestroyed) return@postListResult
            pending.scheduled = false
            if (!publishingReturn && (!mCanSeeUi || !lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED))) {
                mUpdateMainUiInOnResume = true
                return@postListResult
            }
            if (App.justNotifyAll() || pending.before.projection != contentReturnProjection()) {
                mConsumedContentRevision = pending.revision
                justNotifyAll(false)
                mRemoteIntent = null
                return@postListResult
            }
            finishNewItemShiningBorderAnimationIfNeeded()
            if (App.isSearching) {
                mThingManager!!.searchThings(mEtSearch!!.text.toString(), mColorPicker!!.getPickedColor())
            } else {
                mThingManager!!.loadThings()
            }
            val before = pending.before.entries.map { it.stableId }
            val after = mThingManager!!.getThingListEntries().orEmpty().map { it.stableId }
            val diff = DiffUtil.calculateDiff(ThingListContentDiff(before, after, pending.changedIds))
            mAdapter!!.publishContentUpdate(diff)
            mConsumedContentRevision = pending.revision
            clearReceivedContentUpdate()
            mRemoteIntent = null
            refreshActivitySurfaceAndHeader()
            mDrawerHeader!!.updateCompletionRate()
            updateDrawerFolderItems()
            if (App.isSearching) handleSearchResults()
            if (mModeManager!!.getCurrentMode() == ModeManager.SELECTING) updateSelectingUi(false)
            markOperationEmptyStateIfCurrentProjectionEmpty()
            mUpdateMainUiInOnResume = true
            App.setSomethingUpdatedSpecially(false)
        }, 560)
    }

    private val mUpdateUiReceiver: BroadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (returnPresentation != null && !publishingReturn) {
                updateMainUi(intent)
                return
            }
            if (collectReceivedContentUpdate(intent)) return
            if (mReceivedContentUpdate != null) {
                // 混入其它来源的事件时交回原有完整刷新流程，不能丢掉其通知。
                clearReceivedContentUpdate()
                App.setJustNotifyAll(true)
            }
            var mRemoteIntentInfo = "mRemoteIntent[null]"
            if (mRemoteIntent != null) {
                mRemoteIntentInfo = "mRemoteIntent.resultCode[" +
                    mRemoteIntent!!.getIntExtra(
                        Def.Communication.KEY_RESULT_CODE,
                        Def.Communication.RESULT_NO_UPDATE
                    ) + "]"
            }
            Log.i(TAG, "UPDATE_MAIN_UI broadcast received, "
                + "canSeeThingsActivity[" + mCanSeeUi + "], "
                + mRemoteIntentInfo)
            if (!mCanSeeUi) {
                handleUpdateMainUiIntentWhileHidden(intent)
                return
            }
            updateMainUi(intent)
        }
    }

    private fun handleUpdateMainUiIntentWhileHidden(intent: Intent) {
        val remoteIntent: Intent? = mRemoteIntent
        if (remoteIntent == null || canReplaceHiddenRemoteIntent(remoteIntent, intent)) {
            mRemoteIntent = intent
            return
        }

        updateMainUi(remoteIntent)
        postListResult({
            mRemoteIntent = intent
        }, 600)
    }

    private fun canReplaceHiddenRemoteIntent(oldIntent: Intent, newIntent: Intent): Boolean {
        if (App.justNotifyAll()) {
            return true
        }

        val oldResultCode: Int = oldIntent.getIntExtra(
            Def.Communication.KEY_RESULT_CODE,
            Def.Communication.RESULT_NO_UPDATE
        )
        if (oldResultCode == Def.Communication.RESULT_NO_UPDATE) {
            return true
        }

        val newResultCode: Int = newIntent.getIntExtra(
            Def.Communication.KEY_RESULT_CODE,
            Def.Communication.RESULT_NO_UPDATE
        )
        if (oldResultCode != newResultCode) {
            return false
        }

        val oldThingId: Long = getRemoteIntentThingId(oldIntent)
        val newThingId: Long = getRemoteIntentThingId(newIntent)
        return oldThingId != -1L && oldThingId == newThingId
    }

    private fun getRemoteIntentThingId(intent: Intent): Long {
        val thing: Thing? = intent.getParcelableExtra(Def.Communication.KEY_THING)
        if (thing != null) {
            return thing.id
        }
        return intent.getLongExtra(Def.Communication.KEY_ID, -1L)
    }

    private var mShouldCloseDrawer: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        mRestoredFromSavedState = savedInstanceState != null

        super.onCreate(savedInstanceState)

        setDrawer()

        val filter = IntentFilter(Def.Communication.BROADCAST_ACTION_UPDATE_MAIN_UI)
        ContextCompat.registerReceiver(
            this, mUpdateUiReceiver, filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        resumeActiveRecordingFromLauncher(intent)
        TapPayloadWriter.cleanUpStale(this)
    }

    /**
     * 录音会话进行中从桌面图标回到应用时接力回录音 Dialog。本 Activity 是 singleTask，
     * launcher intent 命中时系统已把栈上的 DetailActivity（连同录音 Dialog）清掉，落在
     * 列表页；录音仍由前台服务持有。这里用服务保存的返回入口把用户直接送回去，想到
     * 列表按一次返回即可。仅处理真正的桌面启动（MAIN + LAUNCHER），不劫持部件、通知
     * 等其他入口。
     */
    private fun resumeActiveRecordingFromLauncher(sourceIntent: Intent?): Boolean {
        if (sourceIntent?.action != Intent.ACTION_MAIN ||
            !sourceIntent.hasCategory(Intent.CATEGORY_LAUNCHER)
        ) {
            return false
        }
        if (!AudioRecordingService.activeSession) return false
        val target = AudioRecordingService
            .activeReturnIntent?.let(::Intent) ?: return false
        target.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        target.putExtra(
            AudioRecordingService.EXTRA_OPEN_RECORDING_DIALOG,
            true
        )
        startActivity(target)
        return true
    }

    override fun getLayoutResource(): Int = R.layout.activity_things

    override fun beforeInit() {
        // this will be only called in onCreate(), which means this Activity has unregistered
        // receiver. So these two boolean values are useless now.
        App.setSomethingUpdatedSpecially(false)
        App.setJustNotifyAll(false)
        if (App.isSearching) {
            App.isSearching = false // maybe we searched in multi-window mode and quit it later
        }

        AppUpdateHelper.getInstance(this)!!.showInfo(this)

        tryToShowFeedbackErrorDialog()

        val intent: Intent? = getIntent()
        if (intent != null) {
            val status = intent.getIntExtra(Def.Communication.KEY_STATUS, -1)
            if (status != -1 && status != App.getApp()!!.getStatus()) {
                App.getApp()!!.setStatus(status, true)
            }
            mInitialExternalTypeFilterMask = getExternalTypeFilterMask(intent)
            val folderId = intent.getLongExtra(Def.Communication.KEY_FOLDER_ID, Long.MIN_VALUE)
            if (folderId != Long.MIN_VALUE) {
                mInitialExternalFolderId = folderId
                mInitialExternalFolderAuthenticated = intent.getBooleanExtra(
                    Def.Communication.KEY_FOLDER_AUTHENTICATED,
                    false
                )
            }
        }
    }

    private fun tryToShowFeedbackErrorDialog() {
        val file = File(applicationInfo.dataDir + "/files/" + Def.Meta.FEEDBACK_ERROR_FILE_NAME)
        if (file.exists()) {
            val adf = AlertDialogFragment()
            val color = DisplayUtil.getRandomColor(this)
            adf.setTitleColor(color)
            adf.setConfirmColor(color)
            adf.setTitle(getString(R.string.app_crash_title))
            adf.setContent(getString(R.string.app_crash_content))
            adf.setConfirmText(getString(R.string.app_crash_send_now))
            adf.setConfirmListener(object : AlertDialogFragment.ConfirmListener {
                override fun onConfirm() {
                    tryToFeedbackError()
                }
            })
            adf.setCancelListener(object : AlertDialogFragment.CancelListener {
                override fun onCancel() {
                    deleteFeedbackFile()
                }
            })
            adf.show(supportFragmentManager, AlertDialogFragment.TAG)
        }
    }

    private fun tryToFeedbackError() {
        SendInfoHelper.sendFeedback(this@ThingsActivity, true)
        deleteFeedbackFile()
    }

    private fun deleteFeedbackFile() {
        val file = File(applicationInfo.dataDir + "/files/" + Def.Meta.FEEDBACK_ERROR_FILE_NAME)
        FileUtil.deleteFile(file)
    }

    override fun onPostResume() {
        super.onPostResume()
        checkIfReminderHabitsCorrect()
    }

    private fun checkIfReminderHabitsCorrect() {
        if (App.getApp()!!.getStatus() != Def.ThingStatus.UNDERWAY) {
            return
        }
        Thread(object : Runnable {
            override fun run() {
                val app = App.getApp()!!
                val things: List<Thing?> = ThingManager.getInstance(app)!!.getThings()!!
                val reminderDAO: ReminderDAO = ReminderDAO.getInstance(app)!!
                val habitDAO: HabitDAO = HabitDAO.getInstance(app)!!
                // 在某些启用对齐唤醒的设备上，闹钟的时间可能会有偏差，不需要提醒
                val CHANCE: Long = 6 * 60 * 1000L
                for (thing in things) {
                    val id = thing!!.id
                    @Thing.Type val type = thing.type
                    if (Thing.isReminderType(type)) {
                        val reminder: Reminder? = reminderDAO.getReminderById(id)
                        if (reminder != null
                            && reminder.notifyTime + CHANCE < System.currentTimeMillis()
                            && reminder.state == Reminder.UNDERWAY
                        ) {
                            alertReminderHabitIncorrect()
                            return
                        }
                    } else if (type == Thing.HABIT) {
                        val habit: Habit? = habitDAO.getHabitById(id)
                        if (habit != null
                            && habit.getMinHabitReminderTime() + CHANCE < System.currentTimeMillis()
                        ) {
                            alertReminderHabitIncorrect()
                            return
                        }
                    }
                }
                // No Reminders/Habits/Goals are in "wrong state" but maybe we should still create
                // all alarms again since we can't know if alarms of things underway are active.
                AlarmHelper.createAllAlarms(app, false)
            }
        }).start()
    }

    private fun alertReminderHabitIncorrect() {
        val handler = Handler(Looper.getMainLooper())
        handler.post {
            val color = DisplayUtil.getRandomColor(App.getApp())
            if (!LocaleUtil.isChinese(App.getApp())) {
                val ltdf = LongTextDialogFragment()
                ltdf.setAccentColor(color)
                ltdf.setShowCancel(false)
                ltdf.setTitle(getString(R.string.title_incorrect_reminder_habit))
                ltdf.setContent(getString(R.string.content_incorrect_reminder_habit))
                ltdf.setConfirmText(getString(R.string.act_reset_alarms))
                ltdf.setConfirmListener {
                    AlarmHelper.createAllAlarms(App.getApp(), true)
                    if (mAdapter != null) {
                        finishNewItemShiningBorderAnimationIfNeeded()
                        mAdapter!!.notifyDataSetChanged()
                    }
                }
                if (mCanSeeUi) {
                    ltdf.show(supportFragmentManager, LongTextDialogFragment.TAG)
                }
            } else {
                val adf = AlertDialogFragment()
                adf.setTitleColor(color)
                adf.setConfirmColor(color)
                adf.setShowCancel(false)
                adf.setTitle(getString(R.string.title_incorrect_reminder_habit))
                adf.setContent(getString(R.string.content_incorrect_reminder_habit))
                adf.setConfirmText(getString(R.string.act_reset_alarms))
                adf.setConfirmListener(object : AlertDialogFragment.ConfirmListener {
                    override fun onConfirm() {
                        AlarmHelper.createAllAlarms(App.getApp(), true)
                        if (mAdapter != null) {
                            finishNewItemShiningBorderAnimationIfNeeded()
                            mAdapter!!.notifyDataSetChanged()
                        }
                    }
                })
                if (mCanSeeUi) {
                    adf.show(supportFragmentManager, AlertDialogFragment.TAG)
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        mCanSeeUi = true
        mAdapter!!.setShouldWaitNotify(false)
    }

    override fun onResume() {
        super.onResume()
        window.decorView.post {
            if (!isFinishing && !isDestroyed && mCanSeeUi && returnPresentation == null)
                com.ywwynm.everythingdone.helpers.DetailViewPreparation.prepare(this)
        }
        if (mCreationLaunchPending) {
            mCreationLaunchPending = false
            mIsRevealAnimPlaying = false
            mFab?.isClickable = true
            mFab?.showFromBottom()
        }
        updateTaskDescription()

        var mRemoteIntentInfo = "mRemoteIntent[null]"
        if (mRemoteIntent != null) {
            mRemoteIntentInfo = "mRemoteIntent.resultCode[" +
                mRemoteIntent!!.getIntExtra(
                    Def.Communication.KEY_RESULT_CODE,
                    Def.Communication.RESULT_NO_UPDATE
                ) + "]"
        }
        Log.i(TAG, "onResume called, mUpdateMainUiInOnResume[" + mUpdateMainUiInOnResume + "], "
            + "justNotifyAll[" + App.justNotifyAll() + "], "
            + mRemoteIntentInfo)

        if (detailReturnTransition != null) {
            val returning = detailReturnTransition
            mThingManager!!.afterPendingWrites {
                if (detailReturnTransition === returning && returning?.isRunning == true) {
                    publishDetailReturnList()
                    returning.awaitDestination()
                }
            }
        } else if (mReceivedContentUpdate != null) {
            publishReceivedContentUpdateWhenVisible()
        } else if (mUpdateMainUiInOnResume) {
            if (App.justNotifyAll()) {
                postListResult({
                    justNotifyAll(false)
                    mRemoteIntent = null
                }, 540)
            } else if (mRemoteIntent != null) {
                updateMainUi(mRemoteIntent!!)
            } else {
                mAdapter!!.tryToNotify()
            }
        }

        // FAB ripple/background are applied below by refreshActivitySurfaceAndHeader →
        // applyCreateFabBackgroundForCurrentProjection, which sets a fab-colour-based
        // ripple instead of the random new-thing colour.
        refreshActivitySurfaceAndHeader()
        if (App.isSearching) {
            updateSearchNoResult(0)
        } else {
            hideSearchNoResult()
        }

        // 切后台清空会话私密认证后回前台：重绑列表 / Drawer，把揭示态私密文件夹 / 记事恢复为锁态（问题4）。
        // “选图 / 拍照临时离开”被 suppress 抑制、不清认证、代次不变，故不会误触发重绑。
        val authGen = mThingManager!!.getPrivacyAuthGeneration()
        if (authGen != mLastSeenPrivacyAuthGeneration) {
            mLastSeenPrivacyAuthGeneration = authGen
            detailReturnTransition?.finish("invalid-window-or-auth")
            mRecyclerView?.itemAnimator?.endAnimations()
            mAdapter!!.rebindPrivacy()
            updateDrawerFolderItems()
        }

        KeyboardUtil.hideKeyboard(currentFocus)

        // 第四批 ②：首页可见之后，先把下一条记事的随机背景掷出来（原来掷在创建页的
        // initMembers 里），再让粒子管线在空闲时为下一次新建预先建材、预算轨迹。
        App.ensureNewThingBackground()
        ParticleCreationPrewarm
            .onHomeVisible(this) { idleCreationPrewarmKey() }
        homeSpeech?.onResume()
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        // 预算只在真正空闲时跑；任何触摸/按键都把它推后，已经开工的会停在当前采样上等着续算。
        ParticleCreationPrewarm.touched()
    }

    /**
     * 空闲时用的键：为 null 同时也是「现在别预算」的信号——列表还在滚（惯性期
     * `onUserInteraction` 不再派发，静置计时会误判成空闲）、揭示动画在播、或者正要打开创建页。
     */
    private fun idleCreationPrewarmKey():
        ParticleCreationKey? {
        if (mIsRevealAnimPlaying || mCreationLaunchPending || returnPresentation != null) return null
        if (mRecyclerView?.scrollState != RecyclerView.SCROLL_STATE_IDLE) return null
        return currentCreationPrewarmKey()
    }

    /** 「如果现在点新建按钮，创建页首帧会长什么样」的指纹；点击那一刻与空闲预算共用同一份。 */
    private fun currentCreationPrewarmKey():
        ParticleCreationKey? {
        val manager = mThingManager ?: return null
        val projection = manager.getProjection()
        val folderKey = projection.key() + ":" + manager.isCurrentFolderPrivacyAuthenticated()
        return ParticleCreationPrewarm.fingerprint(
            this, folderKey,
            App.newThingBackground ?: ThingBackground.pure(App.newThingColor))
    }

    /**
     * 新建按钮的标称中心（窗口坐标），即不含 `translationY` 的布局位置。
     *
     * 只作为转场的来源坐标（涟漪档的揭示圆心、粒子的出发方向），**不进预算指纹**。
     * 不取 `getLocationInWindow` 的原值：按钮会随 Snackbar 临时上移、随列表滚动收起，
     * 而点击处理的第一步就是 `dismissSnackbars()`，瞬时值在点击前后并不稳定。
     */
    private fun fabNominalCenter(fab: FloatingActionButton): PointF {
        val location = IntArray(2)
        fab.getLocationInWindow(location)
        return PointF(location[0] - fab.translationX + fab.width / 2f,
            location[1] - fab.translationY + fab.height / 2f)
    }

    override fun onPause() {
        homeSpeech?.onPause()
        detailReturnTransition?.finish("activity-paused")
        mListRemovalAnimator?.finish()
        mSwipeParticleAnimator.reset()
        mSwipeReturnOrNull?.cancel()
        ParticleCreationPrewarm.onHomeHidden()
        super.onPause()
        mOverlayDragController?.cancel("activity-pause")
        finishNewItemShiningBorderAnimationIfNeeded()
        dismissSnackbars()
        mScrollCausedByFinger = false

        // 搜索键盘与转场可能推迟 onStop；此时详情已能提交更新，必须提前保存旧列表。
        if (mReceivedContentUpdate == null) {
            mStoppedContentSnapshot = ContentReturnSnapshot(
                mAdapter!!.snapshotContentUpdateEntries(), contentReturnProjection()
            )
        }
        KeyboardUtil.hideKeyboard(currentFocus)
    }

    override fun onStop() {
        super.onStop()
        com.ywwynm.everythingdone.helpers.DetailViewPreparation.clear()
        mCanSeeUi = false
        mAdapter!!.setShouldWaitNotify(true)
        mApp!!.deleteAttachmentFiles()
        if (mShouldCloseDrawer) {
            mDrawerLayout!!.closeDrawer(GravityCompat.START, false)
            mShouldCloseDrawer = false
        }
    }

    override fun onDestroy() {
        homeSpeech?.dispose()
        homeSpeech = null
        detailReturnTransition?.finish("activity-destroyed")
        listResultTasks.keys.forEach { mDrawerLayout?.removeCallbacks(it) }
        listResultTasks.clear()
        mAdapter?.releasePresentation()
        returnPresentation = null
        returnDrawerRefreshPending = false
        clearReceivedContentUpdate()
        super.onDestroy()
        unregisterReceiver(mUpdateUiReceiver)
        mApp!!.setDetailActivityRun(false)
        updateTaskDescription()
    }

    override fun onNewIntent(intent: Intent) {
        detailReturnTransition?.finish("new-navigation")
        super.onNewIntent(intent)
        if (resumeActiveRecordingFromLauncher(intent)) return
        // launched from things list widget
        val newStatus = intent.getIntExtra(Def.Communication.KEY_STATUS, -1)
        val folderId = intent.getLongExtra(Def.Communication.KEY_FOLDER_ID, Long.MIN_VALUE)
        val typeFilterMask = getExternalTypeFilterMask(intent)
        if (folderId != Long.MIN_VALUE || typeFilterMask != null) {
            openExternalProjectionFromIntent(intent)
            return
        }
        if (newStatus != -1 && mApp!!.getStatus() != newStatus) {
            if (mModeManager!!.getCurrentMode() != ModeManager.NORMAL) {
                mModeManager!!.backNormalMode(0)
            }
            if (App.isSearching) {
                toggleSearching(false)
            }
            changeToStatus(newStatus, true)
            KeyboardUtil.hideKeyboard(window)
        }
    }

    private fun updateTaskDescription() {
        val bmd: BitmapDrawable? = AppCompatResources.getDrawable(this, R.mipmap.ic_launcher) as BitmapDrawable?
        if (bmd != null) {
            val bm: Bitmap = bmd.bitmap
            setTaskDescription(
                ActivityManager.TaskDescription(
                    getString(R.string.everythingdone), bm,
                    ContextCompat.getColor(this, R.color.bg_activity_things)
                )
            )
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        if (App.isSearching) {
            menuInflater.inflate(R.menu.menu_search, menu)
            tintHomeMenuIconsForAppearance(menu)
            mColorPicker!!.setTintTarget(menu.findItem(R.id.act_select_color))
            mColorPicker!!.updateAnchor()
            applyHomeToolbarIconRipples()
            return true
        }

        when (mApp!!.getStatus()) {
            Def.ThingStatus.UNDERWAY -> {
                menuInflater.inflate(R.menu.menu_things_underway, menu)
            }
            Def.ThingStatus.FINISHED -> {
                menuInflater.inflate(R.menu.menu_things_finished, menu)
            }
            else -> {
                menuInflater.inflate(R.menu.menu_things_deleted, menu)
            }
        }
        configureCurrentFolderMenu(menu)
        tintHomeMenuIconsForAppearance(menu)
        applyHomeToolbarIconRipples()
        return true
    }

    /**
     * Resets the home projection to the default (正在进行 + 全部类型 + 根目录) and
     * refreshes the list, drawer and surface. Used when backing out at root with a
     * non-default status/type filter, so the default is restored before exiting.
     */
    private fun resetRootProjectionToDefault() {
        clearOperationEmptyState()
        mApp!!.setStatus(Def.ThingStatus.UNDERWAY, false)
        mThingManager!!.setTypeFilterMask(ThingWidgetInfo.TYPE_FILTER_ALL, false)
        mThingManager!!.navigateToFolderPathIndex(-1)
        invalidateOptionsMenu()
        mRecyclerView!!.visibility = View.INVISIBLE
        mThingManager!!.loadThings()
        mAdapter!!.setShouldThingsAnimWhenAppearing(false)
        mAdapter!!.notifyDataSetChanged()
        updateHomeEmptyState()
        mRecyclerView!!.scrollToPosition(0)
        mRecyclerView!!.visibility = View.VISIBLE
        refreshActivitySurfaceAndHeader()
        mDrawerHeader!!.updateTexts()
        updateDrawerFolderItems()
        mFab!!.spread()
    }

    private fun configureCurrentFolderMenu(menu: Menu) {
        val currentFolder = mThingManager!!.getCurrentFolder()
        val inFolder = currentFolder != null
        val limitIsUnderway = mApp!!.getStatus() == Def.ThingStatus.UNDERWAY
        val limitIsDeleted = mApp!!.getStatus() == Def.ThingStatus.DELETED

        // Toolbar bulk actions operate on the current scope's visible status; hide
        // them when the projection has nothing to act on (e.g. an empty folder).
        // Wording follows the scope: generic "全部X" at root, folder wording
        // ("完成文件夹中所有记事" …) when inside a folder.
        val hasContent = mThingManager!!.hasVisibleProjectionContent()
        val currentTarget = if (inFolder) {
            HomeActionWordingHelper.StateTarget.CURRENT_FOLDER
        } else {
            HomeActionWordingHelper.StateTarget.ROOT
        }
        menu.findItem(R.id.act_finish_all)?.let {
            it.isVisible = hasContent
            it.title = HomeActionWordingHelper.stateActionTitle(
                this, Def.ThingStatus.UNDERWAY, Thing.FINISHED, currentTarget
            )
        }
        menu.findItem(R.id.act_restore_all)?.let {
            it.isVisible = hasContent
            it.title = HomeActionWordingHelper.stateActionTitle(
                this, mApp!!.getStatus(), Thing.UNDERWAY, currentTarget
            )
        }
        menu.findItem(R.id.act_delete_all)?.let {
            it.isVisible = hasContent
            it.title = HomeActionWordingHelper.stateActionTitle(
                this, Def.ThingStatus.FINISHED, Thing.DELETED, currentTarget
            )
        }
        menu.findItem(R.id.act_delete_all_forever)?.let {
            it.isVisible = hasContent
            it.title = HomeActionWordingHelper.stateActionTitle(
                this, Def.ThingStatus.DELETED, Thing.DELETED_FOREVER, currentTarget
            )
        }
        menu.findItem(R.id.act_sort_by_alarm)?.isVisible = hasContent

        // The overflow holds only structural operations on the current folder.
        // Content bulk ops (complete / restore / trash its Things) are the toolbar's
        // job inside a folder, and the long-press contextual menu's job from outside.
        menu.findItem(R.id.act_toggle_current_folder_private)?.let { item ->
            item.isVisible = inFolder && limitIsUnderway
            if (currentFolder != null) {
                item.title = HomeActionWordingHelper.privateTitle(
                    this, currentFolder.isPrivate, hasThing = false, hasFolder = true
                )
            }
        }
        menu.findItem(R.id.act_move_current_folder_to_folder)?.isVisible =
                inFolder && limitIsUnderway
        // 分享此文件夹：与选择模式里的分享一样只在「正在进行」列表里，带的是列表里看得到的内容
        menu.findItem(R.id.act_share_current_folder)?.isVisible =
                inFolder && limitIsUnderway && hasContent
        menu.findItem(R.id.act_dissolve_current_folder)?.isVisible =
                inFolder && limitIsUnderway
        // "删除文件夹中所有记事" (content) in the underway view, where the toolbar has
        // no delete; "永久删除文件夹" (structural) in the recycle bin. In the finished
        // view it is omitted because the toolbar "全部删除" already covers it.
        menu.findItem(R.id.act_delete_current_folder)?.let { item ->
            item.isVisible = inFolder && (limitIsUnderway || limitIsDeleted)
            item.title = if (limitIsDeleted) {
                HomeActionWordingHelper.structuralActionTitle(
                    this,
                    HomeActionWordingHelper.StructuralAction.DELETE_FOLDER_FOREVER,
                    HomeActionWordingHelper.StructuralTarget.CURRENT_FOLDER
                )
            } else {
                HomeActionWordingHelper.stateActionTitle(
                    this,
                    Def.ThingStatus.UNDERWAY,
                    Thing.DELETED,
                    HomeActionWordingHelper.StateTarget.CURRENT_FOLDER
                )
            }
        }
        // Colour information for the current Folder's background mirrors the Detail
        // overflow entry; available in every state whenever a Folder is open.
        menu.findItem(R.id.act_color_info)?.isVisible = inFolder
    }

    private fun tintHomeMenuIconsForAppearance(menu: Menu) {
        val tintBackground = getHomeActionbarIconTintBackground()
        tintHomeOverflowIconForAppearance(tintBackground)
        for (i in 0 until menu.size()) {
            val item = menu.getItem(i)
            val icon = item.icon ?: continue
            item.icon = tintToolbarDrawable(icon, tintBackground)
        }
    }

    private fun getHomeActionbarIconTintBackground(): ThingBackground {
        val folderBackground = getCurrentFolderBackgroundForChrome()
        if (folderBackground != null) {
            return folderBackground
        }
        // 根目录：无论亮 / 暗模式，actionbar 图标都用 accent+accent2 渐变着色。
        return App.defaultAccentBackground
    }

    private fun tintHomeOverflowIconForAppearance(background: ThingBackground) {
        val toolbar = mActionbar ?: return
        val icon = AppCompatResources.getDrawable(
            this,
            androidx.appcompat.R.drawable.abc_ic_menu_overflow_material
        ) ?: return
        toolbar.overflowIcon = tintToolbarDrawable(icon, background)
    }

    private fun tintToolbarDrawable(
        icon: Drawable?,
        background: ThingBackground
    ): Drawable? {
        if (background.mode === ThingBackground.Mode.GRADIENT) {
            return BackgroundUtil.tintDrawable(resources, icon, background)
        }
        return DisplayUtil.opaqueTintDrawable(this, icon, background.color)
    }

    private fun updateDrawerFolderItems(
        animate: Boolean = false,
        animatedFolderToggleId: Long? = null
    ) {
        if (deferHiddenReturnDrawerRefresh()) return
        val drawerItems = ArrayList<DrawerNavigationView.DrawerItem>()
        val folders = mThingManager!!.getDrawerFolders()
        val folderIds = folders.mapTo(HashSet()) { it.id }
        mExpandedDrawerFolderIds.retainAll(folderIds)
        val currentPathIds = mThingManager!!.getProjection().folderPath.toHashSet()

        val childrenByParent = HashMap<Long?, MutableList<ThingFolder>>()
        for (folder in folders) {
            childrenByParent.getOrPut(folder.parentFolderId) { ArrayList() }.add(folder)
        }
        for (children in childrenByParent.values) {
            children.sortWith(folderLocationComparator())
        }

        val visibleItems = ArrayList<DrawerFolderItem>()
        appendDrawerFolderItems(null, 0, childrenByParent, currentPathIds, visibleItems)
        drawerItems.add(
            createDrawerDestinationItem(
                R.id.drawer_all_things,
                if (mThingManager!!.hasAnyFolder()) R.string.all_content else R.string.all_things,
                R.drawable.drawer_all,
                groupStart = true,
                groupEnd = visibleItems.isEmpty()
            )
        )
        for ((index, visibleItem) in visibleItems.withIndex()) {
            drawerItems.add(
                createDrawerFolderItem(
                    visibleItem,
                    groupEnd = index == visibleItems.lastIndex
                )
            )
        }
        drawerItems.add(
            DrawerNavigationView.DrawerItem(
                key = DrawerNavigationView.ItemKey.FilterPanel,
                title = "",
                dividerBefore = true,
                groupStart = true,
                groupEnd = true,
                typeFilterMask = mThingManager?.getActiveTypeFilterMask()
                    ?: ThingWidgetInfo.TYPE_FILTER_ALL,
                status = mApp!!.getStatus(),
                scopeBackground = currentScopeBackground()
            )
        )
        drawerItems.add(
            createDrawerDestinationItem(
                R.id.drawer_settings,
                R.string.settings,
                R.drawable.drawer_settings,
                dividerBefore = true,
                groupStart = true
            )
        )
        drawerItems.add(
            createDrawerDestinationItem(
                R.id.drawer_help,
                R.string.help,
                R.drawable.drawer_help
            )
        )
        drawerItems.add(
            createDrawerDestinationItem(
                R.id.drawer_about,
                R.string.about,
                R.drawable.drawer_about,
                groupEnd = true
            )
        )

        val selectedKey = findDrawerSelectionKeyForCurrentProjection()
        mCurrentDrawerSelectionKey = selectedKey
        mDrawer?.submitItems(
            drawerItems,
            selectedKey,
            animate,
            animatedFolderToggleId,
            currentScopeBackground()
        )
    }

    private fun folderLocationComparator(): Comparator<ThingFolder> {
        return Comparator { folder1, folder2 ->
            val result = ThingsSorter.compareByLocationAndSticky(
                folder1.location,
                folder2.location
            )
            if (result != 0) result else folder1.title.lowercase().compareTo(folder2.title.lowercase())
        }
    }

    private fun appendDrawerFolderItems(
        parentFolderId: Long?,
        level: Int,
        childrenByParent: Map<Long?, List<ThingFolder>>,
        currentPathIds: Set<Long>,
        visibleItems: MutableList<DrawerFolderItem>
    ) {
        val children = childrenByParent[parentFolderId] ?: return
        for (folder in children) {
            val hasChildren = !childrenByParent[folder.id].isNullOrEmpty()
            val canShowChildFolders =
                hasChildren && shouldShowPrivateDrawerChildren(folder, currentPathIds)
            visibleItems.add(DrawerFolderItem(folder, level, hasChildren))
            if (canShowChildFolders && mExpandedDrawerFolderIds.contains(folder.id)) {
                appendDrawerFolderItems(
                    folder.id,
                    level + 1,
                    childrenByParent,
                    currentPathIds,
                    visibleItems
                )
            }
        }
    }

    private fun shouldShowPrivateDrawerChildren(
        folder: ThingFolder,
        currentPathIds: Set<Long>
    ): Boolean {
        return !folder.isPrivate ||
            currentPathIds.contains(folder.id) ||
            mThingManager!!.isFolderPrivacyAuthenticated(folder.id)
    }

    private fun createDrawerDestinationItem(
        itemId: Int,
        titleRes: Int,
        iconRes: Int,
        dividerBefore: Boolean = false,
        groupStart: Boolean = false,
        groupEnd: Boolean = false
    ): DrawerNavigationView.DrawerItem {
        return DrawerNavigationView.DrawerItem(
            key = DrawerNavigationView.ItemKey.Destination(itemId),
            title = getString(titleRes),
            iconRes = iconRes,
            dividerBefore = dividerBefore,
            groupStart = groupStart,
            groupEnd = groupEnd
        )
    }

    private fun createDrawerFolderItem(
        drawerFolderItem: DrawerFolderItem,
        groupEnd: Boolean = false
    ): DrawerNavigationView.DrawerItem {
        val folder = drawerFolderItem.folder
        return DrawerNavigationView.DrawerItem(
            key = DrawerNavigationView.ItemKey.Folder(folder.id),
            title = folder.title.ifEmpty { getString(R.string.default_thing_folder_name) },
            folderBackground = folder.getBackground() ?: ThingBackground.pure(folder.getColor()),
            folderPrivate = folder.isPrivate,
            folderAuthenticated = mThingManager!!.isFolderPrivacyAuthenticated(folder.id),
            folderLevel = drawerFolderItem.level,
            hasChildFolders = drawerFolderItem.hasChildren,
            folderExpanded = mExpandedDrawerFolderIds.contains(folder.id),
            groupEnd = groupEnd
        )
    }

    private fun toggleDrawerFolderExpanded(folderId: Long) {
        if (mExpandedDrawerFolderIds.contains(folderId)) {
            mExpandedDrawerFolderIds.remove(folderId)
            updateDrawerFolderItems(animate = true, animatedFolderToggleId = folderId)
            return
        }

        val folder = mThingManager!!.getFolderById(folderId)
        if (folder != null &&
            shouldAuthenticateTransientPrivateFolderExpansion(folder)
        ) {
            authenticateThingFolder(folder, R.string.expand_private_thing_folder) {
                mExpandedDrawerFolderIds.add(folderId)
                updateDrawerFolderItems(animate = true, animatedFolderToggleId = folderId)
            }
        } else {
            mExpandedDrawerFolderIds.add(folderId)
            updateDrawerFolderItems(animate = true, animatedFolderToggleId = folderId)
        }
    }

    private fun shouldAuthenticateTransientPrivateFolderExpansion(
        folder: ThingFolder
    ): Boolean {
        return mThingManager!!.isFolderEffectivelyPrivate(folder.id) &&
            !mThingManager!!.isFolderPrivacyAuthenticated(folder.id)
    }

    private fun resetDrawerPrivateExpansionAuthentication() {
        // P1：私密认证已是会话级（共享 ThingManager 集合，切后台才清空），关抽屉不再清认证；
        // 仍把不在当前路径上的私密文件夹在抽屉里收起，保持抽屉整洁。
        if (mExpandedDrawerFolderIds.isEmpty()) {
            return
        }
        val currentPathIds = mThingManager!!.getProjection().folderPath.toHashSet()
        var changed = false
        val iterator = mExpandedDrawerFolderIds.iterator()
        while (iterator.hasNext()) {
            val folderId = iterator.next()
            val folder = mThingManager!!.getFolderById(folderId) ?: continue
            if (folder.isPrivate && !currentPathIds.contains(folderId)) {
                iterator.remove()
                changed = true
            }
        }
        if (changed) {
            updateDrawerFolderItems()
        }
    }

    private fun findDrawerSelectionKeyForCurrentProjection(): DrawerNavigationView.ItemKey {
        // The checked Drawer row is always the current Thing Scope (全部记事 root
        // or the current folder). All three statuses — including 回收站 — are
        // expressed by the status segmented capsule in the filter panel, not by a
        // Drawer row, so the Scope row stays selected while status changes.
        val currentFolderId = mThingManager!!.getProjection().currentFolderId
        if (currentFolderId != null) {
            findVisibleDrawerFolderKey(currentFolderId)?.let { return it }
        }
        return DrawerNavigationView.ItemKey.Destination(R.id.drawer_all_things)
    }

    private fun currentScopeBackground(): ThingBackground? {
        val folder = mThingManager?.getCurrentFolder() ?: return null
        return folder.getBackground() ?: ThingBackground.pure(folder.getColor())
    }

    private fun findVisibleDrawerFolderKey(
        folderId: Long
    ): DrawerNavigationView.ItemKey.Folder? {
        val path = mThingManager!!.getFolderPath(folderId)
        if (path.isEmpty()) return null

        var nearestVisibleFolder: ThingFolder? = null
        for (i in path.indices) {
            if (i > 0 && !mExpandedDrawerFolderIds.contains(path[i - 1].id)) {
                break
            }
            nearestVisibleFolder = path[i]
            if (i < path.size - 1 && !mExpandedDrawerFolderIds.contains(path[i].id)) {
                break
            }
        }
        return nearestVisibleFolder?.let {
            DrawerNavigationView.ItemKey.Folder(it.id)
        }
    }

    private fun updateCheckedDrawerItemForCurrentProjection() {
        checkDrawerItem(findDrawerSelectionKeyForCurrentProjection())
    }

    private fun expandDrawerFolderAncestors(folderId: Long) {
        val path = mThingManager!!.getFolderPath(folderId)
        for (i in 0 until path.size - 1) {
            mExpandedDrawerFolderIds.add(path[i].id)
        }
    }

    private fun openDrawerThingFolder(folder: ThingFolder) {
        if (shouldProtectFolderForAccess(folder.id)) {
            authenticateThingFolder(folder, R.string.open_private_thing_folder) {
                openDrawerThingFolderAfterAccess(folder, true)
            }
        } else {
            openDrawerThingFolderAfterAccess(folder, false)
        }
    }

    private fun openDrawerThingFolderAfterAccess(
        folder: ThingFolder,
        authenticated: Boolean
    ) {
        mDrawerLayout!!.closeDrawer(GravityCompat.START)
        saveCurrentProjectionScrollState()
        // Selecting a folder Scope preserves the current status and type filter
        // (the three dimensions are orthogonal). openFolderPath keeps both.
        expandDrawerFolderAncestors(folder.id)
        if (folder.isPrivate) {
            mExpandedDrawerFolderIds.add(folder.id)
        }
        mThingManager!!.openFolderPath(folder.id, authenticated)
        checkDrawerItem(DrawerNavigationView.ItemKey.Folder(folder.id))
        refreshHomeAfterDrawerFolderNavigation()
    }

    private fun refreshHomeAfterDrawerFolderNavigation() {
        finishNewItemShiningBorderAnimationIfNeeded()
        clearOperationEmptyState()
        invalidateOptionsMenu()
        mRecyclerView!!.scrollToPosition(0)
        mAdapter!!.setShouldThingsAnimWhenAppearing(true)
        mAdapter!!.notifyDataSetChanged()
        updateHomeEmptyState()
        refreshActivitySurfaceAndHeader()
        mDrawerHeader!!.updateTexts()
        mFab!!.spread()
        updateDrawerFolderItems()
    }

    private fun saveCurrentProjectionScrollState() {
        val projectionKey = mThingManager?.getProjection()?.key() ?: return
        val state = mRecyclerView?.layoutManager?.onSaveInstanceState() ?: return
        mProjectionScrollStates[projectionKey] = state
        // 同时记忆该投影的沉浸位移，随滚动位置一起恢复。
        mProjectionRetractionStates[projectionKey] = mActivityHeader?.getRetractionOffset() ?: 0f
    }

    private fun restoreProjectionScrollStateOrTop(projectionKey: String?) {
        val recyclerView = mRecyclerView ?: return
        if (projectionKey == null) {
            recyclerView.scrollToPosition(0)
            requestActivityHeaderStateRefreshBeforeDraw(null)
            return
        }

        val state = mProjectionScrollStates[projectionKey]
        if (state == null) {
            recyclerView.scrollToPosition(0)
            requestActivityHeaderStateRefreshBeforeDraw(projectionKey)
            return
        }

        if (mThingManager?.getProjection()?.key() != projectionKey) {
            return
        }
        recyclerView.layoutManager?.onRestoreInstanceState(state)
        recyclerView.requestLayout()
        val savedRetraction = mProjectionRetractionStates[projectionKey] ?: 0f
        requestActivityHeaderStateRefreshBeforeDraw(projectionKey, savedRetraction)
    }

    private fun requestActivityHeaderStateRefreshBeforeDraw(
        projectionKey: String?,
        restoreRetraction: Float = 0f
    ) {
        val recyclerView = mRecyclerView ?: return
        val viewTreeObserver = recyclerView.viewTreeObserver
        if (!viewTreeObserver.isAlive) {
            requestActivityHeaderStateRefresh()
            return
        }

        viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (recyclerView.viewTreeObserver.isAlive) {
                    recyclerView.viewTreeObserver.removeOnPreDrawListener(this)
                }
                if (projectionKey == null || mThingManager?.getProjection()?.key() == projectionKey) {
                    mActivityHeader?.updateAll(findFirstVisibleThingListPosition(), false)
                    // 恢复该投影记忆的沉浸位移：仅当恢复到的滚动位置已完全折叠时才应用，否则维持
                    // 显示（避免"顶栏已隐藏但标题未折叠"的错乱；未折叠时由 updateHeader 不变量兜底）。
                    if (restoreRetraction > 0f && mActivityHeader?.isFullyCollapsed() == true) {
                        mActivityHeader?.setRetractionOffset(restoreRetraction, false)
                    }
                }
                return true
            }
        })
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        val itemId = item.itemId
        if (itemId == R.id.act_search) {
            toggleSearching(true)
        } else if (itemId == R.id.act_finish_all) {
            // Recursively finish every underway Thing in the current scope. Wording
            // follows scope: "全部完成" at root, "完成文件夹中所有记事" inside a folder.
            confirmFinishAllThingsInScope(mThingManager!!.getCurrentFolder())
        } else if (itemId == R.id.act_restore_all) {
            // Finished view restores finished Things to underway; recycle bin restores
            // trashed Things to their pre-trash state. Current scope; folder wording
            // inside a folder.
            val folder = mThingManager!!.getCurrentFolder()
            if (mApp!!.getStatus() == Def.ThingStatus.DELETED) {
                confirmRestoreTrashedThingsInScope(folder)
            } else {
                confirmUnfinishAllThingsInScope(folder)
            }
        } else if (itemId == R.id.act_delete_all) {
            // Finished view: recursively move every finished Thing in the current
            // scope to the recycle bin. "全部删除" at root, folder wording in a folder.
            confirmTrashAllFinishedInScope(mThingManager!!.getCurrentFolder())
        } else if (itemId == R.id.act_delete_all_forever) {
            // Recycle bin: recursively delete forever every trashed Thing in the
            // current scope. "全部永久删除" at root, folder wording in a folder.
            confirmDeleteForeverAllInScope(mThingManager!!.getCurrentFolder())
        } else if (itemId == R.id.act_sort_by_alarm) {
            finishNewItemShiningBorderAnimationIfNeeded()
            mRecyclerView!!.scrollToPosition(0)
            mActivityHeader!!.reset(true)
            mFab!!.showFromBottom()
            mThingManager!!.updateLocationsByAlarmTime()
            mAdapter!!.setShouldThingsAnimWhenAppearing(true)
            mAdapter!!.notifyDataSetChanged()
            AppWidgetHelper.updateAllThingsListAppWidgets(mApp)
        } else if (itemId == R.id.act_select_color) {
            dismissSnackbars()
            mColorPicker!!.setAnchor(findViewById(R.id.act_select_color))
            mColorPicker!!.show()
        } else if (itemId == R.id.act_toggle_current_folder_private) {
            mThingManager!!.getCurrentFolder()?.let {
                toggleThingFolderPrivate(it)
                invalidateOptionsMenu()
            }
        } else if (itemId == R.id.act_share_current_folder) {
            shareCurrentFolder()
        } else if (itemId == R.id.act_move_current_folder_to_folder) {
            mThingManager!!.getCurrentFolder()?.let {
                showMoveThingFolderDialog(it)
            }
        } else if (itemId == R.id.act_dissolve_current_folder) {
            mThingManager!!.getCurrentFolder()?.let {
                showDissolveThingFolderDialog(
                    it,
                    HomeActionWordingHelper.StructuralTarget.CURRENT_FOLDER
                )
            }
        } else if (itemId == R.id.act_delete_current_folder) {
            mThingManager!!.getCurrentFolder()?.let {
                showDeleteThingFolderDialogForCurrentState(it)
            }
        } else if (itemId == R.id.act_color_info) {
            showCurrentFolderColorInfoDialog()
        }
        return super.onOptionsItemSelected(item)
    }

    private fun showCurrentFolderColorInfoDialog() {
        // Reuse the Detail screen's colour-information dialog for the open Folder,
        // inspecting the Folder's own pure colour or gradient background.
        val background = getCurrentFolderBackgroundForChrome() ?: return
        val df = ColorInfoDialogFragment()
        df.setThingBackground(background)
        df.show(supportFragmentManager, ColorInfoDialogFragment.TAG)
    }

    private var lastClickBack: Long = -1

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        // super 链是 androidx ActivityResult API 的分发入口；registry 的 requestCode 从
        // 0x10000 起，与旧式常量不冲突（DetailActivity 曾因缺 super 丢过 MediaProjection 结果）。
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == Def.Communication.REQUEST_ACTIVITY_DETAIL) {
            if (data != null) updateMainUi(data, resultCode)
        } else if (requestCode == Def.Communication.REQUEST_ACTIVITY_SETTINGS) {
            if (resultCode == Def.Communication.RESULT_UPDATE_DRAWER_HEADER_DONE) {
                mDrawerHeader!!.updateDrawerHeader()
            }
        }
    }

    private fun updateMainUi(data: Intent) {
        val resultCode = data.getIntExtra(
            Def.Communication.KEY_RESULT_CODE,
            Def.Communication.RESULT_NO_UPDATE
        )
        updateMainUi(data, resultCode)
    }

    private fun updateMainUi(data: Intent, resultCode: Int) {
        if (returnPresentation != null && !publishingReturn) {
            returnResults += Intent(data) to resultCode
            return
        }
        if (collectReceivedContentUpdate(data)) {
            if (mReceivedContentUpdate != null) publishReceivedContentUpdateWhenVisible()
            return
        }
        if (mReceivedContentUpdate != null) {
            if (resultCode == Def.Communication.RESULT_NO_UPDATE ||
                resultCode == Def.Communication.RESULT_UPDATE_THING_DONE_TYPE_SAME ||
                resultCode == Def.Communication.RESULT_UPDATE_THING_DONE_TYPE_DIFFERENT) {
                publishReceivedContentUpdateWhenVisible()
                return
            }
            clearReceivedContentUpdate()
            App.setJustNotifyAll(true)
        }
        Log.i(TAG, "updateMainUi called, resultCode[$resultCode]")
        finishNewItemShiningBorderAnimationIfNeeded()
        mUpdateMainUiInOnResume = false
        dismissSnackbars()
        when (resultCode) {
            Def.Communication.RESULT_JUST_NOTIFY_DATASET_CHANGED ->
                postListResult({
                    justNotifyAll()
                    mUpdateMainUiInOnResume = true
                    mRemoteIntent = null
                }, 560)
            Def.Communication.RESULT_CREATE_THING_DONE ->
                updateMainUiForCreateDone(data)
            Def.Communication.RESULT_CREATE_BLANK_THING ->
                postListResult({
                    mNormalSnackbar!!.setMessage(R.string.sb_cannot_be_blank)
                    mNormalSnackbar!!.show()
                    mUpdateMainUiInOnResume = true
                    if (mCanSeeUi) {
                        App.setSomethingUpdatedSpecially(false)
                    }
                    mRemoteIntent = null
                }, 560)
            Def.Communication.RESULT_ABANDON_NEW_THING ->
                postListResult({
                    mNormalSnackbar!!.setMessage(R.string.sb_abandon_new_thing)
                    mNormalSnackbar!!.show()
                    mUpdateMainUiInOnResume = true
                    if (mCanSeeUi) {
                        App.setSomethingUpdatedSpecially(false)
                    }
                    mRemoteIntent = null
                }, 560)
            Def.Communication.RESULT_UPDATE_THING_DONE_TYPE_SAME ->
                updateMainUiForUpdateSameType(data)
            Def.Communication.RESULT_UPDATE_THING_DONE_TYPE_DIFFERENT ->
                updateMainUiForUpdateDifferentType(data)
            Def.Communication.RESULT_UPDATE_THING_STATE_DIFFERENT ->
                updateMainUiForUpdateDifferentState(data)
            Def.Communication.RESULT_STICKY_THING_OR_CANCEL ->
                updateMainUiForStickyOrCancel(data)
            Def.Communication.RESULT_DOING_OR_CANCEL ->
                updateMainUiForDoingOrCancel(data)
            else -> {
                // RESULT_NO_UPDATE and any other
                if (mRemoteIntent == null) {
                    mUpdateMainUiInOnResume = true
                    if (mCanSeeUi) {
                        App.setSomethingUpdatedSpecially(false)
                        App.setJustNotifyAll(false)
                    }
                } else {
                    val mRemoteIntentResultCode = mRemoteIntent!!.getIntExtra(
                        Def.Communication.KEY_RESULT_CODE, Def.Communication.RESULT_NO_UPDATE
                    )
                    if (mRemoteIntentResultCode == Def.Communication.RESULT_NO_UPDATE) {
                        postListResult({
                            mAdapter!!.tryToNotify()
                            mUpdateMainUiInOnResume = true
                            if (mCanSeeUi) {
                                App.setSomethingUpdatedSpecially(false)
                            }
                            mRemoteIntent = null
                        }, 540)
                    } else {
                        updateMainUi(mRemoteIntent!!, mRemoteIntentResultCode)
                    }
                }
            }
        }
    }

    private fun getResultThingIndex(data: Intent): Int {
        return data.getIntExtra(Def.Communication.KEY_POSITION, -1)
    }

    private fun isResultListProjectionCurrent(data: Intent): Boolean {
        val resultProjection = data.getStringExtra(Def.Communication.KEY_LIST_PROJECTION)
            ?: return false
        return resultProjection == mThingManager!!.getProjection().key()
    }

    private fun getResultOldListPosition(data: Intent, thingIndex: Int): Int {
        if (!isResultListProjectionCurrent(data)) return -1
        val listPosition = data.getIntExtra(Def.Communication.KEY_LIST_POSITION, -1)
        if (listPosition >= 0) return listPosition
        return getVisibleListPositionForThingIndex(thingIndex)
    }

    private fun getVisibleListPositionForResultThing(data: Intent, thingIndex: Int): Int {
        val thing: Thing? = data.getParcelableExtra(Def.Communication.KEY_THING)
        if (thing != null) {
            val listPosition = mThingManager!!.getListPositionForThingId(thing.id)
            if (listPosition >= 0) return listPosition
        }
        if (!isResultListProjectionCurrent(data)) return -1
        return getVisibleListPositionForThingIndex(thingIndex)
    }

    private fun getVisibleListPositionForThingIndex(thingIndex: Int): Int {
        val things = mThingManager!!.getThings() ?: return -1
        if (thingIndex < 0 || thingIndex >= things.size) return -1
        val thing = things[thingIndex] ?: return -1
        return mThingManager!!.getListPositionForThingId(thing.id)
    }

    private fun notifyListItemChangedOrRefresh(listPosition: Int) {
        if (listPosition >= 0 && listPosition < mAdapter!!.getItemCount()) {
            mAdapter!!.notifyItemChanged(listPosition)
        } else {
            mAdapter!!.notifyDataSetChanged()
        }
    }

    private fun notifyListItemRemovedOrRefresh(listPosition: Int) {
        if (listPosition >= 0 && listPosition < mAdapter!!.getItemCount()) {
            mAdapter!!.notifyItemRemoved(listPosition)
        } else {
            mAdapter!!.notifyDataSetChanged()
        }
    }

    private fun updateMainUiForCreateDone(data: Intent) {
        if (App.isSearching) {
            toggleSearching(false)
        }

        // Creating a new Thing always returns the list to the "全部类型" type
        // filter while keeping the current Scope and status, so the new Thing is
        // visible regardless of its type (creation never presets a type). Reset
        // before the projection reloads below. When the filter actually changed,
        // the whole projection (which things show, and every Folder Card's
        // thumbnails) changes, so a full reload+rebind is needed rather than a
        // targeted insert.
        val typeFilterWasReset = mThingManager!!.hasCustomTypeFilter()
        if (typeFilterWasReset) {
            mThingManager!!.setTypeFilterMask(ThingWidgetInfo.TYPE_FILTER_ALL, false)
        }

        if (isShortcutCreateFolderResult(data)) {
            updateMainUiForShortcutFolderCreateDone(data)
            return
        } else if (mApp!!.getStatus() != Def.ThingStatus.UNDERWAY) {
            mFab!!.spread()
            mApp!!.setStatus(Def.ThingStatus.UNDERWAY, true)
            invalidateOptionsMenu()
            mRecyclerView!!.scrollToPosition(0)
            mAdapter!!.setShouldThingsAnimWhenAppearing(false)
            mAdapter!!.notifyDataSetChanged()
            mActivityHeader!!.reset(false)
        }

        updateDrawerFolderItems()
        updateCheckedDrawerItemForCurrentProjection()

        val createdDone = data.getBooleanExtra(Def.Communication.KEY_CREATED_DONE, false)
        val justNotifyAll = App.justNotifyAll()
        val thingToCreate: Thing = data.getParcelableExtra(Def.Communication.KEY_THING)!!

        postListResult(create@{
            if (!createdDone) {
                mThingManager!!.create(thingToCreate, true, true)
            }
            // 外部新建也可能与另一条详情的返回重合；这时新项已纳入最终展示差异，
            // 不能再留下 300+300ms 的插入通知和滚动揭示。
            if (publishingReturn) {
                afterUpdateMainUiForCreateDone()
                return@create
            }
            if (typeFilterWasReset) {
                // The type filter changed back to 全部类型: reload the whole
                // projection so non-matching siblings reappear and every Folder
                // Card's thumbnails rebuild for all types, then rebind fully.
                finishNewItemShiningBorderAnimationIfNeeded()
                mThingManager!!.loadThings()
                mAdapter!!.setShouldThingsAnimWhenAppearing(false)
                mAdapter!!.notifyDataSetChanged()
                afterUpdateMainUiForCreateDone()
                return@create
            }
            postListResult(reveal@{
                if (publishingReturn) {
                    afterUpdateMainUiForCreateDone()
                    return@reveal
                }
                finishNewItemShiningBorderAnimationIfNeeded()
                val newId = thingToCreate.id
                val newListPosition = mThingManager!!.getListPositionForThingId(newId)
                val bg: ThingBackground? = thingToCreate.getBackground()
                // The ordinary same-list insert scrolls the new card fully into
                // view (below the toolbar) before revealing. justNotifyAll rebuilds
                // the whole list, so it keeps the immediate in-place reveal.
                val gateOnScroll = newListPosition >= 0 && !justNotifyAll
                if (gateOnScroll) {
                    beginGatedNewItemReveal(newListPosition, bg)
                }
                if (newListPosition >= 0) {
                    mAdapter!!.armNewItemAnimation(newListPosition, newId,
                        object : ThingsAdapter.OnNewItemBoundListener {
                            override fun onNewItemBound(
                                listPosition: Int,
                                holder: BaseThingsAdapter.BaseThingViewHolder?
                            ) {
                                onNewItemHolderBound(holder, bg)
                            }
                        })
                }
                if (justNotifyAll) {
                    justNotifyAll()
                } else {
                    if (newListPosition >= 0) {
                        mAdapter!!.notifyItemInserted(newListPosition)
                        scrollNewItemFullyIntoViewThenReveal(newListPosition)
                    } else {
                        mAdapter!!.notifyDataSetChanged()
                    }
                }
                afterUpdateMainUiForCreateDone()
            }, 300)
        }, 300)
    }

    private fun updateMainUiForShortcutFolderCreateDone(data: Intent) {
        openExternalProjectionFromIntent(data, shouldThingsAnimWhenAppearing = true)
        App.setJustNotifyAll(false)
        afterUpdateMainUiForCreateDone()
    }

    private fun isShortcutCreateFolderResult(data: Intent): Boolean {
        if (data.getStringExtra(Def.Communication.KEY_SENDER_NAME) != ShortcutActivity.TAG) {
            return false
        }
        return data.getLongExtra(Def.Communication.KEY_FOLDER_ID, Long.MIN_VALUE) != Long.MIN_VALUE
    }

    private fun afterUpdateMainUiForCreateDone() {
        if (mModeManager!!.getCurrentMode() == ModeManager.SELECTING) {
            updateSelectingUi(false)
        }
        refreshActivitySurfaceAndHeader()
        clearOperationEmptyState()
        updateHomeEmptyState()
        mDrawerHeader!!.updateTexts()
        mUpdateMainUiInOnResume = true
        if (mCanSeeUi) {
            App.setSomethingUpdatedSpecially(false)
        }
        mRemoteIntent = null
    }

    private fun updateMainUiForUpdateSameType(data: Intent) {
        @Thing.Type val typeBefore: Int = data.getIntExtra(
            Def.Communication.KEY_TYPE_BEFORE, Thing.NOTE
        )
        val contentUpdatedThing: Thing? = data.getParcelableExtra(Def.Communication.KEY_THING)
        val justNotifyAll = App.justNotifyAll()
        Log.i(TAG, "updateMainUiForUpdateSameType called, "
            + "typeBefore[" + typeBefore + "], "
            + "justNotifyAll[" + justNotifyAll + "]")
        postListResult({
            finishNewItemShiningBorderAnimationIfNeeded()
            Log.i(TAG, "updateMainUiForUpdateSameType: delayed Runnable started.")
            @Thing.State var thingState: Int = Thing.UNDERWAY
            if (contentUpdatedThing != null) {
                thingState = contentUpdatedThing.state
            }
            if (justNotifyAll) {
                justNotifyAll()
            } else if (Thing.isStateMatchStatus(thingState, mApp!!.getStatus())) {
                val thingIndex = getResultThingIndex(data)
                val listPosition = getVisibleListPositionForResultThing(data, thingIndex)
                if (thingIndex < 0) {
                    justNotifyAll(false)
                    mRemoteIntent = null
                    return@postListResult
                }
                Log.i(TAG, "type and state match current status, "
                    + "thingIndex[" + thingIndex + "], "
                    + "list position[" + listPosition + "], "
                    + "isSearching[" + App.isSearching + "]")
                if (!App.isSearching) {
                    notifyListItemChangedOrRefresh(listPosition)
                } else {
                    val things: MutableList<Thing?> = mThingManager!!.getThings()!!
                    if (thingIndex > 0 && thingIndex < things.size) {
                        val thing: Thing = things[thingIndex]!!
                        if (thing.matchSearchRequirement(
                                mEtSearch!!.text.toString(),
                                mColorPicker!!.getPickedColor()
                            )
                        ) {
                            notifyListItemChangedOrRefresh(listPosition)
                        } else {
                            mThingManager!!.searchThings(
                                mEtSearch!!.text.toString(),
                                mColorPicker!!.getPickedColor()
                            )
                            mAdapter!!.notifyDataSetChanged()
                        }
                        handleSearchResults()
                    }
                }
                if (mModeManager!!.getCurrentMode() == ModeManager.SELECTING) {
                    updateSelectingUi(false)
                }
            }
            mDrawerHeader!!.updateCompletionRate()
            updateHomeEmptyState()
            mUpdateMainUiInOnResume = true
            if (mCanSeeUi) {
                App.setSomethingUpdatedSpecially(false)
            }
            mRemoteIntent = null
        }, 560)
    }

    private fun updateMainUiForUpdateDifferentType(data: Intent) {
        val thing: Thing = data.getParcelableExtra(Def.Communication.KEY_THING)!!
        @Thing.Type val typeBefore: Int = data.getIntExtra(
            Def.Communication.KEY_TYPE_BEFORE, Thing.NOTE
        )

        val justNotifyAll = App.justNotifyAll()
        postListResult({
            finishNewItemShiningBorderAnimationIfNeeded()
            val type = thing.type
            val curStatus = mApp!!.getStatus()
            val limitMatched = Thing.isStateMatchStatus(Thing.UNDERWAY, curStatus)
            val thingIndex = getResultThingIndex(data)
            val oldListPosition = getResultOldListPosition(data, thingIndex)
            if (thingIndex < 0) {
                justNotifyAll(false)
                mRemoteIntent = null
                return@postListResult
            }

            if (justNotifyAll || limitMatched) {
                justNotifyAll()
            } else if (Thing.isStateMatchStatus(Thing.UNDERWAY, curStatus)) {
                if (App.isSearching) {
                    notifyListItemRemovedOrRefresh(oldListPosition)
                    handleSearchResults()
                } else {
                    notifyListItemRemovedOrRefresh(oldListPosition)
                }
                if (mModeManager!!.getCurrentMode() == ModeManager.SELECTING) {
                    updateSelectingUi(false)
                }
            }

            mDrawerHeader!!.updateCompletionRate()
            markOperationEmptyStateIfCurrentProjectionEmpty()
            mUpdateMainUiInOnResume = true
            if (mCanSeeUi) {
                App.setSomethingUpdatedSpecially(false)
            }
            mRemoteIntent = null
        }, 560)
    }

    private fun updateMainUiForUpdateDifferentState(data: Intent) {
        val thing: Thing = data.getParcelableExtra(Def.Communication.KEY_THING)!!
        @Thing.State val stateAfter: Int = data.getIntExtra(
            Def.Communication.KEY_STATE_AFTER, Thing.UNDERWAY
        )
        val thingIndex = data.getIntExtra(Def.Communication.KEY_POSITION, 1)
        val oldListPosition = getResultOldListPosition(data, thingIndex)
        val justNotifyAll = App.justNotifyAll()
        Log.i(TAG, "updateMainUiForUpdateDifferentState called, "
            + "stateAfter[" + stateAfter + "], "
            + "thingIndex[" + thingIndex + "], "
            + "listPosition[" + oldListPosition + "], "
            + "justNotifyAll[" + justNotifyAll + "]")

        if (mStateToUndoFrom != stateAfter) {
            dismissSnackbars()
        }

        celebrateHabitGoalFinish(thing, thing.state, stateAfter)

        postListResult({
            finishNewItemShiningBorderAnimationIfNeeded()
            Log.i(TAG, "updateMainUiForUpdateDifferentState: delayed Runnable started.")
            val type = thing.type
            val curStatus = mApp!!.getStatus()
            val limitMatched = Thing.isStateMatchStatus(stateAfter, curStatus)
            if (thingIndex < 0) {
                justNotifyAll(false)
                mRemoteIntent = null
                return@postListResult
            }
            Log.i(TAG, "type[" + type + "], "
                + "curStatus[" + curStatus + "], "
                + "limitMatched[" + limitMatched + "]")
            if (justNotifyAll || limitMatched) {
                justNotifyAll()
            } else if (Thing.isStateMatchStatus(thing.state, curStatus)) {
                mUndoThings!!.add(thing)
                mThingsIdsToUpdateWidget!!.add(thing.id)
                mUndoPositions!!.add(thingIndex)
                mUndoLocations!!.add(thing.location)
                mStateToUndoFrom = stateAfter
                notifyListItemRemovedOrRefresh(oldListPosition)
                updateUIAfterStateUpdated(
                    stateAfter,
                    mRecyclerView!!.itemAnimator!!.removeDuration, false
                )
            }

            mUpdateMainUiInOnResume = true
            if (mCanSeeUi) {
                App.setSomethingUpdatedSpecially(false)
            }
            mRemoteIntent = null
        }, 560)
    }

    private fun updateMainUiForStickyOrCancel(data: Intent) {
        val thing: Thing = data.getParcelableExtra(Def.Communication.KEY_THING)!!
        val isStickyBefore = thing.location > 0 // just used for log
        val thingIndex = getResultThingIndex(data)
        val oldListPosition = getResultOldListPosition(data, thingIndex)
        val newListPosition = mThingManager!!.getListPositionForThingId(thing.id)
        val justNotifyAll = App.justNotifyAll()
        Log.i(TAG, "updateMainUiForStickyOrCancel called, "
            + "isStickyBefore[" + isStickyBefore + "], "
            + "oldListPosition[" + oldListPosition + "], "
            + "newListPosition[" + newListPosition + "], "
            + "justNotifyAll[" + justNotifyAll + "]")

        postListResult({
            finishNewItemShiningBorderAnimationIfNeeded()
            Log.i(TAG, "updateMainUiForStickyOrCancel: delayed Runnable started.")
            if (justNotifyAll) {
                justNotifyAll()
            } else if (oldListPosition != -1 && newListPosition != -1) {
                mAdapter!!.notifyItemMoved(oldListPosition, newListPosition)
                postListResult({
                    finishNewItemShiningBorderAnimationIfNeeded()
                    mAdapter!!.notifyItemChanged(newListPosition)
                }, mRecyclerView!!.itemAnimator!!.moveDuration)
            } else {
                mAdapter!!.notifyDataSetChanged()
            }

            mDrawerHeader!!.updateCompletionRate()
            mUpdateMainUiInOnResume = true
            if (mCanSeeUi) {
                App.setSomethingUpdatedSpecially(false)
            }
            mRemoteIntent = null
        }, 560)
    }

    private fun updateMainUiForDoingOrCancel(data: Intent) {
        Log.i(TAG, "updateMainUiForDoingOrCancel called")
        val thing: Thing = data.getParcelableExtra(Def.Communication.KEY_THING)!!
        val justNotifyAll = App.justNotifyAll()
        postListResult({
            finishNewItemShiningBorderAnimationIfNeeded()
            Log.i(TAG, "updateMainUiForDoingOrCancel: delayed Runnable started.")
            if (justNotifyAll) {
                justNotifyAll()
            } else {
                val listPosition = mThingManager!!.getListPositionForThingId(thing.id)
                if (listPosition != -1) {
                    mAdapter!!.notifyItemChanged(listPosition)
                } else {
                    mAdapter!!.notifyDataSetChanged()
                }
                mUpdateMainUiInOnResume = true
                mRemoteIntent = null
                if (mCanSeeUi) {
                    App.setSomethingUpdatedSpecially(false)
                }
            }
        }, 560)
    }

    /** 只延后不可见抽屉的展示；数据库读取、当前列表和已打开的抽屉仍按原顺序更新。 */
    private fun deferHiddenReturnDrawerRefresh(): Boolean {
        if (returnPresentation == null || mDrawerLayout?.isDrawerVisible(GravityCompat.START) == true) return false
        returnDrawerRefreshPending = true
        return true
    }

    private fun justNotifyAll(shouldThingsAnimWhenAppearing: Boolean = true) {
        if (returnPresentation != null && !publishingReturn) {
            returnNeedsRefresh = true
            return
        }
        clearReceivedContentUpdate()
        finishNewItemShiningBorderAnimationIfNeeded()
        if (App.isSearching) {
            mThingManager!!.searchThings(mEtSearch!!.text.toString(), mColorPicker!!.getPickedColor())
            handleSearchResults()
        } else {
            mThingManager!!.loadThings()
        }

        refreshActivitySurfaceAndHeader()
        if (!deferHiddenReturnDrawerRefresh()) {
            mDrawerHeader!!.updateCompletionRate()
            updateDrawerFolderItems()
        }

        if (mModeManager!!.getCurrentMode() == ModeManager.SELECTING) {
            updateSelectingUi(false)
        }

        mAdapter!!.setShouldThingsAnimWhenAppearing(shouldThingsAnimWhenAppearing)
        mAdapter!!.notifyDataSetChanged()
        updateHomeEmptyState()

        if (mCanSeeUi) {
            App.setSomethingUpdatedSpecially(false)
            App.setJustNotifyAll(false)
        }

        mUpdateMainUiInOnResume = true
    }

    override fun initMembers() {
        mApp = application as App
        mThingManager = ThingManager.getInstance(mApp)

        mUndoThings              = ArrayList()
        mUndoPositions           = ArrayList()
        mUndoLocations           = ArrayList()
        mUndoHabitRecords        = ArrayList()
        mThingsIdsToUpdateWidget = HashSet()
    }

    override fun findViews() {
        mRevealLayout = f(R.id.reveal_layout)
        mShiningBorder = f(R.id.shining_border)
        // 全屏与卡片级光带统一从右下角起步：底边向左 → 左边向上 → 顶边向右 → 右边向下。
        // 只在这里设置一次，之后的卡片级覆写与 restoreShiningBorderDefaults 都不改起点角，
        // 避免出现一次右下、一次左下。
        mShiningBorder!!.setStartCorner(ShiningBorder.START_BOTTOM_RIGHT)
        mShiningBorder!!.setStrokeWidth(8 * resources.displayMetrics.density)
        mShiningBorder!!.setAnimationDuration(1290)
        mShiningBorderDefaultStroke          = mShiningBorder!!.getStrokeWidth()
        mShiningBorderDefaultCornerRadius    = mShiningBorder!!.getCornerRadius()
        mShiningBorderDefaultDuration        = mShiningBorder!!.getAnimationDuration()
        mShiningBorderDefaultParticleBaseSize = 2.2f * resources.displayMetrics.density
        mViewToReveal = f(R.id.view_to_reveal)
        mTvNoResult   = f(R.id.tv_no_result)
        updateSearchNoResult(0)
        mHomeEmptyState = f(R.id.home_empty_state)
        mIvHomeEmptyState = f(R.id.iv_home_empty_state)
        mTvHomeEmptyState = f(R.id.tv_home_empty_state)
        updateHomeEmptyState()

        mActionbar = f(R.id.actionbar)
        mViewInsideActionbar = f(R.id.view_inside_actionbar)
        mEtSearch = f(R.id.et_search)
        val contextualToolbar: Toolbar = f(R.id.contextual_toolbar)!!
        contextualToolbar.setTitleTextColor(ContextCompat.getColor(this, R.color.black_54p))
        val rlContextualToolbar: RelativeLayout = f(R.id.rl_contextual_toolbar)!!
        mColorPicker = ColorPicker(this, window.decorView, Def.PickerType.HUE_BUCKET)

        mDrawerLayout = f(R.id.drawer_layout)
        mDrawer       = f(R.id.drawer)

        val dhView: View = mDrawer!!.getHeaderView()
        mDrawerHeader = DrawerHeader(
            mApp!!,
            f(dhView, R.id.iv_drawer_header),
            f(dhView, R.id.tv_dh_location),
            f(dhView, R.id.tv_dh_completion_rate)
        )

        mFab = f(R.id.fab_create)

        mRecyclerView  = f(R.id.rv_things)
        mThingCardAppearancePanel = f(R.id.thing_card_appearance_panel)
        mThingCardAppearancePanel!!.setOnTouchListener { _, _ -> true }
        mThingCardAppearancePanel!!.addOnLayoutChangeListener {
                _, _, top, _, bottom, _, oldTop, _, oldBottom ->
            if (isThingCardAppearancePanelShowing() &&
                    bottom - top != oldBottom - oldTop) {
                requestThingCardAppearancePanelSpaceUpdate()
            }
        }
        mTvThingCardAppearanceTitle = f(R.id.tv_thing_card_appearance_title)
        mEtFolderCardAppearanceName = f(R.id.et_folder_card_appearance_name)
        mBtThingCardAppearanceChangeColor =
                f(R.id.bt_thing_card_appearance_change_color)
        mThingCardAppearanceEditor = f(R.id.tbe_thing_card_appearance)
        mThingCardAppearanceEditor!!.addOnLayoutChangeListener {
                _, _, top, _, bottom, _, oldTop, _, oldBottom ->
            if (isThingCardAppearancePanelShowing() && mTcaOnColorPage &&
                    bottom - top != oldBottom - oldTop) {
                requestThingCardAppearancePanelSpaceUpdate()
            }
        }
        mScrollTcaColorPage = f(R.id.scroll_tca_color_page)
        mScrollTcaColorPage?.addOnLayoutChangeListener {
                _, _, top, _, bottom, _, oldTop, _, oldBottom ->
            if (isThingCardAppearancePanelShowing() && mTcaOnColorPage &&
                    bottom - top != oldBottom - oldTop) {
                requestThingCardAppearancePanelSpaceUpdate()
            }
        }
        mSepTcaTop = f(R.id.sep_tca_top)
        mSepTcaBottom = f(R.id.sep_tca_bottom)
        mLlTcaAppearanceBody = f(R.id.scroll_tca_appearance_body)
        mLlTcaTitleRow = f(R.id.ll_thing_card_appearance_title_row)
        mLlTcaColorPageTitle = f(R.id.ll_tca_color_page_title)
        mBtTcaColorPageBack = f(R.id.bt_tca_color_page_back)
        mThingCardAppearanceEditor!!.setTitleView(f(R.id.tv_tca_color_page_title))
        mThingCardAppearanceEditor!!.setTitleIcon(mBtTcaColorPageBack)
        mLlThingCardAppearanceSource = f(R.id.ll_thing_card_appearance_source)
        mTvThingCardAppearanceSource = f(R.id.tv_thing_card_appearance_source)
        mLlThingCardAppearanceVideoFrame = f(R.id.ll_thing_card_appearance_video_frame)
        mIvThingCardAppearanceVideoFramePreview =
                f(R.id.iv_thing_card_appearance_video_frame_preview)
        mBtThingCardAppearanceVideoFramePrevious =
                f(R.id.bt_thing_card_appearance_video_frame_previous)
        mBtThingCardAppearanceVideoFrameNext =
                f(R.id.bt_thing_card_appearance_video_frame_next)
        mSeekThingCardAppearanceVideoFrame = f(R.id.seek_thing_card_appearance_video_frame)
        mLlThingCardAppearanceSpanControls =
                f(R.id.ll_thing_card_appearance_span_controls)
        mBtThingCardAppearanceSpanNormal = f(R.id.bt_thing_card_appearance_span_normal)
        mBtThingCardAppearanceSpanFull = f(R.id.bt_thing_card_appearance_span_full)
        mTvThingCardAppearanceMediaPosition =
                f(R.id.tv_thing_card_appearance_media_position)
        mTvFolderCardAppearanceSizeLabel = f(R.id.tv_folder_card_appearance_size_label)
        mLlThingCardAppearancePlacementControls =
                f(R.id.ll_thing_card_appearance_placement_controls)
        mBtThingCardAppearancePlacementTop = f(R.id.bt_thing_card_appearance_placement_top)
        mBtThingCardAppearancePlacementBottom = f(R.id.bt_thing_card_appearance_placement_bottom)
        mBtThingCardAppearancePlacementLeft = f(R.id.bt_thing_card_appearance_placement_left)
        mBtThingCardAppearancePlacementRight = f(R.id.bt_thing_card_appearance_placement_right)
        mBtThingCardAppearancePlacementBackground =
                f(R.id.bt_thing_card_appearance_placement_background)
        mLlThingCardAppearanceSideWidth = f(R.id.ll_thing_card_appearance_side_width)
        mTvThingCardAppearanceSideWidth = f(R.id.tv_thing_card_appearance_side_width)
        mSeekThingCardAppearanceSideWidth = f(R.id.seek_thing_card_appearance_side_width)
        mLlThingCardAppearanceContentLimit = f(R.id.ll_thing_card_appearance_content_limit)
        mTvThingCardAppearanceContentLimit = f(R.id.tv_thing_card_appearance_content_limit)
        mSeekThingCardAppearanceContentLimit =
                f(R.id.seek_thing_card_appearance_content_limit)
        mBtThingCardAppearancePreciseCrop = f(R.id.bt_thing_card_appearance_precise_crop)
        mLlThingCardAppearanceThumbnailRatio =
                f(R.id.ll_thing_card_appearance_thumbnail_ratio)
        mThingCardAppearanceRatioSlider =
                f(R.id.v_thing_card_appearance_ratio_slider)
        mTvThingCardAppearanceRatioOverriddenHint =
                f(R.id.tv_thing_card_appearance_ratio_overridden_hint)
        mLlThingCardAppearanceBackgroundControls =
                f(R.id.ll_thing_card_appearance_background_controls)
        mSeekThingCardAppearanceBackgroundMask =
                f(R.id.seek_thing_card_appearance_background_mask)
        mSeekThingCardAppearanceBackgroundHeight =
                f(R.id.seek_thing_card_appearance_background_height)
        mBtCancelThingCardAppearance = f(R.id.bt_cancel_thing_card_appearance)
        mBtConfirmThingCardAppearance = f(R.id.bt_confirm_thing_card_appearance)
        val adapter = ThingsAdapter(mApp, OnThingTouchedListener())
        mAdapter = ThingsAdapterWrapper(adapter)

        mActivityHeader = ActivityHeader(
            mApp!!, mRecyclerView!!,
            f(R.id.actionbar_shadow)!!,
            f(R.id.rl_header),
            f(R.id.tv_header_title),
            f(R.id.tv_header_subtitle)
        )
        mActivityHeader!!.setStatusBarView(f(R.id.view_status_bar))
        mActivityHeader!!.setStatusBarScrim(f(R.id.view_status_bar_scrim))
        mActivityHeader!!.setHeaderSpacerHeightListener { height ->
            requestActivityHeaderSpacerHeightUpdate(height)
        }

        val fl: FrameLayout = f(R.id.fl_things)!!
        mNormalSnackbar = Snackbar(mApp!!, Snackbar.NORMAL, fl, mFab)
        mSpeechUndoSnackbar = Snackbar(mApp!!, Snackbar.UNDO, fl, mFab)

        mModeManager = ModeManager(
            mApp, mDrawerLayout, mFab, mActivityHeader,
            rlContextualToolbar, contextualToolbar, OnNavigationIconClickedListener(),
            OnContextualMenuClickedListener(), mRecyclerView, adapter
        )
        mModeManager!!.setShouldShowPrivateContent(adapter.shouldShowPrivateContent())
        mModeManager!!.setBackNormalModeCallback {
            cancelThingCardAppearancePanel(false)
        }
        mModeManager!!.setBackNormalModeRequestHandler {
            if (isThingCardAppearancePanelShowing()) {
                cancelThingCardAppearancePanel(false)
                true
            } else {
                false
            }
        }
        mModeManager!!.setContextualToolbarVisibilityCallback { isShowing ->
            if (isShowing) {
                mTapReceive?.closeSlot(true)
                applyContextualStatusBarChrome()
            } else {
                applyHomeStatusBarChrome()
            }
        }
        mModeManager!!.setMenuItemsChangedCallback {
            refreshContextualToolbarForeground()
        }
        adapter.setModeManager(mModeManager)
        mActivityHeader!!.setModeManager(mModeManager!!)
        mActivityHeader!!.setFolderPathClickListener(
            object : ActivityHeader.FolderPathClickListener {
                override fun onFolderPathSegmentClicked(folderPathIndex: Int) {
                    navigateToFolderPathSegment(folderPathIndex)
                }
            }
        )
    }

    override fun initUI() {
        applyHomeStatusBarChrome()

        DisplayUtil.expandLayoutToStatusBarAboveLollipop(this)

        installStatusBarLayoutOffsetListener()
        updateStatusBarLayoutOffsets()

        // These two lines can make layout expand into statusbar on Kitkat and will not
        // influence the ui above Lollipop
        mDrawerLayout!!.fitsSystemWindows = false
        mDrawer!!.fitsSystemWindows = false

        mDrawerLayout!!.setScrimColor("#84000000".toColorInt())

        val decor: View = window.decorView
        decor.viewTreeObserver.addOnPreDrawListener(
            object : ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    initRecyclerViewUi()
                    mActivityHeader!!.computeFactors(mActionbar)
                    decor.viewTreeObserver.removeOnPreDrawListener(this)
                    return true
                }
            })

        openInitialExternalProjectionIfNeeded()

        updateDrawerFolderItems()
        checkDrawerItem(findDrawerSelectionKeyForCurrentProjection())

        refreshActivitySurfaceAndHeader()
        if (mModeManager!!.getCurrentMode() == ModeManager.SELECTING) {
            mModeManager!!.showContextualToolbar(false)
            mFab!!.shrinkWithoutAnim()
        }

        DisplayUtil.applyBottomInsetAsMargin(mFab)
        DisplayUtil.applyBottomInsetAsMargin(mThingCardAppearancePanel)
        // Immersive Thing List: rv reserves status bar + actionbar as top padding and
        // the nav bar as bottom padding from one callback (owns both, no clobber).
        DisplayUtil.applyImmersiveListInsetPadding(mRecyclerView)
    }

    private fun openInitialExternalProjectionIfNeeded() {
        val typeFilterMask = mInitialExternalTypeFilterMask
        mInitialExternalTypeFilterMask = null
        if (typeFilterMask != null) {
            applyExternalTypeFilterMask(typeFilterMask, loadThingsNow = false)
        }
        val folderId = mInitialExternalFolderId
        if (folderId == null) {
            if (typeFilterMask != null) {
                mThingManager!!.loadThings()
            }
            return
        }
        mInitialExternalFolderId = null
        openExternalFolderProjection(folderId, mInitialExternalFolderAuthenticated, refreshUi = false)
    }

    private fun getExternalTypeFilterMask(intent: Intent): Int? {
        if (!intent.hasExtra(Def.Communication.KEY_TYPE_FILTER_MASK)) return null
        return ThingWidgetInfo.normalizedTypeFilterMask(
            intent.getIntExtra(
                Def.Communication.KEY_TYPE_FILTER_MASK,
                ThingWidgetInfo.TYPE_FILTER_ALL
            )
        )
    }

    private fun applyExternalTypeFilterMask(typeFilterMask: Int, loadThingsNow: Boolean) {
        clearOperationEmptyState()
        mThingManager!!.setTypeFilterMask(typeFilterMask, loadThingsNow)
    }

    private fun openExternalProjectionFromIntent(
        intent: Intent,
        shouldThingsAnimWhenAppearing: Boolean = true
    ) {
        if (mModeManager!!.getCurrentMode() != ModeManager.NORMAL) {
            mModeManager!!.backNormalMode(0)
        }
        clearOperationEmptyState()
        if (App.isSearching) {
            toggleSearching(false)
        }
        val status = intent.getIntExtra(
            Def.Communication.KEY_STATUS,
            Def.ThingStatus.UNDERWAY
        )
        if (mApp!!.getStatus() != status) {
            mApp!!.setStatus(status, false)
        }
        val typeFilterMask = getExternalTypeFilterMask(intent) ?: ThingWidgetInfo.TYPE_FILTER_ALL
        applyExternalTypeFilterMask(typeFilterMask, loadThingsNow = false)
        val folderId = intent.getLongExtra(Def.Communication.KEY_FOLDER_ID, Long.MIN_VALUE)
        if (folderId == Long.MIN_VALUE) {
            // Root-scope external open: reset any stale folder path to "全部记事"
            // while keeping the intended status and type filter.
            mThingManager!!.navigateToFolderPathIndex(-1)
            checkDrawerItem(findDrawerSelectionKeyForCurrentProjection())
            refreshExternalProjectionUi(shouldThingsAnimWhenAppearing)
            return
        }
        val authenticated = intent.getBooleanExtra(
            Def.Communication.KEY_FOLDER_AUTHENTICATED,
            false
        )
        openExternalFolderProjection(
            folderId,
            authenticated,
            refreshUi = true,
            shouldThingsAnimWhenAppearing = shouldThingsAnimWhenAppearing
        )
    }

    private fun openExternalFolderProjection(
        folderId: Long,
        authenticated: Boolean,
        refreshUi: Boolean,
        shouldThingsAnimWhenAppearing: Boolean = true
    ) {
        val folder = mThingManager!!.getFolderById(folderId)
        if (folder == null || folder.isDeleted()) {
            // The configured/target folder is gone or trashed: persistently fall
            // back to the "全部记事" root scope, keeping the intended status/type.
            mThingManager!!.navigateToFolderPathIndex(-1)
            if (refreshUi) refreshExternalProjectionUi(shouldThingsAnimWhenAppearing)
            return
        }
        expandDrawerFolderAncestors(folder.id)
        if (folder.isPrivate) {
            mExpandedDrawerFolderIds.add(folder.id)
        }
        mThingManager!!.openFolderPath(folder.id, authenticated)
        checkDrawerItem(DrawerNavigationView.ItemKey.Folder(folder.id))
        if (refreshUi) refreshExternalProjectionUi(shouldThingsAnimWhenAppearing)
    }

    private fun refreshExternalProjectionUi(shouldThingsAnimWhenAppearing: Boolean = true) {
        finishNewItemShiningBorderAnimationIfNeeded()
        clearOperationEmptyState()
        invalidateOptionsMenu()
        mRecyclerView!!.scrollToPosition(0)
        mActivityHeader!!.reset(true)
        mAdapter!!.setShouldThingsAnimWhenAppearing(shouldThingsAnimWhenAppearing)
        mAdapter!!.notifyDataSetChanged()
        updateHomeEmptyState()
        refreshActivitySurfaceAndHeader()
        mDrawerHeader!!.updateTexts()
        mFab!!.spread()
        updateDrawerFolderItems()
        KeyboardUtil.hideKeyboard(window)
    }

    private fun installStatusBarLayoutOffsetListener() {
        val statusbar: View = f(R.id.view_status_bar)!!
        ViewCompat.setOnApplyWindowInsetsListener(statusbar) { _, insets ->
            updateStatusBarLayoutOffsets(resolveStatusBarTopInset(insets))
            insets
        }
        statusbar.requestApplyInsets()
    }

    private fun updateStatusBarLayoutOffsets() {
        val insets = ViewCompat.getRootWindowInsets(window.decorView)
        updateStatusBarLayoutOffsets(
                if (insets != null) {
                    resolveStatusBarTopInset(insets)
                } else {
                    DisplayUtil.getCurrentTopSystemInset(window.decorView)
                }
        )
    }

    private fun resolveStatusBarTopInset(insets: WindowInsetsCompat): Int {
        return getStatusBarTopInset(insets)
                .takeIf { it > 0 }
                ?: DisplayUtil.getCurrentTopSystemInset(window.decorView)
    }

    private fun getStatusBarTopInset(insets: WindowInsetsCompat): Int {
        return insets.getInsets(
                WindowInsetsCompat.Type.systemBars()
                        or WindowInsetsCompat.Type.displayCutout()
        ).top
    }

    private fun updateStatusBarLayoutOffsets(statusBarHeight: Int) {
        val density = resources.displayMetrics.density
        val actionBarSize = DisplayUtil.resolveActionBarSize(this)
        val headerTop = statusBarHeight + (IMMERSIVE_HEADER_TOP_DP * density).toInt()
        val belowChrome = statusBarHeight + actionBarSize

        // view_status_bar 现在是 fl_things 的子 View（FrameLayout.LayoutParams），高度设为 SB。
        val statusbar: View = f(R.id.view_status_bar)!!
        val slp = statusbar.layoutParams
        if (slp.height != statusBarHeight) {
            slp.height = statusBarHeight
            statusbar.requestLayout()
        }

        // 沉浸态状态栏保护罩，同为 SB 高。
        val statusbarScrim: View = f(R.id.view_status_bar_scrim)!!
        val sslp = statusbarScrim.layoutParams
        if (sslp.height != statusBarHeight) {
            sslp.height = statusBarHeight
            statusbarScrim.requestLayout()
        }

        val contextualStatusbar: View = f(R.id.view_contextual_status_bar)!!
        val contextualStatusbarLp = contextualStatusbar.layoutParams
        if (contextualStatusbarLp.height != statusBarHeight) {
            contextualStatusbarLp.height = statusBarHeight
            contextualStatusbar.requestLayout()
        }

        val contextualToolbarWrapper: RelativeLayout = f(R.id.rl_contextual_toolbar)!!
        val contextualToolbarLp =
                contextualToolbarWrapper.layoutParams as ViewGroup.MarginLayoutParams
        if (contextualToolbarLp.topMargin != 0) {
            contextualToolbarLp.topMargin = 0
            contextualToolbarWrapper.layoutParams = contextualToolbarLp
        }

        // Immersive Thing List: fl_things fills [0..screenH] (topMargin 0). The top
        // App Chrome floats over the list — actionbar at the status-bar offset, the
        // Activity Header title just below it, the actionbar shadow at the bottom of
        // the chrome — while rv_things reserves SB+AB via its own inset padding
        // (DisplayUtil.applyImmersiveListInsetPadding) so Thing Cards draw behind the
        // chrome and are exposed when it retracts. view_status_bar stays a persistent
        // top scrim (declared after fl_things, so it draws above the list).
        val fl: FrameLayout = f(R.id.fl_things)!!
        val dlp2 = fl.layoutParams as DrawerLayout.LayoutParams
        if (dlp2.topMargin != 0) {
            dlp2.setMargins(dlp2.leftMargin, 0, dlp2.rightMargin, dlp2.bottomMargin)
            fl.requestLayout()
        }

        setTopMarginIfChanged(mActionbar, statusBarHeight)
        setTopMarginIfChanged(f(R.id.rl_header), headerTop)
        setTopMarginIfChanged(mHomeEmptyState, belowChrome)
        setTopMarginIfChanged(f(R.id.actionbar_shadow), belowChrome)
    }

    private fun setTopMarginIfChanged(view: View?, topMargin: Int) {
        view ?: return
        val lp = view.layoutParams as? ViewGroup.MarginLayoutParams ?: return
        if (lp.topMargin != topMargin) {
            lp.topMargin = topMargin
            view.layoutParams = lp
        }
    }

    private fun applyHomeStatusBarChrome() {
        val surfaceBackground = applyThingsActivitySurfaceBackground()
        val representativeColor = surfaceBackground.representativeColor()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            window.statusBarColor = representativeColor
        }
        if (BackgroundUtil.isLight(surfaceBackground)) {
            DisplayUtil.darkStatusBar(this)
        } else {
            DisplayUtil.cancelDarkStatusBar(this)
        }
        applyHomeNavigationIconTintForAppearance()
        applyHomeToolbarIconRipples()
    }

    private fun applyThingsActivitySurfaceBackground(): ThingBackground {
        val background = getThingsActivitySurfaceBackground()
        val root = findViewById<View>(R.id.fl_things)
        BackgroundUtil.applyBackground(root, background)
        // Immersive Thing List：状态栏占位（view_status_bar）与 actionbar 连体——同为不透明 surface
        // 背景，一起随 Home Chrome Retraction 上移/回落。旧方案里它们靠 rv 的 top padding 使卡片不进
        // 其区、可透明；新方案卡片会滑到其下，显示时须不透明，否则透出卡片。渐变 Folder surface
        // 不能分别从各 View 顶部重画，否则 statusbar / actionbar / list 会出现色差边界；这里让
        // chrome 子 View 画整屏 surface 在自身位置上的切片。
        applyHomeChromeSurfaceBackground(mActionbar, root, background)
        applyHomeChromeSurfaceBackground(findViewById<View>(R.id.view_status_bar), root, background)
        applyImmersiveStatusBarScrim(f(R.id.view_status_bar_scrim)!!, background.representativeColor())
        mRecyclerView?.setBackgroundColor(Color.TRANSPARENT)
        return background
    }

    private fun applyHomeChromeSurfaceBackground(
        view: View?,
        root: View?,
        background: ThingBackground
    ) {
        if (view == null || root == null) return
        if (background.mode == ThingBackground.Mode.PURE) {
            BackgroundUtil.applyBackground(view, background)
        } else {
            view.background = ProjectedHomeChromeSurfaceDrawable(background, view, root)
        }
    }

    /**
     * Immersive Thing List 沉浸态状态栏保护罩渐变：顶部较实的 surface 派生色向下渐透到全透明。
     * 该罩固定在状态栏区、z 序在列表之上、顶部 chrome 之下——静止/显示态被连体的不透明状态栏底色
     * 盖住而不可见，只有顶部 chrome 完全收起后才露出，保护系统图标落在裸卡片上时的可读性。
     */
    private fun applyImmersiveStatusBarScrim(scrimView: View, surfaceColor: Int) {
        val rgb = surfaceColor and 0x00FFFFFF
        val top = (STATUS_BAR_SCRIM_TOP_ALPHA shl 24) or rgb
        // 两档线性渐变：顶部较实，从上到下匀速淡出，到最底一格 alpha 直接为 0——与其下裸卡片无缝
        // 衔接、不留分界线。不再设中间停靠点（那会让上半段偏实、只有下半段淡出，产生隐约的边）。
        scrimView.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(top, rgb) // rgb 的 alpha 为 0 = 底部全透明
        )
    }

    private fun getThingsActivitySurfaceBackground(): ThingBackground {
        val listBackgroundColor = ContextCompat.getColor(this, R.color.bg_activity_things)
        val folderBackground = getCurrentFolderBackgroundForChrome()
        return if (folderBackground == null) {
            ThingBackground.pure(listBackgroundColor)
        } else {
            BackgroundUtil.mutedSurfaceBackground(folderBackground, listBackgroundColor)
        }
    }

    private fun getCurrentFolderBackgroundForChrome(): ThingBackground? {
        val folder = mThingManager?.getCurrentFolder() ?: return null
        return folder.getBackground() ?: ThingBackground.pure(folder.getColor())
    }

    /**
     * 选择模式下确认弹窗（移动 / 完成 / 删除 / 恢复等）标题与确认按钮的配色：单选 1 个记事或
     * 文件夹时用该项自身的颜色；多选时用当前所在文件夹的颜色，根目录则用 accent+accent2 渐变。
     */
    private fun selectionDialogBackground(): ThingBackground {
        val things = mThingManager!!.getSelectedThings()?.filterNotNull() ?: emptyList()
        val folders = mThingManager!!.getSelectedFolders().toList()
        if (things.size + folders.size == 1) {
            things.firstOrNull()?.let {
                return it.getBackground() ?: ThingBackground.pure(it.getColor())
            }
            folders.first().let {
                return it.getBackground() ?: ThingBackground.pure(it.getColor())
            }
        }
        return getCurrentFolderBackgroundForChrome() ?: App.defaultAccentBackground
    }

    private fun refreshActivitySurfaceAndHeader(resetRetraction: Boolean = true) {
        if (mModeManager?.hasContextualStatusBar == true) {
            applyThingsActivitySurfaceBackground()
        } else {
            applyHomeStatusBarChrome()
        }
        detailReturnTransition?.onListChromeApplied()
        applyCreateFabBackgroundForCurrentProjection()
        mTapReceive?.refreshAppearance()
        mActivityHeader?.updateText()
        // Home Chrome Retraction 在切换范围 / 换状态 / 开关文件夹等刷新时复位为显示（R=0）。
        // 但原地改单项（updateUIAfterStateUpdated，保留滚动位置）传 resetRetraction=false 以保留
        // 沉浸态；随后的 pre-draw updateAll 会按当前滚动位置重算折叠，若已不再完全折叠则由
        // ActivityHeader 的不变量安全清零。
        if (resetRetraction) {
            mActivityHeader?.setRetractionOffset(0f, false)
        }
        // `updateText` rebuilds title constraints; re-apply the current scroll state before draw.
        requestActivityHeaderStateRefreshBeforeDraw(mThingManager?.getProjection()?.key())
    }

    private fun applyContextualStatusBarChrome() {
        val statusBar: View = f(R.id.view_contextual_status_bar)!!
        val toolbar: Toolbar = f(R.id.contextual_toolbar)!!
        val folderBackground = getCurrentFolderBackgroundForChrome()
        val background = folderBackground
            ?: App.defaultAccentBackground
        // 强调渐变（folderBackground 为空时即 accent+accent2）按深色背景处理，前景走白。
        val foreground = BackgroundUtil.onColor(background, BackgroundUtil.ON_ALPHA_PRIMARY)

        statusBar.visibility = View.VISIBLE
        // Apply to header wrapper for unified gradient spanning status bar + toolbar,
        // keeping the shadow view below it free of the gradient bleed.
        val headerWrapper: View = f(R.id.ll_contextual_header)!!
        BackgroundUtil.applyBackground(headerWrapper, background)
        statusBar.setBackgroundColor(Color.TRANSPARENT)
        toolbar.setBackgroundColor(Color.TRANSPARENT)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            window.statusBarColor = background.representativeColor()
        }
        if (BackgroundUtil.isLight(background)) {
            DisplayUtil.darkStatusBar(this)
        } else {
            DisplayUtil.cancelDarkStatusBar(this)
        }
        applyContextualToolbarForeground(toolbar, foreground)
    }

    private fun applyContextualToolbarForeground(toolbar: Toolbar, foreground: Int) {
        toolbar.setTitleTextColor(foreground)
        AppCompatResources.getDrawable(this, R.drawable.act_close)?.let { close ->
            toolbar.navigationIcon = DisplayUtil.opaqueTintDrawable(this, close, foreground)
        }
        toolbar.overflowIcon?.let { icon ->
            toolbar.overflowIcon = DisplayUtil.opaqueTintDrawable(this, icon, foreground)
        }
        val menu = toolbar.menu
        for (i in 0 until menu.size()) {
            val item = menu.getItem(i)
            val icon = item.icon ?: continue
            item.icon = DisplayUtil.opaqueTintDrawable(this, icon, foreground)
        }
        applyContextualToolbarIconRipples(toolbar)
    }

    private fun refreshContextualToolbarForeground() {
        val toolbar: Toolbar = f(R.id.contextual_toolbar)!!
        val folderBackground = getCurrentFolderBackgroundForChrome()
        // 根目录（folderBackground 为空）用 accent+accent2 渐变，按深色背景处理 → 前景走白；
        // 与 applyContextualStatusBarChrome 保持一致，避免渐变下前景被硬编码成黑色。
        val background = folderBackground ?: App.defaultAccentBackground
        val foreground = BackgroundUtil.onColor(background, BackgroundUtil.ON_ALPHA_PRIMARY)
        applyContextualToolbarForeground(toolbar, foreground)
        // Re-tint after the next layout pass to catch menu-item icons that
        // were lazily loaded after setVisible(true) — invisible items may
        // not have their icon drawable ready during the first tint pass.
        toolbar.post {
            applyContextualToolbarForeground(toolbar, foreground)
        }
    }

    /** 普通模式顶栏图标按钮：触摸 ripple 用当前文件夹色（根目录 = accent 渐变），居中、固定半径。 */
    private fun applyHomeToolbarIconRipples() {
        val toolbar = mActionbar ?: return
        val rippleBackground = getCurrentFolderBackgroundForChrome() ?: App.defaultAccentBackground
        applyToolbarIconRipples(toolbar) { radiusPx ->
            GradientRippleDrawable(
                rippleBackground, shapeOval = false, fixedRadiusPx = radiusPx, centered = true
            )
        }
    }

    /** 选择模式顶栏已铺文件夹色，图标 ripple 改为按其明暗自适应（根目录 = 偏白），同样居中、固定半径。 */
    private fun applyContextualToolbarIconRipples(toolbar: Toolbar) {
        val adaptive = BackgroundUtil.adaptiveRippleColor(getCurrentFolderBackgroundForChrome())
        val rgb = ThingBackground.pure(adaptive or 0xFF000000.toInt())
        val peak = ((adaptive ushr 24) and 0xFF) / 255f
        applyToolbarIconRipples(toolbar) { radiusPx ->
            GradientRippleDrawable(
                rgb, shapeOval = false, fixedRadiusPx = radiusPx, centered = true, peakAlphaOverride = peak
            )
        }
    }

    /**
     * 遍历系统 Toolbar 的内部子 view（导航 ImageButton、ActionMenuView 内的菜单项 / overflow），
     * 给每个设置由 [rippleFactory] 现造的 foreground ripple。子 view 在布局后才存在，故 post；
     * 菜单重建会重置 foreground，需在每次 chrome / 菜单刷新后重新调用。overflow 下拉里的菜单项
     * 由系统 PopupMenu 渲染，无法按文件夹色着色，保持系统默认。
     */
    private fun applyToolbarIconRipples(
        toolbar: Toolbar,
        rippleFactory: (radiusPx: Float) -> Drawable
    ) {
        toolbar.post {
            // 固定半径：与系统原生图标 ripple 同尺寸，且不随导航按钮 / 菜单项各自控件大小而变化。
            val radiusPx = resources.displayMetrics.density * TOOLBAR_ICON_RIPPLE_RADIUS_DP
            for (i in 0 until toolbar.childCount) {
                when (val child = toolbar.getChildAt(i)) {
                    is ActionMenuView -> {
                        for (j in 0 until child.childCount) {
                            child.getChildAt(j).apply {
                                background = null  // 去掉系统自带 ripple，避免与我们的叠成两层
                                foreground = rippleFactory(radiusPx)
                            }
                        }
                    }
                    is ImageButton -> child.apply {
                        background = null
                        foreground = rippleFactory(radiusPx)
                    }
                }
            }
        }
    }

    private fun applyCreateFabBackgroundForCurrentProjection() {
        val fab = mFab ?: return
        val appAccent = App.defaultAccentBackground.representativeColor()
        val folderBackground = getCurrentFolderBackgroundForChrome()
        if (folderBackground == null) {
            fab.setThingBackground(App.defaultAccentBackground, appAccent)
            // 根目录 FAB 是 accent+accent2 渐变（按深色处理），图标改为偏白。
            fab.imageTintList = ColorStateList.valueOf(ContextCompat.getColor(this, R.color.white_86p))
            // Root FAB shows the accent+accent2 gradient. Its ripple no longer previews
            // the random new-thing colour; the gradient pairs with a light (white)
            // overlay even though its representative colour is nominally light.
            // 0x3DFFFFFF == onColor(dark, 0.24f), matching the folder branch's alpha.
            val ripple = 0x3DFFFFFF
            fab.rippleColor = ripple
            fab.setForegroundRippleColor(ripple)
            return
        }

        val representativeColor = folderBackground.representativeColor()
        fab.setThingBackground(folderBackground, appAccent)
        fab.imageTintList = ColorStateList.valueOf(
            getFabIconColor(representativeColor)
        )
        val ripple = BackgroundUtil.onColor(representativeColor, 0.24f)
        fab.rippleColor = ripple
        fab.setForegroundRippleColor(ripple)
    }

    private fun getFabIconColor(backgroundColor: Int): Int {
        return if (BackgroundUtil.isLight(backgroundColor)) {
            ContextCompat.getColor(this, R.color.black_54p)
        } else {
            ContextCompat.getColor(this, R.color.white_86p)
        }
    }

    private fun initRecyclerViewUi() {
        computeSpanCount()

        if (!PermissionUtil.hasStoragePermission(this)
            && PermissionUtil.shouldRequestPermissionWhenLoadingThings(mThingManager!!.getThings())
        ) {
            doWithPermissionChecked(
                object : SimplePermissionCallback(this) {
                    override fun onGranted() {
                        if (mRestoredFromSavedState) {
                            initRecyclerViewRunnable.run()
                        } else {
                            mRecyclerView!!.postDelayed(initRecyclerViewRunnable, 240)
                        }
                    }

                    override fun onDenied() {
                        super.onDenied()
                        finish()
                    }
                },
                Def.Communication.REQUEST_PERMISSION_LOAD_THINGS,
                *PermissionUtil.getRequiredPermissionsForThings(
                    mThingManager!!.getThings()
                )
            )
        } else {
            // post here to make sure that animation plays well and completely
            if (mRestoredFromSavedState) {
                initRecyclerViewRunnable.run()
            } else {
                mRecyclerView!!.postDelayed(initRecyclerViewRunnable, 240)
            }
        }
    }

    /**
     * Focus on change of screen orientation.
     */
    override fun onConfigurationChanged(newConfig: Configuration) {
        mSwipeParticleAnimator.reset()
        mSwipeReturnOrNull?.cancel()
        super.onConfigurationChanged(newConfig)
        finishNewItemShiningBorderAnimationIfNeeded()
        val thingCardAppearancePanelShowing = isThingCardAppearancePanelShowing()
        dismissSnackbars()
        mColorPicker!!.dismiss()

        updateStatusBarLayoutOffsets()
        mActivityHeader!!.computeFactors(mActionbar)
        if (!App.isSearching) {
            mActivityHeader!!.reset(false)
        }

        mRecyclerView!!.visibility = View.INVISIBLE
        mAdapter!!.setShouldThingsAnimWhenAppearing(!thingCardAppearancePanelShowing)
        mRecyclerView!!.visibility = View.VISIBLE
        computeSpanCount()
        if (mStaggeredGridLayoutManager != null) {
            mStaggeredGridLayoutManager!!.spanCount = mSpan
        }
        if (mThingManager!!.getThings()!!.size > 1) {
            mRecyclerView!!.scrollToPosition(0)
        }
        mAdapter!!.notifyDataSetChanged()
        updateHomeEmptyState()
        updateThingCardAppearancePanelWidth()

        mModeManager!!.updateTitleTextSize()
        if (mModeManager!!.getCurrentMode() != ModeManager.SELECTING && !App.isSearching
            && mApp!!.getStatus() == Def.ThingStatus.UNDERWAY
        ) {
            mFab!!.showFromBottom()
        }
    }

    private fun computeSpanCount() {
        mSpan = DisplayUtil.homeListSpanCount(this)
    }

    override fun setActionbar() {
        setSupportActionBar(mActionbar)
        val actionBar: ActionBar? = supportActionBar
        if (actionBar != null) {
            actionBar.title = null
            actionBar.setHomeButtonEnabled(true)
            actionBar.setDisplayHomeAsUpEnabled(true)
        }
    }

    override fun setEvents() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (mListRemovalAnimator?.isRunning == true) {
                    mListRemovalAnimator?.finish()
                    return
                }
                if (mDrawerLayout!!.isDrawerOpen(GravityCompat.START)) {
                    mDrawerLayout!!.closeDrawer(GravityCompat.START)
                } else {
                    if (isThingCardAppearancePanelShowing()) {
                        mAppearancePanelAnimator.dismissFromBack()
                        cancelThingCardAppearancePanel(false)
                        return
                    }
                    if (mModeManager!!.getCurrentMode() == ModeManager.SELECTING) {
                        mModeManager!!.backNormalMode(0)
                        return
                    } else if (App.isSearching) {
                        if (openParentFolderForCurrentSearchState()) {
                            return
                        }
                        toggleSearching(true)
                        return
                    }
                    if (openParentFolderForCurrentSearchState()) {
                        return
                    }
                    // At root: if the status/type filter isn't the default (正在进行 +
                    // 全部类型), back first returns to that default instead of exiting.
                    val atDefaultProjection =
                        mApp!!.getStatus() == Def.ThingStatus.UNDERWAY &&
                            !mThingManager!!.hasCustomTypeFilter()
                    if (!atDefaultProjection) {
                        resetRootProjectionToDefault()
                        return
                    }
                    if (!FrequentSettings.getBoolean(Def.Meta.KEY_TWICE_BACK)) {
                        mApp!!.setStatus(Def.ThingStatus.UNDERWAY, true)
                        finish()
                    } else {
                        if (lastClickBack == -1L || System.currentTimeMillis() - lastClickBack > 1600) {
                            lastClickBack = System.currentTimeMillis()
                            Toast.makeText(this@ThingsActivity, R.string.press_again_to_exit, Toast.LENGTH_SHORT).show()
                        } else {
                            lastClickBack = -1
                            mApp!!.setStatus(Def.ThingStatus.UNDERWAY, true)
                            finish()
                        }
                    }
                }
            }
        })

        mActionbar!!.setOnClickListener {
            mScrollCausedByFinger = true
            mRecyclerView!!.smoothScrollToPosition(0)
        }

        mDrawer!!.getHeaderView().setOnClickListener {
            val intent = Intent(this@ThingsActivity, StatisticActivity::class.java)
            startActivity(intent)
            mShouldCloseDrawer = true
        }

        setFabEvents()
        setRecyclerViewEvents()
        setSearchEvents()
        setThingCardAppearancePanelEvents()
        // 最后注册：返回键回调后注册的优先，接收状态下返回键先退出接收
        setupTapReceive()
    }

    private fun setThingCardAppearancePanelEvents() {
        mTvThingCardAppearanceSource!!.setOnClickListener {
            showThingCardAppearanceSourceMenu()
        }
        mBtThingCardAppearanceChangeColor!!.setOnClickListener {
            showThingCardAppearanceColorPage()
        }
        mBtTcaColorPageBack!!.setOnClickListener {
            showThingCardAppearanceBodyPage()
        }
        mThingCardAppearanceEditor!!.onBackgroundChanged = { background ->
            updateThingCardAppearanceBackgroundDraft(background)
        }
        mThingCardAppearanceEditor!!.onRequestPickFromWorld = { slot ->
            mTcaPendingWorldSlot = slot
            openThingCardAppearanceCameraColorSampler()
        }
        mScrollTcaColorPage?.let { sv ->
            sv.setOnScrollChangeListener(
                NestedScrollView.OnScrollChangeListener { _, _, _, _, _ ->
                    updateTcaSeparators()
                }
            )
            sv.viewTreeObserver.addOnGlobalLayoutListener { updateTcaSeparators() }
        }
        mEtFolderCardAppearanceName!!.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

            override fun afterTextChanged(s: Editable?) {
                if (mBindingFolderCardAppearancePanel) return
                val folder = mFolderCardAppearancePanelFolder ?: return
                folder.title = s?.toString().orEmpty()
                requestThingCardAppearancePreviewRefresh()
            }
        })
        mSeekThingCardAppearanceVideoFrame!!.setOnSeekBarChangeListener(
                object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(
                            seekBar: SeekBar?,
                            progress: Int,
                            fromUser: Boolean
                    ) {
                        if (!fromUser || mBindingThingCardAppearancePanel) return
                        bindThingCardAppearanceVideoFramePreviewForCurrentSource(progress.toLong())
                    }

                    override fun onStartTrackingTouch(seekBar: SeekBar?) {
                    }

                    override fun onStopTrackingTouch(seekBar: SeekBar?) {
                        if (mBindingThingCardAppearancePanel || seekBar == null) return
                        updateThingCardVideoFrame(seekBar.progress.toLong())
                    }
                }
        )
        mBtThingCardAppearanceVideoFramePrevious!!.setOnClickListener {
            stepThingCardVideoFrame(-1)
        }
        mBtThingCardAppearanceVideoFrameNext!!.setOnClickListener {
            stepThingCardVideoFrame(1)
        }
        mBtThingCardAppearanceSpanNormal!!.setOnClickListener {
            if (isFolderCardAppearancePanelActive()) {
                updateFolderCardAppearanceDraft(
                    mFolderCardAppearanceDraftPresentation
                        ?.withSpanMode(ThingFolderCardPresentation.SPAN_NORMAL)
                )
                return@setOnClickListener
            }
            updateThingCardAppearanceDraft(
                    mThingCardAppearanceDraft?.withSpanMode(Thing.THING_CARD_SPAN_NORMAL)
            )
        }
        mBtThingCardAppearanceSpanFull!!.setOnClickListener {
            if (isFolderCardAppearancePanelActive()) {
                updateFolderCardAppearanceDraft(
                    mFolderCardAppearanceDraftPresentation
                        ?.withSpanMode(ThingFolderCardPresentation.SPAN_FULL)
                )
                return@setOnClickListener
            }
            updateThingCardAppearanceDraft(
                    mThingCardAppearanceDraft?.withSpanMode(Thing.THING_CARD_SPAN_FULL)
            )
        }
        mBtThingCardAppearancePlacementTop!!.setOnClickListener {
            if (isFolderCardAppearancePanelActive()) {
                updateFolderCardAppearanceDraft(
                    mFolderCardAppearanceDraftPresentation
                        ?.withMode(ThingFolderCardPresentation.MODE_SUMMARY)
                )
                return@setOnClickListener
            }
            updateThingCardAppearanceDraft(
                    mThingCardAppearanceDraft?.withImagePlacement(
                            Thing.THING_CARD_IMAGE_PLACEMENT_TOP
                    )?.copy(mediaBackgroundEnabled = false)
            )
        }
        mBtThingCardAppearancePlacementBottom!!.setOnClickListener {
            if (isFolderCardAppearancePanelActive()) {
                updateFolderCardAppearanceDraft(
                    mFolderCardAppearanceDraftPresentation
                        ?.withMode(ThingFolderCardPresentation.MODE_THUMBNAILS)
                )
                return@setOnClickListener
            }
            updateThingCardAppearanceDraft(
                    mThingCardAppearanceDraft?.withImagePlacement(
                            Thing.THING_CARD_IMAGE_PLACEMENT_BOTTOM
                    )?.copy(mediaBackgroundEnabled = false)
            )
        }
        mBtThingCardAppearancePlacementLeft!!.setOnClickListener {
            if (mThingCardAppearanceDraft?.spanMode == Thing.THING_CARD_SPAN_FULL) {
                updateThingCardAppearanceDraft(
                        mThingCardAppearanceDraft?.withImagePlacement(
                                Thing.THING_CARD_IMAGE_PLACEMENT_LEFT
                        )?.copy(mediaBackgroundEnabled = false)
                )
            }
        }
        mBtThingCardAppearancePlacementRight!!.setOnClickListener {
            if (mThingCardAppearanceDraft?.spanMode == Thing.THING_CARD_SPAN_FULL) {
                updateThingCardAppearanceDraft(
                        mThingCardAppearanceDraft?.withImagePlacement(
                                Thing.THING_CARD_IMAGE_PLACEMENT_RIGHT
                        )?.copy(mediaBackgroundEnabled = false)
                )
            }
        }
        mBtThingCardAppearancePlacementBackground!!.setOnClickListener {
            updateThingCardAppearanceDraft(
                    mThingCardAppearanceDraft?.copy(mediaBackgroundEnabled = true)
            )
        }
        mSeekThingCardAppearanceSideWidth!!.max =
                getThingCardAppearanceSideMediaWidthMaxPercent() -
                        getThingCardAppearanceSideMediaWidthMinPercent()
        mSeekThingCardAppearanceSideWidth!!.setOnSeekBarChangeListener(
                object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(
                            seekBar: SeekBar?,
                            progress: Int,
                            fromUser: Boolean
                    ) {
                        if (!fromUser || mBindingThingCardAppearancePanel) {
                            return
                        }
                        val widthPercent =
                                getThingCardAppearanceSideMediaWidthMinPercent() + progress
                        updateThingCardSidePanelTargetWidthPercent(widthPercent)
                    }

                    override fun onStartTrackingTouch(seekBar: SeekBar?) {
                        mThingCardActiveRatioDragRange = getThingCardThumbnailRatioRange()
                    }

                    override fun onStopTrackingTouch(seekBar: SeekBar?) {
                        if (seekBar != null) {
                            val widthPercent =
                                    getThingCardAppearanceSideMediaWidthMinPercent() +
                                            seekBar.progress
                            updateThingCardSidePanelTargetWidthPercent(widthPercent)
                        }
                        mThingCardActiveRatioDragRange = null
                    }
                }
        )
        mSeekThingCardAppearanceContentLimit!!.setOnSeekBarChangeListener(
                object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(
                            seekBar: SeekBar?,
                            progress: Int,
                            fromUser: Boolean
                    ) {
                        if (!fromUser || mBindingThingCardAppearancePanel) {
                            return
                        }
                        updateThingCardAppearanceContentLimit(
                                ThingCardContentLimitsHelper.MIN_LIMIT + progress
                        )
                    }

                    override fun onStartTrackingTouch(seekBar: SeekBar?) {}

                    override fun onStopTrackingTouch(seekBar: SeekBar?) {
                        if (seekBar != null) {
                            updateThingCardAppearanceContentLimit(
                                    ThingCardContentLimitsHelper.MIN_LIMIT + seekBar.progress
                            )
                        }
                    }
                }
        )
        mBtThingCardAppearancePreciseCrop!!.setOnClickListener {
            openThingCardCropEditor()
        }
        mThingCardAppearanceRatioSlider!!.setRangeProvider {
            val range = getThingCardThumbnailRatioRange()
            range.minRatio to range.maxRatio
        }
        mThingCardAppearanceRatioSlider!!.onRatioChanged = { snappedRatio ->
            updateThingCardActiveTargetAspectRatio(snappedRatio)
        }
        mSeekThingCardAppearanceBackgroundMask!!.max = 100
        mSeekThingCardAppearanceBackgroundMask!!.setOnSeekBarChangeListener(
                object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(
                            seekBar: SeekBar?,
                            progress: Int,
                            fromUser: Boolean
                    ) {
                        if (!fromUser || mBindingThingCardAppearancePanel) return
                        updateThingCardBackgroundMask(progress / 100.0)
                    }

                    override fun onStartTrackingTouch(seekBar: SeekBar?) {
                    }

                    override fun onStopTrackingTouch(seekBar: SeekBar?) {
                    }
                }
        )
        mSeekThingCardAppearanceBackgroundHeight!!.setOnSeekBarChangeListener(
                object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(
                            seekBar: SeekBar?,
                            progress: Int,
                            fromUser: Boolean
                    ) {
                        if (!fromUser || mBindingThingCardAppearancePanel) return
                        updateThingCardBackgroundHeight(progress)
                    }

                    override fun onStartTrackingTouch(seekBar: SeekBar?) {
                    }

                    override fun onStopTrackingTouch(seekBar: SeekBar?) {
                    }
                }
        )
        mBtCancelThingCardAppearance!!.setOnClickListener {
            cancelThingCardAppearancePanel(false)
        }
        mBtConfirmThingCardAppearance!!.setOnClickListener {
            confirmThingCardAppearancePanel()
        }
    }

    private fun openSelectedCardAppearancePanel() {
        when (val entry = mThingManager!!.getSingleSelectedEntry()) {
            is ThingListEntry.FolderEntry -> {
                // 访问即信任：本会话已为该私密文件夹认证过（如进入时验证），调其外观免二次验证；
                // 与打开文件夹、抽屉展开、移动等入口一致（shouldProtectFolderForAccess 含已认证豁免）。
                if (shouldProtectFolderForAccess(entry.folder.id)) {
                    authenticateThingFolder(
                        entry.folder,
                        R.string.customize_private_thing_folder_card
                    ) {
                        openFolderCardAppearancePanel(entry.folder)
                    }
                } else {
                    openFolderCardAppearancePanel(entry.folder)
                }
            }
            is ThingListEntry.ThingEntry -> {
                // 同上：有效私密（自身前缀或所在私密文件夹）且所在文件夹未认证、且本会话未认证过
                // 该记事，才验证；在已认证私密文件夹内、或本会话已认证过该记事，调外观均免二次验证。
                if (ThingPrivacyResolver.isEffectivelyPrivate(this, entry.thing)
                    && !mThingManager!!.isFolderPrivacyAuthenticated(entry.thing.folderId)
                    && !mThingManager!!.isThingPrivacyAuthenticated(entry.thing.id)) {
                    authenticateThing(
                        entry.thing,
                        R.string.customize_private_thing_card
                    ) {
                        openThingCardAppearancePanel()
                    }
                } else {
                    openThingCardAppearancePanel()
                }
            }
            else -> {}
        }
    }

    private fun openFolderCardAppearancePanel(folder: ThingFolder) {
        if (!beginAppearancePanelTransition()) return
        hideThingCardAppearanceKeyboard()
        mThingCardAppearancePanelThing = null
        mThingCardAppearanceOriginal = null
        mThingCardAppearanceDraft = null
        mThingCardAppearanceOriginalBackground = null
        mThingCardAppearanceMediaSources = emptyList()
        mThingCardAppearanceSourcePicker?.dismiss()
        mThingCardAppearanceSourcePicker = null

        mFolderCardAppearancePanelFolder = folder
        mFolderCardAppearanceOriginalTitle = folder.title
        mFolderCardAppearanceOriginalPresentation = folder.cardPresentation
        mFolderCardAppearanceOriginalBackground = folder.getBackground()
        // 编辑器经认证后从真实存储值起编，展示该文件夹的真实外观供调整（而非被遮蔽的 default）。
        mFolderCardAppearanceDraftPresentation = folder.cardPresentation
        mThingCardAppearanceSelectedListPosition =
                mThingManager!!.getListPositionForFolderId(folder.id)
        if (mThingCardAppearanceSelectedListPosition < 0) {
            clearThingCardAppearanceDraft()
            finishAppearancePanelTransition()
            return
        }

        // 经认证打开私密文件夹外观面板：让该文件夹的列表卡片临时展示真实外观（含预览），
        // 而不是被遮蔽的 default，便于用户对着真实卡片调整。关闭面板时清除。
        mAdapter!!.setAppearanceRevealFolderId(folder.id)
        val revealPosition = mThingCardAppearanceSelectedListPosition
        mRecyclerView?.post { mAdapter?.notifyItemChanged(revealPosition) }

        val panel: View = mThingCardAppearancePanel!!
        if (panel.visibility != View.VISIBLE) {
            mThingCardAppearancePanelOriginalPaddingBottom = mRecyclerView!!.paddingBottom
        }
        updateThingCardAppearancePanelWidth()
        mAdapter!!.setThingCardSurfaceAvailableHeight(0)
        bindFolderCardAppearancePanel()
        resetThingCardAppearanceToBodyPage()
        showThingCardAppearancePanelAnimated(panel)
        requestThingCardAppearancePanelSpaceUpdate()
    }

    private fun isFolderCardAppearancePanelActive(): Boolean {
        return mFolderCardAppearancePanelFolder != null
    }

    private fun bindFolderCardAppearancePanel() {
        val folder = mFolderCardAppearancePanelFolder ?: return
        val draft = mFolderCardAppearanceDraftPresentation ?: return

        mBindingFolderCardAppearancePanel = true
        mBindingThingCardAppearancePanel = false
        mTvThingCardAppearanceTitle!!.visibility = View.GONE
        mEtFolderCardAppearanceName!!.visibility = View.VISIBLE
        if (mEtFolderCardAppearanceName!!.text.toString() != folder.title) {
            mEtFolderCardAppearanceName!!.setText(folder.title)
            mEtFolderCardAppearanceName!!.setSelection(
                    mEtFolderCardAppearanceName!!.text.length
            )
        }
        applyThingCardAppearanceAccentText(mEtFolderCardAppearanceName)
        BackgroundUtil.applyEditTextUnderline(
                mEtFolderCardAppearanceName,
                getThingCardAppearanceAccentBackground()
        )

        mLlThingCardAppearanceSource!!.visibility = View.GONE
        mLlThingCardAppearanceVideoFrame!!.visibility = View.GONE
        clearThingCardAppearanceVideoFramePreview()
        // 私密文件夹（经认证后）也能调整卡片宽度/大小模式，与普通文件夹一致；私密的显示遮蔽
        // 仍由 effectiveCardPresentation / hiddenPrivate 在展示层负责，存储保留真实外观。
        mLlThingCardAppearanceSpanControls!!.visibility = View.VISIBLE
        mTvThingCardAppearanceMediaPosition!!.visibility = View.GONE
        mTvFolderCardAppearanceSizeLabel!!.visibility = View.VISIBLE
        mLlThingCardAppearancePlacementControls!!.visibility = View.VISIBLE
        setThingCardAppearancePlacementControlsTopMargin(10)
        mBtThingCardAppearancePlacementTop!!.setText(
                R.string.folder_card_appearance_mode_summary
        )
        mBtThingCardAppearancePlacementBottom!!.setText(
                R.string.folder_card_appearance_mode_large
        )
        mBtThingCardAppearancePlacementLeft!!.visibility = View.GONE
        mBtThingCardAppearancePlacementRight!!.visibility = View.GONE
        mBtThingCardAppearancePlacementBackground!!.visibility = View.GONE
        mLlThingCardAppearanceSideWidth!!.visibility = View.GONE
        // 文件夹卡片里的预览小卡片有自己的一套档位（FolderThingPreviewAdapter 的 style.*），
        // 不受这两个上限影响，所以文件夹面板上不出现这一组。
        mLlThingCardAppearanceContentLimit!!.visibility = View.GONE
        mBtThingCardAppearancePreciseCrop!!.visibility = View.GONE
        mLlThingCardAppearanceThumbnailRatio!!.visibility = View.GONE
        mLlThingCardAppearanceBackgroundControls!!.visibility = View.GONE
        mThingCardAppearanceBackgroundHeightSliderMinPercent = 0

        bindThingCardAppearanceAccentControls()
        bindThingCardAppearanceChoice(
                mBtThingCardAppearanceSpanNormal!!,
                draft.spanMode == ThingFolderCardPresentation.SPAN_NORMAL,
                true
        )
        bindThingCardAppearanceChoice(
                mBtThingCardAppearanceSpanFull!!,
                draft.spanMode == ThingFolderCardPresentation.SPAN_FULL,
                true
        )
        bindThingCardAppearanceChoice(
                mBtThingCardAppearancePlacementTop!!,
                draft.mode == ThingFolderCardPresentation.MODE_SUMMARY,
                true
        )
        bindThingCardAppearanceChoice(
                mBtThingCardAppearancePlacementBottom!!,
                draft.mode == ThingFolderCardPresentation.MODE_THUMBNAILS,
                true
        )
        mBindingFolderCardAppearancePanel = false
    }

    private fun updateFolderCardAppearanceDraft(
        newDraft: ThingFolderCardPresentation?
    ) {
        val folder = mFolderCardAppearancePanelFolder ?: return
        if (newDraft == null) return
        mFolderCardAppearanceDraftPresentation = newDraft
        folder.cardPresentation = newDraft
        requestThingCardAppearancePreviewRefresh()
        bindFolderCardAppearancePanel()
        requestThingCardAppearancePanelSpaceUpdate()
    }

    private fun openThingCardAppearancePanel() {
        val thing: Thing = getSingleSelectedThingForAppearance() ?: return
        if (!beginAppearancePanelTransition()) return

        hideThingCardAppearanceKeyboard()
        clearFolderCardAppearanceDraft()
        mThingCardAppearanceMediaSources = ThingCardMediaHelper.getAvailableMediaSources(
                thing.attachment
        )

        mThingCardAppearancePanelThing = thing
        mThingCardAppearanceOriginal = thing.thingCardAppearance
        mThingCardAppearanceDraft = thing.thingCardAppearance
        mThingCardAppearanceOriginalBackground = thing.getBackground()
        mThingCardAppearanceSelectedListPosition =
            mThingManager!!.getListPositionForThingId(thing.id)
        if (mThingCardAppearanceSelectedListPosition < 0) {
            finishAppearancePanelTransition()
            return
        }

        val panel: View = mThingCardAppearancePanel!!
        if (panel.visibility != View.VISIBLE) {
            mThingCardAppearancePanelOriginalPaddingBottom = mRecyclerView!!.paddingBottom
        }
        updateThingCardAppearancePanelWidth()
        mAdapter!!.setThingCardSurfaceAvailableHeight(
                getThingCardAppearancePreviewAvailableHeight()
        )
        bindThingCardAppearancePanel()
        resetThingCardAppearanceToBodyPage()
        showThingCardAppearancePanelAnimated(panel)
        requestThingCardAppearancePanelSpaceUpdate()
    }

    private fun bindThingCardAppearancePanel() {
        val thing = mThingCardAppearancePanelThing ?: return
        val draft = mThingCardAppearanceDraft ?: return
        val hasMediaSources = mThingCardAppearanceMediaSources.isNotEmpty()
        val mediaSourceHidden = hasMediaSources &&
                ThingCardAppearance.isMediaSourceNone(draft.mediaSourceKey)
        val mediaSource = if (hasMediaSources) {
            getCurrentThingCardAppearanceMediaSource()
        } else {
            null
        }
        if (hasMediaSources && !mediaSourceHidden && mediaSource == null) return

        mBindingThingCardAppearancePanel = true
        mBindingFolderCardAppearancePanel = false
        mTvThingCardAppearanceTitle!!.visibility = View.VISIBLE
        mEtFolderCardAppearanceName!!.visibility = View.GONE
        mTvFolderCardAppearanceSizeLabel!!.visibility = View.GONE
        setThingCardAppearancePlacementControlsTopMargin(0)
        mBtThingCardAppearancePlacementTop!!.setText(R.string.thing_card_appearance_placement_top)
        mBtThingCardAppearancePlacementBottom!!.setText(
                R.string.thing_card_appearance_placement_bottom
        )
        mBtThingCardAppearancePlacementLeft!!.visibility = View.VISIBLE
        mBtThingCardAppearancePlacementRight!!.visibility = View.VISIBLE
        mBtThingCardAppearancePlacementBackground!!.visibility = View.VISIBLE
        mTvThingCardAppearanceTitle!!.text = getString(R.string.thing_card_appearance_panel_title)
        applyThingCardAppearanceAccentText(mTvThingCardAppearanceTitle)

        mLlThingCardAppearanceSource!!.visibility =
                if (hasMediaSources) View.VISIBLE else View.GONE
        if (hasMediaSources) {
            mTvThingCardAppearanceSource!!.text = if (mediaSourceHidden) {
                getString(R.string.thing_card_appearance_source_none)
            } else {
                getThingCardAppearanceSourceText(
                        mediaSource!!,
                        draft.mediaSourceKey == null
                )
            }
        }
        bindThingCardAppearanceAccentControls()
        bindThingCardAppearanceContentLimitControls(draft)
        if (!hasMediaSources || mediaSourceHidden) {
            bindThingCardAppearanceSpanControls(draft)
            bindThingCardAppearanceMediaDependentControls(true)
            mBindingThingCardAppearancePanel = false
            return
        }
        bindThingCardAppearanceMediaDependentControls(false)
        bindThingCardAppearanceVideoFrameControls()
        bindThingCardAppearanceControls(draft)
        mBindingThingCardAppearancePanel = false
    }

    private fun setThingCardAppearancePlacementControlsTopMargin(topMarginDp: Int) {
        val lp = mLlThingCardAppearancePlacementControls!!.layoutParams
                as ViewGroup.MarginLayoutParams
        val topMargin = (topMarginDp * resources.displayMetrics.density).toInt()
        if (lp.topMargin != topMargin) {
            lp.topMargin = topMargin
            mLlThingCardAppearancePlacementControls!!.layoutParams = lp
        }
    }

    private fun bindThingCardAppearanceMediaDependentControls(mediaSourceHidden: Boolean) {
        val rootVisibility = if (mediaSourceHidden) View.GONE else View.VISIBLE
        mLlThingCardAppearanceVideoFrame!!.visibility = View.GONE
        mLlThingCardAppearanceSpanControls!!.visibility = View.VISIBLE
        mTvThingCardAppearanceMediaPosition!!.visibility = rootVisibility
        mLlThingCardAppearancePlacementControls!!.visibility = rootVisibility
        if (mediaSourceHidden) {
            clearThingCardAppearanceVideoFramePreview()
            mLlThingCardAppearanceSideWidth!!.visibility = View.GONE
            mBtThingCardAppearancePreciseCrop!!.visibility = View.GONE
            mLlThingCardAppearanceThumbnailRatio!!.visibility = View.GONE
            mLlThingCardAppearanceBackgroundControls!!.visibility = View.GONE
            mThingCardAppearanceBackgroundHeightSliderMinPercent = 0
        }
    }

    private fun bindThingCardAppearanceVideoFrameControls() {
        clearThingCardAppearanceVideoFramePreview()
        mLlThingCardAppearanceVideoFrame!!.visibility = View.GONE
    }

    private fun clearThingCardAppearanceVideoFramePreview() {
        val preview = mIvThingCardAppearanceVideoFramePreview ?: return
        Glide.with(this).clear(preview)
    }

    private fun bindThingCardAppearanceVideoFramePreviewForCurrentSource(frameMs: Long) {
        val source = getCurrentThingCardAppearanceMediaSource() ?: return
        if (!source.isVideo) return
        bindThingCardAppearanceVideoFramePreview(source.pathName, frameMs)
    }

    private fun bindThingCardAppearanceVideoFramePreview(pathName: String, frameMs: Long) {
        val preview = mIvThingCardAppearanceVideoFramePreview ?: return
        val targetW = if (preview.width > 0) preview.width else DisplayUtil.getThingCardWidth(this)
        val targetH = if (preview.height > 0) preview.height else (72 * resources.displayMetrics.density).toInt()
        Glide.with(this)
                .load(pathName)
                .signature(
                        getThingCardAppearanceMediaCacheSignature(
                                pathName,
                                targetW,
                                targetH,
                                frameMs
                        )
                )
                .apply(
                        RequestOptions.frameOf(max(0L, frameMs) * 1000L)
                                .set(
                                        VideoDecoder.FRAME_OPTION,
                                        MediaMetadataRetriever.OPTION_CLOSEST
                                )
                )
                .centerCrop()
                .into(preview)
    }

    private fun stepThingCardVideoFrame(direction: Int) {
        val seekBar = mSeekThingCardAppearanceVideoFrame ?: return
        val durationMs = seekBar.max
        if (durationMs <= 0) return

        val stepMs = getThingCardVideoFrameStepMs(durationMs)
        val progress = clampThingCardAppearanceSeekProgress(
                seekBar.progress + direction * stepMs,
                durationMs
        )
        seekBar.progress = progress
        updateThingCardVideoFrame(progress.toLong())
    }

    private fun getThingCardVideoFrameStepMs(durationMs: Int): Int {
        return max(1, min(1000, max(1, durationMs / 30)))
    }

    private fun getThingCardAppearanceMediaCacheSignature(
            pathName: String,
            targetW: Int,
            targetH: Int,
            videoFrameMs: Long?
    ): ObjectKey {
        val file = File(pathName)
        val fileSize = if (file.exists()) file.length() else 0L
        val lastModified = if (file.exists()) file.lastModified() else 0L
        return ObjectKey("$pathName:$fileSize:$lastModified:$videoFrameMs:$targetW:$targetH")
    }

    private fun getThingCardAppearanceVideoDurationMs(pathName: String): Int {
        val cached = mThingCardAppearanceVideoDurationCache[pathName]
        if (cached != null) return cached

        val duration = AttachmentHelper.getVideoDurationMs(pathName)
        val durationInt = if (duration > Int.MAX_VALUE) Int.MAX_VALUE else duration.toInt()
        mThingCardAppearanceVideoDurationCache[pathName] = durationInt
        return durationInt
    }

    private fun bindThingCardAppearanceControls(draft: ThingCardAppearance) {
        val fullSpan = draft.spanMode == Thing.THING_CARD_SPAN_FULL
        val mediaBackgroundEnabled = draft.mediaBackgroundEnabled
        bindThingCardAppearanceSpanControls(draft)

        val placement = draft.imagePlacement
        val sidePlacement = placement == Thing.THING_CARD_IMAGE_PLACEMENT_LEFT ||
                placement == Thing.THING_CARD_IMAGE_PLACEMENT_RIGHT
        val placementForUi = if (!fullSpan && sidePlacement) {
            Thing.THING_CARD_IMAGE_PLACEMENT_TOP
        } else {
            placement
        }
        bindThingCardAppearanceChoice(
                mBtThingCardAppearancePlacementTop!!,
                !mediaBackgroundEnabled &&
                        (placementForUi == Thing.THING_CARD_IMAGE_PLACEMENT_TOP ||
                                placementForUi == Thing.THING_CARD_IMAGE_PLACEMENT_DEFAULT),
                true
        )
        bindThingCardAppearanceChoice(
                mBtThingCardAppearancePlacementBottom!!,
                !mediaBackgroundEnabled &&
                        placementForUi == Thing.THING_CARD_IMAGE_PLACEMENT_BOTTOM,
                true
        )
        bindThingCardAppearanceChoice(
                mBtThingCardAppearancePlacementLeft!!,
                !mediaBackgroundEnabled &&
                        placementForUi == Thing.THING_CARD_IMAGE_PLACEMENT_LEFT,
                fullSpan
        )
        bindThingCardAppearanceChoice(
                mBtThingCardAppearancePlacementRight!!,
                !mediaBackgroundEnabled &&
                        placementForUi == Thing.THING_CARD_IMAGE_PLACEMENT_RIGHT,
                fullSpan
        )
        bindThingCardAppearanceChoice(
                mBtThingCardAppearancePlacementBackground!!,
                mediaBackgroundEnabled,
                true
        )

        bindThingCardAppearanceCropControls(draft, fullSpan, sidePlacement)
        bindThingCardAppearanceSideWidthControls(draft)
        bindThingCardAppearanceBackgroundControls(draft)
    }

    private fun bindThingCardAppearanceSpanControls(draft: ThingCardAppearance) {
        val fullSpan = draft.spanMode == Thing.THING_CARD_SPAN_FULL
        mLlThingCardAppearanceSpanControls!!.visibility = View.VISIBLE
        bindThingCardAppearanceChoice(
                mBtThingCardAppearanceSpanNormal!!,
                draft.spanMode == Thing.THING_CARD_SPAN_NORMAL,
                true
        )
        bindThingCardAppearanceChoice(mBtThingCardAppearanceSpanFull!!, fullSpan, true)
    }

    private fun bindThingCardAppearanceCropControls(
            draft: ThingCardAppearance,
            fullSpan: Boolean,
            sidePlacement: Boolean
    ) {
        val source = getCurrentThingCardAppearanceMediaSource() ?: run {
            mBtThingCardAppearancePreciseCrop!!.visibility = View.GONE
            mLlThingCardAppearanceThumbnailRatio!!.visibility = View.GONE
            return
        }

        mBtThingCardAppearancePreciseCrop!!.visibility = View.VISIBLE
        mBtThingCardAppearancePreciseCrop!!.setText(
                getThingCardAppearancePreciseCropTextRes(source)
        )
        val sourceAppearance = draft.sources[source.typePathName]
        val presentationKey = getActiveThingCardPresentationKey(draft)
        val aspectRatio = getThingCardPresentationTargetAspectRatio(
                draft,
                source,
                presentationKey,
                sourceAppearance
        )
        mLlThingCardAppearanceThumbnailRatio!!.visibility = View.VISIBLE
        mThingCardAppearanceRatioSlider?.let { slider ->
            val accentBackground = getThingCardAppearanceAccentBackground()
                    ?: ThingBackground.pure(getThingCardAppearanceAccentColor())
            slider.setAccentBackground(
                    accentBackground,
                    ContextCompat.getColor(this, R.color.app_chrome_on_surface_hint)
            )
            slider.refreshRange()
            slider.setRatio(aspectRatio)
        }
        updateThingCardAppearanceRatioOverriddenState()
    }

    private fun bindThingCardAppearanceSideWidthControls(draft: ThingCardAppearance) {
        val source = getCurrentThingCardAppearanceMediaSource()
        val activePresentation = getActiveThingCardPresentationKey(draft)
        if (source == null || activePresentation != ThingCardAppearance.PRESENTATION_SIDE_PANEL) {
            mLlThingCardAppearanceSideWidth!!.visibility = View.GONE
            return
        }

        val sourceAppearance = draft.sources[source.typePathName]
        val aspectRatio = getThingCardPresentationTargetAspectRatio(
                draft,
                source,
                activePresentation,
                sourceAppearance
        )
        val widthPercent = getThingCardSidePanelProjectedWidthPercent(aspectRatio)
        mLlThingCardAppearanceSideWidth!!.visibility = View.VISIBLE
        mTvThingCardAppearanceSideWidth!!.text = getString(
                R.string.thing_card_appearance_cover_image_width_format,
                widthPercent
        )
        mSeekThingCardAppearanceSideWidth!!.max =
                getThingCardAppearanceSideMediaWidthMaxPercent() -
                        getThingCardAppearanceSideMediaWidthMinPercent()
        mSeekThingCardAppearanceSideWidth!!.progress =
                widthPercent - getThingCardAppearanceSideMediaWidthMinPercent()
    }

    private data class ThingCardRatioRange(
            val minRatio: Double,
            val maxRatio: Double
    )

    private data class ThingCardSidePanelProjection(
            val imageWidth: Int,
            val imageHeight: Int,
            val textWidth: Int
    )

    private fun getThingCardThumbnailRatioRange(): ThingCardRatioRange {
        mThingCardActiveRatioDragRange?.let { return it }
        val draft = mThingCardAppearanceDraft
        val source = getCurrentThingCardAppearanceMediaSource()
        if (draft == null) return ThingCardRatioRange(0.5, 2.0)
        return getThingCardRatioRange(draft, getActiveThingCardPresentationKey(draft), source)
    }

    private fun getThingCardRatioRange(
            draft: ThingCardAppearance,
            presentationKey: String,
            source: ThingCardMediaHelper.MediaSource?
    ): ThingCardRatioRange {
        return when (presentationKey) {
            ThingCardAppearance.PRESENTATION_SIDE_PANEL ->
                getThingCardSidePanelRatioRange()
            ThingCardAppearance.PRESENTATION_MEDIA_BACKGROUND ->
                getThingCardMediaBackgroundRatioRange()
            else -> getThingCardTopBottomRatioRange(draft)
        }
    }

    private fun getThingCardTopBottomRatioRange(
            draft: ThingCardAppearance
    ): ThingCardRatioRange {
        val cardWidth = getThingCardAppearancePreviewCardWidth()
        val availableHeight = getThingCardAppearancePreviewAvailableHeight()
        if (cardWidth <= 0 || availableHeight <= 0) {
            return ThingCardRatioRange(0.5, 2.0)
        }

        val minHeightPercent = resources.getInteger(
                if (draft.spanMode == Thing.THING_CARD_SPAN_FULL) {
                    R.integer.thing_card_full_span_thumbnail_min_height_percent
                } else {
                    R.integer.thing_card_normal_thumbnail_min_height_percent
                }
        )
        val maxHeightPercent = resources.getInteger(
                R.integer.thing_card_thumbnail_max_height_percent
        )
        val minHeight = max(1, availableHeight * minHeightPercent / 100)
        val maxHeight = max(
                minHeight,
                availableHeight * maxHeightPercent / 100
        )
        val minRatio = max(0.1, cardWidth.toDouble() / maxHeight.toDouble())
        val maxRatio = min(10.0, cardWidth.toDouble() / minHeight.toDouble())
        if (maxRatio <= minRatio) {
            return ThingCardRatioRange(minRatio, minRatio + 0.01)
        }
        return ThingCardRatioRange(minRatio, maxRatio)
    }

    private fun getThingCardSidePanelRatioRange(): ThingCardRatioRange {
        val contentWidth = getThingCardAppearancePreviewCardWidth()
        if (contentWidth <= 0) {
            return ThingCardRatioRange(0.2, 2.0)
        }

        val minWidth = getThingCardSidePanelWidthForPercent(
                getThingCardAppearanceSideMediaWidthMinPercent(),
                contentWidth
        )
        val maxWidth = getThingCardSidePanelWidthForPercent(
                getThingCardAppearanceSideMediaWidthMaxPercent(),
                contentWidth
        )
        val minHeight = getThingCardSidePanelMeasuredHeightForMediaWidth(minWidth)
        val maxHeight = getThingCardSidePanelMeasuredHeightForMediaWidth(maxWidth)
        val minBoundaryRatio = minWidth.toDouble() / minHeight.toDouble()
        val maxBoundaryRatio = max(minWidth + 1, maxWidth).toDouble() / maxHeight.toDouble()
        val minRatio = max(0.05, min(minBoundaryRatio, maxBoundaryRatio))
        val maxRatio = min(10.0, max(minBoundaryRatio, maxBoundaryRatio))
        if (maxRatio <= minRatio) {
            return ThingCardRatioRange(minRatio, minRatio + 0.01)
        }
        return ThingCardRatioRange(minRatio, maxRatio)
    }

    private fun getThingCardSidePanelProjectedWidthPercent(
            targetAspectRatio: Double
    ): Int {
        val contentWidth = getThingCardAppearancePreviewCardWidth()
        if (contentWidth <= 0) {
            return normalizeThingCardAppearanceSideMediaWidth(
                    mThingCardAppearanceDraft?.sideMediaWidthPercent
                            ?: ThingCardAppearance.DEFAULT_SIDE_MEDIA_WIDTH_PERCENT
            )
        }
        val projection = getThingCardSidePanelProjection(targetAspectRatio, contentWidth)
        val widthPercent = (projection.imageWidth * 100.0 / contentWidth.toDouble()).roundToInt()
        return normalizeThingCardAppearanceSideMediaWidth(widthPercent)
    }

    private fun getThingCardSidePanelTargetAspectRatioForWidthPercent(
            widthPercent: Int
    ): Double {
        val contentWidth = getThingCardAppearancePreviewCardWidth()
        if (contentWidth <= 0) return 0.75
        val imageWidth = getThingCardSidePanelWidthForPercent(widthPercent, contentWidth)
        val imageHeight = getThingCardSidePanelMeasuredHeightForMediaWidth(imageWidth)
        return max(0.05, min(10.0, imageWidth.toDouble() / imageHeight.toDouble()))
    }

    private fun getThingCardSidePanelProjection(
            targetAspectRatio: Double,
            contentWidth: Int = getThingCardAppearancePreviewCardWidth()
    ): ThingCardSidePanelProjection {
        val fallbackWidth = getThingCardSidePanelWidthForPercent(
                mThingCardAppearanceDraft?.sideMediaWidthPercent
                        ?: ThingCardAppearance.DEFAULT_SIDE_MEDIA_WIDTH_PERCENT,
                contentWidth
        )
        if (contentWidth <= 0 || targetAspectRatio <= 0.0 ||
                targetAspectRatio.isNaN() || targetAspectRatio.isInfinite()) {
            return getThingCardSidePanelProjectionForWidth(fallbackWidth, max(1, contentWidth))
        }

        var width = fallbackWidth
        var bestProjection = getThingCardSidePanelProjectionForWidth(width, contentWidth)
        var bestError = Int.MAX_VALUE
        repeat(THING_CARD_SIDE_PANEL_PROJECTION_MAX_ITERATIONS) {
            val projection = getThingCardSidePanelProjectionForWidth(width, contentWidth)
            val nextWidth = clampThingCardSidePanelMediaWidth(
                    (projection.imageHeight * targetAspectRatio).roundToInt(),
                    contentWidth
            )
            val error = abs(nextWidth - projection.imageWidth)
            if (error < bestError) {
                bestProjection = projection
                bestError = error
            }
            if (error <= THING_CARD_SIDE_PANEL_PROJECTION_TOLERANCE_PX) {
                return projection
            }
            width = nextWidth
        }
        return bestProjection
    }

    private fun getThingCardSidePanelProjectionForWidth(
            imageWidth: Int,
            contentWidth: Int
    ): ThingCardSidePanelProjection {
        val clampedWidth = clampThingCardSidePanelMediaWidth(imageWidth, contentWidth)
        val textWidth = max(1, contentWidth - clampedWidth)
        val imageHeight = getThingCardSidePanelMeasuredHeightForMediaWidth(clampedWidth)
        return ThingCardSidePanelProjection(
                imageWidth = clampedWidth,
                imageHeight = imageHeight,
                textWidth = textWidth
        )
    }

    private fun getThingCardSidePanelWidthForPercent(
            widthPercent: Int,
            contentWidth: Int
    ): Int {
        if (contentWidth <= 0) return 1
        val normalizedPercent = normalizeThingCardAppearanceSideMediaWidth(widthPercent)
        return clampThingCardSidePanelMediaWidth(
                contentWidth * normalizedPercent / 100,
                contentWidth
        )
    }

    private fun clampThingCardSidePanelMediaWidth(width: Int, contentWidth: Int): Int {
        if (contentWidth <= 0) return 1
        val minWidth = max(1, contentWidth * getThingCardAppearanceSideMediaWidthMinPercent() / 100)
        val maxWidth = max(minWidth, contentWidth * getThingCardAppearanceSideMediaWidthMaxPercent() / 100)
        return max(minWidth, min(maxWidth, width))
    }

    private fun getThingCardSidePanelMeasuredHeightForMediaWidth(mediaWidth: Int): Int {
        val minHeight = resources.getDimensionPixelSize(
                R.dimen.thing_card_full_span_side_image_min_height
        )
        val contentWidth = getThingCardAppearancePreviewCardWidth()
        if (contentWidth <= 0) return minHeight

        val holder = getThingCardAppearanceSelectedHolder() ?: return minHeight
        val textWidth = max(1, contentWidth - mediaWidth)
        val textContent = holder.llTextContent ?: return minHeight
        val textLp = textContent.layoutParams as LinearLayout.LayoutParams
        val oldTextWidth = textLp.width
        val oldTextHeight = textLp.height
        val oldTextWeight = textLp.weight
        val measuredHeight = try {
            textLp.width = textWidth
            textLp.height = ViewGroup.LayoutParams.WRAP_CONTENT
            textLp.weight = 0f
            val widthSpec = View.MeasureSpec.makeMeasureSpec(textWidth, View.MeasureSpec.EXACTLY)
            val heightSpec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            textContent.measure(widthSpec, heightSpec)
            textContent.measuredHeight
        } finally {
            textLp.width = oldTextWidth
            textLp.height = oldTextHeight
            textLp.weight = oldTextWeight
        }
        return max(minHeight, measuredHeight)
    }

    private fun getThingCardAppearanceSelectedHolder():
            BaseThingsAdapter.BaseThingViewHolder? {
        val recyclerView = mRecyclerView ?: return null
        val listPosition = mThingCardAppearanceSelectedListPosition
        if (listPosition < 0) return null
        return recyclerView.findViewHolderForAdapterPosition(listPosition)
                as? BaseThingsAdapter.BaseThingViewHolder
    }

    private fun getThingCardMediaBackgroundRatioRange(): ThingCardRatioRange {
        val cardWidth = getThingCardAppearancePreviewCardWidth()
        val availableHeight = getThingCardAppearancePreviewAvailableHeight()
        if (cardWidth <= 0 || availableHeight <= 0) {
            return ThingCardRatioRange(0.5, 2.0)
        }

        val naturalHeight = max(1, getThingCardBackgroundNaturalHeight())
        val maxHeight = max(
                naturalHeight,
                availableHeight * resources.getInteger(
                        R.integer.thing_card_media_background_home_max_height_percent
                ) / 100
        )
        val minRatio = max(0.05, cardWidth.toDouble() / maxHeight.toDouble())
        val maxRatio = min(10.0, cardWidth.toDouble() / naturalHeight.toDouble())
        if (maxRatio <= minRatio) {
            return ThingCardRatioRange(minRatio, minRatio + 0.01)
        }
        return ThingCardRatioRange(minRatio, maxRatio)
    }

    /**
     * 媒体背景模式下，所设封面比例换算出的卡片高度是否已被记事内容高度覆盖
     * （内容更高、卡片再也减不短）。此时封面比例不可调，slider 置灰并显示提示；
     * 内容变矮、比例可重新生效时自动恢复。仅作用于媒体背景：侧栏比例对应宽度，
     * 始终能在 30%–60% 间调整，不进入此状态。
     */
    private fun isThingCardMediaBackgroundRatioOverridden(): Boolean {
        val draft = mThingCardAppearanceDraft ?: return false
        if (getActiveThingCardPresentationKey(draft) !=
                ThingCardAppearance.PRESENTATION_MEDIA_BACKGROUND) {
            return false
        }
        val source = getCurrentThingCardAppearanceMediaSource() ?: return false
        val cardWidth = getThingCardAppearancePreviewCardWidth()
        val naturalHeight = getThingCardBackgroundNaturalHeight()
        if (cardWidth <= 0 || naturalHeight <= 0) return false
        val ratio = getThingCardPresentationTargetAspectRatio(
                draft, source, ThingCardAppearance.PRESENTATION_MEDIA_BACKGROUND
        )
        if (ratio <= 0.0 || ratio.isNaN() || ratio.isInfinite()) return false
        val desiredHeight = cardWidth / ratio
        // 1px 容差，避免相等边界抖动。
        return desiredHeight < naturalHeight - 1.0
    }

    private fun updateThingCardAppearanceRatioOverriddenState() {
        val overridden = isThingCardMediaBackgroundRatioOverridden()
        mThingCardAppearanceRatioSlider?.isEnabled = !overridden
        val hint = mTvThingCardAppearanceRatioOverriddenHint
        if (hint != null) {
            if (overridden) {
                val isVideo = getCurrentThingCardAppearanceMediaSource()?.isVideo == true
                hint.setText(
                        if (isVideo) {
                            R.string.thing_card_appearance_ratio_overridden_hint_video
                        } else {
                            R.string.thing_card_appearance_ratio_overridden_hint
                        }
                )
                hint.visibility = View.VISIBLE
            } else {
                hint.visibility = View.GONE
            }
        }
    }

    private fun clampThingCardAppearanceSeekProgress(value: Int, maxValue: Int): Int {
        return max(0, min(maxValue, value))
    }

    private fun clampThingCardTargetAspectRatio(
            draft: ThingCardAppearance,
            source: ThingCardMediaHelper.MediaSource?,
            presentationKey: String,
            targetAspectRatio: Double
    ): Double {
        if (targetAspectRatio.isNaN() || targetAspectRatio.isInfinite() ||
                targetAspectRatio <= 0.0) {
            return getThingCardPresentationTargetAspectRatio(
                    draft,
                    source ?: return 1.0,
                    presentationKey
            )
        }
        val range = getThingCardRatioRange(draft, presentationKey, source)
        return max(range.minRatio, min(range.maxRatio, targetAspectRatio))
    }

    private fun normalizeThingCardAppearanceSideMediaWidth(widthPercent: Int): Int {
        return max(
                getThingCardAppearanceSideMediaWidthMinPercent(),
                min(getThingCardAppearanceSideMediaWidthMaxPercent(), widthPercent)
        )
    }

    private fun getThingCardAppearanceSideMediaWidthMinPercent(): Int {
        return resources.getInteger(R.integer.thing_card_side_media_width_min_percent)
    }

    private fun getThingCardAppearanceSideMediaWidthMaxPercent(): Int {
        return resources.getInteger(R.integer.thing_card_side_media_width_max_percent)
    }

    private fun getThingCardAppearanceDefaultMaskStrength(): Double {
        return resources.getInteger(
                R.integer.thing_card_media_background_default_mask_strength_percent
        ) / 100.0
    }

    private fun bindThingCardAppearanceBackgroundControls(draft: ThingCardAppearance) {
        if (!draft.mediaBackgroundEnabled) {
            mThingCardAppearanceBackgroundHeightSliderMinPercent = 0
            mLlThingCardAppearanceBackgroundControls!!.visibility = View.GONE
            return
        }

        val source = getCurrentThingCardAppearanceMediaSource() ?: run {
            mThingCardAppearanceBackgroundHeightSliderMinPercent = 0
            mLlThingCardAppearanceBackgroundControls!!.visibility = View.GONE
            return
        }
        val sourceAppearance = draft.sources[source.typePathName]
        mLlThingCardAppearanceBackgroundControls!!.visibility = View.VISIBLE
        (mSeekThingCardAppearanceBackgroundHeight!!.parent as? View)?.visibility = View.GONE
        mSeekThingCardAppearanceBackgroundMask!!.progress =
                clampThingCardAppearanceSeekProgress(
                        ((sourceAppearance?.mediaBackgroundMaskStrength()
                                ?: getThingCardAppearanceDefaultMaskStrength()) * 100).toInt(),
                        100
                )
    }

    private fun bindThingCardAppearanceChoice(
            view: TextView,
            selected: Boolean,
            enabled: Boolean
    ) {
        view.isEnabled = enabled
        view.alpha = if (enabled) 1.0f else 0.38f
        if (selected && enabled) {
            applyThingCardAppearanceSelectedPill(view)
        } else {
            view.background = null
            setThingCardAppearancePlainTextColor(
                    view,
                    ContextCompat.getColor(this, R.color.app_chrome_on_surface_secondary)
            )
        }
        applyThingCardAppearancePillRipple(view, selected && enabled)
    }

    /** 外观胶囊触摸 ripple：未选中 = 记事/文件夹色（胶囊），选中 = 按其明暗自适应（胶囊）。 */
    private fun applyThingCardAppearancePillRipple(view: TextView?, selected: Boolean) {
        if (view == null) return
        val accentBackground = getThingCardAppearanceAccentBackground()
                ?: ThingBackground.pure(getThingCardAppearanceAccentColor())
        view.foreground = if (selected) {
            val mask = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 1000f
                setColor(Color.WHITE)
            }
            RippleDrawable(
                    ColorStateList.valueOf(BackgroundUtil.adaptiveRippleColor(accentBackground)),
                    null,
                    mask
            )
        } else {
            GradientRippleDrawable(accentBackground, shapeOval = false, cornerRadiusPx = -1f)
        }
    }

    private fun applyThingCardAppearanceSelectedPill(textView: TextView) {
        val accentBackground = getThingCardAppearanceAccentBackground()
        val background = if (accentBackground != null) {
            BackgroundUtil.makeTranslucentGradient(accentBackground, 255)
        } else {
            GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(getThingCardAppearanceAccentColor())
            }
        }
        background.cornerRadius = 1000f
        textView.background = background

        val light = if (accentBackground != null) {
                BackgroundUtil.isLight(accentBackground)
        } else {
                BackgroundUtil.isLight(getThingCardAppearanceAccentColor())
        }
        val foregroundColor = ContextCompat.getColor(
                this,
                if (light) R.color.black_86p else R.color.white_86p
        )
        setThingCardAppearancePlainTextColor(textView, foregroundColor)
    }

    /**
     * 面板上那一行现在编辑的是哪种上限：true 为清单项个数、false 为内容文本行数。
     * null 表示这条记事没有内容文本也没有清单，整组不显示。二者互斥，永远只出现一版。
     */
    private fun thingCardAppearanceContentLimitIsChecklist(): Boolean? {
        val thing = mThingCardAppearancePanelThing ?: return null
        val content = thing.content
        if (content.isNullOrEmpty()) return null
        return CheckListHelper.isCheckListStr(content)
    }

    private fun bindThingCardAppearanceContentLimitControls(draft: ThingCardAppearance) {
        val group = mLlThingCardAppearanceContentLimit ?: return
        val isChecklist = thingCardAppearanceContentLimitIsChecklist()
        if (isChecklist == null) {
            group.visibility = View.GONE
            return
        }
        group.visibility = View.VISIBLE
        val fullSpan = draft.spanMode == Thing.THING_CARD_SPAN_FULL
        val override = if (isChecklist) {
            draft.checklistMaxItems(fullSpan)
        } else {
            draft.contentMaxLines(fullSpan)
        }
        val value = override
                ?: getThingCardAppearanceContentLimitDefault(isChecklist, fullSpan)
        mSeekThingCardAppearanceContentLimit?.let { seekBar ->
            seekBar.max = ThingCardContentLimitsHelper.MAX_LIMIT -
                    ThingCardContentLimitsHelper.MIN_LIMIT
            seekBar.progress = value - ThingCardContentLimitsHelper.MIN_LIMIT
            alignThingCardAppearanceSliderToTextEdges(seekBar)
        }
        bindThingCardAppearanceContentLimitLabel(isChecklist, value, override != null)
    }

    /**
     * 让滑动条两端与面板里其它文本的左右缘对齐：轨道内缩与滑块外探之和恒等于滑块半径，
     * 各让一半，与设置页、粒子动画设置页同一套。
     *
     * 面板这里比设置页多一层约束：滑块中心恒停在 `paddingStart` 与 `width - paddingEnd`
     * 上，滑块外缘因此会超出 SeekBar 自身的 bounds 而被父容器削掉半个。布局里用
     * `thing_card_appearance_slider_bleed` 这个负边距把 SeekBar 撑出内容区半个半径，
     * 这里再把内边距补足整个半径——轨道相对内容边界内缩半个半径、滑块外探半个半径，
     * 且滑块外缘正好落在自己的 bounds 上，不会被裁。对应的绘制空间由布局里那一串
     * `clipChildren="false"` 与 NestedScrollView 的 `clipToPadding="false"` 让出。
     *
     * 负边距必须写在布局里：在这里改 `MarginLayoutParams` 不生效（实测 bounds 不变）。
     */
    private fun alignThingCardAppearanceSliderToTextEdges(bar: SeekBar) {
        val radius = (bar.thumb?.intrinsicWidth ?: 0) / 2
        if (radius <= 0) return
        if (bar.paddingStart == radius && bar.paddingEnd == radius) return
        bar.setPaddingRelative(radius, bar.paddingTop, radius, bar.paddingBottom)
    }

    private fun bindThingCardAppearanceContentLimitLabel(
            isChecklist: Boolean,
            value: Int,
            overridden: Boolean
    ) {
        val label = getString(
                if (isChecklist) {
                    R.string.thing_card_appearance_checklist_max_items
                } else {
                    R.string.thing_card_appearance_content_max_lines
                }
        )
        mTvThingCardAppearanceContentLimit?.text = getString(
                if (overridden) {
                    R.string.thing_card_appearance_limit_value_format
                } else {
                    R.string.thing_card_appearance_limit_value_default_format
                },
                label,
                value
        )
    }

    private fun getThingCardAppearanceContentLimitDefault(
            isChecklist: Boolean,
            fullSpan: Boolean
    ): Int {
        return if (isChecklist) {
            ThingCardContentLimitsHelper.globalChecklistMaxItems(fullSpan)
        } else {
            ThingCardContentLimitsHelper.globalContentMaxLines(fullSpan)
        }
    }

    /**
     * 拖动即记录：拖到多少就存多少，即使恰好等于当前的全局默认值。只有从未拖动过的那一档
     * 才是"未设定"（字段为 null），读数上标「（默认）」。
     *
     * 全程 `bindPanel = false`：整面板重绑会走
     * [requestThingCardAppearancePanelSpaceUpdate] → 列表底部留白更新 →
     * [ensureThingCardAppearanceSelectedCardVisible]，把选中卡片顶到列表最顶，并为此先撑大
     * 底部留白——表现为改一次行数列表就来回滑一趟。这一组控件不改变面板自身的高度，也没有
     * 别的控件依赖它的取值，不需要重绑，读数在这里自己更新。
     */
    private fun updateThingCardAppearanceContentLimit(value: Int) {
        val draft = mThingCardAppearanceDraft ?: return
        val isChecklist = thingCardAppearanceContentLimitIsChecklist() ?: return
        val fullSpan = draft.spanMode == Thing.THING_CARD_SPAN_FULL
        val clamped = ThingCardContentLimitsHelper.clamp(value)
        val newDraft = if (isChecklist) {
            draft.withChecklistMaxItems(fullSpan, clamped)
        } else {
            draft.withContentMaxLines(fullSpan, clamped)
        }
        updateThingCardAppearanceDraft(newDraft, bindPanel = false)
        bindThingCardAppearanceContentLimitLabel(isChecklist, clamped, true)
    }

    private fun bindThingCardAppearanceAccentControls() {
        val accentBackground = getThingCardAppearanceAccentBackground()
        val accentColor = getThingCardAppearanceAccentColor()
        val uncheckedColor = ContextCompat.getColor(
                this,
                R.color.app_chrome_on_surface_secondary
        )

        TextViewCompat.setCompoundDrawableTintList(
                mTvThingCardAppearanceSource!!,
                ColorStateList.valueOf(uncheckedColor)
        )
        setThingCardAppearancePlainTextColor(
                mTvThingCardAppearanceSource,
                uncheckedColor
        )

        listOf(
                mSeekThingCardAppearanceVideoFrame,
                mSeekThingCardAppearanceSideWidth,
                mSeekThingCardAppearanceContentLimit,
                mSeekThingCardAppearanceBackgroundMask,
                mSeekThingCardAppearanceBackgroundHeight
        ).forEach { seekBar ->
            if (seekBar != null) {
                DisplayUtil.setSeekBarBackground(
                        seekBar,
                        accentBackground ?: ThingBackground.pure(accentColor)
                )
            }
        }
        mThingCardAppearanceRatioSlider?.setAccentBackground(
                accentBackground ?: ThingBackground.pure(accentColor),
                ContextCompat.getColor(this, R.color.app_chrome_on_surface_hint)
        )

        applyThingCardAppearanceAccentText(mBtThingCardAppearanceVideoFramePrevious)
        applyThingCardAppearanceAccentText(mBtThingCardAppearanceVideoFrameNext)
        applyThingCardAppearanceAccentText(mBtThingCardAppearancePreciseCrop)
        applyThingCardAppearanceAccentText(mBtConfirmThingCardAppearance)
        bindThingCardAppearanceColorButton()
        setThingCardAppearancePlainTextColor(
                mBtCancelThingCardAppearance,
                ContextCompat.getColor(this, R.color.app_chrome_dialog_cancel)
        )
        installThingCardAppearanceRipples()
    }

    private fun installThingCardAppearanceRipples() {
        val accentBackground = getThingCardAppearanceAccentBackground()
                ?: ThingBackground.pure(getThingCardAppearanceAccentColor())
        listOf(
                mBtThingCardAppearanceVideoFramePrevious,
                mBtThingCardAppearanceVideoFrameNext
        ).forEach { view ->
            BackgroundUtil.installAppChromePillRipple(view, this)
        }
        // 封面图片右侧的来源选择按钮 → 记事/文件夹色（胶囊）。
        mTvThingCardAppearanceSource?.foreground =
                GradientRippleDrawable(accentBackground, shapeOval = false, cornerRadiusPx = -1f)
        // 选择型胶囊（卡片宽度 / 文件夹大小 / 媒体位置）：未选中用记事/文件夹色波纹、选中自适应。
        // 选中态由 applyThingCardAppearanceSelectedPill 设上非空背景，据此判断（兼顾颜色变化时刷新）。
        listOf(
                mBtThingCardAppearanceSpanNormal,
                mBtThingCardAppearanceSpanFull,
                mBtThingCardAppearancePlacementTop,
                mBtThingCardAppearancePlacementBottom,
                mBtThingCardAppearancePlacementLeft,
                mBtThingCardAppearancePlacementRight,
                mBtThingCardAppearancePlacementBackground
        ).forEach { view ->
            applyThingCardAppearancePillRipple(view, view?.background != null)
        }
        // 取消：保持 app chrome 对话框按钮样式（中性胶囊）。
        BackgroundUtil.installAppChromeDialogActionButton(mBtCancelThingCardAppearance, this)
        // 裁切封面：格式同对话框按钮，但 ripple 用记事/文件夹色（胶囊）。
        BackgroundUtil.installAppChromeDialogActionButton(mBtThingCardAppearancePreciseCrop, this)
        mBtThingCardAppearancePreciseCrop?.foreground =
                GradientRippleDrawable(accentBackground, shapeOval = false, cornerRadiusPx = -1f)
        // 确定：格式同对话框按钮，但 ripple 用记事/文件夹色（胶囊）。
        BackgroundUtil.installAppChromeDialogActionButton(mBtConfirmThingCardAppearance, this)
        mBtConfirmThingCardAppearance?.foreground =
                GradientRippleDrawable(accentBackground, shapeOval = false, cornerRadiusPx = -1f)
        // 调整颜色 icon、颜色页返回按钮 → 记事/文件夹色（圆形）。
        mBtThingCardAppearanceChangeColor?.foreground =
                GradientRippleDrawable(accentBackground, shapeOval = true)
        mBtTcaColorPageBack?.foreground =
                GradientRippleDrawable(accentBackground, shapeOval = true)
    }

    private fun bindThingCardAppearanceColorButton() {
        val button = mBtThingCardAppearanceChangeColor ?: return
        val background = getThingCardAppearanceAccentBackground()
            ?: App.defaultAccentBackground
        val raw = ContextCompat.getDrawable(this, R.drawable.act_change_color)
        button.setImageDrawable(BackgroundUtil.tintDrawable(resources, raw, background))
    }

    /** 进入颜色页：面板内容就地切换为编辑器（不另开面板）。 */
    private fun showThingCardAppearanceColorPage() {
        if (!isThingCardAppearancePanelShowing()) return
        hideThingCardAppearanceKeyboard()
        val editor = mThingCardAppearanceEditor ?: return
        editor.setBackground(getThingCardAppearanceAccentBackground())
        mTcaPreciseCropWasVisible = mBtThingCardAppearancePreciseCrop?.visibility == View.VISIBLE
        mTcaOnColorPage = true
        applyThingCardAppearancePageVisibility()
        requestThingCardAppearancePanelSpaceUpdate()
    }

    /** 返回外观设置页（页内导航，不提交，取消/确认仍代表整个面板会话）。 */
    private fun showThingCardAppearanceBodyPage() {
        hideThingCardAppearanceKeyboard()
        mTcaOnColorPage = false
        applyThingCardAppearancePageVisibility()
        requestThingCardAppearancePanelSpaceUpdate()
    }

    /** 开面板时复位到外观页（不动 precise crop，其可见性由 bind 决定）。 */
    private fun resetThingCardAppearanceToBodyPage() {
        mTcaOnColorPage = false
        mLlTcaTitleRow?.visibility = View.VISIBLE
        mLlTcaAppearanceBody?.visibility = View.VISIBLE
        mLlTcaColorPageTitle?.visibility = View.GONE
        mScrollTcaColorPage?.visibility = View.GONE
        mSepTcaTop?.visibility = View.GONE
        mSepTcaBottom?.visibility = View.GONE
    }

    private fun applyThingCardAppearancePageVisibility() {
        val onColor = mTcaOnColorPage
        mLlTcaTitleRow?.visibility = if (onColor) View.GONE else View.VISIBLE
        mLlTcaAppearanceBody?.visibility = if (onColor) View.GONE else View.VISIBLE
        mLlTcaColorPageTitle?.visibility = if (onColor) View.VISIBLE else View.GONE
        mScrollTcaColorPage?.visibility = if (onColor) View.VISIBLE else View.GONE
        if (onColor) {
            updateTcaSeparators()
        } else {
            mSepTcaTop?.visibility = View.GONE
            mSepTcaBottom?.visibility = View.GONE
        }
        mBtThingCardAppearancePreciseCrop?.visibility = when {
            onColor -> View.GONE
            mTcaPreciseCropWasVisible -> View.VISIBLE
            else -> View.GONE
        }
    }

    /** 颜色页顶/底分割线按滚动情况显隐（到顶隐藏顶部线，到底隐藏底部线）。 */
    private fun updateTcaSeparators() {
        if (!mTcaOnColorPage) return
        val sv = mScrollTcaColorPage ?: return
        mSepTcaTop?.visibility = if (sv.canScrollVertically(-1)) View.VISIBLE else View.INVISIBLE
        mSepTcaBottom?.visibility = if (sv.canScrollVertically(1)) View.VISIBLE else View.INVISIBLE
    }

    private fun updateThingCardAppearanceBackgroundDraft(background: ThingBackground) {
        val folder = mFolderCardAppearancePanelFolder
        if (folder != null) {
            folder.setBackground(background)
            requestThingCardAppearancePreviewRefresh()
            bindFolderCardAppearancePanel()
            requestThingCardAppearancePanelSpaceUpdate()
            if (mTcaOnColorPage) applyThingCardAppearancePageVisibility()
            refreshActivitySurfaceAndHeader()
            return
        }

        val thing = mThingCardAppearancePanelThing ?: return
        thing.setBackground(background)
        requestThingCardAppearancePreviewRefresh()
        bindThingCardAppearancePanel()
        requestThingCardAppearancePanelSpaceUpdate()
        if (mTcaOnColorPage) applyThingCardAppearancePageVisibility()
    }

    private fun openThingCardAppearanceCameraColorSampler() {
        doWithPermissionChecked(
            object : SimplePermissionCallback(this) {
                override fun onGranted() {
                    showThingCardAppearanceCameraColorSampler()
                }

                override fun onDenied() {
                    mNormalSnackbar!!.setMessage(R.string.error_permission_denied)
                    mNormalSnackbar!!.show()
                }
            },
            Def.Communication.REQUEST_PERMISSION_CAMERA_COLOR,
            Manifest.permission.CAMERA
        )
    }

    private fun showThingCardAppearanceCameraColorSampler() {
        val dialog = CameraColorSamplingDialogFragment()
        dialog.setInitialColor(getThingCardAppearanceAccentColor())
        dialog.setOnColorListener(object : CameraColorSamplingDialogFragment.OnColorListener {
            override fun onPreviewColor(color: Int) {}

            override fun onUseColor(color: Int) {
                // 回流到编辑器对应色区，再由编辑器回调更新草稿。
                mThingCardAppearanceEditor?.applyWorldColor(mTcaPendingWorldSlot, color)
            }

            override fun onCancelColorSampling() {}
        })
        dialog.show(supportFragmentManager, CameraColorSamplingDialogFragment.TAG)
    }

    private fun applyThingCardAppearanceAccentText(textView: TextView?) {
        if (textView == null) return
        val accentBackground = getThingCardAppearanceAccentBackground()
        if (accentBackground != null) {
            BackgroundUtil.applyTextBackground(textView, accentBackground)
        } else {
            setThingCardAppearancePlainTextColor(textView, getThingCardAppearanceAccentColor())
        }
    }

    private fun setThingCardAppearancePlainTextColor(textView: TextView?, color: Int) {
        if (textView == null) return
        textView.paint.setShader(null)
        textView.setTextColor(color)
        textView.invalidate()
    }

    private fun getThingCardAppearanceAccentBackground(): ThingBackground? {
        mFolderCardAppearancePanelFolder?.let { return it.getBackground() }
        return mThingCardAppearancePanelThing?.getBackground()
    }

    private fun getThingCardAppearanceAccentColor(): Int {
        return getThingCardAppearanceAccentBackground()?.representativeColor()
                ?: App.defaultAccentBackground.representativeColor()
    }

    private fun getThingCardAppearanceSourceText(
            mediaSource: ThingCardMediaHelper.MediaSource,
            defaultSource: Boolean
    ): String {
        val fileName = File(mediaSource.pathName).name
        val displayName = if (fileName.isEmpty()) mediaSource.pathName else fileName
        val mediaType = if (defaultSource) {
            getString(R.string.thing_card_appearance_source_default)
        } else {
            getThingCardAppearanceMediaTypeText(mediaSource)
        }
        return getString(R.string.thing_card_appearance_source_format, mediaType, displayName)
    }

    private fun getThingCardAppearanceMediaTypeText(
            mediaSource: ThingCardMediaHelper.MediaSource
    ): String {
        return getString(
                if (mediaSource.isVideo) {
                    R.string.thing_card_appearance_media_video
                } else {
                    R.string.thing_card_appearance_media_image
                }
        )
    }

    private fun getThingCardAppearancePreciseCropTextRes(
            mediaSource: ThingCardMediaHelper.MediaSource
    ): Int {
        return if (mediaSource.isVideo) {
            R.string.thing_card_appearance_precise_crop_video
        } else {
            R.string.thing_card_appearance_precise_crop
        }
    }

    @StringRes
    private fun getThingCardAppearanceThumbnailRatioTextRes(
            mediaSource: ThingCardMediaHelper.MediaSource
    ): Int {
        return if (mediaSource.isVideo) {
            R.string.thing_card_appearance_thumbnail_video_shape
        } else {
            R.string.thing_card_appearance_thumbnail_shape
        }
    }

    private fun showThingCardAppearanceSourceMenu() {
        val draft = mThingCardAppearanceDraft ?: return
        val thing = mThingCardAppearancePanelThing ?: return
        val sourceView = mTvThingCardAppearanceSource ?: return
        val defaultSource = ThingCardMediaHelper.resolveEffectiveMediaSource(
                thing.attachment,
                null
        ) ?: return
        val items = ArrayList<ThingCardAppearanceSourcePicker.Item>()
        items.add(
                ThingCardAppearanceSourcePicker.Item(
                        getThingCardAppearanceSourceText(defaultSource, true),
                        null
                )
        )
        var pickedIndex = 0
        for (i in mThingCardAppearanceMediaSources.indices) {
            val source = mThingCardAppearanceMediaSources[i]
            if (source.typePathName == draft.mediaSourceKey) {
                pickedIndex = i + 1
            }
            items.add(
                    ThingCardAppearanceSourcePicker.Item(
                            getThingCardAppearanceSourceText(source, false),
                            source.typePathName
                    )
            )
        }
        items.add(
                ThingCardAppearanceSourcePicker.Item(
                        getString(R.string.thing_card_appearance_source_none),
                        ThingCardAppearance.MEDIA_SOURCE_NONE
                )
        )
        if (ThingCardAppearance.isMediaSourceNone(draft.mediaSourceKey)) {
            pickedIndex = items.size - 1
        }

        mThingCardAppearanceSourcePicker?.dismiss()
        val picker = ThingCardAppearanceSourcePicker(
                this,
                window.decorView,
                items,
                pickedIndex,
                getThingCardAppearanceAccentBackground()
        ) { item ->
            updateThingCardAppearanceDraft(
                    mThingCardAppearanceDraft?.copy(mediaSourceKey = item.sourceKey)
            )
        }
        picker.setAnchor(sourceView)
        mThingCardAppearanceSourcePicker = picker
        picker.show()
    }

    private fun getCurrentThingCardAppearanceMediaSource(): ThingCardMediaHelper.MediaSource? {
        val thing = mThingCardAppearancePanelThing ?: return null
        val draft = mThingCardAppearanceDraft ?: return null
        return ThingCardMediaHelper.resolveEffectiveMediaSource(
                thing.attachment,
                draft.mediaSourceKey
        )
    }

    private fun getActiveThingCardPresentationKey(
            draft: ThingCardAppearance
    ): String {
        if (draft.mediaBackgroundEnabled) {
            return ThingCardAppearance.PRESENTATION_MEDIA_BACKGROUND
        }
        return if (draft.spanMode == Thing.THING_CARD_SPAN_FULL &&
                (draft.imagePlacement == Thing.THING_CARD_IMAGE_PLACEMENT_LEFT ||
                        draft.imagePlacement == Thing.THING_CARD_IMAGE_PLACEMENT_RIGHT)) {
            ThingCardAppearance.PRESENTATION_SIDE_PANEL
        } else {
            ThingCardAppearance.PRESENTATION_THUMBNAIL
        }
    }

    private fun getThingCardPresentationTargetAspectRatio(
            draft: ThingCardAppearance,
            source: ThingCardMediaHelper.MediaSource,
            presentationKey: String = getActiveThingCardPresentationKey(draft),
            sourceAppearance: ThingCardAppearance.SourceAppearance? =
                    draft.sources[source.typePathName]
    ): Double {
        val savedRatio = sourceAppearance
                ?.presentation(presentationKey)
                ?.targetAspectRatio
                ?.takeIf { it > 0.0 && !it.isNaN() && !it.isInfinite() }
        if (savedRatio != null) return savedRatio

        return when (presentationKey) {
            ThingCardAppearance.PRESENTATION_MEDIA_BACKGROUND ->
                sourceAppearance?.mediaBackgroundTargetAspectRatio()
                        ?: getCurrentMediaBackgroundDisplayAspectRatio()
                        ?: 1.0
            ThingCardAppearance.PRESENTATION_SIDE_PANEL ->
                sourceAppearance?.sidePanelTargetAspectRatio()
                        ?: getLegacySidePanelTargetAspectRatio(draft)
                        ?: 0.75
            else -> {
                val defaultRatio = getDefaultThingCardThumbnailTargetAspectRatio(draft)
                sourceAppearance?.thumbnailCropWithTargetRatio(defaultRatio)?.sourceAspectRatio
                        ?: defaultRatio
            }
        }
    }

    private fun getDefaultThingCardThumbnailTargetAspectRatio(
            draft: ThingCardAppearance
    ): Double {
        return if (draft.spanMode == Thing.THING_CARD_SPAN_FULL) 16.0 / 9.0 else 4.0 / 3.0
    }

    private fun getLegacySidePanelTargetAspectRatio(
            draft: ThingCardAppearance
    ): Double? {
        val contentWidth = getThingCardAppearancePreviewCardWidth()
        if (contentWidth <= 0) return null
        val sideWidth = contentWidth * normalizeThingCardAppearanceSideMediaWidth(
                draft.sideMediaWidthPercent
        ) / 100
        val measuredSideHeight = getThingCardSidePanelMeasuredHeightForMediaWidth(sideWidth)
        return max(0.05, min(10.0, sideWidth.toDouble() / measuredSideHeight.toDouble()))
    }

    private fun getThingCardPresentationCrop(
            sourceAppearance: ThingCardAppearance.SourceAppearance?,
            presentationKey: String
    ): ThingCardAppearance.ThingCardMediaCrop {
        val presentationCrop = sourceAppearance?.presentation(presentationKey)?.crop
        if (presentationCrop != null) return presentationCrop
        return when (presentationKey) {
            ThingCardAppearance.PRESENTATION_MEDIA_BACKGROUND ->
                toThingCardMediaCrop(sourceAppearance?.mediaBackgroundCrop())
            ThingCardAppearance.PRESENTATION_SIDE_PANEL ->
                toThingCardMediaCrop(sourceAppearance?.sidePanelCrop())
            else -> toThingCardMediaCrop(sourceAppearance?.thumbnailCropWithTargetRatio(1.0))
        }
    }

    private fun toThingCardMediaCrop(
            crop: ThingCardAppearance.ThingCardThumbnailCrop?
    ): ThingCardAppearance.ThingCardMediaCrop {
        return ThingCardAppearance.ThingCardMediaCrop(
                centerX = crop?.centerX ?: ThingCardAppearance.DEFAULT_CROP_CENTER,
                centerY = crop?.centerY ?: ThingCardAppearance.DEFAULT_CROP_CENTER,
                scale = crop?.scale ?: ThingCardAppearance.DEFAULT_USER_SCALE
        )
    }

    private fun toThingCardMediaCrop(
            crop: ThingCardAppearance.ThingCardMediaBackgroundCrop?
    ): ThingCardAppearance.ThingCardMediaCrop {
        return ThingCardAppearance.ThingCardMediaCrop(
                centerX = crop?.centerX ?: ThingCardAppearance.DEFAULT_CROP_CENTER,
                centerY = crop?.centerY ?: ThingCardAppearance.DEFAULT_CROP_CENTER,
                scale = crop?.scale ?: ThingCardAppearance.DEFAULT_USER_SCALE
        )
    }

    private fun updateThingCardCurrentCrop(
            centerX: Double? = null,
            centerY: Double? = null,
            scale: Double? = null,
            sourceAspectRatio: Double? = null,
            videoFrameMs: Long? = null
    ) {
        val draft = mThingCardAppearanceDraft ?: return
        val source = getCurrentThingCardAppearanceMediaSource() ?: return
        val presentationKey = getActiveThingCardPresentationKey(draft)
        updateCurrentThingCardSourceAppearance { sourceAppearance ->
            val existing = sourceAppearance.presentation(presentationKey)
            val crop = getThingCardPresentationCrop(sourceAppearance, presentationKey)
            val newCrop = crop.copy(
                    centerX = centerX ?: crop.centerX,
                    centerY = centerY ?: crop.centerY,
                    scale = scale ?: crop.scale
            )
            val presentation = (existing ?: ThingCardAppearance.MediaPresentationAppearance())
                    .copy(
                            targetAspectRatio = sourceAspectRatio
                                    ?: existing?.targetAspectRatio
                                    ?: getThingCardPresentationTargetAspectRatio(
                                            draft,
                                            source,
                                            presentationKey,
                                            sourceAppearance
                                    ),
                            crop = newCrop
                    )
            sourceAppearance
                    .withPresentation(presentationKey, presentation)
                    .copy(videoFrameMs = videoFrameMs ?: sourceAppearance.videoFrameMs)
        }
    }

    private fun openThingCardCropEditor() {
        (supportFragmentManager.findFragmentByTag(MediaCropAppearanceDialogFragment.TAG)
                as? DialogFragment)?.dismissAllowingStateLoss()
        MediaCropAppearanceDialogFragment.newInstance(
                MediaCropAppearanceDialogFragment.REQUEST_THING_CARD_CROP
        ).show(
                supportFragmentManager,
                MediaCropAppearanceDialogFragment.TAG
        )
    }

    override fun getMediaCropAppearanceDialogWidthPx(
            fragment: MediaCropAppearanceDialogFragment,
            requestKey: String,
            position: Int
    ): Int {
        if (requestKey != MediaCropAppearanceDialogFragment.REQUEST_THING_CARD_CROP) {
            return ViewGroup.LayoutParams.WRAP_CONTENT
        }
        val density = resources.displayMetrics.density
        val windowHorizontalMargin = (density * 16).toInt()
        return getThingCardAppearanceConstrainedWidth(
                DisplayUtil.getScreenSize(this).x - windowHorizontalMargin * 2
        )
    }

    override fun createMediaCropAppearanceDialogContent(
            fragment: MediaCropAppearanceDialogFragment,
            requestKey: String,
            position: Int
    ): MediaCropAppearanceDialogFragment.Content? {
        if (requestKey != MediaCropAppearanceDialogFragment.REQUEST_THING_CARD_CROP) return null
        val draft = mThingCardAppearanceDraft ?: return null
        val source = getCurrentThingCardAppearanceMediaSource() ?: return null
        val bitmap = loadThingCardCropEditorBitmap(source) ?: return null
        val sourceAppearance = draft.sources[source.typePathName]
        val presentationKey = getActiveThingCardPresentationKey(draft)
        val crop = getThingCardPresentationCrop(sourceAppearance, presentationKey)
        val cropCenterX = crop.centerX
        val cropCenterY = crop.centerY
        val cropScale = crop.scale

        val density = resources.displayMetrics.density
        val contentHorizontalMargin = resources.getDimensionPixelSize(
                R.dimen.app_chrome_dialog_title_margin_horizontal
        )
        val dialogWidth = getMediaCropAppearanceDialogWidthPx(fragment, requestKey, position)
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.clipChildren = false
        root.clipToPadding = false
        root.setBackgroundResource(R.drawable.bg_app_chrome_surface_elevated_rounded)

        val title = TextView(this)
        title.setText(getThingCardAppearancePreciseCropTextRes(source))
        applyThingCardAppearanceAccentText(title)
        title.setTextSize(
                TypedValue.COMPLEX_UNIT_PX,
                resources.getDimension(R.dimen.app_chrome_dialog_title_text_size)
        )
        title.setTypeface(title.typeface, Typeface.BOLD)
        title.gravity = Gravity.CENTER_VERTICAL
        root.addView(
                title,
                LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    setMargins(
                            contentHorizontalMargin,
                            resources.getDimensionPixelSize(
                                    R.dimen.app_chrome_dialog_title_margin_top
                            ),
                            contentHorizontalMargin,
                            0
                    )
                }
        )

        val rawTargetAspectRatio = getThingCardCropEditorTargetAspectRatio(draft, source)
        val ratioRange = getThingCardThumbnailRatioRange()
        val targetAspectRatio = RatioSlider.quantize(
                rawTargetAspectRatio, ratioRange.minRatio, ratioRange.maxRatio
        )
        val initialVideoFrameMs = if (source.isVideo) {
            sourceAppearance?.videoFrameMs ?: 0L
        } else {
            null
        }
        val videoCropView: ThingCardVideoCropEditorView?
        val cropEditor: ThingCardCropEditorController
        val cropEditorView: View
        if (source.isVideo) {
            val view = ThingCardVideoCropEditorView(this)
            view.setAccentBackground(
                    getThingCardAppearanceAccentBackground()
                            ?: ThingBackground.pure(getThingCardAppearanceAccentColor())
            )
            view.setCropVideo(
                    source.pathName,
                    targetAspectRatio,
                    cropCenterX,
                    cropCenterY,
                    cropScale,
                    initialVideoFrameMs ?: 0L,
                    bitmap,
                    bitmap.width,
                    bitmap.height
            )
            videoCropView = view
            cropEditor = view
            cropEditorView = view
        } else {
            val view = ThingCardCropEditorView(this)
            view.setCropBitmap(
                    bitmap,
                    targetAspectRatio,
                    cropCenterX,
                    cropCenterY,
                    cropScale
            )
            videoCropView = null
            cropEditor = view
            cropEditorView = view
        }
        root.addView(
                cropEditorView,
                LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        getThingCardCropEditorPreviewHeight(
                                bitmap,
                                dialogWidth,
                                contentHorizontalMargin
                        )
                ).apply {
                    setMargins(
                            contentHorizontalMargin,
                            (density * 6).toInt(),
                            contentHorizontalMargin,
                            0
                    )
                }
        )
        val videoFrameControls = if (source.isVideo && videoCropView != null) {
            createThingCardCropEditorVideoFrameControls(
                    videoCropView,
                    source,
                    initialVideoFrameMs ?: 0L
            )
        } else {
            null
        }
        if (videoFrameControls != null) {
            root.addView(
                    videoFrameControls.view,
                    LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        setMargins(
                                contentHorizontalMargin,
                                (density * 6).toInt(),
                                contentHorizontalMargin,
                                0
                        )
                    }
            )
        }
        root.addView(
                createThingCardCropEditorRatioControls(
                        cropEditor,
                        targetAspectRatio,
                        getThingCardAppearanceThumbnailRatioTextRes(source)
                ),
                LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    setMargins(
                            contentHorizontalMargin,
                            (density * 6).toInt(),
                            contentHorizontalMargin,
                            0
                    )
                }
        )

        val buttons = LinearLayout(this)
        buttons.gravity = Gravity.RIGHT or Gravity.CENTER_VERTICAL
        buttons.orientation = LinearLayout.HORIZONTAL
        buttons.clipChildren = false
        buttons.clipToPadding = false
        buttons.addView(createThingCardCropEditorButton(R.string.cancel, false) {
            fragment.dismiss()
        })
        buttons.addView(createThingCardCropEditorButton(R.string.confirm) {
            val confirmedAspectRatio = cropEditor.getTargetAspectRatio()
            val ratioChanged = abs(confirmedAspectRatio - targetAspectRatio) > 0.0001
            val confirmedVideoFrameMs = videoFrameControls?.getFrameMs?.invoke()
            val videoFrameChanged = confirmedVideoFrameMs != null &&
                    confirmedVideoFrameMs != initialVideoFrameMs
            updateThingCardCurrentCrop(
                    centerX = cropEditor.getCropCenterX(),
                    centerY = cropEditor.getCropCenterY(),
                    scale = cropEditor.getCropUserScale(),
                    sourceAspectRatio = confirmedAspectRatio,
                    videoFrameMs = confirmedVideoFrameMs
            )
            if (!ratioChanged && !videoFrameChanged) {
                applyCurrentThingCardCropToVisiblePreview()
            }
            fragment.dismiss()
        })
        root.addView(
                buttons,
                LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    setMargins(
                            resources.getDimensionPixelSize(
                                    R.dimen.app_chrome_dialog_action_row_margin_horizontal
                            ),
                            resources.getDimensionPixelSize(
                                    R.dimen.app_chrome_dialog_action_row_margin_top
                            ),
                            resources.getDimensionPixelSize(
                                    R.dimen.app_chrome_dialog_action_row_margin_horizontal
                            ),
                            resources.getDimensionPixelSize(
                                    R.dimen.app_chrome_dialog_action_row_margin_bottom
                            )
                    )
                }
        )

        return MediaCropAppearanceDialogFragment.Content(root) {
            videoFrameControls?.stopPlayback?.invoke()
            videoCropView?.release()
        }
    }

    private fun updateThingCardAppearancePanelWidth() {
        val panel = mThingCardAppearancePanel ?: return
        val lp = panel.layoutParams as? FrameLayout.LayoutParams ?: return
        val parentWidth = (panel.parent as? View)?.width ?: 0
        val containerWidth = if (parentWidth > 0) {
            parentWidth
        } else {
            DisplayUtil.getScreenSize(this).x
        }
        val availableWidth = containerWidth - lp.leftMargin - lp.rightMargin
        val targetWidth = getThingCardAppearanceConstrainedWidth(availableWidth)
        val targetGravity = Gravity.BOTTOM or
                Gravity.CENTER_HORIZONTAL
        if (lp.width != targetWidth || lp.gravity != targetGravity) {
            lp.width = targetWidth
            lp.gravity = targetGravity
            panel.layoutParams = lp
        }
    }

    private fun updateThingCardAppearancePanelMaxHeight() {
        val panel = mThingCardAppearancePanel as? ScrollAwareColumn ?: return
        val parent = panel.parent as? View ?: return
        val lp = panel.layoutParams as? FrameLayout.LayoutParams ?: return
        val parentHeight = parent.height
        if (parentHeight <= 0) {
            panel.maxMeasuredHeightPx = 0
            return
        }

        val topReserved = (mActionbar?.bottom ?: 0) + getThingCardListItemSpacingPx()
        val availableHeight = parentHeight - topReserved - lp.topMargin - lp.bottomMargin
        val cardReserved = getThingCardAppearancePanelCardReserveHeight(availableHeight)
        val maxHeight = availableHeight - cardReserved
        panel.maxMeasuredHeightPx = max(0, maxHeight)
    }

    private fun getThingCardAppearancePanelCardReserveHeight(availableHeight: Int): Int {
        if (availableHeight <= 0) return 0

        val spacing = getThingCardListItemSpacingPx()
        val peekHeight = resources.getDimensionPixelSize(
                R.dimen.thing_card_appearance_panel_card_peek_height
        )
        return min(availableHeight, peekHeight + spacing)
    }

    private fun getThingCardAppearanceConstrainedWidth(availableWidth: Int): Int {
        val maxWidth = resources.getDimensionPixelSize(R.dimen.thing_card_appearance_max_width)
        return min(max(1, availableWidth), maxWidth)
    }

    private fun getThingCardCropEditorPreviewHeight(
            bitmap: Bitmap,
            dialogWidth: Int,
            contentHorizontalMargin: Int
    ): Int {
        val screenSize = DisplayUtil.getScreenSize(this)
        val contentWidth = max(1, dialogWidth - contentHorizontalMargin * 2)
        val rawHeight = (contentWidth * bitmap.height.toDouble() /
                max(1, bitmap.width).toDouble()).toInt()
        val minHeight = (resources.displayMetrics.density * 160).toInt()
        val maxHeight = (screenSize.y * 0.52f).toInt()
        return max(minHeight, min(maxHeight, rawHeight))
    }

    private data class ThingCardCropEditorVideoFrameControls(
            val view: View,
            val getFrameMs: () -> Long,
            val stopPlayback: () -> Unit
    )

    private fun createThingCardCropEditorVideoFrameControls(
            cropView: ThingCardVideoCropEditorView,
            source: ThingCardMediaHelper.MediaSource,
            initialFrameMs: Long
    ): ThingCardCropEditorVideoFrameControls? {
        val durationMs = getThingCardAppearanceVideoDurationMs(source.pathName)
        if (durationMs <= 0) return null
        val maxFrameMs = getThingCardVideoFrameMaxMs(durationMs)

        val density = resources.displayMetrics.density
        var frameMs = clampThingCardVideoFrameMs(initialFrameMs, durationMs)
        var updatingSeekBarFromVideo = false

        val container = LinearLayout(this)
        container.orientation = LinearLayout.HORIZONTAL
        container.gravity = Gravity.CENTER_VERTICAL

        lateinit var playPauseButton: ImageView
        lateinit var seekBar: SeekBar

        fun updatePlayPauseButton(isPlaying: Boolean = cropView.isPlaying()) {
            playPauseButton.setImageResource(
                    if (isPlaying) {
                        R.drawable.ic_thing_card_crop_pause
                    } else {
                        R.drawable.ic_thing_card_crop_play
                    }
            )
            playPauseButton.contentDescription = getString(
                    if (isPlaying) {
                        R.string.thing_card_appearance_video_frame_pause
                    } else {
                        R.string.thing_card_appearance_video_frame_play
                    }
            )
            playPauseButton.setColorFilter(
                    ContextCompat.getColor(this, R.color.app_chrome_on_surface_secondary)
            )
        }

        fun setFrameMs(newFrameMs: Long, seekVideo: Boolean = true) {
            frameMs = clampThingCardVideoFrameMs(newFrameMs, durationMs)
            if (seekBar.progress != frameMs.toInt()) {
                updatingSeekBarFromVideo = !seekVideo
                seekBar.progress = frameMs.toInt()
                updatingSeekBarFromVideo = false
            }
            if (seekVideo) {
                cropView.seekTo(frameMs)
            }
        }

        playPauseButton = createThingCardCropEditorIconButton(
                R.drawable.ic_thing_card_crop_play,
                R.string.thing_card_appearance_video_frame_play
        )
        playPauseButton.setOnClickListener {
            if (cropView.isPlaying()) {
                cropView.pause()
            } else {
                if (frameMs >= maxFrameMs) {
                    setFrameMs(0L, true)
                }
                cropView.play()
            }
            updatePlayPauseButton()
        }
        updatePlayPauseButton()
        container.addView(
                playPauseButton,
                LinearLayout.LayoutParams(
                        (density * 40).toInt(),
                        (density * 40).toInt()
                )
        )

        val stopButton = createThingCardCropEditorIconButton(
                R.drawable.ic_thing_card_crop_stop,
                R.string.thing_card_appearance_video_frame_stop
        )
        stopButton.setOnClickListener {
            cropView.stopPlayback()
            setFrameMs(0L, false)
            updatePlayPauseButton()
        }
        container.addView(
                stopButton,
                LinearLayout.LayoutParams(
                        (density * 40).toInt(),
                        (density * 40).toInt()
                ).apply {
                    marginEnd = (density * 6).toInt()
                    rightMargin = (density * 6).toInt()
                }
        )

        seekBar = SeekBar(this)
        seekBar.max = maxFrameMs
        seekBar.progress = frameMs.toInt()
        DisplayUtil.setSeekBarBackground(
                seekBar,
                getThingCardAppearanceAccentBackground()
                        ?: ThingBackground.pure(getThingCardAppearanceAccentColor())
        )
        seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(
                    seekBar: SeekBar?,
                    progress: Int,
                    fromUser: Boolean
            ) {
                if (fromUser && !updatingSeekBarFromVideo) {
                    setFrameMs(progress.toLong())
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {
                cropView.pause()
                updatePlayPauseButton()
            }

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                seekBar ?: return
                setFrameMs(seekBar.progress.toLong())
            }
        })
        cropView.onPositionChanged = { currentFrameMs ->
            setFrameMs(currentFrameMs, false)
        }
        cropView.onPlayingChanged = { isPlaying ->
            updatePlayPauseButton(isPlaying)
        }
        cropView.seekTo(frameMs)
        container.addView(
                seekBar,
                LinearLayout.LayoutParams(
                        0,
                        (density * 40).toInt(),
                        1f
                )
        )

        return ThingCardCropEditorVideoFrameControls(
                view = container,
                getFrameMs = { cropView.getCurrentFrameMs() },
                stopPlayback = { cropView.pause() }
        )
    }

    private fun createThingCardCropEditorIconButton(
            iconRes: Int,
            contentDescriptionRes: Int
    ): ImageView {
        val button = ImageView(this)
        button.setImageResource(iconRes)
        button.contentDescription = getString(contentDescriptionRes)
        button.setColorFilter(
                ContextCompat.getColor(this, R.color.app_chrome_on_surface_secondary)
        )
        button.scaleType = ImageView.ScaleType.CENTER
        button.isClickable = true
        button.isFocusable = true
        val padding = (resources.displayMetrics.density * 8).toInt()
        button.setPadding(padding, padding, padding, padding)
        // 播放/暂停、停止按钮触摸 ripple 用记事/封面颜色，圆形。
        button.background = GradientRippleDrawable(
            getThingCardAppearanceAccentBackground()
                ?: ThingBackground.pure(getThingCardAppearanceAccentColor()),
            shapeOval = true
        )
        return button
    }

    private fun createThingCardCropEditorRatioControls(
            cropView: ThingCardCropEditorController,
            initialAspectRatio: Double,
            @StringRes labelRes: Int
    ): View {
        val container = LinearLayout(this)
        container.orientation = LinearLayout.VERTICAL

        val label = TextView(this)
        label.setText(labelRes)
        label.setTextColor(ContextCompat.getColor(this, R.color.app_chrome_on_surface_hint))
        label.textSize = 13f
        label.gravity = Gravity.CENTER_VERTICAL
        container.addView(
                label,
                LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        (resources.displayMetrics.density * 22).toInt()
                )
        )

        val accentBackground = getThingCardAppearanceAccentBackground()
        val accentColor = getThingCardAppearanceAccentColor()
        val ratioSlider = RatioSlider(this)
        ratioSlider.setAccentBackground(
                accentBackground ?: ThingBackground.pure(accentColor),
                ContextCompat.getColor(this, R.color.app_chrome_on_surface_hint)
        )
        ratioSlider.setRangeProvider {
            val range = getThingCardThumbnailRatioRange()
            range.minRatio to range.maxRatio
        }
        ratioSlider.setRatio(initialAspectRatio)
        ratioSlider.onRatioChanged = { snapped ->
            cropView.setTargetAspectRatio(snapped)
        }
        // 媒体背景比例被内容覆盖时，封面比例不可调，裁切 dialog 内的比例滑条同样置灰。
        ratioSlider.isEnabled = !isThingCardMediaBackgroundRatioOverridden()
        container.addView(
                ratioSlider,
                LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        (resources.displayMetrics.density * 52).toInt()
                )
        )
        return container
    }

    private fun createThingCardCropEditorButton(
            textRes: Int,
            useAccent: Boolean = true,
            onClick: () -> Unit
    ): TextView {
        val button = TextView(this)
        if (textRes != 0) {
            button.setText(textRes)
        }
        if (useAccent) {
            applyThingCardAppearanceAccentText(button)
        } else {
            setThingCardAppearancePlainTextColor(
                    button,
                    ContextCompat.getColor(this, R.color.app_chrome_dialog_cancel)
            )
        }
        button.gravity = Gravity.CENTER
        button.includeFontPadding = false
        button.setAllCaps(true)
        button.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                resources.getDimensionPixelSize(
                        R.dimen.app_chrome_dialog_action_button_height
                )
        ).apply {
            if (useAccent) {
                marginEnd = resources.getDimensionPixelSize(
                        R.dimen.app_chrome_dialog_action_button_margin_end
                )
                rightMargin = resources.getDimensionPixelSize(
                        R.dimen.app_chrome_dialog_action_button_margin_end
                )
            }
        }
        BackgroundUtil.installAppChromeDialogActionButton(button, this)
        if (useAccent) {
            // 确定按钮触摸 ripple 用记事/封面颜色（胶囊）。
            button.foreground = GradientRippleDrawable(
                    getThingCardAppearanceAccentBackground()
                            ?: ThingBackground.pure(getThingCardAppearanceAccentColor()),
                    shapeOval = false, cornerRadiusPx = -1f
            )
        }
        button.setOnClickListener { onClick() }
        return button
    }

    private fun applyCurrentThingCardCropToVisiblePreview() {
        val thing = mThingCardAppearancePanelThing ?: return
        val recyclerView = mRecyclerView ?: return
        val listPosition = mThingCardAppearanceSelectedListPosition
        if (listPosition < 0) return
        val holder = recyclerView.findViewHolderForAdapterPosition(listPosition)
                as? BaseThingsAdapter.BaseThingViewHolder
        mAdapter?.applyThingCardMediaCropToBoundHolder(holder, thing)
    }

    private fun applyCurrentThingCardMediaBackgroundHeightToVisiblePreview(): Boolean {
        val thing = mThingCardAppearancePanelThing ?: return false
        val recyclerView = mRecyclerView ?: return false
        val listPosition = mThingCardAppearanceSelectedListPosition
        if (listPosition < 0) return false
        val holder = recyclerView.findViewHolderForAdapterPosition(listPosition)
                as? BaseThingsAdapter.BaseThingViewHolder
        val applied = mAdapter?.applyThingCardMediaBackgroundHeightToBoundHolder(holder, thing) == true
        if (applied) {
            holder?.itemView?.requestLayout()
            recyclerView.requestLayout()
        }
        return applied
    }

    private fun getThingCardCropEditorTargetAspectRatio(
            draft: ThingCardAppearance,
            source: ThingCardMediaHelper.MediaSource
    ): Double {
        val sourceAppearance = draft.sources[source.typePathName]
        return getThingCardPresentationTargetAspectRatio(
                draft,
                source,
                getActiveThingCardPresentationKey(draft),
                sourceAppearance
        )
    }

    private fun getThingCardMediaBackgroundCropTargetHeight(
            draft: ThingCardAppearance,
            source: ThingCardMediaHelper.MediaSource,
            holder: BaseThingsAdapter.BaseThingViewHolder?,
            cardWidth: Int
    ): Int {
        if (cardWidth <= 0) return holder?.cv?.height ?: 0

        val sourceAppearance = draft.sources[source.typePathName]
        val targetAspectRatio = sourceAppearance?.mediaBackgroundTargetAspectRatio()
        var targetMinHeight = 0
        if (targetAspectRatio != null && targetAspectRatio > 0.0) {
            val maxHeight = getThingCardAppearancePreviewAvailableHeight() *
                    resources.getInteger(
                            R.integer.thing_card_media_background_home_max_height_percent
                    ) / 100
            targetMinHeight = min((cardWidth / targetAspectRatio).toInt(), maxHeight)
        }

        val naturalHeight = holder?.let {
            measureThingCardMediaBackgroundNaturalHeight(it, cardWidth)
        } ?: 0
        val measuredHeight = holder?.cv?.height ?: 0
        val computedHeight = max(targetMinHeight, naturalHeight)
        return if (computedHeight > 0) computedHeight else measuredHeight
    }

    private fun measureThingCardCropEditorNaturalHeight(view: View, width: Int): Int {
        if (width <= 0) return view.height
        val widthSpec = View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY)
        val heightSpec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        view.measure(widthSpec, heightSpec)
        return view.measuredHeight
    }

    private fun measureThingCardMediaBackgroundNaturalHeight(
            holder: BaseThingsAdapter.BaseThingViewHolder,
            width: Int
    ): Int {
        val textContent = holder.llTextContent ?: return 0
        val spacer = holder.vBottomStatusSpacer
        val textLp = textContent.layoutParams as LinearLayout.LayoutParams
        val oldTextHeight = textLp.height
        val oldTextWeight = textLp.weight
        val spacerLp = spacer?.layoutParams as? LinearLayout.LayoutParams
        val oldSpacerVisibility = spacer?.visibility
        val oldSpacerHeight = spacerLp?.height
        val oldSpacerWeight = spacerLp?.weight

        return try {
            if (textLp.height != ViewGroup.LayoutParams.WRAP_CONTENT || textLp.weight != 0f) {
                textLp.height = ViewGroup.LayoutParams.WRAP_CONTENT
                textLp.weight = 0f
                textContent.layoutParams = textLp
            }
            if (spacer != null && spacerLp != null &&
                    (spacer.visibility != View.GONE ||
                            spacerLp.height != 0 ||
                            spacerLp.weight != 0f)) {
                spacer.visibility = View.GONE
                spacerLp.height = 0
                spacerLp.weight = 0f
                spacer.layoutParams = spacerLp
            }
            measureThingCardCropEditorNaturalHeight(textContent, width)
        } finally {
            if (textLp.height != oldTextHeight || textLp.weight != oldTextWeight) {
                textLp.height = oldTextHeight
                textLp.weight = oldTextWeight
                textContent.layoutParams = textLp
            }
            if (spacer != null && spacerLp != null) {
                if (oldSpacerVisibility != null && spacer.visibility != oldSpacerVisibility) {
                    spacer.visibility = oldSpacerVisibility
                }
                if (oldSpacerHeight != null && oldSpacerWeight != null &&
                        (spacerLp.height != oldSpacerHeight ||
                                spacerLp.weight != oldSpacerWeight)) {
                    spacerLp.height = oldSpacerHeight
                    spacerLp.weight = oldSpacerWeight
                    spacer.layoutParams = spacerLp
                }
            }
        }
    }

    private fun loadThingCardCropEditorBitmap(
            source: ThingCardMediaHelper.MediaSource
    ): Bitmap? {
        return if (source.isVideo) {
            loadThingCardCropEditorVideoFrame(source)
        } else {
            decodeThingCardCropEditorImage(source.pathName)
        }
    }

    private fun loadThingCardCropEditorVideoFrame(
            source: ThingCardMediaHelper.MediaSource
    ): Bitmap? {
        val frameMs = mThingCardAppearanceDraft
                ?.sources
                ?.get(source.typePathName)
                ?.videoFrameMs
                ?: 0L
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(source.pathName)
            val durationMs = getThingCardAppearanceVideoDurationMs(source.pathName)
            val clampedFrameMs = clampThingCardVideoFrameMs(frameMs, durationMs)
            retriever.getFrameAtTime(
                    clampedFrameMs * 1000L,
                    MediaMetadataRetriever.OPTION_CLOSEST
            )
        } finally {
            retriever.release()
        }
    }

    private fun decodeThingCardCropEditorImage(pathName: String): Bitmap? {
        val maxSize = 2048
        val bounds = BitmapFactory.Options()
        bounds.inJustDecodeBounds = true
        BitmapFactory.decodeFile(pathName, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            val decoded = BitmapFactory.decodeFile(pathName) ?: return null
            return BitmapUtil.tryToGetRotatedBitmap(decoded, pathName)
        }

        val options = BitmapFactory.Options()
        options.inSampleSize = getThingCardCropEditorImageSampleSize(
                bounds.outWidth,
                bounds.outHeight,
                maxSize
        )
        val decoded = BitmapFactory.decodeFile(pathName, options) ?: return null
        return BitmapUtil.tryToGetRotatedBitmap(decoded, pathName)
    }

    private fun getThingCardCropEditorImageSampleSize(
            width: Int,
            height: Int,
            maxSize: Int
    ): Int {
        var sampleSize = 1
        var sampledWidth = width
        var sampledHeight = height
        while (sampledWidth / 2 >= maxSize || sampledHeight / 2 >= maxSize) {
            sampleSize *= 2
            sampledWidth /= 2
            sampledHeight /= 2
        }
        return sampleSize
    }

    private fun updateThingCardActiveTargetAspectRatio(targetAspectRatio: Double) {
        val draft = mThingCardAppearanceDraft ?: return
        val source = getCurrentThingCardAppearanceMediaSource() ?: return
        val presentationKey = getActiveThingCardPresentationKey(draft)
        updateCurrentThingCardSourceAppearance { sourceAppearance ->
            val current = sourceAppearance.presentation(presentationKey)
                    ?: ThingCardAppearance.MediaPresentationAppearance(
                            crop = getThingCardPresentationCrop(sourceAppearance, presentationKey)
                    )
            sourceAppearance.withPresentation(
                    presentationKey,
                    current.copy(
                            targetAspectRatio = clampThingCardTargetAspectRatio(
                                    draft,
                                    source,
                                    presentationKey,
                                    targetAspectRatio
                            )
                    )
            )
        }
    }

    private fun updateThingCardSidePanelTargetWidthPercent(widthPercent: Int) {
        val draft = mThingCardAppearanceDraft ?: return
        val source = getCurrentThingCardAppearanceMediaSource() ?: return
        val presentationKey = getActiveThingCardPresentationKey(draft)
        if (presentationKey != ThingCardAppearance.PRESENTATION_SIDE_PANEL) return

        val targetAspectRatio = getThingCardSidePanelTargetAspectRatioForWidthPercent(
                normalizeThingCardAppearanceSideMediaWidth(widthPercent)
        )
        updateCurrentThingCardSourceAppearance { sourceAppearance ->
            val current = sourceAppearance.presentation(presentationKey)
                    ?: ThingCardAppearance.MediaPresentationAppearance(
                            crop = getThingCardPresentationCrop(sourceAppearance, presentationKey)
                    )
            sourceAppearance.withPresentation(
                    presentationKey,
                    current.copy(
                            targetAspectRatio = clampThingCardTargetAspectRatio(
                                    draft,
                                    source,
                                    presentationKey,
                                    targetAspectRatio
                            )
                    )
            )
        }
    }

    private fun updateThingCardBackgroundMask(maskStrength: Double) {
        val draft = mThingCardAppearanceDraft ?: return
        val source = getCurrentThingCardAppearanceMediaSource() ?: return
        updateCurrentThingCardSourceAppearance { sourceAppearance ->
            val presentationKey = ThingCardAppearance.PRESENTATION_MEDIA_BACKGROUND
            val current = sourceAppearance.presentation(presentationKey)
                    ?: ThingCardAppearance.MediaPresentationAppearance(
                            targetAspectRatio = getThingCardPresentationTargetAspectRatio(
                                    draft,
                                    source,
                                    presentationKey,
                                    sourceAppearance
                            ),
                            crop = getThingCardPresentationCrop(sourceAppearance, presentationKey)
                    )
            sourceAppearance.withPresentation(
                    presentationKey,
                    current.copy(maskStrength = maskStrength)
            )
        }
    }

    private fun updateThingCardBackgroundHeight(heightPercent: Int) {
        val range = getThingCardThumbnailRatioRange()
        updateThingCardActiveTargetAspectRatio(
                RatioSlider.ratioFromProgress(heightPercent, range.minRatio, range.maxRatio)
        )
        if (!applyCurrentThingCardMediaBackgroundHeightToVisiblePreview()) {
            requestThingCardAppearancePreviewRefresh()
        }
    }

    private fun updateThingCardVideoFrame(videoFrameMs: Long) {
        val source = getCurrentThingCardAppearanceMediaSource() ?: return
        if (!source.isVideo) return
        val durationMs = getThingCardAppearanceVideoDurationMs(source.pathName)
        val clampedFrameMs = clampThingCardVideoFrameMs(videoFrameMs, durationMs)

        updateCurrentThingCardSourceAppearance { sourceAppearance ->
            sourceAppearance.copy(videoFrameMs = clampedFrameMs)
        }
    }

    private fun getThingCardVideoFrameMaxMs(durationMs: Int): Int {
        if (durationMs <= 0) return 0
        return max(0, durationMs - THING_CARD_VIDEO_END_FRAME_GUARD_MS)
    }

    private fun clampThingCardVideoFrameMs(valueMs: Long, durationMs: Int): Long {
        val value = when {
            valueMs < 0L -> 0
            valueMs > Int.MAX_VALUE -> Int.MAX_VALUE
            else -> valueMs.toInt()
        }
        return clampThingCardAppearanceSeekProgress(
                value,
                getThingCardVideoFrameMaxMs(durationMs)
        ).toLong()
    }

    private fun getThingCardBackgroundHeightSliderMinPercent(
            maxPercent: Int = resources.getInteger(
                    R.integer.thing_card_media_background_home_max_height_percent
            )
    ): Int {
        val availableHeight = getThingCardAppearancePreviewAvailableHeight()
        if (availableHeight <= 0) return 0
        val naturalHeight = getThingCardBackgroundNaturalHeight()
        if (naturalHeight <= 0) return 0
        val minPercent = ceil(naturalHeight * 100.0 / availableHeight).toInt()
        return max(0, min(maxPercent, minPercent))
    }

    private fun getThingCardBackgroundNaturalHeight(): Int {
        val recyclerView = mRecyclerView ?: return 0
        val listPosition = mThingCardAppearanceSelectedListPosition
        if (listPosition < 0) return 0
        val holder = recyclerView.findViewHolderForAdapterPosition(listPosition)
                as? BaseThingsAdapter.BaseThingViewHolder
                ?: return 0
        val width = (holder.llContent?.layoutParams?.width ?: 0).takeIf { it > 0 }
                ?: getThingCardAppearancePreviewCardWidth()
        if (width <= 0) return 0
        return measureThingCardMediaBackgroundNaturalHeight(holder, width)
    }

    private fun getThingCardBackgroundHeightRatio(heightPercent: Int): Double? {
        val availableHeight = getThingCardAppearancePreviewAvailableHeight()
        val cardWidth = getThingCardAppearancePreviewCardWidth()
        if (availableHeight <= 0 || cardWidth <= 0) return null

        val maxPercent = resources.getInteger(
                R.integer.thing_card_media_background_home_max_height_percent
        )
        val targetPercent = max(1, min(maxPercent, heightPercent))
        return availableHeight * targetPercent / 100.0 / cardWidth
    }

    private fun getThingCardBackgroundHeightPercent(heightRatio: Double?): Int {
        if (heightRatio == null || heightRatio <= 0.0) {
            return 0
        }
        val availableHeight = getThingCardAppearancePreviewAvailableHeight()
        val cardWidth = getThingCardAppearancePreviewCardWidth()
        if (availableHeight <= 0 || cardWidth <= 0) return 0

        return (cardWidth * heightRatio / availableHeight * 100.0).toInt()
    }

    private fun getThingCardAppearancePreviewAvailableHeight(): Int {
        val recyclerView = mRecyclerView ?: return DisplayUtil.getScreenSize(this).y
        val height = recyclerView.height -
                recyclerView.paddingTop -
                mThingCardAppearancePanelOriginalPaddingBottom
        if (height > 0) return height
        return DisplayUtil.getScreenSize(this).y
    }

    private fun getThingCardAppearancePreviewCardWidth(): Int {
        if (mThingCardAppearanceSelectedListPosition >= 0) {
            val holder = mRecyclerView!!.findViewHolderForAdapterPosition(
                    mThingCardAppearanceSelectedListPosition
            )
            val width = holder?.itemView?.width ?: 0
            if (width > 0) return width
        }
        return DisplayUtil.getThingCardWidth(this)
    }

    private fun updateCurrentThingCardSourceAppearance(
            updater: (ThingCardAppearance.SourceAppearance) ->
                    ThingCardAppearance.SourceAppearance
    ) {
        val draft = mThingCardAppearanceDraft ?: return
        val source = getCurrentThingCardAppearanceMediaSource() ?: return
        val current = draft.sources[source.typePathName]
                ?: ThingCardAppearance.SourceAppearance(
                        fileSize = source.fileSize,
                        lastModified = source.lastModified
                )
        val newSources = LinkedHashMap(draft.sources)
        newSources[source.typePathName] = updater(current)
        updateThingCardAppearanceDraft(draft.copy(sources = newSources))
    }

    private fun updateThingCardAppearanceDraft(
            newDraft: ThingCardAppearance?,
            requestPreviewRefresh: Boolean = true,
            bindPanel: Boolean = true
    ) {
        val thing = mThingCardAppearancePanelThing ?: return
        if (newDraft == null) return

        val preparedDraft = seedThingCardPresentationForDraftTransition(
                thing,
                mThingCardAppearanceDraft,
                newDraft
        )
        mThingCardAppearanceDraft = preparedDraft
        thing.thingCardAppearance = preparedDraft
        if (requestPreviewRefresh) {
            requestThingCardAppearancePreviewRefresh()
        }
        if (bindPanel) {
            bindThingCardAppearancePanel()
            requestThingCardAppearancePanelSpaceUpdate()
        }
    }

    private fun seedThingCardPresentationForDraftTransition(
            thing: Thing,
            oldDraft: ThingCardAppearance?,
            newDraft: ThingCardAppearance
    ): ThingCardAppearance {
        val source = ThingCardMediaHelper.resolveEffectiveMediaSource(
                thing.attachment,
                newDraft.mediaSourceKey
        ) ?: return newDraft
        val targetKey = getActiveThingCardPresentationKey(newDraft)
        val current = newDraft.sources[source.typePathName]
                ?: ThingCardAppearance.SourceAppearance(
                        fileSize = source.fileSize,
                        lastModified = source.lastModified
                )
        if (current.presentation(targetKey) != null) return newDraft

        val oldKey = oldDraft?.let { getActiveThingCardPresentationKey(it) }
        val oldSourceAppearance = oldDraft?.sources?.get(source.typePathName)
        val seedPresentation = oldKey?.let { oldSourceAppearance?.presentation(it) }
        val seedCrop = seedPresentation?.crop
                ?: oldKey?.let { getThingCardPresentationCrop(oldSourceAppearance, it) }
                ?: getThingCardPresentationCrop(current, targetKey)
        val legacySideRatio = if (targetKey == ThingCardAppearance.PRESENTATION_SIDE_PANEL) {
            getLegacySidePanelTargetAspectRatio(newDraft)
        } else {
            null
        }
        val seedRatio = legacySideRatio
                ?: seedPresentation?.targetAspectRatio
                ?: oldKey?.let {
                    getThingCardPresentationTargetAspectRatio(
                            oldDraft,
                            source,
                            it,
                            oldSourceAppearance
                    )
                }
                ?: getThingCardPresentationTargetAspectRatio(newDraft, source, targetKey, current)
        val clampedRatio = clampThingCardTargetAspectRatio(
                newDraft,
                source,
                targetKey,
                seedRatio
        )
        val seededPresentation = ThingCardAppearance.MediaPresentationAppearance(
                targetAspectRatio = clampedRatio,
                crop = seedCrop,
                maskStrength = if (targetKey == ThingCardAppearance.PRESENTATION_MEDIA_BACKGROUND) {
                    seedPresentation?.maskStrength
                            ?: current.mediaBackgroundMaskStrength()
                } else {
                    null
                }
        )
        val newSources = LinkedHashMap(newDraft.sources)
        newSources[source.typePathName] = current.withPresentation(targetKey, seededPresentation)
        return newDraft.copy(sources = newSources)
    }

    private fun requestThingCardAppearancePreviewRefresh() {
        val recyclerView = mRecyclerView ?: return
        if (mThingCardAppearancePreviewRefreshPosted) return
        mThingCardAppearancePreviewRefreshPosted = true
        recyclerView.postOnAnimation {
            mThingCardAppearancePreviewRefreshPosted = false
            refreshThingCardAppearancePreviewNow()
        }
    }

    private fun refreshThingCardAppearancePreviewNow() {
        if (!isThingCardAppearancePanelShowing()) return
        val recyclerView = mRecyclerView ?: return
        val listPosition = mThingCardAppearanceSelectedListPosition
        if (listPosition < 0 || listPosition >= mAdapter!!.getItemCount()) return

        if (recyclerView.isComputingLayout) {
            requestThingCardAppearancePreviewRefresh()
            return
        }
        if (recyclerView.hasPendingAdapterUpdates()
                || recyclerView.scrollState != RecyclerView.SCROLL_STATE_IDLE) {
            requestThingCardAppearancePreviewRefresh()
            return
        }
        recyclerView.itemAnimator?.endAnimations()

        finishNewItemShiningBorderAnimationIfNeeded()
        mAdapter!!.setShouldThingsAnimWhenAppearing(false)
        mAdapter!!.notifyItemChanged(listPosition)
        scheduleThingCardAppearanceRatioRangeRefresh()
    }

    /**
     * 卡片几何（normal↔full span、图片位置、是否作为背景、切换媒体源等）变化后，
     * RecyclerView 要在后续帧重新布局 holder，比例滑条的动态范围才会随之变化。这里在
     * 预览重新布局沉淀之后补刷一次范围，避免用户必须先拖一下滑条才更新。
     */
    private fun scheduleThingCardAppearanceRatioRangeRefresh() {
        val recyclerView = mRecyclerView ?: return
        recyclerView.postOnAnimation {
            if (!isThingCardAppearancePanelShowing()) return@postOnAnimation
            if (recyclerView.isComputingLayout
                    || recyclerView.hasPendingAdapterUpdates()
                    || recyclerView.scrollState != RecyclerView.SCROLL_STATE_IDLE) {
                scheduleThingCardAppearanceRatioRangeRefresh()
                return@postOnAnimation
            }
            if (mLlThingCardAppearanceThumbnailRatio?.visibility == View.VISIBLE) {
                mThingCardAppearanceRatioSlider?.refreshRange()
                updateThingCardAppearanceRatioOverriddenState()
            }
        }
    }

    private fun confirmThingCardAppearancePanel() {
        if (isFolderCardAppearancePanelActive()) {
            confirmFolderCardAppearancePanel()
            return
        }
        val thing = mThingCardAppearancePanelThing ?: return
        val draft = mThingCardAppearanceDraft ?: return

        val confirmedDraft = materializeThingCardPresentationsForConfirm(thing, draft)
        thing.thingCardAppearance = confirmedDraft
        hideThingCardAppearancePanel()
        clearThingCardAppearanceDraft()
        mThingManager!!.updateThingCardAppearance(thing)
        AppWidgetHelper.updateSingleThingAppWidgets(this, thing.id)
        AppWidgetHelper.updateAllThingsListAppWidgets(this)
        SystemNotificationUtil.tryToCreateThingOngoingNotification(mApp)
        if (mModeManager!!.getCurrentMode() == ModeManager.SELECTING) {
            mModeManager!!.backNormalMode(0)
        }
    }

    private fun confirmFolderCardAppearancePanel() {
        val folder = mFolderCardAppearancePanelFolder ?: return
        val draft = mFolderCardAppearanceDraftPresentation ?: return
        val title = mEtFolderCardAppearanceName!!.text.toString().trim()
        if (title.isEmpty()) {
            mNormalSnackbar!!.setMessage(R.string.sb_cannot_be_blank)
            mNormalSnackbar!!.show()
            return
        }
        // 不再因私密把外观抹成 default（显示层已由 effectiveCardPresentation 遮蔽）：存真实草稿，
        // 取消私密后即可完整恢复。先清除编辑预览的 reveal，使后续重绑按遮蔽后的外观渲染。
        mAdapter!!.setAppearanceRevealFolderId(null)
        val confirmedDraft = draft
        folder.title = title
        folder.cardPresentation = confirmedDraft
        hideThingCardAppearancePanel()
        clearThingCardAppearanceDraft()
        if (mThingManager!!.updateFolderAppearance(folder, title, confirmedDraft)) {
            refreshActivitySurfaceAndHeader()
            updateDrawerFolderItems()
            AppWidgetHelper.updateAllThingsListAppWidgets(this)
        }
        if (mModeManager!!.getCurrentMode() == ModeManager.SELECTING) {
            mModeManager!!.backNormalMode(0)
        }
    }

    private fun requestActivityHeaderStateRefresh() {
        val recyclerView = mRecyclerView ?: return
        recyclerView.post {
            mActivityHeader?.updateAll(findFirstVisibleThingListPosition(), false)
        }
    }

    private fun requestActivityHeaderStateRefreshAfterThingListLayout() {
        requestActivityHeaderStateRefreshBeforeDraw(mThingManager?.getProjection()?.key())
    }

    private fun findFirstVisibleThingListPosition(): Int {
        val layoutManager = mStaggeredGridLayoutManager ?: return 0
        val positions = IntArray(mSpan.coerceAtLeast(1))
        layoutManager.findFirstVisibleItemPositions(positions)
        var firstVisible = Int.MAX_VALUE
        for (position in positions) {
            if (position >= 0 && position < firstVisible) {
                firstVisible = position
            }
        }
        return if (firstVisible == Int.MAX_VALUE) 0 else firstVisible
    }

    private fun requestActivityHeaderSpacerHeightUpdate(heightPx: Int) {
        mPendingActivityHeaderSpacerHeightPx = heightPx
        if (mActivityHeaderSpacerApplyPosted) return
        mActivityHeaderSpacerApplyPosted = true
        mRecyclerView?.post {
            applyPendingActivityHeaderSpacerHeight()
        }
    }

    private fun applyPendingActivityHeaderSpacerHeight() {
        val recyclerView = mRecyclerView
        if (recyclerView == null) {
            mActivityHeaderSpacerApplyPosted = false
            return
        }
        if (recyclerView.isComputingLayout ||
            recyclerView.scrollState != RecyclerView.SCROLL_STATE_IDLE
        ) {
            recyclerView.postOnAnimation {
                applyPendingActivityHeaderSpacerHeight()
            }
            return
        }
        val heightPx = mPendingActivityHeaderSpacerHeightPx
        mPendingActivityHeaderSpacerHeightPx = null
        mActivityHeaderSpacerApplyPosted = false
        if (heightPx != null) {
            mAdapter?.setActivityHeaderSpacerHeightPx(heightPx)
        }
    }

    private fun materializeThingCardPresentationsForConfirm(
            thing: Thing,
            draft: ThingCardAppearance
    ): ThingCardAppearance {
        val activeMaterialized = materializeActiveThingCardPresentation(thing, draft)
        return materializeLegacySidePanelPresentationIfNeeded(thing, activeMaterialized)
    }

    private fun materializeActiveThingCardPresentation(
            thing: Thing,
            draft: ThingCardAppearance
    ): ThingCardAppearance {
        return seedThingCardPresentationForDraftTransition(thing, null, draft)
    }

    private fun materializeLegacySidePanelPresentationIfNeeded(
            thing: Thing,
            draft: ThingCardAppearance
    ): ThingCardAppearance {
        if (draft.sideMediaWidthPercent == ThingCardAppearance.DEFAULT_SIDE_MEDIA_WIDTH_PERCENT) {
            return draft
        }
        val source = ThingCardMediaHelper.resolveEffectiveMediaSource(
                thing.attachment,
                draft.mediaSourceKey
        ) ?: return draft
        val current = draft.sources[source.typePathName]
                ?: ThingCardAppearance.SourceAppearance(
                        fileSize = source.fileSize,
                        lastModified = source.lastModified
                )
        if (current.presentation(ThingCardAppearance.PRESENTATION_SIDE_PANEL) != null) {
            return draft
        }

        val legacyRatio = getLegacySidePanelTargetAspectRatio(draft) ?: return draft
        val sidePresentation = ThingCardAppearance.MediaPresentationAppearance(
                targetAspectRatio = clampThingCardTargetAspectRatio(
                        draft,
                        source,
                        ThingCardAppearance.PRESENTATION_SIDE_PANEL,
                        legacyRatio
                ),
                crop = getThingCardPresentationCrop(
                        current,
                        ThingCardAppearance.PRESENTATION_SIDE_PANEL
                )
        )
        val newSources = LinkedHashMap(draft.sources)
        newSources[source.typePathName] = current.withPresentation(
                ThingCardAppearance.PRESENTATION_SIDE_PANEL,
                sidePresentation
        )
        return draft.copy(sources = newSources)
    }

    private fun getCurrentMediaBackgroundDisplayAspectRatio(): Double? {
        val recyclerView = mRecyclerView ?: return null
        val listPosition = mThingCardAppearanceSelectedListPosition
        if (listPosition < 0) return null
        val holder = recyclerView.findViewHolderForAdapterPosition(listPosition)
                as? BaseThingsAdapter.BaseThingViewHolder
                ?: return null
        val background = holder.ivMediaBackground ?: return null
        if (background.visibility != View.VISIBLE) return null
        val width = background.width.takeIf { it > 0 } ?: holder.cv?.width ?: 0
        val height = background.height
        if (width <= 0 || height <= 0) return null
        val ratio = width.toDouble() / height.toDouble()
        if (ratio.isNaN() || ratio.isInfinite() || ratio <= 0.0) return null
        return max(0.05, min(10.0, ratio))
    }

    private fun cancelThingCardAppearancePanel(shouldBackNormalMode: Boolean) {
        if (isFolderCardAppearancePanelActive()) {
            cancelFolderCardAppearancePanel(shouldBackNormalMode)
            return
        }
        val thing = mThingCardAppearancePanelThing
        val original = mThingCardAppearanceOriginal
        val originalBackground = mThingCardAppearanceOriginalBackground
        if (thing != null && original != null) {
            thing.thingCardAppearance = original
            if (originalBackground != null) {
                thing.setBackground(originalBackground)
            }
            if (mThingCardAppearanceSelectedListPosition >= 0) {
                finishNewItemShiningBorderAnimationIfNeeded()
                mAdapter!!.notifyItemChanged(mThingCardAppearanceSelectedListPosition)
            }
        }
        hideThingCardAppearancePanel()
        clearThingCardAppearanceDraft()
        refreshActivitySurfaceAndHeader()

        if (shouldBackNormalMode && mModeManager!!.getCurrentMode() == ModeManager.SELECTING) {
            mModeManager!!.backNormalMode(0)
        }
    }

    private fun cancelFolderCardAppearancePanel(shouldBackNormalMode: Boolean) {
        // 先清 reveal，使下面恢复原值后的 notifyItemChanged 按遮蔽后的外观渲染，避免私密预览残留。
        mAdapter!!.setAppearanceRevealFolderId(null)
        val folder = mFolderCardAppearancePanelFolder
        val originalTitle = mFolderCardAppearanceOriginalTitle
        val originalPresentation = mFolderCardAppearanceOriginalPresentation
        val originalBackground = mFolderCardAppearanceOriginalBackground
        if (folder != null && originalTitle != null && originalPresentation != null) {
            folder.title = originalTitle
            folder.cardPresentation = originalPresentation
            if (originalBackground != null) {
                folder.setBackground(originalBackground)
            }
            if (mThingCardAppearanceSelectedListPosition >= 0) {
                finishNewItemShiningBorderAnimationIfNeeded()
                mAdapter!!.notifyItemChanged(mThingCardAppearanceSelectedListPosition)
            }
        }
        hideThingCardAppearancePanel()
        clearThingCardAppearanceDraft()

        if (shouldBackNormalMode && mModeManager!!.getCurrentMode() == ModeManager.SELECTING) {
            mModeManager!!.backNormalMode(0)
        }
    }

    private fun hideThingCardAppearanceKeyboard() {
        KeyboardUtil.hideKeyboard(
                window,
                currentFocus ?: mEtFolderCardAppearanceName ?: mThingCardAppearancePanel
        )
    }

    private fun beginAppearancePanelTransition(): Boolean {
        if (mAppearancePanelInteraction != null) return false
        mAppearancePanelInteraction = UiInteractions.open(this, "appearance-panel") ?: return false
        return true
    }

    private fun finishAppearancePanelTransition() {
        mAppearancePanelInteraction?.release()
        mAppearancePanelInteraction = null
    }

    private fun showThingCardAppearancePanelAnimated(panel: View) {
        val token = ++mThingCardAppearancePanelVisibilityToken
        val interaction = mAppearancePanelInteraction
        val wasVisible = panel.visibility == View.VISIBLE
        panel.animate().cancel()
        updateThingCardAppearancePanelWidth()
        updateThingCardAppearancePanelMaxHeight()
        if (!wasVisible) {
            panel.visibility = View.VISIBLE
            // 本体和阴影按同一帧交接；窗口提交回调不能保证真实面板已经呈现。
            var startResolved = false
            var settled = false
            val started = mAppearancePanelAnimator.appear(panel, shadowElevationPx = panel.elevation) {
                settled = true
                if (startResolved) {
                    interaction?.release()
                    if (mAppearancePanelInteraction === interaction) mAppearancePanelInteraction = null
                }
            }
            if (started) {
                startResolved = true
                if (settled && mAppearancePanelInteraction === interaction) finishAppearancePanelTransition()
                return
            }
        }
        if (!wasVisible) {
            panel.translationY = getThingCardAppearancePanelHiddenTranslationY(panel)
            panel.visibility = View.VISIBLE
        }

        if (!panel.isLaidOut || panel.height <= 0) {
            panel.post {
                startThingCardAppearancePanelInAnimation(panel, token, !wasVisible)
            }
        } else {
            startThingCardAppearancePanelInAnimation(panel, token, !wasVisible)
        }
    }

    private fun startThingCardAppearancePanelInAnimation(
        panel: View,
        token: Int,
        fromHidden: Boolean
    ) {
        if (token != mThingCardAppearancePanelVisibilityToken) return
        if (panel.visibility != View.VISIBLE) {
            panel.visibility = View.VISIBLE
        }
        if (fromHidden) {
            panel.translationY = getThingCardAppearancePanelHiddenTranslationY(panel)
        } else if (abs(panel.translationY) <= 0.5f) {
            panel.translationY = 0f
            finishAppearancePanelTransition()
            return
        }
        panel.animate()
                .translationY(0f)
                .setDuration(THING_CARD_APPEARANCE_PANEL_ANIM_DURATION_MS)
                .setInterpolator(AccelerateDecelerateInterpolator())
                .withEndAction {
                    if (token == mThingCardAppearancePanelVisibilityToken) {
                        panel.translationY = 0f
                        finishAppearancePanelTransition()
                    }
                }
                .start()
    }

    private fun hideThingCardAppearancePanelAnimated(
        panel: View,
        onHidden: () -> Unit
    ) {
        val token = ++mThingCardAppearancePanelVisibilityToken
        panel.animate().cancel()
        if (panel.visibility != View.VISIBLE) {
            panel.translationY = 0f
            onHidden()
            return
        }
        if (!panel.isLaidOut || panel.height <= 0) {
            panel.post {
                startThingCardAppearancePanelOutAnimation(panel, token, onHidden)
            }
        } else {
            startThingCardAppearancePanelOutAnimation(panel, token, onHidden)
        }
    }

    private fun startThingCardAppearancePanelOutAnimation(
        panel: View,
        token: Int,
        onHidden: () -> Unit
    ) {
        if (token != mThingCardAppearancePanelVisibilityToken) return
        if (mAppearancePanelAnimator.dismiss(panel, shadowElevationPx = panel.elevation) {
                completeThingCardAppearancePanelHidden(panel, token, onHidden)
            }) return
        val hiddenTranslationY = getThingCardAppearancePanelHiddenTranslationY(panel)
        if (hiddenTranslationY <= 0f) {
            completeThingCardAppearancePanelHidden(panel, token, onHidden)
            return
        }
        panel.animate()
                .translationY(hiddenTranslationY)
                .setDuration(THING_CARD_APPEARANCE_PANEL_ANIM_DURATION_MS)
                .setInterpolator(AccelerateDecelerateInterpolator())
                .withEndAction {
                    completeThingCardAppearancePanelHidden(panel, token, onHidden)
                }
                .start()
    }

    private fun completeThingCardAppearancePanelHidden(
        panel: View,
        token: Int,
        onHidden: () -> Unit
    ) {
        if (token != mThingCardAppearancePanelVisibilityToken) return
        panel.visibility = View.GONE
        panel.translationY = 0f
        onHidden()
    }

    private fun getThingCardAppearancePanelHiddenTranslationY(panel: View): Float {
        val lp = panel.layoutParams as? ViewGroup.MarginLayoutParams
        val measuredHeight = max(panel.height, panel.measuredHeight)
        val parentHeight = (panel.parent as? View)?.height ?: 0
        val hiddenHeight = if (measuredHeight > 0) {
            measuredHeight + (lp?.bottomMargin ?: 0)
        } else if (parentHeight > 0) {
            parentHeight
        } else {
            DisplayUtil.getScreenSize(this).y
        }
        return max(1, hiddenHeight).toFloat()
    }

    private fun hideThingCardAppearancePanel() {
        // 页内面板可与列表共同操作，只在出现过渡期间独占输入。
        finishAppearancePanelTransition()
        mThingCardAppearancePanelSpaceUpdateToken++
        mThingCardAppearanceVisibilityScrollToken++
        mThingCardAppearanceVisibilityCheckToken++
        mThingCardAppearanceVisibilityScrolling = false
        mThingCardAppearancePaddingAnimator?.cancel()
        mThingCardAppearancePaddingAnimator = null
        mThingCardAppearanceSourcePicker?.dismiss()
        mThingCardAppearanceSourcePicker = null
        val wasShowing = isThingCardAppearancePanelShowing()
        if (wasShowing) {
            hideThingCardAppearanceKeyboard()
            hideThingCardAppearancePanelAnimated(mThingCardAppearancePanel!!) {
                mRecyclerView!!.setPadding(
                        mRecyclerView!!.paddingLeft,
                        mRecyclerView!!.paddingTop,
                        mRecyclerView!!.paddingRight,
                        mThingCardAppearancePanelOriginalPaddingBottom
                )
                mAdapter!!.setThingCardSurfaceAvailableHeight(0)
                requestActivityHeaderStateRefresh()
            }
        } else {
            mAdapter!!.setThingCardSurfaceAvailableHeight(0)
            mThingCardAppearancePanel?.translationY = 0f
        }
    }

    private fun clearThingCardAppearanceDraft() {
        mAdapter?.setAppearanceRevealFolderId(null)
        mThingCardAppearancePanelThing = null
        mThingCardAppearanceOriginal = null
        mThingCardAppearanceDraft = null
        mThingCardAppearanceOriginalBackground = null
        clearFolderCardAppearanceDraft()
        mThingCardAppearanceSelectedListPosition = -1
        mThingCardAppearanceMediaSources = emptyList()
        mThingCardAppearanceSourcePicker?.dismiss()
        mThingCardAppearanceSourcePicker = null
        mThingCardAppearancePreviewRefreshPosted = false
    }

    private fun clearFolderCardAppearanceDraft() {
        mFolderCardAppearancePanelFolder = null
        mFolderCardAppearanceOriginalTitle = null
        mFolderCardAppearanceOriginalPresentation = null
        mFolderCardAppearanceOriginalBackground = null
        mFolderCardAppearanceDraftPresentation = null
        mBindingFolderCardAppearancePanel = false
    }

    private fun updateRecyclerViewBottomPaddingForThingCardAppearancePanel() {
        if (!isThingCardAppearancePanelShowing()) {
            return
        }

        val recyclerView = mRecyclerView ?: return
        if (recyclerView.isComputingLayout) {
            requestThingCardAppearancePanelSpaceUpdate()
            return
        }

        updateThingCardAppearancePanelWidth()
        updateThingCardAppearancePanelMaxHeight()
        val panelHeight = mThingCardAppearancePanel!!.height
        if (panelHeight <= 0) {
            return
        }

        val extra = panelHeight + getThingCardListItemSpacingPx()
        val basePaddingBottom = mThingCardAppearancePanelOriginalPaddingBottom + extra
        val desiredPaddingBottom = getThingCardAppearancePanelListPaddingBottom(
                recyclerView,
                basePaddingBottom
        )
        if (recyclerView.paddingBottom != desiredPaddingBottom) {
            animateRecyclerViewBottomPaddingForThingCardAppearancePanel(
                    recyclerView,
                    desiredPaddingBottom
            )
        } else {
            scheduleThingCardAppearanceSelectedCardVisibleCheck()
        }
    }

    private fun getThingCardAppearancePanelListPaddingBottom(
        recyclerView: RecyclerView,
        basePaddingBottom: Int
    ): Int {
        val holder = recyclerView.findViewHolderForAdapterPosition(
                mThingCardAppearanceSelectedListPosition
        ) ?: return basePaddingBottom
        val targetTop = getThingCardAppearanceSelectedCardTargetTop(recyclerView)
        val scrollDelta = holder.itemView.top - targetTop
        if (scrollDelta <= 1) return basePaddingBottom

        val contentBottom = getThingCardListLaidOutContentBottom(recyclerView)
        if (contentBottom <= 0) return basePaddingBottom
        val requiredPaddingBottom = recyclerView.height + scrollDelta - contentBottom
        return max(basePaddingBottom, requiredPaddingBottom)
    }

    private fun getThingCardListLaidOutContentBottom(recyclerView: RecyclerView): Int {
        var bottom = 0
        for (i in 0 until recyclerView.childCount) {
            bottom = max(bottom, recyclerView.getChildAt(i).bottom)
        }
        return bottom
    }

    private fun requestThingCardAppearancePanelSpaceUpdate() {
        val panel = mThingCardAppearancePanel ?: return
        updateThingCardAppearancePanelMaxHeight()
        val token = ++mThingCardAppearancePanelSpaceUpdateToken
        panel.post {
            updateThingCardAppearancePanelMaxHeight()
            updateThingCardAppearancePanelSpaceIfCurrent(token)
            panel.postOnAnimation {
                updateThingCardAppearancePanelMaxHeight()
                updateThingCardAppearancePanelSpaceIfCurrent(token)
            }
            panel.postDelayed({
                updateThingCardAppearancePanelMaxHeight()
                updateThingCardAppearancePanelSpaceIfCurrent(token)
            }, THING_CARD_APPEARANCE_PANEL_SPACE_SETTLE_DELAY_MS)
            panel.postDelayed({
                updateThingCardAppearancePanelMaxHeight()
                updateThingCardAppearancePanelSpaceIfCurrent(token)
            }, THING_CARD_APPEARANCE_PANEL_SPACE_FINAL_DELAY_MS)
        }
    }

    private fun updateThingCardAppearancePanelSpaceIfCurrent(token: Int) {
        if (token != mThingCardAppearancePanelSpaceUpdateToken) return
        updateRecyclerViewBottomPaddingForThingCardAppearancePanel()
    }

    private fun animateRecyclerViewBottomPaddingForThingCardAppearancePanel(
        recyclerView: RecyclerView,
        desiredPaddingBottom: Int
    ) {
        mThingCardAppearancePaddingAnimator?.cancel()
        val startPaddingBottom = recyclerView.paddingBottom
        if (!recyclerView.isLaidOut || !isThingCardAppearancePanelShowing()) {
            setRecyclerViewBottomPadding(recyclerView, desiredPaddingBottom)
            scheduleThingCardAppearanceSelectedCardVisibleCheck()
            requestActivityHeaderStateRefreshAfterThingListLayout()
            return
        }

        val animator = ValueAnimator.ofInt(startPaddingBottom, desiredPaddingBottom)
        mThingCardAppearancePaddingAnimator = animator
        animator.duration = THING_CARD_APPEARANCE_PADDING_ANIM_DURATION_MS
        animator.interpolator = AccelerateDecelerateInterpolator()
        animator.addUpdateListener {
            setRecyclerViewBottomPadding(recyclerView, it.animatedValue as Int)
            requestActivityHeaderStateRefreshAfterThingListLayout()
        }
        animator.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationCancel(animation: Animator) {
                if (mThingCardAppearancePaddingAnimator === animation) {
                    mThingCardAppearancePaddingAnimator = null
                }
            }

            override fun onAnimationEnd(animation: Animator) {
                if (mThingCardAppearancePaddingAnimator === animation) {
                    mThingCardAppearancePaddingAnimator = null
                    setRecyclerViewBottomPadding(recyclerView, desiredPaddingBottom)
                    scheduleThingCardAppearanceSelectedCardVisibleCheck()
                    requestActivityHeaderStateRefreshAfterThingListLayout()
                }
            }
        })
        animator.start()
    }

    private fun setRecyclerViewBottomPadding(
        recyclerView: RecyclerView,
        paddingBottom: Int
    ) {
        recyclerView.setPadding(
                recyclerView.paddingLeft,
                recyclerView.paddingTop,
                recyclerView.paddingRight,
                paddingBottom
        )
    }

    private fun scheduleThingCardAppearanceSelectedCardVisibleCheck(
        delayMs: Long = THING_CARD_APPEARANCE_VISIBILITY_CHECK_DELAY_MS
    ) {
        val recyclerView = mRecyclerView ?: return
        val token = ++mThingCardAppearanceVisibilityCheckToken
        recyclerView.postDelayed({
            if (token != mThingCardAppearanceVisibilityCheckToken ||
                    !isThingCardAppearancePanelShowing()) {
                return@postDelayed
            }
            recyclerView.postOnAnimation {
                if (token != mThingCardAppearanceVisibilityCheckToken ||
                        !isThingCardAppearancePanelShowing()) {
                    return@postOnAnimation
                }
                if (recyclerView.isComputingLayout) {
                    scheduleThingCardAppearanceSelectedCardVisibleCheck(
                            THING_CARD_APPEARANCE_VISIBILITY_CHECK_DELAY_MS
                    )
                    return@postOnAnimation
                }
                ensureThingCardAppearanceSelectedCardVisible()
            }
            ViewCompat.postInvalidateOnAnimation(recyclerView)
        }, delayMs)
    }

    private fun ensureThingCardAppearanceSelectedCardVisible() {
        val recyclerView = mRecyclerView ?: return
        val selectedListPosition = mThingCardAppearanceSelectedListPosition
        if (selectedListPosition <= 0) return
        if (selectedListPosition >= (mAdapter?.getItemCount() ?: 0)) return

        val holder = recyclerView.findViewHolderForAdapterPosition(selectedListPosition)
        if (holder == null) {
            smoothScrollThingCardAppearanceSelectionNearTop(selectedListPosition)
            return
        }

        val view = holder.itemView
        val visibleTop = getThingCardAppearanceSelectedCardTargetTop(recyclerView)
        val visibleBottom = recyclerView.height - recyclerView.paddingBottom
        val availableHeight = visibleBottom - visibleTop
        if (availableHeight <= 0 || view.height <= 0) return

        val scrollDelta = view.top - visibleTop
        if (abs(scrollDelta) <= 1) return
        if ((scrollDelta > 0 && !recyclerView.canScrollVertically(1)) ||
                (scrollDelta < 0 && !recyclerView.canScrollVertically(-1))) {
            return
        }

        if (recyclerView.scrollState != RecyclerView.SCROLL_STATE_IDLE) {
            scheduleThingCardAppearanceSelectedCardVisibleCheck(
                    THING_CARD_APPEARANCE_SCROLL_RECHECK_DELAY_MS
            )
            return
        }
        beginThingCardAppearanceVisibilityScroll()
        recyclerView.smoothScrollBy(0, scrollDelta)
    }

    private fun getThingCardAppearanceSelectedCardTargetTop(recyclerView: RecyclerView): Int {
        return recyclerView.paddingTop + getThingCardListItemSpacingPx()
    }

    private fun smoothScrollThingCardAppearanceSelectionNearTop(position: Int) {
        val layoutManager = mStaggeredGridLayoutManager ?: return
        if (mRecyclerView?.scrollState != RecyclerView.SCROLL_STATE_IDLE) {
            scheduleThingCardAppearanceSelectedCardVisibleCheck(
                    THING_CARD_APPEARANCE_SCROLL_RECHECK_DELAY_MS
            )
            return
        }
        val scroller = object : LinearSmoothScroller(this@ThingsActivity) {
            override fun getVerticalSnapPreference(): Int =
                    LinearSmoothScroller.SNAP_TO_START

            override fun calculateDyToMakeVisible(
                view: View,
                snapPreference: Int
            ): Int {
                val recyclerView = mRecyclerView ?: return 0
                val targetTop = getThingCardAppearanceSelectedCardTargetTop(recyclerView)
                return targetTop - view.top
            }
        }
        scroller.targetPosition = position
        beginThingCardAppearanceVisibilityScroll()
        layoutManager.startSmoothScroll(scroller)
    }

    private fun beginThingCardAppearanceVisibilityScroll() {
        mThingCardAppearanceVisibilityScrolling = true
        val token = ++mThingCardAppearanceVisibilityScrollToken
        requestActivityHeaderStateRefreshAfterThingListLayout()
        mRecyclerView?.postDelayed({
            if (token == mThingCardAppearanceVisibilityScrollToken &&
                mThingCardAppearanceVisibilityScrolling &&
                mRecyclerView?.scrollState == RecyclerView.SCROLL_STATE_IDLE
            ) {
                finishThingCardAppearanceVisibilityScroll()
            }
        }, THING_CARD_APPEARANCE_SCROLL_TIMEOUT_MS)
    }

    private fun finishThingCardAppearanceVisibilityScroll() {
        if (!mThingCardAppearanceVisibilityScrolling) return
        mThingCardAppearanceVisibilityScrolling = false
        scheduleThingCardAppearanceSelectedCardVisibleCheck(0L)
        requestActivityHeaderStateRefreshAfterThingListLayout()
    }

    private fun getThingCardListItemSpacingPx(): Int {
        return resources.getDimensionPixelSize(R.dimen.thing_card_outer_spacing) * 2
    }

    private fun getFolderDropTargetInsetPx(): Float {
        return resources.getDimension(R.dimen.folder_drop_target_inset)
    }

    private fun isThingCardAppearancePanelShowing(): Boolean {
        return mThingCardAppearancePanel != null &&
                mThingCardAppearancePanel!!.visibility == View.VISIBLE
    }

    private fun getSingleSelectedThingForAppearance(): Thing? {
        if (mThingManager!!.getSelectedCount() != 1) {
            return null
        }

        val selectedThings = mThingManager!!.getSelectedThings() ?: return null
        if (selectedThings.isEmpty()) {
            return null
        }
        return selectedThings[0]
    }

    private fun setFabEvents() {
        mFab!!.attachToRecyclerView(mRecyclerView!!)
        mFab!!.bindSnackbars(mNormalSnackbar, mSpeechUndoSnackbar)
        homeSpeech = com.ywwynm.everythingdone.speech.HomeSpeechInput(this, mFab!!,
            canStart = { !mIsRevealAnimPlaying && !mCreationLaunchPending && returnPresentation == null &&
                mListRemovalAnimator?.isRunning != true },
            folder = { mThingManager!!.getProjection().currentFolderId },
            changed = ::refreshAfterSpeechNote)
        mFab!!.setOnClickListener {
            if (mIsRevealAnimPlaying) return@setOnClickListener
            // 2a 的链路起点就是这一刻（点击在抬手时派发）；release 包里是空调用。
            ParticleLaunchTrace.clear()
            ParticleLaunchTrace.mark("fab-up")
            mIsRevealAnimPlaying = true
            mCreationLaunchPending = true
            dismissSnackbars()
            mFab!!.isClickable = false
            App.ensureNewThingBackground()
            val intent = DetailActivity.getOpenIntentForCreate(
                this, TAG, App.newThingBackground ?: ThingBackground.pure(App.newThingColor),
                mThingManager!!.getProjection().currentFolderId
            )
            // 涟漪档以新建按钮中心为揭示圆心，因此把按钮的窗口坐标一并交给转场。
            // 用标称中心：上面刚 dismissSnackbars()，此刻的 translationY 正在回落，
            // 取瞬时值会让来源坐标随 Snackbar 有无而抖（见 fabNominalCenter）。
            val fabCenter = fabNominalCenter(mFab!!)
            // 第四批 ②：指纹必须在**点击这一刻**算——创建页起来之后再算就分不清是不是同一份环境。
            val prewarmKey = currentCreationPrewarmKey()
            ThingCreationTransition.launch(this, intent,
                fabCenter.x, fabCenter.y,
                prewarmKey) { launched ->
                if (!launched) {
                    mCreationLaunchPending = false
                    mIsRevealAnimPlaying = false
                    mFab!!.isClickable = true
                }
            }
        }
    }

    private fun beginGatedNewItemReveal(position: Int, bg: ThingBackground?) {
        mNewItemRevealGating = true
        // Treat the pre-scroll window as "still scrolling" so a card that binds
        // before the scroll decision is made does not reveal early.
        mNewItemRevealScrolling = true
        mNewItemRevealPosition = position
        mNewItemRevealBg = bg
        mNewItemRevealHolder = null
    }

    private fun clearGatedNewItemReveal() {
        mNewItemRevealWatchdogGeneration++
        mNewItemRevealGating = false
        mNewItemRevealScrolling = false
        mNewItemRevealPosition = -1
        mNewItemRevealBg = null
        mNewItemRevealHolder = null
    }

    private fun refreshAfterSpeechNote() {
        mThingManager!!.setTypeFilterMask(ThingWidgetInfo.TYPE_FILTER_ALL, false)
        if (mApp!!.getStatus() != Def.ThingStatus.UNDERWAY) mApp!!.setStatus(Def.ThingStatus.UNDERWAY, true)
        mThingManager!!.loadThings()
        justNotifyAll(false)
        afterUpdateMainUiForCreateDone()
    }

    /** 语音保存提示使用首页已有的 Snackbar／FAB 管理，不另建窗口或累积超时回调。 */
    internal fun showSpeechSavedNotice(completion: com.ywwynm.everythingdone.speech.SpeechInput.Completion) {
        val thing = completion.thing ?: return
        dismissSnackbars()
        val notice = mSpeechUndoSnackbar ?: return
        notice.setMessage(completion.error ?: getString(if (completion.interrupted)
            R.string.speech_interrupted_saved else R.string.speech_saved))
        notice.setUndoText(R.string.speech_undo)
        notice.setUndoListener {
            dismissSpeechSavedNotice()
            animateHomeListRemoval {
                if (!com.ywwynm.everythingdone.speech.SpeechInput.undoCreated(thing)) {
                    Toast.makeText(this, R.string.speech_undo_changed, Toast.LENGTH_LONG).show()
                }
            }
        }
        notice.show()
        mFab?.postDelayed(mSpeechUndoTimeout, 8000L)
    }

    internal fun dismissSpeechSavedNotice() {
        mFab?.removeCallbacks(mSpeechUndoTimeout)
        mSpeechUndoSnackbar?.let { notice ->
            if (notice.isShowing()) notice.dismiss()
            notice.setUndoListener(null)
        }
    }

    internal fun prepareSpeechNoteLanding(source: androidx.cardview.widget.CardView, thing: Thing,
        onFlying: () -> Unit, onFinished: () -> Unit): com.ywwynm.everythingdone.speech.SpeechNoteLanding {
        abortGatedNewItemRevealIfNeeded()
        return com.ywwynm.everythingdone.speech.SpeechNoteLanding(this, mRecyclerView!!, mAdapter!!,
            source, thing.id, thing.getBackground()!!, ::refreshAfterSpeechNote, onFlying, onFinished)
    }

    /** 等待揭示的卡片可能已经隐藏；中止时先恢复可见，再清理门控状态。 */
    private fun abortGatedNewItemRevealIfNeeded() {
        if (!mNewItemRevealGating) return
        revealLog("abortGatedNewItemReveal holder=${mNewItemRevealHolder?.let { System.identityHashCode(it) }} rvState=${mRecyclerView?.scrollState}")
        mNewItemRevealHolder?.cv?.let { card ->
            card.animate()?.cancel()
            card.alpha = 1f
            card.visibility = View.VISIBLE
        }
        mAdapter?.clearArmedNewItemAnimation()
        clearGatedNewItemReveal()
    }

    /**
     * Bridges the adapter's armed new-item callback. When the reveal is gated on a
     * scroll-into-view we just capture the (now hidden) holder and try to reveal;
     * otherwise we keep the original immediate reveal.
     */
    private fun onNewItemHolderBound(
        holder: BaseThingsAdapter.BaseThingViewHolder?,
        bg: ThingBackground?
    ) {
        revealLog("onNewItemHolderBound gating=$mNewItemRevealGating scrolling=$mNewItemRevealScrolling rvState=${mRecyclerView?.scrollState} holder=${holder?.let { System.identityHashCode(it) }} cv=${holder?.cv?.let { System.identityHashCode(it) }} attached=${holder?.cv?.isAttachedToWindow}")
        if (mNewItemRevealGating) {
            mNewItemRevealHolder = holder
            maybeRevealGatedNewItem()
        } else {
            playNewItemAnimation(holder!!, bg!!)
        }
    }

    /**
     * After the new card is inserted, scroll it fully into view (snap its top just
     * below the toolbar) and reveal once the scroll settles. If it is already fully
     * visible, or the list cannot scroll any further (short list near the bottom),
     * reveal in place without scrolling.
     */
    private fun scrollNewItemFullyIntoViewThenReveal(position: Int) {
        val rv = mRecyclerView ?: return
        // Decide after layout so visibility/holder lookups are accurate.
        rv.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                rv.viewTreeObserver.removeOnPreDrawListener(this)
                if (!mNewItemRevealGating || mNewItemRevealPosition != position) {
                    return true
                }
                val lm = mStaggeredGridLayoutManager
                if (lm == null ||
                    isThingListPositionFullyVisible(position) ||
                    !rv.canScrollVertically(1)
                ) {
                    revealGatedNewItemInPlace()
                    return true
                }
                val scroller = object : LinearSmoothScroller(this@ThingsActivity) {
                    override fun getVerticalSnapPreference(): Int =
                        LinearSmoothScroller.SNAP_TO_START
                }
                scroller.targetPosition = position
                lm.startSmoothScroll(scroller)
                watchGatedNewItemRevealScroll(position, ++mNewItemRevealWatchdogGeneration,
                    SystemClock.uptimeMillis(), 0)
                return true
            }
        })
    }

    /**
     * 平滑滚动结束后的兜底。此前是固定 1200 ms 后直接放弃：置顶块高于约四屏时滚动本身
     * 就超过这个时长，卡片在滚动尚未停止时被直接置为可见，入场动画整个丢失（2026-09-14
     * 在 R5CW20BLNKL 上以 4.5 屏置顶块复现）。现在只要列表仍在滚动就继续等待，滚动停止
     * 后再给一小段时间让卡片绑定；只有超过硬上限或停止后仍无卡片时才放弃，保证卡片不会
     * 一直隐藏。正常情况下 onScrollStateChanged 的 IDLE 已经触发揭示，这里只是兜底。
     */
    private fun watchGatedNewItemRevealScroll(
        position: Int, generation: Int, startedAt: Long, idlePolls: Int
    ) {
        val rv = mRecyclerView ?: return
        rv.postDelayed({
            if (!mNewItemRevealGating || mNewItemRevealPosition != position ||
                generation != mNewItemRevealWatchdogGeneration
            ) {
                return@postDelayed
            }
            val elapsed = SystemClock.uptimeMillis() - startedAt
            val idle = rv.scrollState == RecyclerView.SCROLL_STATE_IDLE
            revealLog("watchdog elapsed=$elapsed idle=$idle idlePolls=$idlePolls holder=${mNewItemRevealHolder?.let { System.identityHashCode(it) }}")
            if (!idle && elapsed < NEW_ITEM_REVEAL_SCROLL_HARD_LIMIT_MS) {
                watchGatedNewItemRevealScroll(position, generation, startedAt, 0)
                return@postDelayed
            }
            mNewItemRevealScrolling = false
            maybeRevealGatedNewItem()
            if (!mNewItemRevealGating) return@postDelayed
            val nextIdlePolls = idlePolls + 1
            if (idle && elapsed < NEW_ITEM_REVEAL_SCROLL_HARD_LIMIT_MS &&
                nextIdlePolls * NEW_ITEM_REVEAL_SCROLL_POLL_MS < NEW_ITEM_REVEAL_SCROLL_TIMEOUT_MS
            ) {
                watchGatedNewItemRevealScroll(position, generation, startedAt, nextIdlePolls)
                return@postDelayed
            }
            abortGatedNewItemRevealIfNeeded()
        }, NEW_ITEM_REVEAL_SCROLL_POLL_MS)
    }

    private fun revealGatedNewItemInPlace() {
        // The armed onNewItemBound callback is the single source of the holder, so
        // we only unblock here and let maybeReveal play once that holder arrives.
        mNewItemRevealScrolling = false
        maybeRevealGatedNewItem()
    }

    private fun maybeRevealGatedNewItem() {
        if (!mNewItemRevealGating || mNewItemRevealScrolling) {
            revealLog("maybeReveal skip gating=$mNewItemRevealGating scrolling=$mNewItemRevealScrolling")
            return
        }
        val rv = mRecyclerView ?: return
        if (rv.scrollState != RecyclerView.SCROLL_STATE_IDLE) {
            revealLog("maybeReveal skip rvState=${rv.scrollState}")
            return
        }
        val holder = mNewItemRevealHolder
        if (holder == null) {
            revealLog("maybeReveal skip holder null")
            return
        }
        val bg = mNewItemRevealBg
        clearGatedNewItemReveal()
        playNewItemAnimation(
            holder,
            bg ?: (App.newThingBackground ?: ThingBackground.pure(App.newThingColor))
        )
    }

    private fun isThingListPositionFullyVisible(position: Int): Boolean {
        val rv = mRecyclerView ?: return false
        val holder = rv.findViewHolderForAdapterPosition(position) ?: return false
        val view = holder.itemView
        return view.top >= rv.paddingTop && view.bottom <= rv.height - rv.paddingBottom
    }

    /**
     * Plays a per-item entry animation on the freshly-bound card of a newly created thing.
     */
    private fun playNewItemAnimation(
        holder: BaseThingsAdapter.BaseThingViewHolder, bg: ThingBackground
    ) {
        finishNewItemShiningBorderAnimationIfNeeded()
        val style = ThingAnimationPreferences.creation(this)
        val useShining = style == ThingAnimationPreferences.BORDER
        val card = holder.cv!!
        if (style == ThingAnimationPreferences.PARTICLE) {
            val token = ++mNewItemShiningBorderToken
            mIsNewItemShiningBorderActive = true
            mIsNewItemShiningBorderAnimating = false
            mNewItemShiningBorderCard = card
            mIsRevealAnimPlaying = true
            mRecyclerView?.stopScroll()
            mRecyclerView?.requestDisallowInterceptTouchEvent(true)
            card.clearAnimation()
            // ItemAnimator 先移动旧卡片，再对新卡片执行 alpha 0→1。此时不能
            // 把 alpha 交给粒子管线，否则插入动画会在粒子尚未完成时露出整张卡。
            // INVISIBLE 保留布局位置，等腾位和插入动画全部结束再捕获、凝聚。
            card.visibility = View.INVISIBLE
            val rv = mRecyclerView!!
            val startParticles = Runnable {
                if (token != mNewItemShiningBorderToken || !mIsNewItemShiningBorderActive) {
                    return@Runnable
                }
                if (!card.isAttachedToWindow || holder.bindingAdapterPosition == RecyclerView.NO_POSITION) {
                    finishNewItemShiningBorderAnimationIfNeeded()
                    return@Runnable
                }
                card.animate().cancel()
                card.alpha = 1f
                card.visibility = View.VISIBLE
                val started = ParticleDismissController
                    .appearContent(this, window, card, appearanceDirection = 315f, roundSnapshot = false,
                        onAppearanceFinished = {
                            if (token == mNewItemShiningBorderToken) {
                                mNewItemParticleOverlay = null
                                clearNewItemShiningBorderAnimationState()
                            }
                        }) { mNewItemParticleOverlay = it }
                if (!started) clearNewItemShiningBorderAnimationState()
            }
            val itemAnimator = rv.itemAnimator
            if (itemAnimator == null) {
                rv.post(startParticles)
            } else {
                // 回调也可能同步触发；投递到下一次消息，避开 ItemAnimator 的收尾栈。
                itemAnimator.isRunning(RecyclerView.ItemAnimator.ItemAnimatorFinishedListener {
                    rv.post(startParticles)
                })
            }
            return
        }
        var shiningBorderToken = 0
        if (useShining) {
            shiningBorderToken = ++mNewItemShiningBorderToken
            mIsNewItemShiningBorderActive = true
            mIsNewItemShiningBorderAnimating = false
            mNewItemShiningBorderCard = card
            mRecyclerView?.stopScroll()
            mRecyclerView?.requestDisallowInterceptTouchEvent(true)
        }
        card.clearAnimation()
        card.visibility = View.INVISIBLE
        mIsRevealAnimPlaying = true
        revealLog("playNewItemAnimation style=$style holder=${System.identityHashCode(holder)} cv=${System.identityHashCode(card)} attached=${card.isAttachedToWindow} adapterPos=${holder.bindingAdapterPosition} rvState=${mRecyclerView?.scrollState}")
        if (!useShining) {
            // 揭示动画跑在 RenderThread 上。若卡片 View 是在脱离窗口时被绑定（RecyclerView
            // 预取或复用），之后一直 INVISIBLE、重新挂到窗口后从未参与绘制，那么 RenderNode
            // 上启动的 createCircularReveal 会在十几毫秒内直接结束，卡片整张弹出
            // （2026-09-14 在 R5CW20BLNKL 上以约 4.5 屏置顶块、长距离滚动复现）。
            // 等待期间改为 alpha 0 的 VISIBLE，让它先进入绘制树，再启动揭示。先结束
            // ItemAnimator 对它的插入淡入，避免那段动画把 alpha 抢回 1。
            mRecyclerView?.itemAnimator?.endAnimation(holder)
            card.animate().cancel()
            card.alpha = 0f
            card.visibility = View.VISIBLE
        }
        card.postDelayed({
            if (useShining && (
                    !mIsNewItemShiningBorderActive
                        || shiningBorderToken != mNewItemShiningBorderToken
                )
            ) {
                revealLog("delayed runnable: shining token stale, abort")
                return@postDelayed
            }
            if (card.windowToken == null) {
                revealLog("delayed runnable: card detached (windowToken null), no animation")
                if (useShining) {
                    finishNewItemShiningBorderAnimationIfNeeded()
                } else {
                    card.alpha = 1f
                    card.visibility = View.VISIBLE
                    mIsRevealAnimPlaying = false
                }
                return@postDelayed
            }
            card.clearAnimation()
            if (useShining) {
                card.visibility = View.INVISIBLE
                playNewItemShiningBorder(holder, bg)
            } else {
                playNewItemReveal(holder)
            }
        }, 180)
    }

    private fun playNewItemShiningBorder(
        holder: BaseThingsAdapter.BaseThingViewHolder, bg: ThingBackground
    ) {
        val card = holder.cv!!
        mNewItemShiningBorderCard = card
        mRecyclerView?.stopScroll()
        val cardLoc = IntArray(2)
        card.getLocationInWindow(cardLoc)
        val borderLoc = IntArray(2)
        mShiningBorder!!.getLocationInWindow(borderLoc)
        val left   = cardLoc[0] - borderLoc[0]
        val top    = cardLoc[1] - borderLoc[1]
        val right  = left + card.width
        val bottom = top  + card.height

        val density = DisplayUtil.getScreenDensity(this)

        val shiningCol: Int
        val ordinaryCol: Int
        if (bg.mode === ThingBackground.Mode.PURE) {
            shiningCol  = bg.color
            ordinaryCol = DisplayUtil.getLightColor(bg.color, this)
        } else {
            shiningCol  = bg.endColor
            ordinaryCol = bg.color
        }

        // ---- Card-scoped overrides ----
        mShiningBorder!!.setStrokeWidth(density * 1.5f)
        mShiningBorder!!.setCornerRadius(resources.getDimension(R.dimen.thing_card_corner_radius))
        mShiningBorder!!.setShiningColor(shiningCol)
        mShiningBorder!!.setOrdinaryColor(ordinaryCol)
        mShiningBorder!!.setRemainOrdinaryPath(false)
        mShiningBorder!!.setRepeatAnimation(false)
        mShiningBorder!!.setAnimationDuration(1600)
        mShiningBorder!!.setParticleBaseSize(density * 0.6f)
        mShiningBorder!!.setMaxParticles(80)
        mShiningBorder!!.assignPathAndFrame(left, top, right, bottom)
        mIsNewItemShiningBorderAnimating = true

        // 光带期间卡片不可见，但用 alpha 0 的 VISIBLE 而不是 INVISIBLE：末尾的 220 ms 淡入
        // 走 RenderThread，卡片若是在脱离窗口时绑定、重新挂上后从未绘制过，那段动画会立即结束
        // 而整张弹出，与涟漪档 createCircularReveal 的失效机制相同（见 playNewItemAnimation）。
        mRecyclerView?.itemAnimator?.endAnimation(holder)
        card.animate().cancel()
        card.alpha = 0f
        card.visibility = View.VISIBLE
        mShiningBorder!!.setOnProgressUpdateListener(null)
        mShiningBorder!!.setOnAnimationEndListener(null)
        val endListener = object : ShiningBorder.OnAnimationEndListener {
            override fun onAnimationEnd(border: ShiningBorder) {
                card.alpha = 0f
                card.visibility = View.VISIBLE
                card.animate().alpha(1f).setDuration(220).start()
                mShiningBorder!!.visibility = View.INVISIBLE
                mShiningBorder!!.resetTrace()
                mShiningBorder!!.setOnAnimationEndListener(null)
                restoreShiningBorderDefaults()
                clearNewItemShiningBorderAnimationState()
            }
        }
        mShiningBorder!!.visibility = View.VISIBLE
        mShiningBorder!!.startAnimation()
        mShiningBorder!!.setOnAnimationEndListener(endListener)
    }

    private fun restoreShiningBorderDefaults() {
        mShiningBorder!!.setStrokeWidth(mShiningBorderDefaultStroke)
        mShiningBorder!!.setCornerRadius(mShiningBorderDefaultCornerRadius)
        mShiningBorder!!.setAnimationDuration(mShiningBorderDefaultDuration)
        mShiningBorder!!.setParticleBaseSize(mShiningBorderDefaultParticleBaseSize)
        mShiningBorder!!.setMaxParticles(mShiningBorderDefaultMaxParticles)
        mShiningBorder!!.assignPathAndFrame()
    }

    private fun finishNewItemShiningBorderAnimationIfNeeded() {
        // Also abort any pending scroll-into-view reveal (covers the non-shining
        // reveal style, which has no shining-border state of its own).
        abortGatedNewItemRevealIfNeeded()
        if (!mIsNewItemShiningBorderActive) {
            return
        }

        mNewItemShiningBorderToken++
        val card = mNewItemShiningBorderCard
        card?.let { ParticleDismissController.cancelAppearance(it) }
        mNewItemParticleOverlay?.release()
        mNewItemParticleOverlay = null
        if (mIsNewItemShiningBorderAnimating) {
            mShiningBorder!!.setOnAnimationEndListener(null)
            mShiningBorder!!.setOnProgressUpdateListener(null)
            mShiningBorder!!.stopAnimation()
            mShiningBorder!!.visibility = View.INVISIBLE
            mShiningBorder!!.resetTrace()
            restoreShiningBorderDefaults()
        }
        card?.animate()?.cancel()
        card?.alpha = 1f
        card?.visibility = View.VISIBLE
        clearNewItemShiningBorderAnimationState()
    }

    private fun clearNewItemShiningBorderAnimationState() {
        mIsNewItemShiningBorderActive = false
        mIsNewItemShiningBorderAnimating = false
        mNewItemShiningBorderCard = null
        mRecyclerView?.requestDisallowInterceptTouchEvent(false)
        mIsRevealAnimPlaying = false
    }

    private fun playNewItemReveal(holder: BaseThingsAdapter.BaseThingViewHolder) {
        val card: View = holder.cv!!
        val w = card.width
        val h = card.height
        revealLog("playNewItemReveal holder=${System.identityHashCode(holder)} cv=${System.identityHashCode(card)} size=${w}x$h attached=${card.isAttachedToWindow} hw=${card.isHardwareAccelerated} layer=${card.layerType} vis=${card.visibility} alpha=${card.alpha} adapterPos=${holder.bindingAdapterPosition} rvState=${mRecyclerView?.scrollState}")
        if (w == 0 || h == 0) {
            card.alpha = 1f
            card.visibility = View.VISIBLE
            mIsRevealAnimPlaying = false
            return
        }
        val cx = w
        val cy = h
        val finalRadius = hypot(w.toDouble(), h.toDouble()).toFloat()
        val reveal: Animator = ViewAnimationUtils.createCircularReveal(card, cx, cy, 0f, finalRadius)
        reveal.duration = 540
        reveal.interpolator = AccelerateDecelerateInterpolator()
        reveal.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationStart(a: Animator) {
                revealLog("reveal start")
                card.alpha = 1f
                card.visibility = View.VISIBLE
            }
            override fun onAnimationCancel(a: Animator) {
                revealLog("reveal cancel")
                card.alpha = 1f
                card.visibility = View.VISIBLE
                mIsRevealAnimPlaying = false
            }
            override fun onAnimationEnd(a: Animator) {
                revealLog("reveal end")
                mIsRevealAnimPlaying = false
            }
        })
        reveal.start()
    }

    /** 仅 debug：卡片入场揭示链路的时序日志，用于真机排查。 */
    private fun revealLog(message: String, error: Throwable? = null) {
        if (!BuildConfig.DEBUG) return
        if (error != null) Log.i("NewItemReveal", "${SystemClock.uptimeMillis()} $message", error)
        else Log.i("NewItemReveal", "${SystemClock.uptimeMillis()} $message")
    }

    private fun setRecyclerViewEvents() {
        mRecyclerView!!.addOnItemTouchListener(object : RecyclerView.SimpleOnItemTouchListener() {
            override fun onInterceptTouchEvent(rv: RecyclerView, event: MotionEvent): Boolean {
                if (event.actionMasked == MotionEvent.ACTION_DOWN && !mOverlayDragActive && !mIsNewItemShiningBorderActive &&
                    ThingAnimationPreferences.swipe(this@ThingsActivity) ==
                    ThingAnimationPreferences.SWIPE_PARTICLE) {
                    val child = rv.findChildViewUnder(event.x, event.y)
                    if (child != null && mThingManager?.getThingListEntry(rv.getChildAdapterPosition(child)) is ThingListEntry.ThingEntry) {
                        mSwipeParticleAnimator.warm(child, event)
                    }
                }
                return false
            }
        })
        mRecyclerView!!.setOnTouchListener { _, event ->
            val action = event.action
            if (mIsNewItemShiningBorderActive) {
                if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
                    mRecyclerView!!.stopScroll()
                }
                return@setOnTouchListener true
            }
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_UP
                || action == MotionEvent.ACTION_MOVE
            ) {
                if (!mScrollCausedByFinger) {
                    mScrollCausedByFinger = true
                }
                if (mAdapter!!.shouldThingsAnimWhenAppearing()) {
                    mAdapter!!.setShouldThingsAnimWhenAppearing(false)
                }
            }
            false
        }
        mRecyclerView!!.addOnScrollListener(object : RecyclerView.OnScrollListener() {

            val edgeColor: Int = EdgeEffectUtil.getEdgeColorDark()

            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                if (mTapReceive?.isReceiving == true) {
                    // 碰一碰接收状态下手指碰不到列表，滚动都是程序发起的（新卡片在置顶之下，先滚过去）。
                    // 头部照常按滚动距离折叠；顶栏不跟着隐藏，「退出接收」按钮挂在它下面
                    mActivityHeader!!.updateAll(findFirstVisibleThingListPosition(), false)
                } else if (mScrollCausedByFinger) {
                    // 查看刚创建记事的邻近内容仍保留撤销机会，FAB 继续由绑定关系避开提示。
                    dismissSnackbars(includeSpeech = false)
                    mActivityHeader!!.updateAll(findFirstVisibleThingListPosition(), false)
                    // Home Chrome Retraction: only finger scrolls drive it, and only
                    // after the Activity Header is fully collapsed (see method).
                    updateHomeChromeRetraction(dy)
                } else if (mNewItemRevealScrolling) {
                    // Keep the Activity Header collapsing in step with the
                    // programmatic scroll-into-view for a freshly created Thing.
                    mActivityHeader!!.updateAll(findFirstVisibleThingListPosition(), false)
                } else if (mThingCardAppearanceVisibilityScrolling) {
                    mActivityHeader!!.updateAll(findFirstVisibleThingListPosition(), false)
                }
            }

            override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                super.onScrollStateChanged(recyclerView, newState)
                EdgeEffectUtil.forRecyclerView(recyclerView, edgeColor)
                if (mNewItemRevealGating || mIsRevealAnimPlaying) revealLog("scrollState=$newState gating=$mNewItemRevealGating scrolling=$mNewItemRevealScrolling")
                if (newState == RecyclerView.SCROLL_STATE_IDLE) {
                    // Home Chrome Retraction: snap to fully shown / fully hidden on release.
                    snapHomeChromeRetraction()
                    // 原地揭示时若列表恰好还在惯性滚动，maybeReveal 会因非 IDLE 跳过；
                    // 因此只要仍在门控中，任何一次停止滚动都要重试，不只限于本轮平滑滚动。
                    if (mNewItemRevealGating) {
                        mNewItemRevealScrolling = false
                        maybeRevealGatedNewItem()
                    }
                    if (mThingCardAppearanceVisibilityScrolling) {
                        finishThingCardAppearanceVisibilityScroll()
                    }
                }
            }
        })

        mOverlayDragController = ThingListOverlayDragController(this)
        mThingsTouchCallback = ThingsTouchCallback()
        mThingsTouchHelper = ItemTouchHelper(mThingsTouchCallback!!)
        mThingsTouchHelper!!.attachToRecyclerView(mRecyclerView)
    }

    /**
     * Immersive Thing List 只在正常 / moving 模式、非搜索、且卡片外观编辑面板未打开时生效。
     * 外观面板是聚焦编辑浮层（会把目标卡片滚入视野、占据底部），其间挂起 Home Chrome Retraction。
     * 碰一碰接收状态同样挂起：「退出接收」按钮挂在顶栏下方。
     */
    private fun immersiveEligible(): Boolean {
        if (App.isSearching) return false
        if (isThingCardAppearancePanelShowing()) return false
        if (mTapReceive?.isReceiving == true) return false
        val mode = mModeManager?.getCurrentMode() ?: return false
        return mode == ModeManager.NORMAL || mode == ModeManager.MOVING
    }

    /**
     * Home Chrome Retraction 驱动，每个手指滚动帧调用。仅当 Activity Header 完全折叠、
     * 且处于可沉浸模式时，顶部 chrome 才随滚动方向连续隐现（dy>0 下滑隐藏、dy<0 上滑显示，
     * 与滚动量 1:1 联动 / enterAlways）。其余情况强制复位为显示。
     */
    private fun updateHomeChromeRetraction(dy: Int) {
        val header = mActivityHeader ?: return
        if (!immersiveEligible() || !header.isFullyCollapsed()) {
            if (header.getRetractionOffset() != 0f) {
                header.setRetractionOffset(0f, false)
            }
            return
        }
        val current = header.getRetractionOffset()
        val next = (current + dy).coerceIn(0f, header.getMaxRetractionPx())
        if (next != current) {
            header.setRetractionOffset(next, false)
        }
    }

    /** 松手（滚动进入 IDLE）时把 Home Chrome Retraction 吸附到更近的端态（全显示 / 全隐藏）。 */
    private fun snapHomeChromeRetraction() {
        val header = mActivityHeader ?: return
        if (!immersiveEligible() || !header.isFullyCollapsed()) return
        val max = header.getMaxRetractionPx()
        if (max <= 0f) return
        val target = if (header.getRetractionOffset() > max / 2f) max else 0f
        header.setRetractionOffset(target, true)
    }

    private fun setSearchEvents() {
        mEtSearch!!.onFocusChangeListener = View.OnFocusChangeListener { _, _ ->
            dismissSnackbars()
        }

        mEtSearch!!.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable) {
                beginSearchThings()
            }
        })

        mEtSearch!!.setOnEditorActionListener(TextView.OnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                KeyboardUtil.hideKeyboard(mEtSearch)
                beginSearchThings()
                return@OnEditorActionListener true
            }
            false
        })

        KeyboardUtil.addKeyboardCallback(window, object : KeyboardUtil.KeyboardCallback {
            override fun onKeyboardShow(keyboardHeight: Int) {
                updateSearchNoResult(keyboardHeight)
            }

            override fun onKeyboardHide() {
                updateSearchNoResult(0)
            }
        })

        mColorPicker!!.setPickedListener {
            mRecyclerView!!.overScrollMode = View.OVER_SCROLL_ALWAYS
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
            KeyboardUtil.hideKeyboard(mEtSearch)
            searchThings()
        }
    }

    private fun beginSearchThings() {
        if (mColorPicker!!.getPickedIndex() < 0) {
            mColorPicker!!.pickForUI(0)
        }
        mRecyclerView!!.overScrollMode = View.OVER_SCROLL_ALWAYS
        searchThings()
    }

    private fun updateSearchNoResult(keyboardHeight: Int) {
        mRevealLayout!!.setPadding(0, 0, 0, keyboardHeight)
        mTvNoResult!!.setTextColor(ContextCompat.getColor(this, R.color.app_chrome_on_surface_hint))
        if (keyboardHeight != 0) {
            mTvNoResult!!.text = getString(R.string.no_result) + "..."
            setSearchNoResultImage(false)
        } else {
            mTvNoResult!!.setText(R.string.no_result)
            setSearchNoResultImage(true)
        }
    }

    private fun setSearchNoResultImage(show: Boolean) {
        if (!show) {
            mTvNoResult!!.setCompoundDrawablesRelativeWithIntrinsicBounds(
                null, null, null, null
            )
            return
        }
        val raw: Drawable? = ContextCompat.getDrawable(this, R.drawable.img_no_result)
        val image: Drawable? = if (AppearanceUtil.isDarkMode(this)) {
            DisplayUtil.opaqueTintDrawable(
                this,
                raw,
                ContextCompat.getColor(this, R.color.app_chrome_on_surface_hint)
            )
        } else {
            raw
        }
        mTvNoResult!!.setCompoundDrawablesRelativeWithIntrinsicBounds(
            null, image, null, null
        )
    }

    private fun hideSearchNoResult() {
        mTvNoResult!!.animate().cancel()
        mTvNoResult!!.alpha = 0f
        mTvNoResult!!.visibility = View.INVISIBLE
        mRevealLayout!!.visibility = View.INVISIBLE
        mRevealLayout!!.setPadding(0, 0, 0, 0)
        updateHomeEmptyState()
    }

    private fun updateHomeEmptyState() {
        val text = getHomeEmptyStateText()
        if (text == null) {
            mHomeEmptyState?.visibility = View.GONE
            return
        }
        mTvHomeEmptyState?.text = text
        mTvHomeEmptyState?.setTextColor(
            ContextCompat.getColor(this, R.color.app_chrome_on_surface_hint)
        )
        setHomeEmptyStateImage()
        mHomeEmptyState?.visibility = View.VISIBLE
    }

    private fun getHomeEmptyStateText(): String? {
        val manager = mThingManager ?: return null
        if (isHomeEmptyStateSuppressedBySearch()) return null
        if (manager.hasVisibleProjectionContent()) {
            mOperationEmptyProjectionKey = null
            return null
        }

        val projection = manager.getProjection()
        if (!projection.isRoot()) {
            return getString(R.string.home_empty_folder)
        }

        if (projection.key() == mOperationEmptyProjectionKey) {
            return getOperationEmptyStateText()
        }

        getWelcomeEmptyStateText()?.let { return it }
        return getOrdinaryEmptyStateText()
    }

    private fun getWelcomeEmptyStateText(): String? {
        val projection = mThingManager!!.getProjection()
        if (projection.status != Def.ThingStatus.UNDERWAY || !projection.isRoot()) return null

        val mask = ThingWidgetInfo.normalizedTypeFilterMask(projection.typeFilterMask)
        if (mask == ThingWidgetInfo.TYPE_FILTER_ALL) {
            if (HomeEmptyStateHistory.hasCreatedAnyUserContent(this)) return null
            val title = getString(R.string.welcome_underway_title).trim()
            val content = getString(R.string.welcome_underway_content)
            return if (title.isEmpty()) content else "$title\n$content"
        }

        val type = singleConcreteThingTypeForMask(mask) ?: return null
        if (HomeEmptyStateHistory.hasCreatedThingType(this, type)) return null
        return when (type) {
            Thing.REMINDER -> getString(R.string.welcome_reminder_content)
            Thing.HABIT -> getString(R.string.welcome_habit_content)
            Thing.GOAL -> getString(R.string.welcome_goal_content)
            else -> getString(R.string.welcome_note_content)
        }
    }

    private fun getOperationEmptyStateText(): String {
        val projection = mThingManager!!.getProjection()
        return when (projection.status) {
            Def.ThingStatus.FINISHED -> getString(R.string.empty_finished)
            Def.ThingStatus.DELETED -> getString(R.string.empty_deleted)
            else -> when (singleConcreteThingTypeForMask(projection.typeFilterMask)) {
                Thing.NOTE -> getString(R.string.empty_note)
                Thing.REMINDER -> getString(R.string.empty_reminder)
                Thing.HABIT -> getString(R.string.empty_habit)
                Thing.GOAL -> getString(R.string.empty_goal)
                else -> getString(R.string.empty_underway)
            }
        }
    }

    private fun getOrdinaryEmptyStateText(): String {
        val projection = mThingManager!!.getProjection()
        return when (projection.status) {
            Def.ThingStatus.FINISHED -> getString(R.string.home_empty_finished)
            Def.ThingStatus.DELETED -> getString(R.string.home_empty_deleted)
            else -> when (singleConcreteThingTypeForMask(projection.typeFilterMask)) {
                Thing.NOTE -> getString(R.string.home_empty_note)
                Thing.REMINDER -> getString(R.string.home_empty_reminder)
                Thing.HABIT -> getString(R.string.home_empty_habit)
                Thing.GOAL -> getString(R.string.home_empty_goal)
                else -> getString(R.string.home_empty_underway)
            }
        }
    }

    private fun singleConcreteThingTypeForMask(typeFilterMask: Int): Int? {
        return when (ThingWidgetInfo.normalizedTypeFilterMask(typeFilterMask)) {
            ThingWidgetInfo.TYPE_FILTER_NOTE -> Thing.NOTE
            ThingWidgetInfo.TYPE_FILTER_REMINDER -> Thing.REMINDER
            ThingWidgetInfo.TYPE_FILTER_HABIT -> Thing.HABIT
            ThingWidgetInfo.TYPE_FILTER_GOAL -> Thing.GOAL
            else -> null
        }
    }

    private fun isHomeEmptyStateSuppressedBySearch(): Boolean {
        if (App.isSearching) return true
        val color = mColorPicker?.getPickedColor() ?: 0
        return color != 0 && color != -1979711488
    }

    private fun setHomeEmptyStateImage() {
        val raw: Drawable? = AppCompatResources.getDrawable(this, R.drawable.img_no_result)
        val image: Drawable? = if (AppearanceUtil.isDarkMode(this)) {
            DisplayUtil.opaqueTintDrawable(
                this,
                raw,
                ContextCompat.getColor(this, R.color.app_chrome_on_surface_hint)
            )
        } else {
            raw
        }
        mIvHomeEmptyState?.setImageDrawable(image)
    }

    private fun clearOperationEmptyState() {
        mOperationEmptyProjectionKey = null
    }

    private fun markOperationEmptyStateIfCurrentProjectionEmpty() {
        if (!isHomeEmptyStateSuppressedBySearch() &&
            mThingManager?.isProjectionEmptyForHomeState() == true
        ) {
            mOperationEmptyProjectionKey = mThingManager!!.getProjection().key()
        } else if (mThingManager?.hasVisibleProjectionContent() == true) {
            clearOperationEmptyState()
        }
        updateHomeEmptyState()
    }

    private fun searchThings() {
        finishNewItemShiningBorderAnimationIfNeeded()
        mHomeEmptyState?.visibility = View.GONE
        mThingManager!!.searchThings(mEtSearch!!.text.toString(), mColorPicker!!.getPickedColor())
        mAdapter!!.setShouldThingsAnimWhenAppearing(false)
        mAdapter!!.notifyDataSetChanged()
        handleSearchResults()
    }

    private fun loadThingsForCurrentSearchState() {
        if (App.isSearching) {
            mHomeEmptyState?.visibility = View.GONE
            mThingManager!!.searchThings(mEtSearch!!.text.toString(), mColorPicker!!.getPickedColor())
        } else {
            mThingManager!!.loadThings()
        }
    }

    private fun updateEmptyStateForCurrentSearchState() {
        if (App.isSearching) {
            handleSearchResults()
        } else {
            updateHomeEmptyState()
        }
    }

    private fun currentSearchKeywordForScope(): String? {
        return if (App.isSearching) mEtSearch?.text?.toString() else null
    }

    private fun currentSearchColorForScope(): Int {
        return if (App.isSearching) mColorPicker?.getPickedColor() ?: 0 else 0
    }

    private fun setDrawer() {
        mDrawerHeader!!.updateTexts()
        val toggle: ActionBarDrawerToggle = object : ActionBarDrawerToggle(
            this, mDrawerLayout,
            R.string.cd_open_drawer, R.string.cd_close_drawer
        ) {
            override fun onDrawerOpened(drawerView: View) {
                super.onDrawerOpened(drawerView)
                dismissSnackbars()
            }

            override fun onDrawerClosed(drawerView: View) {
                super.onDrawerClosed(drawerView)
                resetDrawerPrivateExpansionAuthentication()
            }
        }
        mDrawerLayout!!.addDrawerListener(toggle)
        toggle.syncState()
        applyHomeNavigationIconTintForAppearance()

        mActionbar!!.setNavigationOnClickListener(OnNavigationIconClickedListener())
        mDrawer!!.setOnFolderExpandClickListener { folderId ->
            toggleDrawerFolderExpanded(folderId)
        }
        mDrawer!!.setOnTypeFilterChangeListener { mask ->
            clearOperationEmptyState()
            mThingManager!!.setTypeFilterMask(mask, false)
            mRecyclerView!!.visibility = View.INVISIBLE
            mThingManager!!.loadThings()
            mAdapter!!.notifyDataSetChanged()
            updateHomeEmptyState()
            mRecyclerView!!.scrollToPosition(0)
            mRecyclerView!!.visibility = View.VISIBLE
            updateDrawerFolderItems()
            refreshActivitySurfaceAndHeader()
            mDrawerHeader!!.updateTexts()
        }
        mDrawer!!.setOnStatusFilterChangeListener { status ->
            // The status segmented capsule is an in-Drawer filter: tapping a
            // segment keeps the Drawer open so its expand/collapse animation is
            // visible, switches status while preserving the current Scope and type
            // filter, and refreshes the list behind the Drawer.
            if (mApp!!.getStatus() != status) {
                clearOperationEmptyState()
                mApp!!.setStatus(status, false)
                invalidateOptionsMenu()
                mRecyclerView!!.visibility = View.INVISIBLE
                mThingManager!!.loadThings()
                mAdapter!!.notifyDataSetChanged()
                updateHomeEmptyState()
                mRecyclerView!!.scrollToPosition(0)
                mRecyclerView!!.visibility = View.VISIBLE
                refreshActivitySurfaceAndHeader()
                mDrawerHeader!!.updateTexts()
                updateDrawerFolderItems()
                if (status == Def.ThingStatus.UNDERWAY) mFab!!.spread() else mFab!!.shrink()
            }
        }
        mDrawer!!.setOnDrawerItemClickListener { drawerItem ->
            when (val key = drawerItem.key) {
                is DrawerNavigationView.ItemKey.Folder -> {
                    if (mCurrentDrawerSelectionKey == key) return@setOnDrawerItemClickListener
                    mThingManager!!.getFolderById(key.folderId)?.let {
                        openDrawerThingFolder(it)
                    }
                }
                is DrawerNavigationView.ItemKey.Destination -> {
                    handleDrawerDestinationClick(key)
                }
                is DrawerNavigationView.ItemKey.FilterPanel -> {
                    // handled by the ThingFilterPanel inside FilterPanelHolder
                }
            }
        }
    }

    private fun handleDrawerDestinationClick(
        key: DrawerNavigationView.ItemKey.Destination
    ) {
        if (mCurrentDrawerSelectionKey == key) return

        when (key.itemId) {
            R.id.drawer_all_things -> {
                // "全部记事" is the root Thing Scope: reset to root while keeping
                // the current status and type filter.
                navigateToRootScopeFromDrawer()
                return
            }
            R.id.drawer_settings -> {
                val intent = Intent(this@ThingsActivity, SettingsActivity::class.java)
                startActivityForResult(intent, Def.Communication.REQUEST_ACTIVITY_SETTINGS)
                mShouldCloseDrawer = true
                return
            }
            R.id.drawer_help -> {
                startActivity(Intent(this@ThingsActivity, HelpActivity::class.java))
                mShouldCloseDrawer = true
                return
            }
            R.id.drawer_about -> {
                startActivity(Intent(this@ThingsActivity, AboutActivity::class.java))
                mShouldCloseDrawer = true
                return
            }
        }
        // Status (including 回收站) is no longer a Drawer destination row; it is
        // handled by the status segmented capsule via the status-change listener.
    }

    private fun navigateToRootScopeFromDrawer() {
        mDrawerLayout!!.closeDrawer(GravityCompat.START)
        saveCurrentProjectionScrollState()
        mThingManager!!.navigateToFolderPathIndex(-1)
        checkDrawerItem(findDrawerSelectionKeyForCurrentProjection())
        refreshHomeAfterDrawerFolderNavigation()
    }

    private fun applyHomeNavigationIconTintForAppearance() {
        val icon = mActionbar!!.navigationIcon ?: return
        val tintBackground = getHomeActionbarIconTintBackground()
        if (icon is DrawerArrowDrawable) {
            icon.color = tintBackground.representativeColor()
        } else {
            mActionbar!!.navigationIcon = tintToolbarDrawable(icon, tintBackground)
        }
    }

    private fun updateHomeNavigationContentDescription() {
        val descriptionRes = when {
            App.isSearching && mThingManager?.getProjection()?.isRoot() == false ->
                R.string.cd_back_parent_folder
            App.isSearching -> R.string.cd_quit_searching
            else -> R.string.cd_open_drawer
        }
        mActionbar?.setNavigationContentDescription(descriptionRes)
    }

    private fun changeToStatus(newStatus: Int, updateDrawerItem: Boolean) {
        finishNewItemShiningBorderAnimationIfNeeded()
        clearOperationEmptyState()
        if (updateDrawerItem) {
            checkDrawerItem(findDrawerSelectionKeyForCurrentProjection())
        }

        mRecyclerView!!.visibility = View.INVISIBLE
        mApp!!.setStatus(newStatus, false)
        invalidateOptionsMenu()
        mRecyclerView!!.scrollToPosition(0)
        mActivityHeader!!.reset(true)

        mRecyclerView!!.postDelayed({
            finishNewItemShiningBorderAnimationIfNeeded()
            mRecyclerView!!.visibility = View.VISIBLE
            mAdapter!!.setShouldThingsAnimWhenAppearing(true)
            mThingManager!!.loadThings()
            mAdapter!!.notifyDataSetChanged()
            updateHomeEmptyState()
            refreshActivitySurfaceAndHeader()
            updateDrawerFolderItems()
        }, 360)

        refreshActivitySurfaceAndHeader()
        updateHomeEmptyState()
        mDrawerHeader!!.updateTexts()
        if (newStatus == Def.ThingStatus.UNDERWAY) {
            mFab!!.spread()
        } else {
            mFab!!.shrink()
        }
    }

    private fun checkDrawerItem(key: DrawerNavigationView.ItemKey?) {
        mCurrentDrawerSelectionKey = key
        mDrawer?.setSelectedKey(key)
    }

    /**
     * 从一组"待完成 / 删除"的记事里剔除 Doing 记事（受保护，不被这两类动作作用）。
     * 返回（可操作集合, 原集合是否含 Doing）。Doing 记事天然处于正在进行，故只会在
     * 正在进行状态的完成 / 删除路径里出现。
     */
    private fun excludeDoingFrom(things: List<Thing>): Pair<List<Thing>, Boolean> {
        val doingId = App.getDoingThingId()
        if (doingId == -1L) return things to false
        val actionable = things.filterNot { it.id == doingId }
        return actionable to (actionable.size != things.size)
    }

    /** 选中集里是否有“未认证的有效私密”记事或文件夹——状态变更（完成/恢复/删除/彻底删除）前据此鉴权。 */
    private fun needsSelectedStateChangePrivacyAuthentication(
        things: List<Thing>,
        folders: List<ThingFolder>
    ): Boolean {
        val thingNeeds = things.any {
            ThingPrivacyResolver.isEffectivelyPrivate(this, it) &&
                !mThingManager!!.isThingPrivacyAuthenticated(it.id) &&
                !mThingManager!!.isFolderPrivacyAuthenticated(it.folderId)
        }
        val folderNeeds = folders.any {
            mThingManager!!.isFolderEffectivelyPrivate(it.id) &&
                !mThingManager!!.isFolderPrivacyAuthenticated(it.id)
        }
        return thingNeeds || folderNeeds
    }

    /**
     * 完成 / 恢复 / 删除 / 彻底删除私密记事 / 文件夹前先鉴权一次（访问即信任）：选中集含“未认证的有效
     * 私密”项才弹验证，通过后把本批涉及的私密项标记本会话已认证，再走原确认框 / 执行流程；无私密项直接
     * 放行。未设密码时（理应不存在私密项）也直接放行。
     */
    private fun authenticateSelectedStateChangePrivacyIfNeeded(
        things: List<Thing>,
        folders: List<ThingFolder>,
        onAuthenticated: () -> Unit
    ) {
        if (!needsSelectedStateChangePrivacyAuthentication(things, folders)) {
            onAuthenticated()
            return
        }
        val cp = getSharedPreferences(Def.Meta.PREFERENCES_NAME, MODE_PRIVATE)
            .getString(Def.Meta.KEY_PRIVATE_PASSWORD, null)
        if (cp == null) {
            onAuthenticated()
            return
        }
        AuthenticationHelper.authenticate(
            this,
            selectionDialogBackground(),
            getString(R.string.check_private_thing),
            cp,
            object : AuthenticationHelper.AuthenticationCallback {
                override fun onAuthenticated() {
                    things.forEach {
                        if (it.isPrivate()) mThingManager!!.markThingPrivacyAuthenticated(it.id)
                    }
                    folders.forEach { mThingManager!!.markFolderPrivacyAuthenticated(it.id) }
                    onAuthenticated()
                }

                override fun onCancel() {}
            })
    }

    private fun confirmSelectedStateChange(stateAfter: Int) {
        val selectedThings = mThingManager!!.getSelectedThings()?.filterNotNull() ?: emptyList()
        val selectedFolders = mThingManager!!.getSelectedFolders().toList()
        if (selectedThings.isEmpty() && selectedFolders.isEmpty()) return
        // 私密鉴权在确认框点“确定”之后、真正执行前进行（见各 onConfirm），不在弹框之前拦。
        when {
            selectedFolders.isEmpty() ->
                confirmThingsOnlyStateChange(stateAfter, selectedThings)
            else ->
                confirmMixedStateChange(stateAfter, selectedThings, selectedFolders)
        }
    }

    /**
     * Recycle bin structural permanent delete: destroys each selected Folder's whole
     * subtree (container + descendants of every state/type) and permanently deletes
     * each selected trashed Thing. Distinct from the content-only "永久删除…中的记事",
     * which leaves the folder containers in place.
     */
    private fun confirmDeleteSelectedStructural() {
        val selectedFolders = mThingManager!!.getSelectedFolders().toList()
        if (selectedFolders.isEmpty()) return
        val selectedThings = mThingManager!!.getSelectedThings()?.filterNotNull() ?: emptyList()
        if (selectedFolders.size == 1 && selectedThings.isEmpty()) {
            showDeleteThingFolderForeverDialog(selectedFolders.first())
            return
        }
        var subfolderCount = 0
        var thingCount = selectedThings.size
        val affected = ArrayList<Thing>(selectedThings)
        for (folder in selectedFolders) {
            subfolderCount += mThingManager!!.countDescendantFolders(folder)
            thingCount += mThingManager!!.countAllDescendantThings(folder)
            affected.addAll(mThingManager!!.getAllDescendantThings(folder))
        }
        val impact = folderImpactPhrase(subfolderCount, thingCount)
        val target = if (selectedThings.isEmpty()) {
            HomeActionWordingHelper.StructuralTarget.SELECTED_FOLDERS
        } else {
            HomeActionWordingHelper.StructuralTarget.SELECTED_ITEMS
        }
        val wording = HomeActionWordingHelper.structuralActionWording(
            this,
            HomeActionWordingHelper.StructuralAction.DELETE_FOLDER_FOREVER,
            target,
            impact,
            hiddenScopeClauseForStructural(affected, considerStatus = true),
            impactIsEmpty = subfolderCount == 0 && thingCount == 0
        )
        val background = selectionDialogBackground()
        val adf = AlertDialogFragment()
        adf.setTitleBackground(background)
        adf.setConfirmBackground(background)
        adf.setTitle(wording.dialogTitle)
        adf.setContent(wording.dialogBody)
        adf.setConfirmText(wording.confirmText)
        adf.setConfirmListener(object : AlertDialogFragment.ConfirmListener {
            override fun onConfirm() {
                // 确定后、执行前鉴权（问题8）：选中含未认证有效私密文件夹 / 记事才弹验证。
                authenticateSelectedStateChangePrivacyIfNeeded(selectedThings, selectedFolders) {
                    animateHomeListRemoval {
                        for (folder in selectedFolders) {
                            mThingManager!!.deleteFolderForever(folder)
                        }
                        if (selectedThings.isNotEmpty()) {
                            mThingManager!!.deleteThingsForever(selectedThings, reload = false)
                        }
                    }
                }
            }
        })
        adf.show(supportFragmentManager, AlertDialogFragment.TAG)
    }

    private fun confirmThingsOnlyStateChange(stateAfter: Int, selectedThings: List<Thing>) {
        if (selectedThings.isEmpty()) return
        val (actionable, excludesDoing) = excludeDoingFrom(selectedThings)
        if (actionable.isEmpty()) {
            Toast.makeText(this, R.string.no_matching_things_in_selection, Toast.LENGTH_SHORT).show()
            return
        }
        val background = selectionDialogBackground()
        val wording = HomeActionWordingHelper.stateActionWording(
            this,
            mApp!!.getStatus(),
            stateAfter,
            HomeActionWordingHelper.StateTarget.SELECTED_THINGS,
            actionable.size,
            includesSubfolders = false,
            excludesDoing = excludesDoing,
            searchScoped = App.isSearching
        )
        val adf = AlertDialogFragment()
        adf.setTitleBackground(background)
        adf.setConfirmBackground(background)
        adf.setTitle(wording.dialogTitle)
        adf.setContent(wording.dialogBody)
        adf.setConfirmText(wording.confirmText)
        adf.setConfirmListener(object : AlertDialogFragment.ConfirmListener {
            override fun onConfirm() {
                // 确定后、执行前鉴权（问题8）：选中含未认证有效私密记事才弹验证。
                authenticateSelectedStateChangePrivacyIfNeeded(selectedThings, emptyList()) {
                    val status = mApp!!.getStatus()
                    // 保留纯记事多选原有的习惯/目标确认；单选仍直接执行用户选定的状态动作。
                    if (status == Def.ThingStatus.UNDERWAY && actionable.size > 1 &&
                        actionable.any { Thing.isImportantType(it.type) }) {
                        showFinishScopeHabitGoalDialog(actionable, background) {
                            applyUnionStateChange(it, status, stateAfter)
                        }
                    } else {
                        applyUnionStateChange(actionable, status, stateAfter)
                    }
                }
            }
        })
        adf.show(supportFragmentManager, AlertDialogFragment.TAG)
    }

    private fun confirmMixedStateChange(
        stateAfter: Int,
        selectedThings: List<Thing>,
        selectedFolders: List<ThingFolder>
    ) {
        val status = mApp!!.getStatus()
        val searchKeyword = currentSearchKeywordForScope()
        val searchColor = currentSearchColorForScope()
        val folderContent = ArrayList<Thing>()
        for (folder in selectedFolders) {
            folderContent.addAll(
                collectFolderScopeThings(folder, status, stateAfter, searchKeyword, searchColor)
            )
        }
        val rawUnion = ArrayList<Thing>(selectedThings)
        rawUnion.addAll(folderContent)
        val (union, excludesDoing) = excludeDoingFrom(rawUnion)
        if (union.isEmpty()) {
            Toast.makeText(this, R.string.no_matching_things_in_selection, Toast.LENGTH_SHORT).show()
            return
        }
        val background = selectionDialogBackground()
        val foldersOnly = selectedThings.isEmpty()
        // Subfolder reminder: shown when the affected folder content reaches into a
        // nested subfolder (a record whose folderId is not one of the selected folders).
        val selectedFolderIds = selectedFolders.map { it.id }.toHashSet()
        val includesSubfolders = union.any { it.folderId !in selectedFolderIds }
        val wording = HomeActionWordingHelper.stateActionWording(
            this,
            status,
            stateAfter,
            if (foldersOnly) {
                HomeActionWordingHelper.StateTarget.SELECTED_FOLDERS
            } else {
                HomeActionWordingHelper.StateTarget.SELECTED_ITEMS
            },
            union.size,
            includesSubfolders,
            mThingManager!!.getActiveTypeFilterMask(),
            excludesDoing,
            searchScoped = App.isSearching
        )
        val adf = AlertDialogFragment()
        adf.setTitleBackground(background)
        adf.setConfirmBackground(background)
        adf.setTitle(wording.dialogTitle)
        adf.setContent(wording.dialogBody)
        adf.setConfirmText(wording.confirmText)
        adf.setConfirmListener(object : AlertDialogFragment.ConfirmListener {
            override fun onConfirm() {
                // 确定后、执行前鉴权（问题8）：选中含未认证有效私密记事 / 文件夹才弹验证。
                authenticateSelectedStateChangePrivacyIfNeeded(selectedThings, selectedFolders) {
                    if (stateAfter == Thing.FINISHED && union.any { Thing.isImportantType(it.type) }) {
                        showFinishScopeHabitGoalDialog(union, background)
                    } else {
                        applyUnionStateChange(union, status, stateAfter)
                    }
                }
            }
        })
        adf.show(supportFragmentManager, AlertDialogFragment.TAG)
    }

    /** In-scope Things contributed by one selected Folder for the given verb. */
    private fun collectFolderScopeThings(
        folder: ThingFolder,
        status: Int,
        stateAfter: Int,
        keyword: String?,
        color: Int
    ): List<Thing> {
        return when {
            stateAfter == Thing.FINISHED ->
                mThingManager!!.getUnderwayThingsInScope(folder, keyword, color)
            status == Def.ThingStatus.UNDERWAY && stateAfter == Thing.DELETED ->
                mThingManager!!.getUnderwayThingsInScope(folder, keyword, color)
            status == Def.ThingStatus.FINISHED && stateAfter == Thing.DELETED ->
                mThingManager!!.getFinishedThingsInScope(folder, keyword, color)
            status == Def.ThingStatus.FINISHED && stateAfter == Thing.UNDERWAY ->
                mThingManager!!.getFinishedThingsInScope(folder, keyword, color)
            status == Def.ThingStatus.DELETED && stateAfter == Thing.UNDERWAY ->
                mThingManager!!.getTrashedThingsInScope(folder, keyword, color)
            status == Def.ThingStatus.DELETED && stateAfter == Thing.DELETED_FOREVER ->
                mThingManager!!.getTrashedThingsInScope(folder, keyword, color)
            else -> emptyList()
        }
    }

    private fun applyUnionStateChange(union: List<Thing>, status: Int, stateAfter: Int) {
        if (union.isEmpty()) return
        animateHomeListRemoval {
            when {
                stateAfter == Thing.FINISHED ->
                    mThingManager!!.finishThings(union, reload = false)
                status == Def.ThingStatus.UNDERWAY && stateAfter == Thing.DELETED ->
                    mThingManager!!.trashThingsPreservingState(union, reload = false)
                status == Def.ThingStatus.FINISHED && stateAfter == Thing.DELETED ->
                    mThingManager!!.trashThings(union, reload = false)
                status == Def.ThingStatus.FINISHED && stateAfter == Thing.UNDERWAY ->
                    mThingManager!!.unfinishThings(union, reload = false)
                status == Def.ThingStatus.DELETED && stateAfter == Thing.UNDERWAY ->
                    mThingManager!!.restoreTrashedThings(union, reload = false)
                stateAfter == Thing.DELETED_FOREVER ->
                    mThingManager!!.deleteThingsForever(union, reload = false)
            }
            for (thing in union) {
                AppWidgetHelper.updateSingleThingAppWidgets(this, thing.id)
                if (stateAfter == Thing.DELETED_FOREVER && mThingManager!!.getThingById(thing.id) == null) {
                    mApp!!.getThingsToDeleteForever()!!.add(Thing(thing))
                }
            }
        }
    }

    /** 业务执行与最终投影比较共用入口；动画期间 adapter 保留旧数据，补位时一次派发差分。 */
    private fun animateHomeListRemoval(change: () -> Unit) {
        val recycler = mRecyclerView ?: return
        val adapter = recycler.adapter as? ThingsAdapter ?: return
        val animator = mListRemovalAnimator ?: ThingListRemovalAnimator(this, recycler).also {
            mListRemovalAnimator = it
        }
        animator.start(before = {
            finishNewItemShiningBorderAnimationIfNeeded()
            dismissSnackbars()
            mAdapter!!.setShouldThingsAnimWhenAppearing(false)
            val entries = mThingManager!!.getThingListEntries().orEmpty().toList()
            adapter.holdRemovalEntries(entries)
            ThingListRemovalDiff.ids(entries)
        }, change = {
            change()
            loadThingsForCurrentSearchState()
            ThingListRemovalDiff.ids(mThingManager!!.getThingListEntries().orEmpty())
        }, publish = { diff ->
            if (mModeManager!!.getCurrentMode() == ModeManager.SELECTING) {
                mModeManager!!.finishCurrentModeWithoutListRefresh()
            }
            adapter.holdRemovalEntries(null)
            diff.dispatchUpdatesTo(adapter)
            if (App.isSearching) updateEmptyStateForCurrentSearchState()
            else markOperationEmptyStateIfCurrentProjectionEmpty()
            // 投影／标题未变，只更新计数。重建标题约束会在补位中再次改变顶部占位高度。
            mActivityHeader?.updateSubtitle()
            requestActivityHeaderStateRefreshBeforeDraw(mThingManager?.getProjection()?.key())
            mDrawerHeader!!.updateTexts()
            updateDrawerFolderItems()
            invalidateOptionsMenu()
            AppWidgetHelper.updateAllThingsListAppWidgets(this)
            mApp!!.releaseResourcesAfterDeleteForever()
        }, isUiAnimating = { mModeManager?.isTransitionRunning == true },
            finishUi = { mModeManager?.finishTransition() })
    }

    private fun updateUIAfterStateUpdated(stateAfter: Int, timeDelay: Long, shouldForceBackNormalMode: Boolean) {
        // 原地改单项（完成/删除/恢复，保留滚动位置）保留 Home Chrome Retraction：滑到深处对单项
        // 操作后顶栏不弹回。若删项使列表变短、不再完全折叠，ActivityHeader 的不变量会安全清零。
        refreshActivitySurfaceAndHeader(resetRetraction = false)
        mDrawerHeader!!.updateCompletionRate()
        markOperationEmptyStateIfCurrentProjectionEmpty()

        mScrollCausedByFinger = false
        postListResult({
            mActivityHeader!!.updateAll(findFirstVisibleThingListPosition(), true)
        }, timeDelay)

        if (mModeManager!!.getCurrentMode() == ModeManager.SELECTING) {
            updateSelectingUi(shouldForceBackNormalMode)
        }
    }

    private fun updateSelectingUi(shouldForceToBackNormalMode: Boolean) {
        if (shouldForceToBackNormalMode) {
            mModeManager!!.backNormalMode(0)
        } else {
            val things: List<Thing?> = mThingManager!!.getThings()!!
            if (things.size == 1) {
                if (App.isSearching) {
                    mModeManager!!.backNormalMode(0)
                }
            } else {
                if (things[1]!!.type >= Thing.NOTIFICATION_UNDERWAY) {
                    mModeManager!!.backNormalMode(0)
                }
                mModeManager!!.updateSelectedCount()
            }
        }
    }

    private fun dismissSnackbars(includeSpeech: Boolean = true) {
        if (includeSpeech) dismissSpeechSavedNotice()
        if (mNormalSnackbar!!.isShowing()) {
            mNormalSnackbar!!.dismiss()
        }

        for (id in mThingsIdsToUpdateWidget!!) {
            AppWidgetHelper.updateSingleThingAppWidgets(this, id)
        }
        if (!mThingsIdsToUpdateWidget!!.isEmpty()) {
            AppWidgetHelper.updateAllThingsListAppWidgets(this)
        }

        mUndoThings!!.clear()
        mThingsIdsToUpdateWidget!!.clear()
        mUndoPositions!!.clear()
        mUndoLocations!!.clear()
        mUndoHabitRecords!!.clear()
        mThingManager!!.clearLists()

        mApp!!.releaseResourcesAfterDeleteForever()
    }

    private fun toggleSearching(shouldThingsAnimWhenAppearing: Boolean) {
        finishNewItemShiningBorderAnimationIfNeeded()
        dismissSnackbars()
        val toNormal = App.isSearching
        if (toNormal) {
            clearOperationEmptyState()
            mActionbar!!.setNavigationContentDescription(R.string.cd_open_drawer)
            mDrawerLayout!!.setDrawerLockMode(DrawerLayout.LOCK_MODE_UNLOCKED)
            mViewInsideActionbar!!.visibility = View.VISIBLE

            mEtSearch!!.isEnabled = false
            mEtSearch!!.animate().alpha(0f).setDuration(160)

            mRecyclerView!!.overScrollMode = View.OVER_SCROLL_ALWAYS
            mRecyclerView!!.scrollToPosition(0)

            mActivityHeader!!.reset(false)
            mRecyclerView!!.postDelayed({
                mActivityHeader!!.setShouldListenToScroll(true)
            }, 160)
            if (mApp!!.getStatus() == Def.ThingStatus.UNDERWAY) {
                mFab!!.spread()
            }
            mApp!!.setStatus(mApp!!.getStatus(), true)
            refreshActivitySurfaceAndHeader()
            mDrawerHeader!!.updateCompletionRate()
            mAdapter!!.setShouldThingsAnimWhenAppearing(shouldThingsAnimWhenAppearing)
            hideSearchNoResult()
            DisplayUtil.playDrawerToggleAnim(mActionbar!!.navigationIcon as DrawerArrowDrawable)
        } else {
            mActionbar!!.setNavigationContentDescription(R.string.cd_quit_searching)
            mDrawerLayout!!.setDrawerLockMode(DrawerLayout.LOCK_MODE_LOCKED_CLOSED)
            mViewInsideActionbar!!.visibility = View.GONE
            mColorPicker!!.pickForUI(0)
            mEtSearch!!.isEnabled = true
            mEtSearch!!.setText("")
            KeyboardUtil.showKeyboard(mEtSearch)
            mEtSearch!!.animate().alpha(1.0f).setDuration(160)

            mRecyclerView!!.overScrollMode = View.OVER_SCROLL_NEVER
            // 复位到列表顶部。原为 scrollBy(0, Int.MIN_VALUE)（想一次滚到顶），但
            // LinearLayoutManager.scrollBy 内部 Math.abs(Int.MIN_VALUE) 会整数溢出（仍为负），
            // 触发 offsetChildren(Int.MIN_VALUE) 把子项整体位移到天量偏移，沉浸式改 padding/布局后
            // 表现为"列表自动滚到底部"。改用与退出搜索分支一致的 scrollToPosition(0)，落点稳定。
            mRecyclerView!!.scrollToPosition(0)

            // Immersive Thing List 不覆盖搜索：进入搜索强制显示常规 chrome（搜索框就在 actionbar 里）。
            mActivityHeader!!.setRetractionOffset(0f, false)
            mActivityHeader!!.setShouldListenToScroll(false)
            mActivityHeader!!.hideTitles()
            mActivityHeader!!.showActionbarShadow(1.0f)
            mFab!!.shrink()

            mThingManager!!.searchThings(
                mEtSearch!!.text.toString(),
                mColorPicker!!.getPickedColor()
            )
            mAdapter!!.setShouldThingsAnimWhenAppearing(false)
            mHomeEmptyState?.visibility = View.GONE

            DisplayUtil.playDrawerToggleAnim(mActionbar!!.navigationIcon as DrawerArrowDrawable)
        }
        mAdapter!!.notifyDataSetChanged()
        App.isSearching = !toNormal
        updateHomeNavigationContentDescription()
        if (App.isSearching) {
            mHomeEmptyState?.visibility = View.GONE
            handleSearchResults()
        } else {
            updateHomeEmptyState()
        }
        applyHomeNavigationIconTintForAppearance()
        invalidateOptionsMenu()
    }

    private fun handleSearchResults() {
        if (publishingReturn) {
            val empty = App.isSearching && isSearchResultEmpty()
            mTvNoResult!!.animate().cancel()
            mTvNoResult!!.alpha = if (empty) 1f else 0f
            mTvNoResult!!.visibility = if (empty) View.VISIBLE else View.INVISIBLE
            mRevealLayout!!.visibility = if (empty) View.VISIBLE else View.INVISIBLE
            if (App.isSearching) mHomeEmptyState?.visibility = View.GONE else updateHomeEmptyState()
            return
        }
        if (!App.isSearching) {
            hideSearchNoResult()
            updateHomeEmptyState()
            return
        }
        mHomeEmptyState?.visibility = View.GONE
        if (isSearchResultEmpty()) {
            mTvNoResult!!.visibility = View.VISIBLE
            mRevealLayout!!.visibility = View.VISIBLE
            mTvNoResult!!.animate().alpha(1f).setDuration(360)
        } else {
            mTvNoResult!!.animate().alpha(0f).setDuration(160)
            postListResult({
                if (App.isSearching && isSearchResultEmpty()) {
                    return@postListResult
                }
                mRevealLayout!!.visibility = View.INVISIBLE
                mTvNoResult!!.visibility = View.INVISIBLE
            }, 160)
        }
    }

    private fun isSearchResultEmpty(): Boolean {
        return mThingManager?.hasVisibleProjectionContent() != true
    }

    private fun celebrateHabitGoalFinish(thing: Thing, stateBefore: Int, stateAfter: Int) {
        if (returnPresentation != null) {
            val snapshot = Thing(thing)
            returnFeedback += { celebrateHabitGoalFinish(snapshot, stateBefore, stateAfter) }
            return
        }
        if (stateBefore != Thing.UNDERWAY || stateAfter != Thing.FINISHED) {
            return
        }
        val type = thing.type
        if (type == Thing.HABIT || type == Thing.GOAL) {
            val id = thing.id
            val adf = AlertDialogFragment()
            adf.setShowCancel(false)
            adf.setTitle(getString(R.string.congratulations))
            adf.setTitleBackground(thing.getBackground())
            adf.setConfirmBackground(thing.getBackground())
            val content: String?
            if (type == Thing.HABIT) {
                val habit: Habit = HabitDAO.getInstance(mApp)!!.getHabitById(id)!!
                content = habit.getCelebrationText(mApp)
            } else {
                val reminder: Reminder = ReminderDAO.getInstance(mApp)!!.getReminderById(id)!!
                content = reminder.getCelebrationText(mApp)
            }
            adf.setContent(content)
            adf.show(supportFragmentManager, AlertDialogFragment.TAG)
        }
    }

    internal inner class OnNavigationIconClickedListener : View.OnClickListener {

        override fun onClick(v: View) {
            if (App.isSearching) {
                if (openParentFolderForCurrentSearchState()) {
                    return
                }
                toggleSearching(true)
            } else {
                mDrawerLayout!!.openDrawer(GravityCompat.START)
                dismissSnackbars()
            }
        }
    }

    internal inner class OnThingTouchedListener : ThingsAdapter.OnItemTouchedListener {
        override fun onItemTouch(v: View?, event: MotionEvent?): Boolean {
            val action = event!!.action
            if (mIsNewItemShiningBorderActive || mReceivedContentUpdate != null) {
                if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
                    mRecyclerView!!.stopScroll()
                }
                return true
            }
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_UP
                || action == MotionEvent.ACTION_MOVE
            ) {
                if (!mScrollCausedByFinger) {
                    mScrollCausedByFinger = true
                }
                if (mAdapter!!.shouldThingsAnimWhenAppearing()) {
                    mAdapter!!.setShouldThingsAnimWhenAppearing(false)
                }
            }
            return false
        }

        override fun onItemClick(v: View?, listPosition: Int) {
            if (listPosition <= 0 || mIsRevealAnimPlaying || mReceivedContentUpdate != null) {
                return
            }
            dismissSnackbars()
            KeyboardUtil.hideKeyboard(currentFocus)

            val entry = mThingManager!!.getThingListEntry(listPosition)
            if (entry is ThingListEntry.FolderEntry) {
                if (mModeManager!!.getCurrentMode() == ModeManager.NORMAL) {
                    openThingFolder(entry)
                } else if (mModeManager!!.getCurrentMode() == ModeManager.SELECTING) {
                    if (isThingCardAppearancePanelShowing()) {
                        cancelThingCardAppearancePanel(false)
                    }
                    entry.folder.selected = !entry.folder.isSelected()
                    mAdapter!!.notifyItemChanged(listPosition)
                    mModeManager!!.updateSelectedCount()
                    mModeManager!!.updateMenuItems()
                }
                return
            }

            val thing: Thing = mThingManager!!.getThingAtListPosition(listPosition) ?: return

            if (mModeManager!!.getCurrentMode() != ModeManager.SELECTING) {
                if (mRecyclerView!!.itemAnimator!!.isRunning) {
                    return
                }
                val thingIndex = mThingManager!!.getThingIndexForListPosition(listPosition)
                if (thingIndex < 0) return

                if (isThingEffectivelyPrivateInCurrentProjection(thing)
                    && !mThingManager!!.isThingPrivacyAuthenticated(thing.id)) {
                    // 访问即信任：本会话已认证过该私密记事则免二次验证，与私密文件夹同口径。
                    // 经 authenticateThing 收口，认证成功即写入会话级已认证记事集。
                    authenticateThing(thing) {
                        openDetailActivityForUpdate(thing, v!!)
                    }
                } else {
                    openDetailActivityForUpdate(thing, v!!)
                }
            } else {
                // 选择模型 A：Doing 记事完全可选中；完成/删除/设为私密的保护在动作执行层处理。
                if (isThingCardAppearancePanelShowing()) {
                    cancelThingCardAppearancePanel(false)
                }
                thing.selected = !thing.isSelected()
                mAdapter!!.notifyItemChanged(listPosition)
                mModeManager!!.updateSelectedCount()
                mModeManager!!.updateMenuItems()
            }
        }

        private fun openDetailActivityForUpdate(
            thing: Thing,
            v: View
        ) {
            // 认证弹窗期间列表可能已重绑，返回定位始终使用此刻的投影与记事身份。
            val thingIndex = mThingManager!!.getPosition(thing.id)
            val listPosition = mThingManager!!.getListPositionForThingId(thing.id)
            val listProjectionKey = mThingManager!!.getProjection().key()
            val intent: Intent = DetailActivity.getOpenIntentForUpdate(
                this@ThingsActivity, TAG, thing.id, thingIndex, listPosition, listProjectionKey
            )
            mRecyclerView?.stopScroll()
            ThingDetailTransition.launch(this@ThingsActivity, intent, v, thing)
        }

        override fun onFolderThumbnailClick(v: View?, thing: Thing) {
            // 仅普通模式会到这里：选择 / 移动等模式下，预览卡在 ThingsAdapter 里被设为不可点击，
            // 触摸冒泡到外层文件夹卡处理（选择 / 反选 + 整卡 ripple），与点击空白区域一致。
            if (v == null || mModeManager!!.getCurrentMode() != ModeManager.NORMAL) {
                return
            }
            dismissSnackbars()
            KeyboardUtil.hideKeyboard(currentFocus)

            if (ThingPrivacyResolver.isEffectivelyPrivate(this@ThingsActivity, thing) &&
                !mThingManager!!.isFolderPrivacyAuthenticated(thing.folderId) &&
                !mThingManager!!.isThingPrivacyAuthenticated(thing.id)) {
                // 收口到 authenticateThing：认证成功即写入会话级已认证记事集并重绑列表（A2），
                // 与列表点击同口径；已认证（文件夹或该记事）则免二次验证。
                authenticateThing(thing) {
                    openDetailActivityForUpdate(thing, v)
                }
            } else {
                openDetailActivityForUpdate(thing, v)
            }
        }

        override fun onFolderThumbnailFolderClick(
            v: View?,
            entry: ThingListEntry.FolderEntry
        ) {
            // 同 onFolderThumbnailClick：仅普通模式会到这里。
            if (v == null || mModeManager!!.getCurrentMode() != ModeManager.NORMAL) {
                return
            }
            dismissSnackbars()
            KeyboardUtil.hideKeyboard(currentFocus)
            openThingFolder(entry)
        }

        override fun onItemLongClick(v: View?, listPosition: Int): Boolean {
            if (mIsNewItemShiningBorderActive || mReceivedContentUpdate != null) {
                return true
            }
            if (listPosition == 0) {
                return false
            }
            dismissSnackbars()

            val entry = mThingManager!!.getThingListEntry(listPosition)
            if (entry is ThingListEntry.FolderEntry) {
                if (mModeManager!!.getCurrentMode() == ModeManager.NORMAL) {
                    mDrawerLayout!!.setDrawerLockMode(DrawerLayout.LOCK_MODE_LOCKED_CLOSED)
                    if (mApp!!.getStatus() == Def.ThingStatus.UNDERWAY) {
                        mModeManager!!.toMovingMode(listPosition)
                        startLongPressDragIfTouchStillActive(
                            listPosition,
                            mThingListTouchSequence,
                            "folder"
                        )
                    } else {
                        entry.folder.selected = true
                        mModeManager!!.toSelectingMode(listPosition)
                    }
                } else {
                    mModeManager!!.backNormalMode(listPosition)
                }
                return true
            }
            if (entry !is ThingListEntry.ThingEntry) return false

            val thing: Thing = mThingManager!!.getThingAtListPosition(listPosition) ?: return false
            if (mModeManager!!.getCurrentMode() == ModeManager.NORMAL
                && thing.type <= Thing.NOTIFICATION_GOAL
            ) {
                mDrawerLayout!!.setDrawerLockMode(DrawerLayout.LOCK_MODE_LOCKED_CLOSED)
                if (mApp!!.getStatus() == Def.ThingStatus.UNDERWAY) {
                    mModeManager!!.toMovingMode(listPosition)
                    startLongPressDragIfTouchStillActive(
                        listPosition,
                        mThingListTouchSequence,
                        "thing"
                    )
                } else {
                    thing.selected = true
                    mModeManager!!.toSelectingMode(listPosition)
                }
            } else {
                mModeManager!!.backNormalMode(listPosition)
            }
            return true
        }
    }

    private fun startLongPressDragIfTouchStillActive(
        listPosition: Int,
        touchSequence: Long,
        source: String
    ) {
        mRecyclerView!!.post {
            val holder = mRecyclerView!!.findViewHolderForAdapterPosition(listPosition)
            val touchStillActive =
                mThingListPointerDown && mThingListTouchSequence == touchSequence
            BaseThingsAdapter.logCardScaleRecoveryDebug(
                "startDrag-check source=$source position=$listPosition " +
                    "touchStillActive=$touchStillActive pointerDown=$mThingListPointerDown " +
                    "sequence=$mThingListTouchSequence expectedSequence=$touchSequence " +
                    "holder=${System.identityHashCode(holder?.itemView)}"
            )
            if (!touchStillActive) {
                holder?.itemView?.setTag(R.id.tag_thing_card_finger_down, false)
                holder?.itemView?.setTag(R.id.tag_thing_card_drag_active, false)
                if (mModeManager!!.getCurrentMode() == ModeManager.MOVING) {
                    mModeManager!!.toSelectingMode(listPosition)
                }
                return@post
            }
            if (holder != null) {
                val started = mOverlayDragController?.start(
                    listPosition,
                    holder,
                    mThingListLastRawX,
                    mThingListLastRawY
                ) == true
                if (!started && mModeManager!!.getCurrentMode() == ModeManager.MOVING) {
                    mModeManager!!.backNormalMode(listPosition)
                }
            } else if (mModeManager!!.getCurrentMode() == ModeManager.MOVING) {
                mModeManager!!.backNormalMode(listPosition)
            }
        }
    }

    private fun openThingFolder(entry: ThingListEntry.FolderEntry) {
        val folder = entry.folder
        if (shouldProtectEffectivePrivateContent(entry.effectivePrivate, folder.id)) {
            authenticateThingFolder(folder, R.string.open_private_thing_folder) {
                openThingFolderAfterAuthentication(folder, true)
            }
        } else {
            openThingFolderAfterAuthentication(folder)
        }
    }

    private fun openThingFolderAfterAuthentication(
        folder: ThingFolder,
        authenticated: Boolean = false
    ) {
        saveCurrentProjectionScrollState()
        clearOperationEmptyState()
        mThingManager!!.openFolder(folder.id, authenticated, loadThingsNow = false)
        loadThingsForCurrentSearchState()
        expandDrawerFolderAncestors(folder.id)
        if (folder.isPrivate) {
            mExpandedDrawerFolderIds.add(folder.id)
        }
        mAdapter!!.setShouldThingsAnimWhenAppearing(!App.isSearching)
        mAdapter!!.notifyDataSetChanged()
        updateEmptyStateForCurrentSearchState()
        mRecyclerView!!.scrollToPosition(0)
        refreshActivitySurfaceAndHeader()
        updateHomeNavigationContentDescription()
        updateDrawerFolderItems()
        invalidateOptionsMenu()
    }

    private fun openParentFolderForCurrentSearchState(): Boolean {
        if (mThingManager!!.getProjection().isRoot()) return false
        saveCurrentProjectionScrollState()
        if (!mThingManager!!.openParentFolder(loadThingsNow = false)) return false
        clearOperationEmptyState()
        val parentProjectionKey = mThingManager!!.getProjection().key()
        loadThingsForCurrentSearchState()
        mAdapter!!.setShouldThingsAnimWhenAppearing(false)
        mAdapter!!.notifyDataSetChanged()
        updateEmptyStateForCurrentSearchState()
        refreshActivitySurfaceAndHeader()
        updateHomeNavigationContentDescription()
        restoreProjectionScrollStateOrTop(parentProjectionKey)
        updateDrawerFolderItems()
        invalidateOptionsMenu()
        return true
    }


    private fun authenticateThingFolder(
        folder: ThingFolder,
        titleRes: Int = R.string.open_private_thing_folder,
        onAuthenticated: () -> Unit
    ) {
        val sp: SharedPreferences = getSharedPreferences(
            Def.Meta.PREFERENCES_NAME,
            MODE_PRIVATE
        )
        val cp: String? = sp.getString(Def.Meta.KEY_PRIVATE_PASSWORD, null)
        AuthenticationHelper.authenticate(
            this,
            folder.getBackground(),
            getString(titleRes),
            cp,
            object : AuthenticationHelper.AuthenticationCallback {
                override fun onAuthenticated() {
                    // 统一写入会话级共享认证集（P1）：抽屉展开、移动对话框展开、打开文件夹、
                    // 外观面板等所有文件夹鉴权都经此处，认证一次本会话处处生效。
                    mThingManager!!.markFolderPrivacyAuthenticated(folder.id)
                    onAuthenticated()
                }

                override fun onCancel() {
            }
        })
    }

    private fun authenticateThing(
        thing: Thing,
        titleRes: Int = R.string.check_private_thing,
        onAuthenticated: () -> Unit
    ) {
        val sp: SharedPreferences = getSharedPreferences(
            Def.Meta.PREFERENCES_NAME,
            MODE_PRIVATE
        )
        val cp: String? = sp.getString(Def.Meta.KEY_PRIVATE_PASSWORD, null)
        AuthenticationHelper.authenticate(
            this,
            thing.getBackground(),
            getString(titleRes),
            cp,
            object : AuthenticationHelper.AuthenticationCallback {
                override fun onAuthenticated() {
                    // 会话级记事认证（访问即信任）：本会话认证过该私密记事后，
                    // 再打开/调外观等免二次验证，与私密文件夹同款；切后台清空。
                    mThingManager!!.markThingPrivacyAuthenticated(thing.id)
                    // A2：认证后让列表重绑，已认证的私密记事卡片即时从锁变为显示真实内容。仅查看记事
                    // 返回详情走 RESULT_NO_UPDATE、不入 notify 队列，tryToNotify 不会重绑，故主动通知。
                    mAdapter?.notifyDataSetChanged()
                    onAuthenticated()
                }

                override fun onCancel() {
            }
        })
    }

    private fun updateThingListPointerState(event: MotionEvent, source: String) {
        if (event.pointerCount > 0) {
            mThingListLastRawX = event.rawX
            mThingListLastRawY = event.rawY
        }
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                mThingListPointerDown = true
                mThingListTouchSequence++
                logThingListPointerState(source, event.actionMasked)
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                mThingListPointerDown = true
                logThingListPointerState(source, event.actionMasked)
            }
            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL -> {
                mThingListPointerDown = false
                logThingListPointerState(source, event.actionMasked)
            }
            MotionEvent.ACTION_POINTER_UP -> {
                if (event.pointerCount <= 1) {
                    mThingListPointerDown = false
                    logThingListPointerState(source, event.actionMasked)
                }
            }
        }
    }

    private fun logThingListPointerState(source: String, action: Int) {
        BaseThingsAdapter.logCardScaleRecoveryDebug(
            "pointer source=$source action=${motionActionName(action)} " +
                "down=$mThingListPointerDown sequence=$mThingListTouchSequence"
        )
    }

    private fun motionActionName(action: Int): String {
        return when (action) {
            MotionEvent.ACTION_DOWN -> "DOWN"
            MotionEvent.ACTION_UP -> "UP"
            MotionEvent.ACTION_CANCEL -> "CANCEL"
            MotionEvent.ACTION_OUTSIDE -> "OUTSIDE"
            MotionEvent.ACTION_POINTER_DOWN -> "POINTER_DOWN"
            MotionEvent.ACTION_POINTER_UP -> "POINTER_UP"
            else -> action.toString()
        }
    }

    private fun shouldProtectEffectivePrivateContent(
        effectivePrivate: Boolean,
        folderId: Long?
    ): Boolean {
        return effectivePrivate
            && !mAdapter!!.shouldShowPrivateContent()
            && !mThingManager!!.isFolderPrivacyAuthenticated(folderId)
    }

    private fun shouldProtectFolderForAccess(folderId: Long?): Boolean {
        return mThingManager!!.isFolderEffectivelyPrivate(folderId)
            && !mAdapter!!.shouldShowPrivateContent()
            && !mThingManager!!.isFolderPrivacyAuthenticated(folderId)
    }

    private fun toggleThingFolderPrivate(folder: ThingFolder): Boolean {
        if (!folder.isPrivate && !hasPrivatePassword()) {
            warnNoPasswordForPrivateFolder(folder)
            return false
        }
        // 取消私密：访问即信任——未认证的有效私密文件夹先鉴权再取消，防止未认证路径直接解除保护、
        // 暴露内容（决策 5）。当前唯一入口是文件夹内 overflow，进入时已认证、此前提天然满足；该判断
        // 为防御性，保证将来任何未认证入口取消私密都必须先验证。authenticateThingFolder 会先把
        // 文件夹标记已认证，紧接着的 updateFolderPrivate(false) 又移除它，最终落到“非私密、不在认证集”。
        if (folder.isPrivate && shouldProtectFolderForAccess(folder.id)) {
            authenticateThingFolder(folder, R.string.cancel_thing_folder_private) {
                if (mThingManager!!.updateFolderPrivate(folder, false, reload = false)) {
                    refreshHomeAfterFolderUpdated()
                }
            }
            return false
        }
        if (mThingManager!!.updateFolderPrivate(folder, !folder.isPrivate, reload = false)) {
            refreshHomeAfterFolderUpdated()
            return true
        }
        return false
    }

    private fun hasPrivatePassword(): Boolean {
        val sp: SharedPreferences = getSharedPreferences(
            Def.Meta.PREFERENCES_NAME,
            MODE_PRIVATE
        )
        return sp.getString(Def.Meta.KEY_PRIVATE_PASSWORD, null) != null
    }

    private fun warnNoPasswordForPrivateFolder(folder: ThingFolder) {
        val adf = AlertDialogFragment()
        adf.setShowCancel(false)
        adf.setTitleBackground(folder.getBackground())
        adf.setConfirmBackground(folder.getBackground())
        adf.setTitle(HomeActionWordingHelper.noPasswordTitle(this))
        adf.setContent(getString(R.string.warning_should_set_password_first))
        adf.show(supportFragmentManager, AlertDialogFragment.TAG)
    }

    private fun showMoveThingFolderDialog(folder: ThingFolder) {
        val dialog = MoveToThingFolderDialogFragment()
        // 单个文件夹（"移动当前文件夹"或单选 1 个文件夹）用该文件夹自身的颜色。
        dialog.setAccentBackground(
            folder.getBackground() ?: ThingBackground.pure(folder.getColor())
        )
        dialog.setHasAnyFolder(mThingManager!!.hasAnyFolder())
        dialog.setFolders(
            mThingManager!!.getDrawerFolders(),
            folder.parentFolderId,
            getForbiddenFolderMoveTargetIds(folder)
        )
        dialog.setListener(object : MoveToThingFolderDialogFragment.Listener {
            override fun onMoveTargetConfirmed(targetFolderId: Long?) {
                moveFolderToFolderWithPrivacyCheck(folder, targetFolderId)
            }

            override fun shouldAuthenticateBeforeExpand(folder: ThingFolder): Boolean {
                return shouldAuthenticateTransientPrivateFolderExpansion(folder)
            }

            override fun onAuthenticateFolderExpand(
                folder: ThingFolder,
                onAuthenticated: () -> Unit
            ) {
                authenticateThingFolder(folder, R.string.expand_private_thing_folder) {
                    onAuthenticated()
                }
            }
        })
        dialog.show(supportFragmentManager, MoveToThingFolderDialogFragment.TAG)
    }

    private fun showMoveSelectedThingsDialog() {
        val selectedThings = mThingManager!!.getSelectedThings()
            ?.filterNotNull()
            ?.filter { it.type in Thing.NOTE..Thing.GOAL && it.state == Thing.UNDERWAY }
            ?: return
        if (selectedThings.isEmpty()) return

        val dialog = MoveToThingFolderDialogFragment()
        // 单选 1 条记事用其颜色，多选用当前文件夹色（根目录 accent 渐变）。
        dialog.setAccentBackground(selectionDialogBackground())
        dialog.setHasAnyFolder(mThingManager!!.hasAnyFolder())
        dialog.setFolders(
            mThingManager!!.getDrawerFolders(),
            getCommonSelectedThingsFolderId(selectedThings)
        )
        dialog.setListener(object : MoveToThingFolderDialogFragment.Listener {
            override fun onMoveTargetConfirmed(targetFolderId: Long?) {
                moveSelectedThingsToFolderWithPrivacyCheck(selectedThings, targetFolderId)
            }

            override fun shouldAuthenticateBeforeExpand(folder: ThingFolder): Boolean {
                return shouldAuthenticateTransientPrivateFolderExpansion(folder)
            }

            override fun onAuthenticateFolderExpand(
                folder: ThingFolder,
                onAuthenticated: () -> Unit
            ) {
                authenticateThingFolder(folder, R.string.expand_private_thing_folder) {
                    onAuthenticated()
                }
            }
        })
        dialog.show(supportFragmentManager, MoveToThingFolderDialogFragment.TAG)
    }

    private fun getForbiddenFolderMoveTargetIds(folder: ThingFolder): Set<Long> {
        val forbidden = HashSet<Long>()
        forbidden.add(folder.id)
        for (candidate in mThingManager!!.getDrawerFolders()) {
            if (mThingManager!!.isFolderDescendantOf(candidate.id, folder.id)) {
                forbidden.add(candidate.id)
            }
        }
        return forbidden
    }

    private fun getCommonSelectedThingsFolderId(things: List<Thing>): Long? {
        return getCommonSelectedMoveSourceFolderId(things, emptyList())
    }

    private fun getCommonSelectedMoveSourceFolderId(
        things: List<Thing>,
        folders: List<ThingFolder>
    ): Long? {
        val sourceFolderIds = ArrayList<Long?>()
        for (thing in things) {
            sourceFolderIds.add(thing.folderId)
        }
        for (folder in folders) {
            sourceFolderIds.add(folder.parentFolderId)
        }
        if (sourceFolderIds.isEmpty()) {
            return mThingManager!!.getProjection().currentFolderId
        }
        val firstFolderId = sourceFolderIds.first()
        for (folderId in sourceFolderIds) {
            if (folderId != firstFolderId) {
                return mThingManager!!.getProjection().currentFolderId
            }
        }
        return firstFolderId
    }

    private fun moveFolderToFolderWithPrivacyCheck(
        folder: ThingFolder,
        targetFolderId: Long?
    ) {
        if (folder.parentFolderId == targetFolderId) return
        val moveFolder = {
            moveEntriesToFolderWithVisualUpdate(
                listOf(folderMenuMoveSource(folder)),
                targetFolderId
            ) {
                mThingManager!!.moveFolderIntoFolder(folder, targetFolderId, reload = false)
            }
        }
        authenticatePrivateMoveIfNeeded(
            needsFolderMovePrivacyAuthentication(folder, targetFolderId),
            getFolderMovePrivacyBackground(folder, targetFolderId),
            foldersToAuthenticate = listOf(folder.id, targetFolderId),
            onAuthenticated = moveFolder
        )
    }

    private fun moveSelectedThingsToFolderWithPrivacyCheck(
        selectedThings: List<Thing>,
        targetFolderId: Long?
    ) {
        authenticatePrivateMoveIfNeeded(
            needsSelectedThingsMovePrivacyAuthentication(selectedThings, targetFolderId),
            getSelectedThingsMovePrivacyBackground(selectedThings, targetFolderId),
            foldersToAuthenticate = selectedThings.map { it.folderId } + targetFolderId,
            thingsToAuthenticate = selectedThings.map { it.id }
        ) {
            moveSelectedThingsToFolder(selectedThings, targetFolderId)
        }
    }

    private fun needsFolderMovePrivacyAuthentication(
        folder: ThingFolder,
        targetFolderId: Long?
    ): Boolean {
        val sourceNeedsAuthentication =
            mThingManager!!.isFolderEffectivelyPrivate(folder.id) &&
                !mThingManager!!.isFolderPrivacyAuthenticated(folder.id)
        val targetNeedsAuthentication =
            mThingManager!!.isFolderEffectivelyPrivate(targetFolderId) &&
                !mThingManager!!.isFolderPrivacyAuthenticated(targetFolderId)
        return sourceNeedsAuthentication || targetNeedsAuthentication
    }

    private fun needsSelectedThingsMovePrivacyAuthentication(
        selectedThings: List<Thing>,
        targetFolderId: Long?
    ): Boolean {
        // 逐条复用单条移动的鉴权口径，保证批量与单条、拖拽、右滑、文件夹移动完全一致、不漂移。
        return selectedThings.any { needsThingMovePrivacyAuthentication(it, targetFolderId) }
    }

    private fun needsThingMovePrivacyAuthentication(
        thing: Thing,
        targetFolderId: Long?
    ): Boolean {
        if (thing.folderId == targetFolderId) return false
        // 与右滑 / 文件夹移动口径对称（访问即信任）：记事自身私密、或其所在源文件夹有效私密，且记事
        // 自身与所在文件夹本会话均未认证时，才要求验证；移入 / 移出已认证的私密文件夹、或已单独认证
        // 过的私密记事免重复验证。此前漏了 thing.isPrivate()（记事自身私密），导致把"自身私密、却处
        // 于非私密文件夹"的记事移走时不鉴权，与私密文件夹移动会鉴权的行为不对称。
        val sourceNeedsAuth = (thing.isPrivate() ||
                mThingManager!!.isFolderEffectivelyPrivate(thing.folderId)) &&
                !mThingManager!!.isFolderPrivacyAuthenticated(thing.folderId) &&
                !mThingManager!!.isThingPrivacyAuthenticated(thing.id)
        val targetNeedsAuth = mThingManager!!.isFolderEffectivelyPrivate(targetFolderId) &&
                !mThingManager!!.isFolderPrivacyAuthenticated(targetFolderId)
        return sourceNeedsAuth || targetNeedsAuth
    }

    private fun getFolderMovePrivacyBackground(
        folder: ThingFolder,
        targetFolderId: Long?
    ): ThingBackground? {
        val targetFolder = targetFolderId?.let { mThingManager!!.getFolderById(it) }
        if (targetFolder != null && mThingManager!!.isFolderEffectivelyPrivate(targetFolder.id)) {
            return targetFolder.getBackground()
        }
        return folder.getBackground()
    }

    private fun getSelectedThingsMovePrivacyBackground(
        selectedThings: List<Thing>,
        targetFolderId: Long?
    ): ThingBackground? {
        val targetFolder = targetFolderId?.let { mThingManager!!.getFolderById(it) }
        if (targetFolder != null && mThingManager!!.isFolderEffectivelyPrivate(targetFolder.id)) {
            return targetFolder.getBackground()
        }
        return selectedThings.firstOrNull { it.isPrivate() }?.getBackground()
            ?: selectedThings.firstOrNull()?.getBackground()
    }

    private fun getThingMovePrivacyBackground(
        thing: Thing,
        targetFolderId: Long?
    ): ThingBackground? {
        val targetFolder = targetFolderId?.let { mThingManager!!.getFolderById(it) }
        if (targetFolder != null && mThingManager!!.isFolderEffectivelyPrivate(targetFolder.id)) {
            return targetFolder.getBackground()
        }
        return thing.getBackground()
    }

    private fun authenticatePrivateMoveIfNeeded(
        needsAuthentication: Boolean,
        background: ThingBackground?,
        foldersToAuthenticate: List<Long?> = emptyList(),
        thingsToAuthenticate: List<Long> = emptyList(),
        onCancelled: () -> Unit = {},
        onAuthenticated: () -> Unit
    ) {
        if (!needsAuthentication) {
            onAuthenticated()
            return
        }
        val sp: SharedPreferences = getSharedPreferences(
            Def.Meta.PREFERENCES_NAME,
            MODE_PRIVATE
        )
        val cp: String? = sp.getString(Def.Meta.KEY_PRIVATE_PASSWORD, null)
        AuthenticationHelper.authenticate(
            this,
            background ?: App.defaultAccentBackground,
            getString(R.string.move_private_thing_or_folder),
            cp,
            object : AuthenticationHelper.AuthenticationCallback {
                override fun onAuthenticated() {
                    // 访问即信任：鉴权一次即把本次移动涉及的私密源/目标文件夹标记为本会话已认证，移入
                    // 私密文件夹后其卡片即揭示、再移别的记事免重复验证（markFolderPrivacyAuthenticated
                    // 对非私密 id 无副作用，可安全传入全部源/目标）。
                    foldersToAuthenticate.forEach { id ->
                        id?.let { mThingManager!!.markFolderPrivacyAuthenticated(it) }
                    }
                    // 同理标记本次移动的私密记事为本会话已认证——与右滑 / 打开详情认证后 mark 对称：移动
                    // 验过身后再点开 / 右滑 / 再移动同一记事免二次验证、卡片揭示（对非私密 id 无副作用）。
                    thingsToAuthenticate.forEach { mThingManager!!.markThingPrivacyAuthenticated(it) }
                    onAuthenticated()
                }

                override fun onCancel() {
                    // 拖拽场景：鉴权取消必须回调（onCancelled → onCommitted(false)）退出拖拽视觉态，否则
                    // 列表会停在“移动模式遗留的浅色态、不可选”——commitFolderDrop 的 finishIfReady 因
                    // committed 一直为 null 而永不复位。非拖拽场景默认空，无副作用。
                    onCancelled()
                }
            }
        )
    }

    private fun moveSelectedThingsToFolder(
        selectedThings: List<Thing>,
        folderId: Long?
    ) {
        val moveSources = selectedThings
            .filter { it.folderId != folderId }
            .map { folderMenuMoveSource(it) }
        moveEntriesToFolderWithVisualUpdate(
            moveSources,
            folderId
        ) {
            mThingManager!!.moveSelectedThingsIntoFolder(folderId, reload = false)
        }
    }

    private enum class FolderMenuMoveSourceKind {
        THING,
        FOLDER
    }

    private data class FolderMenuMoveSource(
        val kind: FolderMenuMoveSourceKind,
        val id: Long
    )

    private fun folderMenuMoveSource(thing: Thing): FolderMenuMoveSource {
        return FolderMenuMoveSource(
            FolderMenuMoveSourceKind.THING,
            thing.id
        )
    }

    private fun folderMenuMoveSource(folder: ThingFolder): FolderMenuMoveSource {
        return FolderMenuMoveSource(
            FolderMenuMoveSourceKind.FOLDER,
            folder.id
        )
    }

    private fun getFolderMenuMoveSourceOldPosition(
        source: FolderMenuMoveSource
    ): Int {
        return when (source.kind) {
            FolderMenuMoveSourceKind.THING ->
                mThingManager!!.getListPositionForThingId(source.id)
            FolderMenuMoveSourceKind.FOLDER ->
                mThingManager!!.getListPositionForFolderId(source.id)
        }
    }

    private fun moveEntriesToFolderWithVisualUpdate(
        movedSources: List<FolderMenuMoveSource>,
        targetFolderId: Long?,
        moveOperation: () -> Boolean
    ) {
        dismissSnackbars()
        finishNewItemShiningBorderAnimationIfNeeded()

        val oldItemCount = mAdapter!!.getItemCount()
        val sourceOldPositions = movedSources
            .map { getFolderMenuMoveSourceOldPosition(it) }
            .filter { it > 0 }
            .distinct()
            .sortedDescending()
        val visibleSourceOldPositions = sourceOldPositions
            .filter { isThingListPositionVisible(it) }
        val targetOldPosition = targetFolderId?.let { getVisibleFolderPosition(it) } ?: -1
        val targetViewportRect = getThingListVisibleViewportRect()
        val targetInitialRect = targetFolderId?.let {
            getVisibleFolderTargetRect(it, targetViewportRect)
        }
        val visuals = if (targetInitialRect != null) {
            sourceOldPositions.mapNotNull {
                captureFolderMenuMoveVisual(
                    it,
                    targetInitialRect
                )
            }
        } else {
            emptyList()
        }

        val changed = moveOperation()
        mModeManager!!.finishCurrentModeWithoutListRefresh()
        if (!changed) {
            restoreFolderMenuMoveVisualsImmediately(visuals)
            refreshHomeAfterFolderUpdated()
            return
        }
        loadThingsForCurrentSearchState()

        val newItemCount = mAdapter!!.getItemCount()
        val targetNewPosition = targetFolderId?.let { getVisibleFolderPosition(it) } ?: -1
        val removedCount = sourceOldPositions.size
        val itemCountMatchesTargetedRemoval = newItemCount == oldItemCount - removedCount
        val targetDidNotNewlyAppear = targetNewPosition <= 0 || targetOldPosition > 0
        val hasVisibleMoveChange =
            visibleSourceOldPositions.isNotEmpty() || targetInitialRect != null
        val canUseTargetedNotify =
            itemCountMatchesTargetedRemoval && targetDidNotNewlyAppear && hasVisibleMoveChange

        mAdapter!!.setShouldThingsAnimWhenAppearing(false)
        if (canUseTargetedNotify) {
            for (oldListPosition in sourceOldPositions) {
                mAdapter!!.notifyItemRemoved(oldListPosition)
            }
            if (targetNewPosition > 0) {
                mAdapter!!.notifyItemChanged(targetNewPosition)
            }
            afterFolderMenuMoveDataChanged()
            playFolderMenuMoveVisualsThenRebind(visuals)
        } else {
            mAdapter!!.notifyDataSetChanged()
            afterFolderMenuMoveDataChanged()
            playFolderMenuMoveVisualsThenRebind(visuals)
        }
    }

    private fun afterFolderMenuMoveDataChanged() {
        if (App.isSearching) {
            updateEmptyStateForCurrentSearchState()
        } else {
            markOperationEmptyStateIfCurrentProjectionEmpty()
        }
        refreshActivitySurfaceAndHeader()
        mDrawerHeader!!.updateTexts()
        updateDrawerFolderItems()
        invalidateOptionsMenu()
        AppWidgetHelper.updateAllThingsListAppWidgets(mApp)
    }

    private fun playFolderMenuMoveVisualsThenRebind(
        visuals: List<FolderDropCommitVisual>
    ) {
        if (visuals.isEmpty()) {
            rebindHomeListAfterFolderMenuMove()
            return
        }
        mRecyclerView!!.postOnAnimation {
            playFolderMenuMoveVisuals(visuals) {
                rebindHomeListAfterFolderMenuMove()
            }
        }
    }

    private fun rebindHomeListAfterFolderMenuMove() {
        runWhenThingListCanUpdate(
            "folder-menu-move-rebind",
            waitForItemAnimations = true
        ) {
            mAdapter!!.setShouldThingsAnimWhenAppearing(false)
            mAdapter!!.notifyDataSetChanged()
        }
    }

    private fun startDraggingThingFolder(folder: ThingFolder) {
        val listPosition = mThingManager!!.getThingListEntries()
            ?.indexOfFirst { it is ThingListEntry.FolderEntry && it.folder.id == folder.id }
            ?: -1
        if (listPosition <= 0) return
        mDrawerLayout!!.setDrawerLockMode(DrawerLayout.LOCK_MODE_LOCKED_CLOSED)
        mModeManager!!.toMovingMode(listPosition)
        mRecyclerView!!.postDelayed({
            val holder = mRecyclerView!!.findViewHolderForAdapterPosition(listPosition)
            if (holder != null) {
                val location = IntArray(2)
                holder.itemView.getLocationOnScreen(location)
                val started = mOverlayDragController?.start(
                    listPosition,
                    holder,
                    location[0] + holder.itemView.width / 2f,
                    location[1] + holder.itemView.height / 2f
                ) == true
                if (!started) {
                    mModeManager!!.backNormalMode(listPosition)
                }
            } else {
                mModeManager!!.backNormalMode(listPosition)
            }
        }, 160)
    }

    private fun shouldPermanentlyDeleteFolder(folder: ThingFolder): Boolean {
        return folder.isDeleted() || mApp!!.getStatus() == Def.ThingStatus.DELETED
    }

    private fun showDeleteThingFolderDialogForCurrentState(folder: ThingFolder) {
        if (shouldPermanentlyDeleteFolder(folder)) {
            showDeleteThingFolderForeverDialog(
                folder,
                HomeActionWordingHelper.StructuralTarget.CURRENT_FOLDER
            )
        } else {
            confirmTrashFolderContent(folder)
        }
    }

    /**
     * Recursively finish every underway Thing (all types) in the given scope.
     * [folder] = null means the home root ("全部完成"); a folder means that
     * folder's whole subtree. Shows a confirmation, then the habit/goal
     * three-action dialog when the set contains habits or goals.
     */
    private fun confirmFinishAllThingsInScope(
        folder: ThingFolder?
    ) {
        val (things, excludesDoing) = excludeDoingFrom(
            mThingManager!!.getUnderwayThingsInScope(
                folder,
                currentSearchKeywordForScope(),
                currentSearchColorForScope()
            )
        )
        val background = folder?.getBackground() ?: App.defaultAccentBackground
        if (things.isEmpty()) {
            Toast.makeText(this, R.string.no_underway_things_to_finish, Toast.LENGTH_SHORT).show()
            return
        }
        val wording = stateActionWordingForScope(
            Def.ThingStatus.UNDERWAY,
            Thing.FINISHED,
            folder,
            things,
            excludesDoing
        )
        val adf = AlertDialogFragment()
        adf.setTitleBackground(background)
        adf.setConfirmBackground(background)
        adf.setTitle(wording.dialogTitle)
        adf.setContent(wording.dialogBody)
        adf.setConfirmText(wording.confirmText)
        adf.setConfirmListener(object : AlertDialogFragment.ConfirmListener {
            override fun onConfirm() {
                if (things.any { Thing.isImportantType(it.type) }) {
                    showFinishScopeHabitGoalDialog(things, background)
                } else {
                    applyFinishScope(things)
                }
            }
        })
        adf.show(supportFragmentManager, AlertDialogFragment.TAG)
    }

    private fun showFinishScopeHabitGoalDialog(
        things: List<Thing>, background: ThingBackground,
        apply: (List<Thing>) -> Unit = { applyFinishScope(it) }
    ) {
        val df = ThreeActionsAlertDialogFragment()
        df.setTitleBackground(background)
        df.setContinueBackground(background)
        df.setTitle(getString(R.string.alert_continue))
        df.setContent(getString(R.string.alert_find_habit_goal))
        df.setFirstAction(getString(R.string.continue_get_rid_of_habit_goal))
        df.setSecondAction(getString(R.string.continue_for_alert))
        df.setOnClickListener(object : ThreeActionsAlertDialogFragment.OnClickListener {
            override fun onFirstClicked() {
                apply(things.filter { !Thing.isImportantType(it.type) })
            }

            override fun onSecondClicked() {
                apply(things)
            }

            override fun onThirdClicked() {
                // Cancelled: leave everything as is.
            }
        })
        df.show(supportFragmentManager, ThreeActionsAlertDialogFragment.TAG)
    }

    private fun applyFinishScope(things: List<Thing>) {
        applyUnionStateChange(things, mApp!!.getStatus(), Thing.FINISHED)
    }

    private fun refreshHomeAfterScopeStateChange() {
        exitSelectingModeIfNeeded()
        clearOperationEmptyState()
        mAdapter!!.setShouldThingsAnimWhenAppearing(false)
        loadThingsForCurrentSearchState()
        mAdapter!!.notifyDataSetChanged()
        updateEmptyStateForCurrentSearchState()
        refreshActivitySurfaceAndHeader()
        mDrawerHeader!!.updateTexts()
        invalidateOptionsMenu()
        AppWidgetHelper.updateAllThingsListAppWidgets(this@ThingsActivity)
    }

    /** Recursively restore a folder's finished Things to underway (Finished view). */
    private fun confirmUnfinishAllThingsInScope(
        folder: ThingFolder?
    ) {
        val things = mThingManager!!.getFinishedThingsInScope(
            folder,
            currentSearchKeywordForScope(),
            currentSearchColorForScope()
        )
        val background = folder?.getBackground() ?: App.defaultAccentBackground
        if (things.isEmpty()) {
            Toast.makeText(this, R.string.no_finished_things_to_restore, Toast.LENGTH_SHORT).show()
            return
        }
        val wording = stateActionWordingForScope(
            Def.ThingStatus.FINISHED,
            Thing.UNDERWAY,
            folder,
            things
        )
        val adf = AlertDialogFragment()
        adf.setTitleBackground(background)
        adf.setConfirmBackground(background)
        adf.setTitle(wording.dialogTitle)
        adf.setContent(wording.dialogBody)
        adf.setConfirmText(wording.confirmText)
        adf.setConfirmListener(object : AlertDialogFragment.ConfirmListener {
            override fun onConfirm() {
                applyUnionStateChange(things, Def.ThingStatus.FINISHED, Thing.UNDERWAY)
            }
        })
        adf.show(supportFragmentManager, AlertDialogFragment.TAG)
    }

    /** Recursively restore a folder's trashed Things to their pre-trash state (recycle bin). */
    private fun confirmRestoreTrashedThingsInScope(
        folder: ThingFolder?
    ) {
        val things = mThingManager!!.getTrashedThingsInScope(
            folder,
            currentSearchKeywordForScope(),
            currentSearchColorForScope()
        )
        val background = folder?.getBackground() ?: App.defaultAccentBackground
        if (things.isEmpty()) {
            Toast.makeText(this, R.string.no_trashed_things_to_restore, Toast.LENGTH_SHORT).show()
            return
        }
        val wording = stateActionWordingForScope(
            Def.ThingStatus.DELETED,
            Thing.UNDERWAY,
            folder,
            things
        )
        val adf = AlertDialogFragment()
        adf.setTitleBackground(background)
        adf.setConfirmBackground(background)
        adf.setTitle(wording.dialogTitle)
        adf.setContent(wording.dialogBody)
        adf.setConfirmText(wording.confirmText)
        adf.setConfirmListener(object : AlertDialogFragment.ConfirmListener {
            override fun onConfirm() {
                applyUnionStateChange(things, Def.ThingStatus.DELETED, Thing.UNDERWAY)
            }
        })
        adf.show(supportFragmentManager, AlertDialogFragment.TAG)
    }

    /**
     * Finished view toolbar "全部删除": recursively move every finished Thing in the
     * current scope (the current folder's whole subtree, or the entire tree at
     * root) to the recycle bin. All types, with a confirmation and filter reminder.
     */
    private fun confirmTrashAllFinishedInScope(
        folder: ThingFolder?
    ) {
        val things = mThingManager!!.getFinishedThingsInScope(
            folder,
            currentSearchKeywordForScope(),
            currentSearchColorForScope()
        )
        val background = folder?.getBackground() ?: App.defaultAccentBackground
        if (things.isEmpty()) {
            Toast.makeText(this, R.string.no_finished_things_to_delete, Toast.LENGTH_SHORT).show()
            return
        }
        val wording = stateActionWordingForScope(
            Def.ThingStatus.FINISHED,
            Thing.DELETED,
            folder,
            things
        )
        val adf = AlertDialogFragment()
        adf.setTitleBackground(background)
        adf.setConfirmBackground(background)
        adf.setTitle(wording.dialogTitle)
        adf.setContent(wording.dialogBody)
        adf.setConfirmText(wording.confirmText)
        adf.setConfirmListener(object : AlertDialogFragment.ConfirmListener {
            override fun onConfirm() {
                applyUnionStateChange(things, Def.ThingStatus.FINISHED, Thing.DELETED)
            }
        })
        adf.show(supportFragmentManager, AlertDialogFragment.TAG)
    }

    /**
     * "全部永久删除" (toolbar) / "永久删除文件夹中所有记事" (long-press a folder):
     * recursively delete forever every trashed Thing in the current scope. A content
     * op that follows the active type filter — it only touches what is in the recycle
     * bin, never the folder's Things in other status views. [titleRes] adapts the
     * label to the entry point.
     */
    private fun confirmDeleteForeverAllInScope(
        folder: ThingFolder?
    ) {
        val things = mThingManager!!.getTrashedThingsInScope(
            folder,
            currentSearchKeywordForScope(),
            currentSearchColorForScope()
        )
        val background = folder?.getBackground() ?: App.defaultAccentBackground
        if (things.isEmpty()) {
            Toast.makeText(
                this, R.string.no_trashed_things_to_delete_forever, Toast.LENGTH_SHORT
            ).show()
            return
        }
        val wording = stateActionWordingForScope(
            Def.ThingStatus.DELETED,
            Thing.DELETED_FOREVER,
            folder,
            things
        )
        val adf = AlertDialogFragment()
        adf.setTitleBackground(background)
        adf.setConfirmBackground(background)
        adf.setTitle(wording.dialogTitle)
        adf.setContent(wording.dialogBody)
        adf.setConfirmText(wording.confirmText)
        adf.setConfirmListener(object : AlertDialogFragment.ConfirmListener {
            override fun onConfirm() {
                applyUnionStateChange(things, Def.ThingStatus.DELETED, Thing.DELETED_FOREVER)
            }
        })
        adf.show(supportFragmentManager, AlertDialogFragment.TAG)
    }

    /**
     * "（含所有子文件夹中的记事）" when the affected Things actually reach into a
     * subfolder of the scope, otherwise "". [folder] is the scope root (null = the
     * home root); a Thing is "in a subfolder" when its folderId differs from it.
     */
    private fun stateActionTargetForScope(folder: ThingFolder?): HomeActionWordingHelper.StateTarget {
        return if (folder == null) {
            HomeActionWordingHelper.StateTarget.ROOT
        } else {
            HomeActionWordingHelper.StateTarget.CURRENT_FOLDER
        }
    }

    private fun includesSubfolders(folder: ThingFolder?, things: List<Thing>): Boolean {
        val rootId = folder?.id
        return things.any { it.folderId != rootId }
    }

    private fun stateActionWordingForScope(
        status: Int,
        stateAfter: Int,
        folder: ThingFolder?,
        things: List<Thing>,
        excludesDoing: Boolean = false
    ): HomeActionWordingHelper.ActionWording {
        return HomeActionWordingHelper.stateActionWording(
            this,
            status,
            stateAfter,
            stateActionTargetForScope(folder),
            things.size,
            includesSubfolders(folder, things),
            mThingManager!!.getActiveTypeFilterMask(),
            excludesDoing,
            searchScoped = App.isSearching
        )
    }

    private fun folderImpactPhrase(folders: Int, things: Int): String {
        return LocalizedText.folderImpact(this, folders, things)
    }

    private fun statusNameRes(status: Int): Int = when (status) {
        Def.ThingStatus.FINISHED -> R.string.finished
        Def.ThingStatus.DELETED -> R.string.thing_status_deleted
        else -> R.string.underway
    }

    private fun hiddenScopeClauseForStructural(
        affected: List<Thing>,
        considerStatus: Boolean = true
    ): String? {
        val mask = mThingManager!!.getActiveTypeFilterMask()
        val typeTitle = ThingWidgetInfo.getTypeFilterTitle(this, mask)
        val normalizedMask = ThingWidgetInfo.normalizedTypeFilterMask(mask)
        val hasOtherType = typeTitle != null && affected.any {
            ThingWidgetInfo.normalizedTypeFilterMask(
                ThingWidgetInfo.typeFilterMaskForThingType(it.type)
            ) and normalizedMask == 0
        }
        val currentStatus = mApp!!.getStatus()
        val hasOtherStatus = considerStatus && affected.any {
            Thing.getStatusForState(it.state) != currentStatus
        }
        val hasSearchScope = App.isSearching
        if (!hasOtherStatus && !hasOtherType && !hasSearchScope) return null
        val statusName = getString(statusNameRes(currentStatus))
        return when {
            hasOtherStatus && hasOtherType && hasSearchScope ->
                getString(R.string.folder_op_scope_status_type_search, statusName, typeTitle)
            hasOtherStatus && hasOtherType ->
                getString(R.string.folder_op_scope_both, statusName, typeTitle)
            hasOtherStatus && hasSearchScope ->
                getString(R.string.folder_op_scope_status_search, statusName)
            hasOtherStatus ->
                getString(R.string.folder_op_scope_status, statusName)
            hasOtherType && hasSearchScope ->
                getString(R.string.folder_op_scope_type_filter_search, typeTitle)
            else ->
                if (hasOtherType) {
                    getString(R.string.folder_op_scope_type, typeTitle)
                } else {
                    getString(R.string.folder_op_scope_search)
                }
        }
    }

    private fun showDissolveThingFolderDialog(
        folder: ThingFolder,
        target: HomeActionWordingHelper.StructuralTarget =
            HomeActionWordingHelper.StructuralTarget.SELECTED_FOLDER
    ) {
        val affected = mThingManager!!.getAllDescendantThings(folder)
        val subfolderCount = mThingManager!!.countDescendantFolders(folder)
        val thingCount = mThingManager!!.countAllDescendantThings(folder)
        val wording = HomeActionWordingHelper.structuralActionWording(
            this,
            HomeActionWordingHelper.StructuralAction.DISSOLVE_FOLDER,
            target,
            folderImpactPhrase(subfolderCount, thingCount),
            hiddenScopeClauseForStructural(
                affected,
                considerStatus = mApp!!.getStatus() != Def.ThingStatus.DELETED
            ),
            impactIsEmpty = subfolderCount == 0 && thingCount == 0
        )
        val adf = AlertDialogFragment()
        adf.setTitleBackground(folder.getBackground())
        adf.setConfirmBackground(folder.getBackground())
        adf.setTitle(wording.dialogTitle)
        adf.setContent(wording.dialogBody)
        adf.setConfirmText(wording.confirmText)
        adf.setConfirmListener(object : AlertDialogFragment.ConfirmListener {
            override fun onConfirm() {
                if (mThingManager!!.dissolveFolder(folder)) {
                    exitSelectingModeIfNeeded()
                    refreshHomeAfterFolderUpdated()
                    AppWidgetHelper.updateAllThingsListAppWidgets(this@ThingsActivity)
                }
            }
        })
        adf.show(supportFragmentManager, AlertDialogFragment.TAG)
    }

    /**
     * "删除文件夹中所有记事": in the pure-skeleton model, deleting a folder trashes its
     * content rather than the container. Recursively moves the folder's non-deleted
     * Things (matching the active type filter) to the recycle bin; the folder itself
     * stays in place and naturally drops out of the non-deleted views once it has no
     * matching Things.
     */
    private fun confirmTrashFolderContent(folder: ThingFolder) {
        // Underway view: delete only the folder's underway Things (matching what is
        // visible here); finished Things are deleted from the Finished view instead.
        val things = mThingManager!!.getUnderwayThingsInScope(
            folder,
            currentSearchKeywordForScope(),
            currentSearchColorForScope()
        )
        if (things.isEmpty()) {
            Toast.makeText(this, R.string.no_things_to_delete_in_folder, Toast.LENGTH_SHORT).show()
            return
        }
        val wording = stateActionWordingForScope(
            Def.ThingStatus.UNDERWAY,
            Thing.DELETED,
            folder,
            things
        )
        val adf = AlertDialogFragment()
        adf.setTitleBackground(folder.getBackground())
        adf.setConfirmBackground(folder.getBackground())
        adf.setTitle(wording.dialogTitle)
        adf.setContent(wording.dialogBody)
        adf.setConfirmText(wording.confirmText)
        adf.setConfirmListener(object : AlertDialogFragment.ConfirmListener {
            override fun onConfirm() {
                mThingManager!!.trashThingsPreservingState(things, reload = false)
                refreshHomeAfterScopeStateChange()
            }
        })
        adf.show(supportFragmentManager, AlertDialogFragment.TAG)
    }

    private fun showDeleteThingFolderForeverDialog(
        folder: ThingFolder,
        target: HomeActionWordingHelper.StructuralTarget =
            HomeActionWordingHelper.StructuralTarget.SELECTED_FOLDER
    ) {
        val affected = mThingManager!!.getAllDescendantThings(folder)
        val subfolderCount = mThingManager!!.countDescendantFolders(folder)
        val thingCount = mThingManager!!.countAllDescendantThings(folder)
        val wording = HomeActionWordingHelper.structuralActionWording(
            this,
            HomeActionWordingHelper.StructuralAction.DELETE_FOLDER_FOREVER,
            target,
            folderImpactPhrase(subfolderCount, thingCount),
            hiddenScopeClauseForStructural(affected, considerStatus = true),
            impactIsEmpty = subfolderCount == 0 && thingCount == 0
        )
        val adf = AlertDialogFragment()
        adf.setTitleBackground(folder.getBackground())
        adf.setConfirmBackground(folder.getBackground())
        adf.setTitle(wording.dialogTitle)
        adf.setContent(wording.dialogBody)
        adf.setConfirmText(wording.confirmText)
        adf.setConfirmListener(object : AlertDialogFragment.ConfirmListener {
            override fun onConfirm() {
                // 确定后、执行前鉴权（问题8）：私密文件夹才弹验证（当前文件夹等已认证场景自动豁免）。
                authenticateSelectedStateChangePrivacyIfNeeded(emptyList(), listOf(folder)) {
                    if (mModeManager!!.getCurrentMode() == ModeManager.SELECTING) {
                        animateHomeListRemoval { mThingManager!!.deleteFolderForever(folder) }
                    } else if (mThingManager!!.deleteFolderForever(folder)) {
                        refreshHomeAfterFolderUpdated()
                        AppWidgetHelper.updateAllThingsListAppWidgets(this@ThingsActivity)
                    }
                }
            }
        })
        adf.show(supportFragmentManager, AlertDialogFragment.TAG)
    }

    private fun exitSelectingModeIfNeeded() {
        if (mModeManager!!.getCurrentMode() == ModeManager.SELECTING) {
            mModeManager!!.backNormalMode(0)
        }
    }

    private fun showRenameThingFolderDialog(folder: ThingFolder) {
        showThingFolderNameDialog(
            folder,
            R.string.rename_thing_folder,
            folder.title.ifEmpty { getString(R.string.default_thing_folder_name) },
            object : ThingFolderNameDialogFragment.Listener {
                override fun onThingFolderNameConfirmed(title: String) {
                    if (mThingManager!!.renameFolder(folder, title)) {
                        refreshHomeAfterFolderUpdated()
                    }
                }

                override fun onThingFolderNameCanceled() { }
            }
        )
    }

    private fun showCreateThingFolderNameDialog(createdDrop: CreatedThingFolderDrop) {
        showThingFolderNameDialog(
            createdDrop.folder,
            R.string.create_thing_folder_title,
            createdDrop.folder.title.ifEmpty { getString(R.string.default_thing_folder_name) },
            object : ThingFolderNameDialogFragment.Listener {
                override fun onThingFolderNameConfirmed(title: String) {
                    if (mThingManager!!.renameFolder(createdDrop.folder, title)) {
                        refreshHomeAfterFolderUpdated()
                    }
                }

                override fun onThingFolderNameCanceled() {
                    cancelCreatedThingFolderDrop(createdDrop)
                }
            }
        )
    }

    private fun showThingFolderNameDialog(
        folder: ThingFolder,
        @StringRes titleRes: Int,
        initialTitle: String,
        listener: ThingFolderNameDialogFragment.Listener
    ) {
        val dialog = ThingFolderNameDialogFragment()
        dialog.setTitleRes(titleRes)
        dialog.setInitialTitle(initialTitle)
        dialog.setAccentBackground(folder.getBackground())
        dialog.setListener(listener)
        dialog.show(supportFragmentManager, ThingFolderNameDialogFragment.TAG)
    }

    private fun cancelCreatedThingFolderDrop(createdDrop: CreatedThingFolderDrop) {
        val canceled = mThingManager!!.cancelCreatedFolder(
            createdDrop.folder,
            longArrayOf(createdDrop.sourceThingId, createdDrop.targetThingId),
            arrayOf(createdDrop.sourceParentFolderId, createdDrop.targetParentFolderId),
            longArrayOf(createdDrop.sourceLocation, createdDrop.targetLocation)
        )
        if (canceled) {
            refreshHomeAfterFolderCreationCanceled()
        }
    }

    private fun refreshHomeAfterFolderCreationCanceled() {
        mAdapter!!.setShouldThingsAnimWhenAppearing(false)
        loadThingsForCurrentSearchState()
        mAdapter!!.notifyDataSetChanged()
        updateEmptyStateForCurrentSearchState()
        updateHomeAfterFolderDropCommitted()
    }

    private fun refreshHomeAfterFolderUpdated() {
        mAdapter!!.setShouldThingsAnimWhenAppearing(false)
        loadThingsForCurrentSearchState()
        mAdapter!!.notifyDataSetChanged()
        if (App.isSearching) {
            updateEmptyStateForCurrentSearchState()
        } else {
            markOperationEmptyStateIfCurrentProjectionEmpty()
        }
        refreshActivitySurfaceAndHeader()
        mDrawerHeader!!.updateTexts()
        updateDrawerFolderItems()
        invalidateOptionsMenu()
    }

    private fun commitMoveThingIntoFolderDrop(
        sourceThingId: Long,
        targetFolderId: Long,
        onCommitted: (Boolean) -> Unit
    ) {
        val sourceThing = mThingManager!!.getThingById(sourceThingId) ?: run {
            onCommitted(false)
            return
        }
        val targetEntry = getVisibleFolderEntry(targetFolderId) ?: run {
            onCommitted(false)
            return
        }
        if (!canMoveThingIntoExistingFolderWith(sourceThing, targetEntry)) {
            onCommitted(false)
            return
        }
        val sourceOldListPosition = mThingManager!!.getListPositionForThingId(sourceThingId)
        if (sourceOldListPosition <= 0) {
            onCommitted(false)
            return
        }

        val commitMove = {
            dismissSnackbars()
            finishNewItemShiningBorderAnimationIfNeeded()
            mThingManager!!.moveThingIntoFolder(sourceThing, targetEntry.folder.id, reload = false)
            loadThingsForCurrentSearchState()
            val targetNewListPosition = getVisibleFolderPosition(targetFolderId)
            notifyFolderDropCommitted(sourceOldListPosition, targetNewListPosition)
            updateHomeAfterFolderDropCommitted()
            onCommitted(true)
        }
        authenticatePrivateMoveIfNeeded(
            needsThingMovePrivacyAuthentication(sourceThing, targetEntry.folder.id),
            getThingMovePrivacyBackground(sourceThing, targetEntry.folder.id),
            foldersToAuthenticate = listOf(sourceThing.folderId, targetEntry.folder.id),
            thingsToAuthenticate = listOf(sourceThing.id),
            onCancelled = { onCommitted(false) },
            onAuthenticated = commitMove
        )
    }

    private fun commitMoveFolderIntoFolderDrop(
        sourceFolderId: Long,
        targetFolderId: Long,
        onCommitted: (Boolean) -> Unit
    ) {
        val sourceFolder = mThingManager!!.getFolderById(sourceFolderId) ?: run {
            onCommitted(false)
            return
        }
        val targetEntry = getVisibleFolderEntry(targetFolderId) ?: run {
            onCommitted(false)
            return
        }
        if (!canMoveFolderIntoExistingFolderWith(sourceFolder, targetEntry)) {
            onCommitted(false)
            return
        }
        val sourceOldListPosition = mThingManager!!.getListPositionForFolderId(sourceFolderId)
        if (sourceOldListPosition <= 0) {
            onCommitted(false)
            return
        }

        val commitMove = {
            dismissSnackbars()
            finishNewItemShiningBorderAnimationIfNeeded()
            mThingManager!!.moveFolderIntoFolder(
                sourceFolder,
                targetEntry.folder.id,
                reload = false
            )
            loadThingsForCurrentSearchState()
            val targetNewListPosition = getVisibleFolderPosition(targetFolderId)
            notifyFolderDropCommitted(sourceOldListPosition, targetNewListPosition)
            updateHomeAfterFolderDropCommitted()
            onCommitted(true)
        }
        authenticatePrivateMoveIfNeeded(
            needsFolderMovePrivacyAuthentication(sourceFolder, targetEntry.folder.id),
            getFolderMovePrivacyBackground(sourceFolder, targetEntry.folder.id),
            foldersToAuthenticate = listOf(sourceFolder.id, targetEntry.folder.id),
            onCancelled = { onCommitted(false) },
            onAuthenticated = commitMove
        )
    }

    private fun commitCreateThingFolderDrop(
        sourceThingId: Long,
        targetThingId: Long,
        folderBackground: ThingBackground
    ): CreatedThingFolderDrop? {
        val sourceThing = mThingManager!!.getThingById(sourceThingId) ?: return null
        val targetThing = mThingManager!!.getThingById(targetThingId) ?: return null
        if (!canCreateThingFolderWith(sourceThing) || !canCreateThingFolderWith(targetThing)) {
            return null
        }
        val sourceOldListPosition = mThingManager!!.getListPositionForThingId(sourceThingId)
        if (sourceOldListPosition <= 0) return null
        val sourceParentFolderId = sourceThing.folderId
        val sourceLocation = sourceThing.location
        val targetParentFolderId = targetThing.folderId
        val targetLocation = targetThing.location

        dismissSnackbars()
        finishNewItemShiningBorderAnimationIfNeeded()
        val folder = mThingManager!!.createFolderFromThings(
            getString(R.string.default_thing_folder_name),
            sourceThing,
            targetThing,
            folderBackground,
            loadThingsNow = false
        ) ?: return null
        loadThingsForCurrentSearchState()
        val folderListPosition = getVisibleFolderPosition(folder.id)
        notifyFolderDropCommitted(sourceOldListPosition, folderListPosition)
        updateHomeAfterFolderDropCommitted()
        return CreatedThingFolderDrop(
            folder,
            sourceThingId,
            targetThingId,
            sourceParentFolderId,
            sourceLocation,
            targetParentFolderId,
            targetLocation
        )
    }

    private fun notifyFolderDropCommitted(sourceOldListPosition: Int, changedListPosition: Int) {
        mAdapter!!.setShouldThingsAnimWhenAppearing(false)
        if (App.isSearching) {
            mAdapter!!.notifyDataSetChanged()
            updateEmptyStateForCurrentSearchState()
            return
        }
        if (sourceOldListPosition > 0) {
            mAdapter!!.notifyItemRemoved(sourceOldListPosition)
            if (changedListPosition > 0) {
                mAdapter!!.notifyItemChanged(changedListPosition)
            }
        } else {
            mAdapter!!.notifyDataSetChanged()
        }
    }

    private fun runWhenThingListCanUpdate(
        reason: String,
        waitForItemAnimations: Boolean = false,
        block: () -> Unit
    ) {
        val recyclerView = mRecyclerView ?: return
        if (recyclerView.isComputingLayout ||
            recyclerView.hasPendingAdapterUpdates() ||
            recyclerView.isLayoutRequested ||
            recyclerView.scrollState != RecyclerView.SCROLL_STATE_IDLE
        ) {
            BaseThingsAdapter.logCardScaleRecoveryDebug(
                "defer-list-update reason=$reason " +
                    "computing=${recyclerView.isComputingLayout} " +
                    "pending=${recyclerView.hasPendingAdapterUpdates()} " +
                    "layoutRequested=${recyclerView.isLayoutRequested} " +
                    "scrollState=${recyclerView.scrollState}"
            )
            recyclerView.postDelayed({
                runWhenThingListCanUpdate(reason, waitForItemAnimations, block)
            }, 32L)
            return
        }
        val itemAnimator = recyclerView.itemAnimator
        if (waitForItemAnimations && itemAnimator != null && itemAnimator.isRunning) {
            BaseThingsAdapter.logCardScaleRecoveryDebug(
                "defer-list-update reason=$reason itemAnimatorRunning=true"
            )
            itemAnimator.isRunning(
                RecyclerView.ItemAnimator.ItemAnimatorFinishedListener {
                    recyclerView.post {
                        runWhenThingListCanUpdate(reason, true, block)
                    }
                }
            )
            return
        }
        BaseThingsAdapter.logCardScaleRecoveryDebug("run-list-update reason=$reason")
        block()
    }

    private fun updateHomeAfterFolderDropCommitted() {
        markOperationEmptyStateIfCurrentProjectionEmpty()
        refreshActivitySurfaceAndHeader()
        mDrawerHeader!!.updateTexts()
        updateDrawerFolderItems()
        AppWidgetHelper.updateAllThingsListAppWidgets(mApp)
    }

    private fun rebindHomeListAfterFolderDropModeExit() {
        runWhenThingListCanUpdate(
            "folder-drop-mode-exit-rebind",
            waitForItemAnimations = true
        ) {
            mAdapter!!.setShouldThingsAnimWhenAppearing(false)
            mAdapter!!.notifyDataSetChanged()
        }
    }

    private fun getVisibleFolderEntry(folderId: Long): ThingListEntry.FolderEntry? {
        val entries = mThingManager!!.getThingListEntries() ?: return null
        for (entry in entries) {
            if (entry is ThingListEntry.FolderEntry && entry.folder.id == folderId) {
                return entry
            }
        }
        return null
    }

    private fun getVisibleFolderPosition(folderId: Long): Int {
        val entries = mThingManager!!.getThingListEntries() ?: return -1
        for (i in entries.indices) {
            val entry = entries[i]
            if (entry is ThingListEntry.FolderEntry && entry.folder.id == folderId) {
                return i
            }
        }
        return -1
    }

    private fun captureFolderDropCommitVisual(
        viewHolder: RecyclerView.ViewHolder,
        drop: PendingFolderDrop,
        startLeftInRoot: Float? = null,
        startTopInRoot: Float? = null
    ): FolderDropCommitVisual? {
        val sourceView = viewHolder.itemView
        if (sourceView.width <= 0 || sourceView.height <= 0) return null
        val targetView = getFolderDropTargetView(drop) ?: return null
        val root = findViewById<ViewGroup>(android.R.id.content) ?: return null

        val bitmap = Bitmap.createBitmap(
            sourceView.width,
            sourceView.height,
            Bitmap.Config.ARGB_8888
        )
        sourceView.draw(Canvas(bitmap))

        val rootLocation = IntArray(2)
        val recyclerLocation = IntArray(2)
        root.getLocationOnScreen(rootLocation)
        mRecyclerView!!.getLocationOnScreen(recyclerLocation)

        val sourceLeft = recyclerLocation[0] + sourceView.left + sourceView.translationX
        val sourceTop = recyclerLocation[1] + sourceView.top + sourceView.translationY
        val sourceLeftInRoot = startLeftInRoot ?: (sourceLeft - rootLocation[0])
        val sourceTopInRoot = startTopInRoot ?: (sourceTop - rootLocation[1])
        val targetLocation = IntArray(2)
        targetView.getLocationOnScreen(targetLocation)
        val targetRect = RectF(
            targetLocation[0] - rootLocation[0].toFloat(),
            targetLocation[1] - rootLocation[1].toFloat(),
            targetLocation[0] - rootLocation[0].toFloat() + targetView.width,
            targetLocation[1] - rootLocation[1].toFloat() + targetView.height
        )

        val overlay = ImageView(this)
        overlay.setImageBitmap(bitmap)
        overlay.scaleType = ImageView.ScaleType.FIT_XY
        overlay.pivotX = 0f
        overlay.pivotY = 0f
        overlay.elevation = sourceView.elevation + resources.displayMetrics.density * 8
        root.addView(
            overlay,
            FrameLayout.LayoutParams(sourceView.width, sourceView.height)
        )
        overlay.x = sourceLeftInRoot
        overlay.y = sourceTopInRoot
        return FolderDropCommitVisual(root, overlay, sourceView, targetRect)
    }

    private fun getFolderDropTargetView(drop: PendingFolderDrop): View? {
        val listPosition = when (drop.action) {
            FOLDER_DROP_ACTION_CREATE -> {
                val targetThingId = drop.targetThingId ?: return null
                mThingManager!!.getListPositionForThingId(targetThingId)
            }
            FOLDER_DROP_ACTION_MOVE_TO_FOLDER -> {
                val targetFolderId = drop.targetFolderId ?: return null
                getVisibleFolderPosition(targetFolderId)
            }
            else -> RecyclerView.NO_POSITION
        }
        val holder = mRecyclerView!!.findViewHolderForAdapterPosition(listPosition)
            as? BaseThingsAdapter.BaseThingViewHolder
        return holder?.cv ?: holder?.itemView
    }

    private fun playFolderDropCommitVisual(
        visual: FolderDropCommitVisual?,
        onFinished: () -> Unit
    ) {
        if (visual == null) {
            onFinished()
            return
        }
        val overlay = visual.overlay
        val targetScale = 0.16f
        val targetX = visual.targetRect.centerX() - overlay.width * targetScale / 2f
        val targetY = visual.targetRect.centerY() - overlay.height * targetScale / 2f
        overlay.animate().cancel()
        overlay.animate()
            .x(targetX)
            .y(targetY)
            .scaleX(targetScale)
            .scaleY(targetScale)
            .alpha(0.0f)
            .setDuration(FOLDER_DROP_COMMIT_ANIM_DURATION)
            .setInterpolator(AccelerateDecelerateInterpolator())
            .setListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    overlay.setImageDrawable(null)
                    visual.root.removeView(overlay)
                    onFinished()
                }

                override fun onAnimationCancel(animation: Animator) {
                    overlay.setImageDrawable(null)
                    visual.root.removeView(overlay)
                }
            })
            .start()
    }

    private fun restoreFolderDropSourceViewLater(visual: FolderDropCommitVisual?) {
        if (visual == null) return
        val delay = max(
            FOLDER_DROP_COMMIT_ANIM_DURATION,
            mRecyclerView!!.itemAnimator?.removeDuration ?: FOLDER_DROP_COMMIT_ANIM_DURATION
        ) + 80L
        mRecyclerView!!.postDelayed({
            visual.sourceView.visibility = View.VISIBLE
            visual.sourceView.alpha = 1.0f
        }, delay)
    }

    private fun restoreFolderDropVisualImmediately(visual: FolderDropCommitVisual?) {
        if (visual == null) return
        visual.overlay.animate().cancel()
        visual.overlay.setImageDrawable(null)
        visual.root.removeView(visual.overlay)
        visual.sourceView.visibility = View.VISIBLE
        visual.sourceView.alpha = 1.0f
    }

    private fun captureFolderMenuMoveVisual(
        sourceListPosition: Int,
        targetRect: RectF
    ): FolderDropCommitVisual? {
        val holder = mRecyclerView!!.findViewHolderForAdapterPosition(sourceListPosition)
            ?: return null
        val sourceView = (holder as? BaseThingsAdapter.BaseThingViewHolder)?.cv
            ?: holder.itemView
        if (!isViewVisibleInThingList(sourceView)) return null
        if (sourceView.width <= 0 || sourceView.height <= 0) return null
        val root = findViewById<ViewGroup>(android.R.id.content) ?: return null
        val sourceRect = getViewRectInActivityRoot(sourceView) ?: return null

        val bitmap = try {
            Bitmap.createBitmap(
                sourceView.width,
                sourceView.height,
                Bitmap.Config.ARGB_8888
            ).also { sourceView.draw(Canvas(it)) }
        } catch (_: RuntimeException) {
            return null
        }

        val overlay = ImageView(this)
        overlay.setImageBitmap(bitmap)
        overlay.scaleType = ImageView.ScaleType.FIT_XY
        overlay.pivotX = 0f
        overlay.pivotY = 0f
        overlay.elevation = sourceView.elevation + resources.displayMetrics.density * 8
        root.addView(
            overlay,
            FrameLayout.LayoutParams(sourceView.width, sourceView.height)
        )
        overlay.x = sourceRect.left
        overlay.y = sourceRect.top
        sourceView.visibility = View.INVISIBLE
        sourceView.alpha = 0.0f
        return FolderDropCommitVisual(
            root,
            overlay,
            sourceView,
            targetRect
        )
    }

    private fun playFolderMenuMoveVisuals(
        visuals: List<FolderDropCommitVisual>,
        onFinished: () -> Unit
    ) {
        if (visuals.isEmpty()) {
            onFinished()
            return
        }
        var remaining = visuals.size
        fun finishOne(visual: FolderDropCommitVisual) {
            visual.overlay.animate().setListener(null)
            visual.overlay.setImageDrawable(null)
            visual.root.removeView(visual.overlay)
            remaining--
            if (remaining == 0) {
                onFinished()
            }
        }

        for (visual in visuals) {
            val overlay = visual.overlay
            val targetRect = visual.targetRect
            val targetScale = 0.16f
            val targetX = targetRect.centerX() - overlay.width * targetScale / 2f
            val targetY = targetRect.centerY() - overlay.height * targetScale / 2f
            var finished = false
            fun finishOnce() {
                if (finished) return
                finished = true
                finishOne(visual)
            }
            overlay.animate().cancel()
            overlay.animate()
                .x(targetX)
                .y(targetY)
                .scaleX(targetScale)
                .scaleY(targetScale)
                .alpha(0.0f)
                .setDuration(FOLDER_DROP_COMMIT_ANIM_DURATION)
                .setInterpolator(AccelerateDecelerateInterpolator())
                .setListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        finishOnce()
                    }

                    override fun onAnimationCancel(animation: Animator) {
                        finishOnce()
                    }
                })
                .start()
        }
    }

    private fun restoreFolderMenuMoveVisualsImmediately(
        visuals: List<FolderDropCommitVisual>
    ) {
        for (visual in visuals) {
            restoreFolderDropVisualImmediately(visual)
        }
    }

    private fun getVisibleFolderTargetRect(
        folderId: Long,
        viewportRect: RectF? = null
    ): RectF? {
        val listPosition = getVisibleFolderPosition(folderId)
        if (listPosition <= 0) return null
        val holder = mRecyclerView!!.findViewHolderForAdapterPosition(listPosition)
            ?: return null
        val targetView = (holder as? BaseThingsAdapter.BaseThingViewHolder)?.cv
            ?: holder.itemView
        return getVisibleRectInThingList(targetView, viewportRect)
    }

    private fun isViewVisibleInThingList(view: View): Boolean {
        return getVisibleRectInThingList(view) != null
    }

    private fun isThingListPositionVisible(listPosition: Int): Boolean {
        val holder = mRecyclerView!!.findViewHolderForAdapterPosition(listPosition)
            ?: return false
        val view = (holder as? BaseThingsAdapter.BaseThingViewHolder)?.cv
            ?: holder.itemView
        return isViewVisibleInThingList(view)
    }

    private fun getVisibleRectInThingList(
        view: View,
        viewportRect: RectF? = null
    ): RectF? {
        if (!view.isShown || view.width <= 0 || view.height <= 0) return null
        val viewRect = getGlobalVisibleRectInActivityRoot(view) ?: return null
        val viewport = viewportRect ?: getThingListVisibleViewportRect() ?: return null
        val visibleRect = RectF(viewRect)
        if (!visibleRect.intersect(viewport)) return null
        if (visibleRect.width() <= 1f || visibleRect.height() <= 1f) return null
        return visibleRect
    }

    private fun getThingListVisibleViewportRect(): RectF? {
        val recyclerRect = getViewRectInActivityRoot(mRecyclerView!!) ?: return null
        val root = findViewById<ViewGroup>(android.R.id.content) ?: return recyclerRect
        val rootRect = RectF(0f, 0f, root.width.toFloat(), root.height.toFloat())
        val viewport = RectF(recyclerRect)
        if (!viewport.intersect(rootRect)) return null
        getContextualToolbarObstructionRect()?.let { obstruction ->
            subtractVerticalObstruction(viewport, obstruction)
        }
        if (viewport.width() <= 1f || viewport.height() <= 1f) return null
        return viewport
    }

    private fun getContextualToolbarObstructionRect(): RectF? {
        val contextualToolbarWrapper = findViewById<View>(R.id.rl_contextual_toolbar)
            ?: return null
        if (!contextualToolbarWrapper.isShown ||
            contextualToolbarWrapper.width <= 0 ||
            contextualToolbarWrapper.height <= 0
        ) {
            return null
        }
        return getViewRectInActivityRoot(contextualToolbarWrapper)
    }

    private fun subtractVerticalObstruction(rect: RectF, obstruction: RectF) {
        if (!RectF.intersects(rect, obstruction)) return
        if (obstruction.left > rect.left || obstruction.right < rect.right) return

        if (obstruction.top <= rect.top) {
            rect.top = rect.top.coerceAtLeast(obstruction.bottom)
            return
        }
        if (obstruction.bottom >= rect.bottom) {
            rect.bottom = rect.bottom.coerceAtMost(obstruction.top)
            return
        }

        val topHeight = obstruction.top - rect.top
        val bottomHeight = rect.bottom - obstruction.bottom
        if (bottomHeight >= topHeight) {
            rect.top = obstruction.bottom
        } else {
            rect.bottom = obstruction.top
        }
    }

    private fun getGlobalVisibleRectInActivityRoot(view: View): RectF? {
        val visibleRectOnScreen = Rect()
        if (!view.getGlobalVisibleRect(visibleRectOnScreen)) return null
        if (visibleRectOnScreen.width() <= 1 || visibleRectOnScreen.height() <= 1) {
            return null
        }
        val root = findViewById<ViewGroup>(android.R.id.content) ?: return null
        val rootLocation = IntArray(2)
        root.getLocationOnScreen(rootLocation)
        return RectF(
            visibleRectOnScreen.left - rootLocation[0].toFloat(),
            visibleRectOnScreen.top - rootLocation[1].toFloat(),
            visibleRectOnScreen.right - rootLocation[0].toFloat(),
            visibleRectOnScreen.bottom - rootLocation[1].toFloat()
        )
    }

    private fun getViewRectInActivityRoot(view: View): RectF? {
        if (view.width <= 0 || view.height <= 0) return null
        val root = findViewById<ViewGroup>(android.R.id.content) ?: return null
        val rootLocation = IntArray(2)
        val viewLocation = IntArray(2)
        root.getLocationOnScreen(rootLocation)
        view.getLocationOnScreen(viewLocation)
        val left = viewLocation[0] - rootLocation[0].toFloat()
        val top = viewLocation[1] - rootLocation[1].toFloat()
        return RectF(left, top, left + view.width, top + view.height)
    }

    private fun canCreateThingFolderWith(thing: Thing?): Boolean {
        if (thing == null) return false
        if (thing.type !in Thing.NOTE..Thing.GOAL) return false
        if (thing.state != Thing.UNDERWAY) return false
        return !isThingEffectivelyPrivateInCurrentProjection(thing)
    }

    private fun canMoveThingIntoExistingFolderWith(
        thing: Thing?,
        targetEntry: ThingListEntry.FolderEntry
    ): Boolean {
        if (thing == null) return false
        if (thing.type !in Thing.NOTE..Thing.GOAL) return false
        if (thing.state != Thing.UNDERWAY) return false
        if (thing.folderId == targetEntry.folder.id) return false
        return true
    }

    private fun canMoveFolderIntoExistingFolderWith(
        folder: ThingFolder?,
        targetEntry: ThingListEntry.FolderEntry
    ): Boolean {
        if (folder == null) return false
        if (folder.id == targetEntry.folder.id) return false
        if (folder.parentFolderId == targetEntry.folder.id) return false
        if (folder.isDeleted()) return false
        if (mThingManager!!.isFolderDescendantOf(targetEntry.folder.id, folder.id)) return false
        return true
    }

    private fun isThingEffectivelyPrivateInCurrentProjection(thing: Thing): Boolean {
        return (thing.isPrivate()
            || mThingManager!!.isCurrentFolderEffectivelyPrivate())
            && !mThingManager!!.isCurrentFolderPrivacyAuthenticated()
    }

    private fun navigateToFolderPathSegment(folderPathIndex: Int) {
        if (mModeManager!!.getCurrentMode() != ModeManager.NORMAL) {
            return
        }
        dismissSnackbars()
        saveCurrentProjectionScrollState()
        clearOperationEmptyState()
        mThingManager!!.navigateToFolderPathIndex(folderPathIndex, loadThingsNow = false)
        val projectionKey = mThingManager!!.getProjection().key()
        loadThingsForCurrentSearchState()
        mAdapter!!.setShouldThingsAnimWhenAppearing(false)
        mAdapter!!.notifyDataSetChanged()
        updateEmptyStateForCurrentSearchState()
        refreshActivitySurfaceAndHeader()
        updateHomeNavigationContentDescription()
        restoreProjectionScrollStateOrTop(projectionKey)
        updateDrawerFolderItems()
        invalidateOptionsMenu()
    }

    private data class PendingFolderDrop(
        val action: Int,
        val sourceListPosition: Int,
        val targetListPosition: Int,
        val sourceThingId: Long?,
        val sourceFolderId: Long?,
        val targetThingId: Long?,
        val targetFolderId: Long?,
        val background: ThingBackground?
    )

    private data class CreatedThingFolderDrop(
        val folder: ThingFolder,
        val sourceThingId: Long,
        val targetThingId: Long,
        val sourceParentFolderId: Long?,
        val sourceLocation: Long,
        val targetParentFolderId: Long?,
        val targetLocation: Long
    )

    private data class FolderDropHoverCandidate(
        val action: Int,
        val sourceListPosition: Int,
        val targetListPosition: Int,
        val sourceThingId: Long?,
        val sourceFolderId: Long?,
        val targetThingId: Long?,
        val targetFolderId: Long?,
        val background: ThingBackground?
    )

    private data class FolderDropCommitVisual(
        val root: ViewGroup,
        val overlay: ImageView,
        val sourceView: View,
        val targetRect: RectF
    )

    override fun createOverlayDragSource(
        listPosition: Int
    ): ThingListOverlayDragController.DragSource? {
        val entry = mThingManager!!.getThingListEntry(listPosition) ?: return null
        return when (entry) {
            is ThingListEntry.ThingEntry -> {
                val thing = entry.thing
                if (thing.type == Thing.HEADER) return null
                ThingListOverlayDragController.DragSource(
                    ThingListOverlayDragController.DragSource.Kind.THING,
                    entry.stableId,
                    thing.id,
                    null,
                    listPosition,
                    thing.getBackground() ?: ThingBackground.pure(thing.getColor())
                )
            }
            is ThingListEntry.FolderEntry -> {
                val folder = entry.folder
                ThingListOverlayDragController.DragSource(
                    ThingListOverlayDragController.DragSource.Kind.FOLDER,
                    entry.stableId,
                    null,
                    folder.id,
                    listPosition,
                    folder.getBackground() ?: ThingBackground.pure(folder.getColor())
                )
            }
        }
    }

    override fun getEntry(listPosition: Int): ThingListEntry? {
        return mThingManager!!.getThingListEntry(listPosition)
    }

    override fun getListPositionForStableId(stableId: Long): Int {
        return mThingManager!!.getListPositionForStableId(stableId)
    }

    override fun buildFolderDropCandidate(
        source: ThingListOverlayDragController.DragSource,
        targetListPosition: Int
    ): ThingListOverlayDragController.FolderDropCandidate? {
        val sourceListPosition = mThingManager!!.getListPositionForStableId(source.stableId)
        if (sourceListPosition <= 0 ||
            targetListPosition <= 0 ||
            sourceListPosition == targetListPosition
        ) {
            return null
        }

        val targetEntry = mThingManager!!.getThingListEntry(targetListPosition) ?: return null
        val sourceThing = source.thingId?.let { mThingManager!!.getThingById(it) }
        val sourceFolder = source.folderId?.let { mThingManager!!.getFolderById(it) }
        if (sourceThing != null && targetEntry is ThingListEntry.ThingEntry) {
            val targetThing = targetEntry.thing
            if (canCreateThingFolderWith(sourceThing) &&
                canCreateThingFolderWith(targetThing)
            ) {
                return ThingListOverlayDragController.FolderDropCandidate(
                    ThingListOverlayDragController.FolderDropAction.CREATE,
                    targetListPosition,
                    sourceThing.id,
                    null,
                    targetThing.id,
                    null,
                    ThingBackground.fromRandom()
                )
            }
        }
        if (targetEntry is ThingListEntry.FolderEntry &&
            sourceThing != null &&
            canMoveThingIntoExistingFolderWith(sourceThing, targetEntry)
        ) {
            return ThingListOverlayDragController.FolderDropCandidate(
                ThingListOverlayDragController.FolderDropAction.MOVE_TO_FOLDER,
                targetListPosition,
                sourceThing.id,
                null,
                null,
                targetEntry.folder.id,
                targetEntry.folder.getBackground()
            )
        }
        if (targetEntry is ThingListEntry.FolderEntry &&
            sourceFolder != null &&
            canMoveFolderIntoExistingFolderWith(sourceFolder, targetEntry)
        ) {
            return ThingListOverlayDragController.FolderDropCandidate(
                ThingListOverlayDragController.FolderDropAction.MOVE_TO_FOLDER,
                targetListPosition,
                null,
                sourceFolder.id,
                null,
                targetEntry.folder.id,
                targetEntry.folder.getBackground()
            )
        }
        return null
    }

    override fun showFolderDropHover(
        candidate: ThingListOverlayDragController.FolderDropCandidate
    ) {
        mThingsTouchCallback?.showOverlayFolderDropHover(candidate)
    }

    override fun clearFolderDropHover(animateRestore: Boolean) {
        mThingsTouchCallback?.clearOverlayFolderDropHover(animateRestore)
    }

    override fun commitFolderDrop(
        candidate: ThingListOverlayDragController.FolderDropCandidate
    ): ThingListOverlayDragController.FolderDropCommitResult {
        mThingsTouchCallback?.setOverlayFolderDropCommitInProgress(true)
        mModeManager!!.finishMovingModeWithoutListRefresh()
        val resetCommitState = {
            mThingsTouchCallback?.setOverlayFolderDropCommitInProgress(false)
        }
        if (candidate.action == ThingListOverlayDragController.FolderDropAction.MOVE_TO_FOLDER) {
            val targetFolderId = candidate.targetFolderId
            if (targetFolderId == null) {
                resetCommitState()
                rebindHomeListAfterFolderDropModeExit()
                return ThingListOverlayDragController.FolderDropCommitResult(false)
            }
            var committed: Boolean? = null
            var visualFinished = false
            fun finishIfReady() {
                val result = committed ?: return
                // 成功 commit 等缩放动画落位再重绑、避免闪烁；取消 / 失败立即复位、不等动画——鉴权取消
                // 可能早于动画回调、或动画被 onPause 打断，否则会卡在“移动模式遗留的浅色态、不可选”。
                if (result && !visualFinished) return
                resetCommitState()
                if (result) {
                    rebindHomeListAfterFolderDropModeExit()
                } else {
                    mAdapter!!.notifyDataSetChanged()
                    rebindHomeListAfterFolderDropModeExit()
                }
            }
            val onCommitted: (Boolean) -> Unit = { result ->
                committed = result
                finishIfReady()
            }
            when {
                candidate.sourceThingId != null -> {
                    commitMoveThingIntoFolderDrop(
                        candidate.sourceThingId,
                        targetFolderId,
                        onCommitted
                    )
                }
                candidate.sourceFolderId != null -> {
                    commitMoveFolderIntoFolderDrop(
                        candidate.sourceFolderId,
                        targetFolderId,
                        onCommitted
                    )
                }
                else -> committed = false
            }
            if (committed == false) {
                resetCommitState()
                rebindHomeListAfterFolderDropModeExit()
                return ThingListOverlayDragController.FolderDropCommitResult(false)
            }
            return ThingListOverlayDragController.FolderDropCommitResult(true) {
                visualFinished = true
                finishIfReady()
            }
        }

        val sourceThingId = candidate.sourceThingId
        val targetThingId = candidate.targetThingId
        val createdDrop = if (sourceThingId != null && targetThingId != null) {
            commitCreateThingFolderDrop(
                sourceThingId,
                targetThingId,
                candidate.background ?: ThingBackground.fromRandom()
            )
        } else {
            null
        }
        return if (createdDrop != null) {
            ThingListOverlayDragController.FolderDropCommitResult(true) {
                resetCommitState()
                rebindHomeListAfterFolderDropModeExit()
                showCreateThingFolderNameDialog(createdDrop)
            }
        } else {
            resetCommitState()
            rebindHomeListAfterFolderDropModeExit()
            ThingListOverlayDragController.FolderDropCommitResult(false)
        }
    }

    override fun commitReorder(
        source: ThingListOverlayDragController.DragSource,
        targetStableId: Long,
        insertAfter: Boolean
    ): Boolean {
        val fromListPosition = mThingManager!!.getListPositionForStableId(source.stableId)
        val targetListPosition = mThingManager!!.getListPositionForStableId(targetStableId)
        if (fromListPosition <= 0 || targetListPosition <= 0) return false
        var toListPosition = if (insertAfter) {
            targetListPosition + 1
        } else {
            targetListPosition
        }
        if (fromListPosition < toListPosition) {
            toListPosition -= 1
        }
        val entries = mThingManager!!.getThingListEntries() ?: return false
        toListPosition = toListPosition.coerceIn(1, entries.lastIndex)
        if (fromListPosition == toListPosition) return false
        if (!mThingManager!!.canMoveListEntry(fromListPosition, toListPosition)) return false

        mAdapter!!.setShouldThingsAnimWhenAppearing(false)
        mModeManager!!.finishMovingModeWithoutListRefresh()
        mThingManager!!.move(fromListPosition, toListPosition)
        mAdapter!!.notifyItemMoved(fromListPosition, toListPosition)
        mThingManager!!.updateLocations(fromListPosition, toListPosition)
        rebindHomeListAfterOverlayDragModeExit("overlay-reorder-mode-exit-rebind")
        return true
    }

    override fun enterSelectionMode(
        source: ThingListOverlayDragController.DragSource
    ): Boolean {
        val listPosition = mThingManager!!.getListPositionForStableId(source.stableId)
        if (listPosition <= 0) {
            mModeManager!!.backNormalMode(0)
            return false
        }
        if (mModeManager!!.getCurrentMode() == ModeManager.MOVING) {
            mModeManager!!.toSelectingMode(listPosition)
        }
        mThingManager!!.setListEntrySelected(listPosition, true)
        mAdapter!!.notifyItemChanged(listPosition)
        mModeManager!!.updateSelectedCount()
        mModeManager!!.updateMenuItems()
        return true
    }

    override fun cancelOverlayDrag(source: ThingListOverlayDragController.DragSource) {
        val listPosition = mThingManager!!.getListPositionForStableId(source.stableId)
        mModeManager!!.backNormalMode(if (listPosition > 0) listPosition else 0)
    }

    override fun notifySourcePlaceholderChanged(
        source: ThingListOverlayDragController.DragSource
    ) {
        val listPosition = mThingManager!!.getListPositionForStableId(source.stableId)
        if (listPosition > 0) {
            mAdapter!!.notifyItemChanged(listPosition)
        }
    }

    override fun onOverlayDragActiveChanged(active: Boolean) {
        mOverlayDragActive = active
        if (!active) {
            val pendingReason = mPendingOverlayDragModeExitRebindReason ?: return
            mPendingOverlayDragModeExitRebindReason = null
            runOverlayDragModeExitRebind(pendingReason)
        }
    }

    override fun isOverlayDragSourceStillVisible(
        source: ThingListOverlayDragController.DragSource
    ): Boolean {
        return mThingManager!!.getListPositionForStableId(source.stableId) > 0
    }

    private fun rebindHomeListAfterOverlayDragModeExit(reason: String) {
        val delay = max(
            mRecyclerView!!.itemAnimator?.moveDuration ?: 0L,
            mRecyclerView!!.itemAnimator?.removeDuration ?: 0L
        ) + 80L
        mRecyclerView!!.postDelayed({
            runOverlayDragModeExitRebind(reason)
        }, delay)
    }

    private fun runOverlayDragModeExitRebind(reason: String) {
        if (mOverlayDragActive) {
            mPendingOverlayDragModeExitRebindReason = reason
            return
        }
        runWhenThingListCanUpdate(reason, waitForItemAnimations = true) {
            mAdapter!!.setShouldThingsAnimWhenAppearing(false)
            mAdapter!!.notifyDataSetChanged()
        }
    }

    internal inner class ThingsTouchCallback : ItemTouchHelper.Callback() {

        override fun onSelectedChanged(viewHolder: RecyclerView.ViewHolder?, actionState: Int) {
            super.onSelectedChanged(viewHolder, actionState)
            if (actionState == ItemTouchHelper.ACTION_STATE_SWIPE && viewHolder != null)
                mSwipeParticleAnimator.onSwipeSelected(viewHolder.itemView)
        }

        private var swiped: Boolean = false
        private var moved: Boolean = false
        private var firstMove: Boolean = true
        private var finalFromListPosition: Int = 0
        private var finalToListPosition: Int = 0
        private var pendingFolderDrop: PendingFolderDrop? = null
        private var activeDragViewHolder: RecyclerView.ViewHolder? = null
        private var activeDragStartListPosition: Int = RecyclerView.NO_POSITION
        private var activeDragStableId: Long = Long.MIN_VALUE
        private var preparedFolderDropCommitVisual: FolderDropCommitVisual? = null
        private var folderDropHoverCandidate: FolderDropHoverCandidate? = null
        private var folderDropHoverStartedAt: Long = 0L
        private var folderDropHoverFrameCount: Int = 0
        private var folderDropCommitInProgress: Boolean = false
        private var lastFolderDropSourceLeftInRoot: Float? = null
        private var lastFolderDropSourceTopInRoot: Float? = null
        private var highlightedFolderTargetListPosition: Int = RecyclerView.NO_POSITION
        private var highlightedFolderTargetAction: Int = FOLDER_DROP_ACTION_NONE
        private var highlightedFolderTargetCard: View? = null
        private var highlightedThumbnailFolderTargetContent: View? = null
        private var highlightedThumbnailFolderTargetFolder: ThingFolder? = null
        private val highlightedFolderTargetCards = ArrayList<View>()
        private val highlightedFolderTargetScaleTokens = HashMap<View, Int>()
        private val highlightedSummaryFolderTargets =
            ArrayList<Pair<CardView, ThingFolder>>()
        private val highlightedSummaryFolderTargetAnimators =
            HashMap<CardView, ValueAnimator>()
        private val highlightedSummaryFolderTargetTokens = HashMap<CardView, Int>()
        private val highlightedSummaryFolderCurrentBackgrounds =
            HashMap<CardView, ThingBackground>()
        private val highlightedSummaryFolderTargetContents =
            ArrayList<Pair<View, ThingFolder>>()
        private val highlightedThumbnailFolderTargets =
            ArrayList<Pair<View, ThingFolder>>()
        private var highlightedFolderTargetOutlineDecoration: FolderDropOutlineDecoration? = null
        private var highlightedFolderTargetOutlineAnimator: ValueAnimator? = null
        private val highlightedThumbnailFolderTargetAnimators =
            HashMap<View, ValueAnimator>()
        private val highlightedThumbnailFolderTargetTokens = HashMap<View, Int>()
        private val highlightedThumbnailFolderCurrentStrokeWidths = HashMap<View, Float>()

        fun showOverlayFolderDropHover(
            candidate: ThingListOverlayDragController.FolderDropCandidate
        ) {
            endRecyclerViewItemAnimationsForFolderDrop()
            updateFolderDropTargetHighlight(
                candidate.targetListPosition,
                candidate.background,
                when (candidate.action) {
                    ThingListOverlayDragController.FolderDropAction.CREATE ->
                        FOLDER_DROP_ACTION_CREATE
                    ThingListOverlayDragController.FolderDropAction.MOVE_TO_FOLDER ->
                        FOLDER_DROP_ACTION_MOVE_TO_FOLDER
                }
            )
        }

        fun clearOverlayFolderDropHover(animateRestore: Boolean) {
            updateFolderDropTargetHighlight(
                RecyclerView.NO_POSITION,
                null,
                FOLDER_DROP_ACTION_NONE,
                animateRestore
            )
            resetFolderDropHover()
        }

        fun setOverlayFolderDropCommitInProgress(inProgress: Boolean) {
            folderDropCommitInProgress = inProgress
        }

        override fun getMovementFlags(
            recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder
        ): Int {
            if (mIsNewItemShiningBorderActive) {
                return 0
            }
            val dragFlags = 0
            val listPosition = viewHolder.adapterPosition
            val swipeFlags =
                if (!mOverlayDragActive && canSwipeListEntry(listPosition)) {
                    ItemTouchHelper.START or ItemTouchHelper.END
                } else {
                    0
            }
            return makeMovementFlags(dragFlags, swipeFlags)
        }

        /**
         * 这一项滑动之后真的会有事情发生吗。口径必须与 [completeThingSwipe] 的几处早退一致：
         * 位置 0 的 header 记事、非记事条目（文件夹）、以及 NOTIFY_EMPTY_* 这一档占位卡都会被
         * 它原样退回。此前这些条目照样拿得到滑动标志，滑起来跟手平移、右滑还会淡入「开始做事」
         * 蒙层，松手才发现什么都没发生——header 上尤其明显。不放行，手势自始至终不成立。
         */
        private fun canSwipeListEntry(listPosition: Int): Boolean {
            if (listPosition <= 0) return false
            if (mThingManager!!.getThingListEntry(listPosition) !is ThingListEntry.ThingEntry) {
                return false
            }
            val thing = mThingManager!!.getThingAtListPosition(listPosition) ?: return false
            return thing.type != Thing.HEADER && thing.type <= Thing.NOTIFICATION_GOAL
        }

        override fun onMove(
            recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder,
            target: RecyclerView.ViewHolder
        ): Boolean {
            return false
        }

        private fun canCreateFolderDrop(fromListPosition: Int, toListPosition: Int): Boolean {
            if (fromListPosition == toListPosition || fromListPosition <= 0 || toListPosition <= 0) {
                return false
            }
            if (mThingManager!!.getThingListEntry(toListPosition) !is ThingListEntry.ThingEntry) {
                return false
            }
            val source = mThingManager!!.getThingAtListPosition(fromListPosition) ?: return false
            val target = mThingManager!!.getThingAtListPosition(toListPosition) ?: return false
            return canCreateThingFolderWith(source) && canCreateThingFolderWith(target)
        }

        private fun getFolderDropTargetEntry(listPosition: Int): ThingListEntry.FolderEntry? {
            return mThingManager!!.getThingListEntry(listPosition) as? ThingListEntry.FolderEntry
        }

        private fun buildFolderDropHoverCandidate(
            viewHolder: RecyclerView.ViewHolder,
            target: RecyclerView.ViewHolder
        ): FolderDropHoverCandidate? {
            val fromListPosition = viewHolder.adapterPosition
            val toListPosition = target.adapterPosition
            if (fromListPosition == RecyclerView.NO_POSITION
                || toListPosition == RecyclerView.NO_POSITION
            ) {
                return null
            }
            val sourceEntry = mThingManager!!.getThingListEntry(fromListPosition) ?: return null
            if (activeDragStableId != Long.MIN_VALUE &&
                sourceEntry.stableId != activeDragStableId
            ) {
                return null
            }
            val sourceThing = (sourceEntry as? ThingListEntry.ThingEntry)?.thing
            val sourceFolder = (sourceEntry as? ThingListEntry.FolderEntry)?.folder
            if (sourceThing != null && canCreateFolderDrop(fromListPosition, toListPosition)) {
                val targetThing = mThingManager!!.getThingAtListPosition(toListPosition)
                    ?: return null
                val background = reusePendingCreateBackground(fromListPosition, toListPosition)
                    ?: reuseHoverCreateBackground(sourceThing.id, targetThing.id)
                    ?: ThingBackground.fromRandom()
                return FolderDropHoverCandidate(
                    FOLDER_DROP_ACTION_CREATE,
                    fromListPosition,
                    toListPosition,
                    sourceThing.id,
                    null,
                    targetThing.id,
                    null,
                    background
                )
            }
            val targetFolderEntry = getFolderDropTargetEntry(toListPosition)
            if (targetFolderEntry != null
                && sourceThing != null
                && canMoveThingIntoFolderDrop(fromListPosition, targetFolderEntry)
            ) {
                return FolderDropHoverCandidate(
                    FOLDER_DROP_ACTION_MOVE_TO_FOLDER,
                    fromListPosition,
                    toListPosition,
                    sourceThing.id,
                    null,
                    null,
                    targetFolderEntry.folder.id,
                    targetFolderEntry.folder.getBackground()
                )
            }
            if (targetFolderEntry != null
                && sourceFolder != null
                && canMoveFolderIntoFolderDrop(sourceFolder, targetFolderEntry)
            ) {
                return FolderDropHoverCandidate(
                    FOLDER_DROP_ACTION_MOVE_TO_FOLDER,
                    fromListPosition,
                    toListPosition,
                    null,
                    sourceFolder.id,
                    null,
                    targetFolderEntry.folder.id,
                    targetFolderEntry.folder.getBackground()
                )
            }
            return null
        }

        private fun canMoveThingIntoFolderDrop(
            fromListPosition: Int,
            targetEntry: ThingListEntry.FolderEntry
        ): Boolean {
            if (fromListPosition <= 0) return false
            val source = mThingManager!!.getThingAtListPosition(fromListPosition) ?: return false
            if (!canMoveThingIntoExistingFolderWith(source)) return false
            if (source.folderId == targetEntry.folder.id) return false
            return true
        }

        private fun canMoveFolderIntoFolderDrop(
            source: ThingFolder,
            targetEntry: ThingListEntry.FolderEntry
        ): Boolean {
            return canMoveFolderIntoExistingFolderWith(source, targetEntry)
        }

        private fun canMoveThingIntoExistingFolderWith(thing: Thing?): Boolean {
            if (thing == null) return false
            if (thing.type !in Thing.NOTE..Thing.GOAL) return false
            return thing.state == Thing.UNDERWAY
        }

        private fun reusePendingCreateBackground(
            fromListPosition: Int,
            toListPosition: Int
        ): ThingBackground? {
            val pending = pendingFolderDrop ?: return null
            if (pending.action != FOLDER_DROP_ACTION_CREATE) return null
            val sourceThingId = mThingManager!!.getThingAtListPosition(fromListPosition)?.id
                ?: return null
            val targetThingId = mThingManager!!.getThingAtListPosition(toListPosition)?.id
                ?: return null
            if (pending.sourceThingId != sourceThingId) return null
            if (pending.targetThingId != targetThingId) return null
            return pending.background
        }

        private fun reuseHoverCreateBackground(
            sourceThingId: Long,
            targetThingId: Long
        ): ThingBackground? {
            val candidate = folderDropHoverCandidate ?: return null
            if (candidate.action != FOLDER_DROP_ACTION_CREATE) return null
            if (candidate.sourceThingId != sourceThingId) return null
            if (candidate.targetThingId != targetThingId) return null
            return candidate.background
        }

        private fun setPendingFolderDrop(candidate: FolderDropHoverCandidate) {
            endRecyclerViewItemAnimationsForFolderDrop()
            pendingFolderDrop = PendingFolderDrop(
                candidate.action,
                candidate.sourceListPosition,
                candidate.targetListPosition,
                candidate.sourceThingId,
                candidate.sourceFolderId,
                candidate.targetThingId,
                candidate.targetFolderId,
                candidate.background
            )
            updateFolderDropTargetHighlight(
                candidate.targetListPosition,
                candidate.background,
                candidate.action
            )
        }

        private fun clearPendingFolderDrop(
            resetHover: Boolean = true,
            animateRestore: Boolean = true
        ) {
            pendingFolderDrop = null
            updateFolderDropTargetHighlight(
                RecyclerView.NO_POSITION,
                null,
                FOLDER_DROP_ACTION_NONE,
                animateRestore
            )
            if (resetHover) {
                resetFolderDropHover()
            }
        }

        private fun resetFolderDropHover() {
            folderDropHoverCandidate = null
            folderDropHoverStartedAt = 0L
            folderDropHoverFrameCount = 0
        }

        private fun isSameFolderDropCandidate(
            current: FolderDropHoverCandidate?,
            candidate: FolderDropHoverCandidate
        ): Boolean {
            if (current == null) return false
            return current.action == candidate.action
                && current.sourceThingId == candidate.sourceThingId
                && current.sourceFolderId == candidate.sourceFolderId
                && current.targetThingId == candidate.targetThingId
                && current.targetFolderId == candidate.targetFolderId
        }

        private fun isPendingFolderDropFor(candidate: FolderDropHoverCandidate): Boolean {
            val pending = pendingFolderDrop ?: return false
            return pending.action == candidate.action
                && pending.sourceThingId == candidate.sourceThingId
                && pending.sourceFolderId == candidate.sourceFolderId
                && pending.targetThingId == candidate.targetThingId
                && pending.targetFolderId == candidate.targetFolderId
        }

        private fun updateLastFolderDropSourcePosition(sourceView: View) {
            val root = findViewById<ViewGroup>(android.R.id.content) ?: return
            val rootLocation = IntArray(2)
            val recyclerLocation = IntArray(2)
            root.getLocationOnScreen(rootLocation)
            mRecyclerView!!.getLocationOnScreen(recyclerLocation)
            lastFolderDropSourceLeftInRoot =
                recyclerLocation[0] + sourceView.left + sourceView.translationX - rootLocation[0]
            lastFolderDropSourceTopInRoot =
                recyclerLocation[1] + sourceView.top + sourceView.translationY - rootLocation[1]
        }

        private fun isDraggedTopLeftInsideTarget(
            viewHolder: RecyclerView.ViewHolder,
            target: RecyclerView.ViewHolder
        ): Boolean {
            val sourceView = viewHolder.itemView
            val targetView = target.itemView
            val sourceLeft = sourceView.left + sourceView.translationX
            val sourceTop = sourceView.top + sourceView.translationY
            val targetLeft = targetView.left + targetView.translationX
            val targetTop = targetView.top + targetView.translationY
            val targetRight = targetView.right + targetView.translationX
            val targetBottom = targetView.bottom + targetView.translationY
            return sourceLeft >= targetLeft
                && sourceLeft < targetRight
                && sourceTop >= targetTop
                && sourceTop < targetBottom
        }

        private fun updateFolderDropTargetHighlight(
            listPosition: Int,
            background: ThingBackground?,
            action: Int,
            animateRestore: Boolean = true
        ) {
            val targetHolder = if (listPosition == RecyclerView.NO_POSITION) {
                null
            } else {
                getFolderDropTargetHolder(listPosition)
            }
            val targetCard = targetHolder?.cv
            if (highlightedFolderTargetListPosition == listPosition
                && highlightedFolderTargetAction == action
                && highlightedFolderTargetCard === targetCard
                && highlightedFolderTargetCards.size == 1
                && highlightedFolderTargetCards[0] === targetCard
            ) {
                return
            }
            setFolderDropTargetHighlighted(
                highlightedFolderTargetListPosition,
                false,
                animateRestore = animateRestore
            )
            highlightedFolderTargetListPosition = listPosition
            highlightedFolderTargetAction = action
            setFolderDropTargetHighlighted(
                highlightedFolderTargetListPosition,
                true,
                background,
                action,
                targetHolder
            )
        }

        private fun setFolderDropTargetHighlighted(
            listPosition: Int,
            highlighted: Boolean,
            background: ThingBackground? = null,
            action: Int = FOLDER_DROP_ACTION_NONE,
            targetHolder: BaseThingsAdapter.BaseThingViewHolder? = null,
            animateRestore: Boolean = true
        ) {
            if (!highlighted) {
                restoreFolderDropHighlightedTargets(animateRestore)
                return
            }
            if (listPosition == RecyclerView.NO_POSITION) return
            val holder = targetHolder ?: getFolderDropTargetHolder(listPosition) ?: return
            val card = holder.cv ?: return
            highlightedFolderTargetCard = card
            trackFolderDropHighlightedCard(card)
            val targetFolderEntry = getFolderDropTargetEntry(listPosition)
            // 揭示感知：本会话已认证（揭示）的私密大文件夹也算大文件夹，否则会播放小文件夹的加入动画
            // （effectiveCardPresentation 对私密文件夹强制返回小文件夹摘要，绕过揭示态）。
            val targetFolderIsThumbnail =
                targetFolderEntry?.folder?.let { mAdapter!!.isFolderShownAsThumbnails(it) } == true
            val thumbnailFolderDropTarget =
                action == FOLDER_DROP_ACTION_MOVE_TO_FOLDER && targetFolderIsThumbnail
            val summaryFolderDropTarget =
                action == FOLDER_DROP_ACTION_MOVE_TO_FOLDER &&
                    targetFolderEntry != null &&
                    !targetFolderIsThumbnail
            val scale = if (highlighted) {
                if (action == FOLDER_DROP_ACTION_MOVE_TO_FOLDER) {
                    FOLDER_MOVE_TARGET_SCALE
                } else if (action == FOLDER_DROP_ACTION_CREATE) {
                    FOLDER_CREATE_TARGET_SCALE
                } else {
                    1.0f
                }
            } else {
                1.0f
            }
            animateFolderDropCardScale(card, scale)
            if (highlighted && action == FOLDER_DROP_ACTION_CREATE && background != null) {
                showFolderDropTargetOutlineOverlay(card, background, action)
            } else if (highlighted && thumbnailFolderDropTarget) {
                highlightedThumbnailFolderTargetContent = holder.llContent
                highlightedThumbnailFolderTargetFolder = targetFolderEntry.folder
                holder.llContent?.let {
                    trackThumbnailFolderDropHighlightedContent(it, targetFolderEntry.folder)
                    animateFolderDropContentAlpha(it, targetFolderEntry.folder, true)
                }
                animateThumbnailFolderDropOutline(holder, targetFolderEntry.folder, true)
            } else if (highlighted && summaryFolderDropTarget) {
                trackSummaryFolderDropHighlightedCard(card, targetFolderEntry.folder)
                holder.llContent?.let {
                    trackSummaryFolderDropHighlightedContent(it, targetFolderEntry.folder)
                    animateFolderDropContentAlpha(it, targetFolderEntry.folder, true)
                }
                animateSummaryFolderDropBackground(card, targetFolderEntry.folder, true)
            }
        }

        private fun trackFolderDropHighlightedCard(card: View) {
            if (highlightedFolderTargetCards.none { it === card }) {
                highlightedFolderTargetCards.add(card)
            }
        }

        private fun trackThumbnailFolderDropHighlightedContent(
            content: View,
            folder: ThingFolder
        ) {
            if (highlightedThumbnailFolderTargets.none { it.first === content }) {
                highlightedThumbnailFolderTargets.add(content to folder)
            }
        }

        private fun trackSummaryFolderDropHighlightedCard(
            card: CardView,
            folder: ThingFolder
        ) {
            if (highlightedSummaryFolderTargets.none { it.first === card }) {
                highlightedSummaryFolderTargets.add(card to folder)
            }
        }

        private fun trackSummaryFolderDropHighlightedContent(
            content: View,
            folder: ThingFolder
        ) {
            if (highlightedSummaryFolderTargetContents.none { it.first === content }) {
                highlightedSummaryFolderTargetContents.add(content to folder)
            }
        }

        private fun restoreFolderDropHighlightedTargets(animate: Boolean = true) {
            if (animate) {
                clearFolderDropTargetOutlineOverlay()
            } else {
                removeFolderDropTargetOutlineDecorationImmediately()
            }
            for ((card, folder) in highlightedSummaryFolderTargets) {
                if (animate) {
                    animateSummaryFolderDropBackground(card, folder, false)
                } else {
                    resetSummaryFolderDropBackgroundImmediately(card, folder)
                }
            }
            highlightedSummaryFolderTargets.clear()
            for ((content, folder) in highlightedSummaryFolderTargetContents) {
                if (animate) {
                    animateFolderDropContentAlpha(content, folder, false)
                } else {
                    resetFolderDropContentAlphaImmediately(content, folder)
                }
            }
            highlightedSummaryFolderTargetContents.clear()
            for ((content, folder) in highlightedThumbnailFolderTargets) {
                if (animate) {
                    animateFolderDropContentAlpha(content, folder, false)
                    animateThumbnailFolderDropOutline(content, folder, false)
                } else {
                    resetFolderDropContentAlphaImmediately(content, folder)
                    resetThumbnailFolderDropOutlineImmediately(content, folder)
                }
            }
            highlightedThumbnailFolderTargets.clear()
            highlightedThumbnailFolderTargetContent = null
            highlightedThumbnailFolderTargetFolder = null

            for (card in highlightedFolderTargetCards) {
                if (animate) {
                    animateFolderDropCardScaleToNormal(card)
                } else {
                    resetFolderDropCardScaleImmediately(card)
                }
            }
            highlightedFolderTargetCards.clear()
            highlightedFolderTargetCard = null
            highlightedFolderTargetAction = FOLDER_DROP_ACTION_NONE
        }

        private fun animateSummaryFolderDropBackground(
            card: CardView,
            folder: ThingFolder,
            highlighted: Boolean
        ) {
            val targetBackground = getSummaryFolderDropBackground(folder, highlighted)
            val startBackground = highlightedSummaryFolderCurrentBackgrounds[card]
                ?: getSummaryFolderDropBackground(folder, !highlighted)
            val token = nextSummaryFolderDropBackgroundToken(card)
            highlightedSummaryFolderTargetAnimators.remove(card)?.cancel()
            val evaluator = ArgbEvaluator()
            val animator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = FOLDER_DROP_TARGET_ANIM_DURATION
                addUpdateListener {
                    val fraction = it.animatedValue as Float
                    val frameBackground = interpolateFolderDropBackground(
                        startBackground,
                        targetBackground,
                        fraction,
                        evaluator
                    )
                    highlightedSummaryFolderCurrentBackgrounds[card] = frameBackground
                    BackgroundUtil.applyCardBackground(card, frameBackground)
                }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        syncSummaryFolderDropBackground(
                            card,
                            targetBackground,
                            token,
                            highlighted
                        )
                    }
                })
            }
            highlightedSummaryFolderTargetAnimators[card] = animator
            animator.start()
        }

        private fun resetSummaryFolderDropBackgroundImmediately(
            card: CardView,
            folder: ThingFolder
        ) {
            val targetBackground = getSummaryFolderDropBackground(folder, false)
            val token = nextSummaryFolderDropBackgroundToken(card)
            highlightedSummaryFolderTargetAnimators.remove(card)?.cancel()
            syncSummaryFolderDropBackground(card, targetBackground, token, false)
        }

        private fun getSummaryFolderDropBackground(
            folder: ThingFolder,
            highlighted: Boolean
        ): ThingBackground {
            val background = folder.getBackground() ?: ThingBackground.pure(folder.getColor())
            if (highlighted || folderDropCommitInProgress) return background
            val currentMode = mModeManager!!.getCurrentMode()
            val dimUnselected = (
                currentMode == ModeManager.SELECTING ||
                    currentMode == ModeManager.MOVING
                ) && !folder.isSelected()
            return if (dimUnselected) lightVariant(background) else background
        }

        private fun interpolateFolderDropBackground(
            from: ThingBackground,
            to: ThingBackground,
            fraction: Float,
            evaluator: ArgbEvaluator
        ): ThingBackground {
            val startColor = evaluator.evaluate(fraction, from.color, to.color) as Int
            val endColor = evaluator.evaluate(fraction, from.endColor, to.endColor) as Int
            return if (startColor == endColor) {
                ThingBackground.pure(startColor)
            } else {
                ThingBackground.gradient(
                    startColor,
                    endColor,
                    if (fraction < 0.5f) from.orientation else to.orientation
                )
            }
        }

        private fun lightVariant(bg: ThingBackground): ThingBackground {
            return if (bg.mode === ThingBackground.Mode.PURE) {
                ThingBackground.pure(DisplayUtil.getLightColor(bg.color, mApp))
            } else {
                ThingBackground.gradient(
                    DisplayUtil.getLightColor(bg.color, mApp),
                    DisplayUtil.getLightColor(bg.endColor, mApp),
                    bg.orientation
                )
            }
        }

        private fun nextSummaryFolderDropBackgroundToken(card: CardView): Int {
            val token = (highlightedSummaryFolderTargetTokens[card] ?: 0) + 1
            highlightedSummaryFolderTargetTokens[card] = token
            return token
        }

        private fun syncSummaryFolderDropBackground(
            card: CardView,
            background: ThingBackground,
            token: Int,
            highlighted: Boolean
        ) {
            if (highlightedSummaryFolderTargetTokens[card] != token) return
            BackgroundUtil.applyCardBackground(card, background)
            highlightedSummaryFolderCurrentBackgrounds[card] = background
            highlightedSummaryFolderTargetAnimators.remove(card)
            if (!highlighted) {
                highlightedSummaryFolderTargetTokens.remove(card)
                highlightedSummaryFolderCurrentBackgrounds.remove(card)
            }
        }

        private fun endRecyclerViewItemAnimationsForFolderDrop() {
            mRecyclerView?.itemAnimator?.endAnimations()
        }

        private fun animateFolderDropCardScaleToNormal(card: View) {
            animateFolderDropCardScale(card, 1.0f)
        }

        private fun animateFolderDropCardScale(card: View, targetScale: Float) {
            val token = nextFolderDropCardScaleToken(card)
            card.animate().cancel()
            card.animate()
                .setListener(null)
                .withEndAction(null)
                .scaleX(targetScale)
                .scaleY(targetScale)
                .setDuration(FOLDER_DROP_TARGET_ANIM_DURATION)
                .withEndAction {
                    syncFolderDropCardScale(card, targetScale, token)
                }
                .setListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationCancel(animation: Animator) {
                        syncFolderDropCardScale(card, targetScale, token)
                    }

                    override fun onAnimationEnd(animation: Animator) {
                        syncFolderDropCardScale(card, targetScale, token)
                    }
                })
                .start()
        }

        private fun nextFolderDropCardScaleToken(card: View): Int {
            val token = (highlightedFolderTargetScaleTokens[card] ?: 0) + 1
            highlightedFolderTargetScaleTokens[card] = token
            return token
        }

        private fun syncFolderDropCardScale(
            card: View,
            targetScale: Float,
            token: Int
        ) {
            if (highlightedFolderTargetScaleTokens[card] != token) return
            card.scaleX = targetScale
            card.scaleY = targetScale
            card.animate().setListener(null)
            card.animate().withEndAction(null)
            if (targetScale == 1.0f) {
                highlightedFolderTargetScaleTokens.remove(card)
            }
        }

        private fun resetFolderDropCardScaleImmediately(card: View) {
            val token = nextFolderDropCardScaleToken(card)
            card.animate().cancel()
            syncFolderDropCardScale(card, 1.0f, token)
        }

        private fun getFolderDropTargetHolder(
            listPosition: Int
        ): BaseThingsAdapter.BaseThingViewHolder? {
            return mRecyclerView!!.findViewHolderForAdapterPosition(listPosition)
                as? BaseThingsAdapter.BaseThingViewHolder
        }

        private fun showFolderDropTargetOutlineOverlay(
            targetCard: View,
            background: ThingBackground,
            action: Int
        ) {
            removeFolderDropTargetOutlineDecorationImmediately()
            if (targetCard.width <= 0 || targetCard.height <= 0) return
            val outline = FolderDropOutlineDrawable(
                background,
                resources.getDimension(R.dimen.thing_card_corner_radius),
                if (action == FOLDER_DROP_ACTION_MOVE_TO_FOLDER) {
                    resources.displayMetrics.density * 3.0f
                } else {
                    resources.displayMetrics.density * 2.0f
                }
            )
            val gap = resources.displayMetrics.density * FOLDER_CREATE_OUTLINE_GAP_DP
            val targetScale = if (action == FOLDER_DROP_ACTION_CREATE) {
                FOLDER_CREATE_TARGET_SCALE
            } else {
                FOLDER_MOVE_TARGET_SCALE
            }
            val decoration = FolderDropOutlineDecoration(
                outline,
                targetCard,
                targetScale,
                gap
            )
            mRecyclerView!!.addItemDecoration(decoration)
            highlightedFolderTargetOutlineDecoration = decoration
            highlightedFolderTargetOutlineAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = FOLDER_DROP_TARGET_ANIM_DURATION
                addUpdateListener {
                    decoration.progress = it.animatedValue as Float
                    mRecyclerView!!.invalidate()
                }
                start()
            }
        }

        private fun animateThumbnailFolderDropOutline(
            holder: BaseThingsAdapter.BaseThingViewHolder,
            folder: ThingFolder,
            highlighted: Boolean
        ) {
            val content = holder.llContent ?: return
            animateThumbnailFolderDropOutline(content, folder, highlighted)
        }

        private fun animateFolderDropContentAlpha(
            content: View,
            folder: ThingFolder,
            highlighted: Boolean
        ) {
            content.animate().cancel()
            content.animate()
                .setListener(null)
                .withEndAction(null)
                .alpha(getFolderDropContentAlpha(folder, highlighted))
                .setDuration(FOLDER_DROP_TARGET_ANIM_DURATION)
                .start()
        }

        private fun resetFolderDropContentAlphaImmediately(
            content: View,
            folder: ThingFolder
        ) {
            content.animate().cancel()
            content.animate().setListener(null)
            content.animate().withEndAction(null)
            content.alpha = getFolderDropContentAlpha(folder, false)
        }

        private fun getFolderDropContentAlpha(
            folder: ThingFolder,
            highlighted: Boolean
        ): Float {
            if (highlighted || folderDropCommitInProgress) return 1.0f
            val currentMode = mModeManager!!.getCurrentMode()
            val dimUnselected = (
                currentMode == ModeManager.SELECTING ||
                    currentMode == ModeManager.MOVING
                ) && !folder.isSelected()
            return if (dimUnselected) 0.42f else 1.0f
        }

        private fun animateThumbnailFolderDropOutline(
            content: View,
            folder: ThingFolder,
            highlighted: Boolean
        ) {
            val density = resources.displayMetrics.density
            val normalStrokeWidth = (density * 1.5f).coerceAtLeast(1f)
            val highlightedStrokeWidth = (density * 3.2f).coerceAtLeast(normalStrokeWidth)
            val strokeBackground = folder.getBackground() ?: ThingBackground.pure(folder.getColor())
            val targetStrokeWidth = if (highlighted) {
                highlightedStrokeWidth
            } else {
                normalStrokeWidth
            }
            val startStrokeWidth = highlightedThumbnailFolderCurrentStrokeWidths[content]
                ?: if (highlighted) normalStrokeWidth else highlightedStrokeWidth
            val token = nextThumbnailFolderDropOutlineToken(content)
            highlightedThumbnailFolderTargetAnimators.remove(content)?.cancel()
            val outline = BackgroundUtil.GradientStrokeDrawable(
                strokeBackground,
                resources.getDimension(R.dimen.thing_card_corner_radius),
                startStrokeWidth.coerceAtLeast(1f)
            )
            content.background = outline
            val animator = ValueAnimator.ofFloat(
                startStrokeWidth,
                targetStrokeWidth
            ).apply {
                duration = FOLDER_DROP_TARGET_ANIM_DURATION
                addUpdateListener {
                    val width = it.animatedValue as Float
                    highlightedThumbnailFolderCurrentStrokeWidths[content] = width
                    outline.strokeWidthPx = width.coerceAtLeast(1f)
                }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        syncThumbnailFolderDropOutline(
                            content,
                            outline,
                            targetStrokeWidth,
                            token,
                            highlighted
                        )
                    }

                    override fun onAnimationCancel(animation: Animator) {
                        syncThumbnailFolderDropOutline(
                            content,
                            outline,
                            targetStrokeWidth,
                            token,
                            highlighted
                        )
                    }
                })
            }
            highlightedThumbnailFolderTargetAnimators[content] = animator
            animator.start()
        }

        private fun nextThumbnailFolderDropOutlineToken(content: View): Int {
            val token = (highlightedThumbnailFolderTargetTokens[content] ?: 0) + 1
            highlightedThumbnailFolderTargetTokens[content] = token
            return token
        }

        private fun syncThumbnailFolderDropOutline(
            content: View,
            outline: BackgroundUtil.GradientStrokeDrawable,
            strokeWidth: Float,
            token: Int,
            highlighted: Boolean
        ) {
            if (highlightedThumbnailFolderTargetTokens[content] != token) return
            outline.strokeWidthPx = strokeWidth.coerceAtLeast(1f)
            highlightedThumbnailFolderCurrentStrokeWidths[content] = strokeWidth
            highlightedThumbnailFolderTargetAnimators.remove(content)
            if (!highlighted) {
                highlightedThumbnailFolderTargetTokens.remove(content)
                highlightedThumbnailFolderCurrentStrokeWidths.remove(content)
            }
        }

        private fun resetThumbnailFolderDropOutlineImmediately(
            content: View,
            folder: ThingFolder
        ) {
            val density = resources.displayMetrics.density
            val strokeWidth = (density * 1.5f).coerceAtLeast(1f)
            val strokeBackground = folder.getBackground() ?: ThingBackground.pure(folder.getColor())
            val token = nextThumbnailFolderDropOutlineToken(content)
            highlightedThumbnailFolderTargetAnimators.remove(content)?.cancel()
            val outline = BackgroundUtil.GradientStrokeDrawable(
                strokeBackground,
                resources.getDimension(R.dimen.thing_card_corner_radius),
                strokeWidth
            )
            content.background = outline
            syncThumbnailFolderDropOutline(
                content,
                outline,
                strokeWidth,
                token,
                false
            )
        }

        private fun clearFolderDropTargetOutlineOverlay() {
            val decoration = highlightedFolderTargetOutlineDecoration ?: return
            val recyclerView = mRecyclerView ?: return
            val startProgress = decoration.progress
            highlightedFolderTargetOutlineDecoration = null
            highlightedFolderTargetOutlineAnimator?.cancel()
            highlightedFolderTargetOutlineAnimator = null
            if (startProgress <= 0f) {
                removeFolderDropTargetOutlineDecoration(decoration)
                return
            }
            ValueAnimator.ofFloat(
                startProgress,
                0f
            ).apply {
                duration = FOLDER_DROP_TARGET_ANIM_DURATION
                var removed = false
                fun removeOnce() {
                    if (removed) return
                    removed = true
                    removeFolderDropTargetOutlineDecoration(decoration)
                }
                addUpdateListener {
                    decoration.progress = it.animatedValue as Float
                    recyclerView.invalidate()
                }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        removeOnce()
                    }

                    override fun onAnimationCancel(animation: Animator) {
                        removeOnce()
                    }
                })
                start()
            }
        }

        private fun removeFolderDropTargetOutlineDecorationImmediately() {
            highlightedFolderTargetOutlineAnimator?.cancel()
            highlightedFolderTargetOutlineAnimator = null
            val decoration = highlightedFolderTargetOutlineDecoration ?: return
            highlightedFolderTargetOutlineDecoration = null
            removeFolderDropTargetOutlineDecoration(decoration)
        }

        private fun removeFolderDropTargetOutlineDecoration(
            decoration: FolderDropOutlineDecoration
        ) {
            val recyclerView = mRecyclerView ?: return
            recyclerView.post {
                recyclerView.removeItemDecoration(decoration)
                recyclerView.invalidate()
            }
        }

        private fun canMove(fromListPosition: Int, toListPosition: Int): Boolean {
            return mThingManager!!.canMoveListEntry(fromListPosition, toListPosition)
        }

        override fun isLongPressDragEnabled(): Boolean = false

        override fun isItemViewSwipeEnabled(): Boolean {
            return mApp!!.getStatus() == Def.ThingStatus.UNDERWAY
                && mModeManager!!.getCurrentMode() != ModeManager.SELECTING
                && !mOverlayDragActive
                && !mThingManager!!.isThingsEmpty()
                && !mIsNewItemShiningBorderActive
        }

        override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
            val itemView = viewHolder.itemView
            // 左滑（完成）才可能是粒子消散；右滑（开始做事）一直是滑动淡出，回位也只能滑回来。
            val particles = direction == ItemTouchHelper.START
            val stays = { pos: Int ->
                // 卡片真的离开了屏幕才需要回位。右滑（开始做事）实测走到这一步时位移已经归零、
                // 透明度也满了，再播一段滑入就是凭空多出来的动画。
                val displaced = itemView.translationX != 0f || itemView.alpha < 0.99f
                if (displaced) mSwipeReturn.start(pos, particles)
            }
            if (mSwipeParticleAnimator.finishSwipe(itemView, mRecyclerView!!.width) {
                    completeThingSwipe(viewHolder, direction, stays)
                }) return
            completeThingSwipe(viewHolder, direction, stays)
        }

        /** [stays] 由「这张卡片留在列表里」的每一条分支调用，用来播回位动画。 */
        private fun completeThingSwipe(
            viewHolder: RecyclerView.ViewHolder, direction: Int, stays: (Int) -> Unit
        ) {
            val listPosition = viewHolder.adapterPosition
            if (listPosition <= 0) {
                stays(listPosition)
                return
            }
            if (mThingManager!!.getThingListEntry(listPosition) !is ThingListEntry.ThingEntry) {
                mAdapter!!.notifyItemChanged(listPosition)
                stays(listPosition)
                return
            }

            val thingIndex = mThingManager!!.getThingIndexForListPosition(listPosition)
            if (thingIndex <= 0) {
                stays(listPosition)
                return
            }

            val thingToSwipe: Thing = mThingManager!!.getThingAtListPosition(listPosition)
                ?: run { stays(listPosition); return }
            val id = thingToSwipe.id
            @Thing.Type val thingType = thingToSwipe.type
            if (thingType > Thing.NOTIFICATION_GOAL) {
                // without this line, the item will disappear and leave a white space...
                mAdapter!!.notifyItemChanged(listPosition)
                stays(listPosition)
                return
            }

            if (needsThingSwipePrivacyAuthentication(thingToSwipe)) {
                mAdapter!!.notifyItemChanged(listPosition)
                stays(listPosition)
                authenticateThingSwipe(thingToSwipe, direction) {
                    // 认证期间卡片已经回到原位，之后无论去留都不再需要接管。
                    performThingSwipe(thingToSwipe, thingIndex, listPosition, direction) {}
                    swiped = true
                }
                return
            }

            performThingSwipe(thingToSwipe, thingIndex, listPosition, direction, stays)
            swiped = true
        }

        private fun needsThingSwipePrivacyAuthentication(thing: Thing): Boolean {
            // 与列表显示口径（isThingEffectivelyPrivate）一致：已认证当前私密文件夹后，里面的
            // 记事既已解锁显示，右滑完成/开始做就不再二次验证（访问即信任）。
            // 同理：本会话已单独认证过该私密记事（如先点开过它）也免二次验证。
            return (thing.isPrivate() || mThingManager!!.isCurrentFolderEffectivelyPrivate())
                && !mThingManager!!.isCurrentFolderPrivacyAuthenticated()
                && !mThingManager!!.isThingPrivacyAuthenticated(thing.id)
        }

        private fun authenticateThingSwipe(
            thing: Thing,
            direction: Int,
            onAuthenticated: () -> Unit
        ) {
            val cp: String? = getSharedPreferences(Def.Meta.PREFERENCES_NAME, MODE_PRIVATE)
                .getString(Def.Meta.KEY_PRIVATE_PASSWORD, null)
            val title = if (direction == ItemTouchHelper.START) {
                getString(R.string.finish_private_thing_by_swipe)
            } else {
                getString(R.string.start_doing_full_title)
            }
            AuthenticationHelper.authenticate(
                this@ThingsActivity,
                thing.getBackground(),
                title,
                cp,
                object : AuthenticationHelper.AuthenticationCallback {
                    override fun onAuthenticated() {
                        // 会话级记事认证：右滑认证过后本会话再访问该记事免二次验证。
                        mThingManager!!.markThingPrivacyAuthenticated(thing.id)
                        onAuthenticated()
                    }

                    override fun onCancel() {}
                }
            )
        }

        private fun performThingSwipe(
            thingToSwipe: Thing,
            thingIndex: Int,
            listPosition: Int,
            direction: Int,
            stays: (Int) -> Unit
        ) {
            val id = thingToSwipe.id
            @Thing.Type val thingType = thingToSwipe.type
            prepareBeforeSwipingThing(id, thingType)

            if (direction == ItemTouchHelper.START) {
                if (App.getDoingThingId() == id) {
                    DoingService.sSendBroadcastToUpdateMainUi = false
                }
                if (thingType == Thing.HABIT) {
                    tryToFinishHabitOnceBySwiping(thingToSwipe, thingIndex, listPosition, stays)
                } else {
                    tryToFinishOtherBySwiping(thingToSwipe, thingIndex, listPosition, stays)
                }
            } else {
                if (thingType == Thing.HABIT) {
                    val habit: Habit? = HabitDAO.getInstance(mApp)!!.getHabitById(id)
                    if (habit != null && habit.isPaused()) {
                        mNormalSnackbar!!.setMessage(R.string.alert_habit_paused)
                        mNormalSnackbar!!.show()
                        stays(listPosition)
                        return
                    }
                }
                mAdapter!!.notifyItemChanged(listPosition)
                stays(listPosition)
                if (App.getDoingThingId() == thingToSwipe.id) {
                    Toast.makeText(
                        this@ThingsActivity, R.string.start_doing_doing_this_thing,
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    if (ThingPrivacyResolver.isEffectivelyPrivate(this@ThingsActivity, thingToSwipe)) {
                        val helper = ThingDoingHelper(this@ThingsActivity, thingToSwipe)
                        helper.tryToOpenStartDoingActivityUser(thingToSwipe.getBackground())
                    } else {
                        val helper = ThingDoingHelper(this@ThingsActivity, thingToSwipe)
                        helper.tryToOpenStartDoingActivityUser()
                    }
                }
            }
        }

        private fun commitFolderDropAfterClear(
            folderDrop: PendingFolderDrop,
            commitVisual: FolderDropCommitVisual?
        ) {
            if (folderDrop.action == FOLDER_DROP_ACTION_MOVE_TO_FOLDER) {
                val targetFolderId = folderDrop.targetFolderId
                val onCommitted: (Boolean) -> Unit = { committed ->
                    if (committed) {
                        restoreFolderDropSourceViewLater(commitVisual)
                        playFolderDropCommitVisual(commitVisual) {
                            rebindHomeListAfterFolderDropModeExit()
                        }
                    } else {
                        restoreFolderDropVisualImmediately(commitVisual)
                        rebindHomeListAfterFolderDropModeExit()
                    }
                }
                if (targetFolderId == null) {
                    restoreFolderDropVisualImmediately(commitVisual)
                    rebindHomeListAfterFolderDropModeExit()
                } else if (folderDrop.sourceThingId != null) {
                    commitMoveThingIntoFolderDrop(
                        folderDrop.sourceThingId,
                        targetFolderId,
                        onCommitted
                    )
                } else if (folderDrop.sourceFolderId != null) {
                    commitMoveFolderIntoFolderDrop(
                        folderDrop.sourceFolderId,
                        targetFolderId,
                        onCommitted
                    )
                } else {
                    restoreFolderDropVisualImmediately(commitVisual)
                    rebindHomeListAfterFolderDropModeExit()
                }
            } else {
                val targetThingId = folderDrop.targetThingId
                val sourceThingId = folderDrop.sourceThingId
                val createdDrop = if (sourceThingId != null && targetThingId != null) {
                    commitCreateThingFolderDrop(
                        sourceThingId,
                        targetThingId,
                        folderDrop.background ?: ThingBackground.fromRandom()
                    )
                } else {
                    null
                }
                if (createdDrop != null) {
                    restoreFolderDropSourceViewLater(commitVisual)
                    playFolderDropCommitVisual(commitVisual) {
                        rebindHomeListAfterFolderDropModeExit()
                        showCreateThingFolderNameDialog(createdDrop)
                    }
                } else {
                    restoreFolderDropVisualImmediately(commitVisual)
                    rebindHomeListAfterFolderDropModeExit()
                }
            }
        }

        private fun restoreClearedDragCardScale(view: View) {
            view.animate().cancel()
            if (!view.isAttachedToWindow) {
                view.scaleX = 1.0f
                view.scaleY = 1.0f
                return
            }
            if (view.scaleX == 1.0f && view.scaleY == 1.0f) return
            view.animate()
                .setListener(null)
                .withEndAction(null)
                .scaleX(1.0f)
                .scaleY(1.0f)
                .setDuration(CLEARED_DRAG_SCALE_RECOVERY_DURATION)
                .withEndAction {
                    view.scaleX = 1.0f
                    view.scaleY = 1.0f
                }
                .start()
        }

        override fun clearView(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder) {
            mSwipeParticleAnimator.reset(viewHolder.itemView)
            super.clearView(recyclerView, viewHolder)
            viewHolder.itemView.setTag(R.id.tag_thing_card_finger_down, false)
            viewHolder.itemView.setTag(R.id.tag_thing_card_drag_active, false)
            restoreClearedDragCardScale(viewHolder.itemView)
            clearActiveTouchItemZ(viewHolder.itemView)
            viewHolder.itemView.alpha = 1.0f
            preparedFolderDropCommitVisual = null
            activeDragViewHolder = null
            lastFolderDropSourceLeftInRoot = null
            lastFolderDropSourceTopInRoot = null
            folderDropCommitInProgress = false
            moved = false
            firstMove = true
            swiped = false
            hasSwipedRight = false
            activeDragStartListPosition = RecyclerView.NO_POSITION
            activeDragStableId = Long.MIN_VALUE
        }

        var hasSwipedRight: Boolean = false

        override fun onChildDraw(
            c: Canvas, recyclerView: RecyclerView,
            viewHolder: RecyclerView.ViewHolder, dX: Float, dY: Float,
            actionState: Int, isCurrentlyActive: Boolean
        ) {
            var particleSwipe = false
            if (actionState == ItemTouchHelper.ACTION_STATE_SWIPE) {
                if (dX > 0f) mSwipeParticleAnimator.reset(viewHolder.itemView)
                else if (ThingAnimationPreferences.swipe(this@ThingsActivity) ==
                    ThingAnimationPreferences.SWIPE_PARTICLE &&
                    mThingManager!!.getThingListEntry(viewHolder.adapterPosition) is ThingListEntry.ThingEntry) {
                    val holder = viewHolder as BaseThingsAdapter.BaseThingViewHolder
                    val thing = mThingManager!!.getThingAtListPosition(viewHolder.adapterPosition)
                    holder.flDoing!!.alpha = 1f
                    if (thing?.id != App.getDoingThingId()) holder.flDoing.visibility = View.GONE
                    particleSwipe = mSwipeParticleAnimator.draw(viewHolder.itemView, dX)
                }
            }
            // 右滑触发"开始做事"时卡片不跟手平移，只保留 flDoing 蒙层的出现与透明度变化。
            // 粒子在卡片原位消散；准备期间保留真实卡片，逻辑位移仍由 ItemTouchHelper 的 dX 跟踪。
            val translationDX =
                if (particleSwipe || (actionState == ItemTouchHelper.ACTION_STATE_SWIPE && dX > 0f)) 0f else dX
            super.onChildDraw(
                c, recyclerView, viewHolder, translationDX, dY, actionState, isCurrentlyActive
            )
            if (actionState == ItemTouchHelper.ACTION_STATE_SWIPE && isCurrentlyActive && !particleSwipe) {
                keepActiveTouchItemAboveSiblings(recyclerView, viewHolder.itemView)
            }
            if (actionState == ItemTouchHelper.ACTION_STATE_SWIPE) {
                val displayWidth = DisplayUtil.getDisplaySize(mApp).x
                val v: View = viewHolder.itemView
                val holder = viewHolder as BaseThingsAdapter.BaseThingViewHolder
                val listPosition = viewHolder.adapterPosition
                val thing: Thing = mThingManager!!.getThingAtListPosition(listPosition) ?: return
                if (dX < 0) {
                    holder.flDoing!!.alpha = 1.0f
                    if (App.getDoingThingId() != thing.id) {
                        holder.flDoing.visibility = View.GONE
                    }
                    if (!particleSwipe) v.alpha = (1.0f + dX / v.right).coerceIn(0f, 1f)
                } else if (dX > 0) {
                    if (App.getDoingThingId() == thing.id) {
                        swiped = true
                        return
                    }

                    holder.flDoing!!.visibility = View.VISIBLE
                    if (!hasSwipedRight) {
                        // 铺满由 InterceptTouchCardView.onMeasure 保证；这里触发一次重测并按当前
                        // 高度算图标 / 文字缩放。
                        holder.flDoing.requestLayout()
                        holder.applyDoingCoverScale()
                        hasSwipedRight = true
                    }

                    var alpha: Float = dX / (displayWidth - v.left) * 2
                    if (alpha > 1.0f) alpha = 1.0f
                    holder.flDoing.alpha = alpha
                } else {
                    if (!particleSwipe) v.alpha = 1.0f
                    holder.flDoing!!.alpha = 1.0f
                    if (App.getDoingThingId() != thing.id) {
                        holder.flDoing.visibility = View.GONE
                    }
                }
                swiped = dX != 0f
            }
        }

        private fun keepActiveTouchItemAboveSiblings(
            recyclerView: RecyclerView,
            activeView: View
        ) {
            val zOffset = resources.displayMetrics.density * ACTIVE_TOUCH_ITEM_Z_OFFSET_DP
            var maxSiblingZ = 0.0f
            for (i in 0 until recyclerView.childCount) {
                val child = recyclerView.getChildAt(i)
                if (child === activeView) continue
                maxSiblingZ = max(maxSiblingZ, child.z)
            }
            val targetTranslationZ = (maxSiblingZ + zOffset - activeView.elevation)
                .coerceAtLeast(0.0f)
            if (abs(activeView.translationZ - targetTranslationZ) > 0.5f) {
                activeView.translationZ = targetTranslationZ
            }
        }

        private fun clearActiveTouchItemZ(activeView: View) {
            activeView.translationZ = 0.0f
        }

        private fun updatePendingFolderDropFromDraggedTopLeft(
            viewHolder: RecyclerView.ViewHolder
        ) {
            val target = findFolderDropTargetUnderDraggedTopLeft(viewHolder)
            if (target == null) {
                clearPendingFolderDrop()
                return
            }
            updateFolderDropHoverCandidate(
                buildFolderDropHoverCandidate(viewHolder, target)
            )
        }

        private fun updateFolderDropHoverCandidate(
            candidate: FolderDropHoverCandidate?
        ) {
            if (candidate == null) {
                clearPendingFolderDrop()
                return
            }
            val now = SystemClock.uptimeMillis()
            if (mRecyclerView!!.isComputingLayout
                || mRecyclerView!!.itemAnimator?.isRunning == true
            ) {
                if (pendingFolderDrop != null && isPendingFolderDropFor(candidate)
                    && !mRecyclerView!!.isComputingLayout
                ) {
                    endRecyclerViewItemAnimationsForFolderDrop()
                    return
                }
                if (!isSameFolderDropCandidate(folderDropHoverCandidate, candidate)) {
                    folderDropHoverCandidate = candidate
                }
                folderDropHoverStartedAt = now
                folderDropHoverFrameCount = 0
                clearPendingFolderDrop(resetHover = false)
                return
            }
            if (!isSameFolderDropCandidate(folderDropHoverCandidate, candidate)) {
                folderDropHoverCandidate = candidate
                folderDropHoverStartedAt = now
                folderDropHoverFrameCount = 1
                clearPendingFolderDrop(resetHover = false)
                return
            }
            folderDropHoverFrameCount += 1
            val hoverDuration = now - folderDropHoverStartedAt
            if (hoverDuration < FOLDER_DROP_HOVER_ARM_DELAY_MS
                || folderDropHoverFrameCount < FOLDER_DROP_HOVER_ARM_MIN_FRAMES
            ) {
                if (pendingFolderDrop != null && !isPendingFolderDropFor(candidate)) {
                    clearPendingFolderDrop(resetHover = false)
                }
                return
            }
            if (!isPendingFolderDropFor(candidate)) {
                setPendingFolderDrop(candidate)
            } else if (pendingFolderDrop?.targetListPosition != candidate.targetListPosition) {
                setPendingFolderDrop(candidate)
            }
        }

        private fun findFolderDropTargetUnderDraggedTopLeft(
            viewHolder: RecyclerView.ViewHolder
        ): RecyclerView.ViewHolder? {
            val source = viewHolder.itemView
            val x = getScaledViewLeftInRecycler(source)
            val y = getScaledViewTopInRecycler(source)
            val minPenetration = this@ThingsActivity.getFolderDropTargetInsetPx()
            for (i in 0 until mRecyclerView!!.childCount) {
                val child = mRecyclerView!!.getChildAt(i)
                if (child === source) continue
                val holder = mRecyclerView!!.getChildViewHolder(child)
                if (holder.adapterPosition == RecyclerView.NO_POSITION) continue
                val childLeft = child.left + child.translationX
                val childTop = child.top + child.translationY
                val childRight = child.right + child.translationX
                val childBottom = child.bottom + child.translationY
                val horizontalInset = min(
                    minPenetration,
                    ((childRight - childLeft) - 1f) / 2f
                ).coerceAtLeast(0f)
                val verticalInset = min(
                    minPenetration,
                    ((childBottom - childTop) - 1f) / 2f
                ).coerceAtLeast(0f)
                if (x >= childLeft + horizontalInset
                    && x < childRight - horizontalInset
                    && y >= childTop + verticalInset
                    && y < childBottom - verticalInset
                ) {
                    return holder
                }
            }
            return null
        }

        private fun getScaledViewLeftInRecycler(view: View): Float {
            return view.left + view.translationX + view.pivotX * (1f - view.scaleX)
        }

        private fun getScaledViewTopInRecycler(view: View): Float {
            return view.top + view.translationY + view.pivotY * (1f - view.scaleY)
        }
    }

    private fun prepareBeforeSwipingThing(id: Long, @Thing.Type thingType: Int) {
        if (mNormalSnackbar!!.isShowing()) {
            mNormalSnackbar!!.dismiss()
        }

        SystemNotificationUtil.cancelNotification(id, thingType, mApp)
        mThingsIdsToUpdateWidget!!.add(id)
    }

    private fun tryToFinishHabitOnceBySwiping(
        thingToSwipe: Thing,
        thingIndex: Int,
        listPosition: Int,
        stays: (Int) -> Unit
    ) {
        val id = thingToSwipe.id
        if (App.getDoingThingId() == id) {
            DoingService.sStopReason = DoingRecord.STOP_REASON_FINISH
        }

        @Thing.Type val thingType = thingToSwipe.type
        val habitDAO: HabitDAO = HabitDAO.getInstance(mApp)!!
        val habit: Habit? = habitDAO.getHabitById(id)
        if (habit != null) {
            if (habit.allowFinish()) {
                val thingContent: String = thingToSwipe.content!!
                if (CheckListHelper.isCheckListStr(thingContent)) {
                    val thing = Thing(thingToSwipe)
                    thing.content = thingContent.replace(
                        (CheckListHelper.SIGNAL + "1").toRegex(),
                        CheckListHelper.SIGNAL + "0"
                    )
                    mThingManager!!.update(thingType, thing, thingIndex, false)
                    mThingManager!!.getThings()!![thingIndex] = thing
                }
                habitDAO.finishOneTime(habit)
            } else {
                dismissSnackbars()
                if (habit.isPaused()) {
                    mNormalSnackbar!!.setMessage(R.string.alert_habit_paused)
                } else if (habit.record!!.isEmpty() && habit.remindedTimes == 0) {
                    mNormalSnackbar!!.setMessage(R.string.alert_cannot_finish_habit_first_time)
                } else {
                    mNormalSnackbar!!.setMessage(R.string.alert_cannot_finish_habit_more_times)
                }
                mNormalSnackbar!!.show()
                if (App.getDoingThingId() == id) {
                    DoingService.sStopReason = DoingRecord.STOP_REASON_CANCEL_USER
                }
            }
        }

        if (App.getDoingThingId() == id) {
            val justFinishIntent = Intent(DoingActivity.BROADCAST_ACTION_JUST_FINISH)
            justFinishIntent.setPackage(packageName)
            sendBroadcast(justFinishIntent)
            stopService(Intent(this@ThingsActivity, DoingService::class.java))
            App.setDoingThingId(-1L)
        }

        // 习惯左滑只是记一次打卡，卡片始终留在列表里。
        mAdapter!!.notifyItemChanged(listPosition)
        stays(listPosition)
        mDrawerHeader!!.updateCompletionRate()
    }

    private fun tryToFinishOtherBySwiping(
        thingToSwipe: Thing,
        thingIndex: Int,
        listPosition: Int,
        stays: (Int) -> Unit
    ) {
        @Thing.State val state = thingToSwipe.state
        val location = thingToSwipe.location

        if (App.getDoingThingId() == thingToSwipe.id) {
            DoingService.sStopReason = DoingRecord.STOP_REASON_FINISH
            val justFinishIntent2 = Intent(DoingActivity.BROADCAST_ACTION_JUST_FINISH)
            justFinishIntent2.setPackage(packageName)
            sendBroadcast(justFinishIntent2)
            stopService(Intent(this@ThingsActivity, DoingService::class.java))
            App.setDoingThingId(-1L)
        }

        val changed = mThingManager!!.updateState(
            thingToSwipe, thingIndex, location,
            state, Thing.FINISHED, false, true
        )
        mScrollCausedByFinger = false

        if (App.isSearching) {
            if (isSearchResultEmpty()) {
                handleSearchResults()
            }
        }

        celebrateHabitGoalFinish(thingToSwipe, state, Thing.FINISHED)
        if (changed) {
            // 记事仍留在当前列表（例如目标换了状态显示）。
            mAdapter!!.notifyItemChanged(listPosition)
            stays(listPosition)
            updateUIAfterStateUpdated(
                Thing.FINISHED,
                mRecyclerView!!.itemAnimator!!.changeDuration, true
            )
        } else {
            mAdapter!!.notifyItemRemoved(listPosition)
            updateUIAfterStateUpdated(
                Thing.FINISHED,
                mRecyclerView!!.itemAnimator!!.removeDuration, true
            )
        }
    }

    private fun getSingleSelectedFolder(): ThingFolder? {
        return (mThingManager!!.getSingleSelectedEntry()
                as? ThingListEntry.FolderEntry)?.folder
    }

    /**
     * Unified "move to folder" for the current selection. Things-only and
     * single-folder selections reuse the existing dialogs; multi-folder or mixed
     * selections open one dialog whose forbidden targets are the union of every
     * selected Folder and its descendants, then move Things and Folders together.
     */
    private fun confirmMoveSelected() {
        val selectedThings = mThingManager!!.getSelectedThings()?.filterNotNull()
            ?.filter { it.type in Thing.NOTE..Thing.GOAL && it.state == Thing.UNDERWAY } ?: emptyList()
        val selectedFolders = mThingManager!!.getSelectedFolders().toList()
        if (selectedThings.isEmpty() && selectedFolders.isEmpty()) return
        if (selectedFolders.isEmpty()) {
            showMoveSelectedThingsDialog()
            return
        }
        if (selectedThings.isEmpty() && selectedFolders.size == 1) {
            showMoveThingFolderDialog(selectedFolders.first())
            return
        }

        val forbidden = HashSet<Long>()
        for (folder in selectedFolders) {
            forbidden.addAll(getForbiddenFolderMoveTargetIds(folder))
        }
        val dialog = MoveToThingFolderDialogFragment()
        // 多选 / 混合，用当前文件夹色（根目录 accent 渐变）。
        dialog.setAccentBackground(selectionDialogBackground())
        dialog.setHasAnyFolder(mThingManager!!.hasAnyFolder())
        dialog.setFolders(
            mThingManager!!.getDrawerFolders(),
            getCommonSelectedMoveSourceFolderId(selectedThings, selectedFolders),
            forbidden
        )
        dialog.setListener(object : MoveToThingFolderDialogFragment.Listener {
            override fun onMoveTargetConfirmed(targetFolderId: Long?) {
                moveSelectedMixedToFolder(selectedThings, selectedFolders, targetFolderId)
            }

            override fun shouldAuthenticateBeforeExpand(folder: ThingFolder): Boolean {
                return shouldAuthenticateTransientPrivateFolderExpansion(folder)
            }

            override fun onAuthenticateFolderExpand(
                folder: ThingFolder,
                onAuthenticated: () -> Unit
            ) {
                authenticateThingFolder(folder, R.string.expand_private_thing_folder) {
                    onAuthenticated()
                }
            }
        })
        dialog.show(supportFragmentManager, MoveToThingFolderDialogFragment.TAG)
    }

    private fun moveSelectedMixedToFolder(
        selectedThings: List<Thing>,
        selectedFolders: List<ThingFolder>,
        targetFolderId: Long?
    ) {
        val needAuth = needsSelectedThingsMovePrivacyAuthentication(selectedThings, targetFolderId) ||
            selectedFolders.any { needsFolderMovePrivacyAuthentication(it, targetFolderId) }
        authenticatePrivateMoveIfNeeded(
            needAuth, App.defaultAccentBackground,
            foldersToAuthenticate = selectedThings.map { it.folderId } +
                selectedFolders.map { it.id } + targetFolderId,
            thingsToAuthenticate = selectedThings.map { it.id }
        ) {
            val moveSources = ArrayList<FolderMenuMoveSource>()
            moveSources.addAll(
                selectedThings
                    .filter { it.folderId != targetFolderId }
                    .map { folderMenuMoveSource(it) }
            )
            moveSources.addAll(
                selectedFolders
                    .filter { it.parentFolderId != targetFolderId }
                    .map { folderMenuMoveSource(it) }
            )
            moveEntriesToFolderWithVisualUpdate(
                moveSources,
                targetFolderId
            ) {
                var changed = mThingManager!!.moveSelectedThingsIntoFolder(
                    targetFolderId,
                    reload = false
                )
                for (folder in selectedFolders) {
                    if (folder.parentFolderId != targetFolderId) {
                        if (mThingManager!!.moveFolderIntoFolder(
                                folder,
                                targetFolderId,
                                reload = false
                            )
                        ) {
                            changed = true
                        }
                    }
                }
                changed
            }
        }
    }

    /** Batch sticky for the current selection: set all sticky unless all already are. */
    private fun toggleSelectedStickyBatch() {
        val thingIds = mThingManager!!.getSelectedThings()?.filterNotNull()?.map { it.id } ?: emptyList()
        val folderIds = mThingManager!!.getSelectedFolders().map { it.id }
        if (thingIds.isEmpty() && folderIds.isEmpty()) return
        val things = thingIds.mapNotNull { mThingManager!!.getThingById(it) }
        val folders = folderIds.mapNotNull { mThingManager!!.getFolderById(it) }
        val allSticky = things.all { it.location < 0 } && folders.all { it.location < 0 }
        val targetSticky = !allSticky
        mModeManager!!.backNormalMode(0)
        mRecyclerView!!.postDelayed({
            for (id in thingIds) {
                val thingIndex = mThingManager!!.getPosition(id)
                if (thingIndex < 0) continue
                val thing = mThingManager!!.getThings()!![thingIndex] ?: continue
                if ((thing.location < 0) == targetSticky) continue
                if (targetSticky) {
                    mThingManager!!.stickyThingOnTop(
                        thing,
                        thingIndex,
                        rebuildEntries = false
                    )
                } else {
                    mThingManager!!.cancelStickyThing(
                        thing,
                        thingIndex,
                        rebuildEntries = false
                    )
                }
            }
            for (id in folderIds) {
                val folder = mThingManager!!.getFolderById(id) ?: continue
                if ((folder.location < 0) != targetSticky) {
                    mThingManager!!.toggleFolderSticky(folder, reload = false)
                }
            }
            mThingManager!!.rebuildCurrentThingListEntries()
            mAdapter!!.setShouldThingsAnimWhenAppearing(false)
            mAdapter!!.notifyDataSetChanged()
            updateEmptyStateForCurrentSearchState()
            refreshActivitySurfaceAndHeader()
            mDrawerHeader!!.updateTexts()
            updateDrawerFolderItems()
        }, 160)
    }

    /** Batch privacy for the current selection: set all private unless all already are. */
    private fun toggleSelectedPrivateBatch() {
        val thingIds = mThingManager!!.getSelectedThings()?.filterNotNull()?.map { it.id } ?: emptyList()
        val folderIds = mThingManager!!.getSelectedFolders().map { it.id }
        if (thingIds.isEmpty() && folderIds.isEmpty()) return
        val things = thingIds.mapNotNull { mThingManager!!.getThingById(it) }
        val folders = folderIds.mapNotNull { mThingManager!!.getFolderById(it) }
        val allPrivate = things.all { it.isPrivate() } && folders.all { it.isPrivate }
        val targetPrivate = !allPrivate
        if (targetPrivate) {
            if (!hasPrivatePassword()) {
                val thing = things.firstOrNull()
                if (thing != null) {
                    warnNoPasswordForPrivateThing(thing)
                } else {
                    folders.firstOrNull()?.let { warnNoPasswordForPrivateFolder(it) }
                }
                return
            }
            applySelectedPrivateBatch(thingIds, folderIds, true)
        } else {
            // 取消私密遵循“访问即信任”：选中项本会话全部已认证则免验直接取消；仅当含未认证的有效
            // 私密项时才弹验证（复用状态变更同款判定，与文件夹 overflow 取消、移动口径一致）。取消后
            // 这些项由私密变公开，无需 mark 认证（applySelectedPrivateBatch 取消分支会清其会话认证）。
            if (!needsSelectedStateChangePrivacyAuthentication(things, folders)) {
                applySelectedPrivateBatch(thingIds, folderIds, false)
                return
            }
            val cp = getSharedPreferences(Def.Meta.PREFERENCES_NAME, MODE_PRIVATE)
                .getString(Def.Meta.KEY_PRIVATE_PASSWORD, null) ?: return
            AuthenticationHelper.authenticate(
                this,
                App.defaultAccentBackground,
                HomeActionWordingHelper.privateTitle(
                    this, allPrivate = true,
                    hasThing = things.isNotEmpty(), hasFolder = folders.isNotEmpty()
                ),
                cp,
                object : AuthenticationHelper.AuthenticationCallback {
                    override fun onAuthenticated() {
                        applySelectedPrivateBatch(thingIds, folderIds, false)
                    }

                    override fun onCancel() {}
                })
        }
    }

    private fun applySelectedPrivateBatch(
        thingIds: List<Long>,
        folderIds: List<Long>,
        makePrivate: Boolean
    ) {
        var skipped = 0
        for (id in thingIds) {
            val thing = mThingManager!!.getThingById(id) ?: continue
            if (makePrivate) {
                if (thing.isPrivate()) continue
                if (thing.id == App.getDoingThingId()) { skipped++; continue }
                val title = thing.getTitleToDisplay()?.trim().orEmpty()
                thing.title = Thing.PRIVATE_THING_PREFIX + title
            } else {
                if (!thing.isPrivate()) continue
                thing.title = thing.getTitleToDisplay()
                // 取消私密：移除会话认证，避免同会话重新设私密时被误揭示（与文件夹取消私密对称）。
                mThingManager!!.clearThingPrivacyAuthenticated(thing.id)
            }
            val thingIndex = mThingManager!!.getPosition(thing.id)
            if (thingIndex >= 0) {
                mThingManager!!.update(thing.type, thing, thingIndex, false)
            }
        }
        for (id in folderIds) {
            val folder = mThingManager!!.getFolderById(id) ?: continue
            if (folder.isPrivate != makePrivate) {
                mThingManager!!.updateFolderPrivate(folder, makePrivate, reload = false)
            }
        }
        mModeManager!!.backNormalMode(0)
        loadThingsForCurrentSearchState()
        mAdapter!!.setShouldThingsAnimWhenAppearing(false)
        mAdapter!!.notifyDataSetChanged()
        updateEmptyStateForCurrentSearchState()
        refreshActivitySurfaceAndHeader()
        mDrawerHeader!!.updateTexts()
        updateDrawerFolderItems()
        AppWidgetHelper.updateAllThingsListAppWidgets(this)
        SystemNotificationUtil.tryToCreateThingOngoingNotification(mApp)
        if (skipped > 0) {
            Toast.makeText(
                this, getString(R.string.private_batch_skipped), Toast.LENGTH_SHORT
            ).show()
        }
    }

    /**
     * 选择模式的「分享」：打开与详情页同一个分享界面（决策 2026-09-24）——选中的卡片叠在上方，
     * 下方是碰一碰与「文本与图片」「长截图」「记事文件」。
     *
     * 选中项可以含文件夹（只在「正在进行」列表里，决策 2026-09-28）：文件夹连同子树里列表看得到的内容一起分享
     * （[ThingShareContentBuilder]）。
     *
     * 私密鉴权在打开之前做（ADR-0011：集中入口在调用方），判定与
     * [exportSelectedThingsWithPrivacyAuth] 相同：内容会明文离开本机，要分享的内容里有有效私密的记事或文件夹
     * （含子树）时先鉴权一次。取消时选择保留。
     */
    private fun shareSelectedThings() {
        if (mTapShareOverlay != null) {
            return
        }
        val manager = mThingManager!!
        val folderDao = ThingFolderDAO.getInstance(this)!!
        val mask = manager.getActiveTypeFilterMask()
        // 按列表里的先后排：叠放时最上面一张是列表里最靠前的那一项
        val selected = manager.getThingListEntries().orEmpty().filter { entry ->
            when (entry) {
                is ThingListEntry.ThingEntry -> entry.thing.type != Thing.HEADER && entry.thing.isSelected()
                is ThingListEntry.FolderEntry -> entry.folder.isSelected()
            }
        }
        if (selected.isEmpty()) {
            return
        }
        val nodes = ArrayList<ThingShareContent.Node>()
        val sources = ArrayList<TapShareOverlay.Source>()
        val folderEntries = HashMap<Long, ThingListEntry.FolderEntry>()
        var hasPrivate = false
        for (entry in selected) {
            when (entry) {
                is ThingListEntry.ThingEntry -> {
                    // 碰一碰的记事文件在后台线程写，交出去的是副本，列表里的对象照常由界面使用
                    nodes.add(ThingShareContent.ThingNode(Thing(entry.thing)))
                    hasPrivate = hasPrivate || ThingPrivacyResolver.isEffectivelyPrivate(entry.thing, folderDao)
                }
                is ThingListEntry.FolderEntry -> {
                    val node = ThingShareContentBuilder.folderNode(this, entry.folder.id, mask) ?: continue
                    nodes.add(node)
                    folderEntries[entry.folder.id] = entry
                    hasPrivate = hasPrivate || folderDao.isEffectivelyPrivate(entry.folder.id) ||
                        hasPrivateContent(node)
                }
            }
            // 抬升的起点是列表里那张卡片的完整位置；不在屏幕上的从叠放处直接淡入
            val position = manager.getListPositionForStableId(entry.stableId)
            val card = if (position < 0) null else mRecyclerView!!.findViewHolderForAdapterPosition(position)?.itemView
            sources.add(TapShareOverlay.Source(card?.let { cardRectInWindow(it) }))
        }
        if (nodes.isEmpty()) {
            Toast.makeText(this, R.string.share_folder_empty, Toast.LENGTH_SHORT).show()
            return
        }
        val content = ThingShareContent(nodes)
        authenticateForShare(hasPrivate) {
            openShareOverlay(content, folderEntries, sources, App.defaultAccentBackground, fromSelection = true)
        }
    }

    /**
     * 文件夹里右上角的「分享此文件夹」（决策 2026-09-28 第 5 条）：卡片从页面里升起（与详情页相同），标题与
     * 图标用文件夹的颜色。带的是列表里看得到的内容：正在进行、符合当前类型筛选的记事，以及有这样的记事的子文件夹。
     */
    private fun shareCurrentFolder() {
        if (mTapShareOverlay != null) {
            return
        }
        val manager = mThingManager!!
        val folder = manager.getCurrentFolder() ?: return
        val node = ThingShareContentBuilder.folderNode(this, folder.id, manager.getActiveTypeFilterMask())
        if (node == null) {
            Toast.makeText(this, R.string.share_folder_empty, Toast.LENGTH_SHORT).show()
            return
        }
        val hasPrivate = ThingFolderDAO.getInstance(this)!!.isEffectivelyPrivate(folder.id) || hasPrivateContent(node)
        val accent = folder.getBackground() ?: App.defaultAccentBackground
        authenticateForShare(hasPrivate) {
            openShareOverlay(ThingShareContent(listOf(node)), emptyMap(), emptyList(), accent, fromSelection = false)
        }
    }

    /** 子树里有没有私密的文件夹或记事。祖先文件夹由调用方另外查。 */
    private fun hasPrivateContent(node: ThingShareContent.Node): Boolean = when (node) {
        is ThingShareContent.ThingNode -> node.thing.isPrivate()
        is ThingShareContent.FolderNode -> node.folder.isPrivate || node.children.any { hasPrivateContent(it) }
    }

    private fun authenticateForShare(required: Boolean, then: () -> Unit) {
        if (!required) {
            then()
            return
        }
        val cp = getSharedPreferences(Def.Meta.PREFERENCES_NAME, MODE_PRIVATE)
            .getString(Def.Meta.KEY_PRIVATE_PASSWORD, null)
        AuthenticationHelper.authenticate(
            this, App.defaultAccentBackground,
            getString(R.string.act_share), cp,
            object : AuthenticationHelper.AuthenticationCallback {
                override fun onAuthenticated() {
                    then()
                }

                override fun onCancel() {}
            })
    }

    /**
     * @param sources 与 [ThingShareContent.items] 同序；为空时卡片从页面里升起。
     * @param fromSelection 从选择模式打开：分享出去之后回到普通模式。
     */
    private fun openShareOverlay(
        content: ThingShareContent,
        folderEntries: Map<Long, ThingListEntry.FolderEntry>,
        sources: List<TapShareOverlay.Source>,
        accent: ThingBackground,
        fromSelection: Boolean
    ) {
        val leaveSelection = {
            if (fromSelection) {
                mModeManager!!.backNormalMode(0)
            }
        }
        // 长截图要用详情页排好版的视图：只有一条记事时提供（选多项、分享文件夹时不提供，决策 2026-09-24）
        val only = (content.items.singleOrNull() as? ThingShareContent.ThingNode)?.thing
        mTapShareOverlay = TapShareOverlay.show(this, TapShareOverlay.Request(
            content, folderEntries, sources, accent,
            object : TapShareOverlay.Host {
                override val longScreenshotAvailable: Boolean = only != null

                override fun shareTextAndImages() {
                    SendInfoHelper.shareThings(this@ThingsActivity, content.things)
                    leaveSelection()
                }

                override fun shareLongScreenshot() {
                    // 首页生成不了：打开这条记事，在详情页生成
                    only?.let { openDetailForLongScreenshot(it) }
                    leaveSelection()
                }

                override fun shareThingFile() {
                    ThingFileSharer.share(this@ThingsActivity, accent, content)
                    leaveSelection()
                }

                override fun onShareClosed(sentByTap: Boolean) {
                    mTapShareOverlay = null
                    if (sentByTap && fromSelection && mModeManager!!.getCurrentMode() == ModeManager.SELECTING) {
                        mModeManager!!.backNormalMode(0)
                    }
                }
            }
        ))
    }

    /** 卡片在窗口里的完整位置；没挂在窗口上或还没布局时返回 null。 */
    private fun cardRectInWindow(view: View): Rect? {
        if (!view.isAttachedToWindow || view.width == 0 || view.height == 0) {
            return null
        }
        val location = IntArray(2)
        view.getLocationInWindow(location)
        return Rect(location[0], location[1], location[0] + view.width, location[1] + view.height)
    }

    private fun openDetailForLongScreenshot(thing: Thing) {
        val manager = mThingManager!!
        val intent = DetailActivity.getOpenIntentForUpdate(
            this, TAG, thing.id, manager.getPosition(thing.id),
            manager.getListPositionForThingId(thing.id), manager.getProjection().key()
        )
        intent.putExtra(DetailActivity.KEY_SHARE_LONG_SCREENSHOT, true)
        @Suppress("DEPRECATION")
        startActivityForResult(intent, Def.Communication.REQUEST_ACTIVITY_DETAIL)
    }

    // ---------------------------------------------------------------- 碰一碰：下拉接收

    private fun setupTapReceive() {
        val flThings: FrameLayout = f(R.id.fl_things)!!
        val controller = TapReceiveController(this, object : TapReceiveController.Host {
            override val container: FrameLayout = flThings
            override val recyclerView: RecyclerView = mRecyclerView!!
            override val header: ActivityHeader = mActivityHeader!!
            override val actionbar: View = mActionbar!!

            override fun isReceiveEligible(): Boolean = isTapReceiveEligible()

            override fun currentFolderId(): Long? = mThingManager!!.getProjection().currentFolderId

            override fun currentFolderBackground(): ThingBackground? = getCurrentFolderBackgroundForChrome()

            override fun onReceivingChanged(receiving: Boolean) = onTapReceivingChanged(receiving)

            override fun insertReceivedThing(thing: Thing, hidden: Boolean): Int =
                insertTapReceivedThing(thing, hidden)

            override fun insertReceivedFolder(folder: ThingFolder, hidden: Boolean): Int =
                insertTapReceivedFolder(folder, hidden)

            override fun listPositionOf(stableId: Long): Int = mThingManager!!.getListPositionForStableId(stableId)

            override fun receivedInsertPosition(): Int {
                // 新记事的 location 最大：排在置顶（location < 0）的记事与文件夹之后、其余各项之前
                val entries = mThingManager!!.getThingListEntries() ?: return 1
                for (i in 1 until entries.size) {
                    if (entries[i].location >= 0) return i
                }
                return entries.size
            }

            override fun findReceivedCard(stableId: Long): View? {
                val position = mThingManager!!.getListPositionForStableId(stableId)
                if (position < 0) return null
                return mRecyclerView!!.findViewHolderForAdapterPosition(position)?.itemView
            }

            override fun revealReceivedThings(stableIds: Collection<Long>) = revealTapReceivedThings(stableIds)

            override fun onReceivedThingsCommitted() = onTapReceivedThingsCommitted()
        })
        controller.attach()
        mTapReceive = controller
    }

    /** 下拉接收只在「正在进行」列表里可用（根目录与文件夹都行），且列表处于普通状态。 */
    private fun isTapReceiveEligible(): Boolean {
        val manager = mThingManager ?: return false
        return TapTransfer.isEntryAvailable(this)
            && mApp!!.getStatus() == Def.ThingStatus.UNDERWAY
            && mModeManager?.getCurrentMode() == ModeManager.NORMAL
            && !App.isSearching
            && !manager.hasCustomTypeFilter()
            && mListRemovalAnimator?.isRunning != true
            && !mIsRevealAnimPlaying
            && !isThingCardAppearancePanelShowing()
            && !mDrawerLayout!!.isDrawerOpen(GravityCompat.START)
    }

    /** 接收状态下列表完全不动：锁住抽屉、收起新建按钮。屏幕常亮由接收舞台自己持有。 */
    private fun onTapReceivingChanged(receiving: Boolean) {
        mDrawerLayout!!.setDrawerLockMode(
            if (receiving) DrawerLayout.LOCK_MODE_LOCKED_CLOSED else DrawerLayout.LOCK_MODE_UNLOCKED
        )
        if (receiving) {
            mFab!!.shrink()
        } else {
            mFab!!.spread()
        }
    }

    private fun insertTapReceivedThing(thing: Thing, hidden: Boolean): Int {
        if (!mCanSeeUi) {
            // 界面不可见时通知会被排队、只执行最后一个，逐条插入会让列表与数据对不上：整体重绑
            mAdapter!!.notifyDataSetChanged()
            return -1
        }
        val position = mThingManager!!.getListPositionForThingId(thing.id)
        if (position < 0) {
            return -1
        }
        if (hidden) {
            mAdapter!!.setThingHidden(thing.id, true)
        }
        mAdapter!!.notifyItemInserted(position)
        return position
    }

    /** 碰一碰收到的文件夹（连同子树）刚写进数据库：与 [insertTapReceivedThing] 相同，按文件夹插进列表。 */
    private fun insertTapReceivedFolder(folder: ThingFolder, hidden: Boolean): Int {
        if (!mCanSeeUi) {
            mAdapter!!.notifyDataSetChanged()
            return -1
        }
        val position = mThingManager!!.getListPositionForFolderId(folder.id)
        if (position < 0) {
            return -1
        }
        if (hidden) {
            mAdapter!!.setFolderHidden(folder.id, true)
        }
        mAdapter!!.notifyItemInserted(position)
        return position
    }

    /** [stableIds] 按列表项的 stableId：记事是 id，文件夹是 −id。 */
    private fun revealTapReceivedThings(stableIds: Collection<Long>) {
        for (id in stableIds) {
            if (id < 0) {
                mAdapter!!.setFolderHidden(-id, false)
            } else {
                mAdapter!!.setThingHidden(id, false)
            }
        }
    }

    private fun onTapReceivedThingsCommitted() {
        mActivityHeader?.updateText()
        // updateText 把折叠进度归零、按展开态重排标题；列表此刻可能已经滚过（置顶多），画之前按实际滚动位置重算
        requestActivityHeaderStateRefreshBeforeDraw(mThingManager?.getProjection()?.key())
        clearOperationEmptyState()
        updateHomeEmptyState()
        mDrawerHeader?.updateTexts()
        updateDrawerFolderItems()
    }

    private fun exportSelectedThingsWithPrivacyAuth() {
        val selected = mThingManager!!.getSelectedThings() ?: emptyArray()
        val export = {
            ThingExporter.startExporting(this, App.defaultAccentBackground, *selected)
            mModeManager!!.backNormalMode(0)
        }
        // 导出会把内容明文写到 SD 卡：选中含有效私密记事时先鉴权一次再导出（访问即信任）。
        val hasPrivate = selected.filterNotNull().any {
            ThingPrivacyResolver.isEffectivelyPrivate(this, it)
        }
        if (!hasPrivate) {
            export()
            return
        }
        val cp = getSharedPreferences(Def.Meta.PREFERENCES_NAME, MODE_PRIVATE)
            .getString(Def.Meta.KEY_PRIVATE_PASSWORD, null)
        AuthenticationHelper.authenticate(
            this, App.defaultAccentBackground,
            getString(R.string.act_export_to_sdcard), cp,
            object : AuthenticationHelper.AuthenticationCallback {
                override fun onAuthenticated() {
                    export()
                }

                override fun onCancel() {}
            })
    }

    private fun toggleSelectedStickyEntry() {
        when (val entry = mThingManager!!.getSingleSelectedEntry()) {
            is ThingListEntry.ThingEntry -> toggleSelectedThingSticky(entry.thing)
            is ThingListEntry.FolderEntry -> toggleSelectedFolderSticky(entry.folder)
            else -> {}
        }
    }

    private fun toggleSelectedThingSticky(thing: Thing) {
        val oldThingPosition = mThingManager!!.getPosition(thing.id)
        if (oldThingPosition == -1) return
        val oldListPosition = getVisibleListPositionForThingIndex(oldThingPosition)
        mModeManager!!.backNormalMode(if (oldListPosition >= 0) oldListPosition else 0)
        mRecyclerView!!.postDelayed({
            if (oldThingPosition >= mThingManager!!.getThings()!!.size) return@postDelayed
            val selectedThing: Thing = mThingManager!!.getThings()!![oldThingPosition]!!
            if (selectedThing.location < 0) {
                mThingManager!!.cancelStickyThing(selectedThing, oldThingPosition)
            } else {
                mThingManager!!.stickyThingOnTop(selectedThing, oldThingPosition)
            }
            val newListPosition = mThingManager!!.getListPositionForThingId(selectedThing.id)
            if (oldListPosition >= 0 && newListPosition >= 0) {
                mAdapter!!.notifyItemMoved(oldListPosition, newListPosition)
                mRecyclerView!!.postDelayed({
                    mAdapter!!.notifyItemChanged(newListPosition)
                }, mRecyclerView!!.itemAnimator!!.moveDuration)
            } else {
                mAdapter!!.notifyDataSetChanged()
            }
        }, 160)
    }

    private fun toggleSelectedFolderSticky(folder: ThingFolder) {
        val oldListPosition = mThingManager!!.getListPositionForFolderId(folder.id)
        mModeManager!!.backNormalMode(if (oldListPosition >= 0) oldListPosition else 0)
        mRecyclerView!!.postDelayed({
            if (mThingManager!!.toggleFolderSticky(folder, reload = false)) {
                loadThingsForCurrentSearchState()
                val newListPosition = mThingManager!!.getListPositionForFolderId(folder.id)
                if (oldListPosition >= 0 && newListPosition >= 0) {
                    mAdapter!!.notifyItemMoved(oldListPosition, newListPosition)
                    mRecyclerView!!.postDelayed({
                        mAdapter!!.notifyItemChanged(newListPosition)
                    }, mRecyclerView!!.itemAnimator!!.moveDuration)
                } else {
                    mAdapter!!.notifyDataSetChanged()
                }
                refreshActivitySurfaceAndHeader()
                mDrawerHeader!!.updateTexts()
                updateDrawerFolderItems()
            }
        }, 160)
    }

    private fun warnNoPasswordForPrivateThing(thing: Thing) {
        val adf = AlertDialogFragment()
        adf.setShowCancel(false)
        adf.setTitleBackground(thing.getBackground())
        adf.setConfirmBackground(thing.getBackground())
        adf.setTitle(HomeActionWordingHelper.noPasswordTitle(this))
        adf.setContent(getString(R.string.warning_should_set_password_first))
        adf.show(supportFragmentManager, AlertDialogFragment.TAG)
    }

    internal inner class OnContextualMenuClickedListener : Toolbar.OnMenuItemClickListener {
        override fun onMenuItemClick(item: MenuItem): Boolean {
            val itemId = item.itemId
            if (itemId == R.id.act_select_all) {
                if (isThingCardAppearancePanelShowing()) {
                    cancelThingCardAppearancePanel(false)
                }
                if (mThingManager!!.getSelectedCount() ==
                    mThingManager!!.getSelectableEntryCount()
                ) {
                    mThingManager!!.setSelectedTo(false)
                } else {
                    mThingManager!!.setSelectedTo(true)
                }
                mAdapter!!.notifyDataSetChanged()
                mModeManager!!.updateMenuItems()
            } else if (itemId == R.id.act_delete_selected) {
                confirmSelectedStateChange(Thing.DELETED)
            } else if (itemId == R.id.act_finish_selected) {
                confirmSelectedStateChange(Thing.FINISHED)
            } else if (itemId == R.id.act_restore_selected) {
                // Folders in the recycle bin are restored via "恢复文件夹中所有记事"
                // (act_restore_thing_folder_content); this path handles Things.
                confirmSelectedStateChange(Thing.UNDERWAY)
            } else if (itemId == R.id.act_delete_selected_forever) {
                confirmSelectedStateChange(Thing.DELETED_FOREVER)
            } else if (itemId == R.id.act_move_to_thing_folder) {
                confirmMoveSelected()
            } else if (itemId == R.id.act_sticky) {
                toggleSelectedStickyBatch()
            } else if (itemId == R.id.act_customize_card_appearance) {
                openSelectedCardAppearancePanel()
            } else if (itemId == R.id.act_set_as_private_thing) {
                toggleSelectedPrivateBatch()
            } else if (itemId == R.id.act_finish_thing_folder) {
                getSingleSelectedFolder()?.let { confirmFinishAllThingsInScope(it) }
            } else if (itemId == R.id.act_restore_thing_folder_content) {
                getSingleSelectedFolder()?.let {
                    when (mApp!!.getStatus()) {
                        Def.ThingStatus.FINISHED -> confirmUnfinishAllThingsInScope(it)
                        Def.ThingStatus.DELETED -> confirmRestoreTrashedThingsInScope(it)
                        else -> { }
                    }
                }
            } else if (itemId == R.id.act_delete_thing_folder_content) {
                getSingleSelectedFolder()?.let {
                    confirmDeleteForeverAllInScope(it)
                }
            } else if (itemId == R.id.act_dissolve_thing_folder) {
                getSingleSelectedFolder()?.let { showDissolveThingFolderDialog(it) }
            } else if (itemId == R.id.act_delete_thing_folder) {
                confirmDeleteSelectedStructural()
            } else if (itemId == R.id.act_export) {
                exportSelectedThingsWithPrivacyAuth()
            } else if (itemId == R.id.act_share_things) {
                shareSelectedThings()
            }
            mModeManager!!.updateSelectedCount()
            return false
        }
    }

    private class FolderDropOutlineDecoration(
        private val outline: FolderDropOutlineDrawable,
        private val targetCard: View,
        private val targetScale: Float,
        private val gap: Float
    ) : RecyclerView.ItemDecoration() {

        private val targetBounds = RectF()

        var progress: Float
            get() = outline.progress
            set(value) {
                outline.progress = value
            }

        override fun onDraw(
            c: Canvas,
            parent: RecyclerView,
            state: RecyclerView.State
        ) {
            if (!updateTargetBounds(parent)) return
            val horizontalInset = targetCard.width * (1.0f - targetScale) / 2.0f - gap
            val verticalInset = targetCard.height * (1.0f - targetScale) / 2.0f - gap
            outline.setBounds(
                (targetBounds.left + horizontalInset).roundToInt(),
                (targetBounds.top + verticalInset).roundToInt(),
                (targetBounds.right - horizontalInset).roundToInt(),
                (targetBounds.bottom - verticalInset).roundToInt()
            )
            outline.draw(c)
        }

        private fun updateTargetBounds(parent: RecyclerView): Boolean {
            if (!targetCard.isAttachedToWindow
                || targetCard.width <= 0
                || targetCard.height <= 0
            ) {
                return false
            }

            var left = targetCard.left + targetCard.translationX
            var top = targetCard.top + targetCard.translationY
            var ancestor = targetCard.parent
            while (ancestor is View && ancestor !== parent) {
                left += ancestor.left - ancestor.scrollX + ancestor.translationX
                top += ancestor.top - ancestor.scrollY + ancestor.translationY
                ancestor = ancestor.parent
            }
            if (ancestor !== parent) return false

            targetBounds.set(left, top, left + targetCard.width, top + targetCard.height)
            return true
        }
    }

    private class FolderDropOutlineDrawable(
        private val background: ThingBackground,
        private val radius: Float,
        private val maxStrokeWidth: Float
    ) : Drawable() {

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
        }
        private val rect = RectF()
        private var externalAlpha = 255

        var progress: Float = 0f
            set(value) {
                field = value.coerceIn(0f, 1f)
                invalidateSelf()
            }

        override fun draw(canvas: Canvas) {
            if (progress <= 0f) return
            val strokeWidth = maxStrokeWidth * progress
            paint.strokeWidth = strokeWidth
            paint.alpha = (externalAlpha * progress).roundToInt()

            if (background.mode == ThingBackground.Mode.PURE) {
                paint.shader = null
                paint.color = background.color
            } else {
                paint.shader = createGradientShader()
            }

            rect.set(bounds)
            rect.inset(strokeWidth / 2f, strokeWidth / 2f)
            canvas.drawRoundRect(rect, radius, radius, paint)
        }

        override fun setAlpha(alpha: Int) {
            externalAlpha = alpha.coerceIn(0, 255)
            invalidateSelf()
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            paint.colorFilter = colorFilter
            invalidateSelf()
        }

        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

        private fun createGradientShader(): LinearGradient {
            val width = bounds.width().coerceAtLeast(1).toFloat()
            val height = bounds.height().coerceAtLeast(1).toFloat()
            val left = bounds.left.toFloat()
            val top = bounds.top.toFloat()
            val coords = when (background.orientation) {
                ThingBackground.Orientation.L_R ->
                    floatArrayOf(left, top, left + width, top)
                ThingBackground.Orientation.T_B ->
                    floatArrayOf(left, top, left, top + height)
                ThingBackground.Orientation.LT_RB ->
                    floatArrayOf(left, top, left + width, top + height)
                ThingBackground.Orientation.RT_LB ->
                    floatArrayOf(left + width, top, left, top + height)
                ThingBackground.Orientation.LB_RT ->
                    floatArrayOf(left, top + height, left + width, top)
                ThingBackground.Orientation.RB_LT ->
                    floatArrayOf(left + width, top + height, left, top)
                ThingBackground.Orientation.R_L ->
                    floatArrayOf(left + width, top, left, top)
                ThingBackground.Orientation.B_T ->
                    floatArrayOf(left, top + height, left, top)
            }
            return LinearGradient(
                coords[0],
                coords[1],
                coords[2],
                coords[3],
                background.color,
                background.endColor,
                Shader.TileMode.CLAMP
            )
        }
    }

    private class ProjectedHomeChromeSurfaceDrawable(
        private val background: ThingBackground,
        private val owner: View,
        private val root: View
    ) : Drawable() {

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val ownerBounds = RectF()
        private var externalAlpha = 255
        private var gradientShader: LinearGradient? = null
        private var shaderLeft = Float.NaN
        private var shaderTop = Float.NaN
        private var shaderRight = Float.NaN
        private var shaderBottom = Float.NaN

        override fun draw(canvas: Canvas) {
            val rootWidth = root.width.takeIf { it > 0 } ?: bounds.width()
            val rootHeight = root.height.takeIf { it > 0 } ?: bounds.height()
            if (rootWidth <= 0 || rootHeight <= 0) return

            updateOwnerPositionInRoot()
            val left = -ownerBounds.left
            val top = -ownerBounds.top
            val right = left + rootWidth
            val bottom = top + rootHeight

            paint.alpha = externalAlpha
            paint.shader = getGradientShader(left, top, right, bottom)
            canvas.drawRect(left, top, right, bottom, paint)
        }

        override fun setAlpha(alpha: Int) {
            externalAlpha = alpha.coerceIn(0, 255)
            invalidateSelf()
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            paint.colorFilter = colorFilter
            invalidateSelf()
        }

        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

        private fun updateOwnerPositionInRoot() {
            var left = owner.left.toFloat()
            var top = owner.top.toFloat()
            var parent = owner.parent
            while (parent is View && parent !== root) {
                left += parent.left - parent.scrollX
                top += parent.top - parent.scrollY
                parent = parent.parent
            }
            ownerBounds.set(left, top, left + owner.width, top + owner.height)
        }

        private fun getGradientShader(
            left: Float,
            top: Float,
            right: Float,
            bottom: Float
        ): LinearGradient {
            val cached = gradientShader
            if (cached != null
                && left == shaderLeft
                && top == shaderTop
                && right == shaderRight
                && bottom == shaderBottom
            ) {
                return cached
            }

            val coords = when (background.orientation) {
                ThingBackground.Orientation.L_R ->
                    floatArrayOf(left, top, right, top)
                ThingBackground.Orientation.T_B ->
                    floatArrayOf(left, top, left, bottom)
                ThingBackground.Orientation.LT_RB ->
                    floatArrayOf(left, top, right, bottom)
                ThingBackground.Orientation.RT_LB ->
                    floatArrayOf(right, top, left, bottom)
                ThingBackground.Orientation.LB_RT ->
                    floatArrayOf(left, bottom, right, top)
                ThingBackground.Orientation.RB_LT ->
                    floatArrayOf(right, bottom, left, top)
                ThingBackground.Orientation.R_L ->
                    floatArrayOf(right, top, left, top)
                ThingBackground.Orientation.B_T ->
                    floatArrayOf(left, bottom, left, top)
            }
            val shader = LinearGradient(
                coords[0],
                coords[1],
                coords[2],
                coords[3],
                background.color,
                background.endColor,
                Shader.TileMode.CLAMP
            )
            gradientShader = shader
            shaderLeft = left
            shaderTop = top
            shaderRight = right
            shaderBottom = bottom
            return shader
        }
    }

    private data class DrawerFolderItem(
        val folder: ThingFolder,
        val level: Int,
        val hasChildren: Boolean
    )

    companion object {
        const val TAG: String = "ThingsActivity"
        // Immersive Thing List: Activity Header 标题浮层相对状态栏底部的顶边距（dp），
        // 与 include_activity_header_things.xml 的静态 marginTop 对应；实际 marginTop = SB + 该值。
        private const val IMMERSIVE_HEADER_TOP_DP = 82f
        // 沉浸态状态栏保护罩顶部 alpha（0..255）：顶部较实，向下线性淡到底部 0。偏保护取值，
        // 保证完全沉浸时深色/高饱和卡片下系统图标可读；可按视觉再调。
        private const val STATUS_BAR_SCRIM_TOP_ALPHA = 214
        // 顶栏图标 ripple 固定半径（dp）：导航按钮与菜单项统一、居中于图标，且不被各自控件尺寸撑大。
        private const val TOOLBAR_ICON_RIPPLE_RADIUS_DP = 21f
        // Fallback delay for revealing a freshly created Thing if the
        // scroll-into-view never reports an idle state (e.g. nothing to scroll).
        /** 滚动已停止后等待卡片绑定的宽限；超过即放弃揭示、直接显示卡片。 */
        private const val NEW_ITEM_REVEAL_SCROLL_TIMEOUT_MS: Long = 1200L
        /** 平滑滚动仍在进行时的轮询间隔。 */
        private const val NEW_ITEM_REVEAL_SCROLL_POLL_MS: Long = 200L
        /** 无论滚动状态如何都不再等待的硬上限，保证卡片不会一直隐藏。 */
        private const val NEW_ITEM_REVEAL_SCROLL_HARD_LIMIT_MS: Long = 9000L
        private const val THING_CARD_SIDE_PANEL_PROJECTION_MAX_ITERATIONS = 6
        private const val THING_CARD_SIDE_PANEL_PROJECTION_TOLERANCE_PX = 1
        private const val THING_CARD_VIDEO_END_FRAME_GUARD_MS = 50
        private const val FOLDER_DROP_ACTION_NONE = 0
        private const val FOLDER_DROP_ACTION_CREATE = 1
        private const val FOLDER_DROP_ACTION_MOVE_TO_FOLDER = 2
        private const val FOLDER_CREATE_TARGET_SCALE = 0.92f
        private const val FOLDER_MOVE_TARGET_SCALE = 0.95f
        private const val FOLDER_CREATE_OUTLINE_GAP_DP = 6.0f
        /**
         * 面板里滑动条两端「轨道内缩」占滑块半径的比例，余下的那一份是「滑块外探」。与
         * `ParticleTuningActivity.SLIDER_EDGE_BALANCE`、记事卡片外观设置页取同一个值。
         */
        private const val THING_CARD_APPEARANCE_SLIDER_EDGE_BALANCE = 0.5f
        private const val THING_CARD_APPEARANCE_PANEL_SPACE_SETTLE_DELAY_MS = 96L
        private const val THING_CARD_APPEARANCE_PANEL_SPACE_FINAL_DELAY_MS = 260L
        private const val THING_CARD_APPEARANCE_PANEL_ANIM_DURATION_MS = 190L
        private const val THING_CARD_APPEARANCE_PADDING_ANIM_DURATION_MS = 160L
        private const val THING_CARD_APPEARANCE_VISIBILITY_CHECK_DELAY_MS = 72L
        private const val THING_CARD_APPEARANCE_SCROLL_RECHECK_DELAY_MS = 180L
        private const val THING_CARD_APPEARANCE_SCROLL_TIMEOUT_MS: Long = 1200L
        private const val FOLDER_DROP_HOVER_ARM_DELAY_MS = 130L
        private const val FOLDER_DROP_HOVER_ARM_MIN_FRAMES = 2
        private const val CLEARED_DRAG_SCALE_RECOVERY_DURATION = 96L
        private const val FOLDER_DROP_TARGET_ANIM_DURATION = 160L
        private const val FOLDER_DROP_COMMIT_ANIM_DURATION = 190L
        private const val ACTIVE_TOUCH_ITEM_Z_OFFSET_DP = 4.0f
    }
}
