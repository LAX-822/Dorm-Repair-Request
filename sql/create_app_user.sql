-- =============================================================
-- 【代码分类】数据库设计与数据持久层（数据库权限脚本）—— 成员 5 负责
-- 【核心功能】创建应用专用最小权限数据库账号（dorm_app）并授予 dorm_repair 库操作权限。
-- 创建应用专用数据库账号（最小权限）
-- 默认账号 / 密码与 backend/src/main/resources/application.yml 中的本地开发默认值一致。
-- 生产环境请修改密码，并通过 DB_USERNAME / DB_PASSWORD 环境变量注入。
--
-- 使用方式（登录本机已有 MySQL 实例时）：
--   mysql -h 127.0.0.1 -P 3306 -u root -p < sql/create_app_user.sql
-- 之后按需修改下面的密码，并同步修改环境变量。
-- =============================================================

CREATE USER IF NOT EXISTS 'dorm_app'@'localhost' IDENTIFIED BY 'DormRepair@3307';
ALTER USER 'dorm_app'@'localhost' IDENTIFIED BY 'DormRepair@3307';

CREATE DATABASE IF NOT EXISTS dorm_repair
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_unicode_ci;

-- 只授予业务库权限，不授予全局权限
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, DROP, REFERENCES
    ON dorm_repair.* TO 'dorm_app'@'localhost';

FLUSH PRIVILEGES;
