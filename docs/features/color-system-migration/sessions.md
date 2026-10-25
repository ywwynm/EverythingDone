# 颜色系统会话记录

## 2026-10-25：实现 OKLCH 分层随机背景

按用户确认方案新增有状态 `RandomThingBackgroundGenerator`：八个彩色色系按轮次均衡，纯色和渐变端点共享最近四个端点的历史，中性色独立低概率出现。邻居按真实端点比较 OKLab 色差，候选重试不改变配额；App 缓存和取消取色开关继续控制何时实际生成。

提取公共 `OklabColor`，保留 FableSol 既有接口；全色域回归发现固定色相的 sRGB 彩度可能有不连续区间，增加全部有效区间求解，保留高彩度蓝色。彩度按 C² 面积加权，低彩度与黑白仍可选。

新增 15 项回归，修正一项依赖旧赋值文本的静态测试，改由实际缓存入口验证。全量 JVM 测试 1842 项，1839 通过、3 项既有跳过，无失败。真实生成器三种子共 6 万次抽样，各彩色色系约占端点 12.06%；按旧 HSL 口径，纯色绿色约 12.71%，整体含绿约 18.87%。文档、统计与样张已更新，详见 [实现与验证](balanced-random-backgrounds-2026-10-25.md)。

通过 `:app:publishDebugUpdate` 传入 [归档发布日志](debug-updates/update-20261025174737.md)，北京时间 17:48 发布 Debug `202610250948`。远端完整 APK、元数据、SHA-256 与日志一致，DEX 确认包含新生成器及完整色域函数。SHA-256：`a7a1002f9e0fcb55dc624ff1461828123d59d00053de5302a42e79b1e67628e6`。本次未连接设备。

用户随后要求将本次 OKLCH 实现、测试、调研记录与验证产物、功能文档和对应发布日志一并提交 Git，并使用详细的中英文提交说明；本次归档范围据此确定。

## 2026-10-25：随机背景绿色偏多的调研

核查 App 的 RGB 抽样、渐变端点、代表色及相邻避色；结合官方文档和原作者资料，完成三组各 100 万次可复现离线抽样。按现有搜索分类，原始场景纯色为绿色约 25.81%，渐变含绿色端点约 45.12%，全体约 35.47%；换种子基本一致，模拟邻居避色仍约 35.20%。HSL 六个等宽区间近似均匀，但现有色系范围和 OKLCH 等角色相分布并不均衡。

归档 [研究报告](random-color-distribution-2026-10-25.md)、Java 抽样脚本、Python 统计脚本、结构化结果及已检查的图表。建议色系分层概率、短期防重复、渐变两端共同计数，并利用 OKLCH 控制感知属性。没有修改应用取色算法、连接设备或再次发布；后续策略待确定。

同日上一项取消新建取色设置已提交为 `e733c147`，代码、回归测试、功能文档与阿里云 Debug 发布日志均包含在该提交中。

## 2026-10-21 - 背景解析结果复用

不可变 `ThingBackground` 接入按完整 JSON 匹配的有界缓存，保留纯色、渐变、未知方向和旧颜色回退。三机原数据的解析结果与优化前一致，模拟记事背景变更及横竖屏返回验证通过。随 debug `202610210308` 发布并安装，详见 [详情转场解析优化](../thing-detail-transition/appearance-parsing-2026-10-21.md)。没有 Git 提交。

## 2026-06-25 - accent 渐变背景统一配白色前景

- 需求：所有"根据颜色/渐变背景自适应前景明暗"的地方，当背景是 App 默认强调渐变
  （accent + accent2）时直接配白色前景。
- 根因与实现见 [decisions.md](decisions.md) 同日条目。核心是 `BackgroundUtil` 新增
  `isLight(ThingBackground)` / `onColor(ThingBackground, alpha)` / `isAccentGradient(bg)`，
  并把 `BaseThingsAdapter`、`ThingStatusSegmentedView`、`ThingFilterPanel`、
  `DrawerNavigationView`、`ThingsActivity`、`DetailActivity`、`BaseThingWidgetConfiguration`、
  `GradientOrientationDialogFragment`、`AppWidgetHelper` 等处的明暗判断从"先取代表色再判断"
  改为传完整背景。
- 关键认识：`isLight(Int)` 在调用前背景已被 `representativeColor()` 抹成单色，拿不到渐变两端，
  所以无法"只改一个函数"覆盖；必须新增接收 `ThingBackground` 的重载并把调用点改为传背景。

Verification:
- `:app:assembleDebug` 通过（无 error / warning）。
- 纯视觉调整，未在本会话做真机验证，交用户自测。

Publish:
- `publishDebugUpdate "-PdebugUpdateNotesFile=docs/features/color-system-migration/debug-updates/update-20260625121506.md"`
  通过，发布 debug update `202606250415` 到
  `http://120.25.194.207/everythingdone-updates/debug/latest.json`。
- 未创建 Git 提交。

## 2026-06-25 - 补修：根目录上下文操作栏在 accent 渐变下前景仍为黑

- 用户反馈上一版后，根目录长按进入选择模式时，上下文操作栏前景仍是黑色。
- 根因：`refreshContextualToolbarForeground`（由 menu-items-changed 回调触发，会覆盖
  `applyContextualStatusBarChrome` 设的前景）仍是旧逻辑——根目录（folderBackground 为空）时
  foreground 硬编码 `black_86p`。
- 修复：与 `applyContextualStatusBarChrome` 统一，`background = folderBackground ?:
  App.defaultAccentBackground`、`foreground = onColor(background, ON_ALPHA_PRIMARY)`，accent 渐变
  → 白。
- 顺带统一排查确认：`applyThingCardAppearanceSelectedPill` /
  `applyDetailAttachmentAppearanceSelectedPill` 的 else 分支不是 bug——accentBackground 为空时
  pill 背景是纯色代表色而非渐变，前景配黑自洽；FAB 根目录图标用深色是既有的有意设计，不在本
  次范围。

Verification:
- `:app:assembleDebug` 通过（无 error / warning）。交用户自测。

Publish:
- `publishDebugUpdate "-PdebugUpdateNotesFile=docs/features/color-system-migration/debug-updates/update-20260625125751.md"`
  通过，发布 debug update `202606250458` 到
  `http://120.25.194.207/everythingdone-updates/debug/latest.json`。
- 未创建 Git 提交。
