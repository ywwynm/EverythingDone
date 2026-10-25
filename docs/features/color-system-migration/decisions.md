# Color System Migration Decisions

## 2026-10-25：分层取色实现方案

- 采用八个内部 OKLCH 彩色色系：红、橙、黄、绿、青、蓝、紫、粉／品红。每轮每个彩色色系使用一次，随机决定顺序；与搜索的 HSL 分类分离，不更改已持久化的搜索标识。
- 纯色贡献一个端点，渐变贡献两个端点。统一避开最近四个已接受端点的色系；中性色独立低概率抽取，同样进入历史。色差重试留在已选色系内，不重新抽背景类型或消耗额外色系名额。
- 保持纯色／渐变的基础 50/50 概率。色彩先确定色系，在 OKLCH 中抽色相、明度及当前 sRGB 色域允许的彩度。中性色单独覆盖低彩度区域，明度和彩度不施加固定风格范围；邻近色差改用 OKLab。
- 抽样器作为进程内状态保留，只有实际生成新背景才推进历史；读取缓存、取消且保色不会推进。保留已有结果消费标记和快速新建通知联动。
- 提取现有 Oklab 转换为不依赖 Android 的公共数学工具，原 FableSol 接口委托到同一实现，避免应用取色依赖录音视觉模块。
- 验证使用真实生成器的固定种子分布、全色域边界／往返、渐变端点和邻居，以及实际 App／语音／详情结果入口的设置兼容回归。不使用 ADB。

### 实施中的色域边界发现

全色域回归发现 `#000001` 无法取回：其 OKLCH 彩度约 0.02105，但既有 `maximumSrgbChroma` 从中性色向外二分只返回约 0.01785。该蓝色色相的有效 sRGB 彩度可能有不连续区间，因此「中性色连通区间的上界」不能当作完整色域的最大值。新取色器将求出固定明度／色相下各 RGB 通道三次多项式与 0、1 的交点，枚举全部有效彩度区间后抽样；既有 FableSol 映射保留原行为。

首轮样张和统计显示，均匀抽彩度会让低彩度样本偏多；因此改为按有效色平面面积（C²）加权。所有有效彩度区间仍可被抽到，中性色单独配额，不增加固定风格裁切。明度使用独立全范围 RGB 样本的 OKLab 明度，以保留原先的大致明暗分布。


## 2026-10-21 - 背景 JSON 解析复用

完全不可变的 `ThingBackground` 按完整 JSON 使用有界内存缓存，与卡片、详情附件外观采用同一机制。纯色、渐变、未知方向及旧颜色回退保持原行为；不改变颜色计算、数据库结构或写入。详见 [详情转场解析优化](../thing-detail-transition/appearance-parsing-2026-10-21.md)。

Migrated from global `memory/decisions.md` on 2026-06-06. This file keeps feature-scoped history out of startup memory while preserving the original notes.

## 2026-05-27 - Widget card icons must be luminance-adaptive like card text

RemoteViews do not inherit the normal `BaseThingsAdapter` icon tint pipeline.
Every widget card icon that sits directly on a Thing background should therefore
be set explicitly from the Thing representative colour: black-side assets or a
black color filter on light backgrounds, white-side assets or a white color
filter on dark backgrounds. This covers checklist state, private lock,
sticky/ongoing, reminder/goal, habit, habit record, audio attachment, and
finished/deleted state icons.

## 2026-06-25 - accent 默认强调渐变统一配白色前景

App 默认强调渐变（accent #F66048 → accent2 #FFAE36）的代表色（两端 RGB 平均 ≈ #FA873F）
Rec.601 亮度约 161，刚好高于 `isLight` 的 150 阈值，会被判成浅色背景而配深色前景，但它视觉上
更适合白色前景。

为此在 `BackgroundUtil` 增加接收完整 `ThingBackground` 的 `isLight(ThingBackground)` 与
`onColor(ThingBackground, alpha)` 重载，并加 `isAccentGradient(bg)`：当背景是 accent ↔ accent2
两色渐变（起止顺序不限）时，`isLight` 直接返回 false（按深色背景处理）→ 前景走白；其余背景仍按
代表色亮度判断。必须传完整 `ThingBackground` 而非先 `representativeColor()`——代表色会抹平渐变
两端，无法识别 accent 渐变。

各处"根据背景自适应前景明暗"的调用改为传 `ThingBackground`：首页/文件夹卡片
（`BaseThingsAdapter`）、抽屉与筛选条选中态（`ThingStatusSegmentedView` / `ThingFilterPanel` /
`DrawerNavigationView`）、上下文操作栏与状态栏（`ThingsActivity`，其前景从原来硬编码黑色改为
`onColor(background)`）、详情页前景与菜单图标（`DetailActivity.applyForegroundColors` 等，`color`
仍保留用于 ripple / checklist 强调色）、记事卡片外观与详情附件外观弹窗文字、桌面 widget
（`AppWidgetHelper` 新增 `isThingBackgroundLight(thing)`）。纯色及非 accent 渐变背景行为不变。
