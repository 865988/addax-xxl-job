CREATE TABLE IF NOT EXISTS job_user (
  id INT AUTO_INCREMENT PRIMARY KEY,
  username VARCHAR(50) NOT NULL UNIQUE,
  password VARCHAR(100) NOT NULL,
  role VARCHAR(50) NOT NULL DEFAULT 'ROLE_USER',
  permission VARCHAR(255)
);

CREATE TABLE IF NOT EXISTS job_project (
  id INT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(100) NOT NULL,
  description VARCHAR(200),
  user_id INT,
  flag TINYINT NOT NULL DEFAULT 1,
  create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS job_jdbc_datasource (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  datasource_name VARCHAR(200) NOT NULL,
  datasource VARCHAR(45) NOT NULL,
  datasource_group VARCHAR(200) DEFAULT 'Default',
  database_name VARCHAR(45),
  jdbc_username VARCHAR(100),
  jdbc_password VARCHAR(500),
  jdbc_url VARCHAR(500) NOT NULL,
  jdbc_driver_class VARCHAR(200),
  zk_adress VARCHAR(200),
  status TINYINT NOT NULL DEFAULT 1,
  create_by VARCHAR(50),
  create_date TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  update_by VARCHAR(50),
  update_date TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  comments VARCHAR(1000)
);

CREATE TABLE IF NOT EXISTS job_info (
  id INT AUTO_INCREMENT PRIMARY KEY,
  job_group INT NOT NULL DEFAULT 1,
  job_cron VARCHAR(128) NOT NULL DEFAULT '0 0 2 * * ?',
  job_desc VARCHAR(255) NOT NULL,
  project_id INT,
  add_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  user_id INT NOT NULL DEFAULT 1,
  alarm_email VARCHAR(255),
  executor_route_strategy VARCHAR(50) DEFAULT 'FIRST',
  executor_handler VARCHAR(255) DEFAULT 'addaxJobHandler',
  executor_param VARCHAR(512),
  executor_block_strategy VARCHAR(50) DEFAULT 'SERIAL_EXECUTION',
  executor_timeout INT NOT NULL DEFAULT 0,
  executor_fail_retry_count INT NOT NULL DEFAULT 0,
  glue_type VARCHAR(50) NOT NULL DEFAULT 'BEAN',
  glue_source CLOB,
  glue_remark VARCHAR(128),
  glue_updatetime TIMESTAMP,
  child_jobid VARCHAR(255),
  trigger_status TINYINT NOT NULL DEFAULT 0,
  trigger_last_time BIGINT NOT NULL DEFAULT 0,
  trigger_next_time BIGINT NOT NULL DEFAULT 0,
  job_json CLOB,
  replace_param VARCHAR(255),
  jvm_param VARCHAR(200),
  inc_start_time TIMESTAMP,
  partition_info VARCHAR(100),
  last_handle_code INT DEFAULT 0,
  replace_param_type VARCHAR(255),
  reader_table VARCHAR(255),
  primary_key VARCHAR(50),
  inc_start_id VARCHAR(50),
  increment_type TINYINT DEFAULT 0,
  datasource_id BIGINT
);

CREATE TABLE IF NOT EXISTS job_log (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  job_group INT NOT NULL DEFAULT 1,
  job_id INT NOT NULL,
  job_desc VARCHAR(255),
  executor_address VARCHAR(255),
  executor_handler VARCHAR(255) DEFAULT 'addaxJobHandler',
  executor_param VARCHAR(512),
  executor_sharding_param VARCHAR(20),
  executor_fail_retry_count INT DEFAULT 0,
  trigger_time TIMESTAMP,
  trigger_code INT NOT NULL DEFAULT 200,
  trigger_msg CLOB,
  handle_time TIMESTAMP,
  handle_code INT NOT NULL DEFAULT 0,
  handle_msg CLOB,
  alarm_status TINYINT NOT NULL DEFAULT 0,
  process_id VARCHAR(64),
  max_id BIGINT
);
