-- ============================================================================
-- Addax XXL-JOB Executor & Management Platform - MySQL 8.0+ Schema
-- Reuses core tables from WeiYe-Jing/datax-web (bin/db/datax_web.sql)
-- Coexists cleanly in the same database as official xxl-job-admin (xxl_job_*)
-- ============================================================================

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ----------------------------
-- Table: job_user (用户表)
-- ----------------------------
CREATE TABLE IF NOT EXISTS `job_user` (
  `id` int NOT NULL AUTO_INCREMENT COMMENT '主键',
  `username` varchar(50) NOT NULL COMMENT '账号',
  `password` varchar(100) NOT NULL COMMENT 'BCrypt 密码',
  `role` varchar(50) NOT NULL DEFAULT 'ROLE_USER' COMMENT '角色：ROLE_USER / ROLE_ADMIN',
  `permission` varchar(255) DEFAULT NULL COMMENT '权限：项目/执行器ID列表，逗号分隔',
  PRIMARY KEY (`id`),
  UNIQUE KEY `i_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='用户表';

-- ----------------------------
-- Table: job_project (项目表)
-- ----------------------------
CREATE TABLE IF NOT EXISTS `job_project` (
  `id` int NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name` varchar(100) NOT NULL COMMENT '项目名称',
  `description` varchar(200) DEFAULT NULL COMMENT '项目描述',
  `user_id` int DEFAULT NULL COMMENT '创建人ID',
  `flag` tinyint NOT NULL DEFAULT 1 COMMENT '状态：0停用 1启用',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='项目管理表';

-- ----------------------------
-- Table: job_jdbc_datasource (数据源配置表)
-- ----------------------------
CREATE TABLE IF NOT EXISTS `job_jdbc_datasource` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '自增主键',
  `datasource_name` varchar(200) NOT NULL COMMENT '数据源名称',
  `datasource` varchar(45) NOT NULL COMMENT '数据源类型：mysql / postgresql / oracle',
  `datasource_group` varchar(200) DEFAULT 'Default' COMMENT '数据源分组',
  `database_name` varchar(45) DEFAULT NULL COMMENT '默认数据库/Schema名',
  `jdbc_username` varchar(100) DEFAULT NULL COMMENT '用户名',
  `jdbc_password` varchar(500) DEFAULT NULL COMMENT '密码（AES-GCM加密）',
  `jdbc_url` varchar(500) NOT NULL COMMENT 'JDBC URL',
  `jdbc_driver_class` varchar(200) DEFAULT NULL COMMENT 'JDBC 驱动类',
  `zk_adress` varchar(200) DEFAULT NULL COMMENT '扩展地址(兼容datax-web字段)',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '状态：0删除 1启用 2禁用',
  `create_by` varchar(50) DEFAULT NULL COMMENT '创建人',
  `create_date` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` varchar(50) DEFAULT NULL COMMENT '更新人',
  `update_date` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `comments` varchar(1000) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='JDBC数据源配置表';

-- ----------------------------
-- Table: job_template (任务模板表)
-- ----------------------------
CREATE TABLE IF NOT EXISTS `job_template` (
  `id` int NOT NULL AUTO_INCREMENT COMMENT '主键',
  `job_group` int NOT NULL DEFAULT 1 COMMENT '执行器分组ID',
  `job_cron` varchar(128) NOT NULL DEFAULT '0 0 2 * * ?' COMMENT '参考CRON表达式(实际调度由XXL-JOB管理)',
  `job_desc` varchar(255) NOT NULL COMMENT '模板名称/描述',
  `add_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `user_id` int NOT NULL DEFAULT 1 COMMENT '维护用户ID',
  `alarm_email` varchar(255) DEFAULT NULL COMMENT '报警邮件',
  `executor_route_strategy` varchar(50) DEFAULT 'FIRST' COMMENT '执行器路由策略',
  `executor_handler` varchar(255) DEFAULT 'addaxJobHandler' COMMENT '执行器任务Handler',
  `executor_param` varchar(512) DEFAULT NULL COMMENT '默认执行器参数',
  `executor_block_strategy` varchar(50) DEFAULT 'SERIAL_EXECUTION' COMMENT '阻塞处理策略',
  `executor_timeout` int NOT NULL DEFAULT 0 COMMENT '超时时间(分钟)',
  `executor_fail_retry_count` int NOT NULL DEFAULT 0 COMMENT '失败重试次数',
  `glue_type` varchar(50) NOT NULL DEFAULT 'BEAN' COMMENT 'GLUE类型',
  `glue_source` mediumtext COMMENT 'GLUE源码',
  `glue_remark` varchar(128) DEFAULT NULL COMMENT 'GLUE备注',
  `glue_updatetime` datetime DEFAULT NULL COMMENT 'GLUE更新时间',
  `child_jobid` varchar(255) DEFAULT NULL COMMENT '子任务ID',
  `trigger_last_time` bigint NOT NULL DEFAULT 0 COMMENT '上次调度时间',
  `trigger_next_time` bigint NOT NULL DEFAULT 0 COMMENT '下次调度时间',
  `job_json` mediumtext COMMENT 'Addax 默认 setting/job 模板 JSON',
  `jvm_param` varchar(200) DEFAULT '-Xms1G -Xmx2G' COMMENT '默认JVM参数',
  `project_id` int DEFAULT NULL COMMENT '所属项目ID',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='任务模板表';

-- ----------------------------
-- Table: job_info (Addax Job JSON 任务表)
-- ----------------------------
CREATE TABLE IF NOT EXISTS `job_info` (
  `id` int NOT NULL AUTO_INCREMENT COMMENT '主键',
  `job_group` int NOT NULL DEFAULT 1 COMMENT '执行器主键ID',
  `job_cron` varchar(128) NOT NULL DEFAULT '0 0 2 * * ?' COMMENT '参考CRON(调度由XXL-JOB负责)',
  `job_desc` varchar(255) NOT NULL COMMENT '任务描述/名称',
  `project_id` int DEFAULT NULL COMMENT '所属项目ID',
  `add_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `user_id` int NOT NULL DEFAULT 1 COMMENT '修改用户ID',
  `alarm_email` varchar(255) DEFAULT NULL COMMENT '报警邮件',
  `executor_route_strategy` varchar(50) DEFAULT 'FIRST' COMMENT '执行器路由策略',
  `executor_handler` varchar(255) DEFAULT 'addaxJobHandler' COMMENT '执行器任务Handler',
  `executor_param` varchar(512) DEFAULT NULL COMMENT '执行器任务参数',
  `executor_block_strategy` varchar(50) DEFAULT 'SERIAL_EXECUTION' COMMENT '阻塞处理策略',
  `executor_timeout` int NOT NULL DEFAULT 0 COMMENT '任务执行超时时间(分钟)',
  `executor_fail_retry_count` int NOT NULL DEFAULT 0 COMMENT '失败重试次数',
  `glue_type` varchar(50) NOT NULL DEFAULT 'BEAN' COMMENT 'GLUE类型',
  `glue_source` mediumtext COMMENT 'GLUE源代码',
  `glue_remark` varchar(128) DEFAULT NULL COMMENT 'GLUE备注',
  `glue_updatetime` datetime DEFAULT NULL COMMENT 'GLUE更新时间',
  `child_jobid` varchar(255) DEFAULT NULL COMMENT '子任务ID，多个逗号分隔',
  `trigger_status` tinyint NOT NULL DEFAULT 0 COMMENT '状态：0-未启用，1-已启用',
  `trigger_last_time` bigint NOT NULL DEFAULT 0 COMMENT '上次调度时间',
  `trigger_next_time` bigint NOT NULL DEFAULT 0 COMMENT '下次调度时间',
  `job_json` mediumtext COMMENT 'Addax 运行脚本 JSON',
  `replace_param` varchar(255) DEFAULT NULL COMMENT '动态参数(-p)',
  `jvm_param` varchar(200) DEFAULT NULL COMMENT 'JVM参数(-j)',
  `inc_start_time` datetime DEFAULT NULL COMMENT '增量初始时间',
  `partition_info` varchar(100) DEFAULT NULL COMMENT '分区信息',
  `last_handle_code` int DEFAULT 0 COMMENT '最近一次执行状态(0未执行 200成功 500失败)',
  `replace_param_type` varchar(255) DEFAULT NULL COMMENT '增量时间格式',
  `reader_table` varchar(255) DEFAULT NULL COMMENT 'Reader源表名称',
  `primary_key` varchar(50) DEFAULT NULL COMMENT '增量表主键',
  `inc_start_id` varchar(50) DEFAULT NULL COMMENT '增量初始ID',
  `increment_type` tinyint DEFAULT 0 COMMENT '增量类型：0全量 1主键自增 2时间自增',
  `datasource_id` bigint DEFAULT NULL COMMENT 'Reader数据源ID',
  PRIMARY KEY (`id`),
  KEY `idx_job_info_project` (`project_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='Addax任务配置表';

-- ----------------------------
-- Table: job_log (任务执行日志表，默认保留40天)
-- ----------------------------
CREATE TABLE IF NOT EXISTS `job_log` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `job_group` int NOT NULL DEFAULT 1 COMMENT '执行器主键ID',
  `job_id` int NOT NULL COMMENT '任务主键ID',
  `job_desc` varchar(255) DEFAULT NULL COMMENT '任务描述',
  `executor_address` varchar(255) DEFAULT NULL COMMENT '执行来源(MANUAL / XXL-JOB)',
  `executor_handler` varchar(255) DEFAULT 'addaxJobHandler' COMMENT '执行器任务Handler',
  `executor_param` varchar(512) DEFAULT NULL COMMENT '执行器任务参数',
  `executor_sharding_param` varchar(20) DEFAULT NULL COMMENT '分片参数',
  `executor_fail_retry_count` int DEFAULT 0 COMMENT '失败重试次数',
  `trigger_time` datetime DEFAULT NULL COMMENT '触发时间',
  `trigger_code` int NOT NULL DEFAULT 200 COMMENT '触发状态(200成功 500失败)',
  `trigger_msg` text COMMENT '触发信息/命令摘要',
  `handle_time` datetime DEFAULT NULL COMMENT '执行完成时间',
  `handle_code` int NOT NULL DEFAULT 0 COMMENT '执行状态(0运行中 200成功 500失败)',
  `handle_msg` mediumtext COMMENT '执行详细日志与报错输出',
  `alarm_status` tinyint NOT NULL DEFAULT 0 COMMENT '告警状态',
  `process_id` varchar(64) DEFAULT NULL COMMENT 'Addax进程ID',
  `max_id` bigint DEFAULT NULL COMMENT '增量表最大ID',
  PRIMARY KEY (`id`),
  KEY `I_trigger_time` (`trigger_time`),
  KEY `I_handle_code` (`handle_code`),
  KEY `I_job_id` (`job_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='任务执行日志表';

-- ----------------------------
-- Default Seed Data (admin / 123456)
-- ----------------------------
INSERT IGNORE INTO `job_user` (`id`, `username`, `password`, `role`, `permission`)
VALUES (1, 'admin', '$2a$10$2KCqRbra0Yn2TwvkZxtfLuWuUP5KyCWsljO/ci5pLD27pqR3TV1vy', 'ROLE_ADMIN', NULL);

INSERT IGNORE INTO `job_project` (`id`, `name`, `description`, `user_id`, `flag`)
VALUES (1, '默认数据同步项目', '用于归类核心业务库之间的 Addax 数据同步任务', 1, 1);

INSERT IGNORE INTO `job_template` (
  `id`, `job_group`, `job_cron`, `job_desc`, `user_id`,
  `executor_route_strategy`, `executor_handler`, `executor_block_strategy`,
  `executor_timeout`, `executor_fail_retry_count`, `glue_type`,
  `job_json`, `jvm_param`, `project_id`
) VALUES (
  1, 1, '0 0 2 * * ?', '标准全量覆盖模板(3通道)', 1,
  'FIRST', 'addaxJobHandler', 'SERIAL_EXECUTION',
  30, 1, 'BEAN',
  '{"job":{"setting":{"speed":{"channel":3,"byte":-1},"errorLimit":{"record":0,"percentage":0.02}}}}',
  '-Xms1G -Xmx2G', 1
);

SET FOREIGN_KEY_CHECKS = 1;
