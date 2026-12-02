# Addax Flow · XXL-JOB 执行器与数据同步平台使用手册

> 本文档为 **Addax Flow**（Spring Boot 4.2.0 + Vue 3）全功能图文操作手册，涵盖从首次登录、数据源连通性测试、单个/批量构建 Addax `job_json`、手动试运行验证、接入外部 `xxl-job-admin` 调度中心，到 40 天全链路日志管理与用户权限治理的完整流程。

---

## 目录

1. [系统定位与完整操作流程](#1-系统定位与完整操作流程)
2. [登录系统与总览仪表盘](#2-登录系统与总览仪表盘)
3. [项目管理](#3-项目管理)
4. [数据源管理与 JDBC 连通性测试](#4-数据源管理与-jdbc-连通性测试)
5. [任务模板管理](#5-任务模板管理)
6. [单个构建 Addax job_json（4 步向导）](#6-单个构建-addax-job_json4-步向导)
7. [批量构建 Addax job_json（多表工作台）](#7-批量构建-addax-job_json多表工作台)
8. [Job JSON 管理、手动试运行与接入 XXL-JOB](#8-job-json-管理手动试运行与接入-xxl-job)
9. [执行日志管理与 40 天日志留存策略](#9-执行日志管理与-40-天日志留存策略)
10. [用户管理与权限控制](#10-用户管理与权限控制)
11. [生产部署与常见配置说明](#11-生产部署与常见配置说明)

---

## 1. 系统定位与完整操作流程

本系统是一个**标准 XXL-JOB 执行器 + Addax 数据同步配置中心**：

- **职责清晰**：本平台负责数据源管理与 **JDBC 连通性测试**、Oracle / PostgreSQL / MySQL 任意两两互通的 Addax `job_json` 构建、**手动试运行验证任务正确性**以及 **40 天全链路日志管理**。
- **调度归属**：所有定时 Cron 规则、路由策略、失败重试与告警均由外部 **`xxl-job-admin` 调度中心** 统一管理。

```mermaid
flowchart LR
    A["1. 新建项目与模板"] --> B["2. 配置数据源<br/>(Oracle / PG / MySQL)<br/>并测试 JDBC 连通性"]
    B --> C["3. 构建 job_json<br/>(单个向导 / 批量工作台 / 直接录入)"]
    C --> D["4. 手动试运行<br/>验证任务正确性"]
    D --> E["5. 复制 XXL-JOB 参数<br/>在 xxl-job-admin 配定时规则"]
    E --> F["6. 执行日志中心<br/>(程序报错 + 任务日志默认保留 40 天)"]
```

---

## 2. 登录系统与总览仪表盘

### 2.1 用户登录
访问前端地址后进入登录页：
- 默认管理员账号：`admin`
- 默认密码：`123456`（首次登录建议点击右上角头像 → **修改密码**）

![登录页面](images/01_login.png)

### 2.2 总览仪表盘
登录后默认进入**总览仪表盘**，可一眼掌握全局运行态势：
- **顶部 KPI 卡片**：项目管理数、数据源总数、Addax 任务数（含成功/失败统计）、任务模板数，点击卡片可快速跳转对应模块。
- **快速构建入口 & 数据源分布**：一键进入「单个构建向导」或「批量构建工作台」，并统计 Oracle / PostgreSQL / MySQL 数据源数量。
- **执行器与日志策略面板**：展示 XXL-JOB AppName（`addax-executor`）、Bean Handler（`addaxJobHandler`）、监听端口以及当前 **40 天日志留存策略**。
- **最近任务执行记录**：快速查看最近手动试运行或 XXL-JOB 调度的执行结果。

![总览仪表盘](images/02_dashboard.png)

---

## 3. 项目管理

在左侧导航点击 **项目管理**，用于按业务域对数据同步任务、模板与成员权限进行分组治理：
- 支持按状态（启用中 / 已停用）和项目名称/描述关键词检索；
- 列表中实时统计每个项目下关联的 **任务数量**（点击直接筛选进入该项目的 Job JSON 列表）、**模板数量** 以及 **授权成员数**；
- 支持一键 **启用 / 停用** 项目（停用后无法向该项目新建任务）、点击 **新建任务** 直接携带该项目进入单个构建向导，删除前自动校验是否仍有关联任务。

![项目管理列表](images/03_projects.png)

![新建/编辑项目弹窗](images/03b_project_dialog.png)

---

## 4. 数据源管理与 JDBC 连通性测试

在构建任何 Addax `job_json` 之前，需先在 **数据源管理** 中登记源端与目标端数据库（支持 **Oracle**、**PostgreSQL**、**MySQL**）。

### 4.1 数据源列表与元数据探查
- 密码入库采用 **AES-256-GCM 加密**，列表中不暴露明文密码；
- 点击操作列的 **测试连接** 可随时校验已有数据源的连通性；
- 点击 **元数据** 可打开右侧抽屉，实时通过 JDBC 浏览该库的 Schema、表名、字段名、类型、长度与主键（`PK`）标识。

![数据源管理列表](images/04_datasources.png)

### 4.2 新增/编辑数据源与实时连通性测试
点击 **新增数据源** 后：
1. 选择数据库类型（Oracle / PostgreSQL / MySQL），系统会自动填充对应的标准 JDBC 驱动类与 URL 模板；
2. 填写 JDBC URL、用户名、密码后，点击左下角 **测试连通性**，后端会发起真实 JDBC 连接测试并返回 **连接耗时（ms）**、**数据库产品名与版本号**；
3. 验证通过后点击 **保存**。

![数据源连通性测试](images/05_datasource_test.png)

---

## 5. 任务模板管理

在 **任务模板** 页面可以预先沉淀团队标准的 Addax 引擎参数（如通道数 `channel`、脏数据容错阈值 `errorLimit`、默认 JVM 内存参数 `-Xms1G -Xmx2G`、超时时间与参考 Cron）：
- 批量构建等场景可直接复用模板配置；
- 点击操作列的 **使用构建** 可快速发起任务构建。

![任务模板管理](images/06_templates.png)

---

## 6. 单个构建 Addax `job_json`（4 步向导）

点击左侧 **单个构建**，按 4 步向导即可可视化生成任意 **Oracle / PostgreSQL / MySQL 两两组合（共 9 种组合）** 的 Addax `job_json`。

### Step 1：强制选项目 & 构建 Reader（源端）
1. **顶部强制选择「归属项目」（必选）**：确保生成的每一份 `job_json` 都有明确的项目归属与权限边界，未选项目无法进入下一步；
2. 选择 **数据库源**：有 Schema 的数据库（Oracle / PostgreSQL）可选 Schema，无 Schema 的数据库（MySQL）自动将 Schema **置灰禁用**；
3. 选择 **数据库表名**：支持下拉选择、直接输入关键词搜索匹配与手工输入；选中表后下方自动展示 **表所有字段 Checkbox 网格**（支持全选、关键词筛选、手工补充字段）；
4. 如需多表关联查询，可在 **SQL 语句** 框输入自定义 `querySql` 并点击 **解析字段** 自动提取输出列；
5. 同时保留丰富的 Reader 参数配置：切分字段（`splitPk`）、`fetchSize`、自动主键切分（`autoPk`）、`where` 过滤条件及 `Reader preSql`。

![单个构建 Step 1 - 强制选项目与构建 Reader](images/07_single_build_step1.png)

### Step 2：构建 Writer（目标端）
1. 选择目标 **数据库源**、**Schema**（无 Schema 数据库自动置灰）与 **数据库表名**（下拉搜索），下方展示 **目标表字段 Checkbox 网格**（支持全选、一键从源字段同步、手工补充）；
2. 配置目标端参数：
   - **写入模式 `writeMode`**（按目标库自动联动）：Oracle 支持 `insert` / `update` / `update(pk)`，PostgreSQL 支持 `insert` / `update` / `update(pk)` / `copy`，MySQL 支持 `insert` / `replace` / `update`；
   - **前置 SQL（`preSql`）**、**后置 SQL（`postSql`）**、**批量提交行数（`batchSize`）**。

![单个构建 Step 2 - 构建 Writer](images/08_single_build_step2.png)

### Step 3：字段映射（按勾选顺序一一对应）
- 上半区展示源端字段，下半区展示目标字段，**严格按照用户的勾选顺序（`#1, #2, #3...`）一一映射**；
- 底部实时展示当前映射顺序预览（如 `#1 ORDER_ID → order_id`），支持 **同名自动匹配（忽略大小写）** 与 **清空重选**，源端与目标端勾选数量不一致时会自动预警。

![单个构建 Step 3 - 按勾选顺序字段映射](images/08b_single_build_step3_mapping.png)

### Step 4：构建 JSON 预览与保存
- 省去繁琐的引擎参数与模板步骤，系统自动套用标准默认 `job.setting`（`channel: 3, byte: -1, errorLimit: { record: 0, percentage: 0.02 }`）生成完整的 Addax `job_json`；
- 在内置 **Monaco Editor** 中可自由预览、修改、格式化、复制或下载 `.json`；
- 顶部自动带入步骤 1 选定的归属项目并自动生成任务名称，点击 **保存任务** 后即可一键 **立即手动试运行** 验证正确性。

![单个构建 Step 4 - 构建与保存](images/09_single_build_step4_json.png)

---

## 7. 批量构建 Addax `job_json`（多表工作台）

当需要一次性同步整库或数十张表时，使用 **批量构建** 工作台可大幅提升效率：
1. 选择所属项目（必选）、任务模板、源数据源（Reader）与目标数据源（Writer），设置公共 `writeMode`、`preSql` 模板（如 `truncate table @table`）与并发通道数；
2. 添加待同步表清单，支持三种方式：探查源表勾选、批量粘贴表名、手工添加行；
3. 使用 **目标名原样 / 小写 / 大写** + **目标前缀（如 `ods_`）** 一键点击 **批量应用命名规则** 自动映射所有目标表名；
4. 点击 **预览批量 JSON** 检查无误后，点击 **一键批量构建并入库**。

![批量构建工作台](images/10_batch_build.png)

---

## 8. Job JSON 管理、项目归属调整、手动试运行与接入 XXL-JOB

### 8.1 Job JSON 管理列表
在 **Job JSON 管理** 页面可以按项目、最近校验状态、任务名/源表名进行筛选：
- 列表清晰展示每个任务的 **归属项目** 与 **同步通道**（如 `oraclereader → postgresqlwriter`）；
- 支持 **编辑**（Monaco 编辑器在线编辑与结构校验）、**改项目**、**克隆**、**批量删除**，也支持点击 **直接录入 JSON** 粘贴已有脚本入库。

![Job JSON 管理列表](images/11_jobs_list.png)

### 8.2 修改任务归属项目（支持单条与批量）
点击任务行的 **改项目**（或勾选多条任务后点击顶部 **调整项目**），即可将已生成的 `job_json` 迁移至其他有权限的目标项目，迁移后对应项目的授权成员即可实时查看与运维。

![修改任务归属项目弹窗](images/11b_job_change_project.png)

### 8.3 手动试运行验证
正式配置定时调度前，点击任务行的 **手动执行**：
- 可临时覆盖本次验证的动态参数（`-p`）与 JVM 参数（`-j`）；
- 点击 **立即执行验证**，执行器将调用 Addax 运行该任务，并在下方终端窗口实时展示完整执行输出与退出状态码（`200` 成功 / `500` 失败），同步写入 `job_log` 与独立 Addax 日志文件。

![手动试运行校验](images/12_job_manual_run.png)

### 8.4 接入外部 XXL-JOB 调度中心
验证任务通过后，点击任务行的 **XXL-JOB** 即可一键复制外部 `xxl-job-admin` 所需配置：
1. 在外部 `xxl-job-admin` → **执行器管理** 确认 `addax-executor` 已自动注册上线；
2. 在 **任务管理** → **新增**，按弹窗指引填写 `BEAN` 模式、`JobHandler=addaxJobHandler` 与 `JobID`（或 JSON 参数）。

![XXL-JOB 调度中心接入参数指引](images/13_job_xxl_guide.png)

---

## 9. 执行日志管理与 40 天日志留存策略

点击左侧 **执行日志管理**，统一审计所有 **手动试运行（`MANUAL:*`）** 与 **XXL-JOB 调度触发（`XXL-JOB`）** 的任务执行记录（普通用户仅可见自己授权项目下任务的执行日志）：
- 支持按 `JobID`、触发来源、执行结果（成功/失败/运行中）组合检索；
- 点击 **查看详情** 在右侧抽屉以终端视图查看完整执行命令、日志文件磁盘路径、进程 PID 以及 Addax 标准输出/报错堆栈。

### 40 天全链路日志治理机制
系统默认将以下 **四类日志统一保留 40 天**（均可通过环境变量 `LOG_RETENTION_DAYS` 统一调整）：
1. **程序全量运行日志**：`logs/addax-xxl-job-executor.log`（按日滚动归档至 `logs/archive/`，保留 40 天）。
2. **程序独立报错日志**：`logs/addax-xxl-job-executor-error.log`（仅记录 `ERROR` 级别及未捕获异常堆栈，保留 40 天）。
3. **XXL-JOB 执行器日志**：`xxl.job.executor.logretentiondays=40`。
4. **Addax 任务执行日志**：数据库 `job_log` 表记录 + 磁盘 `logs/addax/addax_job_*.log`，内置每日 `02:30` 自动清理定时任务，管理员也可手动清理过期日志。

![执行日志管理与详情](images/14_execution_logs.png)

---

## 10. 用户管理与多项目权限控制

仅管理员（`ROLE_ADMIN`）在左侧导航可见 **用户管理** 菜单，普通用户访问会被严格拦截（HTTP `403`）：
- **管理员（`ROLE_ADMIN`）**：自动拥有 **全部项目** 及其下所有 `job_json` 与日志的完整可见和管理权限；
- **普通用户（`ROLE_USER`）**：创建或编辑时必须通过多选下拉框分配 **1 个或以上授权项目**，登录后仅能查看和操作自己授权项目下的项目、任务与执行日志；
- 系统内置安全保护：禁止删除当前登录账号，禁止删除系统最后一个管理员账号。

![用户管理列表](images/15_users.png)

![编辑普通用户多项目权限弹窗](images/15b_user_edit_projects.png)

---

## 11. 生产部署与常见配置说明

### 共用 MySQL 实例部署（同库 / 分库均可）
- 本平台可与官方 `xxl-job-admin` **共用同一套 MySQL 8 实例**，无需额外维护第二套数据库引擎：
  - **同库部署**：直接导入到 `xxl_job` 库即可（`xxl-job-admin` 表前缀为 `xxl_job_*`，本项目表前缀为 `job_*`，零表名冲突）；
  - **分库部署**：在同一 MySQL 实例中新建独立库（如 `addax_executor`）导入 [`sql/addax_xxl_job_mysql.sql`](../sql/addax_xxl_job_mysql.sql)，将 `DB_URL` 指向新库名即可，实现逻辑隔离。
- 如需使用 PostgreSQL 16 作为后台库，可执行 [`sql/addax_xxl_job_postgresql.sql`](../sql/addax_xxl_job_postgresql.sql) 并将 `DB_URL` / `DB_DRIVER` 切换为 PostgreSQL；
- 使用根目录 [`docker-compose.yml`](../docker-compose.yml) 可一键编排启动 MySQL 8 + `xxl-job-admin` + `addax-executor` + `addax-frontend`；
- 生产环境务必挂载真实的 Addax 安装目录至容器 `/opt/addax`（或设置 `ADDAX_HOME`），并保持 `ADDAX_MOCK_WHEN_MISSING=false`。

### 关键环境变量一览

| 环境变量 | 默认值 | 说明 |
| :--- | :--- | :--- |
| `SPRING_PROFILES_ACTIVE` | `dev`（生产设 `prod`） | `dev` 使用 H2 内存库开箱体验，`prod` 连接 MySQL/PG |
| `DB_URL` / `DB_USERNAME` / `DB_PASSWORD` | — | 生产元数据库连接信息 |
| `XXL_JOB_ENABLED` | `prod` 为 `true` | 是否注册到外部 `xxl-job-admin` |
| `XXL_JOB_ADMIN_ADDRESSES` | `http://127.0.0.1:8081/xxl-job-admin` | 外部 XXL-JOB 调度中心地址 |
| `XXL_JOB_ACCESS_TOKEN` | `default_token` | 需与 `xxl-job-admin` 保持一致 |
| `ADDAX_HOME` | `/opt/addax` | Addax 安装根目录（调用 `${ADDAX_HOME}/bin/addax.sh`） |
| `LOG_RETENTION_DAYS` | `40` | 程序日志、报错日志、XXL-JOB 与 Addax 任务日志保留天数 |
| `APP_JWT_SECRET` / `APP_AES_KEY` | 内置默认 | **生产环境请务必替换为高强度随机密钥** |
