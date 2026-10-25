package com.ywwynm.everythingdone.speech

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.ywwynm.everythingdone.App
import com.ywwynm.everythingdone.R
import com.ywwynm.everythingdone.activities.EverythingDoneBaseActivity
import com.ywwynm.everythingdone.fragments.AlertDialogFragment
import com.ywwynm.everythingdone.permission.SimplePermissionCallback

/** 授权只改变可用性，不恢复已经结束的长按手势，也不在回调中启动麦克风。 */
internal object SpeechMicrophonePermission {
    fun granted(context: Context) = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED

    fun request(activity: EverythingDoneBaseActivity, granted: () -> Unit = {}, changed: () -> Unit = {}) {
        activity.doWithPermissionChecked(object : SimplePermissionCallback(activity) {
            override fun onGranted() { SpeechInput.refreshMicrophonePermission(); changed(); granted() }
            override fun onDenied() {
                changed()
                if (ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.RECORD_AUDIO)) {
                    Toast.makeText(activity, R.string.speech_permission_denied, Toast.LENGTH_LONG).show()
                    return
                }
                if (activity.supportFragmentManager.isStateSaved ||
                    activity.supportFragmentManager.findFragmentByTag(TAG) != null) return
                AlertDialogFragment().apply {
                    setTitle(activity.getString(R.string.speech_microphone_permission))
                    setContent(activity.getString(R.string.speech_permission_settings_message))
                    setTitleBackground(App.defaultAccentBackground); setConfirmBackground(App.defaultAccentBackground)
                    setConfirmText(activity.getString(R.string.speech_permission_settings))
                    setCancelText(activity.getString(android.R.string.cancel)); setShowCancel(true)
                    setConfirmListener(object : AlertDialogFragment.ConfirmListener {
                        override fun onConfirm() {
                            activity.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", activity.packageName, null)))
                        }
                    })
                }.show(activity.supportFragmentManager, TAG)
            }
        }, 26402, Manifest.permission.RECORD_AUDIO)
    }
    private const val TAG = "speech-microphone-permission"
}
