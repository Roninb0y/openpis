# Changelog

本项目所有显著变更将记录在此文件中。

格式基于 [Keep a Changelog](https://keepachangelog.com/zh-CN/1.1.0/)，
版本号遵循 [语义化版本](https://semver.org/lang/zh-CN/)。

## [2.0.0] - 2026-12-07

全面架构重构与大厂级 UI/UX 升级，定位为 **OpenPIS · 轨道交通乘客信息播控平台**。

### Added

- **OCC 态势驾驶舱与一键紧急插播**：全新首页工作台展示在线终端/WS 长连接、今日播次、生效计划与应急状态；新增 `EmergencyController` / `EmergencyBroadcastDialog`，支持快速文本通告与栏目接管，预设轨交突发事件模板。
- **终端监控中心与分组投放**：`Device` 新增 `lineName`、`stationName`、`groupTag` 与在播快照回执字段；新增 `/api/devices/**` 运维接口、`DeviceStatusScheduler`（90 秒超时自动置离线）及远程强制重载指令。
- **确定性调度仲裁引擎**：抽取 `ScheduleArbitrator`，支持按线路 / 屏组 / 单终端分级投放（`DEVICE > GROUP > LINE > ALL`）、跨零点排期及前日跨零点延续解析，严格屏蔽 `start == end` 退化时段。
- **RBAC 与账号安全**：落地 `@EnableMethodSecurity` 与管理员专属接口（`/api/users/**`、终端删除、全线重载）；新增账号与权限管理页、在线修改密码及 `SecurityConfig` 403 JSON 处理器。
- **前端大厂设计系统与工作台**：引入浅色极简 / 深色 OCC 双主题 Token；重做分栏登录页、可折叠分组侧栏、媒体画廊（浏览器端自动提取视频时长与首帧封面）、三栏 Konva 布局工作室（模板、20px 网格吸附、30 步撤销/重做、方向键微调）、计划 24 小时可视化时间轴与多维统计报表。
- **播放器遥测 HUD 与隔离机制**：新增 `playerHttp` 无鉴权客户端隔离过期管理 Token；播放器支持 `D` 键 / `?debug=1` 工程调试 HUD、`FORCE_RELOAD` 与 `PLAYING_ACK` 回执、断网日志有界重试队列。
- **开箱即用演示数据与自动化测试**：新增 `RailTransitDemoSeeder`（空库幂等生成轨交演示资产与日志）；新增 22 项后端 JUnit 5 单元测试与 2 项 Playwright 回归用例；接入 `vue-tsc --noEmit` 与 `mvn verify` CI 门禁。

### Fixed

- 修复计划发布事件在数据库事务提交前广播导致播放端读到旧数据的竞态问题（改用 `@TransactionalEventListener(AFTER_COMMIT)`）。
- 修复 WebSocket 同编码重连旧会话关闭误删新会话、以及 `PONG` 与广播并发写冲突的问题；修复前端播放器卸载后 WebSocket 无限重连泄漏。
- 消除 `PlaylistService`、`ProgramService`、`PlayerService` 中的多处 N+1 与重复查询；为资源删除增加下游引用检查事件防止悬空引用崩溃。
- 修复 `MaterialService` 上传 WebP 图片缩略图失败、文件与 DB 非原子清理的问题；修复 `LayoutEditor` 图层上下移反转 Bug 与全局事件监听泄漏。

## [1.0.0] - 2026-09-13

首个公开版本：实现数字标牌 / 乘客信息系统的最小业务闭环
（媒体 → 播表 → 布局 → 栏目 → 计划 → 播放 → 报表）。
