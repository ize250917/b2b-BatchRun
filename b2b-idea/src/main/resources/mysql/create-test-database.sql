-- =====================================================================
-- DineFlow 测试库初始化脚本（MySQL 8）。
-- 用途：首次运行 `mvn test` 前，以 root 身份执行一次，创建 dineflow_test
--       并授权给应用账号 dineflow。
--
-- 执行方式：
--   mysql -u root -p < src/main/resources/mysql/create-test-database.sql
--
-- 随后建表：
--   mysql -u dineflow -p dineflow_test < src/main/resources/mysql/schema-mysql.sql
--
-- 测试库为空时，DataSeeder 会在首次启动时自动写入标准种子数据。
-- =====================================================================

CREATE DATABASE IF NOT EXISTS dineflow_test CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

GRANT ALL PRIVILEGES ON dineflow_test.* TO 'dineflow'@'localhost';

FLUSH PRIVILEGES;
