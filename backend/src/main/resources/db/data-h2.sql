MERGE INTO job_user (id, username, password, role, permission) KEY(id)
VALUES (1, 'admin', '$2a$10$2KCqRbra0Yn2TwvkZxtfLuWuUP5KyCWsljO/ci5pLD27pqR3TV1vy', 'ROLE_ADMIN', NULL);

MERGE INTO job_project (id, name, description, user_id, flag) KEY(id)
VALUES (1, '核心数仓同步项目', 'Oracle / PostgreSQL / MySQL 核心业务表每日同步至数仓 ODS 层', 1, 1);

MERGE INTO job_project (id, name, description, user_id, flag) KEY(id)
VALUES (2, '报表中心镜像项目', '业务订单库与报表库准实时同步任务集', 1, 1);

ALTER TABLE job_user ALTER COLUMN id RESTART WITH 10;
ALTER TABLE job_project ALTER COLUMN id RESTART WITH 10;
