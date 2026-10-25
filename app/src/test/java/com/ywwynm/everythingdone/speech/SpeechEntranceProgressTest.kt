package com.ywwynm.everythingdone.speech

import org.junit.Assert.*
import org.junit.Test

class SpeechEntranceProgressTest {
    @Test fun exitRetracesTheEntranceCurveInReverseTime() {
        val entry = SpeechEntranceProgress()
        val exit = SpeechEntranceProgress(reversing = true)
        val entered = (0..18).map { entry.advance(it * 10_000_000L) }
        val remaining = (0..18).map { 1f - exit.advance(it * 10_000_000L) }
        for (i in 0..18) assertEquals(entered[18 - i], remaining[i], .00001f)
        assertTrue(exit.finished)
    }
    @Test fun exitDoesNotJumpWhenTheUiThreadStalls() {
        val exit = SpeechEntranceProgress(reversing = true)
        assertEquals(0f, exit.advance(0), 0f)
        var previous = 0f
        for (i in 1..12) {
            val next = exit.advance(i * 150_000_000L)
            assertTrue(next >= previous && next - previous < .19f)
            previous = next
        }
        assertTrue(exit.finished)
    }
    @Test fun disabledSystemAnimationsAlsoFinishExitImmediately() {
        val exit = SpeechEntranceProgress(0f, reversing = true)
        assertEquals(1f, exit.advance(0), 0f)
        assertTrue(exit.finished)
    }
    @Test fun preparationDoesNotAdvanceTheFirstFrame() {
        val motion = SpeechEntranceProgress()
        assertEquals(0f, motion.advance(3_500_000_000L), 0f)
        assertFalse(motion.finished)
    }
    @Test fun recordedColdWindowStallDoesNotSkipTheRise() {
        val motion = SpeechEntranceProgress()
        // 实机冷打开在 2651 → 2784 ms 阻塞，旧 ValueAnimator 一次前进了水体高度的 46%。
        var previous = 0f
        for (millis in listOf(2600L, 2651L, 2784L, 2838L, 2846L, 2862L)) {
            val next = motion.advance(millis * 1_000_000)
            assertTrue("一次帧推进不可跳过大段入场：$previous → $next", next - previous <= .2f)
            assertTrue(next >= previous)
            previous = next
        }
        assertFalse(motion.finished)
        for (millis in 2879L..3100L step 16) motion.advance(millis * 1_000_000)
        assertTrue(motion.finished)
        assertEquals(1f, motion.advance(4_000_000_000L), 0f)
    }
    @Test fun normalRefreshRatesKeepThe180MillisecondTiming() {
        for (hz in listOf(60, 90, 120)) {
            val motion = SpeechEntranceProgress()
            var frame = 0
            while (!motion.finished) motion.advance(frame++ * (1_000_000_000L / hz))
            val durationMs = (frame - 1) * 1000.0 / hz
            assertTrue("$hz Hz: $durationMs ms", durationMs in 180.0..197.0)
        }
    }
    @Test fun disabledSystemAnimationsFinishWithoutExtraFrames() {
        val motion = SpeechEntranceProgress(0f)
        assertEquals(1f, motion.advance(0), 0f)
        assertTrue(motion.finished)
    }
}
