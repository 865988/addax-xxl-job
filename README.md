# Addax Flow · XXL-JOB 执行器与数据同步管理平台

基于 **Spring Boot 4.2.0 (Java 21) + MyBatis-Plus 3.5 + XXL-JOB 3.5.0 + Vue 3 (TypeScript + Element Plus + Tailwind CSS + Monaco Editor)** 构建的前后端分离 Addax 执行器与可视化管理平台，复用 [`datax_web.sql`](https://raw.githubusercontent.com/WeiYe-Jing/datax-web/refs/heads/master/bin/db/datax_web.sql) 核心表设计。

> 📘 **完整图文使用手册（含 18 张真实系统界面截图）**：请查阅 [**docs/USER_MANUAL.md**](docs/USER_MANUAL.md)

## 核心特性

1. **标准 XXL-JOB 执行器**：注册到外部 `xxl-job-admin`，提供 `@XxlJob("addaxJobHandler")` 接收任务参数（`jobId` 或 JSON 参数）执行 Addax；所有定时调度规则、分片与路由由外部 XXL-JOB 负责。
2. **Oracle / PostgreSQL / MySQL 3×3 任意两两互通**：
   - 支持 `oraclereader`/`oraclewriter`、`postgresqlreader`/`postgresqlwriter`、`mysqlreader`/`mysqlwriter` 全部 9 种组合；
   - 按目标库自动适配并校验 `writeMode`（`oraclewriter` 支持 `insert` / `update` / `update(pk)`，`mysqlwriter` 支持 `insert` / `replace` / `update`，`postgresqlwriter` 支持 `insert` / `update` / `update(pk)` / `copy`）；
   - 自动注入 Oracle Reader 标准 NLS 会话参数、支持自定义 `querySql` 与表模式切换。
3. **数据源连通性测试与实时元数据探查**：AES-256-GCM 加密存储密码，支持一键测试 JDBC 连通性（返回延迟耗时与数据库版本），实时浏览 Schema / 表 / 列与主键信息。
4. **单个构建 & 批量构建（默认引擎参数 + 在线修改）**：4 步单个构建向导（强制项目归属 + 按勾选顺序字段映射）+ 批量多表构建工作台（表名大小写/前缀规则转换），自动套用默认 `job.setting` 引擎参数，配合 Monaco Editor 在线自由编辑与校验。
5. **手动试运行 & 40 天全链路日志治理**：
   - 执行器内支持手动单次触发验证任务正确性；
   - 程序全量日志 (`logs/addax-xxl-job-executor.log`)、独立报错日志 (`logs/addax-xxl-job-executor-error.log`)、XXL-JOB 执行器日志、Addax 磁盘任务日志以及数据库 `job_log` 均默认保留 **40 天**（可通过 `LOG_RETENTION_DAYS` 环境变量调整），内置每日定时清理与前端手动清理。
6. **共用 MySQL 实例（同库 / 分库均可）**：提供 `sql/addax_xxl_job_mysql.sql`（可与官方 `xxl-job-admin` 共用同一 MySQL 实例，既可放在同一个库中零表名冲突，也可分库部署）及 `sql/addax_xxl_job_postgresql.sql` 两套脚本。

## 本地快速启动（开箱体验，内置 H2 内存库）

### 1. 启动后端（端口 8080）

```bash
cd backend
mvn spring-boot:run
```

> 默认激活 `dev` Profile（H2 MySQL 兼容模式 + 自动初始化管理员账号 `admin` / `123456`）。
> 生产环境请设置 `SPRING_PROFILES_ACTIVE=prod` 并配置 `DB_URL`、`DB_USERNAME`、`DB_PASSWORD`、`XXL_JOB_ADMIN_ADDRESSES`、`ADDAX_HOME`。

### 2. 启动前端（端口 5173）

```bash
cd frontend
pnpm install
pnpm run dev
```

访问前端页面，使用默认管理员账号登录：`admin` / `123456`。

## 在 XXL-JOB 调度中心配置 Addax 任务

1. 在外部 `xxl-job-admin` → **执行器管理** 中确认 `addax-executor` 自动注册上线；
2. 在 **任务管理** → 新增任务：
   - **运行模式**：`BEAN`
   - **JobHandler**：`addaxJobHandler`
   - **任务参数**：直接填写本平台任务的 `JobID`（如 `1`），或 JSON 格式覆盖参数：
     ```json
     {"jobId": 1, "replaceParam": "-DbizDate=2026-12-01", "jvmParam": "-Xms1G -Xmx2G"}
     ```
   - **Cron / 路由 / 重试 / 告警**：按业务需求在 XXL-JOB 中统一配置。
