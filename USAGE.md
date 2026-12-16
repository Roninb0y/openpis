# 使用手册

> **OpenPIS · 轨道交通乘客信息播控平台（v2.0）**
> 本手册面向部署、运维与二次开发/演示人员，所有命令、界面入口、接口与参数均与当前仓库代码保持一致。

---

## 1. 简介

### 1.1 项目用途

OpenPIS 是一套面向轨道交通站台屏、站厅导向屏与车载多媒体终端的分布式乘客信息发布系统（PIS），完整打通内容生产、调度仲裁、实时下发、应急接管与运维数据回流闭环：

```
上传媒体（自动抽帧/识别时长） → 播表编排 → Konva 三栏布局设计 → 栏目绑定 → 多级仲裁与 24h 排期 → Web 播放终端实时播控 / 一键应急插播 → 五维运维报表闭环
```

主要能力：

| 能力 | 说明 |
|------|------|
| OCC 态势总览 | 汇总终端在线率、WebSocket 在线连接数、已发布/应急计划数、今日播次及资产规模；支持实时应急横幅与一键应急插播入口 |
| 终端监控中心 | 维护终端编码、名称、线路（`lineName`）、车站（`stationName`）与屏组（`groupTag`）；90 秒心跳超时自动巡检置为离线；展示 WS 在线状态与 `PLAYING_ACK` 在播栏目快照；支持单台或全线远程重载 |
| 媒体素材库 | 上传图片 / 视频 / 字幕文本，图片自动生成缩略图，视频由浏览器端 Canvas 零 FFmpeg 自动提取首帧封面与参考时长；支持预览、编辑、类型筛选与删除引用拦截 |
| 播表编排 | 把多个素材按顺序组织成播放列表，支持拖拽排序、逐项覆盖时长及下游栏目引用拦截 |
| 版面布局 | 三栏 Konva.js 可视化工作室：支持轨交预设模板（站台三区标准版面 / 车载导乘条形屏）、20px 网格吸附、60%~140% 画布缩放、30 步撤销/重做及图层栈顺序管理 |
| 栏目管理 | 选定布局，为每个模块绑定对应类型的播表，设置播放类型（垫播 `loop` / 插播 `insert` / 紧急 `emergency`） |
| 播控计划 | 支持日计划 / 周计划、四级投放范围（全线 `ALL` / 线路 `LINE` / 屏组 `GROUP` / 单终端 `DEVICE`）、跨零点时段延续与 24 小时可视化排期时间轴预览；发布/撤销后按 `AFTER_COMMIT` 定向推送 WS |
| 一键应急插播 | 支持快速文本紧急通告（`NOTICE`）或指定已有栏目立即接管（`PROGRAM`），按投放范围毫秒级覆盖站台/车载终端并支持一键停止恢复 |
| Web 播放端 | 独立免鉴权网页播放器（`/player?code=...`），使用隔离的 `playerHttp` 客户端防止管理端过期 Token 干扰；支持多区等比自适应渲染、`PLAYING_ACK` 回执与 `D` 键遥测 HUD |
| 播放报表 | 自动上报播放日志，提供近 N 天逐日趋势、栏目排行、素材 TOP 10、终端 TOP 10 与播放类型分布统计 |
| 账号与权限（RBAC） | 基于 Spring Security + JWT + `@PreAuthorize` 的角色权限控制（管理员 `admin` / 操作员 `operator`），支持自助改密与管理员账号管理 |

### 1.2 适用场景

- 轨道交通站台屏、站厅导向屏、车载条形屏/多媒体屏的播控全链路演示与原型验证
- 分布式信息发布系统架构研究（调度仲裁算法、事务提交后置 `AFTER_COMMIT` 定向 WebSocket 推流、并发会话管理）
- 研究生复试、课程答辩或工程化全栈项目展示与扩展开发

### 1.3 不适用场景与当前边界

- **多租户与复杂审批流**：当前基于 `admin` / `operator` 双角色实现功能级 RBAC，不面向多租户隔离、内容多级人工审核流或动态细粒度权限矩阵
- **超大规模集群与边缘分发**：单机 Spring Boot + 单机内存 WebSocket 会话管理，未接入 Redis Pub/Sub 多节点集群广播与 CDN 分发
- **Flash 原生播放**：Flash 模块仅作为兼容版面的占位区域类型，播放端统一用图片播表兜底渲染

---

## 2. 系统要求

### 2.1 操作系统

- Windows 10 / 11、Linux（Ubuntu 20.04+、CentOS 8+）、macOS 均可
- Docker 方式部署需要本机可运行 Docker Engine（Windows 上为 Docker Desktop）

### 2.2 运行时版本

| 组件 | 最低版本 | 说明 |
|------|---------|------|
| JDK | 17 | 后端按 Java 17 编译（`maven.compiler.release=17`）；在 JDK 17 / 21 等 LTS 上验证可运行 |
| Node.js | 18 | 前端 Vite 5 要求；建议 20+（CI 与 Playwright 环境使用 20+） |
| MySQL | 8.0 | 使用 JSON 列类型与现代排序规则，8.0 以下不可用 |
| Maven | 3.9+ | 仅构建后端时需要（也可使用 IDEA 内置 Maven） |

### 2.3 依赖软件

| 软件 | 用途 | 是否必需 |
|------|------|---------|
| Git | 获取源码、版本管理 | 推荐 |
| MySQL 8.0 | 业务数据存储 | 必需（Docker 方式由 compose 提供） |
| Maven 3.9+ | 后端构建与单元测试 | 本地方式必需 |
| Docker + Docker Compose | 一键容器化部署 | 可选 |
| IDEA / VSCode | 开发调试 | 可选 |

默认端口占用：本地模式后端 `8080`、前端开发服务器 `5173`、MySQL `3306`；Docker 方式下 Web（nginx 反向代理）为 `8081`、MySQL 映射为宿主机 `3307`。启动前请确认端口未被占用。

---

## 3. 安装与升级

### 3.1 全新安装（本地方式）

```bash
# 1. 获取源码
git clone https://github.com/Roninb0y/openpis.git
cd openpis

# 2. 创建数据库（表结构由后端 JPA 自动创建，无需手工建表）
mysql -uroot -p -e "CREATE DATABASE IF NOT EXISTS openpis_lite DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"

# 3. 创建本地敏感配置文件（真实数据库密码放这里，该文件已被 .gitignore 忽略）
#    在 openpis-server/ 目录下新建 application-local.yml：
#      spring:
#        datasource:
#          password: "你的数据库密码"
#    用户名 / 地址如需修改，也可一并在 application-local.yml 中覆盖
#    spring.datasource.username / url

# 4. 构建并启动后端（务必在 openpis-server 目录下执行）
cd openpis-server
mvn -B -s settings.xml package
java -jar openpis-admin/target/openpis-admin-1.0.0.jar
# 预期日志：
#   "Started OpenPisApplication in x seconds"
#   "初始化默认账号完成: username=admin, role=admin"
#   "初始化默认账号完成: username=operator, role=operator"
#   空白数据库还会自动触发 RailTransitDemoSeeder 写入 1号线/2号线 轨交演示数据

# 5. 启动前端（新开一个终端）
cd openpis-web
npm install
npm run dev
# 预期：输出 "VITE v5.x ready" 与 "Local: http://localhost:5173/"
```

> 说明：
> - `-s settings.xml` 使用仓库内置的阿里云 Maven 镜像加速，国内网络建议保留；若无本地 MySQL 只跑单元测试，可执行 `mvn -B -s settings.xml verify`。
> - `npm install` 若因 Windows 本机 npm 缓存目录不可写而报 `EPERM`，可追加参数：
>   `npm install --cache "$USERPROFILE/AppData/Local/npm-cache" --registry=https://registry.npmmirror.com`
> - 后端工作目录决定配置文件与文件存储位置：在 `openpis-server` 目录下启动时，才会自动读取 `./application-local.yml` 并将上传文件保存在 `openpis-server/uploads/`。

### 3.2 全新安装（Docker 方式）

```bash
git clone https://github.com/Roninb0y/openpis.git
cd openpis
cp .env.example .env   # 编辑 .env，设置 MYSQL_ROOT_PASSWORD（必填）
docker compose up -d --build
```

启动完成后（建议首次运行时观察 `docker compose logs -f server` 直至出现 `Started OpenPisApplication`）：

| 入口 | 地址 |
|------|------|
| 管理控制台 | http://localhost:8081 （默认账号 `admin / 123456` 或 `operator / 123456`） |
| 站台演示播放屏 | http://localhost:8081/player?code=LINE1-P01 （按 `D` 键唤出遥测 HUD） |
| MySQL（宿主机） | `localhost:3307`（账号 `root`，密码为项目根目录 `.env` 中的 `MYSQL_ROOT_PASSWORD`） |

### 3.3 升级方法

```bash
# 1. 备份数据库与上传文件
mysqldump -uroot -p openpis_lite > openpis_lite_backup.sql
# 同时备份上传文件目录 openpis-server/uploads/

# 2. 更新源码
git pull origin main

# 3. 重新构建并重启
cd openpis-server && mvn -B -s settings.xml -DskipTests package
java -jar openpis-admin/target/openpis-admin-1.0.0.jar

cd ../openpis-web && npm install && npm run build   # 开发模式则改为 npm run dev
```

升级说明：
- 表结构由 JPA `ddl-auto: update` 自动维护：**新增**字段 / 表会自动创建；
- **删除字段或修改字段类型**不会由 JPA 自动执行，如有不兼容变更需按发布版本中的迁移说明手工执行 SQL。

### 3.4 卸载方法

见 [11. 卸载 / 数据清理](#11-卸载--数据清理)。

---

## 4. 配置

### 4.1 配置文件位置

| 文件 | 作用 |
|------|------|
| `openpis-server/openpis-admin/src/main/resources/application.yml` | 后端基础配置文件（所有模块共用） |
| `openpis-server/application-local.yml` | 本地敏感配置覆盖文件（需手工创建，已被 `.gitignore` 忽略） |
| `openpis-web/.env.development` | 前端开发环境变量（`npm run dev` 生效） |
| `openpis-web/.env.production` | 前端生产构建变量（`npm run build` 生效） |
| `docker-compose.yml` | Docker 部署的服务编排与环境变量 |
| `.env.example`（根目录） | 全部环境变量的名称与说明模板；复制为 `.env` 后填入真实值，`.env` 不会被 git 跟踪 |
| `openpis-web/.env.example` | 前端 Vite 环境变量模板 |
| `openpis-web/nginx.conf` | Docker 中 nginx 的反向代理与 `/ws/` WebSocket 转发规则 |

### 4.2 后端配置项（application.yml）

| 配置项 | 默认值 | 说明 |
|--------|--------|------|
| `server.port` | `8080` | 后端 HTTP 端口 |
| `spring.config.import` | `optional:file:./application-local.yml` | 自动导入后端工作目录下的本地敏感配置 |
| `spring.datasource.url` | `jdbc:mysql://localhost:3306/openpis_lite?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true` | 数据库连接串（库名 `openpis_lite`） |
| `spring.datasource.username` | `${SPRING_DATASOURCE_USERNAME:root}` | 数据库用户名 |
| `spring.datasource.password` | `${SPRING_DATASOURCE_PASSWORD:openpis_change_me}` | 数据库密码，优先从环境变量或 `application-local.yml` 读取，**真实密码不要提交** |
| `spring.jpa.hibernate.ddl-auto` | `update` | 表结构自动维护（新增字段/表） |
| `spring.jpa.open-in-view` | `false` | 关闭 OSIV，避免视图渲染期间隐式持有数据库连接 |
| `spring.servlet.multipart.max-file-size` | `500MB` | 单文件上传上限 |
| `spring.servlet.multipart.max-request-size` | `500MB` | 单请求上传上限 |
| `file.upload.path` | `./uploads/` | 上传文件存储目录（相对后端进程工作目录） |
| `file.access.url` | `http://localhost:8080/uploads` | 前端访问上传文件的 URL 前缀，**换端口 / 域名部署时必须同步修改** |
| `jwt.secret` | `${JWT_SECRET:openpis_secret_key_please_change_to_random_string_32bytes}` | JWT 签名密钥，**至少 32 字节，生产环境必须更换** |
| `jwt.expiration` | `${JWT_EXPIRATION:86400000}` | Token 有效期（毫秒），默认 1 天 |
| `logging.level.com.openpis` | `info` | 项目日志级别 |
| `openpis.demo-seed.enabled` | `${OPENPIS_DEMO_SEED:true}` | 是否在空白数据库首次启动时自动写入 1号线/2号线 轨交演示数据 |

### 4.3 前端环境变量

| 变量 | 开发环境默认 | 生产构建默认 | 说明 |
|------|-------------|-------------|------|
| `VITE_API_BASE_URL` | `http://localhost:8080/api` | `/api` | 后端 API 地址；播放端 WebSocket 地址由它推导（http→ws，去掉 `/api`） |
| `VITE_FILE_BASE_URL` | `http://localhost:8080/uploads` | `/uploads` | 上传文件访问地址前缀 |

### 4.4 Docker 环境变量（docker-compose.yml）

Spring Boot 支持环境变量覆盖同名配置（下划线映射点号）：

| 环境变量 | 对应配置 | compose 中的值 |
|---------|---------|---------------|
| `SPRING_DATASOURCE_URL` | `spring.datasource.url` | `jdbc:mysql://mysql:3306/openpis_lite?...` |
| `SPRING_DATASOURCE_PASSWORD` | `spring.datasource.password` | 取自 `.env` 中的 `MYSQL_ROOT_PASSWORD` |
| `FILE_ACCESS_URL` | `file.access.url` | `http://localhost:8081/uploads`（浏览器统一走 nginx 8081） |
| `OPENPIS_DEMO_SEED` | `openpis.demo-seed.enabled` | `${OPENPIS_DEMO_SEED:-true}` |
| `MYSQL_ROOT_PASSWORD` | MySQL 容器 root 密码 | 必填，在 `.env` 中设置（模板见 `.env.example`） |
| `MYSQL_DATABASE` | MySQL 容器初始化库名 | `openpis_lite` |

> 提示：`docker-compose.yml` 从项目根目录 `.env` 读取口令（不存在时启动会报错提示），请先按 `.env.example` 创建 `.env`。

### 4.5 示例配置

修改后端为本机 3307 端口 MySQL、自定义密钥的示例（`application.yml` 或环境变量对应配置）：

```yaml
server:
  port: 8080

spring:
  datasource:
    url: jdbc:mysql://localhost:3307/openpis_lite?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true
    username: root
    password: "你的MySQL密码"
    driver-class-name: com.mysql.cj.jdbc.Driver

file:
  upload:
    path: ./uploads/
  access:
    url: http://localhost:8080/uploads

jwt:
  secret: please_change_me_to_a_random_string_at_least_32_bytes!
  expiration: 86400000
```

### 4.6 本地敏感配置（application-local.yml）

后端通过 `spring.config.import: optional:file:./application-local.yml` 加载工作目录下的本地覆盖文件（已被 `.gitignore` 忽略，勿提交）：

```yaml
# openpis-server/application-local.yml —— 仅本机存在
spring:
  datasource:
    password: "你的数据库密码"
```

优先级：**环境变量 > application-local.yml > application.yml 默认值**。
Docker 方式不需要该文件（口令由 compose 从 `.env` 注入容器环境变量）。
修改配置后重启后端即可生效。

---

## 5. 快速上手

如果使用全新空白库启动，后端 `RailTransitDemoSeeder` 已自动预置 1号线/2号线 终端、媒体、布局、栏目、计划及近 7 天播放日志，可直接登录浏览。以下为从零创建并下发一套新播控内容的最小闭环步骤：

### 第 1 步：登录管理控制台

浏览器打开 http://localhost:5173 （Docker 模式为 http://localhost:8081），未登录会自动跳转到登录页。

- 输入默认管理员账号 `admin / 123456`（或操作员 `operator / 123456`），点击「登录」。
- **预期结果**：进入 **OCC 态势总览**，左上角显示「OpenPIS · 轨道交通播控平台」，左侧分为 4 组菜单（运营总览：OCC 态势总览、终端监控中心；内容资产：媒体素材库、播表编排、版面布局；调度与分析：栏目管理、播控计划、播放报表；系统管理（仅管理员可见）：账号与权限），顶栏提供「打开演示屏」、浅色/深色主题切换与用户菜单（修改密码 / 退出登录）。

### 第 2 步：上传素材

左侧菜单 →「媒体素材库」→「上传媒体」→ 选择图片 / 视频 / 文本文件 →（选择视频时浏览器自动提取首帧封面并识别参考时长，可按需微调）→「开始上传」。

- **预期结果**：列表出现新记录，图片与视频均有封面缩略图，可直接点击预览。

### 第 3 步：编排播表

「播表编排」→「新建播表」→ 填写名称、选择类型 → 左侧素材池勾选素材 →「添加到播表」→ 拖拽调整顺序、按需覆盖单项时长 →「保存」。

- **预期结果**：回到列表页，新播表显示关联素材数量。

### 第 4 步：设计版面布局

「版面布局」→「新建布局」进入三栏 Konva 工作室 → 填写名称、选择分辨率（如 `1920x1080` 或 `1920x360` 车载条形屏）或直接套用顶部「轨交模板」→ 左栏添加区块或调整图层栈顺序、中栏画布拖拽移动与缩放（可开启 `20px` 网格吸附与 `Ctrl+Z/Y` 撤销重做）、右栏精确设置坐标与类型 →「保存布局」。

- **预期结果**：回到列表页，新布局显示分辨率与模块数。

### 第 5 步：绑定栏目

「栏目管理」→「新建栏目」→ 填写名称 → 选择第 4 步的布局 → 播放类型选「垫播」→ 右侧预览画布同步渲染，下方绑定表中为每个模块选择第 3 步的播表 →「保存」。

- **预期结果**：列表出现新栏目，绑定模块数正确；模块类型与播表类型不匹配时会被拒绝并提示。

### 第 6 步：排期并发布计划

「播控计划」→「新建计划」→ 填写名称、类型选「日计划」、选择投放范围（如 `ALL` 全线，或指定线路/屏组/单终端）、选择生效日期（含今天）→ 添加时间段（支持 24 小时可视化时间轴预览与跨零点时段）→「保存」→ 回列表页点击「**发布**」。

- **预期结果**：状态变为「已发布」，并通过 `AFTER_COMMIT` 定向推送至目标播放端。

### 第 7 步：观看播放与遥测调试

点击顶栏「打开演示屏」（新标签页打开 `/player?code=LINE1-P01`），或按需指定设备码访问 `http://localhost:5173/player?code=LINE1-P01`。

- **预期结果**：全屏画面上各模块按布局坐标等比渲染并独立循环播放；计划发布或「一键应急插播」触发时通过 WebSocket 秒级切换（WS 不可用时 30 秒轮询兜底）。在播放页按 `D` 键（或 URL 加 `?debug=1`）可切换右上角工程遥测 HUD，实时查看设备编码、WS 连接状态、当前计划与缩放倍率。

### 第 8 步：查看报表

「播放报表」→ **预期结果**：查看近 7 天（可切换周期）播放次数柱状图、栏目播放排行、素材播放 TOP 10、终端播放 TOP 10 与播放类型分布统计。

---

## 6. 功能详解

### 6.1 登录认证与账号权限（RBAC）

- **作用**：保护管理控制台与运维接口；Web 播放端免登录（以设备编码 `code` 标识身份）。
- **使用方法**：登录页输入账号密码后获取 JWT，存储在浏览器 `localStorage`（键：`token` / `username` / `role`），管理端请求通过 `Authorization: Bearer <token>` 携带。顶栏用户菜单支持在线修改个人密码（`PUT /api/auth/password`）。
- **默认账号**：后端首次启动由 `DataInitializer` 自动初始化两个账号：
  - `admin / 123456`（管理员 `admin`）
  - `operator / 123456`（操作员 `operator`）
- **角色与接口权限边界**：基于 Spring Security `@EnableMethodSecurity` 与 `@PreAuthorize("hasRole('ADMIN')")` 强制校验：
  - `admin`（管理员）：拥有全部业务与运维管理权限，可访问「账号与权限」（`/api/users/**`）、删除终端设备（`DELETE /api/devices/{id}`）及执行全线终端远程重载（`POST /api/devices/ALL/reload`）。
  - `operator`（操作员）：可执行日常素材、播表、布局、栏目、计划、应急插播、终端新增/编辑与单台终端重载等业务操作；访问管理员专属页面会被前端路由拦截，直接调用受限接口将返回 **HTTP 403**（`权限不足，需要管理员权限`）。
- **注意事项**：
  - 忘记管理员密码：连接数据库执行 `DELETE FROM sys_user WHERE username='admin';` 后重启后端，会自动重建为 `123456`。
  - 401 时管理端会自动清空本地凭证并跳回登录页；播放端独立使用 `playerHttp`，不受管理端过期 Token 影响。

### 6.2 OCC 态势总览、终端监控与一键应急插播

- **OCC 态势总览（`/dashboard/home`）**：
  - 聚合展示终端总数 / 在线终端数 / 离线终端数 / WebSocket 在线数、已发布计划数、当前生效应急计划数、今日播次及媒体/播表/布局/栏目资产统计。
  - 当存在生效中的应急插播计划时，页面顶部显示红色应急横幅，支持查看生效范围与一键终止接管。
- **终端监控中心（`/dashboard/device`）**：
  - 支持新增、编辑终端元数据（设备编码 `code`、设备名称、所属线路 `lineName`、所属车站 `stationName`、屏组标签 `groupTag`）及按状态/线路/屏组/关键字筛选；删除终端仅限 `admin`。
  - **状态判断与巡检**：终端在 WebSocket 连接成功、发送 `PING` 或调用 `/api/device/heartbeat`、`/api/player/current` 时刷新 `lastHeartbeat` 与 `lastIp`；后端 `DeviceStatusScheduler` 每 30 秒巡检一次，超过 **90 秒**无心跳自动置为离线。
  - **在播快照回执**：播放端切换计划后通过 WebSocket 上报 `PLAYING_ACK`，监控中心实时显示终端当前在播计划名称与栏目名称。
  - **远程重载**：支持对单台终端发送 `FORCE_RELOAD` 指令，或由管理员发起全线终端重载（`code=ALL`）。
- **一键应急插播**：
  - 在 OCC 态势总览点击「一键应急插播」，支持两种模式：
    - **快速文本紧急通告（`NOTICE`）**：输入标题、通告正文与持续分钟数（1~1440 分钟），自动生成全屏应急字幕物料、播表、栏目与已发布应急计划。
    - **已有栏目立即插播（`PROGRAM`）**：选择预制栏目立即按紧急计划发布接管。
  - 支持四级精准投放范围（全线 `ALL` / 指定线路 `LINE` / 指定屏组 `GROUP` / 指定终端 `DEVICE`）；发布后通过 `AFTER_COMMIT` 定向推送至命中终端，也可随时点击「停止接管」撤销该应急计划并立即恢复原有垫播/插播计划。

### 6.3 媒体素材库

- **作用**：统一管理可播放的图片、视频与字幕文本资产。
- **使用方法**：「媒体素材库」→「上传媒体」弹窗选文件 → 上传；支持按类型筛选、按标题关键词搜索、分页、预览、编辑信息与删除。
- **参数与限制**：

  | 类型 | 支持扩展名 | 单文件大小上限 | 时长与封面规则 |
  |------|-----------|--------------|----------------|
  | 图片 `image` | `jpg / jpeg / png / gif / bmp / webp` | ≤ 10MB | 自动生成 300×300 等比缩略图（`thumb_` 前缀；WebP 等不被 JDK ImageIO 支持的格式自动降级为原图路径） |
  | 视频 `video` | `mp4 / avi / mov / mkv / flv` | ≤ 200MB | 上传时由浏览器 `<video>` + `<canvas>` 零 FFmpeg 自动识别参考时长（秒）并截取首帧封面（可选上传 `thumbnail`，支持 `jpg/jpeg/png/webp` ≤ 2MB）；也可手工覆盖时长，设为 `0` 表示按浏览器 `ended` 事件自然播完 |
  | 文本 `text` | `txt` | ≤ 1MB | 字幕默认每条滚动 30 秒（可在播表项覆盖） |

- **一致性与删除保护**：
  - 上传写盘与写库异常时自动清理已写入的临时/目标文件，防止产生磁盘孤儿文件。
  - 删除素材前会发布 `ResourceDeleteCheckEvent` 检查下游播表引用，若正被某个播表使用则直接返回 `400` 拦截并提示播表名称；确认未被引用且数据库事务提交成功后再删除磁盘原文件与缩略图。

### 6.4 播表编排

- **作用**：把素材按顺序组织成播放列表，是栏目绑定的最小内容单元。
- **使用方法**：「播表编排」→「新建播表」；左侧素材池按类型过滤并勾选添加到右侧列表 → 拖拽行调整播放顺序 → 每项可设单独播放时长（秒），不填或 0 则沿用素材时长 / 类型默认值。
- **参数**：

  | 参数 | 说明 |
  |------|------|
  | 名称 | 必填 |
  | 类型 | `video` 视频播表（支持混排视频与图片）/ `image` 图片播表 / `text` 字幕播表 |
  | 播表项 | `{materialId, sortOrder, duration}`；更新时整体全量替换 |

- **注意事项**：
  - 删除播表前会通过 `ResourceDeleteCheckEvent` 检查下游栏目引用，被栏目引用时禁止删除。

### 6.5 版面布局（三栏 Konva 工作室）

- **作用**：定义显示屏幕分辨率及多矩形区块（位置、尺寸、媒体类型、层级）。
- **使用方法**：「版面布局」→「新建布局」进入三栏工作室：
  - **顶栏工具条**：修改布局名称、切换预设分辨率、一键套用「轨交模板」、开启/关闭 `20px` 网格吸附、缩放画布（`60%` ~ `140%`）、30 步撤销/重做（`Ctrl+Z` / `Ctrl+Y`）。
  - **左栏（区块与图层栈）**：点击「+ 视频区 / + 图片区 / + 字幕区 / + Flash」快速添加区块；下方图层栈按 `zIndex` 降序展示所有区块。
  - **中栏（Konva 自由画布）**：直接拖拽区块移动、拖四角手柄缩放（最小 `50×50`，自动边界钳位）、右键切换区块媒体类型（视频=绿 / 图片=红 / 字幕=黄 / Flash=蓝）。
  - **右栏（属性检查器）**：精确修改选中区块的名称、`X`、`Y`、`宽`、`高`，并通过置顶 / 上移 / 下移 / 置底控制层叠顺序。
- **预设参数**：
  - 预设分辨率：`1920x1080`（横屏 16:9）、`1080x1920`（竖屏 9:16）、`1920x360`（车载条形屏）、`1366x768`、`1024x768`、`800x600`。
  - 内置轨交模板：「站台三区标准版面 (`1920×1080`)」、「车载导乘条形屏 (`1920×360`)」。
- **注意事项**：保存坐标为**原始分辨率像素**；删除布局前会检查下游栏目引用，被栏目引用时禁止删除。

### 6.6 栏目管理

- **作用**：把「版面布局」与多个「播表」绑定成一次可排期播出的栏目单元。
- **使用方法**：「栏目管理」→「新建栏目」→ 选择布局 → 实时预览区域排版 → 为每个模块下拉选择类型匹配的播表（允许留空）→ 选择播放类型 →「保存」。
- **参数与规则**：

  | 参数 | 说明 |
  |------|------|
  | 播放类型 | `loop` 垫播（日常轮循）/ `insert` 插播（临时活动）/ `emergency` 紧急（最高抢占优先级） |
  | 类型匹配规则 | 视频模块→视频播表、图片模块→图片播表、字幕模块→字幕播表、Flash 模块→图片播表（后端二次校验拒绝不匹配绑定） |

- **注意事项**：删除栏目前会检查下游计划引用，被计划引用时禁止删除；未绑定播表的模块在播放端显示占位背景。

### 6.7 播控计划

- **作用**：将栏目按生效日期、星期、时间段及目标投放范围进行编排与发布。
- **使用方法**：「播控计划」→「新建计划」→ 填名称、选类型（日计划 / 周计划）、选投放范围（全线 / 线路 / 屏组 / 单终端）及目标值、选生效日期范围 → 添加时间段（可在下方查看 24 小时时间轴视图）→「保存」（草稿）→ 回列表页点击「**发布**」。
- **参数与校验规则**：

  | 参数 | 说明 |
  |------|------|
  | `planType` | `daily` 日计划（生效期内每天生效）/ `weekly` 周计划（按 `dayOfWeek` 1~7 生效） |
  | `targetScope` / `targetValue` | 投放范围：`ALL`（全线，无需目标值）/ `LINE`（线路）/ `GROUP`（屏组）/ `DEVICE`（单终端编码） |
  | `startDate` / `endDate` | 生效日期区间，开始日期不能晚于结束日期 |
  | `schedule.items[]` | 含 `programId`、`dayOfWeek`（周计划必填 1~7）、`startTime` / `endTime`（`HH:mm`）、`crossMidnight`（是否跨零点） |

- **跨零点排期规则**：
  - 普通时段（`crossMidnight` 为 false）：要求 `endTime > startTime`（`[start, end)`）。
  - 跨零点时段（`crossMidnight: true`，如 `22:00`–`02:00`）：要求 `endTime < startTime`。调度解析时，当日 `22:00~24:00` 按当日日期/星期命中，次日凌晨 `00:00~02:00` 自动回溯昨日日期与昨日星期延续生效。
- **实时推流机制**：
  - 所有变更通过 `PlanChangeRelay` 的 `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)` 在数据库事务**彻底提交后**才推送 WebSocket 消息，避免终端并发拉取到未提交脏数据。
  - `publish`、`unpublish`、`delete`（已发布状态）按 `targetScope` 定向推送；修改已发布计划（`update`）全量广播以确保原目标与新目标终端均同步刷新。

### 6.8 Web 播放端

- **作用**：面向车站大屏与车载终端的免鉴权全屏播放器，支持多区域等比自适应播放与断网降级。
- **使用方法**：访问 `http://<前端地址>/player?code=<设备编码>`，例如 `/player?code=LINE1-P01`。不传 `code` 时自动生成 `DEV-XXXXXXXX` 并存入浏览器 `localStorage`（键 `openpis_device_code`）。
- **确定性调度仲裁算法（`ScheduleArbitrator`）**：
  1. 过滤 `status = 1`（已发布）且目标投放范围命中当前终端的计划；
  2. 结合日期范围、周几（周计划）及时间段（含跨零点前日延续）匹配当前时刻有效时间段；
  3. 多个候选计划同时命中时，按以下严格顺序仲裁唯一胜出者：
     - **播放类型优先级**：`emergency`（紧急） > `insert`（插播） > `loop`（垫播）
     - **投放范围精准度**：`DEVICE`（单终端） > `GROUP`（屏组） > `LINE`（线路） > `ALL`（全线）
     - **更新时间与主键**：`updatedAt` 较新优先 → `planId` 较大优先
- **通信与容错细节**：
  - WebSocket 连接路径 `/ws/player?code=<设备编码>`（未携带 `code` 会被服务端以 `BAD_DATA` 拒绝）；服务端使用 `sessions.remove(code, session)` 防止同编码断线重连时旧连接误删新会话，并对会话写加同步锁。
  - 上行消息：每 25 秒发送文本 `PING`（收到 `PONG` 并刷新心跳），切换节目时发送 JSON `{"type":"PLAYING_ACK","planName":"...","programId":...,"programName":"..."}`。
  - 下行消息：收到 `PLAN_CHANGED` 时立即重拉 `/api/player/current`；收到 `FORCE_RELOAD` 时递增 `reloadNonce` 强制重建各模块播放器实例。
  - 兜底机制：30 秒轮询 `/api/player/current`，60 秒上报 `/api/device/heartbeat`；播放器接口走独立 `playerHttp` 实例，绝不向播放请求附加管理端过期 Token。
  - **调试 HUD**：按键盘 `D` 键或 URL 携带 `?debug=1` 开关工程遥测面板。

### 6.9 播放报表

- **作用**：统计终端真实播放回流数据，验证播控全链路闭环。
- **使用方法**：播放端每播完一条素材自动通过 `POST /api/player/log` 上报；「播放报表」页展示 5 组维度统计：
  - 近 N 天逐日播放次数柱状图（缺数据日期自动补 0）
  - 按栏目聚合播放排行
  - 按素材聚合播放 TOP 10
  - 按终端聚合播放 TOP 10
  - 按播放类型（垫播 / 插播 / 紧急）分布占比

---

## 7. 命令 / API 参考

### 7.1 常用命令

| 命令 | 说明 |
|------|------|
| `cd openpis-server && mvn -B -s settings.xml verify` | 运行后端全模块 JUnit 5 单元测试与打包（无需启动 MySQL） |
| `cd openpis-server && mvn -B -s settings.xml -DskipTests package` | 仅打包后端，产物 `openpis-admin/target/openpis-admin-1.0.0.jar` |
| `java -jar openpis-admin/target/openpis-admin-1.0.0.jar` | 启动后端（务必在 `openpis-server` 目录执行） |
| `cd openpis-web && npm install` | 安装前端依赖 |
| `cd openpis-web && npm run dev` | 启动前端开发服务器（`5173`，热更新） |
| `cd openpis-web && npm run typecheck` | 执行 `vue-tsc --noEmit` 严格 TypeScript 类型检查 |
| `cd openpis-web && npm run build` | 生产构建，产物 `dist/` |
| `cd openpis-web && npm test` | 运行 Playwright Chromium 端到端回归测试（首次需 `npx playwright install chromium`） |
| `docker compose up -d --build` | Docker 一键构建并启动（需先准备 `.env`） |
| `docker compose down` | 停止并移除容器（数据卷保留） |
| `docker compose down -v` | 停止并**删除数据卷**（数据库数据清空） |
| `bash scripts/api-test.sh` | 后端 API 冒烟测试脚本。**警告：脚本开头会先清空库内业务数据** |

### 7.2 接口通用约定

- Base URL：`http://localhost:8080/api`（Docker 部署为 `http://localhost:8081/api`）
- 除注明「免鉴权」外，所有接口均需请求头 `Authorization: Bearer <token>`
- 统一返回体：

```json
{ "code": 200, "message": "success", "data": { } }
```

- **业务异常**由全局异常处理器返回对应业务 `code`（`400` / `404` / `500` 等）；**未登录 / Token 失效**返回 HTTP `401`；**无管理员权限**返回 HTTP `403`。

### 7.3 接口列表

#### 认证与个人设置

| 接口 | 鉴权 | 说明 |
|------|------|------|
| `POST /api/auth/login` | 免鉴权 | 登录，Body `{"username","password"}`，返回 `{"token","username","role"}` |
| `GET /api/hello` | 免鉴权 | 健康检查，返回平台名称与服务端时间 |
| `GET /api/auth/me` | 需登录 | 获取当前登录用户信息（`id, username, role, createdAt, updatedAt`） |
| `PUT /api/auth/password` | 需登录 | 修改当前账号密码：`{"oldPassword","newPassword"}` |

#### 账号与权限（均需 `ADMIN` 权限）

| 接口 | 说明 |
|------|------|
| `GET /api/users` | 用户列表 |
| `POST /api/users` | 新增账号：`{"username","password","role":"admin|operator"}` |
| `PUT /api/users/{id}/role` | 修改账号角色：`{"role":"admin|operator"}`（禁止降级自身） |
| `DELETE /api/users/{id}` | 删除账号（禁止删除当前登录账号自身） |

#### 终端监控与远程控制

| 接口 | 权限 | 说明 |
|------|------|------|
| `GET /api/devices?page=1&size=10&status=&lineName=&groupTag=&keyword=` | 登录 | 分页查询终端列表（含在线状态、`wsConnected`、在播栏目快照） |
| `GET /api/devices/summary` | 登录 | 获取 OCC 态势总览统计指标（`DashboardSummary`） |
| `GET /api/devices/groups` | 登录 | 获取可选线路列表（`lines`）与屏组列表（`groups`） |
| `POST /api/devices` | 登录 | 新增终端：`{"code","name","lineName","stationName","groupTag"}` |
| `PUT /api/devices/{id}` | 登录 | 编辑终端元数据：`{"name","lineName","stationName","groupTag"}` |
| `DELETE /api/devices/{id}` | **仅 ADMIN** | 删除终端 |
| `POST /api/devices/{code}/reload` | 传 `ALL` 时**仅 ADMIN** | 下发 `FORCE_RELOAD` 强制刷新单台终端或全线终端 |

#### 一键应急插播

| 接口 | 说明 |
|------|------|
| `GET /api/emergency/active` | 查询当前处于生效日期窗口的已发布紧急计划 |
| `POST /api/emergency/broadcast` | 一键应急播发：`{"mode":"NOTICE|PROGRAM","title","noticeText","programId","durationMinutes":30,"targetScope":"ALL|LINE|GROUP|DEVICE","targetValue"}` |
| `POST /api/emergency/{planId}/stop` | 立即终止并撤销指定应急计划，触发 WS 定向通知终端恢复原计划 |

#### 媒体

| 接口 | 说明 |
|------|------|
| `POST /api/materials/upload` | 上传（multipart：`file` 必选，`description` 可选，`duration` 视频秒数可选，`thumbnail` 视频封面可选） |
| `GET /api/materials?page=1&size=10&type=&keyword=` | 分页列表（`type`: image/video/text） |
| `GET /api/materials/{id}` | 详情 |
| `PUT /api/materials/{id}` | 编辑：`{"title","description","duration"}`（均可选） |
| `DELETE /api/materials/{id}` | 删除（被播表引用时返回 400 拦截；提交后删除磁盘文件与缩略图） |

#### 播表

| 接口 | 说明 |
|------|------|
| `GET /api/playlists?page&size&type&keyword` | 分页列表（含 `itemCount`） |
| `POST /api/playlists` | 创建：`{"name","type":"video|image|text","items":[{"materialId":1,"sortOrder":0,"duration":30}]}`（`duration` 可选） |
| `GET /api/playlists/{id}` | 详情（含每项的媒体标题 / 路径 / 缩略图 / 原时长） |
| `PUT /api/playlists/{id}` | 更新（items 全量替换） |
| `DELETE /api/playlists/{id}` | 删除（被栏目引用时返回 400 拦截；否则级联删除 items） |

#### 布局

| 接口 | 说明 |
|------|------|
| `GET /api/layouts?page&size&keyword` | 分页列表（含 `moduleCount`） |
| `POST /api/layouts` | 创建：`{"name","resolution":"1920x1080","width":1920,"height":1080,"modules":[{"id":"m1","name":"主视频区","type":"video","x":0,"y":0,"w":1280,"h":720,"zIndex":1}]}` |
| `GET /api/layouts/{id}` | 详情（modules 为数组） |
| `PUT /api/layouts/{id}` | 更新（结构同创建） |
| `DELETE /api/layouts/{id}` | 删除（被栏目引用时返回 400 拦截） |

#### 栏目

| 接口 | 说明 |
|------|------|
| `GET /api/programs?page&size&keyword` | 分页列表（含 `layoutName`、`moduleCount`） |
| `POST /api/programs` | 创建：`{"name","layoutId":1,"playType":"loop|insert|emergency","modulePlaylists":[{"moduleId":"m1","playlistId":3}]}` |
| `GET /api/programs/{id}` | 详情（modules 含模块名 / 类型 / 绑定播表信息） |
| `PUT /api/programs/{id}` | 更新 |
| `DELETE /api/programs/{id}` | 删除（被计划引用时返回 400 拦截） |

#### 计划

| 接口 | 说明 |
|------|------|
| `GET /api/plans?page&size&status&keyword` | 分页列表（`status`: 0 草稿 / 1 已发布，含 `targetScope` / `targetValue`） |
| `POST /api/plans` | 创建（草稿）：`{"name","planType":"daily|weekly","targetScope":"ALL|LINE|GROUP|DEVICE","targetValue":"1号线","startDate":"2026-09-13","endDate":"2026-09-13","schedule":{"items":[{"programId":1,"startTime":"08:00","endTime":"12:00","crossMidnight":false}]}}`；周计划每项需加 `"dayOfWeek":1`（1~7=周一~周日）；跨零点时段设为 `"crossMidnight":true` 且 `endTime < startTime` |
| `GET /api/plans/{id}` | 详情（items 含 programName / playType / crossMidnight） |
| `PUT /api/plans/{id}` | 更新（若为已发布状态，提交后触发全量 WS 刷新） |
| `DELETE /api/plans/{id}` | 删除（若为已发布状态，提交后触发定向 WS 刷新） |
| `POST /api/plans/{id}/publish` | 发布（提交后按 `targetScope` 触发定向 WebSocket 推送） |
| `POST /api/plans/{id}/unpublish` | 撤销（提交后按 `targetScope` 触发定向 WebSocket 推送） |

#### 播放端（均免鉴权）

| 接口 | 说明 |
|------|------|
| `GET /api/player/current?code=LINE1-P01&at=2026-09-13T10:00:00` | 当前应播计划。`code` 可选（顺带刷新心跳并参与 `DEVICE`/`GROUP`/`LINE` 范围仲裁）；`at` 可选，ISO 本地时间，用于调度时间点模拟测试。无命中计划时 `data` 为 `null` |
| `POST /api/player/log` | 批量上报播放日志：`[{"deviceCode":"LINE1-P01","programId":1,"materialId":2,"startedAt":"2026-09-13 10:00:00","endedAt":"2026-09-13 10:00:30"}]` |
| `POST /api/device/heartbeat` | 设备心跳：`{"code":"LINE1-P01","name":"1号线-西湖文化广场上行1号屏","lineName":"1号线","stationName":"西湖文化广场站","groupTag":"站台层"}`，返回设备 id |
| `WS /ws/player?code=LINE1-P01` | WebSocket：必须带 `code` 参数；终端发 `PING` 收 `PONG`，切换计划发 `PLAYING_ACK` JSON；服务端按 `AFTER_COMMIT` 定向推送 `{"type":"PLAN_CHANGED",...}` 或 `{"type":"FORCE_RELOAD",...}` |

`GET /api/player/current` 成功返回 data 结构示例：

```json
{
  "planId": 1, "planName": "1号线全天运营垫播计划",
  "targetScope": "LINE", "targetValue": "1号线",
  "programId": 1, "programName": "1号线站台标准栏目", "playType": "loop",
  "layoutWidth": 1920, "layoutHeight": 1080,
  "version": "1-1-1920x1080", "serverTime": "2026-09-13T10:00:00",
  "modules": [
    {
      "moduleId": "m1", "name": "主视频区", "type": "video",
      "x": 0, "y": 0, "w": 1280, "h": 720, "zIndex": 1,
      "playlist": {
        "id": 1, "name": "主视频播表", "type": "video",
        "items": [
          { "materialId": 4, "title": "a.mp4", "materialType": "video",
            "url": "http://localhost:8080/uploads/materials/video/x.mp4", "duration": 30 }
        ]
      }
    }
  ]
}
```

- 素材建议时长取值优先级：播表项 `duration` > 媒体 `duration` > 类型默认（图片 10 秒 / 字幕 30 秒 / 视频 0=自然播完）。

#### 报表（需登录）

| 接口 | 说明 |
|------|------|
| `GET /api/report/daily?days=7` | 近 N 天逐日播放次数（N 限 1~90，缺数据补 0） |
| `GET /api/report/program` | 按栏目聚合播放次数 |
| `GET /api/report/material?limit=10` | 按素材聚合 TOP N（limit 限 1~100） |
| `GET /api/report/device?limit=10` | 按终端聚合 TOP N（limit 限 1~100） |
| `GET /api/report/play-type` | 按播放类型（`loop`/`insert`/`emergency`）分布统计 |

### 7.4 错误码汇总

| code | 含义 | 典型场景 |
|------|------|---------|
| 200 | 成功 | — |
| 400 | 参数/状态约束错误 | 表单校验失败、JSON 解析失败、上传文件过大、**资源被下游引用禁止删除** |
| 401 | 认证失败 | `用户名或密码错误`、Token 缺失或过期（HTTP 状态码亦为 401） |
| 403 | 权限不足 | `operator` 角色尝试访问 `/api/users/**`、删除终端或执行全线重载（HTTP 状态码亦为 403） |
| 404 | 资源不存在 | `GET /api/materials/{id}` 未命中 |
| 500 | 业务 / 系统错误 | 各类业务校验失败（如时段校验失败、类型不匹配）或未预期异常 |

---

## 8. 典型示例

### 示例一：5 分钟跑通最小闭环（纯界面操作）

按第 5 章的 8 步操作即可。关键预期节点：

1. 「媒体素材库」上传 2 张图片 + 1 个 txt → 列表新增 3 条资产；
2. 「播表编排」建图片播表含 2 张图 → 保存成功；
3. 「版面布局」套用「站台三区标准版面」或新建 1920×1080 布局 → 保存；
4. 「栏目管理」建垫播栏目并绑定播表；
5. 「播控计划」建全线（`ALL`）日计划 00:00–23:45 → 发布；
6. 点击顶栏「打开演示屏」（`/player?code=LINE1-P01`）→ 按布局自动播放，按 `D` 键可见遥测 HUD；
7. 「播放报表」页出现对应终端、栏目与素材统计。

### 示例二：纯 curl 创建演示数据并验证调度（API 操作）

```bash
BASE=http://localhost:8080/api

# 1. 登录拿 token
TOKEN=$(curl -s -X POST $BASE/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"123456"}' \
  | sed -n 's/.*"token":"\([^"]*\)".*/\1/p')
AUTH="Authorization: Bearer $TOKEN"

# 2. 上传一张图片（1x1 红色 PNG）
printf 'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==' \
  | base64 -d > /tmp/red.png
MID=$(curl -s -X POST $BASE/materials/upload -H "$AUTH" -F "file=@/tmp/red.png" \
  | grep -o '"id":[0-9]*' | head -1 | cut -d: -f2)
echo "素材ID=$MID"

# 3. 建播表 → 布局 → 栏目（中文 JSON 写入 UTF-8 文件再 --data-binary 发送，见 FAQ Q10）
printf '{"name":"\xe5\x9b\xbe\xe7\x89\x87\xe6\x92\xad\xe8\xa1\xa8","type":"image","items":[{"materialId":%s,"sortOrder":0}]}' "$MID" > /tmp/p.json
PID=$(curl -s -X POST $BASE/playlists -H "$AUTH" -H 'Content-Type: application/json' --data-binary @/tmp/p.json \
  | grep -o '"id":[0-9]*' | head -1 | cut -d: -f2)

printf '{"name":"\xe5\x8d\x95\xe5\x8c\xba\xe5\xb8\x83\xe5\xb1\x80","resolution":"1920x1080","width":1920,"height":1080,"modules":[{"id":"m1","name":"main","type":"image","x":0,"y":0,"w":1920,"h":1080,"zIndex":1}]}' > /tmp/l.json
LID=$(curl -s -X POST $BASE/layouts -H "$AUTH" -H 'Content-Type: application/json' --data-binary @/tmp/l.json \
  | grep -o '"id":[0-9]*' | head -1 | cut -d: -f2)

printf '{"name":"\xe6\xbc\x94\xe7\xa4\xba\xe6\xa0\x8f\xe7\x9b\xae","layoutId":%s,"playType":"loop","modulePlaylists":[{"moduleId":"m1","playlistId":%s}]}' "$LID" "$PID" > /tmp/g.json
GID=$(curl -s -X POST $BASE/programs -H "$AUTH" -H 'Content-Type: application/json' --data-binary @/tmp/g.json \
  | grep -o '"id":[0-9]*' | head -1 | cut -d: -f2)

# 4. 建全线日计划并发布（今天 00:00–23:59）
TODAY=$(date +%F)
printf '{"name":"\xe5\x85\xa8\xe5\xa4\xa9\xe8\xae\xa1\xe5\x88\x92","planType":"daily","targetScope":"ALL","startDate":"%s","endDate":"%s","schedule":{"items":[{"programId":%s,"startTime":"00:00","endTime":"23:59","crossMidnight":false}]}}' "$TODAY" "$TODAY" "$GID" > /tmp/pl.json
PLID=$(curl -s -X POST $BASE/plans -H "$AUTH" -H 'Content-Type: application/json' --data-binary @/tmp/pl.json \
  | grep -o '"id":[0-9]*' | head -1 | cut -d: -f2)
curl -s -X POST $BASE/plans/$PLID/publish -H "$AUTH"

# 5. 验证当前应播计划（可用 at 参数模拟任意时刻）
curl -s "$BASE/player/current?code=LINE1-P01&at=${TODAY}T12:00:00"
# 预期：data.programId = 栏目ID，modules[0].playlist.items[0].url 指向上传的图片
```

### 示例三：一键应急插播与优先级抢占验证

```bash
# 1. 触发全线快速文本紧急通告（持续 15 分钟）
EID=$(curl -s -X POST $BASE/emergency/broadcast \
  -H "$AUTH" -H 'Content-Type: application/json' \
  -d '{"mode":"NOTICE","title":"突发大客流限流通知","noticeText":"受早高峰大客流影响，请乘客有序候车。","durationMinutes":15,"targetScope":"ALL"}' \
  | grep -o '"planId":[0-9]*' | head -1 | cut -d: -f2)

# 2. 验证：当前应播已切换为紧急通告（playType=emergency）
curl -s "$BASE/player/current?code=LINE1-P01" | grep -o '"playType":"[a-z]*"'
# 预期输出："playType":"emergency"

# 3. 一键停止接管 → 自动回落到原有计划
curl -s -X POST $BASE/emergency/$EID/stop -H "$AUTH" > /dev/null
curl -s "$BASE/player/current?code=LINE1-P01" | grep -o '"playType":"[a-z]*"'
# 已打开的播放端页面会在 WebSocket 推送后秒级完成切换（轮询兜底 ≤30 秒）
```

### 示例四：Docker Compose 部署并接入终端

```bash
git clone https://github.com/Roninb0y/openpis.git
cd openpis
cp .env.example .env                 # 编辑设置 MYSQL_ROOT_PASSWORD
docker compose up -d --build
docker compose logs -f server        # 等待 "Started OpenPisApplication"
# 管理控制台 http://localhost:8081 → admin/123456
# 播放端     http://localhost:8081/player?code=LINE1-P01
# MySQL 宿主机入口 localhost:3307
```

---

## 9. 常见问题 FAQ

**Q1：默认账号有哪些？**
`admin / 123456`（管理员）与 `operator / 123456`（操作员），后端首次启动时由 `DataInitializer` 自动创建（日志会打印 `初始化默认账号完成`）。

**Q2：忘记密码怎么办？**
连接数据库执行 `DELETE FROM sys_user WHERE username='admin';` 后重启后端，会自动重建为 `123456`。已登录用户可在控制台右上角直接点击「修改密码」。

**Q3：支持哪些文件格式？最大多大？**
图片 `jpg/jpeg/png/gif/bmp/webp` ≤ 10MB；视频 `mp4/avi/mov/mkv/flv` ≤ 200MB；文本 `txt` ≤ 1MB；视频封面图（可选 `thumbnail`）`jpg/jpeg/png/webp` ≤ 2MB。

**Q4：视频时长和封面如何获取？**
上传视频时前端浏览器会自动通过 `<video>` 与 `<canvas>` 解析视频参考时长并截取首帧生成封面图随请求一并上传，**无需服务端安装 FFmpeg**。若浏览器无法解码某些特殊封装格式（如部分 AVI/FLV），仍可在上传表单或媒体「编辑」弹窗中手动填入时长。设为 `0` 时播放器按浏览器 `ended` 事件自然衔接。

**Q5：播放端需要登录吗？**
不需要。设备编码（URL 里的 `code`）即终端身份，后端据此记录心跳、WS 会话、在播快照及播放日志，且播放端使用独立 axios 实例隔离管理端认证信息。

**Q6：一个屏幕同一时段命中多个计划怎么办？**
同一时刻只会播**一个**栏目；`ScheduleArbitrator` 会按严格确定性顺序仲裁：播放类型优先级（`emergency > insert > loop`）→ 投放范围精准度（`DEVICE > GROUP > LINE > ALL`）→ 计划更新时间较新 → 计划 ID 较大。一个栏目内的**不同模块**则可绑定不同播表并行播放。

**Q7：计划保存后为什么没生效？**
计划必须「发布」（`status=1`）才参与调度；且要确认生效日期覆盖今天、投放范围命中目标终端编码/屏组/线路、时间段覆盖当前时刻。

**Q8：数据都存在哪里？**
业务数据在 MySQL 库 `openpis_lite`（9 张表：`sys_user`、`material`、`playlist`、`playlist_item`、`layout`、`program`、`plan`、`device`、`play_log`，由 JPA 自动创建）；上传文件及自动生成的缩略图保存在 `openpis-server/uploads/`。

**Q9：支持跨零点排期吗（如 22:00–02:00）？**
支持。在编排时间段时勾选 `crossMidnight`（接口传 `"crossMidnight": true`）并填写 `endTime < startTime`（如 `22:00` 到 `02:00`）。调度器在当日 `22:00~24:00` 校验当日计划窗口与星期，在次日 `00:00~02:00` 自动回溯昨日计划窗口与星期延续生效。

**Q10：用 curl 传中文 JSON 报 `Invalid UTF-8 start byte`？**
Windows 的 Git Bash 调用 curl 时，命令行参数中的中文可能按 GBK 编码传出。解决：把 JSON 写入 UTF-8 文件后用 `--data-binary @文件` 发送（参见示例二）。

**Q11：`operator` 角色和 `admin` 有什么区别？**
系统已接入 Spring Security `@EnableMethodSecurity` 方法级权限控制：`operator` 可执行日常媒体、播表、布局、栏目、计划及应急插播操作，但**无法访问「账号与权限」页与 `/api/users/**`、无法删除终端设备（`DELETE /api/devices/{id}`），也无法触发全线终端强制重载（`POST /api/devices/ALL/reload`）**，强行调用返回 HTTP `403`。

**Q12：为什么有时删除素材/播表/布局/栏目会失败并提示 400？**
v2.0 引入了 `ResourceDeleteCheckEvent` 删除前引用检查机制：只要资产仍被下游播表、栏目或计划引用，系统就会主动拦截删除并指出具体引用方名称，避免产生播放坏链。请先从下游移除引用后再删除。

---

## 10. 故障排除

| 现象 | 可能原因 | 解决方法 |
|------|---------|---------|
| 后端启动报 `Access denied for user 'root'` | 数据库密码未配置或不正确 | 在 `openpis-server/application-local.yml` 配置正确 `spring.datasource.password`（或设置环境变量 `SPRING_DATASOURCE_PASSWORD`），确认在 `openpis-server` 目录启动 |
| 后端启动报 `Communications link failure` / HikariPool 启动失败 | MySQL 未启动、端口不对、库名不存在 | 确认 MySQL 8.0 服务运行、URL 与实际一致，且已创建 `openpis_lite` 库 |
| 后端启动报 `Port 8080 was already in use` | 8080 被占用 | Windows：`netstat -ano \| findstr :8080` 找 PID 后结束对应进程，或修改 `server.port` |
| 编译报 `找不到符号: 方法 setXxx()` | JDK 注解处理器未生效 | 项目父 pom 已配置 `annotationProcessorPaths`；若新增子模块请继承父 pom 的 compiler 插件配置 |
| `npm install` 报 `EPERM` 或 `'vite' 不是内部或外部命令` | 本机 npm 全局缓存目录无写权限 | 使用 `npm install --cache "$USERPROFILE/AppData/Local/npm-cache" --registry=https://registry.npmmirror.com` |
| 所有管理接口都 401 | 请求头未携带有效 Token | 加 `Authorization: Bearer <token>`；重新登录刷新凭证 |
| 部分运维接口返回 403 | 当前登录账号为 `operator` | 使用 `admin` 账号执行账号管理、终端删除或全线重载操作 |
| 删除媒体 / 播表 / 布局 / 栏目报 400 | 资产正被下游引用 | 根据提示名称先从对应播表 / 栏目 / 计划中解除引用，再重新删除 |
| 上传成功但图片/封面不显示或播放端 404 | `file.access.url` 与实际访问入口不一致 | 将 `file.access.url` 改为浏览器实际可访问的地址（Docker 下为 `http://<主机>:8081/uploads`）后重启后端 |
| 播放端视频黑屏或不动 | 视频编码不被浏览器支持（如 HEVC） | 转码为 H.264 编码 MP4；时长为 0 时依赖浏览器 `ended` 事件，也可在媒体编辑补填参考时长 |
| 播放端一直显示"当前无播放计划" | 无已发布且日期/范围/时间段命中该设备码的计划 | 在「终端监控中心」确认终端的线路/屏组标签，并用 `GET /api/player/current?code=...&at=...` 验证仲裁结果 |
| 发布计划后播放端未立即切换 | WebSocket 代理未转发 Upgrade 头，或连接 URL 未传 `code` | 检查反向代理 `/ws/` 配置（参考 `openpis-web/nginx.conf`）；确保播放端带 `?code=...`；同时存在 30 秒轮询兜底 |
| Docker：`mysql` 容器反复重启或 `server` 连库失败 | `.env` 未创建、`MYSQL_ROOT_PASSWORD` 未填或 `3307` 端口冲突 | 确认根目录 `.env` 已配置且端口 `3307` 空闲，`docker compose logs mysql` 排查 |

**日志位置**：
- 后端：启动方式决定。前台运行直接看控制台；日志级别由 `logging.level.com.openpis` 控制。
- 前端开发服务器：控制台；浏览器端问题用 DevTools（F12）查看 Network / Console，播放端还可按 `D` 键查看遥测 HUD。

---

## 11. 卸载 / 数据清理

### 11.1 停止服务

```bash
# 本地方式：
#   后端：在启动 java -jar 的终端按 Ctrl+C（或结束对应 Java 进程）
#   前端：在启动 npm run dev 的终端按 Ctrl+C

# Docker 方式：
docker compose down          # 停止并移除容器，数据卷保留
docker compose down -v       # 同时删除 mysql 数据卷（数据库数据清空，不可恢复）
```

### 11.2 清理数据

| 数据 | 位置 | 清理方法 |
|------|------|---------|
| 业务数据 | MySQL 库 `openpis_lite`（9 张表） | `DROP DATABASE openpis_lite;` 或清空部分表如 `TRUNCATE TABLE play_log;` |
| 上传文件与封面 | `openpis-server/uploads/` | 直接删除该目录 |
| 播放端设备标识 | 各终端浏览器 `localStorage` 键 `openpis_device_code` | 清除浏览器站点数据 |
| 登录凭证与主题偏好 | 各浏览器 `localStorage` 键 `token` / `username` / `role` / `openpis_theme` | 后台点「退出登录」或清除站点数据 |
| 构建与测试产物 | `openpis-server/*/target/`、`openpis-web/dist/`、`openpis-web/node_modules/`、`openpis-web/playwright-report/` | 删除对应目录 |

### 11.3 完全卸载

```bash
# 1. 停止服务（见 11.1）
# 2. 删库
mysql -uroot -p -e "DROP DATABASE IF EXISTS openpis_lite;"
# 3. 删除源码与本地文件
rm -rf openpis/
```

---

## 12. 获取帮助

- **项目文档与在线快速开始**：
  - 在线快速开始与展示页：https://roninb0y.github.io/openpis/
  - 仓库根目录文档：[README.md](README.md)（架构与演进对比）、[CHANGELOG.md](CHANGELOG.md)、[CONTRIBUTING.md](CONTRIBUTING.md)、[SECURITY.md](SECURITY.md)
- **日志与自检**：先看后端控制台日志；用 `GET /api/hello` 确认后端存活；用 `GET /api/player/current?code=LINE1-P01` 直接查看调度仲裁结果。
- **自动化测试验证**：
  - 后端单测（22 项 JUnit 5，无需数据库）：`cd openpis-server && mvn -B -s settings.xml verify`
  - 前端类型检查与浏览器回归（`vue-tsc` + 12 项 Playwright）：`cd openpis-web && npm run typecheck && npm test`
  - 联调冒烟脚本（会先清空库内业务数据）：`bash scripts/api-test.sh`
- **问题反馈**：前往 [GitHub Issues](https://github.com/Roninb0y/openpis/issues) 提交问题并附带日志/复现步骤。
- **常见修改入口**：
  - 改端口 / 数据库：`openpis-server/openpis-admin/src/main/resources/application.yml`（本地覆盖用 `openpis-server/application-local.yml`）
  - 支持更多文件类型：`openpis-material/.../service/MaterialService.java` 的 `determineType()`
  - 调整调度与优先级仲裁规则：`openpis-player/.../service/ScheduleArbitrator.java` 的 `priorityOf()` 与 `arbitrate()`
  - 播放节奏默认值：`openpis-player/.../service/PlayerService.java` 的 `effectiveDuration()` 与 `openpis-web/src/views/player/components/ModulePlayer.vue`
  - 终端心跳离线超时：`openpis-player/.../service/DeviceStatusScheduler.java` 的 `HEARTBEAT_TIMEOUT_SECONDS`
