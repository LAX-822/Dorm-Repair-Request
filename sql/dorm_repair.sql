-- =============================================================
-- 学生宿舍报修系统 - 数据库初始化脚本（第一阶段）
-- 适用版本：MySQL 8.0+
-- 使用方式：
--   mysql -h 127.0.0.1 -P 3306 -u root -p < sql/dorm_repair.sql
-- 说明：脚本可重复执行；已存在的表和数据不会被覆盖。
--       需要彻底重建时，请先手动删除 dorm_repair 数据库再执行。
-- =============================================================

CREATE DATABASE IF NOT EXISTS dorm_repair
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_unicode_ci;

USE dorm_repair;

CREATE TABLE IF NOT EXISTS sys_user (
    id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    username        VARCHAR(50)  NOT NULL COMMENT '登录账号：管理员账号 / 学号 / 维修员工号',
    password        VARCHAR(100) NOT NULL COMMENT 'BCrypt 加密后的密码',
    real_name       VARCHAR(50)  NOT NULL COMMENT '真实姓名',
    role            VARCHAR(20)  NOT NULL COMMENT '角色：ADMIN 管理员 / STUDENT 学生 / WORKER 维修员',
    phone           VARCHAR(20)  DEFAULT NULL COMMENT '手机号',
    email           VARCHAR(100) DEFAULT NULL COMMENT '邮箱',
    gender          TINYINT      NOT NULL DEFAULT 0 COMMENT '性别：0 未知 / 1 男 / 2 女',
    building_name   VARCHAR(50)  DEFAULT NULL COMMENT '学生所在宿舍楼',
    room_no         VARCHAR(20)  DEFAULT NULL COMMENT '学生所在房间号',
    status          TINYINT      NOT NULL DEFAULT 1 COMMENT '账号状态：1 启用 / 0 停用',
    last_login_time DATETIME     DEFAULT NULL COMMENT '最近登录时间',
    create_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_user_username (username),
    KEY idx_sys_user_role_status (role, status),
    CONSTRAINT chk_sys_user_role CHECK (role IN ('ADMIN', 'STUDENT', 'WORKER')),
    CONSTRAINT chk_sys_user_gender CHECK (gender IN (0, 1, 2)),
    CONSTRAINT chk_sys_user_status CHECK (status IN (0, 1))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '系统用户表（学生、维修员、管理员）';

-- -------------------------------------------------------------
-- 楼栋与宿舍
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS dorm_building (
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    name        VARCHAR(50) NOT NULL COMMENT '楼栋名称',
    description VARCHAR(200) DEFAULT NULL COMMENT '楼栋说明',
    status      TINYINT     NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用',
    create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_dorm_building_name (name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT='宿舍楼表';

CREATE TABLE IF NOT EXISTS dorm_room (
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    building_id BIGINT      NOT NULL COMMENT '所属楼栋',
    room_no     VARCHAR(20) NOT NULL COMMENT '房间号',
    floor       VARCHAR(20) DEFAULT NULL COMMENT '楼层',
    status      TINYINT     NOT NULL DEFAULT 1 COMMENT '1 可用 / 0 停用',
    create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_dorm_room_building_room (building_id, room_no),
    CONSTRAINT fk_dorm_room_building FOREIGN KEY (building_id) REFERENCES dorm_building(id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT='宿舍房间表';

-- -------------------------------------------------------------
-- 演示账号（均为 BCrypt 密文）：
--   管理员：admin    / admin123
--   学生：  20241001 / 123456
--           20241002 / 123456
--   维修员：W1001    / 123456
--           W1002    / 123456
-- 注意：以上密码仅用于课程演示，部署到公网前必须修改。
-- -------------------------------------------------------------
INSERT IGNORE INTO sys_user
    (id, username, password, real_name, role, phone, email, gender, building_name, room_no, status)
VALUES
    (1, 'admin', '$2a$10$iCUKC2IYtqfGBlPUECcVtef7IDSye15gZmLXNdyp1ZW48q.xJXcO6',
     '张老师', 'ADMIN', '13800000001', 'admin@dormrepair.local', 1, NULL, NULL, 1),
    (2, '20241001', '$2a$10$jOyq9Stdi6zAc7XB6Qq9Juo1TdGm/iGtTCvW0.Nfo4UE17fHzAPt6',
     '林晓雨', 'STUDENT', '13800001001', 'linxiaoyu@dormrepair.local', 2, '1号楼', '203', 1),
    (3, '20241002', '$2a$10$jOyq9Stdi6zAc7XB6Qq9Juo1TdGm/iGtTCvW0.Nfo4UE17fHzAPt6',
     '陈浩', 'STUDENT', '13800001002', 'chenhao@dormrepair.local', 1, '2号楼', '508', 1),
    (4, 'W1001', '$2a$10$jOyq9Stdi6zAc7XB6Qq9Juo1TdGm/iGtTCvW0.Nfo4UE17fHzAPt6',
     '周师傅', 'WORKER', '13800002001', 'zhou@dormrepair.local', 1, NULL, NULL, 1),
    (5, 'W1002', '$2a$10$jOyq9Stdi6zAc7XB6Qq9Juo1TdGm/iGtTCvW0.Nfo4UE17fHzAPt6',
     '李师傅', 'WORKER', '13800002002', 'li@dormrepair.local', 1, NULL, NULL, 1);

INSERT IGNORE INTO dorm_building (id, name, description, status) VALUES
    (1, '1号楼', '学生宿舍1号楼', 1),
    (2, '2号楼', '学生宿舍2号楼', 1);

INSERT IGNORE INTO dorm_room (id, building_id, room_no, floor, status) VALUES
    (1, 1, '203', '2楼', 1),
    (2, 1, '204', '2楼', 1),
    (3, 2, '508', '5楼', 1),
    (4, 2, '509', '5楼', 1);

CREATE TABLE IF NOT EXISTS repair_category (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    name        VARCHAR(30)  NOT NULL,
    description VARCHAR(200) DEFAULT NULL,
    status      TINYINT      NOT NULL DEFAULT 1,
    PRIMARY KEY (id),
    UNIQUE KEY uk_repair_category_name (name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT='报修分类表';

INSERT IGNORE INTO repair_category (id, name, description, status) VALUES
    (1, '水电', '供水、供电及线路设施', 1),
    (2, '家具', '床柜桌椅及其他家具', 1),
    (3, '门窗', '门锁、窗户及五金件', 1),
    (4, '网络', '网络端口、路由及网络设施', 1),
    (5, '其他', '其他宿舍设施问题', 1);

CREATE TABLE IF NOT EXISTS repair_order (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    order_no    VARCHAR(32)  NOT NULL COMMENT '工单编号',
    student_id  BIGINT       NOT NULL COMMENT '提交学生',
    building_id BIGINT       NOT NULL COMMENT '宿舍楼',
    room_id     BIGINT       NOT NULL COMMENT '宿舍房间',
    title       VARCHAR(100) NOT NULL COMMENT '报修标题',
    description VARCHAR(1000) NOT NULL COMMENT '故障描述',
    category    VARCHAR(30)  NOT NULL COMMENT '故障分类',
    urgency     VARCHAR(20)  NOT NULL DEFAULT 'NORMAL' COMMENT 'LOW/NORMAL/HIGH',
    status      VARCHAR(20)  NOT NULL DEFAULT 'SUBMITTED' COMMENT 'SUBMITTED/ASSIGNED/PROCESSING/COMPLETED/CANCELLED',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_repair_order_no (order_no),
    KEY idx_repair_order_student (student_id),
    KEY idx_repair_order_status (status),
    CONSTRAINT fk_repair_order_student FOREIGN KEY (student_id) REFERENCES sys_user(id),
    CONSTRAINT fk_repair_order_building FOREIGN KEY (building_id) REFERENCES dorm_building(id),
    CONSTRAINT fk_repair_order_room FOREIGN KEY (room_id) REFERENCES dorm_room(id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT='维修工单表';

CREATE TABLE IF NOT EXISTS repair_assignment (
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    order_id    BIGINT      NOT NULL COMMENT '工单',
    worker_id   BIGINT      NOT NULL COMMENT '维修人员',
    assigned_by BIGINT      NOT NULL COMMENT '分配管理员',
    remark      VARCHAR(500) DEFAULT NULL COMMENT '分配备注',
    assigned_time DATETIME  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_repair_assignment_order (order_id),
    KEY idx_repair_assignment_worker (worker_id),
    CONSTRAINT fk_repair_assignment_order FOREIGN KEY (order_id) REFERENCES repair_order(id),
    CONSTRAINT fk_repair_assignment_worker FOREIGN KEY (worker_id) REFERENCES sys_user(id),
    CONSTRAINT fk_repair_assignment_admin FOREIGN KEY (assigned_by) REFERENCES sys_user(id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT='维修工单分配表';

CREATE TABLE IF NOT EXISTS repair_handling (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    order_id    BIGINT       NOT NULL COMMENT '工单',
    worker_id   BIGINT       NOT NULL COMMENT '维修人员',
    handle_status VARCHAR(20) NOT NULL COMMENT 'PROCESSING/COMPLETED',
    handle_result VARCHAR(1000) DEFAULT NULL COMMENT '维修说明',
    complete_time DATETIME   DEFAULT NULL COMMENT '完成时间',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_repair_handling_order (order_id),
    KEY idx_repair_handling_worker (worker_id),
    CONSTRAINT fk_repair_handling_order FOREIGN KEY (order_id) REFERENCES repair_order(id),
    CONSTRAINT fk_repair_handling_worker FOREIGN KEY (worker_id) REFERENCES sys_user(id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT='维修处理记录表';
