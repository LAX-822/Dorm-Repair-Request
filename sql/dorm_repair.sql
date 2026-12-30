-- =============================================================
-- 【代码分类】数据库设计与数据持久层（建表与种子脚本）—— 成员 5 负责
-- 【核心功能】MySQL 8.0 共 11 张核心业务表结构、外键/唯一/CHECK 约束、索引与幂等联调种子数据。
-- 学生宿舍报修系统 - 数据库初始化与联调种子脚本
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
    contact_phone VARCHAR(20) DEFAULT NULL COMMENT '报修联系电话',
    expected_time_slot VARCHAR(50) DEFAULT NULL COMMENT '期望上门时段',
    last_remind_time DATETIME DEFAULT NULL COMMENT '最近催单时间',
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

CREATE TABLE IF NOT EXISTS repair_attachment (
    id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    order_id        BIGINT       NOT NULL COMMENT '关联工单',
    uploader_id     BIGINT       NOT NULL COMMENT '上传用户',
    stage           VARCHAR(20)  NOT NULL DEFAULT 'REPORT' COMMENT 'REPORT 报修故障图 / RESOLVE 维修完工图',
    storage_key     VARCHAR(80)  NOT NULL COMMENT '随机存储文件名',
    original_name   VARCHAR(255) NOT NULL COMMENT '原始文件名',
    media_type      VARCHAR(40)  NOT NULL COMMENT '服务端识别的 MIME 类型',
    file_size       BIGINT       NOT NULL COMMENT '压缩后大小（字节）',
    width           INT          NOT NULL COMMENT '图片宽度',
    height          INT          NOT NULL COMMENT '图片高度',
    create_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_repair_attachment_storage_key (storage_key),
    KEY idx_repair_attachment_order (order_id),
    CONSTRAINT fk_repair_attachment_order FOREIGN KEY (order_id) REFERENCES repair_order(id),
    CONSTRAINT fk_repair_attachment_uploader FOREIGN KEY (uploader_id) REFERENCES sys_user(id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT='工单图片附件';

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

CREATE TABLE IF NOT EXISTS repair_evaluation (
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    order_id    BIGINT      NOT NULL COMMENT '工单',
    student_id  BIGINT      NOT NULL COMMENT '评价学生',
    rating      TINYINT     NOT NULL COMMENT '评分：1-5',
    comment     VARCHAR(500) DEFAULT NULL COMMENT '评价内容',
    create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_repair_evaluation_order (order_id),
    CONSTRAINT chk_repair_evaluation_rating CHECK (rating BETWEEN 1 AND 5),
    CONSTRAINT fk_repair_evaluation_order FOREIGN KEY (order_id) REFERENCES repair_order(id),
    CONSTRAINT fk_repair_evaluation_student FOREIGN KEY (student_id) REFERENCES sys_user(id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT='报修评价表';

CREATE TABLE IF NOT EXISTS repair_notification (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id     BIGINT       NOT NULL COMMENT '接收用户',
    order_id    BIGINT       DEFAULT NULL COMMENT '关联工单',
    type        VARCHAR(40)  NOT NULL COMMENT '通知类型',
    title       VARCHAR(120) NOT NULL COMMENT '标题',
    content     VARCHAR(500) NOT NULL COMMENT '通知内容',
    dedupe_key  VARCHAR(191) DEFAULT NULL COMMENT '周期提醒去重键',
    is_read     TINYINT      NOT NULL DEFAULT 0 COMMENT '0 未读 / 1 已读',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    read_time   DATETIME     DEFAULT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_repair_notification_dedupe (dedupe_key),
    KEY idx_repair_notification_user_unread (user_id, is_read, create_time),
    KEY idx_repair_notification_order (order_id),
    CONSTRAINT fk_repair_notification_user FOREIGN KEY (user_id) REFERENCES sys_user(id),
    CONSTRAINT fk_repair_notification_order FOREIGN KEY (order_id) REFERENCES repair_order(id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT='站内通知';

CREATE TABLE IF NOT EXISTS audit_event (
    id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    actor_id        BIGINT       DEFAULT NULL COMMENT '操作用户ID快照',
    actor_username  VARCHAR(50)  NOT NULL COMMENT '操作账号快照',
    actor_name      VARCHAR(50)  NOT NULL COMMENT '操作人姓名快照',
    actor_role      VARCHAR(20)  NOT NULL COMMENT '操作角色快照',
    action          VARCHAR(60)  NOT NULL COMMENT '操作类型',
    entity_type     VARCHAR(40)  NOT NULL COMMENT '实体类型',
    entity_id       BIGINT       DEFAULT NULL COMMENT '实体ID',
    old_values      JSON         DEFAULT NULL COMMENT '变更前数据',
    new_values      JSON         DEFAULT NULL COMMENT '变更后数据',
    remote_addr     VARCHAR(64)  DEFAULT NULL COMMENT '请求来源地址',
    create_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_audit_event_entity (entity_type, entity_id, create_time),
    KEY idx_audit_event_actor (actor_id, create_time),
    CONSTRAINT fk_audit_event_actor FOREIGN KEY (actor_id) REFERENCES sys_user(id) ON DELETE SET NULL
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT='不可变操作审计事件';

-- -------------------------------------------------------------
-- 联调演示工单（覆盖各角色和工单状态）
-- -------------------------------------------------------------
INSERT IGNORE INTO repair_order
    (id, order_no, student_id, building_id, room_id, title, description, category, urgency, status)
VALUES
    (1, 'RO-DEMO-0001', 2, 1, 1, '宿舍灯具不亮', '寝室主灯打开后没有反应，开关指示正常。', '水电', 'NORMAL', 'SUBMITTED'),
    (2, 'RO-DEMO-0002', 2, 1, 1, '卫生间水龙头漏水', '水龙头关闭后仍持续滴水，需要检修。', '水电', 'HIGH', 'ASSIGNED'),
    (3, 'RO-DEMO-0003', 3, 2, 3, '网络端口无法联网', '宿舍网线插入后设备无法获取 IP 地址。', '网络', 'NORMAL', 'PROCESSING'),
    (4, 'RO-DEMO-0004', 2, 1, 2, '书桌抽屉滑轨松动', '书桌下方左侧抽屉滑轨松动，拉动时有异响。', '家具', 'LOW', 'COMPLETED'),
    (5, 'RO-DEMO-0005', 3, 2, 4, '窗户关闭不严', '窗扇关闭后左上角仍有缝隙，存在漏风。', '门窗', 'NORMAL', 'COMPLETED');

INSERT IGNORE INTO repair_assignment (order_id, worker_id, assigned_by, remark)
VALUES
    (2, 4, 1, '请优先检查水龙头阀芯'),
    (3, 5, 1, '请检查宿舍网络端口和网线'),
    (4, 4, 1, '请检查抽屉滑轨及固定螺丝'),
    (5, 5, 1, '请检查窗扇和合页');

INSERT INTO repair_handling (order_id, worker_id, handle_status, handle_result, complete_time)
SELECT 3, 5, 'PROCESSING', '已到现场，正在核查墙面端口和交换机状态。', NULL
WHERE NOT EXISTS (
    SELECT 1 FROM repair_handling WHERE order_id = 3 AND worker_id = 5
);

INSERT INTO repair_handling (order_id, worker_id, handle_status, handle_result, complete_time)
SELECT 4, 4, 'COMPLETED', '已紧固滑轨并测试抽屉开合，异响已消除。', CURRENT_TIMESTAMP
WHERE NOT EXISTS (
    SELECT 1 FROM repair_handling WHERE order_id = 4 AND worker_id = 4
);

INSERT INTO repair_handling (order_id, worker_id, handle_status, handle_result, complete_time)
SELECT 5, 5, 'COMPLETED', '已调整合页与窗扇位置，关闭后无明显缝隙。', CURRENT_TIMESTAMP
WHERE NOT EXISTS (
    SELECT 1 FROM repair_handling WHERE order_id = 5 AND worker_id = 5
);

INSERT IGNORE INTO repair_evaluation (order_id, student_id, rating, comment)
VALUES (5, 3, 5, '维修及时，处理结果很好。');

-- -------------------------------------------------------------
-- 已有数据库幂等增量升级（补齐后续新增字段，重复执行安全）
-- -------------------------------------------------------------
SET @db_name = DATABASE();

SET @sql_add_contact_phone = (
    SELECT IF(COUNT(*) = 0,
              'ALTER TABLE repair_order ADD COLUMN contact_phone VARCHAR(20) DEFAULT NULL COMMENT ''报修联系电话'' AFTER urgency',
              'SELECT 1')
    FROM information_schema.columns
    WHERE table_schema = @db_name AND table_name = 'repair_order' AND column_name = 'contact_phone'
);
PREPARE stmt FROM @sql_add_contact_phone;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql_add_time_slot = (
    SELECT IF(COUNT(*) = 0,
              'ALTER TABLE repair_order ADD COLUMN expected_time_slot VARCHAR(50) DEFAULT NULL COMMENT ''期望上门时段'' AFTER contact_phone',
              'SELECT 1')
    FROM information_schema.columns
    WHERE table_schema = @db_name AND table_name = 'repair_order' AND column_name = 'expected_time_slot'
);
PREPARE stmt FROM @sql_add_time_slot;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql_add_remind_time = (
    SELECT IF(COUNT(*) = 0,
              'ALTER TABLE repair_order ADD COLUMN last_remind_time DATETIME DEFAULT NULL COMMENT ''最近催单时间'' AFTER expected_time_slot',
              'SELECT 1')
    FROM information_schema.columns
    WHERE table_schema = @db_name AND table_name = 'repair_order' AND column_name = 'last_remind_time'
);
PREPARE stmt FROM @sql_add_remind_time;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql_add_attachment_stage = (
    SELECT IF(COUNT(*) = 0,
              'ALTER TABLE repair_attachment ADD COLUMN stage VARCHAR(20) NOT NULL DEFAULT ''REPORT'' COMMENT ''REPORT 报修故障图 / RESOLVE 维修完工图'' AFTER uploader_id',
              'SELECT 1')
    FROM information_schema.columns
    WHERE table_schema = @db_name AND table_name = 'repair_attachment' AND column_name = 'stage'
);
PREPARE stmt FROM @sql_add_attachment_stage;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
