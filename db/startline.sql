-- StartLine 校园体育综合服务平台 数据库初始化脚本
-- 数据库：startline_campus_run  字符集：utf8mb4  引擎：InnoDB
-- 说明：表结构与后端 controller/service/dao 分层代码一一对应，字段采用 snake_case。
-- 后端读取 classpath:db.properties 连接 MySQL 8.0，通过 HikariCP + PreparedStatement 访问真实数据表。
SET NAMES utf8mb4;
CREATE DATABASE IF NOT EXISTS startline_campus_run DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE startline_campus_run;
SET FOREIGN_KEY_CHECKS = 0;

-- 按依赖逆序删除旧表，保证脚本可重复执行
DROP TABLE IF EXISTS t_file;
DROP TABLE IF EXISTS t_status_log;
DROP TABLE IF EXISTS t_survey_answer;
DROP TABLE IF EXISTS t_survey;
DROP TABLE IF EXISTS t_feedback;
DROP TABLE IF EXISTS t_notice;
DROP TABLE IF EXISTS t_fitness_eligibility;
DROP TABLE IF EXISTS t_fitness_record;
DROP TABLE IF EXISTS t_fitness_standard;
DROP TABLE IF EXISTS t_fitness_project;
DROP TABLE IF EXISTS t_run_anomaly;
DROP TABLE IF EXISTS t_run_record;
DROP TABLE IF EXISTS t_run_checkpoint;
DROP TABLE IF EXISTS t_run_route;
DROP TABLE IF EXISTS t_run_task;
DROP TABLE IF EXISTS t_meet_advancement;
DROP TABLE IF EXISTS t_meet_schedule;
DROP TABLE IF EXISTS t_meet_item;
DROP TABLE IF EXISTS t_result;
DROP TABLE IF EXISTS t_checkin;
DROP TABLE IF EXISTS t_registration;
DROP TABLE IF EXISTS t_event_group;
DROP TABLE IF EXISTS t_event;
DROP TABLE IF EXISTS t_user;
DROP TABLE IF EXISTS t_major;
DROP TABLE IF EXISTS t_college;
DROP TABLE IF EXISTS t_api_state;
SET FOREIGN_KEY_CHECKS = 1;

-- 学院表：存储学院基础信息
CREATE TABLE t_college (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT '学院ID',
  name VARCHAR(64) NOT NULL COMMENT '学院名称',
  code VARCHAR(32) NOT NULL COMMENT '学院代码',
  status TINYINT NOT NULL DEFAULT 1 COMMENT '1启用 0停用',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_college_name (name),
  UNIQUE KEY uk_college_code (code),
  KEY idx_college_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='存储学院基础信息';

-- 专业表：存储专业信息，一个学院可设多个专业
CREATE TABLE t_major (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT '专业ID',
  college_id BIGINT NOT NULL COMMENT '所属学院',
  name VARCHAR(64) NOT NULL COMMENT '同一学院专业名唯一',
  code VARCHAR(32) NOT NULL COMMENT '专业代码',
  status TINYINT NOT NULL DEFAULT 1 COMMENT '1启用 0停用',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_major_college_name (college_id, name),
  UNIQUE KEY uk_major_code (code),
  KEY idx_major_college (college_id),
  KEY idx_major_status (status),
  CONSTRAINT fk_major_college FOREIGN KEY (college_id) REFERENCES t_college (id) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='存储专业信息，一个学院可设多个专业';

-- 用户表：存储学生、赛事管理员、裁判/检录员账号与角色
CREATE TABLE t_user (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT '用户ID',
  username VARCHAR(32) NOT NULL COMMENT '登录账号',
  password VARCHAR(128) NOT NULL COMMENT '加盐 SHA-256，禁止明文',
  salt VARCHAR(32) NOT NULL DEFAULT '' COMMENT '随机盐',
  real_name VARCHAR(32) NOT NULL COMMENT '姓名',
  student_no VARCHAR(32) NULL DEFAULT NULL COMMENT '学生学号，管理员可为空',
  gender TINYINT NOT NULL DEFAULT 0 COMMENT '0未知 1男 2女',
  college_id BIGINT NULL DEFAULT NULL COMMENT '所属学院',
  major_id BIGINT NULL DEFAULT NULL COMMENT '所属专业',
  class_name VARCHAR(32) NULL DEFAULT NULL COMMENT '班级名称',
  phone VARCHAR(20) NULL DEFAULT NULL COMMENT '联系电话',
  avatar VARCHAR(255) NULL DEFAULT NULL COMMENT '头像相对路径',
  role TINYINT NOT NULL DEFAULT 0 COMMENT '0学生 1赛事管理员 2裁判/检录员',
  status TINYINT NOT NULL DEFAULT 1 COMMENT '1正常 0禁用',
  last_login_time DATETIME NULL DEFAULT NULL COMMENT '最近登录时间',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_username (username),
  UNIQUE KEY uk_student_no (student_no),
  KEY idx_user_role (role),
  KEY idx_user_status (status),
  KEY idx_user_college (college_id),
  KEY idx_user_major (major_id),
  CONSTRAINT fk_user_college FOREIGN KEY (college_id) REFERENCES t_college (id) ON DELETE SET NULL ON UPDATE CASCADE,
  CONSTRAINT fk_user_major FOREIGN KEY (major_id) REFERENCES t_major (id) ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='存储学生、赛事管理员、裁判/检录员账号与角色';

-- 赛事/活动表：存储路跑赛事、运动会、阳光长跑任务、体测活动
CREATE TABLE t_event (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT '赛事/活动ID',
  name VARCHAR(100) NOT NULL COMMENT '赛事/活动名称',
  type TINYINT NOT NULL DEFAULT 1 COMMENT '1路跑赛事 2运动会 3阳光长跑 4体测活动',
  description TEXT NULL DEFAULT NULL COMMENT '赛事说明',
  location VARCHAR(128) NULL DEFAULT NULL COMMENT '比赛/活动地点',
  sign_start DATETIME NULL DEFAULT NULL COMMENT '报名开始',
  sign_end DATETIME NULL DEFAULT NULL COMMENT '报名截止',
  event_date DATE NULL DEFAULT NULL COMMENT '比赛/活动日期',
  cover VARCHAR(255) NULL DEFAULT NULL COMMENT '赛事封面',
  status TINYINT NOT NULL DEFAULT 0 COMMENT '0草稿 1已发布 2已结束 3已下架',
  create_by BIGINT NOT NULL COMMENT '创建赛事的管理员',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_event_status_date (status, event_date),
  KEY idx_event_type (type),
  KEY idx_event_creator (create_by),
  CONSTRAINT fk_event_creator FOREIGN KEY (create_by) REFERENCES t_user (id) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='存储路跑赛事、运动会、阳光长跑任务、体测活动';

-- 组别表：存储赛事组别、距离、名额、报名费与性别限制
CREATE TABLE t_event_group (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT '组别ID',
  event_id BIGINT NOT NULL COMMENT '所属赛事',
  name VARCHAR(64) NOT NULL COMMENT '男子10公里等',
  distance_km DECIMAL(5,2) NOT NULL DEFAULT 0.00 COMMENT '比赛/任务距离',
  quota INT NOT NULL DEFAULT 0 COMMENT '最多可报名人数',
  signed_count INT NOT NULL DEFAULT 0 COMMENT '已占用名额',
  fee DECIMAL(8,2) NOT NULL DEFAULT 0.00 COMMENT '报名费用',
  gender_limit TINYINT NOT NULL DEFAULT 0 COMMENT '0不限 1男 2女',
  status TINYINT NOT NULL DEFAULT 1 COMMENT '1启用 0停用',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_group_event_name (event_id, name),
  KEY idx_group_event (event_id),
  CONSTRAINT fk_group_event FOREIGN KEY (event_id) REFERENCES t_event (id) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT chk_group_quota CHECK (signed_count >= 0 AND signed_count <= quota)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='存储赛事组别、距离、名额、报名费与性别限制';

-- 报名表：存储学生报名、审核状态、复核结果与参赛号
CREATE TABLE t_registration (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT '报名ID',
  event_id BIGINT NOT NULL COMMENT '报名赛事',
  group_id BIGINT NOT NULL COMMENT '报名组别',
  user_id BIGINT NOT NULL COMMENT '报名学生',
  bib_no VARCHAR(20) NOT NULL COMMENT '签到/成绩使用',
  emergency_name VARCHAR(32) NULL DEFAULT NULL COMMENT '紧急联系人姓名',
  emergency_phone VARCHAR(20) NULL DEFAULT NULL COMMENT '紧急联系人电话',
  clothes_size VARCHAR(8) NULL DEFAULT NULL COMMENT 'S/M/L/XL等',
  status TINYINT NOT NULL DEFAULT 0 COMMENT '0待审核 1已通过 2已驳回 3已退赛/已取消 4取消待审核',
  review_by BIGINT NULL DEFAULT NULL COMMENT '审核管理员',
  review_time DATETIME NULL DEFAULT NULL COMMENT '审核时间',
  reject_reason VARCHAR(255) NULL DEFAULT NULL COMMENT '驳回说明',
  recheck_status TINYINT NOT NULL DEFAULT 0 COMMENT '0未复核 1复核通过 2复核不通过',
  recheck_reason VARCHAR(255) NULL DEFAULT NULL COMMENT '复核不通过原因',
  cancel_reason VARCHAR(255) NULL DEFAULT NULL COMMENT '学生取消申请原因',
  cancel_apply_time DATETIME NULL DEFAULT NULL COMMENT '取消申请时间',
  cancel_prev_status TINYINT NULL DEFAULT NULL COMMENT '申请取消前状态',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '报名时间',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_reg_event_user (event_id, user_id),
  UNIQUE KEY uk_reg_bib (bib_no),
  KEY idx_reg_event_status (event_id, status),
  KEY idx_reg_group (group_id),
  KEY idx_reg_user (user_id),
  KEY idx_reg_reviewer (review_by),
  CONSTRAINT fk_reg_event FOREIGN KEY (event_id) REFERENCES t_event (id) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_reg_group FOREIGN KEY (group_id) REFERENCES t_event_group (id) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_reg_user FOREIGN KEY (user_id) REFERENCES t_user (id) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_reg_reviewer FOREIGN KEY (review_by) REFERENCES t_user (id) ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='存储学生报名、审核状态、复核结果与参赛号';

-- 签到表：存储赛前检录签到记录
CREATE TABLE t_checkin (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT '签到ID',
  registration_id BIGINT NOT NULL COMMENT '一条报名一条签到',
  event_id BIGINT NOT NULL COMMENT '所属赛事',
  operator_id BIGINT NOT NULL COMMENT '裁判/管理员',
  checkin_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '核销时间',
  status TINYINT NOT NULL DEFAULT 1 COMMENT '0未签到 1已签到',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_checkin_registration (registration_id),
  KEY idx_checkin_event (event_id),
  KEY idx_checkin_operator (operator_id),
  CONSTRAINT fk_checkin_registration FOREIGN KEY (registration_id) REFERENCES t_registration (id) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_checkin_event FOREIGN KEY (event_id) REFERENCES t_event (id) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_checkin_operator FOREIGN KEY (operator_id) REFERENCES t_user (id) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='存储赛前检录签到记录';

-- 成绩表：存储路跑成绩、配速与排名
CREATE TABLE t_result (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT '成绩ID',
  registration_id BIGINT NOT NULL COMMENT '对应报名',
  event_id BIGINT NOT NULL COMMENT '所属赛事',
  gun_time INT NULL DEFAULT NULL COMMENT '单位秒',
  chip_time INT NULL DEFAULT NULL COMMENT '单位秒，排名依据',
  pace_seconds INT NULL DEFAULT NULL COMMENT '秒/公里',
  status TINYINT NOT NULL DEFAULT 0 COMMENT '0未完赛 1完赛 2弃赛',
  rank_overall INT NULL DEFAULT NULL COMMENT '赛事总排名',
  rank_group INT NULL DEFAULT NULL COMMENT '组别内排名',
  published TINYINT NOT NULL DEFAULT 0 COMMENT '1已公示 0未公示',
  operator_id BIGINT NULL DEFAULT NULL COMMENT '裁判/管理员',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_result_registration (registration_id),
  KEY idx_result_event_status (event_id, status),
  KEY idx_result_event_chip (event_id, chip_time),
  KEY idx_result_operator (operator_id),
  CONSTRAINT fk_result_registration FOREIGN KEY (registration_id) REFERENCES t_registration (id) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_result_event FOREIGN KEY (event_id) REFERENCES t_event (id) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_result_operator FOREIGN KEY (operator_id) REFERENCES t_user (id) ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='存储路跑成绩、配速与排名';

-- 运动会项目表：存储径赛/田赛项目与晋级名额
CREATE TABLE t_meet_item (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT '项目ID',
  event_id BIGINT NOT NULL COMMENT '所属运动会',
  name VARCHAR(64) NOT NULL COMMENT '项目名称',
  type TINYINT NOT NULL DEFAULT 0 COMMENT '0径赛 1田赛',
  distance_or_spec VARCHAR(64) NULL DEFAULT NULL COMMENT '距离或规格说明',
  gender_scope VARCHAR(16) NULL DEFAULT NULL COMMENT '性别范围',
  top_n INT NOT NULL DEFAULT 3 COMMENT '晋级/获奖名额',
  by_best_score TINYINT NOT NULL DEFAULT 1 COMMENT '1按最优成绩 0按名次',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_meet_item_event (event_id),
  CONSTRAINT fk_meet_item_event FOREIGN KEY (event_id) REFERENCES t_event (id) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='存储运动会比赛项目';

-- 运动会赛程表：存储编排、参赛人与成绩录入结果
CREATE TABLE t_meet_schedule (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT '赛程ID',
  event_id BIGINT NOT NULL COMMENT '所属运动会',
  item_id BIGINT NOT NULL COMMENT '比赛项目',
  round_no INT NOT NULL DEFAULT 0 COMMENT '轮次',
  heat INT NOT NULL DEFAULT 1 COMMENT '组次',
  lane INT NULL DEFAULT NULL COMMENT '道次',
  place VARCHAR(64) NULL DEFAULT NULL COMMENT '场地',
  start_time DATETIME NULL DEFAULT NULL COMMENT '开始时间',
  status TINYINT NOT NULL DEFAULT 1 COMMENT '1启用 0停用',
  user_id BIGINT NULL DEFAULT NULL COMMENT '参赛学生',
  result_status TINYINT NOT NULL DEFAULT 0 COMMENT '0未录成绩 1已录成绩',
  raw_score DECIMAL(10,2) NULL DEFAULT NULL COMMENT '原始成绩',
  converted_score DECIMAL(10,2) NULL DEFAULT NULL COMMENT '换算后成绩',
  score_text VARCHAR(32) NULL DEFAULT NULL COMMENT '成绩展示文本',
  `rank` INT NULL DEFAULT NULL COMMENT '名次',
  record_broken TINYINT NOT NULL DEFAULT 0 COMMENT '1破纪录',
  has_result TINYINT NOT NULL DEFAULT 0 COMMENT '1已录入成绩',
  remark VARCHAR(255) NULL DEFAULT NULL COMMENT '备注',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_schedule_event (event_id),
  KEY idx_schedule_item (item_id),
  KEY idx_schedule_user (user_id),
  CONSTRAINT fk_schedule_event FOREIGN KEY (event_id) REFERENCES t_event (id) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_schedule_item FOREIGN KEY (item_id) REFERENCES t_meet_item (id) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_schedule_user FOREIGN KEY (user_id) REFERENCES t_user (id) ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='存储运动会赛程编排与成绩';

-- 运动会晋级表：存储系统生成或导入的晋级名单
CREATE TABLE t_meet_advancement (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT '晋级记录ID',
  event_id BIGINT NOT NULL COMMENT '所属运动会',
  item_id BIGINT NOT NULL COMMENT '比赛项目',
  user_id BIGINT NOT NULL COMMENT '晋级学生',
  from_heat INT NULL DEFAULT NULL COMMENT '来源组次',
  `rank` INT NULL DEFAULT NULL COMMENT '来源名次',
  score VARCHAR(32) NULL DEFAULT NULL COMMENT '来源成绩',
  source TINYINT NOT NULL DEFAULT 0 COMMENT '0系统生成 1导入',
  real_name VARCHAR(32) NULL DEFAULT NULL COMMENT '姓名快照',
  student_no VARCHAR(32) NULL DEFAULT NULL COMMENT '学号快照',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (id),
  KEY idx_adv_event_item (event_id, item_id),
  CONSTRAINT fk_adv_event FOREIGN KEY (event_id) REFERENCES t_event (id) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_adv_item FOREIGN KEY (item_id) REFERENCES t_meet_item (id) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_adv_user FOREIGN KEY (user_id) REFERENCES t_user (id) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='存储运动会晋级名单';

-- 阳光长跑任务表
CREATE TABLE t_run_task (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT '任务ID',
  term VARCHAR(16) NOT NULL COMMENT '学期，如 2026-2027-1',
  name VARCHAR(100) NOT NULL COMMENT '任务名称',
  start_date DATE NOT NULL COMMENT '开始日期',
  end_date DATE NOT NULL COMMENT '结束日期',
  required_times INT NOT NULL DEFAULT 1 COMMENT '要求完成次数',
  min_distance_m INT NOT NULL DEFAULT 0 COMMENT '单次最小里程（米）',
  max_distance_m INT NOT NULL DEFAULT 0 COMMENT '单次最大里程（米）',
  pace_min_s INT NOT NULL DEFAULT 0 COMMENT '配速下限（秒/公里）',
  pace_max_s INT NOT NULL DEFAULT 0 COMMENT '配速上限（秒/公里）',
  status TINYINT NOT NULL DEFAULT 1 COMMENT '1启用 0停用',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_run_task_term (term),
  KEY idx_run_task_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='存储阳光长跑任务配置';

-- 阳光长跑路线表
CREATE TABLE t_run_route (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT '路线ID',
  name VARCHAR(64) NOT NULL COMMENT '路线名称',
  distance_m INT NOT NULL DEFAULT 0 COMMENT '路线里程（米）',
  status TINYINT NOT NULL DEFAULT 1 COMMENT '1启用 0停用',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='存储阳光长跑路线';

-- 阳光长跑打卡点表
CREATE TABLE t_run_checkpoint (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT '打卡点ID',
  route_id BIGINT NOT NULL COMMENT '所属路线',
  seq INT NOT NULL COMMENT '顺序号',
  name VARCHAR(64) NOT NULL COMMENT '打卡点名称',
  longitude DECIMAL(10,6) NOT NULL COMMENT '经度',
  latitude DECIMAL(10,6) NOT NULL COMMENT '纬度',
  status TINYINT NOT NULL DEFAULT 1 COMMENT '1启用 0停用',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_checkpoint_route_seq (route_id, seq),
  CONSTRAINT fk_checkpoint_route FOREIGN KEY (route_id) REFERENCES t_run_route (id) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='存储阳光长跑路线打卡点';

-- 阳光长跑记录表：存储学生提交记录、异常检测与审核结果
CREATE TABLE t_run_record (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT '跑步记录ID',
  user_id BIGINT NOT NULL COMMENT '提交学生',
  task_id BIGINT NOT NULL COMMENT '所属任务',
  route_id BIGINT NOT NULL COMMENT '所选路线',
  start_time DATETIME NOT NULL COMMENT '开始时间',
  end_time DATETIME NOT NULL COMMENT '结束时间',
  run_date DATE NOT NULL COMMENT '记录日期',
  distance_m INT NOT NULL COMMENT '本次里程（米）',
  duration_seconds INT NOT NULL COMMENT '本次用时（秒）',
  avg_pace_s INT NULL DEFAULT NULL COMMENT '平均配速（秒/公里）',
  status TINYINT NOT NULL DEFAULT 0 COMMENT '0待审核 1已通过 2已驳回 3异常',
  reject_reason VARCHAR(255) NULL DEFAULT NULL COMMENT '驳回原因',
  remark VARCHAR(255) NULL DEFAULT NULL COMMENT '备注/异常说明',
  anomaly_type TINYINT NOT NULL DEFAULT 0 COMMENT '0无 1配速 2打卡点 3里程 4时间窗',
  anomaly_detail VARCHAR(255) NULL DEFAULT NULL COMMENT '异常详情',
  checkpoint_seq VARCHAR(64) NULL DEFAULT NULL COMMENT '路线要求顺序号',
  checkpoint_ids VARCHAR(255) NULL DEFAULT NULL COMMENT '提交打卡点ID',
  audit_by BIGINT NULL DEFAULT NULL COMMENT '审核管理员',
  audit_time DATETIME NULL DEFAULT NULL COMMENT '审核时间',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_run_user_date (user_id, run_date),
  KEY idx_run_task (task_id),
  KEY idx_run_route (route_id),
  KEY idx_run_status (status),
  KEY idx_run_auditor (audit_by),
  CONSTRAINT fk_run_user FOREIGN KEY (user_id) REFERENCES t_user (id) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_run_task FOREIGN KEY (task_id) REFERENCES t_run_task (id) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_run_route FOREIGN KEY (route_id) REFERENCES t_run_route (id) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_run_auditor FOREIGN KEY (audit_by) REFERENCES t_user (id) ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='存储阳光长跑提交记录与审核结果';

-- 长跑异常表：异常记录检测结果与处理
CREATE TABLE t_run_anomaly (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT '异常ID',
  record_id BIGINT NOT NULL COMMENT '关联跑步记录',
  user_id BIGINT NOT NULL COMMENT '提交学生',
  anomaly_type TINYINT NOT NULL COMMENT '1配速 2打卡点 3里程 4时间窗',
  detail VARCHAR(255) NULL DEFAULT NULL COMMENT '异常说明',
  status TINYINT NOT NULL DEFAULT 0 COMMENT '0待处理 1已判定无效 2已恢复待审核',
  run_date DATE NULL DEFAULT NULL COMMENT '记录日期',
  handled_at DATETIME NULL DEFAULT NULL COMMENT '处理时间',
  handler_id BIGINT NULL DEFAULT NULL COMMENT '处理管理员',
  handle_remark VARCHAR(255) NULL DEFAULT NULL COMMENT '处理备注',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (id),
  KEY idx_anomaly_record (record_id),
  KEY idx_anomaly_status (status),
  CONSTRAINT fk_anomaly_record FOREIGN KEY (record_id) REFERENCES t_run_record (id) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_anomaly_user FOREIGN KEY (user_id) REFERENCES t_user (id) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_anomaly_handler FOREIGN KEY (handler_id) REFERENCES t_user (id) ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='存储长跑异常检测与处理结果';

-- 体测项目表
CREATE TABLE t_fitness_project (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT '体测项目ID',
  name VARCHAR(32) NOT NULL COMMENT '项目名称，如 1000米',
  unit VARCHAR(16) NOT NULL COMMENT '单位：秒/厘米/个',
  weight DECIMAL(5,2) NOT NULL DEFAULT 1.00 COMMENT '总评权重',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_fitness_project_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='存储体测项目';

-- 体测评分标准表
CREATE TABLE t_fitness_standard (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT '标准ID',
  project_id BIGINT NOT NULL COMMENT '体测项目',
  gender TINYINT NOT NULL DEFAULT 0 COMMENT '0不限 1男 2女',
  threshold_min DECIMAL(8,2) NOT NULL COMMENT '区间下限（含）',
  threshold_max DECIMAL(8,2) NOT NULL COMMENT '区间上限（含）',
  score DECIMAL(5,1) NOT NULL COMMENT '得分 0-100',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_standard_project_gender (project_id, gender),
  CONSTRAINT fk_standard_project FOREIGN KEY (project_id) REFERENCES t_fitness_project (id) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='存储体测评分标准';

-- 体测成绩表：存储学生体测项目成绩、等级与状态
CREATE TABLE t_fitness_record (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT '体测记录ID',
  user_id BIGINT NOT NULL COMMENT '学生',
  project_id BIGINT NOT NULL COMMENT '体测项目',
  term VARCHAR(16) NOT NULL COMMENT '学期',
  raw_value DECIMAL(8,2) NOT NULL COMMENT '测试原始值',
  score DECIMAL(5,1) NULL DEFAULT NULL COMMENT '折算分数',
  grade VARCHAR(16) NULL DEFAULT NULL COMMENT '优秀/良好/及格/不及格',
  status TINYINT NOT NULL DEFAULT 1 COMMENT '1通过 2需补测 3作废/免测',
  recorder_id BIGINT NULL DEFAULT NULL COMMENT '录入人',
  test_date DATE NOT NULL COMMENT '测试日期',
  batch_no VARCHAR(32) NULL DEFAULT NULL COMMENT '批量导入批次',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_fitness_user_project_term (user_id, project_id, term),
  KEY idx_fitness_project (project_id),
  KEY idx_fitness_term (term),
  KEY idx_fitness_date (test_date),
  CONSTRAINT fk_fitness_user FOREIGN KEY (user_id) REFERENCES t_user (id) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_fitness_project FOREIGN KEY (project_id) REFERENCES t_fitness_project (id) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_fitness_recorder FOREIGN KEY (recorder_id) REFERENCES t_user (id) ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='存储学生体测项目成绩与状态';

-- 补测资格表
CREATE TABLE t_fitness_eligibility (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT '资格记录ID',
  user_id BIGINT NOT NULL COMMENT '学生',
  term VARCHAR(16) NOT NULL COMMENT '学期',
  reason VARCHAR(255) NULL DEFAULT NULL COMMENT '补测原因',
  status TINYINT NOT NULL DEFAULT 1 COMMENT '0未申请 1待审核 2已通过 3已驳回',
  reviewer_id BIGINT NULL DEFAULT NULL COMMENT '审核管理员',
  review_remark VARCHAR(255) NULL DEFAULT NULL COMMENT '审核备注',
  reviewed_at DATETIME NULL DEFAULT NULL COMMENT '审核时间',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_eligibility_user_term (user_id, term),
  KEY idx_eligibility_status (status),
  CONSTRAINT fk_eligibility_user FOREIGN KEY (user_id) REFERENCES t_user (id) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_eligibility_reviewer FOREIGN KEY (reviewer_id) REFERENCES t_user (id) ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='存储体测补测资格与审核结果';

-- 公告表：存储赛事与平台公告
CREATE TABLE t_notice (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT '公告ID',
  title VARCHAR(128) NOT NULL COMMENT '公告标题',
  content TEXT NOT NULL COMMENT '公告正文',
  scope TINYINT NOT NULL DEFAULT 0 COMMENT '0全校 1指定学院',
  college_ids VARCHAR(255) NULL DEFAULT NULL COMMENT '指定学院ID，逗号分隔',
  publisher_id BIGINT NOT NULL COMMENT '发布管理员',
  status TINYINT NOT NULL DEFAULT 0 COMMENT '0草稿 1已发布',
  publish_time DATETIME NULL DEFAULT NULL COMMENT '发布时间',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_notice_status_time (status, publish_time),
  KEY idx_notice_publisher (publisher_id),
  CONSTRAINT fk_notice_publisher FOREIGN KEY (publisher_id) REFERENCES t_user (id) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='存储赛事与平台公告';

-- 反馈表：存储学生反馈与管理员回复
CREATE TABLE t_feedback (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT '反馈ID',
  event_id BIGINT NULL DEFAULT NULL COMMENT '关联运动会',
  user_id BIGINT NOT NULL COMMENT '提交学生',
  content VARCHAR(500) NOT NULL COMMENT '反馈正文',
  contact VARCHAR(64) NULL DEFAULT NULL COMMENT '手机号/邮箱',
  status TINYINT NOT NULL DEFAULT 0 COMMENT '0待处理 1已回复 2已关闭',
  reply TEXT NULL DEFAULT NULL COMMENT '管理员回复',
  handler_id BIGINT NULL DEFAULT NULL COMMENT '处理管理员',
  reply_time DATETIME NULL DEFAULT NULL COMMENT '回复时间',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_feedback_event (event_id),
  KEY idx_feedback_status (status),
  KEY idx_feedback_user (user_id),
  KEY idx_feedback_handler (handler_id),
  CONSTRAINT fk_feedback_event FOREIGN KEY (event_id) REFERENCES t_event (id) ON DELETE SET NULL ON UPDATE CASCADE,
  CONSTRAINT fk_feedback_user FOREIGN KEY (user_id) REFERENCES t_user (id) ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_feedback_handler FOREIGN KEY (handler_id) REFERENCES t_user (id) ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='存储学生反馈与管理员回复';

-- 问卷表：存储调查问卷基本信息与题目
CREATE TABLE t_survey (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT '问卷ID',
  title VARCHAR(128) NOT NULL COMMENT '问卷标题',
  description VARCHAR(500) NULL DEFAULT NULL COMMENT '问卷说明',
  questions JSON NULL COMMENT '题目数组：[{id,title,type,options}]',
  status TINYINT NOT NULL DEFAULT 0 COMMENT '0草稿 1进行中 2已结束',
  start_time DATETIME NULL DEFAULT NULL COMMENT '开始时间',
  end_time DATETIME NULL DEFAULT NULL COMMENT '结束时间',
  create_by BIGINT NOT NULL COMMENT '创建管理员',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_survey_status (status),
  KEY idx_survey_creator (create_by),
  CONSTRAINT fk_survey_creator FOREIGN KEY (create_by) REFERENCES t_user (id) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='存储调查问卷基本信息与题目';

-- 问卷答案表：存储学生问卷作答结果
CREATE TABLE t_survey_answer (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT '答案ID',
  survey_id BIGINT NOT NULL COMMENT '所属问卷',
  user_id BIGINT NOT NULL COMMENT '作答学生',
  answers JSON NOT NULL COMMENT '题目-选项 JSON',
  submit_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '提交时间',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_answer_survey_user (survey_id, user_id),
  KEY idx_answer_survey (survey_id),
  KEY idx_answer_user (user_id),
  CONSTRAINT fk_answer_survey FOREIGN KEY (survey_id) REFERENCES t_survey (id) ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_answer_user FOREIGN KEY (user_id) REFERENCES t_user (id) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='存储学生问卷作答结果';

-- 状态变更记录表：记录报名、赛事、检录、成绩等关键业务每次状态变更的操作人、时间与前后状态
CREATE TABLE t_status_log (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT '状态变更记录ID',
  biz_type VARCHAR(32) NOT NULL COMMENT '业务类型：REGISTRATION 报名 / EVENT 赛事 / CHECKIN 检录 / RESULT 成绩',
  biz_id BIGINT NOT NULL COMMENT '业务主键ID',
  from_status TINYINT NULL DEFAULT NULL COMMENT '变更前状态，新建时为 NULL',
  to_status TINYINT NOT NULL COMMENT '变更后状态',
  operator_id BIGINT NULL DEFAULT NULL COMMENT '操作人ID',
  reason VARCHAR(255) NULL DEFAULT NULL COMMENT '变更原因或说明',
  operate_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
  PRIMARY KEY (id),
  KEY idx_status_log_biz (biz_type, biz_id, operate_time),
  KEY idx_status_log_operator (operator_id),
  CONSTRAINT fk_status_log_operator FOREIGN KEY (operator_id) REFERENCES t_user (id) ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='记录关键业务状态变更的操作人、时间与前后状态';

-- 联调状态快照表：后端 ApiStore 在数据库可用时自动建表并持久化整体 JSON 状态
CREATE TABLE t_api_state (
  id INT NOT NULL PRIMARY KEY COMMENT '固定为 1',
  payload LONGTEXT NOT NULL COMMENT 'data + sequences 的 JSON 快照',
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='ApiStore 联调状态持久化快照';

-- 上传文件元数据表：仅保存相对上传根目录的路径，磁盘文件由 FileServlet 受控读取
CREATE TABLE t_file (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT '文件ID',
  category VARCHAR(32) NOT NULL COMMENT '业务分类：avatar 头像 / cover 封面 / attachment 附件 / import 导入',
  owner_id BIGINT NOT NULL COMMENT '上传人ID',
  original_name VARCHAR(255) NOT NULL COMMENT '原始文件名',
  stored_name VARCHAR(128) NOT NULL COMMENT '服务端重命名后的文件名',
  relative_path VARCHAR(512) NOT NULL COMMENT '相对上传根目录的路径，如 demo/xxx.png',
  content_type VARCHAR(128) NULL DEFAULT NULL COMMENT 'MIME 类型',
  file_size BIGINT NOT NULL COMMENT '文件大小（字节）',
  biz_type VARCHAR(32) NULL DEFAULT NULL COMMENT '关联业务类型',
  biz_id BIGINT NULL DEFAULT NULL COMMENT '关联业务ID',
  status TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1 正常 0 已删除',
  upload_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '上传时间',
  PRIMARY KEY (id),
  KEY idx_file_owner (owner_id, upload_time),
  KEY idx_file_category (category),
  CONSTRAINT fk_file_owner FOREIGN KEY (owner_id) REFERENCES t_user (id) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='上传文件元数据表，仅保存相对路径';

-- ================= 初始数据 =================
INSERT INTO t_college (name, code, status) VALUES
('计算机学院', 'CS', 1),
('体育学院', 'PE', 1),
('商学院', 'BUS', 1),
('艺术设计学院', 'ART', 1),
('机电工程学院', 'ME', 1);

INSERT INTO t_major (college_id, name, code, status) VALUES
(1, '软件工程', 'SE', 1),
(1, '大数据技术', '510205', 1),
(1, '计算机网络技术', '510202', 1),
(2, '体育教育', 'PED', 1),
(3, '电子商务', '530701', 1);

-- 管理员/裁判/学生默认密码均为 123456（salt + SHA-256）
INSERT INTO t_user (username, password, salt, real_name, student_no, gender, college_id, major_id, class_name, phone, role, status) VALUES
('admin', '8f6857d517ac0cd6bdf1aec095c261d8d20f1811280643d200fa41d438b18f6e', 'adm1', '系统管理员', NULL, 0, NULL, NULL, NULL, '13800000001', 1, 1),
('referee', 'e861764c716215a03e620172392ebf1bd0714bafd650154f9c76328f7a50ccdd', 'ref1', '裁判员', NULL, 0, NULL, NULL, NULL, '13800000002', 2, 1),
('20250101', '27352fd5886d83c1ba189741167e0a22875558f9deb6acbbc3a43fc156bb827c', 's101', '张明', '20250101', 1, 1, 1, '软件2301', '13800138001', 0, 1),
('20250102', '88e48aff08dc0655f1906ff4c28827c0ce254a285ee65e57d6c02504d1c6cc46', 's102', '李华', '20250102', 1, 1, 1, '软件2301', '13800138002', 0, 1),
('20250103', '0b77b069f0fff9c3d0515296c8b37ef937cd94a8f6dc1bf8776a12cda4d2a1ea', 's103', '王芳', '20250103', 2, 1, 1, '软件2302', '13800138003', 0, 1),
('20250104', 'e144342f3bc6d63835aae76876dfd5fe5f787504eb6e61c1c2b23d56a37c26a3', 's104', '赵强', '20250104', 1, 2, 4, '体教2301', '13800138004', 0, 1);

INSERT INTO t_event (name, type, description, location, sign_start, sign_end, event_date, cover, status, create_by) VALUES
('2026 校园秋季路跑赛', 1, '5 公里 / 10 公里校园路跑', '校本部田径场', '2026-12-01 08:00:00', '2027-01-03 18:00:00', '2027-01-05', NULL, 1, 1),
('2026 校园田径运动会', 2, '田径运动会，含径赛与田赛项目', '校体育场', '2026-12-01 08:00:00', '2026-12-28 18:00:00', '2027-01-06', NULL, 1, 1),
('2026 秋季阳光长跑', 3, '校园阳光长跑达标活动', '校园环湖路线', '2026-11-01 08:00:00', '2027-01-15 18:00:00', '2027-01-15', NULL, 1, 1),
('2026 秋季体质健康测试', 4, '国家学生体质健康标准测试', '体质测试中心', '2026-12-01 08:00:00', '2026-12-31 18:00:00', '2026-12-20', NULL, 1, 1),
('2027 春季路跑赛（筹备）', 1, '春季路跑赛筹备中', '校本部田径场', '2027-02-20 08:00:00', '2027-03-20 18:00:00', '2027-03-28', NULL, 0, 1);

INSERT INTO t_event_group (event_id, name, distance_km, quota, signed_count, fee, gender_limit, status) VALUES
(1, '5公里大众组', 5.00, 100, 2, 20.00, 0, 1),
(1, '10公里挑战组', 10.00, 50, 1, 30.00, 0, 1),
(2, '田径甲组', 0.00, 80, 0, 0.00, 0, 1),
(3, '阳光长跑打卡组', 2.00, 500, 1, 0.00, 0, 1);

INSERT INTO t_registration (event_id, group_id, user_id, bib_no, emergency_name, emergency_phone, clothes_size, status, review_by, review_time, reject_reason, recheck_status, recheck_reason, create_time) VALUES
(1, 1, 3, '2026001', '张建国', '13900139001', 'L', 1, 1, '2026-12-02 09:00:00', NULL, 1, NULL, '2026-12-01 12:00:00'),
(1, 1, 4, '2026002', '李国庆', '13900139002', 'XL', 1, 1, '2026-12-02 09:05:00', NULL, 1, NULL, '2026-12-01 12:10:00'),
(1, 2, 5, '2026003', '王海', '13900139003', 'M', 0, NULL, NULL, NULL, 0, NULL, '2026-12-03 09:00:00'),
(1, 2, 6, '2026004', '赵山', '13900139004', 'L', 2, 1, '2026-12-03 10:00:00', '资格材料不完整', 0, NULL, '2026-12-03 09:30:00');

INSERT INTO t_checkin (registration_id, event_id, operator_id, checkin_time, status) VALUES
(1, 1, 2, '2027-01-05 08:10:00', 1);

INSERT INTO t_result (registration_id, event_id, gun_time, chip_time, pace_seconds, status, rank_overall, rank_group, published, operator_id) VALUES
(1, 1, 1810, 1800, 360, 1, 1, 1, 1, 2);

INSERT INTO t_meet_item (event_id, name, type, distance_or_spec, gender_scope, top_n, by_best_score) VALUES
(2, '男子100米', 0, '100m', '男', 2, 1),
(2, '男子跳远', 1, '跳远', '男', 2, 1);

INSERT INTO t_meet_schedule (event_id, item_id, round_no, heat, lane, place, start_time, status, user_id, result_status, raw_score, converted_score, score_text, `rank`, record_broken, has_result, remark) VALUES
(2, 1, 0, 1, 1, '田径场', '2027-01-06 09:00:00', 1, 3, 1, 12.30, 12.30, '0''12.30"', 1, 0, 1, ''),
(2, 1, 0, 1, 2, '田径场', '2027-01-06 09:00:00', 1, 4, 1, 12.80, 12.80, '0''12.80"', 2, 0, 1, ''),
(2, 2, 0, 1, 1, '沙坑', '2027-01-06 10:00:00', 1, 3, 1, 5.60, 5.60, '5.60米', 1, 0, 1, ''),
(2, 2, 0, 1, 2, '沙坑', '2027-01-06 10:00:00', 1, 4, 1, 5.20, 5.20, '5.20米', 2, 0, 1, '');

INSERT INTO t_meet_advancement (event_id, item_id, user_id, from_heat, `rank`, score, source, real_name, student_no) VALUES
(2, 1, 3, 1, 1, '0''12.30"', 0, '张明', '20250101'),
(2, 1, 4, 1, 2, '0''12.80"', 0, '李华', '20250102');

INSERT INTO t_run_task (term, name, start_date, end_date, required_times, min_distance_m, max_distance_m, pace_min_s, pace_max_s, status) VALUES
('2026-2027-1', '2026-2027 学年第一学期阳光长跑', '2026-11-01', '2027-01-15', 3, 1000, 5000, 180, 600, 1);

INSERT INTO t_run_route (name, distance_m, status) VALUES
('校园环湖路线', 2000, 1);

INSERT INTO t_run_checkpoint (route_id, seq, name, longitude, latitude, status) VALUES
(1, 1, '起跑点', 116.300100, 39.900100, 1),
(1, 2, '湖心桥', 116.302200, 39.901500, 1),
(1, 3, '终点', 116.300500, 39.900200, 1);

INSERT INTO t_run_record (user_id, task_id, route_id, start_time, end_time, run_date, distance_m, duration_seconds, avg_pace_s, status, reject_reason, remark, anomaly_type, anomaly_detail, checkpoint_seq, checkpoint_ids, audit_by, audit_time, create_time) VALUES
(3, 1, 1, '2026-12-10 07:00:00', '2026-12-10 07:15:00', '2026-12-10', 2000, 900, 450, 1, NULL, NULL, 0, NULL, '1,2,3', '1,2,3', 2, '2026-12-10 08:00:00', '2026-12-10 07:20:00'),
(4, 1, 1, '2026-12-12 07:10:00', '2026-12-12 07:27:00', '2026-12-12', 2000, 1020, 510, 0, NULL, NULL, 0, NULL, '1,2,3', '1,2,3', NULL, NULL, '2026-12-12 07:30:00'),
(5, 1, 1, '2026-12-13 06:30:00', '2026-12-13 06:33:00', '2026-12-13', 2000, 180, 90, 3, NULL, '平均配速 90 秒/公里超出允许范围 180 ~ 600 秒/公里', 1, '平均配速 90 秒/公里超出允许范围 180 ~ 600 秒/公里', '1,2,3', '1,2,3', NULL, NULL, '2026-12-13 06:40:00');

INSERT INTO t_run_anomaly (record_id, user_id, anomaly_type, detail, status, run_date, handled_at, handler_id, handle_remark) VALUES
(3, 5, 1, '平均配速 90 秒/公里超出允许范围 180 ~ 600 秒/公里', 0, '2026-12-13', NULL, NULL, NULL);

INSERT INTO t_fitness_project (name, unit, weight) VALUES
('1000米', '秒', 1.00),
('立定跳远', '厘米', 0.50);

INSERT INTO t_fitness_standard (project_id, gender, threshold_min, threshold_max, score) VALUES
(1, 1, 0.00, 230.00, 100.0),
(1, 1, 230.01, 250.00, 80.0),
(1, 1, 250.01, 270.00, 60.0),
(1, 1, 270.01, 600.00, 30.0),
(1, 2, 0.00, 240.00, 100.0),
(1, 2, 240.01, 260.00, 80.0),
(1, 2, 260.01, 280.00, 60.0),
(1, 2, 280.01, 600.00, 30.0),
(2, 1, 240.00, 300.00, 100.0),
(2, 1, 220.00, 239.99, 80.0),
(2, 1, 200.00, 219.99, 60.0),
(2, 1, 0.00, 199.99, 30.0),
(2, 2, 200.00, 260.00, 100.0),
(2, 2, 180.00, 199.99, 95.0),
(2, 2, 160.00, 179.99, 60.0),
(2, 2, 0.00, 159.99, 30.0);

INSERT INTO t_fitness_record (user_id, project_id, term, raw_value, score, grade, status, recorder_id, test_date, batch_no, create_time) VALUES
(3, 1, '2026-2027-1', 235.00, 80.0, '良好', 1, 2, '2026-12-08', 'B20261208', '2026-12-08 10:00:00'),
(4, 1, '2026-2027-1', 265.00, 60.0, '及格', 1, 2, '2026-12-08', 'B20261208', '2026-12-08 10:05:00'),
(5, 1, '2026-2027-1', 290.00, 30.0, '不及格', 2, 2, '2026-12-08', 'B20261208', '2026-12-08 10:10:00');

INSERT INTO t_fitness_eligibility (user_id, term, reason, status, reviewer_id, review_remark, reviewed_at) VALUES
(5, '2026-2027-1', '体测成绩不合格：1000米', 1, NULL, NULL, NULL);

INSERT INTO t_notice (title, content, scope, college_ids, publisher_id, status, publish_time) VALUES
('2026 校园秋季路跑赛报名通知', '请同学们在规定时间内完成报名。', 0, '', 1, 1, '2026-12-01 10:00:00'),
('阳光长跑冬季打卡规则', '每次跑步不少于 2 公里，配速需在合理范围，异常记录将由管理员审核。', 0, '', 1, 1, '2026-12-01 11:00:00'),
('2026 年体测安排', '体测时间为 12 月 20 日，请携带学生证按班级分批到场。', 0, '', 1, 1, '2026-12-05 08:00:00'),
('秋季运动会成绩公示', '秋季运动会成绩已公示，如有异议请在 3 日内反馈。', 0, '', 1, 1, '2026-11-05 16:00:00'),
('平台试运行公告', 'StartLine 校园体育综合服务平台进入试运行阶段，欢迎提出意见。', 0, '', 1, 0, NULL);

INSERT INTO t_feedback (event_id, user_id, content, contact, status, reply, handler_id, reply_time) VALUES
(2, 3, '检录时间能否提前？', '13800138001', 0, NULL, NULL, NULL),
(2, 4, '阳光长跑记录显示配速异常，怎么申诉？', '13800138002', 0, NULL, NULL, NULL),
(2, 5, '体测成绩什么时候可以查询？', '13800138003', 1, '体测成绩审核后即可在“查询体测成绩”中查看。', 1, '2026-12-13 09:00:00'),
(NULL, 3, '建议增加夜间跑步打卡点。', NULL, 0, NULL, NULL, NULL),
(NULL, 4, '签到页面能否显示未签到名单？', '13800138002', 1, '已记录，后续版本会优化检录名单展示。', 1, '2026-12-10 11:00:00');

INSERT INTO t_survey (title, description, questions, status, start_time, end_time, create_by) VALUES
('校园体育活动满意度调查', '感谢参与，问卷每人限提交一次。', '[{"id":1,"title":"你最喜欢的体育项目","type":"single","options":["路跑","篮球","游泳"]},{"id":2,"title":"对赛事组织的建议","type":"text","options":[]}]', 1, '2026-12-01 00:00:00', '2027-01-20 18:00:00', 1),
('阳光长跑打卡点设置意见征集', '征集学生对校园长跑打卡点位置的建议。', '[{"id":1,"title":"常用打卡点","type":"single","options":["东门","西门","图书馆","体育馆"]},{"id":2,"title":"建议","type":"text","options":[]}]', 1, '2026-12-05 00:00:00', '2026-12-20 23:59:59', 1),
('运动会项目设置调查', '2027 春季运动会项目设置调查。', '[{"id":1,"title":"希望增加的项目","type":"multiple","options":["跳高","铅球","4x100米接力","拔河"]}]', 0, NULL, NULL, 1),
('体测项目难度反馈', '了解学生对体测项目难度的感受。', '[{"id":1,"title":"最有难度的项目","type":"single","options":["1000米","立定跳远","引体向上"]}]', 2, '2026-11-01 00:00:00', '2026-11-30 23:59:59', 1),
('平台使用体验调查', 'StartLine 平台试运行体验调查。', '[{"id":1,"title":"整体满意度","type":"single","options":["非常满意","满意","一般","不满意"]}]', 1, '2026-12-10 00:00:00', '2027-01-10 23:59:59', 1);

INSERT INTO t_survey_answer (survey_id, user_id, answers, submit_time) VALUES
(1, 3, '{"1":"路跑","2":"希望增加夜间照明"}', '2026-12-05 10:00:00'),
(1, 4, '{"1":"篮球","2":"多设置补水点"}', '2026-12-05 10:05:00');

-- ================= 第 2 周补充初始数据（保证每表 ≥5 条，脚本可重复执行） =================
INSERT INTO t_event_group (event_id, name, distance_km, quota, signed_count, fee, gender_limit, status) VALUES
(2, '田径乙组', 0.00, 80, 0, 0.00, 0, 1),
(4, '体测测试组', 0.00, 200, 0, 0.00, 0, 1);

INSERT INTO t_registration (event_id, group_id, user_id, bib_no, emergency_name, emergency_phone, clothes_size, status, review_by, review_time, reject_reason, recheck_status, recheck_reason, create_time) VALUES
(2, 3, 3, '2026005', '张建国', '13900139005', 'L', 1, 1, '2026-12-02 10:00:00', NULL, 1, NULL, '2026-12-02 09:00:00'),
(2, 3, 4, '2026006', '李国庆', '13900139006', 'M', 1, 1, '2026-12-02 10:05:00', NULL, 1, NULL, '2026-12-02 09:10:00'),
(2, 3, 5, '2026007', '王海', '13900139007', 'S', 0, NULL, NULL, NULL, 0, NULL, '2026-12-02 09:20:00'),
(3, 4, 6, '2026008', '赵山', '13900139008', 'XL', 1, 1, '2026-12-06 09:00:00', NULL, 1, NULL, '2026-12-06 08:30:00');
UPDATE t_event_group SET signed_count = 3 WHERE id = 3;
UPDATE t_event_group SET signed_count = 1 WHERE id = 4;

INSERT INTO t_checkin (registration_id, event_id, operator_id, checkin_time, status) VALUES
(2, 1, 2, '2027-01-05 08:12:00', 1),
(5, 2, 2, '2027-01-06 08:40:00', 1),
(6, 2, 1, '2027-01-06 08:42:00', 1),
(8, 3, 2, '2027-01-15 08:00:00', 1);

INSERT INTO t_result (registration_id, event_id, gun_time, chip_time, pace_seconds, status, rank_overall, rank_group, published, operator_id) VALUES
(2, 1, 1900, 1880, 376, 1, 2, 1, 1, 2),
(5, 2, 1350, 1340, NULL, 1, 1, 1, 1, 2),
(6, 2, 1400, 1390, NULL, 1, 2, 2, 1, 1),
(8, 3, 600, 590, 295, 1, 1, 1, 1, 2);

INSERT INTO t_meet_item (event_id, name, type, distance_or_spec, gender_scope, top_n, by_best_score) VALUES
(2, '女子100米', 0, '100m', '女', 2, 1),
(2, '女子跳远', 1, '跳远', '女', 2, 1),
(2, '男子1500米', 0, '1500m', '男', 3, 1);

INSERT INTO t_meet_schedule (event_id, item_id, round_no, heat, lane, place, start_time, status, user_id, result_status, raw_score, converted_score, score_text, `rank`, record_broken, has_result, remark) VALUES
(2, 3, 0, 1, 1, '田径场', '2027-01-06 09:20:00', 1, 5, 1, 13.50, 13.50, '0''13.50"', 1, 0, 1, '');

INSERT INTO t_meet_advancement (event_id, item_id, user_id, from_heat, `rank`, score, source, real_name, student_no) VALUES
(2, 1, 5, 1, 3, '0''13.10"', 0, '王芳', '20250103'),
(2, 1, 6, 1, 4, '0''13.40"', 0, '赵强', '20250104'),
(2, 2, 5, 1, 1, '5.80米', 0, '王芳', '20250103');

INSERT INTO t_run_task (term, name, start_date, end_date, required_times, min_distance_m, max_distance_m, pace_min_s, pace_max_s, status) VALUES
('2026-2027-2', '2026-2027 学年第二学期阳光长跑', '2027-02-20', '2027-06-30', 4, 1500, 5000, 180, 600, 1),
('2025-2026-2', '2025-2026 学年第二学期阳光长跑', '2026-02-20', '2026-06-30', 4, 1500, 5000, 180, 600, 0),
('2026-2027-1', '冬季耐力提升任务', '2026-12-01', '2027-01-15', 5, 2000, 6000, 200, 600, 1),
('2027-2028-1', '2027-2028 学年第一学期阳光长跑', '2027-09-01', '2028-01-10', 3, 1000, 5000, 180, 600, 0);

INSERT INTO t_run_route (name, distance_m, status) VALUES
('图书馆环线', 1500, 1),
('东门健身步道', 1200, 1),
('西区操场环线', 1000, 1),
('教学楼环线', 1800, 0);

INSERT INTO t_run_checkpoint (route_id, seq, name, longitude, latitude, status) VALUES
(2, 1, '图书馆南门', 116.301000, 39.900500, 1),
(2, 2, '行政楼', 116.303000, 39.901000, 1),
(3, 1, '东门', 116.305000, 39.899000, 1),
(3, 2, '健身步道口', 116.306000, 39.900000, 1),
(4, 1, '西区操场', 116.297000, 39.898000, 1);

INSERT INTO t_run_record (user_id, task_id, route_id, start_time, end_time, run_date, distance_m, duration_seconds, avg_pace_s, status, reject_reason, remark, anomaly_type, anomaly_detail, checkpoint_seq, checkpoint_ids, audit_by, audit_time, create_time) VALUES
(3, 2, 2, '2026-12-14 07:00:00', '2026-12-14 07:12:00', '2026-12-14', 1500, 720, 480, 1, NULL, NULL, 0, NULL, '1,2', '1,2', 2, '2026-12-14 08:00:00', '2026-12-14 07:20:00'),
(4, 2, 3, '2026-12-15 06:40:00', '2026-12-15 06:55:00', '2026-12-15', 1200, 900, 750, 0, NULL, NULL, 0, NULL, '1,2', '1,2', NULL, NULL, '2026-12-15 07:00:00'),
(6, 3, 4, '2026-12-16 18:30:00', '2026-12-16 18:35:00', '2026-12-16', 1000, 300, 300, 3, NULL, '平均配速异常', 1, '平均配速 300 秒/公里低于允许范围 200 ~ 600 秒/公里', '1', '1', NULL, NULL, '2026-12-16 18:40:00');

INSERT INTO t_run_anomaly (record_id, user_id, anomaly_type, detail, status, run_date, handled_at, handler_id, handle_remark) VALUES
(4, 3, 2, '打卡点顺序异常：缺卡点 2', 0, '2026-12-14', NULL, NULL, NULL),
(5, 4, 1, '平均配速 750 秒/公里超出允许范围 180 ~ 600 秒/公里', 0, '2026-12-15', NULL, NULL, NULL),
(6, 6, 1, '平均配速异常', 0, '2026-12-16', NULL, NULL, NULL),
(2, 4, 3, '跑步里程 800 米低于任务最低要求 1500 米', 2, '2026-12-12', '2026-12-13 09:00:00', 1, '已核实恢复待审核');

INSERT INTO t_fitness_project (name, unit, weight) VALUES
('800米', '秒', 0.80),
('引体向上', '个', 0.30),
('仰卧起坐', '个/分钟', 0.30);

INSERT INTO t_fitness_record (user_id, project_id, term, raw_value, score, grade, status, recorder_id, test_date, batch_no, create_time) VALUES
(6, 3, '2026-2027-1', 240.00, 85.0, '良好', 1, 2, '2026-12-08', 'B20261208', '2026-12-08 10:15:00'),
(3, 2, '2026-2027-1', 260.00, 80.0, '良好', 1, 2, '2026-12-08', 'B20261208', '2026-12-08 10:20:00');

INSERT INTO t_fitness_eligibility (user_id, term, reason, status, reviewer_id, review_remark, reviewed_at) VALUES
(3, '2025-2026-2', '体测成绩不合格：1000米', 2, 2, '已参加补测并合格', '2026-06-20 10:00:00'),
(4, '2025-2026-2', '体测成绩不合格：立定跳远', 3, 1, '复核确认不符合补测条件', '2026-06-21 09:00:00'),
(6, '2026-2027-1', '体测成绩不合格：800米', 1, NULL, NULL, NULL),
(3, '2026-2027-1', '体测成绩不合格：立定跳远', 0, NULL, NULL, NULL);

INSERT INTO t_survey_answer (survey_id, user_id, answers, submit_time) VALUES
(1, 5, '{"1":"游泳","2":"增加夜间照明"}', '2026-12-05 10:10:00'),
(1, 6, '{"1":"篮球","2":"多设置饮水点"}', '2026-12-05 10:15:00'),
(2, 3, '{"1":"图书馆","2":"希望图书馆设打卡点"}', '2026-12-06 09:00:00');

-- 状态变更记录初始数据：与 t_registration / t_event 初始状态一致，供演示状态链核对
INSERT INTO t_status_log (biz_type, biz_id, from_status, to_status, operator_id, reason, operate_time) VALUES
('REGISTRATION', 1, NULL, 0, 3, '学生提交报名', '2026-12-01 12:00:00'),
('REGISTRATION', 1, 0, 1, 1, '审核通过且资格复核通过', '2026-12-02 09:00:00'),
('REGISTRATION', 2, NULL, 0, 4, '学生提交报名', '2026-12-01 12:10:00'),
('REGISTRATION', 2, 0, 1, 1, '审核通过且资格复核通过', '2026-12-02 09:05:00'),
('REGISTRATION', 3, NULL, 0, 5, '学生提交报名', '2026-12-03 09:00:00'),
('REGISTRATION', 4, NULL, 0, 6, '学生提交报名', '2026-12-03 09:30:00'),
('REGISTRATION', 4, 0, 2, 1, '审核驳回：资格材料不完整', '2026-12-03 10:00:00'),
('EVENT', 1, 0, 1, 1, '发布赛事', '2026-11-28 10:00:00');

-- 上传文件初始数据：相对路径对应 uploads/demo/ 下的示例文件，上传→预览→下载→删除可直接演示
INSERT INTO t_file (category, owner_id, original_name, stored_name, relative_path, content_type, file_size, biz_type, biz_id, upload_time) VALUES
('cover', 1, '校园跑步路线图.png', 'startline-route.png', 'demo/startline-route.png', 'image/png', 348, 'EVENT', 1, '2026-12-28 09:10:00'),
('cover', 1, '校园路跑赛事海报.png', 'event-poster.png', 'demo/event-poster.png', 'image/png', 282, 'EVENT', 1, '2026-12-28 09:15:00'),
('attachment', 1, '检录签到流程图.png', 'checkin-guide.png', 'demo/checkin-guide.png', 'image/png', 315, 'CHECKIN', 1, '2026-12-28 10:20:00'),
('attachment', 1, '报名须知.pdf', 'registration-notice.pdf', 'demo/registration-notice.pdf', 'application/pdf', 708, 'REGISTRATION', 1, '2026-12-28 11:00:00'),
('attachment', 3, '成绩单示例.pdf', 'score-sample.pdf', 'demo/score-sample.pdf', 'application/pdf', 703, 'RESULT', 1, '2026-12-28 14:30:00');

-- ================= 赛事中心扩充数据：16 场赛事（4 类各 4 场）、每场 4 个组别共 64 个组别 =================
UPDATE t_event SET description = '设 5 公里大众体验跑与 10 公里挑战跑，面向全校在读学生及教职员工，按性别与距离分组；采用电子计时芯片，完赛发放纪念奖牌与成绩证书。' WHERE id = 1;
UPDATE t_event SET description = '含 100 米、200 米、1500 米、4×100 米接力、跳远与铅球等径赛田赛项目，按年级分甲、乙两组并按性别设项，录取前八名并公示成绩。' WHERE id = 2;
UPDATE t_event SET description = '学期阳光长跑达标活动，单次不少于 2 公里、配速 3~10 分钟/公里，需依次通过环湖路线 3 个打卡点，累计完成规定次数后认定达标。' WHERE id = 3;
UPDATE t_event SET description = '按《国家学生体质健康标准》组织全校学生测试，含肺活量、50 米跑、1000/800 米、立定跳远、坐位体前屈及力量项目，按班级分批预约。', sign_end = '2026-12-18 18:00:00', status = 2 WHERE id = 4;
UPDATE t_event SET description = '春季校园路跑赛筹备中，计划设 5 公里健康跑、10 公里竞速跑与师生混合接力组，具体赛道及名额以正式发布公告为准。' WHERE id = 5;

INSERT INTO t_event (name, type, description, location, sign_start, sign_end, event_date, cover, status, create_by) VALUES
('2026 冬季校园迷你马拉松', 1, '设 3 公里体验跑与 8 公里竞速跑，面向全校在读学生及教职工，按性别与参赛身份分组；赛道途经图书馆、环湖步道与东门广场，完赛发放纪念奖牌。', '校本部环湖赛道', '2026-12-10 08:00:00', '2027-01-08 18:00:00', '2027-01-10', NULL, 1, 1),
('2027 迎新 5 公里健康跑', 1, '面向 2026 级新生的 5 公里健康跑，不设竞速排名，分男子组、女子组与班级团体组；完赛可认定本学期阳光长跑打卡一次。', '东校区田径场', '2026-12-15 08:00:00', '2027-01-16 18:00:00', '2027-01-18', NULL, 1, 1),
('2026 冬季趣味运动会', 2, '以学院为单位组队参赛，设拔河、集体跳绳、8×50 米迎面接力与趣味障碍赛，每队限报 20 人，强调团队协作与全员参与。', '校体育馆及南侧操场', '2026-12-05 08:00:00', '2026-12-23 18:00:00', '2026-12-26', NULL, 2, 1),
('2026 校园定向越野挑战赛', 2, '按地图依次完成校园内 8 个打卡点，设个人短距离组（3 公里）与团队积分组（5 公里），以打卡顺序与用时判定名次，考验识图与路线规划能力。', '校本部及东侧绿地', '2026-11-20 08:00:00', '2026-12-15 18:00:00', '2026-12-19', NULL, 2, 1),
('2027 院系篮球与排球联赛', 2, '以学院为单位组队，设男子篮球与女子排球两个分项，小组单循环积分后前两名晋级淘汰赛，决出冠亚季军并评选最佳球员。', '室内篮球馆 / 排球场', '2026-12-20 08:00:00', '2027-01-09 18:00:00', '2027-01-12', NULL, 1, 1),
('2026 冬季晨跑打卡活动', 3, '连续 4 周晨跑打卡，单次不少于 1.5 公里且须在 07:30 前完成打卡点扫码，全勤同学授予“晨跑达人”电子证书。', '东校区田径场', '2026-12-01 06:00:00', '2027-01-08 18:00:00', '2027-01-09', NULL, 1, 1),
('迎新年 10 公里长跑达标赛', 3, '以班级为组织单位的阳光长跑达标赛，设 5 公里基础组与 10 公里提高组，配速须控制在 3~10 分钟/公里，成绩计入学期阳光长跑记录。', '校本部田径场及环湖路', '2026-12-18 08:00:00', '2027-01-12 18:00:00', '2027-01-14', NULL, 1, 1),
('2027 春季阳光长跑打卡计划', 3, '春季学期常态化长跑达标活动，单次打卡不少于 2 公里、配速 3~10 分钟/公里，累计完成 12 次且总里程不低于 30 公里认定为达标。', '校园环湖及操场路线', '2027-02-25 08:00:00', '2027-06-20 18:00:00', '2027-06-25', NULL, 0, 1),
('2026 秋季体质健康测试补测', 4, '面向体测未达标或缺测学生的统一补测，含耐力跑、立定跳远、坐位体前屈及力量项目，按《国家学生体质健康标准》重新计分并更新档案。', '体质测试中心', '2026-12-15 08:00:00', '2027-01-05 18:00:00', '2027-01-07', NULL, 1, 1),
('2027 春季学生体质健康复测', 4, '春季学期全校体质健康复测，按性别与年级分批预约，含肺活量、50 米跑、耐力跑及力量项目，成绩同步至个人体测档案。', '体质测试中心 / 田径场', '2027-03-01 08:00:00', '2027-04-10 18:00:00', '2027-04-15', NULL, 0, 1),
('2027 春季体质健康达标赛', 4, '面向全校学生的春季体质健康达标与评优活动，按《国家学生体质健康标准》分性别计分，成绩优秀者颁发达标证书。', '体质测试中心', '2027-03-05 08:00:00', '2027-04-20 18:00:00', '2027-04-25', NULL, 0, 1);

UPDATE t_event_group SET name = '5公里大众组（在校学生及教职工）' WHERE id = 1;
UPDATE t_event_group SET name = '10公里挑战组（在校学生）' WHERE id = 2;
UPDATE t_event_group SET name = '田径甲组（1-2年级在校生）' WHERE id = 3;
UPDATE t_event_group SET name = '阳光长跑打卡组（2公里·全体在校生）' WHERE id = 4;
UPDATE t_event_group SET name = '田径乙组（3-4年级在校生）' WHERE id = 5;
UPDATE t_event_group SET name = '全体学生体测组（按班级分批）' WHERE id = 6;

INSERT INTO t_event_group (event_id, name, distance_km, quota, signed_count, fee, gender_limit, status) VALUES
(1, '5公里男子竞速组（在校学生）', 5.00, 60, 0, 20.00, 1, 1),
(1, '5公里女子竞速组（在校学生）', 5.00, 60, 0, 20.00, 2, 1),
(2, '男子径赛甲组（100米/200米/1500米）', 0.00, 60, 0, 0.00, 1, 1),
(2, '女子径赛甲组（100米/200米/800米）', 0.00, 60, 0, 0.00, 2, 1),
(3, '男子达标组（3公里·配速3~10分/公里）', 3.00, 200, 0, 0.00, 1, 1),
(3, '女子达标组（3公里·配速3~10分/公里）', 3.00, 200, 0, 0.00, 2, 1),
(3, '教职员工健康跑组（2公里）', 2.00, 100, 0, 0.00, 0, 1),
(4, '男子体测组（1000米及力量项目）', 0.00, 150, 0, 0.00, 1, 1),
(4, '女子体测组（800米及力量项目）', 0.00, 150, 0, 0.00, 2, 1),
(4, '补测与缓测专项组（需提交申请）', 0.00, 60, 0, 0.00, 0, 1),
(5, '5公里健康跑组（在校学生）', 5.00, 120, 0, 15.00, 0, 1),
(5, '10公里竞速组（在校学生）', 10.00, 80, 0, 25.00, 0, 1),
(5, '女子5公里专属组（在校学生）', 5.00, 60, 0, 15.00, 2, 1),
(5, '师生混合接力组（每队4人）', 5.00, 40, 0, 0.00, 0, 1),
(6, '3公里体验跑组（全体在校生）', 3.00, 150, 0, 0.00, 0, 1),
(6, '8公里男子竞速组（在校学生）', 8.00, 80, 0, 20.00, 1, 1),
(6, '8公里女子竞速组（在校学生）', 8.00, 80, 0, 20.00, 2, 1),
(6, '教职员工3公里健康组', 3.00, 60, 0, 0.00, 0, 1),
(7, '2026级男子新生组（5公里）', 5.00, 120, 0, 0.00, 1, 1),
(7, '2026级女子新生组（5公里）', 5.00, 120, 0, 0.00, 2, 1),
(7, '班级团体组（5公里·每班限20人）', 5.00, 200, 0, 0.00, 0, 1),
(7, '高年级陪跑志愿者组（5公里）', 5.00, 60, 0, 0.00, 0, 1),
(8, '学院拔河队（每队限20人）', 0.00, 160, 0, 0.00, 0, 1),
(8, '集体跳绳组（每队12人）', 0.00, 120, 0, 0.00, 0, 1),
(8, '8×50米迎面接力组（男女混合）', 0.00, 120, 0, 0.00, 0, 1),
(8, '趣味障碍赛个人组（不限性别）', 0.00, 80, 0, 0.00, 0, 1),
(9, '个人短距离男子组（3公里·8打卡点）', 3.00, 60, 0, 10.00, 1, 1),
(9, '个人短距离女子组（3公里·8打卡点）', 3.00, 60, 0, 10.00, 2, 1),
(9, '团队积分组（5公里·每组3人）', 5.00, 90, 0, 15.00, 0, 1),
(9, '教职员工体验组（3公里）', 3.00, 40, 0, 0.00, 0, 1),
(10, '男子篮球学院代表队（每队12人）', 0.00, 120, 0, 0.00, 1, 1),
(10, '女子排球学院代表队（每队12人）', 0.00, 120, 0, 0.00, 2, 1),
(10, '篮球裁判与志愿者组', 0.00, 40, 0, 0.00, 0, 1),
(10, '排球裁判与志愿者组', 0.00, 40, 0, 0.00, 0, 1),
(11, '晨跑男子全勤组（1.5公里以上）', 1.50, 150, 0, 0.00, 1, 1),
(11, '晨跑女子全勤组（1.5公里以上）', 1.50, 150, 0, 0.00, 2, 1),
(11, '教职员工晨跑组（1.5公里以上）', 1.50, 60, 0, 0.00, 0, 1),
(11, '班级团体晨跑组（限20人）', 1.50, 200, 0, 0.00, 0, 1),
(12, '5公里基础达标组（在校学生）', 5.00, 180, 0, 0.00, 0, 1),
(12, '10公里提高男子组（配速3~10分/公里）', 10.00, 100, 0, 0.00, 1, 1),
(12, '10公里提高女子组（配速3~10分/公里）', 10.00, 100, 0, 0.00, 2, 1),
(12, '班级接力达标组（每班限10人）', 10.00, 120, 0, 0.00, 0, 1),
(13, '常规打卡组（2公里·全体在校生）', 2.00, 400, 0, 0.00, 0, 1),
(13, '男子进阶达标组（3公里）', 3.00, 150, 0, 0.00, 1, 1),
(13, '女子进阶达标组（3公里）', 3.00, 150, 0, 0.00, 2, 1),
(13, '教职员工健康打卡组（2公里）', 2.00, 80, 0, 0.00, 0, 1),
(14, '男子补测组（1000米及力量项目）', 0.00, 100, 0, 0.00, 1, 1),
(14, '女子补测组（800米及力量项目）', 0.00, 100, 0, 0.00, 2, 1),
(14, '缺测专项补测组（需学院审核）', 0.00, 80, 0, 0.00, 0, 1),
(14, '缓测申请组（因伤病缓测）', 0.00, 40, 0, 0.00, 0, 1),
(15, '一年级复测组（全体在校生）', 0.00, 200, 0, 0.00, 0, 1),
(15, '二年级复测组（全体在校生）', 0.00, 200, 0, 0.00, 0, 1),
(15, '三四年级复测组（全体在校生）', 0.00, 200, 0, 0.00, 0, 1),
(15, '研究生复测组（全体在校研究生）', 0.00, 120, 0, 0.00, 0, 1),
(16, '男子达标评优组（按国家标准计分）', 0.00, 150, 0, 0.00, 1, 1),
(16, '女子达标评优组（按国家标准计分）', 0.00, 150, 0, 0.00, 2, 1),
(16, '耐力项目专项组（中长跑）', 0.00, 100, 0, 0.00, 0, 1),
(16, '力量与柔韧专项组（跳远/体前屈）', 0.00, 100, 0, 0.00, 0, 1);

-- ================= 赛事中心扩充赛事的演示报名数据（供检录签到、报名审核演示） =================
INSERT INTO t_registration (event_id, group_id, user_id, bib_no, emergency_name, emergency_phone, clothes_size, status, review_by, review_time, reject_reason, recheck_status, recheck_reason, create_time) VALUES
(6, 21, 3, '2026009', '张建国', '13900139009', 'M', 1, 1, '2026-12-30 09:00:00', NULL, 1, NULL, '2026-12-29 10:00:00'),
(6, 22, 4, '2026010', '李国庆', '13900139010', 'L', 1, 1, '2026-12-30 09:05:00', NULL, 1, NULL, '2026-12-29 10:10:00'),
(6, 23, 5, '2026011', '王海', '13900139011', 'S', 1, 1, '2026-12-30 09:10:00', NULL, 1, NULL, '2026-12-29 10:20:00'),
(6, 21, 6, '2026012', '赵山', '13900139012', 'XL', 0, NULL, NULL, NULL, 0, NULL, '2026-12-29 11:00:00'),
(7, 25, 3, '2026013', '张建国', '13900139013', 'L', 1, 1, '2026-12-30 09:20:00', NULL, 1, NULL, '2026-12-29 12:00:00'),
(7, 25, 4, '2026014', '李国庆', '13900139014', 'M', 1, 1, '2026-12-30 09:25:00', NULL, 1, NULL, '2026-12-29 12:10:00'),
(7, 26, 5, '2026015', '王海', '13900139015', 'S', 1, 1, '2026-12-30 09:30:00', NULL, 1, NULL, '2026-12-29 12:20:00'),
(7, 27, 6, '2026016', '赵山', '13900139016', 'L', 1, 1, '2026-12-30 09:35:00', NULL, 1, NULL, '2026-12-29 12:30:00'),
(10, 37, 3, '2026017', '张建国', '13900139017', 'L', 1, 1, '2026-12-30 09:40:00', NULL, 1, NULL, '2026-12-29 13:00:00'),
(10, 38, 5, '2026018', '王海', '13900139018', 'S', 1, 1, '2026-12-30 09:45:00', NULL, 1, NULL, '2026-12-29 13:10:00'),
(11, 41, 4, '2026019', '李国庆', '13900139019', 'M', 1, 1, '2026-12-30 09:50:00', NULL, 1, NULL, '2026-12-29 14:00:00'),
(11, 42, 5, '2026020', '王海', '13900139020', 'S', 1, 1, '2026-12-30 09:55:00', NULL, 1, NULL, '2026-12-29 14:10:00'),
(12, 46, 4, '2026021', '李国庆', '13900139021', 'L', 1, 1, '2026-12-30 10:00:00', NULL, 1, NULL, '2026-12-29 15:00:00'),
(12, 47, 5, '2026022', '王海', '13900139022', 'M', 1, 1, '2026-12-30 10:05:00', NULL, 1, NULL, '2026-12-29 15:10:00'),
(14, 53, 6, '2026023', '赵山', '13900139023', 'XL', 1, 1, '2026-12-30 10:10:00', NULL, 1, NULL, '2026-12-29 16:00:00'),
(14, 54, 5, '2026024', '王海', '13900139024', 'S', 1, 1, '2026-12-30 10:15:00', NULL, 1, NULL, '2026-12-29 16:10:00');

UPDATE t_event_group SET signed_count = 1 WHERE id IN (21, 22, 23, 26, 27, 37, 38, 41, 42, 46, 47, 53, 54);
UPDATE t_event_group SET signed_count = 2 WHERE id = 25;

-- ================= 赛事中心扩充赛事的路跑成绩（与演示报名一一对应，含总排名与组别排名） =================
INSERT INTO t_result (registration_id, event_id, gun_time, chip_time, pace_seconds, status, rank_overall, rank_group, published, operator_id)
SELECT r.id, r.event_id, 1090, 1080, 360, 1, 1, 1, 1, 2 FROM t_registration r WHERE r.bib_no = '2026009';
INSERT INTO t_result (registration_id, event_id, gun_time, chip_time, pace_seconds, status, rank_overall, rank_group, published, operator_id)
SELECT r.id, r.event_id, 2412, 2400, 300, 1, 2, 1, 1, 2 FROM t_registration r WHERE r.bib_no = '2026010';
INSERT INTO t_result (registration_id, event_id, gun_time, chip_time, pace_seconds, status, rank_overall, rank_group, published, operator_id)
SELECT r.id, r.event_id, 2652, 2640, 330, 1, 3, 1, 1, 2 FROM t_registration r WHERE r.bib_no = '2026011';

INSERT INTO t_result (registration_id, event_id, gun_time, chip_time, pace_seconds, status, rank_overall, rank_group, published, operator_id)
SELECT r.id, r.event_id, 1510, 1500, 300, 1, 1, 1, 1, 2 FROM t_registration r WHERE r.bib_no = '2026013';
INSERT INTO t_result (registration_id, event_id, gun_time, chip_time, pace_seconds, status, rank_overall, rank_group, published, operator_id)
SELECT r.id, r.event_id, 1630, 1620, 324, 1, 2, 2, 1, 2 FROM t_registration r WHERE r.bib_no = '2026014';
INSERT INTO t_result (registration_id, event_id, gun_time, chip_time, pace_seconds, status, rank_overall, rank_group, published, operator_id)
SELECT r.id, r.event_id, 1750, 1740, 348, 1, 4, 1, 1, 2 FROM t_registration r WHERE r.bib_no = '2026015';
INSERT INTO t_result (registration_id, event_id, gun_time, chip_time, pace_seconds, status, rank_overall, rank_group, published, operator_id)
SELECT r.id, r.event_id, 1690, 1680, 336, 1, 3, 1, 1, 2 FROM t_registration r WHERE r.bib_no = '2026016';

INSERT INTO t_result (registration_id, event_id, gun_time, chip_time, pace_seconds, status, rank_overall, rank_group, published, operator_id)
SELECT r.id, r.event_id, 548, 540, 360, 1, 1, 1, 1, 2 FROM t_registration r WHERE r.bib_no = '2026019';
INSERT INTO t_result (registration_id, event_id, gun_time, chip_time, pace_seconds, status, rank_overall, rank_group, published, operator_id)
SELECT r.id, r.event_id, 608, 600, 400, 1, 2, 1, 1, 2 FROM t_registration r WHERE r.bib_no = '2026020';

INSERT INTO t_result (registration_id, event_id, gun_time, chip_time, pace_seconds, status, rank_overall, rank_group, published, operator_id)
SELECT r.id, r.event_id, 3012, 3000, 300, 1, 1, 1, 1, 2 FROM t_registration r WHERE r.bib_no = '2026021';
INSERT INTO t_result (registration_id, event_id, gun_time, chip_time, pace_seconds, status, rank_overall, rank_group, published, operator_id)
SELECT r.id, r.event_id, 3312, 3300, 330, 1, 2, 1, 1, 2 FROM t_registration r WHERE r.bib_no = '2026022';

-- 脚本执行完成
