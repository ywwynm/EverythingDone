package com.ywwynm.everythingdone.speech

import android.app.Application
import android.content.Context
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.io.RandomAccessFile

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE, application = Application::class)
class SpeechPreferencesTest {
    private val context get() = RuntimeEnvironment.getApplication()
    private fun installed(variant: SpeechVariant) {
        val directory = File(SpeechAssets.root(context), variant.modelId).apply { mkdirs() }
        // 就绪判断只检查文件大小；此夹具不加载 JNI，也不冒充真实权重校验。
        SpeechAssets.modelFiles(variant).forEach { (name, spec) ->
            RandomAccessFile(File(directory, name), "rw").use { it.setLength(spec.size) }
        }
    }
    @After fun cleanup() {
        SpeechAssets.root(context).deleteRecursively()
        context.getSharedPreferences("offline-speech", Context.MODE_PRIVATE).edit().clear().commit()
    }
    @Test fun `无保存选择时使用已安装的均衡模型`() {
        installed(SpeechVariant.MS480)
        assertEquals(SpeechVariant.MS480, SpeechPreferences.variant(context))
    }
    @Test fun `低延迟缺失时页面与识别都回退到已安装的均衡`() {
        SpeechPreferences.setVariant(context, SpeechVariant.MS160)
        installed(SpeechVariant.MS480)
        assertEquals(SpeechVariant.MS480, SpeechPreferences.variant(context))
        // 不把临时回退覆盖成另一次用户选择。
        assertEquals(160, context.getSharedPreferences("offline-speech", Context.MODE_PRIVATE).getInt("chunk-ms", 0))
    }
    @Test fun `首次只有低延迟可用时选择低延迟`() {
        installed(SpeechVariant.MS160)
        assertEquals(SpeechVariant.MS160, SpeechPreferences.variant(context))
    }
    @Test fun `两个模型可用时保留明确的用户选择`() {
        SpeechVariant.entries.forEach(::installed)
        SpeechPreferences.setVariant(context, SpeechVariant.MS160)
        assertEquals(SpeechVariant.MS160, SpeechPreferences.variant(context))
        SpeechPreferences.setVariant(context, SpeechVariant.MS480)
        assertEquals(SpeechVariant.MS480, SpeechPreferences.variant(context))
    }
    @Test fun `没有可用模型时保留待下载的选择`() {
        SpeechPreferences.setVariant(context, SpeechVariant.MS160)
        assertEquals(SpeechVariant.MS160, SpeechPreferences.variant(context))
    }
}
