# 启动姿态与水层展开诊断探针

此目录的 `FableSolStartupLayeringProbe` 只由显式 Gradle init script 引入，不进入 APK 或日常单测。用途是保留旧问题、检验原因，**不是已经修复问题的回归测试**。设备验证脚本则调用 APK 的 Debug 专用探针。

后续用户已授权修复。本目录的历史探针显式调用通用 `setGravity`／`applyLatestGravity`，继续保留旧首页调用序列用于原因对照；它不启用新增的首页独立首姿态通道。新实现回归位于 `app/src/test/java/com/ywwynm/everythingdone/views/recording/fablesol/FableSolHomeStartupPoseTest.kt`，实际首页窗口验证通过 `SpeechHomeEntryProbe` 的 `startupTilt=true` 模式进行。

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests '*FableSolStartupLayeringProbe' -I docs/features/offline-speech-input/benchmark/startup-layering/probe.init.gradle
& 'C:/Users/ywwynm/miniconda3/envs/everythingdone/python.exe' -X utf8 docs/features/offline-speech-input/benchmark/startup-layering/summarize.py
```

探针执行生产 `FableSolGlRenderer.setGravity()`、`applyLatestGravity()`、模拟更新及 `buildFrame()`，从实际顶点插值得到前后锚行跨度。Robolectric 提供 Android 环境，资源桩只返回圆角尺寸；不创建 EGL、不执行 GPU 绘制。按生产调用顺序重放中性预热与真实姿态的交接，**未执行首页/弹窗真实 View 生命周期**。

- 基线：默认参数，保留自然环境波与方向波包，无声音；首页先提交中性样本，弹窗由真实首样本初始化。固定滚转 10°、俯仰 30°。
- 控制组：去除环境、漫游、主浪、方向谱和方向波包，隔离倾斜。初生方向波包不受四项 gain 控制，必须显式清除，不能把残余自然波误当惯性。
- 四种姿态：纯俯仰 +30°、纯俯仰 -30°、纯滚转 30°、滚转 10° 加俯仰 30°。
- 七种配置：首页现状、首页真实首样本初始化、仅物理宽度改为 280 dp、关闭扩展覆盖、弹窗现状、弹窗强制中性首样本、首页投影视角固定为中性。所有对照都从独立相同初态开始；首页现有参考回弹场没有关闭。
- 每场景推进 2 秒、120 Hz；无声输入，共 30 组场景。实际冻结的 180 ms 不推进模拟；报告零点是开始消费真实姿态，不能解释为长按到显示的绝对时间。
- CSV 位于 `app/build/diagnostics/startup-layering/`，小型摘要归档于本目录。

历史诊断断言确认：无声且声音层距执行器恒定时，旧首页调用协议仍触发额外回弹；真实首样本初始化可消除该回弹；纯俯仰下改变宽度不能消除现象。新实现使用前述独立回归和实际窗口探针验收，不把旧协议断言当成修复成功标准。

`verify-devices.py` 默认只操作本会话授权的三星、魅族、一加，安装当前 Debug APK 并取消全部录音；支持设备名、`--mode compatibility`、`--kind startup|silent|cancel` 及独立 `--output` 目录，方便仅复验受影响路径。`summarize-devices.py` 将 build 目录原始报告压缩到 `device-validation.json`，保留哈希、首样本与有效缓冲时序。时间均来自 Instrumentation，不作为实际 fps 或长按手势延迟。
