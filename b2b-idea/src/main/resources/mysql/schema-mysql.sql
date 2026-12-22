-- =====================================================================
-- DineFlow 数据库建表脚本（MySQL 8，共 23 张表）。
-- 用途：首次运行前，以 dineflow 账号手工执行一次（默认配置即为 MySQL）：
--   mysql -u dineflow -p dineflow < src/main/resources/mysql/schema-mysql.sql
-- 演示数据：建表后执行 seed-mysql.sql（可重复执行，不会重复插入）：
--   mysql -u dineflow -p dineflow < src/main/resources/mysql/seed-mysql.sql
-- 说明：本文件是唯一定义表结构的脚本；IF NOT EXISTS 支持重复执行（索引除外）。
--       每张表和每个字段都带有 SQL 级别 COMMENT，可在数据库工具中直接查看。
--       已有数据库补注释请执行同目录下的 comment-mysql.sql。
-- =====================================================================

-- 统一使用 utf8mb4 连接字符集，避免中文注释乱码
SET NAMES utf8mb4;

-- ---------------------------------------------------------------------
-- 基础资料
-- ---------------------------------------------------------------------
-- 表：employee，员工表（店长/调度/司机/装卸工），账号唯一，密码使用 BCrypt 存储。
CREATE TABLE IF NOT EXISTS employee (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '员工ID，主键自增',
    name VARCHAR(64) NOT NULL COMMENT '员工姓名',
    username VARCHAR(64) NOT NULL COMMENT '登录用户名，唯一',
    password VARCHAR(100) NOT NULL COMMENT '登录密码（BCrypt 加密后的哈希）',
    phone VARCHAR(20) COMMENT '联系电话',
    role VARCHAR(20) NOT NULL COMMENT '角色：OWNER 店主 / DISPATCHER 调度员 / DRIVER 司机 / LOADER 装卸工',
    status VARCHAR(20) NOT NULL DEFAULT 'ENABLED' COMMENT '账号状态：ENABLED 启用 / DISABLED 停用',
    must_change_password TINYINT NOT NULL DEFAULT 0 COMMENT '是否必须修改密码：0 否，1 是',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    CONSTRAINT uk_employee_username UNIQUE (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='员工表：店长/调度/司机/装卸工，账号唯一，密码使用 BCrypt 存储';

-- 表：customer，客户表，手机号即登录账号且唯一，含区域、营业时间、欠款标记与状态。
CREATE TABLE IF NOT EXISTS customer (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '客户ID，主键自增',
    name VARCHAR(100) NOT NULL COMMENT '客户（门店）名称',
    contact_name VARCHAR(50) COMMENT '联系人姓名',
    phone VARCHAR(20) NOT NULL COMMENT '手机号，同时作为登录账号，唯一',
    password VARCHAR(100) NOT NULL COMMENT '登录密码（BCrypt 加密后的哈希）',
    region_id BIGINT NOT NULL COMMENT '所属配送区域ID，关联 region.id',
    business_open_time VARCHAR(5) COMMENT '营业开始时间（HH:mm）',
    business_close_time VARCHAR(5) COMMENT '营业结束时间（HH:mm）',
    status VARCHAR(20) NOT NULL DEFAULT 'ENABLED' COMMENT '账号状态：ENABLED 启用 / DISABLED 停用',
    has_arrears TINYINT NOT NULL DEFAULT 0 COMMENT '是否存在欠款：0 否，1 是',
    remark VARCHAR(500) COMMENT '备注',
    must_change_password TINYINT NOT NULL DEFAULT 0 COMMENT '是否必须修改密码：0 否，1 是',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    CONSTRAINT uk_customer_phone UNIQUE (phone)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='客户表：商户/门店账号，手机号即登录账号且唯一，含区域、营业时间、欠款标记与状态';

-- 表：customer_address，客户收货地址表，含所属区域、经纬度、联系人与默认地址标记。
CREATE TABLE IF NOT EXISTS customer_address (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '收货地址ID，主键自增',
    customer_id BIGINT NOT NULL COMMENT '所属客户ID，关联 customer.id',
    name VARCHAR(100) COMMENT '地址名称/标签（如：门店、仓库）',
    detail_address VARCHAR(255) NOT NULL COMMENT '详细收货地址',
    contact_name VARCHAR(50) COMMENT '收货联系人姓名',
    phone VARCHAR(20) COMMENT '收货联系人电话',
    region_id BIGINT NOT NULL COMMENT '所属配送区域ID，关联 region.id',
    longitude DECIMAL(10,6) COMMENT '经度',
    latitude DECIMAL(10,6) COMMENT '纬度',
    is_default TINYINT NOT NULL DEFAULT 0 COMMENT '是否默认地址：0 否，1 是',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='客户收货地址表：含所属区域、经纬度、联系人与默认地址标记';

-- 表：region，配送区域表，含仓库/集散点坐标、排序号与启用状态。
CREATE TABLE IF NOT EXISTS region (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '区域ID，主键自增',
    name VARCHAR(50) NOT NULL COMMENT '区域名称',
    depot_lng DECIMAL(10,6) COMMENT '仓库/集散点经度',
    depot_lat DECIMAL(10,6) COMMENT '仓库/集散点纬度',
    sort INT NOT NULL DEFAULT 0 COMMENT '排序号，值越小越靠前',
    status VARCHAR(20) NOT NULL DEFAULT 'ENABLED' COMMENT '状态：ENABLED 启用 / DISABLED 停用'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='配送区域表：含仓库/集散点坐标、排序号与启用状态';

-- ---------------------------------------------------------------------
-- 商品与价格
-- ---------------------------------------------------------------------
-- 表：product_category，商品分类表，支持父子层级、排序与状态。
CREATE TABLE IF NOT EXISTS product_category (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '分类ID，主键自增',
    name VARCHAR(50) NOT NULL COMMENT '分类名称',
    parent_id BIGINT COMMENT '父分类ID，NULL 表示顶级分类',
    sort INT NOT NULL DEFAULT 0 COMMENT '排序号，值越小越靠前',
    status VARCHAR(20) NOT NULL DEFAULT 'ENABLED' COMMENT '状态：ENABLED 启用 / DISABLED 停用',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品分类表：支持父子层级、排序与启用状态';

-- 表：product，商品表，含分类、条码、规格、换算率、起订量/步长、价格、库存与预警阈值。
CREATE TABLE IF NOT EXISTS product (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '商品ID，主键自增',
    category_id BIGINT NOT NULL COMMENT '所属分类ID，关联 product_category.id',
    name VARCHAR(100) NOT NULL COMMENT '商品名称',
    barcode VARCHAR(50) COMMENT '商品条码',
    image_url VARCHAR(255) COMMENT '商品图片URL',
    unit VARCHAR(20) COMMENT '计量单位（如：箱、瓶）',
    spec VARCHAR(100) COMMENT '规格描述',
    conversion_rate INT NOT NULL DEFAULT 1 COMMENT '换算率：1 个大单位折合的最小单位数',
    min_order_qty INT NOT NULL DEFAULT 1 COMMENT '起订量',
    step_qty INT NOT NULL DEFAULT 1 COMMENT '订购步长：下单数量须为该值的整数倍',
    box_weight_kg DECIMAL(10,2) NOT NULL DEFAULT 0 COMMENT '单箱重量（kg）',
    box_volume_m3 DECIMAL(10,3) NOT NULL DEFAULT 0 COMMENT '单箱体积（m³）',
    equivalent_factor DECIMAL(10,2) NOT NULL DEFAULT 1 COMMENT '当量系数：小件=1、标准箱=3、大件=8',
    base_price DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '商品基础单价（元）',
    stock INT NOT NULL DEFAULT 0 COMMENT '当前库存',
    warning_threshold INT NOT NULL DEFAULT 0 COMMENT '库存预警阈值：库存小于等于该值时视为低库存',
    status VARCHAR(20) NOT NULL DEFAULT 'ON_SALE' COMMENT '上下架状态：ON_SALE 在售 / OFF_SALE 下架',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品表：含分类、条码、规格、换算率、起订量/步长、价格、库存与预警阈值';

-- 表：customer_price，客户专属价表，客户+商品唯一；无记录时下单回落商品基础价。
CREATE TABLE IF NOT EXISTS customer_price (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '客户专属价ID，主键自增',
    customer_id BIGINT NOT NULL COMMENT '客户ID，关联 customer.id',
    product_id BIGINT NOT NULL COMMENT '商品ID，关联 product.id',
    price DECIMAL(12,2) NOT NULL COMMENT '客户专属单价（元）',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    CONSTRAINT uk_customer_price UNIQUE (customer_id, product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='客户专属价表：(客户, 商品) 唯一；无记录时下单回落商品基础价';

-- 表：stock_log，库存流水表，记录每次变动的变动前/后数量、原因类型与关联单号。
CREATE TABLE IF NOT EXISTS stock_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '库存流水ID，主键自增',
    product_id BIGINT NOT NULL COMMENT '商品ID，关联 product.id',
    before_stock INT NOT NULL COMMENT '变动前库存',
    after_stock INT NOT NULL COMMENT '变动后库存',
    delta INT NOT NULL COMMENT '库存变动量：正数入库、负数出库',
    type VARCHAR(20) NOT NULL COMMENT '变动类型：ORDER 下单扣减 / CANCEL 取消回补 / ADJUST 人工盘点调整 / REPLENISH 补货入库',
    reason VARCHAR(255) COMMENT '变动原因',
    related_no VARCHAR(64) COMMENT '关联单号（如订单号）',
    operator_id BIGINT COMMENT '操作人ID（员工），关联 employee.id',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='库存流水表：记录每次库存变动的变动前/后数量、变动数量、原因类型与关联单号';

-- ---------------------------------------------------------------------
-- 交易
-- ---------------------------------------------------------------------
-- 表：cart_item，购物车表，客户+商品唯一，记录数量与勾选状态。
CREATE TABLE IF NOT EXISTS cart_item (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '购物车项ID，主键自增',
    customer_id BIGINT NOT NULL COMMENT '客户ID，关联 customer.id',
    product_id BIGINT NOT NULL COMMENT '商品ID，关联 product.id',
    quantity INT NOT NULL COMMENT '购买数量（箱）',
    checked TINYINT NOT NULL DEFAULT 1 COMMENT '是否勾选（参与下单）：0 否，1 是',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    CONSTRAINT uk_cart_item UNIQUE (customer_id, product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='购物车表：客户+商品唯一，记录数量与勾选状态';

-- 表：orders，订单表，含地址/联系人快照、状态、支付状态、配送日期、金额与货量汇总。
CREATE TABLE IF NOT EXISTS orders (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '订单ID，主键自增',
    order_no VARCHAR(40) NOT NULL COMMENT '订单号，业务唯一编号',
    customer_id BIGINT NOT NULL COMMENT '下单客户ID，关联 customer.id',
    address_id BIGINT NOT NULL COMMENT '收货地址ID，关联 customer_address.id',
    address_snapshot VARCHAR(255) COMMENT '收货地址快照（下单时的地址文本）',
    contact_name_snapshot VARCHAR(50) COMMENT '收货人姓名快照',
    contact_phone_snapshot VARCHAR(20) COMMENT '收货人电话快照',
    region_id BIGINT COMMENT '所属配送区域ID，关联 region.id',
    status VARCHAR(30) NOT NULL COMMENT '订单状态：PENDING_PAYMENT 待付款 / PENDING_ASSIGN 待分配 / ASSIGNED 已分车 / DELIVERING 配送中 / COMPLETED 已完成 / CANCELED 已取消 / ABNORMAL 异常（旧状态 PENDING_DELIVERY 仅兼容保留）',
    pay_status VARCHAR(20) NOT NULL DEFAULT 'UNPAID' COMMENT '支付状态：UNPAID 未支付 / PAID 已支付 / REFUNDED 已退款',
    delivery_date DATE COMMENT '期望配送日期',
    appointment_start DATETIME NULL COMMENT '预约送达开始时间',
    appointment_end DATETIME NULL COMMENT '预约送达结束时间',
    longitude DECIMAL(10,6) NULL COMMENT '收货地址经度快照，用于分单聚类',
    latitude DECIMAL(10,6) NULL COMMENT '收货地址纬度快照，用于分单聚类',
    equivalent_total DECIMAL(10,2) NOT NULL DEFAULT 0 COMMENT '订单总当量',
    wave_id BIGINT COMMENT '关联配送波次ID，未分配波次时为 NULL',
    total_amount DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '订单总金额（元）',
    total_boxes INT NOT NULL DEFAULT 0 COMMENT '订单总箱数',
    total_weight_kg DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '订单总重量（kg）',
    total_volume_m3 DECIMAL(12,3) NOT NULL DEFAULT 0 COMMENT '订单总体积（m³）',
    version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号，用于并发更新控制',
    pushed TINYINT NOT NULL DEFAULT 0 COMMENT '是否已推送（关联）到配送波次：0 否，1 是',
    origin VARCHAR(20) NOT NULL DEFAULT 'CUSTOMER' COMMENT '订单来源：CUSTOMER 客户下单 / ADMIN 管理员代下单',
    cancel_reason VARCHAR(255) COMMENT '取消原因，仅已取消订单有值',
    abnormal_reason VARCHAR(255) COMMENT '异常原因，仅异常订单有值',
    remark VARCHAR(255) COMMENT '订单备注',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '下单时间',
    CONSTRAINT uk_orders_order_no UNIQUE (order_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单表：含地址/联系人快照、状态、支付状态、配送日期、金额与货量汇总';

-- 表：order_item，订单明细表，保存下单时的商品名、单价、规格等快照，避免改价影响历史订单。
CREATE TABLE IF NOT EXISTS order_item (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '订单明细ID，主键自增',
    order_id BIGINT NOT NULL COMMENT '所属订单ID，关联 orders.id',
    product_id BIGINT NOT NULL COMMENT '商品ID，关联 product.id',
    product_name_snapshot VARCHAR(100) NOT NULL COMMENT '商品名称快照',
    unit_price_snapshot DECIMAL(12,2) NOT NULL COMMENT '成交单价快照（元/箱），可能为客户专属价',
    spec_snapshot VARCHAR(100) COMMENT '商品规格快照',
    quantity INT NOT NULL COMMENT '购买数量（箱）',
    amount DECIMAL(12,2) NOT NULL COMMENT '明细金额（元），等于单价 × 数量',
    box_weight_kg DECIMAL(10,2) NOT NULL DEFAULT 0 COMMENT '单箱重量（kg）快照',
    box_volume_m3 DECIMAL(10,3) NOT NULL DEFAULT 0 COMMENT '单箱体积（m³）快照',
    equivalent_factor DECIMAL(10,2) NOT NULL DEFAULT 1 COMMENT '当量系数快照',
    equivalent_total DECIMAL(10,2) NOT NULL DEFAULT 0 COMMENT '明细当量小计'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单明细表：保存下单时的商品名、单价、规格、当量等快照，避免改价影响历史订单';

-- 表：payment_record，支付记录表，支付单号唯一，记录支付方式、状态、回调报文与支付时间。
CREATE TABLE IF NOT EXISTS payment_record (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '支付记录ID，主键自增',
    payment_no VARCHAR(64) NOT NULL COMMENT '支付流水号，业务唯一编号',
    order_id BIGINT NOT NULL COMMENT '关联订单ID，关联 orders.id',
    amount DECIMAL(12,2) NOT NULL COMMENT '支付金额（元）',
    pay_method VARCHAR(20) NOT NULL DEFAULT 'MOCK' COMMENT '支付方式：MOCK 模拟支付（后续可扩展微信/支付宝）',
    pay_status VARCHAR(20) NOT NULL DEFAULT 'PAID' COMMENT '支付状态：UNPAID 未支付 / PAID 已支付 / REFUNDED 已退款',
    raw_payload TEXT COMMENT '第三方支付回调原始报文（JSON）',
    paid_at DATETIME COMMENT '支付完成时间，未支付时为 NULL',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    CONSTRAINT uk_payment_no UNIQUE (payment_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='支付记录表：支付单号唯一，记录支付方式、状态、回调报文与支付时间';

-- 表：order_status_log，订单状态日志表，记录订单状态流转的时间轴。
CREATE TABLE IF NOT EXISTS order_status_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '状态日志ID，主键自增',
    order_id BIGINT NOT NULL COMMENT '订单ID，关联 orders.id',
    from_status VARCHAR(30) COMMENT '变更前状态，订单首次创建时可为 NULL',
    to_status VARCHAR(30) NOT NULL COMMENT '变更后状态，取值见订单状态枚举',
    operator_id BIGINT COMMENT '操作人ID（员工或客户）',
    remark VARCHAR(255) COMMENT '备注（如流转原因、操作说明）',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '记录时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单状态日志表：记录订单状态流转的时间轴';

-- 表：delivery_review，配送评价表，商户对已完成订单的评价，一单一评。
CREATE TABLE IF NOT EXISTS delivery_review (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '评价ID，主键自增',
    order_id BIGINT NOT NULL COMMENT '订单ID，关联 orders.id，唯一（一单一评）',
    customer_id BIGINT NOT NULL COMMENT '商户ID，关联 customer.id，从订单取',
    vehicle_id BIGINT NULL COMMENT '车辆ID，关联 vehicle.id，从订单批次取',
    driver_id BIGINT NULL COMMENT '司机ID，关联 employee.id，从订单批次取',
    rating TINYINT NOT NULL COMMENT '评分，1–5 星',
    content VARCHAR(500) COMMENT '文字评价内容',
    tags VARCHAR(255) COMMENT '评价标签，逗号分隔（如：准时、态度好、包装完好）',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '评价时间',
    CONSTRAINT uk_delivery_review_order UNIQUE (order_id),
    CONSTRAINT chk_delivery_review_rating CHECK (rating BETWEEN 1 AND 5)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='配送评价表：商户对已完成订单的评价，一单一评';

-- ---------------------------------------------------------------------
-- 配送调度与履约
-- ---------------------------------------------------------------------
-- 表：vehicle，车辆表，车牌唯一，记录载重/容积上限、所属区域与默认司机。
CREATE TABLE IF NOT EXISTS vehicle (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '车辆ID，主键自增',
    plate_number VARCHAR(20) NOT NULL COMMENT '车牌号，唯一',
    load_capacity_kg DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '载重上限（kg）',
    volume_capacity_m3 DECIMAL(12,3) NOT NULL DEFAULT 0 COMMENT '容积上限（m³）',
    equivalent_capacity DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '当量上限：车辆单次最多可装载的当量总数',
    region_id BIGINT COMMENT '所属配送区域ID，关联 region.id',
    default_driver_id BIGINT COMMENT '默认司机ID，关联 employee.id',
    status VARCHAR(20) NOT NULL DEFAULT 'ENABLED' COMMENT '车辆状态：ENABLED 启用 / DISABLED 停用',
    CONSTRAINT uk_vehicle_plate UNIQUE (plate_number)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='车辆表：车牌唯一，记录载重/容积上限、所属区域与默认司机';

-- 表：delivery_wave，配送波次表，按日期/区域/车辆/司机汇总订单数、货量与装载率。
CREATE TABLE IF NOT EXISTS delivery_wave (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '波次ID，主键自增',
    wave_no VARCHAR(40) NOT NULL COMMENT '波次编号',
    delivery_date DATE COMMENT '配送日期',
    region_id BIGINT COMMENT '配送区域ID，关联 region.id',
    vehicle_id BIGINT COMMENT '车辆ID，关联 vehicle.id',
    driver_id BIGINT COMMENT '司机ID，关联 employee.id',
    order_count INT NOT NULL DEFAULT 0 COMMENT '波次包含的订单数量',
    total_boxes INT NOT NULL DEFAULT 0 COMMENT '总箱数',
    total_weight_kg DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '总重量（kg）',
    total_volume_m3 DECIMAL(12,3) NOT NULL DEFAULT 0 COMMENT '总体积（m³）',
    loaded_count INT NOT NULL DEFAULT 0 COMMENT '已装车条目数',
    loading_rate DECIMAL(6,2) NOT NULL DEFAULT 0 COMMENT '装载率',
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT '波次状态：PENDING 待处理 / READY 待发车 / DEPARTED 已发车 / COMPLETED 已完成 / VOID 已作废',
    algorithm_degraded TINYINT NOT NULL DEFAULT 0 COMMENT '是否算法降级：0 否，1 是（如手工分车或算法不可用）',
    version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号，用于并发控制',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='配送波次表：按日期/区域/车辆/司机汇总订单数、货量与装载率';

-- 表：wave_order，波次订单表，记录波次内站点的配送顺序、ETA 与晚点风险。
CREATE TABLE IF NOT EXISTS wave_order (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '波次订单ID，主键自增',
    wave_id BIGINT NOT NULL COMMENT '所属波次ID，关联 delivery_wave.id',
    order_id BIGINT NOT NULL COMMENT '订单ID，关联 orders.id',
    sort_no INT NOT NULL COMMENT '配送顺序号，从 1 开始递增',
    eta DATETIME COMMENT '预计送达时间（ETA）',
    distance_from_prev_km DECIMAL(10,2) NOT NULL DEFAULT 0 COMMENT '距上一站距离（km），首站为距仓库距离',
    duration_from_prev_min INT NOT NULL DEFAULT 0 COMMENT '距上一站行驶时长（分钟）',
    late_risk TINYINT NOT NULL DEFAULT 0 COMMENT '是否有迟到风险：0 否，1 是'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='波次订单表：记录波次内站点的配送顺序、ETA 与晚点风险';

-- 表：route，路线方案表，记录总里程、总耗时、折线坐标与算法参数。
CREATE TABLE IF NOT EXISTS route (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '路线方案ID，主键自增',
    wave_id BIGINT NOT NULL COMMENT '所属波次ID，关联 delivery_wave.id',
    version INT NOT NULL DEFAULT 1 COMMENT '路线版本号',
    total_distance_km DECIMAL(10,2) NOT NULL DEFAULT 0 COMMENT '路线总距离（km）',
    total_duration_min INT NOT NULL DEFAULT 0 COMMENT '路线总时长（分钟）',
    polyline TEXT COMMENT '路线折线（编码后的坐标串）',
    algorithm VARCHAR(50) COMMENT '使用的算法名称',
    algorithm_params VARCHAR(255) COMMENT '算法参数（JSON 字符串）',
    baseline_distance_km DECIMAL(10,2) COMMENT '基准方案距离（km），用于对比优化效果',
    improvement_percent DECIMAL(6,2) COMMENT '相对基准距离的优化百分比',
    compute_ms INT NOT NULL DEFAULT 0 COMMENT '算法计算耗时（ms）',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='路线方案表：记录总里程、总耗时、折线坐标与算法参数';

-- 表：route_task，排线任务表，记录排线任务状态、进度、报错与重试次数（当前仅有表和演示数据）。
CREATE TABLE IF NOT EXISTS route_task (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '排线任务ID，主键自增',
    wave_id BIGINT NOT NULL COMMENT '关联波次ID，关联 delivery_wave.id',
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT '任务状态：PENDING 排队中 / RUNNING 执行中 / SUCCESS 成功 / FAILED 失败',
    progress INT NOT NULL DEFAULT 0 COMMENT '执行进度，0~100 的百分比',
    error_message VARCHAR(500) COMMENT '失败原因，成功时为空',
    retry_count INT NOT NULL DEFAULT 0 COMMENT '重试次数',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='排线任务表：记录排线任务状态、进度、报错与重试次数（当前仅有表和演示数据）';

-- 表：loading_item，装车项表，按倒序装车序号记录波次商品、箱数、重量/体积与勾选状态。
CREATE TABLE IF NOT EXISTS loading_item (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '装车项ID，主键自增',
    wave_id BIGINT NOT NULL COMMENT '所属波次ID，关联 delivery_wave.id',
    order_id BIGINT NOT NULL COMMENT '订单ID，关联 orders.id',
    product_id BIGINT NOT NULL COMMENT '商品ID，关联 product.id',
    item_no INT NOT NULL COMMENT '装车项序号（按倒序装车顺序）',
    box_count INT NOT NULL COMMENT '箱数',
    weight_kg DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '重量（kg）',
    volume_m3 DECIMAL(12,3) NOT NULL DEFAULT 0 COMMENT '体积（m³）',
    checked TINYINT NOT NULL DEFAULT 0 COMMENT '是否已勾选装车：0 否，1 是',
    operator_id BIGINT COMMENT '装车操作人ID（员工），关联 employee.id',
    checked_at DATETIME COMMENT '装车勾选时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='装车项表：按倒序装车序号记录波次商品、箱数、重量/体积与勾选状态';

-- 表：delivery_proof，签收凭证表，记录签收人、签收时间、照片、备注与异常类型。
CREATE TABLE IF NOT EXISTS delivery_proof (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '签收凭证ID，主键自增',
    order_id BIGINT NOT NULL COMMENT '订单ID，关联 orders.id',
    wave_id BIGINT COMMENT '所属波次ID，关联 delivery_wave.id',
    receiver_name VARCHAR(50) COMMENT '签收人姓名',
    received_at DATETIME COMMENT '签收时间',
    photo_url VARCHAR(255) COMMENT '签收照片URL',
    remark VARCHAR(255) COMMENT '签收备注',
    abnormal_type VARCHAR(30) COMMENT '异常类型（如拒收、破损、少货）',
    submitter_id BIGINT COMMENT '提交人ID（员工），关联 employee.id'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='签收凭证表：记录签收人、签收时间、照片、备注与异常类型';

-- ---------------------------------------------------------------------
-- 系统
-- ---------------------------------------------------------------------
-- 表：sys_config，系统参数表，参数键唯一，区分内置参数与自定义参数。
CREATE TABLE IF NOT EXISTS sys_config (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '系统参数ID，主键自增',
    config_key VARCHAR(64) NOT NULL COMMENT '参数键，唯一',
    config_value VARCHAR(255) COMMENT '参数值',
    description VARCHAR(255) COMMENT '参数说明',
    built_in TINYINT NOT NULL DEFAULT 0 COMMENT '是否内置参数：0 否，1 是',
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    CONSTRAINT uk_sys_config_key UNIQUE (config_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统参数表：参数键唯一，区分内置参数与自定义参数';

-- 表：audit_log，操作日志表，记录操作人、操作类型、目标、改动前/后值、原因与 IP。
CREATE TABLE IF NOT EXISTS audit_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '操作日志ID，主键自增',
    operator_id BIGINT COMMENT '操作人ID（员工），关联 employee.id',
    action VARCHAR(50) NOT NULL COMMENT '操作类型，取值见 AuditAction 枚举',
    entity VARCHAR(50) COMMENT '目标实体名称',
    target_id BIGINT COMMENT '目标实体ID',
    before_value TEXT COMMENT '改动前值（JSON）',
    after_value TEXT COMMENT '改动后值（JSON）',
    reason VARCHAR(255) COMMENT '操作原因',
    ip VARCHAR(64) COMMENT '操作人IP地址',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='操作日志表：记录操作人、操作类型、目标、改动前/后值、原因与 IP';

CREATE INDEX idx_orders_customer_status_delivery ON orders (customer_id, status, delivery_date);
CREATE INDEX idx_order_item_order ON order_item (order_id);
CREATE INDEX idx_stock_log_product_created ON stock_log (product_id, created_at);
CREATE INDEX idx_wave_order_wave_sort ON wave_order (wave_id, sort_no);
CREATE INDEX idx_loading_item_wave_item ON loading_item (wave_id, item_no);
CREATE INDEX idx_delivery_review_vehicle_created ON delivery_review (vehicle_id, created_at);
