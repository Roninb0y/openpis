<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/brand/openpis-logo-dark.svg" />
    <img src="docs/brand/openpis-logo.svg" alt="OpenPIS" width="84" />
  </picture>
</p>

<h1 align="center">OpenPIS</h1>

<p align="center">
  轨道交通站台屏 / 车载多媒体屏乘客信息播控系统（Spring Boot 3.5 + Vue 3）
</p>

<p align="center">
  <a href="https://github.com/Roninb0y/openpis/actions/workflows/ci.yml"><img src="https://github.com/Roninb0y/openpis/actions/workflows/ci.yml/badge.svg" alt="CI" /></a>
  <a href="https://roninb0y.github.io/openpis/"><img src="https://img.shields.io/badge/Docs-Quick%20Start-0e2a5c?style=flat-square" alt="Quick Start" /></a>
  <img src="https://img.shields.io/badge/Java-17%2B-334155?style=flat-square" alt="Java 17+" />
  <img src="https://img.shields.io/badge/License-MIT-475569?style=flat-square" alt="MIT License" />
</p>

在线文档与演示入口：[roninb0y.github.io/openpis](https://roninb0y.github.io/openpis/)

---

## 背景

最早是我在一家轨道交通公司实习时写的乘客信息发布（PIS）原型。当时商业方案部署较重、联调流程长，我先抽出了核心的「素材上传 → 播表 → Konva 版面 → 栏目绑定 → 排期下发 → Web 播放端」流程做成 v1.0。

实习结束后回看代码，v1.0 里其实留了不少工程上的坑：事务还没提交就推 WebSocket 通知导致终端拉到旧计划、同设备重连误删会话、循环查库 N+1、跨零点排期校验直接报错，也没有自动化测试。后来结合实际轨交业务把这些问题系统整理了一遍，重写成现在的 v2.0。

## 功能一览

- **总览与终端监控**：展示在线终端、WebSocket 活跃连接、今日播次，支持按线路（`lineName`）/ 车站 / 屏组（`groupTag`）筛选，90 秒心跳超时自动巡检置为离线，并能直接对单台或全线终端下发 `FORCE_RELOAD`。
- **一键应急插播**：遇到晚点或大客流时，可下发快速文本通告或指定应急栏目覆盖目标范围，接管完成后点击停止即可回落原计划。
- **媒体与播表**：上传图片/视频/txt 字幕（支持浏览端 `<canvas>` 自动提取视频首帧封面和参考时长，不依赖服务端 FFmpeg），按顺序编排并覆盖单项播放时长。
- **版面与栏目**：三栏 Konva.js 画布编辑器，支持 `20px` 网格吸附、60%~140% 缩放、30 步撤销重做以及站台三区/车载条形屏预设模板；栏目将版面与类型匹配的播表绑定在一起。
- **计划编排与播放终端**：支持日/周计划、跨零点延续时段与 24 小时时间轴预览；播放端 `/player?code=LINE1-P01` 免登录全屏运行，按 `D` 键可打开右上角调试浮层看连接状态和当前缩放比例。
- **权限与报表**：区分 `admin` / `operator` 角色（`@PreAuthorize` 控制用户管理、删设备及全线重载接口）；汇总近 N 天日播次、栏目/素材/终端排行及播放类型分布。

## 几个核心实现细节

- **确定性调度裁决（`ScheduleArbitrator`）**
  多条已发布计划同时命中时，按 `播放类型 (emergency > insert > loop)` → `目标精确度 (DEVICE > GROUP > LINE > ALL)` → `updatedAt` 较新 → `planId` 较大的顺序唯一裁决；支持 `22:00`–`02:00` 这类跨零点时段自动回溯前一日日期和星期延续生效。
- **事务提交后推流与会话保护（`PlanChangeRelay` / `PlayerWebSocketHandler`）**
  把事件监听改为 `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)`，保证数据库提交之后再按线路/屏组/终端编码定向下发；断开连接时用 `sessions.remove(code, session)` 比对引用，防止旧连接异步关闭时把刚重连的新会话删掉。
- **删除前引用保护与事后删盘（`ResourceDeleteCheckEvent`）**
  列表与解析改用 `GROUP BY` 聚合和 `findAllById` 批量加载。删除素材、播表、布局或栏目前通过 Spring 事件检查下游引用，被引用直接返回 `400` 拦截；磁盘清理挂在事务 `afterCommit()` 回调之后执行。
- **播放端客户端隔离（`playerHttp`）**
  Web 播放终端使用独立 Axios 实例请求免鉴权接口，避免同一浏览器登录过管理后台且 Token 过期时误触发 `401` 跳转登录页。

## 目录结构

```text
openpis/
├── openpis-server/          # Spring Boot 3.5 (Java 17+，9 个 Maven 模块)
│   ├── openpis-admin        # 启动入口、banner、RailTransitDemoSeeder
│   ├── openpis-common       # Result、PageUtils、JwtUtil、全局异常、事件定义
│   ├── openpis-system       # Spring Security 无状态鉴权、RBAC、用户管理
│   ├── openpis-material     # 文件上传校验、缩略图/视频封面、提交后删盘
│   ├── openpis-playlist     # 播表与明细管理、引用检查
│   ├── openpis-layout       # 版面配置 JSON 存储、引用检查
│   ├── openpis-program      # 栏目与模块播表绑定校验
│   ├── openpis-plan         # 日/周计划、跨零点与范围校验
│   └── openpis-player       # ScheduleArbitrator、WS 推流、心跳巡检、应急插播、报表
├── openpis-web/             # Vue 3.5 + TypeScript + Vite + Element Plus + Konva
├── docs/                    # GitHub Pages 静态说明页与 SVG 品牌资产
├── scripts/                 # 联调冒烟测试脚本
└── docker-compose.yml       # MySQL 8.0 + Server + Nginx 编排
```

## 快速运行

### Docker Compose

空白数据库首次启动时，`RailTransitDemoSeeder` 会自动写入 1号线/2号线演示终端、素材、计划和近 7 天播放日志。

```bash
git clone https://github.com/Roninb0y/openpis.git
cd openpis
cp .env.example .env   # 设置 MYSQL_ROOT_PASSWORD
docker compose up -d --build
```

- 管理控制台：`http://localhost:8081`（管理员 `admin / 123456`，操作员 `operator / 123456`）
- 站台演示屏：`http://localhost:8081/player?code=LINE1-P01`（按 `D` 键查看调试信息）

### 本地源码运行

前置要求：JDK 17+、Node.js 20+、MySQL 8.0。

```bash
# 1. 建库
mysql -uroot -p -e "CREATE DATABASE IF NOT EXISTS openpis_lite DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci"

# 2. 启动后端（推荐在 openpis-server/application-local.yml 中填入本机数据库密码）
cd openpis-server
mvn -B -s settings.xml package
java -jar openpis-admin/target/openpis-admin-1.0.0.jar

# 3. 启动前端
cd ../openpis-web
npm install
npm run dev
```

本地开发入口：`http://localhost:5173`（后台）与 `http://localhost:5173/player?code=LINE1-P01`（播放端）。

## 运行测试

```bash
# 后端全模块单元测试与打包（JUnit 5 + Mockito，不依赖本机 MySQL）
cd openpis-server
mvn -B -s settings.xml verify

# 前端类型检查、构建与 Playwright 回归测试
cd ../openpis-web
npm run typecheck
npm run build
npx playwright install chromium
npm test
```

## 相关文档

- [USAGE.md](USAGE.md) — 安装配置、UI 流程与全量 API 手册
- [CHANGELOG.md](CHANGELOG.md) — 版本变更记录
- [CONTRIBUTING.md](CONTRIBUTING.md) — 开发规范与 PR 说明
- [SECURITY.md](SECURITY.md) — 安全与密码配置约定
- [LICENSE](LICENSE) — MIT License
