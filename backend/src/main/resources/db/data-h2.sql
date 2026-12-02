MERGE INTO job_user (id, username, password, role, permission) KEY(id)
VALUES (1, 'admin', '$2a$10$2KCqRbra0Yn2TwvkZxtfLuWuUP5KyCWsljO/ci5pLD27pqR3TV1vy', 'ROLE_ADMIN', NULL);

MERGE INTO job_project (id, name, description, user_id, flag) KEY(id)
VALUES (1, '核心数仓同步项目', 'Oracle / PostgreSQL / MySQL 核心业务表每日同步至数仓 ODS 层', 1, 1);

MERGE INTO job_project (id, name, description, user_id, flag) KEY(id)
VALUES (2, '报表中心镜像项目', '业务订单库与报表库准实时同步任务集', 1, 1);

MERGE INTO job_template (
  id, job_group, job_cron, job_desc, user_id,
  executor_route_strategy, executor_handler, executor_block_strategy,
  executor_timeout, executor_fail_retry_count, glue_type,
  job_json, jvm_param, project_id
) KEY(id) VALUES (
  1, 1, '0 0 2 * * ?', '标准全量同步模板 (3通道)', 1,
  'FIRST', 'addaxJobHandler', 'SERIAL_EXECUTION',
  30, 1, 'BEAN',
  '{"job":{"setting":{"speed":{"channel":3,"byte":-1},"errorLimit":{"record":0,"percentage":0.02}}}}',
  '-Xms1G -Xmx2G', 1
);

MERGE INTO job_template (
  id, job_group, job_cron, job_desc, user_id,
  executor_route_strategy, executor_handler, executor_block_strategy,
  executor_timeout, executor_fail_retry_count, glue_type,
  job_json, jvm_param, project_id
) KEY(id) VALUES (
  2, 1, '0 0/30 * * * ?', '高频增量同步模板 (6通道)', 1,
  'ROUND', 'addaxJobHandler', 'DISCARD_LATER',
  15, 2, 'BEAN',
  '{"job":{"setting":{"speed":{"channel":6,"byte":-1},"errorLimit":{"record":10,"percentage":0.05}}}}',
  '-Xms2G -Xmx4G', 1
);

ALTER TABLE job_user ALTER COLUMN id RESTART WITH 10;
ALTER TABLE job_project ALTER COLUMN id RESTART WITH 10;
ALTER TABLE job_template ALTER COLUMN id RESTART WITH 10;
