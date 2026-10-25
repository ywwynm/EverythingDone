package com.ywwynm.everythingdone.views.recording.fablesol

import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/** 渲染线程独占的可替换状态；首次使用前不在 UI 线程分配模拟数据。 */
internal class FableSolMutableLazy<T : Any>(private val create: () -> T) :
    Lazy<T>, ReadWriteProperty<Any?, T> {
    private var current: T? = null
    override val value: T get() = current ?: create().also { current = it }
    override fun isInitialized() = current != null
    // 展开为与普通 lazy 相同的 value 读取，不在逐顶点热路径传递 KProperty 元数据。
    @Suppress("NOTHING_TO_INLINE", "OVERRIDE_BY_INLINE")
    override inline fun getValue(thisRef: Any?, property: KProperty<*>) = value
    override fun setValue(thisRef: Any?, property: KProperty<*>, value: T) { current = value }
}
