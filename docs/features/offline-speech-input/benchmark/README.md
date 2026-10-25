# 对照材料

- `tilt-response/`：首页与音频弹窗的确定性倾斜重放、分析脚本及数值摘要；分开比较物理宽度、扩展采样和渲染频率，不代表实机端到端时延。
- `home-tilt-validation-2026-10-25.json`：首页倾斜惯性修复的四机实际呈现、温控异常轮次、96 帧像素、72 倾角与 40 项交互回归；可用 `tilt-response/collect-device-validation.py <原始诊断目录>` 只读重新汇总，不连接设备。
- `references.json`：测试前固定的 12 条参考文本、声音、语速、噪声条件及 WAV 摘要。
- `accuracy-2026-10-23.json`：160／480 ms 的逐条识别文字、编辑距离与错误回溯；均为已知合成语音，不包含环境录音。
- `analyze-comparison.py`：用标准库读取本机原始 JSON，生成数值 CSV 与逐条错误。调用方式为 `python analyze-comparison.py <device-tests 目录>`；本轮目录为仓库下 `build/offline-speech-prototype/device-tests`。
- `../preload-measurements-2026-10-23.csv`：四台设备本轮有效性能测试的汇总，不包含麦克风识别文字。
- `final-validation-2026-10-25.json`：提交前归档的最终验证摘要，含四机修改前后实际呈现与提交帧率、显示延迟、温控快照、数值／像素一致性、全屏覆盖、交互回归及发布包校验；只整理已有结果，没有重新操作设备，也不包含真实语音或用户记事。详细方法与局限见[持续倾斜诊断](../sweep-regression-2026-10-25.md)。

原始 JSON、模型和 WAV 位于忽略的 `build/offline-speech-prototype/`，不将数百 MiB 权重加入仓库。TTS 由 Windows 自带 `System.Speech` 的 Huihui／Zira 生成，经现有 FFmpeg 转为 48 kHz 单声道 PCM16；白噪声由已有 NumPy、固定 seed 42 生成。测试手机上的模型由 Android CPU 执行，没有新增 Python 训练／转换环境。

普通 Activity 批次入口为 `.speechprototype.OfflineSpeechBenchmarkActivity`，仅 Debug 包存在且要求 `android.permission.DUMP`。把 WAV 和计划放在应用私有 `files/speech-prototype-test/` 中，再以 `am start -S -W -n com.ywwynm.everythingdone/.speechprototype.OfflineSpeechBenchmarkActivity --es plan <私有计划绝对路径>` 启动。需要遵守仓库 adb 授权约束，设备必须解锁。

计划格式：`{"id":"唯一批次名","jobs":[{"id":"160-both","wave":"私有 WAV 绝对路径","chunkMs":160,"mode":"both","threads":1}]}`。`mode` 可为 `asr`、`fable`、`both`；可选 `durationMs` 与 `cancel` 用于取消检查。禁止外部计划启动麦克风。

结果写入 `files/speech-prototype-benchmark/<id>.json`。`completed` 表示批次结束，仍须检查每项 `status`、实际音频时长、溢出及生命周期；失败项不得计入性能均值。不要用未授权设备执行，不要把 Instrumentation 数据与正常 Activity 性能混用。
