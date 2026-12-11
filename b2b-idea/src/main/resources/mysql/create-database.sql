-- =====================================================================
-- DineFlow MySQL 初始化脚本：创建数据库、应用专用账号并授权。
-- 用途：首次部署时以 root 身份执行一次，准备好应用连接所需的一切。
-- 执行方式（以 MySQL root 身份执行一次）：
--   mysql -u root -p < src/main/resources/mysql/create-database.sql
-- =====================================================================

-- 创建 dineflow 数据库（若不存在），使用 utf8mb4 字符集与 unicode 排序规则以支持中文
CREATE DATABASE IF NOT EXISTS dineflow CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- 创建应用专用账号 dineflow（仅允许本地连接）
-- 执行前把 CHANGE_ME_STRONG_PASSWORD 改成你的密码，并同步设置 MYSQL_PASSWORD 环境变量
CREATE USER IF NOT EXISTS 'dineflow'@'localhost' IDENTIFIED BY 'CHANGE_ME_STRONG_PASSWORD';

-- 如果用户已存在，CREATE USER IF NOT EXISTS 不会改密码；需要时执行：
-- ALTER USER 'dineflow'@'localhost' IDENTIFIED BY '你的新密码';

-- 授予 dineflow 账号对 dineflow 库的全部权限
GRANT ALL PRIVILEGES ON dineflow.* TO 'dineflow'@'localhost';

-- 刷新权限使授权立即生效
FLUSH PRIVILEGES;
