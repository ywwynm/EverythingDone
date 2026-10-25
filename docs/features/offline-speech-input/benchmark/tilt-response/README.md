# 倾斜响应诊断重放

此目录是显式运行的诊断探针，不参与 APK 或日常单测。复用生产 `FableSolSimulation`、`FableSolContinuousSurface`，只替换尺寸与确定的姿态输入；不复制物理实现，不连接设备。

`FableSolTiltResponseTest` 显式关闭首页参考回弹场，以便修复后继续复现旧版差异。新版五项回归位于常规测试源 `FableSolHomeTiltResponseTest`；修复后的数值和四机结果见[实现报告](../../home-tilt-response-2026-10-25.md)及[归档摘要](../home-tilt-validation-2026-10-25.json)。

在仓库根目录执行：

```powershell
.\gradlew.bat -I docs/features/offline-speech-input/benchmark/tilt-response/probe.init.gradle :app:testDebugUnitTest --tests '*FableSolTiltResponseTest'
& 'C:\Users\ywwynm\miniconda3\envs\everythingdone\python.exe' -X utf8 docs/features/offline-speech-input/benchmark/tilt-response/analyze.py
```

原始 CSV 写入忽略的 `app/build/diagnostics/`；摘要写入本目录 `summary-2026-10-25.json`。首次探针检查 30° 阶跃下九层基础惯性逐位一致；第二项记录连续摆动，分析脚本另检查尺寸变化时基础滚转／俯仰与无回弹斜面不变，并计算最终前／后排曲面的相位。

记录的滞后是 0.4 Hz 输入下的拟合相位，不能视为麦克风、传感器、GPU 或真实屏幕的端到端时延。`home_expanded_physics_280` 只用于单变量归因，不能直接作为产品修复：它同时改变体积和边界。

方法、结果及判断见[分析报告](../../tilt-response-analysis-2026-10-25.md)。
