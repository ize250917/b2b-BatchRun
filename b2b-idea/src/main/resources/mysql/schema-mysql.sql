-- =====================================================================
-- DineFlow 数据库建表脚本（MySQL 8，共 22 张表）。
-- 用途：首次运行前，以 dineflow 账号手工执行一次（默认配置即为 MySQL）：
--   mysql -u dineflow -p dineflow < src/main/resources/mysql/schema-mysql.sql
-- 演示数据：建表后执行 seed-mysql.sql（可重复执行，不会重复插入）：
--   mysql -u dineflow -p dineflow < src/main/resources/mysql/seed-mysql.sql
-- 说明：本文件是唯一定义表结构的脚本；IF NOT EXISTS 支持重复执行（索引除外）。
-- =====================================================================

-- ---------------------------------------------------------------------
-- 基础资料
-- ---------------------------------------------------------------------
-- 表：employee，员工表（店长/调度/司机/装卸工），账号唯一，密码使用 BCrypt 存储。
CREATE TABLE IF NOT EXISTS employee (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(64) NOT NULL,
    username VARCHAR(64) NOT NULL,
    password VARCHAR(100) NOT NULL,
    phone VARCHAR(20),
    role VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ENABLED',
    must_change_password TINYINT NOT NULL DEFAULT 0,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_employee_username UNIQUE (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 表：customer，客户表，手机号即登录账号且唯一，含区域、营业时间、欠款标记与状态。
CREATE TABLE IF NOT EXISTS customer (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    contact_name VARCHAR(50),
    phone VARCHAR(20) NOT NULL,
    password VARCHAR(100) NOT NULL,
    region_id BIGINT NOT NULL,
    business_open_time VARCHAR(5),
    business_close_time VARCHAR(5),
    status VARCHAR(20) NOT NULL DEFAULT 'ENABLED',
    has_arrears TINYINT NOT NULL DEFAULT 0,
    remark VARCHAR(500),
    must_change_password TINYINT NOT NULL DEFAULT 0,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_customer_phone UNIQUE (phone)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 表：customer_address，客户收货地址表，含所属区域、经纬度、联系人与默认地址标记。
CREATE TABLE IF NOT EXISTS customer_address (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_id BIGINT NOT NULL,
    name VARCHAR(100),
    detail_address VARCHAR(255) NOT NULL,
    contact_name VARCHAR(50),
    phone VARCHAR(20),
    region_id BIGINT NOT NULL,
    longitude DECIMAL(10,6),
    latitude DECIMAL(10,6),
    is_default TINYINT NOT NULL DEFAULT 0,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 表：region，配送区域表，含仓库/集散点坐标、排序号与启用状态。
CREATE TABLE IF NOT EXISTS region (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(50) NOT NULL,
    depot_lng DECIMAL(10,6),
    depot_lat DECIMAL(10,6),
    sort INT NOT NULL DEFAULT 0,
    status VARCHAR(20) NOT NULL DEFAULT 'ENABLED'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ---------------------------------------------------------------------
-- 商品与价格
-- ---------------------------------------------------------------------
-- 表：product_category，商品分类表，支持父子层级、排序与状态。
CREATE TABLE IF NOT EXISTS product_category (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(50) NOT NULL,
    parent_id BIGINT,
    sort INT NOT NULL DEFAULT 0,
    status VARCHAR(20) NOT NULL DEFAULT 'ENABLED',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 表：product，商品表，含分类、条码、规格、换算率、起订量/步长、价格、库存与预警阈值。
CREATE TABLE IF NOT EXISTS product (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    category_id BIGINT NOT NULL,
    name VARCHAR(100) NOT NULL,
    barcode VARCHAR(50),
    image_url VARCHAR(255),
    unit VARCHAR(20),
    spec VARCHAR(100),
    conversion_rate INT NOT NULL DEFAULT 1,
    min_order_qty INT NOT NULL DEFAULT 1,
    step_qty INT NOT NULL DEFAULT 1,
    box_weight_kg DECIMAL(10,2) NOT NULL DEFAULT 0,
    box_volume_m3 DECIMAL(10,3) NOT NULL DEFAULT 0,
    equivalent_factor DECIMAL(10,2) NOT NULL DEFAULT 1,
    base_price DECIMAL(12,2) NOT NULL DEFAULT 0,
    stock INT NOT NULL DEFAULT 0,
    warning_threshold INT NOT NULL DEFAULT 0,
    status VARCHAR(20) NOT NULL DEFAULT 'ON_SALE',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 表：customer_price，客户专属价表，客户+商品唯一；无记录时下单回落商品基础价。
CREATE TABLE IF NOT EXISTS customer_price (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    price DECIMAL(12,2) NOT NULL,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_customer_price UNIQUE (customer_id, product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 表：stock_log，库存流水表，记录每次变动的变动前/后数量、原因类型与关联单号。
CREATE TABLE IF NOT EXISTS stock_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    product_id BIGINT NOT NULL,
    before_stock INT NOT NULL,
    after_stock INT NOT NULL,
    delta INT NOT NULL,
    type VARCHAR(20) NOT NULL,
    reason VARCHAR(255),
    related_no VARCHAR(64),
    operator_id BIGINT,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ---------------------------------------------------------------------
-- 交易
-- ---------------------------------------------------------------------
-- 表：cart_item，购物车表，客户+商品唯一，记录数量与勾选状态。
CREATE TABLE IF NOT EXISTS cart_item (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    quantity INT NOT NULL,
    checked TINYINT NOT NULL DEFAULT 1,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_cart_item UNIQUE (customer_id, product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 表：orders，订单表，含地址/联系人快照、状态、支付状态、配送日期、金额与货量汇总。
CREATE TABLE IF NOT EXISTS orders (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_no VARCHAR(40) NOT NULL,
    customer_id BIGINT NOT NULL,
    address_id BIGINT NOT NULL,
    address_snapshot VARCHAR(255),
    contact_name_snapshot VARCHAR(50),
    contact_phone_snapshot VARCHAR(20),
    region_id BIGINT,
    status VARCHAR(30) NOT NULL,
    pay_status VARCHAR(20) NOT NULL DEFAULT 'UNPAID',
    delivery_date DATE,
    appointment_start DATETIME NULL,
    appointment_end DATETIME NULL,
    longitude DECIMAL(10,6) NULL,
    latitude DECIMAL(10,6) NULL,
    equivalent_total DECIMAL(10,2) NOT NULL DEFAULT 0,
    wave_id BIGINT,
    total_amount DECIMAL(12,2) NOT NULL DEFAULT 0,
    total_boxes INT NOT NULL DEFAULT 0,
    total_weight_kg DECIMAL(12,2) NOT NULL DEFAULT 0,
    total_volume_m3 DECIMAL(12,3) NOT NULL DEFAULT 0,
    version INT NOT NULL DEFAULT 0,
    pushed TINYINT NOT NULL DEFAULT 0,
    origin VARCHAR(20) NOT NULL DEFAULT 'CUSTOMER',
    cancel_reason VARCHAR(255),
    abnormal_reason VARCHAR(255),
    remark VARCHAR(255),
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_orders_order_no UNIQUE (order_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 表：order_item，订单明细表，保存下单时的商品名、单价、规格等快照，避免改价影响历史订单。
CREATE TABLE IF NOT EXISTS order_item (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    product_name_snapshot VARCHAR(100) NOT NULL,
    unit_price_snapshot DECIMAL(12,2) NOT NULL,
    spec_snapshot VARCHAR(100),
    quantity INT NOT NULL,
    amount DECIMAL(12,2) NOT NULL,
    box_weight_kg DECIMAL(10,2) NOT NULL DEFAULT 0,
    box_volume_m3 DECIMAL(10,3) NOT NULL DEFAULT 0,
    equivalent_factor DECIMAL(10,2) NOT NULL DEFAULT 1,
    equivalent_total DECIMAL(10,2) NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 表：payment_record，支付记录表，支付单号唯一，记录支付方式、状态、回调报文与支付时间。
CREATE TABLE IF NOT EXISTS payment_record (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    payment_no VARCHAR(64) NOT NULL,
    order_id BIGINT NOT NULL,
    amount DECIMAL(12,2) NOT NULL,
    pay_method VARCHAR(20) NOT NULL DEFAULT 'MOCK',
    pay_status VARCHAR(20) NOT NULL DEFAULT 'PAID',
    raw_payload TEXT,
    paid_at DATETIME,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_payment_no UNIQUE (payment_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 表：order_status_log，订单状态日志表，记录订单状态流转的时间轴。
CREATE TABLE IF NOT EXISTS order_status_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id BIGINT NOT NULL,
    from_status VARCHAR(30),
    to_status VARCHAR(30) NOT NULL,
    operator_id BIGINT,
    remark VARCHAR(255),
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ---------------------------------------------------------------------
-- 配送调度与履约
-- ---------------------------------------------------------------------
-- 表：vehicle，车辆表，车牌唯一，记录载重/容积上限、所属区域与默认司机。
CREATE TABLE IF NOT EXISTS vehicle (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    plate_number VARCHAR(20) NOT NULL,
    load_capacity_kg DECIMAL(12,2) NOT NULL DEFAULT 0,
    volume_capacity_m3 DECIMAL(12,3) NOT NULL DEFAULT 0,
    region_id BIGINT,
    default_driver_id BIGINT,
    status VARCHAR(20) NOT NULL DEFAULT 'ENABLED',
    CONSTRAINT uk_vehicle_plate UNIQUE (plate_number)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 表：delivery_wave，配送波次表，按日期/区域/车辆/司机汇总订单数、货量与装载率。
CREATE TABLE IF NOT EXISTS delivery_wave (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    wave_no VARCHAR(40) NOT NULL,
    delivery_date DATE,
    region_id BIGINT,
    vehicle_id BIGINT,
    driver_id BIGINT,
    order_count INT NOT NULL DEFAULT 0,
    total_boxes INT NOT NULL DEFAULT 0,
    total_weight_kg DECIMAL(12,2) NOT NULL DEFAULT 0,
    total_volume_m3 DECIMAL(12,3) NOT NULL DEFAULT 0,
    loaded_count INT NOT NULL DEFAULT 0,
    loading_rate DECIMAL(6,2) NOT NULL DEFAULT 0,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    algorithm_degraded TINYINT NOT NULL DEFAULT 0,
    version INT NOT NULL DEFAULT 0,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 表：wave_order，波次订单表，记录波次内站点的配送顺序、ETA 与晚点风险。
CREATE TABLE IF NOT EXISTS wave_order (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    wave_id BIGINT NOT NULL,
    order_id BIGINT NOT NULL,
    sort_no INT NOT NULL,
    eta DATETIME,
    distance_from_prev_km DECIMAL(10,2) NOT NULL DEFAULT 0,
    duration_from_prev_min INT NOT NULL DEFAULT 0,
    late_risk TINYINT NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 表：route，路线方案表，记录总里程、总耗时、折线坐标与算法参数。
CREATE TABLE IF NOT EXISTS route (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    wave_id BIGINT NOT NULL,
    version INT NOT NULL DEFAULT 1,
    total_distance_km DECIMAL(10,2) NOT NULL DEFAULT 0,
    total_duration_min INT NOT NULL DEFAULT 0,
    polyline TEXT,
    algorithm VARCHAR(50),
    algorithm_params VARCHAR(255),
    baseline_distance_km DECIMAL(10,2),
    improvement_percent DECIMAL(6,2),
    compute_ms INT NOT NULL DEFAULT 0,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 表：route_task，排线任务表，记录排线任务状态、进度、报错与重试次数（当前仅有表和演示数据）。
CREATE TABLE IF NOT EXISTS route_task (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    wave_id BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    progress INT NOT NULL DEFAULT 0,
    error_message VARCHAR(500),
    retry_count INT NOT NULL DEFAULT 0,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 表：loading_item，装车项表，按倒序装车序号记录波次商品、箱数、重量/体积与勾选状态。
CREATE TABLE IF NOT EXISTS loading_item (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    wave_id BIGINT NOT NULL,
    order_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    item_no INT NOT NULL,
    box_count INT NOT NULL,
    weight_kg DECIMAL(12,2) NOT NULL DEFAULT 0,
    volume_m3 DECIMAL(12,3) NOT NULL DEFAULT 0,
    checked TINYINT NOT NULL DEFAULT 0,
    operator_id BIGINT,
    checked_at DATETIME
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 表：delivery_proof，签收凭证表，记录签收人、签收时间、照片、备注与异常类型。
CREATE TABLE IF NOT EXISTS delivery_proof (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id BIGINT NOT NULL,
    wave_id BIGINT,
    receiver_name VARCHAR(50),
    received_at DATETIME,
    photo_url VARCHAR(255),
    remark VARCHAR(255),
    abnormal_type VARCHAR(30),
    submitter_id BIGINT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ---------------------------------------------------------------------
-- 系统
-- ---------------------------------------------------------------------
-- 表：sys_config，系统参数表，参数键唯一，区分内置参数与自定义参数。
CREATE TABLE IF NOT EXISTS sys_config (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    config_key VARCHAR(64) NOT NULL,
    config_value VARCHAR(255),
    description VARCHAR(255),
    built_in TINYINT NOT NULL DEFAULT 0,
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_sys_config_key UNIQUE (config_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 表：audit_log，操作日志表，记录操作人、操作类型、目标、改动前/后值、原因与 IP。
CREATE TABLE IF NOT EXISTS audit_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    operator_id BIGINT,
    action VARCHAR(50) NOT NULL,
    entity VARCHAR(50),
    target_id BIGINT,
    before_value TEXT,
    after_value TEXT,
    reason VARCHAR(255),
    ip VARCHAR(64),
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE INDEX idx_orders_customer_status_delivery ON orders (customer_id, status, delivery_date);
CREATE INDEX idx_order_item_order ON order_item (order_id);
CREATE INDEX idx_stock_log_product_created ON stock_log (product_id, created_at);
CREATE INDEX idx_wave_order_wave_sort ON wave_order (wave_id, sort_no);
CREATE INDEX idx_loading_item_wave_item ON loading_item (wave_id, item_no);
