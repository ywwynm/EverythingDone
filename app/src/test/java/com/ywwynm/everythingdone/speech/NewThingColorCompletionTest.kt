package com.ywwynm.everythingdone.speech

import com.ywwynm.everythingdone.App
import com.ywwynm.everythingdone.Def
import com.ywwynm.everythingdone.FrequentSettings
import com.ywwynm.everythingdone.activities.DetailActivity
import com.ywwynm.everythingdone.model.Thing
import com.ywwynm.everythingdone.model.ThingBackground
import android.content.Intent
import android.content.res.Resources
import android.app.NotificationManager
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers
import java.util.Random

/** 执行实际会话收尾，不加载识别模型或启动麦克风。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE, application = NewThingColorCompletionTest.TestApp::class)
class NewThingColorCompletionTest {
    class TestApp : App() {
        override fun onCreate() { ReflectionHelpers.setStaticField(App::class.java, "app", this) }
        override fun getResources(): Resources = TestResources(super.getResources())
    }
    @Suppress("DEPRECATION")
    class TestResources(base: Resources) : Resources(base.assets, base.displayMetrics, base.configuration) {
        override fun getString(id: Int) = "test-$id"
    }

    private val preferenceKey = Def.Meta.KEY_RESELECT_RANDOM_COLOR_AFTER_CANCEL
    private val inputClass = Class.forName("com.ywwynm.everythingdone.speech.SpeechInput\$Input")

    @Before fun prepare() {
        val app = App.getApp()!!
        app.getSharedPreferences(Def.Meta.PREFERENCES_NAME, 0).edit().clear().commit()
        ReflectionHelpers.setStaticField(FrequentSettings::class.java, "settingsMap", HashMap<String, Any>())
        ReflectionHelpers.setStaticField(SpeechInput::class.java, "app", app)
        SpeechPreferences.setEnabled(app, true)
        ReflectionHelpers.setStaticField(SpeechInput::class.java, "foreground", true)
        App.updateNewThingColor()
        App.setSomethingUpdatedSpecially(false)
    }

    private fun input(): Any = inputClass.declaredConstructors.single().apply { isAccessible = true }
        .newInstance(App.newThingBackground, null, SpeechVariant.MS480, false).also {
            ReflectionHelpers.setStaticField(SpeechInput::class.java, "active", it)
        }

    private fun complete(input: Any, discarded: Boolean) {
        inputClass.getDeclaredMethod("complete", String::class.java, String::class.java, Boolean::class.javaPrimitiveType)
            .apply { isAccessible = true }.invoke(input, "", null, discarded)
    }

    @Test fun `反复读缓存及关闭设置后语音取消都不消耗取色随机序列`() {
        FrequentSettings.put(preferenceKey, false)
        val previous = App.newThingBackground
        val random = ReflectionHelpers.getStaticField<Random>(App::class.java, "sRandom")
        random.setSeed(129)
        repeat(12) {
            App.ensureNewThingBackground()
            complete(input(), discarded = it % 2 == 0)
            App.ensureNewThingBackground()
            assertSame(previous, App.newThingBackground)
        }
        assertEquals(Random(129).nextLong(), random.nextLong())
    }

    @Test fun `关闭设置后普通取消及舍弃不推进取色序列`() {
        FrequentSettings.put(preferenceKey, false)
        val previous = App.newThingBackground
        val random = ReflectionHelpers.getStaticField<Random>(App::class.java, "sRandom")
        random.setSeed(42)
        for (result in listOf(Def.Communication.RESULT_CREATE_BLANK_THING,
                Def.Communication.RESULT_ABANDON_NEW_THING)) {
            val activity = Robolectric.buildActivity(DetailActivity::class.java).get()
            ReflectionHelpers.callInstanceMethod<Void>(activity, "createFailed",
                ReflectionHelpers.ClassParameter.from(Int::class.javaPrimitiveType, result))
            App.ensureNewThingBackground()
            assertSame(previous, App.newThingBackground)
        }
        assertEquals(Random(42).nextLong(), random.nextLong())
    }

    @Test fun `默认设置下上滑取消应使下次新建重新取色`() {
        complete(input(), discarded = true)
        assertTrue(App.newThingBackgroundConsumed)
        val previous = App.newThingBackground
        App.ensureNewThingBackground()
        assertNotSame(previous, App.newThingBackground)
        assertFalse(App.newThingBackgroundConsumed)
    }

    @Test fun `关闭设置后语音取消保留完整背景`() {
        FrequentSettings.put(preferenceKey, false)
        App.newThingBackground = ThingBackground.gradient(
            0xff224466.toInt(), 0xffccaa88.toInt(), ThingBackground.Orientation.LB_RT
        )
        App.newThingColor = App.newThingBackground!!.representativeColor()
        val previous = App.newThingBackground
        complete(input(), discarded = true)
        App.ensureNewThingBackground()
        assertSame(previous, App.newThingBackground)
        assertFalse(App.newThingBackgroundConsumed)
    }

    @Test fun `空识别结果与主动取消遵守相同设置`() {
        FrequentSettings.put(preferenceKey, true)
        complete(input(), discarded = false)
        assertTrue(App.newThingBackgroundConsumed)
        App.ensureNewThingBackground()
        FrequentSettings.put(preferenceKey, false)
        val previous = App.newThingBackground
        complete(input(), discarded = false)
        App.ensureNewThingBackground()
        assertSame(previous, App.newThingBackground)
    }

    @Test fun `已结束会话的迟到回调不能再次换色`() {
        FrequentSettings.put(preferenceKey, true)
        val session = input()
        complete(session, discarded = true)
        App.ensureNewThingBackground()
        val next = App.newThingBackground
        complete(session, discarded = true)
        assertFalse(App.newThingBackgroundConsumed)
        App.ensureNewThingBackground()
        assertSame(next, App.newThingBackground)
    }

    @Test fun `普通空白退出和舍弃都服从设置`() {
        for (enabled in listOf(true, false)) {
            for (result in listOf(Def.Communication.RESULT_CREATE_BLANK_THING,
                    Def.Communication.RESULT_ABANDON_NEW_THING)) {
                App.ensureNewThingBackground()
                val previous = App.newThingBackground
                FrequentSettings.put(preferenceKey, enabled)
                val activity = Robolectric.buildActivity(DetailActivity::class.java).get()
                ReflectionHelpers.callInstanceMethod<Void>(activity, "createFailed",
                    ReflectionHelpers.ClassParameter.from(Int::class.javaPrimitiveType, result))
                assertEquals(enabled, App.newThingBackgroundConsumed)
                App.ensureNewThingBackground()
                if (enabled) assertNotSame(previous, App.newThingBackground)
                else assertSame(previous, App.newThingBackground)
            }
        }
    }

    @Test fun `普通新建成功始终换色而已自动保存后的更新不会重复换色`() {
        for (enabled in listOf(true, false)) {
            FrequentSettings.put(preferenceKey, enabled)
            val activity = Robolectric.buildActivity(DetailActivity::class.java).get()
            ReflectionHelpers.setField(activity, "mThing", Thing(1, Thing.NOTE, App.newThingColor, 1))
            fun finish(result: Int) {
                ReflectionHelpers.callInstanceMethod<Void>(activity, "afterCreateOrUpdateThing",
                    ReflectionHelpers.ClassParameter.from(Intent::class.java, Intent()),
                    ReflectionHelpers.ClassParameter.from(Int::class.javaPrimitiveType, result),
                    ReflectionHelpers.ClassParameter.from(Boolean::class.javaPrimitiveType, false))
            }
            finish(Def.Communication.RESULT_CREATE_THING_DONE)
            assertTrue(App.newThingBackgroundConsumed)
            App.ensureNewThingBackground()
            val next = App.newThingBackground
            finish(Def.Communication.RESULT_NO_UPDATE)
            App.ensureNewThingBackground()
            assertSame(next, App.newThingBackground)
        }
    }

    @Test fun `重新加载持久化的关闭设置后仍保留颜色`() {
        App.getApp()!!.getSharedPreferences(Def.Meta.PREFERENCES_NAME, 0)
            .edit().putBoolean(preferenceKey, false).commit()
        val previous = App.newThingBackground
        complete(input(), discarded = true)
        App.ensureNewThingBackground()
        assertSame(previous, App.newThingBackground)
    }

    @Test fun `快速新建通知使用重新选取的背景且关闭取消换色后保持背景`() {
        val app = App.getApp()!!
        app.getSharedPreferences(Def.Meta.PREFERENCES_NAME, 0)
            .edit().putBoolean(Def.Meta.KEY_QUICK_CREATE, true).commit()
        val previous = App.newThingBackground
        App.onNewThingCreationFinished(created = true)
        val next = App.newThingBackground
        assertNotSame(previous, next)
        val notification = shadowOf(app.getSystemService(NotificationManager::class.java))
            .getNotification(Def.Meta.ONGOING_NOTIFICATION_ID)
        assertEquals(next!!.toJson(), shadowOf(notification.contentIntent).savedIntent
            .getStringExtra(Def.Communication.KEY_BACKGROUND))
        FrequentSettings.put(preferenceKey, false)
        complete(input(), discarded = true)
        App.ensureNewThingBackground()
        assertSame(next, App.newThingBackground)
    }
}
