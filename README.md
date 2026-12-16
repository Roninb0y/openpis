<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/brand/openpis-logo-dark.svg" />
    <img src="docs/brand/openpis-logo.svg" alt="OpenPIS 云轨牡丹 · 盾构旋花徽" width="88" />
  </picture>
</p>

# OpenPIS · 轨道交通乘客信息播控平台

> **源自轨道交通企业实习实践并完成深度工程重构的分布式乘客信息发布系统（PIS v2.0）**
>
> 完整打通 **「媒体资产 → 播表编排 → 可视化版面 → 栏目绑定 → 多级仲裁调度 → 终端实时播控 → 一键应急插播 → 运维报表闭环」**。

[![CI](https://github.com/Roninb0y/openpis/actions/workflows/ci.yml/badge.svg)](https://github.com/Roninb0y/openpis/actions/workflows/ci.yml)
[![Quick Start](https://img.shields.io/badge/Quick%20Start-%E5%BF%AB%E9%80%9F%E5%BC%80%E5%A7%8B%E9%A1%B5-2563eb)](https://roninb0y.github.io/openpis/)
![Java](https://img.shields.io/badge/Java-17%2B-blue)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5-green)
![Vue](https://img.shields.io/badge/Vue-3.5-42b883)
![TypeScript](https://img.shields.io/badge/TypeScript-5.6-3178c6)

🌐 **在线快速开始与项目展示页**：[https://roninb0y.github.io/openpis/](https://roninb0y.github.io/openpis/)

---

## 项目背景与演进

本项目源自作者在**轨道交通企业实习期间**参与的乘客信息系统（PIS）研发实践。实习期间针对商业 PIS 软件链路冗长、联调成本高的问题，提炼并落地了覆盖站台屏与车载屏核心业务的最小闭环原型（v1.0）。

实习结束后，结合工程复盘与对**分布式一致性、播控调度算法、现代前端架构及自动化测试体系**的深入学习，作者对原系统进行了系统性的 **v2.0 架构重构与视觉重塑**：

- **解决并发与事务一致性隐患**：将计划变更广播重构为事务提交后置触发（`@TransactionalEventListener(AFTER_COMMIT)`），修复 WebSocket 同编码重连会话覆盖误删与并发写冲突，彻底消除多处 N+1 查询瓶颈。
- **贴合轨交真实调度业务**：抽离确定性调度仲裁引擎 `ScheduleArbitrator`，支持 **全线 / 线路 / 屏组 / 单终端** 四级靶向投放、**跨零点时段延续解析**、终端心跳超时自动离线巡检及突发事件 **一键紧急插播**。
- **大厂级 OCC 控制台重塑**：建立支持浅色极简 / 深色 OCC 双主题的 Design System，重构 OCC 态势驾驶舱、三栏 Konva 布局工作室（网格吸附、30 步撤销/重做、轨交版面模板）、计划 24 小时冲突时间轴与浏览器端零依赖视频首帧截取。
- **构建可验证工程门禁**：补齐前后端双端自动化测试体系（后端 22 项 JUnit 5 单测 + 前端 `vue-tsc` + 12 项真实 Chromium Playwright 回归测试）。

---

## v1.0 → v2.0 核心架构演进对比

| 维度 | v1.0（实习闭环原型） | v2.0（深度重构与工程升级） |
|---|---|---|
| **调度仲裁** | 简单列表遍历，`start == end` 存在全天误命中边界漏洞 | 独立 `ScheduleArbitrator`：**类型优先级 (`emergency > insert > loop`) → 范围精准度 (`DEVICE > GROUP > LINE > ALL`) → 跨零点延续 → 更新时间** |
| **实时信令与并发** | 事务内广播易读脏数据；WS 关闭直接 `remove(code)` | `AFTER_COMMIT` 按线路/屏组/终端定向推送；`remove(code, session)` + 会话级同步写 + `PLAYING_ACK` 在播回执 |
| **数据性能与一致性** | 列表/详情/解析多处 N+1 查询；删文件与删库非原子 | `GROUP BY` 聚合与 `findAllById` 批量加载；`ResourceDeleteCheckEvent` 下游引用拦截；事务提交后清理磁盘 |
| **前端工作台与 UI** | 传统深灰后台，缺设备运维页，图层上下移存在反转 bug | Linear/Arco 风格双主题驾驶舱、OCC 应急插播弹窗、三栏 Konva 布局工作室、24h 可视化排期时间轴 |
| **多媒体与终端隔离** | 视频无封面且时长纯手填；播放器共用管理端 axios | 浏览器 Canvas 零 FFmpeg 自动抽帧与时长识别；`playerHttp` 隔离过期管理 Token；`D` 键工程调试 HUD |
| **质量门禁** | 无后端单测，无前端类型检查门禁 | 后端 **22 项 JUnit 5** + 前端 **`vue-tsc` + 12 项 Playwright Chromium 回归**，接入 GitHub Actions CI |

---

## 系统架构

```
┌─────────────────────────────────────────────────────────────────────────┐
│               Web 管理控制台 (Vue 3 + TS + Pinia + Element Plus)         │
│  OCC驾驶舱 │ 终端监控 │ 媒体画廊 │ 播表 │ Konva三栏工作台 │ 24h时间轴 │ 报表 │
└───────────────────────────────┬─────────────────────────────────────────┘
                                │ REST API (JWT + RBAC) / WebSocket
┌───────────────────────────────▼─────────────────────────────────────────┐
│                  后端引擎 (Spring Boot 3.5 九模块 Maven)                 │
│  openpis-common   统一返回体 / 分页钳位 / 缓存JWT / 事务后置事件模型       │
│  openpis-system   Spring Security 无状态鉴权 / RBAC / 账号与密码管理      │
│  openpis-material 原子文件上传 / 视频封面存储 / 提交后删盘 / 引用检查      │
│  openpis-playlist / layout / program / plan   N+1消除 + 删除引用保护     │
│  openpis-player   ScheduleArbitrator / 定向WS推流 / 心跳巡检 / 应急插播   │
│  openpis-admin    启动入口 / RailTransitDemoSeeder 轨交演示数据初始化     │
└──────────────┬───────────────────────────────────────────┬──────────────┘
               │                                           │
       ┌───────▼───────┐                          ┌────────▼────────┐
       │  MySQL 8.0    │                          │ 本地媒体文件存储  │
       │  (业务与日志)  │                          │  /uploads/**    │
       └───────────────┘                          └─────────────────┘

       ┌──────────────────────────────────────────────────────────┐
       │  Web 播放终端 /player?code=LINE1-P01（独立无鉴权客户端）     │
       │  拉取 /api/player/current → 多区自适应渲染 → D 键调试 HUD   │
       └──────────────────────────────────────────────────────────┘
```

---

<a id="quick-start"></a>

## 快速开始

### 方式一：Docker Compose 一键部署（推荐）

```bash
git clone https://github.com/Roninb0y/openpis.git
cd openpis
cp .env.example .env   # 按需修改 MYSQL_ROOT_PASSWORD
docker compose up -d --build
```

启动完成后（空白库会自动触发 `RailTransitDemoSeeder` 写入 1号线 / 2号线演示资产与 7 日数据）：

- **管理控制台**：[http://localhost:8081](http://localhost:8081)（管理员 `admin / 123456`，操作员 `operator / 123456`）
- **站台演示播放屏**：[http://localhost:8081/player?code=LINE1-P01](http://localhost:8081/player?code=LINE1-P01)（按 `D` 键唤出终端遥测 HUD）

### 方式二：本地源码运行

前置要求：JDK 17+、Node.js 20+、MySQL 8.0

```bash
# 1. 创建数据库
mysql -uroot -p -e "CREATE DATABASE IF NOT EXISTS openpis_lite DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci"

# 2. 构建并启动后端（建议在 openpis-server/application-local.yml 配置数据库密码）
cd openpis-server
mvn -B -s settings.xml package
java -jar openpis-admin/target/openpis-admin-1.0.0.jar

# 3. 启动前端开发服务器
cd ../openpis-web
npm install
npm run dev
```

访问 `http://localhost:5173`（管理控制台）或 `http://localhost:5173/player?code=LINE1-P01`（站台播放端）。

---

## 自动化测试与质量门禁

```bash
# 后端全模块单元测试与打包（JUnit 5 + Mockito，无需启动 MySQL）
cd openpis-server
mvn -B -s settings.xml verify

# 前端类型检查、生产构建与 Playwright 浏览器回归测试
cd ../openpis-web
npm run typecheck
npm run build
npx playwright install chromium
npm test
```

---

## 相关文档

- [详细使用手册（USAGE.md）](USAGE.md)
- [版本变更日志（CHANGELOG.md）](CHANGELOG.md)
- [参与贡献指南（CONTRIBUTING.md）](CONTRIBUTING.md)
- [安全策略（SECURITY.md）](SECURITY.md)

## 许可协议

[MIT License](LICENSE)
