# Color System Migration Preferences

## 2026-10-25：采用分层随机与近期防重复

用户已明确要求实现「色系分层随机＋近期防重复」，使用 OKLCH，同时考虑纯色和渐变两端，保留全色域可选，兼容「取消新建记事后重新选取随机颜色」设置。完成测试、更新文档并发布阿里云 Debug。此要求更新历史 Q5 的均匀 RGB 概率规则，但保留不限定明度／彩度范围的偏好。

## 2026-10-25：随机背景色系分布调研

用户观察到随机新建记事较容易出现绿色系，要求检查当前算法是否存在偏向，并通过网上调研寻找避免方法。本轮先分析现有生成、渐变与避相近色规则，结合可复现实验区分通道概率、色系分类和感知分布；尚未选择新的生成策略。

Migrated from global `memory/preferences.md` on 2026-06-06. This file keeps feature-scoped history out of startup memory while preserving the original notes.

## Color migration & UI gradients

**Principle: "If it can render gradient, make it render gradient."**
When migrating UI elements to the `ThingBackground` model, propagate
the full `ThingBackground` signal (not just `representativeColor()`)
to any view whose Android API permits a `Drawable`, `Shader`, or
custom-painted background. Only fall back to `representativeColor()`
when the platform API strictly accepts a single int (PorterDuff tints,
`RippleDrawable` `ColorStateList`, `EdgeEffect.setColor`,
`Notification.setColor`, FAB `setBackgroundTintList`, `setHighlightColor`,
cursor tint, `ProgressBar` tint).

**Ripple waveform** is an accepted single-int compromise:
`RippleDrawable` `ColorStateList` cannot hold a gradient — the
"water-ripple color" itself stays representative. The fake-ripple
alternative (`onTouch` + manual `GradientDrawable` scale animation)
is on the backlog as a follow-up iteration, not current scope.

## Material FAB → fake-FAB

When a Material `FloatingActionButton` blocks gradient rendering
(`setBackgroundTintList` is single-int only), replace it with the
"fake-FAB" pattern used in `ColorPicker.FabViewHolder` / `color_picker_fab.xml`:
clipped-to-oval `FrameLayout` + inner background `View` carrying a
`GradientDrawable` + `setForeground(BackgroundUtil.circularRipple(...))`.
Outline and clipping installed in code via `setOutlineProvider`.
