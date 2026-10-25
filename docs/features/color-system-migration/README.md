# 颜色系统迁移

状态：已完成渐变及记事背景信息的传递，一部分渲染后续工作仍待处理。

2026-10-25：首页新建已采用 OKLCH 色系分层随机，纯色与渐变端点共同避开近期色系，保留全色域及取消后保色设置。全量 JVM 测试 1839 通过、3 项既有跳过。Debug `202610250948` 已发布阿里云，并完成远端 APK 与日志核验，详见会话记录。

## 文档

- [迁移计划](plan.md)：完整方案、决策、阶段状态与风险；保留历史正文，供代码注释引用。
- [随机背景色系分布调研](random-color-distribution-2026-10-25.md)：2026-10-25 核查绿色偏多，包含网上调研、300 万次离线抽样和方案比较，保留旧算法基线。
- [OKLCH 分层随机实现与验证](balanced-random-backgrounds-2026-10-25.md)：后续获用户授权实现，记录算法、全色域边界处理、缓存兼容、6 万次分布对照和回归结果。
- [偏好](preferences.md)、[决策](decisions.md)、[会话记录](sessions.md)、[后续工作](followups.md)。

## 相关记录

- 暂无独立 ADR。
- 领域术语见根目录 `CONTEXT.md` 中的 Thing Background、Thing Foreground 和 Thing Background Information。
- 早期全局记录见 `memory/decisions.md`、`memory/sessions.md` 和 `memory/followups.md` 的 2026-05-18 前后条目。
