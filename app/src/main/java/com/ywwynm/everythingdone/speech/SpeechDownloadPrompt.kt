package com.ywwynm.everythingdone.speech

import android.content.Context
import android.net.ConnectivityManager
import android.text.format.Formatter
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.ywwynm.everythingdone.App
import com.ywwynm.everythingdone.R
import com.ywwynm.everythingdone.fragments.AlertDialogFragment

/** 沿用空间照片的网络判断与弹窗，组件名称和中文连接按语音语境本地化。 */
object SpeechDownloadPrompt {
    const val TAG = "speech-download-confirm"

    internal fun componentName(context: Context, variant: SpeechVariant?): String = context.getString(when (variant) {
        null -> R.string.speech_runtime_name
        SpeechVariant.MS480 -> R.string.speech_model_480_download_name
        SpeechVariant.MS160 -> R.string.speech_model_160_download_name
    })

    fun request(activity: FragmentActivity, name: String, bytes: Long, download: (Boolean) -> Unit) {
        if (needsConfirmation(activity)) {
            confirmation(activity, name, bytes) { download(true) }.show(activity.supportFragmentManager, TAG)
        } else {
            download(false)
        }
    }

    internal fun needsConfirmation(context: Context): Boolean {
        val connectivity = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        return connectivity.isActiveNetworkMetered || connectivity.restrictBackgroundStatus ==
            ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED
    }

    internal fun confirmation(activity: FragmentActivity, name: String, bytes: Long, download: () -> Unit) =
        AlertDialogFragment().apply {
            setTitleBackground(App.defaultAccentBackground)
            setConfirmBackground(App.defaultAccentBackground)
            setContentColor(ContextCompat.getColor(activity, R.color.app_chrome_on_surface_medium))
            setTitle(activity.getString(R.string.spatial_metered_title))
            setContent(activity.getString(R.string.speech_metered_message, name, Formatter.formatFileSize(activity, bytes)))
            setConfirmText(activity.getString(R.string.spatial_download))
            setConfirmListener(object : AlertDialogFragment.ConfirmListener {
                override fun onConfirm() = download()
            })
        }
}
