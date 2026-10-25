package com.ywwynm.everythingdone.model

import com.ywwynm.everythingdone.App
import com.ywwynm.everythingdone.speech.NewThingColorCompletionTest
import com.ywwynm.everythingdone.views.recording.fablesol.FableSolColor
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers
import java.util.Random
import kotlin.math.atan2
import kotlin.math.hypot

/** 从实际首页取色入口验证连续背景，而不是只验证独立的颜色转换。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE, application = NewThingColorCompletionTest.TestApp::class)
class RandomBackgroundIntegrationTest {
    @Test fun `空缓存按需生成且消费后仅重新生成一次完整背景`() {
        App.newThingBackground = null
        App.ensureNewThingBackground()
        val first = App.newThingBackground!!
        assertFalse(App.newThingBackgroundConsumed)
        assertEquals(first.representativeColor(), App.newThingColor)
        repeat(12) {
            App.ensureNewThingBackground()
            assertSame(first, App.newThingBackground)
        }
        App.consumeNewThingBackground()
        assertTrue(App.newThingBackgroundConsumed)
        assertSame(first, App.newThingBackground)
        App.ensureNewThingBackground()
        val next = App.newThingBackground!!
        assertNotSame(first, next)
        assertFalse(App.newThingBackgroundConsumed)
        assertEquals(next.representativeColor(), App.newThingColor)
        App.ensureNewThingBackground()
        assertSame(next, App.newThingBackground)
    }

    @Test fun `新背景两个端点均避开上一背景色系`() {
        ReflectionHelpers.getStaticField<Random>(App::class.java, "sRandom").setSeed(20261025)
        var previous = emptySet<Int>()
        repeat(256) { index ->
            App.updateNewThingColor()
            val background = App.newThingBackground!!
            val families = stops(background).map(::family).toSet()
            assertTrue("第 $index 次背景重复色系：$previous -> $families",
                previous.intersect(families).isEmpty())
            previous = families
        }
    }

    private fun stops(background: ThingBackground) =
        if (background.mode == ThingBackground.Mode.PURE) listOf(background.color)
        else listOf(background.color, background.endColor)

    private fun family(color: Int): Int {
        val lab = FableSolColor.rgbToOklab(intArrayOf(
            (color ushr 16) and 255, (color ushr 8) and 255, color and 255))
        if (hypot(lab[1], lab[2]) < 0.02) return 8
        val hue = (Math.toDegrees(atan2(lab[2], lab[1])) + 360) % 360
        return when {
            hue < 15 || hue >= 315 -> 7
            hue < 45 -> 0
            hue < 80 -> 1
            hue < 115 -> 2
            hue < 165 -> 3
            hue < 220 -> 4
            hue < 275 -> 5
            else -> 6
        }
    }
}
