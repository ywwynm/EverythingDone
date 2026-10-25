package com.ywwynm.everythingdone.speech

import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class SpeechSessionTest {
    @Test fun `endpoint followed by punctuation remains one paragraph in preview and saved text`() {
        val fragments = listOf("先检查", "，", "，再测试", "，再测试离线识别。")
        var index = -1
        var pending = false
        val stream = object : SpeechStream {
            override fun accept(pcm: FloatArray, rate: Int) {
                if (pcm.size == 1) { index++; pending = true }
            }
            override fun finishInput() {}
            override fun ready() = pending
            override fun decode() { pending = false }
            override fun result() = fragments[index]
            override fun endpoint() = index == 0
            override fun reset() {}
            override fun close() {}
        }
        val previews = mutableListOf<String>()
        var result = ""
        val session = SpeechSession({ committed, provisional -> previews += joinSpeechText(committed, provisional) }, { value, error, cancelled ->
            assertNull(error); assertFalse(cancelled); result = value
        })
        repeat(fragments.size) { session.offer(shortArrayOf(1000), 1, 16000) }
        session.finish(); session.run { stream }
        assertEquals("先检查，再测试离线识别。", result)
        assertTrue(previews.contains("先检查，"))
        assertTrue(previews.all { '\n' !in it })
    }

    private class Stream : SpeechStream {
        val received = mutableListOf<Float>()
        var text = ""
        var closed = false
        var finalized = false
        var endpoint = false
        var pending = false
        override fun accept(pcm: FloatArray, rate: Int) {
            if (pcm.size > 10) return // 收尾补零不生成新的测试文字。
            received += pcm.toList(); pending = true
            text = if (pcm.first() > .5f) "第一段" else "review this PR"
            endpoint = pcm.first() > .5f
        }
        override fun finishInput() { finalized = true }
        override fun ready() = pending
        override fun decode() { pending = false }
        override fun result() = text
        override fun endpoint() = endpoint
        override fun reset() { text = ""; endpoint = false }
        override fun close() { closed = true }
    }
    @Test fun `loading buffers opening words and release drains them before finalizing`() {
        val acquired = CountDownLatch(1)
        val release = CountDownLatch(1)
        val stream = Stream()
        var result = ""
        var calls = 0
        val session = SpeechSession({ _, _ -> }, { value, error, cancelled ->
            assertNull(error); assertFalse(cancelled); result = value; calls++
        })
        val worker = Thread { session.run { acquired.countDown(); assertTrue(release.await(2, TimeUnit.SECONDS)); stream } }
        worker.start(); assertTrue(acquired.await(2, TimeUnit.SECONDS))
        session.offer(shortArrayOf(24000, 23000), 2, 16000)
        session.offer(shortArrayOf(1000), 1, 16000)
        session.finish(); release.countDown(); worker.join(3000)
        assertFalse(worker.isAlive); assertEquals(3, stream.received.size)
        assertEquals("第一段 review this PR", result)
        assertEquals(1, calls); assertTrue(stream.finalized); assertTrue(stream.closed)
    }
    @Test fun `cancel while loading discards input and releases freshly created stream`() {
        val acquired = CountDownLatch(1); val release = CountDownLatch(1)
        val stream = Stream(); var discarded = false
        val session = SpeechSession({ _, _ -> fail("cancelled session produced text") }, { _, _, cancelled -> discarded = cancelled })
        val worker = Thread { session.run { acquired.countDown(); release.await(2, TimeUnit.SECONDS); stream } }
        worker.start(); assertTrue(acquired.await(2, TimeUnit.SECONDS))
        session.offer(shortArrayOf(24000), 1, 16000); session.finish(); session.cancel()
        release.countDown(); worker.join(3000)
        assertFalse(worker.isAlive); assertTrue(discarded); assertTrue(stream.closed)
        assertFalse(stream.finalized); assertTrue(stream.received.isEmpty())
    }
    @Test fun `overflow reports incomplete input rather than silently dropping opening speech`() {
        var error: String? = null
        val session = SpeechSession({ _, _ -> }, { _, failure, _ -> error = failure })
        repeat(1153) { session.offer(shortArrayOf(1000), 1, 16000) }
        session.finish()
        val stream = Stream(); session.run { stream }
        assertNotNull(error); assertTrue(stream.closed); assertFalse(stream.finalized)
    }
    @Test fun `empty release never synthesizes content`() {
        var result: String? = null
        val session = SpeechSession({ _, _ -> }, { value, _, _ -> result = value })
        session.finish(); session.run { Stream() }
        assertEquals("", result)
    }
    @Test fun `sample rate change reports failure and preserves recognized content`() {
        var result = ""; var error: String? = null
        val session = SpeechSession({ _, _ -> }, { value, failure, _ -> result = value; error = failure })
        session.offer(shortArrayOf(24000), 1, 16000)
        session.offer(shortArrayOf(1000), 1, 48000)
        session.finish(); session.run { Stream() }
        assertNotNull(error); assertEquals("第一段", result)
    }

    @Test fun `continuous transcript preserves punctuation and English word boundaries`() {
        val cases = listOf(
            Triple("第一句", "第二句", "第一句第二句"),
            Triple("第一句。", "下一句", "第一句。下一句"),
            Triple("hello", "world", "hello world"),
            Triple("hello", ", world!", "hello, world!"),
            Triple("All done.", "Next step.", "All done. Next step."),
            Triple("先检查", "Android app", "先检查 Android app"),
            Triple("Android app", "再测试", "Android app 再测试"),
            Triple("明天", "10点", "明天10点"),
            Triple("10", "点开会", "10点开会"),
            Triple("打开（", "设置）", "打开（设置）"),
            Triple("\n", " 请说话 ", "请说话"),
            Triple("文字。", "  ", "文字。")
        )
        cases.forEach { (committed, provisional, expected) ->
            assertEquals("$committed | $provisional", expected, joinSpeechText(committed, provisional))
        }
    }
}
