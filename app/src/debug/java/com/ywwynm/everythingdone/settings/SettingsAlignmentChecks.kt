package com.ywwynm.everythingdone.settings

import android.app.Activity
import android.graphics.Rect
import android.graphics.RectF
import android.view.View
import android.view.ViewGroup
import android.widget.CompoundButton
import android.widget.ImageView
import android.widget.TextView
import com.ywwynm.everythingdone.R
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

/** 读取真实页面已绘制的 Drawable 与文字坐标，以设置首页为唯一横向基准。 */
class SettingsAlignmentChecks(
    private val verify: (String, Boolean) -> Unit,
    private val samples: JSONArray
) {
    private var iconCenter = 0f
    private var textStart = 0f
    private var trailingCenter = 0f

    private fun views(root: View): Sequence<View> = sequence {
        yield(root)
        if (root is ViewGroup) for (i in 0 until root.childCount) yieldAll(views(root.getChildAt(i)))
    }

    private fun x(view: View): Float = IntArray(2).also(view::getLocationOnScreen)[0].toFloat()
    private fun name(view: View): String = if (view.id == View.NO_ID) view.javaClass.simpleName
        else view.resources.getResourceEntryName(view.id)
    private fun textX(view: TextView) = x(view) + view.compoundPaddingLeft
    private fun iconX(view: TextView): Float {
        val drawable = checkNotNull(view.compoundDrawablesRelative[0])
        return x(view) + view.paddingLeft + drawable.bounds.width() / 2f
    }
    private fun controlX(view: CompoundButton): Float =
        x(view) + checkNotNull(view.buttonDrawable).bounds.exactCenterX()

    fun reference(activity: Activity) {
        val title = activity.findViewById<TextView>(R.id.tv_title_group_ui_settings)
        iconCenter = iconX(title)
        textStart = textX(title)
        trailingCenter = controlX(activity.findViewById(R.id.cb_follow_system_dark_mode))
        check(iconCenter > 0 && textStart > iconCenter && trailingCenter > textStart)
        samples.put(JSONObject().put("scene", "settings-reference")
            .put("iconCenter", iconCenter).put("textStart", textStart).put("trailingCenter", trailingCenter))
    }

    fun leadingTextIsAligned(view: View): Boolean = abs(x(view) - textStart) <= 1f

    fun inspect(activity: Activity, root: View, scene: String) {
        val screen = Rect().also { root.getGlobalVisibleRect(it) }
        val records = JSONArray()
        fun aligned(label: String, actual: Float, expected: Float) {
            // dp→px 取整允许至多 1 个物理像素；不能用多个 dp 的容差掩盖肉眼可见偏差。
            verify("$scene $label: $actual / $expected", abs(actual - expected) <= 1f)
            records.put(JSONObject().put("element", label).put("x", actual).put("expected", expected))
        }
        for (view in views(root).filter { it.isShown }) {
            val bounds = Rect()
            if (!view.getGlobalVisibleRect(bounds) || bounds.top < screen.top || bounds.bottom > screen.bottom ||
                bounds.height() < view.height) continue
            when {
                view is TextView && name(view).startsWith("tv_title_group_") -> {
                    aligned("${name(view)} icon", iconX(view), iconCenter)
                    aligned("${name(view)} text", textX(view), textStart)
                }
                view is CompoundButton -> {
                    val row = view.parent as ViewGroup
                    val leading = row.indexOfChild(view) == 0 && row is android.widget.LinearLayout
                    aligned("${name(view)} control", controlX(view), if (leading) iconCenter else trailingCenter)
                    if (leading) {
                        val texts = row.getChildAt(1)
                        views(texts).filterIsInstance<TextView>().filter { it.isShown && it.text.isNotEmpty() }
                            .forEach { aligned("${name(view)} ${name(it)} text", textX(it), textStart) }
                    }
                }
                view is ImageView && (name(view).startsWith("btn_") || name(view).endsWith("_delete")) -> {
                    val drawable = view.drawable ?: continue
                    val drawn = RectF(drawable.bounds)
                    view.imageMatrix.mapRect(drawn)
                    aligned("${name(view)} action", x(view) + view.paddingLeft + drawn.centerX(), trailingCenter)
                }
            }
            if (view is TextView && view !is CompoundButton && view.text.isNotEmpty() &&
                !name(view).startsWith("tv_title_group_")) {
                view.layout?.let { layout ->
                    verify("$scene ${name(view)} text width", (0 until layout.lineCount).all {
                        layout.getLineMax(it) <= layout.width + 1 && layout.getEllipsisCount(it) == 0
                    })
                    verify("$scene ${name(view)} text height", layout.height <= view.height - view.compoundPaddingTop - view.compoundPaddingBottom)
                }
            }
        }
        samples.put(JSONObject().put("scene", scene).put("density", activity.resources.displayMetrics.density)
            .put("fontScale", activity.resources.configuration.fontScale).put("coordinates", records))
    }
}
