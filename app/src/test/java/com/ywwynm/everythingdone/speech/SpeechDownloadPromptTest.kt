package com.ywwynm.everythingdone.speech

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkInfo
import androidx.fragment.app.FragmentActivity
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetworkInfo

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE, application = Application::class)
class SpeechDownloadPromptTest {
    private fun network(type: Int, dataSaver: Int) {
        val manager = RuntimeEnvironment.getApplication().getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        shadowOf(manager).setActiveNetworkInfo(ShadowNetworkInfo.newInstance(
            NetworkInfo.DetailedState.CONNECTED, type, 0, true, true))
        shadowOf(manager).setRestrictBackgroundStatus(dataSaver)
    }

    @Test fun `普通网络直接开始且不授权计费网络`() {
        network(ConnectivityManager.TYPE_WIFI, ConnectivityManager.RESTRICT_BACKGROUND_STATUS_DISABLED)
        val activity = Robolectric.buildActivity(FragmentActivity::class.java).get()
        val requests = mutableListOf<Boolean>()
        SpeechDownloadPrompt.request(activity, "模型", 1024) { requests += it }
        assertEquals(listOf(false), requests)
        assertNull(activity.supportFragmentManager.findFragmentByTag(SpeechDownloadPrompt.TAG))
    }

    @Test fun `计费网络需要用户确认`() {
        network(ConnectivityManager.TYPE_MOBILE, ConnectivityManager.RESTRICT_BACKGROUND_STATUS_DISABLED)
        assertTrue(SpeechDownloadPrompt.needsConfirmation(RuntimeEnvironment.getApplication()))
    }

    @Test fun `非计费网络开启流量节省也需要确认`() {
        network(ConnectivityManager.TYPE_WIFI, ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED)
        assertTrue(SpeechDownloadPrompt.needsConfirmation(RuntimeEnvironment.getApplication()))
    }

    @Test fun `流量节省白名单沿用空间照片的判断`() {
        network(ConnectivityManager.TYPE_WIFI, ConnectivityManager.RESTRICT_BACKGROUND_STATUS_WHITELISTED)
        assertFalse(SpeechDownloadPrompt.needsConfirmation(RuntimeEnvironment.getApplication()))
    }
}
