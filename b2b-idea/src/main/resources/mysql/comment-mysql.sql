-- =====================================================================
-- DineFlow 数据库表注释/字段注释补齐脚本（MySQL 8）。
-- 用途：给已经建好的数据库补上表级和列级 COMMENT（CREATE TABLE IF NOT EXISTS
--       不会更新已存在的表，所以需要单独执行本脚本）。
-- 说明：
--   - 可重复执行，幂等；只修改注释，不改变字段类型、约束、默认值和数据。
--   - 注释内容与 schema-mysql.sql 保持一致；以后改表结构时两处同步维护。
-- 执行方式（按库执行一次）：
--   mysql -u dineflow -p dineflow < src/main/resources/mysql/comment-mysql.sql
--   mysql -u dineflow -p dineflow_test < src/main/resources/mysql/comment-mysql.sql
-- =====================================================================

-- 统一使用 utf8mb4 连接字符集，避免中文注释乱码
SET NAMES utf8mb4;

-- ---------------------------------------------------------------------
-- 基础资料
-- ---------------------------------------------------------------------
ALTER TABLE `employee`
    MODIFY COLUMN `id` BIGINT AUTO_INCREMENT COMMENT '员工ID，主键自增',
    MODIFY COLUMN `name` VARCHAR(64) NOT NULL COMMENT '员工姓名',
    MODIFY COLUMN `username` VARCHAR(64) NOT NULL COMMENT '登录用户名，唯一',
    MODIFY COLUMN `password` VARCHAR(100) NOT NULL COMMENT '登录密码（BCrypt 加密后的哈希）',
    MODIFY COLUMN `phone` VARCHAR(20) COMMENT '联系电话',
    MODIFY COLUMN `role` VARCHAR(20) NOT NULL COMMENT '角色：OWNER 店主 / DISPATCHER 调度员 / DRIVER 司机 / LOADER 装卸工',
    MODIFY COLUMN `status` VARCHAR(20) NOT NULL DEFAULT 'ENABLED' COMMENT '账号状态：ENABLED 启用 / DISABLED 停用',
    MODIFY COLUMN `must_change_password` TINYINT NOT NULL DEFAULT 0 COMMENT '是否必须修改密码：0 否，1 是',
    MODIFY COLUMN `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    COMMENT = '员工表：店长/调度/司机/装卸工，账号唯一，密码使用 BCrypt 存储';

ALTER TABLE `customer`
    MODIFY COLUMN `id` BIGINT AUTO_INCREMENT COMMENT '客户ID，主键自增',
    MODIFY COLUMN `name` VARCHAR(100) NOT NULL COMMENT '客户（门店）名称',
    MODIFY COLUMN `contact_name` VARCHAR(50) COMMENT '联系人姓名',
    MODIFY COLUMN `phone` VARCHAR(20) NOT NULL COMMENT '手机号，同时作为登录账号，唯一',
    MODIFY COLUMN `password` VARCHAR(100) NOT NULL COMMENT '登录密码（BCrypt 加密后的哈希）',
    MODIFY COLUMN `region_id` BIGINT NOT NULL COMMENT '所属配送区域ID，关联 region.id',
    MODIFY COLUMN `business_open_time` VARCHAR(5) COMMENT '营业开始时间（HH:mm）',
    MODIFY COLUMN `business_close_time` VARCHAR(5) COMMENT '营业结束时间（HH:mm）',
    MODIFY COLUMN `status` VARCHAR(20) NOT NULL DEFAULT 'ENABLED' COMMENT '账号状态：ENABLED 启用 / DISABLED 停用',
    MODIFY COLUMN `has_arrears` TINYINT NOT NULL DEFAULT 0 COMMENT '是否存在欠款：0 否，1 是',
    MODIFY COLUMN `remark` VARCHAR(500) COMMENT '备注',
    MODIFY COLUMN `must_change_password` TINYINT NOT NULL DEFAULT 0 COMMENT '是否必须修改密码：0 否，1 是',
    MODIFY COLUMN `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    COMMENT = '客户表：商户/门店账号，手机号即登录账号且唯一，含区域、营业时间、欠款标记与状态';

ALTER TABLE `customer_address`
    MODIFY COLUMN `id` BIGINT AUTO_INCREMENT COMMENT '收货地址ID，主键自增',
    MODIFY COLUMN `customer_id` BIGINT NOT NULL COMMENT '所属客户ID，关联 customer.id',
    MODIFY COLUMN `name` VARCHAR(100) COMMENT '地址名称/标签（如：门店、仓库）',
    MODIFY COLUMN `detail_address` VARCHAR(255) NOT NULL COMMENT '详细收货地址',
    MODIFY COLUMN `contact_name` VARCHAR(50) COMMENT '收货联系人姓名',
    MODIFY COLUMN `phone` VARCHAR(20) COMMENT '收货联系人电话',
    MODIFY COLUMN `region_id` BIGINT NOT NULL COMMENT '所属配送区域ID，关联 region.id',
    MODIFY COLUMN `longitude` DECIMAL(10,6) COMMENT '经度',
    MODIFY COLUMN `latitude` DECIMAL(10,6) COMMENT '纬度',
    MODIFY COLUMN `is_default` TINYINT NOT NULL DEFAULT 0 COMMENT '是否默认地址：0 否，1 是',
    MODIFY COLUMN `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    COMMENT = '客户收货地址表：含所属区域、经纬度、联系人与默认地址标记';

ALTER TABLE `region`
    MODIFY COLUMN `id` BIGINT AUTO_INCREMENT COMMENT '区域ID，主键自增',
    MODIFY COLUMN `name` VARCHAR(50) NOT NULL COMMENT '区域名称',
    MODIFY COLUMN `depot_lng` DECIMAL(10,6) COMMENT '仓库/集散点经度',
    MODIFY COLUMN `depot_lat` DECIMAL(10,6) COMMENT '仓库/集散点纬度',
    MODIFY COLUMN `sort` INT NOT NULL DEFAULT 0 COMMENT '排序号，值越小越靠前',
    MODIFY COLUMN `status` VARCHAR(20) NOT NULL DEFAULT 'ENABLED' COMMENT '状态：ENABLED 启用 / DISABLED 停用',
    COMMENT = '配送区域表：含仓库/集散点坐标、排序号与启用状态';

-- ---------------------------------------------------------------------
-- 商品与价格
-- ---------------------------------------------------------------------
ALTER TABLE `product_category`
    MODIFY COLUMN `id` BIGINT AUTO_INCREMENT COMMENT '分类ID，主键自增',
    MODIFY COLUMN `name` VARCHAR(50) NOT NULL COMMENT '分类名称',
    MODIFY COLUMN `parent_id` BIGINT COMMENT '父分类ID，NULL 表示顶级分类',
    MODIFY COLUMN `sort` INT NOT NULL DEFAULT 0 COMMENT '排序号，值越小越靠前',
    MODIFY COLUMN `status` VARCHAR(20) NOT NULL DEFAULT 'ENABLED' COMMENT '状态：ENABLED 启用 / DISABLED 停用',
    MODIFY COLUMN `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    COMMENT = '商品分类表：支持父子层级、排序与启用状态';

ALTER TABLE `product`
    MODIFY COLUMN `id` BIGINT AUTO_INCREMENT COMMENT '商品ID，主键自增',
    MODIFY COLUMN `category_id` BIGINT NOT NULL COMMENT '所属分类ID，关联 product_category.id',
    MODIFY COLUMN `name` VARCHAR(100) NOT NULL COMMENT '商品名称',
    MODIFY COLUMN `barcode` VARCHAR(50) COMMENT '商品条码',
    MODIFY COLUMN `image_url` VARCHAR(255) COMMENT '商品图片URL',
    MODIFY COLUMN `unit` VARCHAR(20) COMMENT '计量单位（如：箱、瓶）',
    MODIFY COLUMN `spec` VARCHAR(100) COMMENT '规格描述',
    MODIFY COLUMN `conversion_rate` INT NOT NULL DEFAULT 1 COMMENT '换算率：1 个大单位折合的最小单位数',
    MODIFY COLUMN `min_order_qty` INT NOT NULL DEFAULT 1 COMMENT '起订量',
    MODIFY COLUMN `step_qty` INT NOT NULL DEFAULT 1 COMMENT '订购步长：下单数量须为该值的整数倍',
    MODIFY COLUMN `box_weight_kg` DECIMAL(10,2) NOT NULL DEFAULT 0 COMMENT '单箱重量（kg）',
    MODIFY COLUMN `box_volume_m3` DECIMAL(10,3) NOT NULL DEFAULT 0 COMMENT '单箱体积（m³）',
    MODIFY COLUMN `equivalent_factor` DECIMAL(10,2) NOT NULL DEFAULT 1 COMMENT '当量系数：小件=1、标准箱=3、大件=8',
    MODIFY COLUMN `base_price` DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '商品基础单价（元）',
    MODIFY COLUMN `stock` INT NOT NULL DEFAULT 0 COMMENT '当前库存',
    MODIFY COLUMN `warning_threshold` INT NOT NULL DEFAULT 0 COMMENT '库存预警阈值：库存小于等于该值时视为低库存',
    MODIFY COLUMN `status` VARCHAR(20) NOT NULL DEFAULT 'ON_SALE' COMMENT '上下架状态：ON_SALE 在售 / OFF_SALE 下架',
    MODIFY COLUMN `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    COMMENT = '商品表：含分类、条码、规格、换算率、起订量/步长、价格、库存与预警阈值';

ALTER TABLE `customer_price`
    MODIFY COLUMN `id` BIGINT AUTO_INCREMENT COMMENT '客户专属价ID，主键自增',
    MODIFY COLUMN `customer_id` BIGINT NOT NULL COMMENT '客户ID，关联 customer.id',
    MODIFY COLUMN `product_id` BIGINT NOT NULL COMMENT '商品ID，关联 product.id',
    MODIFY COLUMN `price` DECIMAL(12,2) NOT NULL COMMENT '客户专属单价（元）',
    MODIFY COLUMN `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    COMMENT = '客户专属价表：(客户, 商品) 唯一；无记录时下单回落商品基础价';

ALTER TABLE `stock_log`
    MODIFY COLUMN `id` BIGINT AUTO_INCREMENT COMMENT '库存流水ID，主键自增',
    MODIFY COLUMN `product_id` BIGINT NOT NULL COMMENT '商品ID，关联 product.id',
    MODIFY COLUMN `before_stock` INT NOT NULL COMMENT '变动前库存',
    MODIFY COLUMN `after_stock` INT NOT NULL COMMENT '变动后库存',
    MODIFY COLUMN `delta` INT NOT NULL COMMENT '库存变动量：正数入库、负数出库',
    MODIFY COLUMN `type` VARCHAR(20) NOT NULL COMMENT '变动类型：ORDER 下单扣减 / CANCEL 取消回补 / ADJUST 人工盘点调整 / REPLENISH 补货入库',
    MODIFY COLUMN `reason` VARCHAR(255) COMMENT '变动原因',
    MODIFY COLUMN `related_no` VARCHAR(64) COMMENT '关联单号（如订单号）',
    MODIFY COLUMN `operator_id` BIGINT COMMENT '操作人ID（员工），关联 employee.id',
    MODIFY COLUMN `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    COMMENT = '库存流水表：记录每次库存变动的变动前/后数量、变动数量、原因类型与关联单号';

-- ---------------------------------------------------------------------
-- 交易
-- ---------------------------------------------------------------------
ALTER TABLE `cart_item`
    MODIFY COLUMN `id` BIGINT AUTO_INCREMENT COMMENT '购物车项ID，主键自增',
    MODIFY COLUMN `customer_id` BIGINT NOT NULL COMMENT '客户ID，关联 customer.id',
    MODIFY COLUMN `product_id` BIGINT NOT NULL COMMENT '商品ID，关联 product.id',
    MODIFY COLUMN `quantity` INT NOT NULL COMMENT '购买数量（箱）',
    MODIFY COLUMN `checked` TINYINT NOT NULL DEFAULT 1 COMMENT '是否勾选（参与下单）：0 否，1 是',
    MODIFY COLUMN `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    COMMENT = '购物车表：客户+商品唯一，记录数量与勾选状态';

ALTER TABLE `orders`
    MODIFY COLUMN `id` BIGINT AUTO_INCREMENT COMMENT '订单ID，主键自增',
    MODIFY COLUMN `order_no` VARCHAR(40) NOT NULL COMMENT '订单号，业务唯一编号',
    MODIFY COLUMN `customer_id` BIGINT NOT NULL COMMENT '下单客户ID，关联 customer.id',
    MODIFY COLUMN `address_id` BIGINT NOT NULL COMMENT '收货地址ID，关联 customer_address.id',
    MODIFY COLUMN `address_snapshot` VARCHAR(255) COMMENT '收货地址快照（下单时的地址文本）',
    MODIFY COLUMN `contact_name_snapshot` VARCHAR(50) COMMENT '收货人姓名快照',
    MODIFY COLUMN `contact_phone_snapshot` VARCHAR(20) COMMENT '收货人电话快照',
    MODIFY COLUMN `region_id` BIGINT COMMENT '所属配送区域ID，关联 region.id',
    MODIFY COLUMN `status` VARCHAR(30) NOT NULL COMMENT '订单状态：PENDING_PAYMENT 待付款 / PENDING_ASSIGN 待分配 / ASSIGNED 已分车 / DELIVERING 配送中 / COMPLETED 已完成 / CANCELED 已取消 / ABNORMAL 异常（旧状态 PENDING_DELIVERY 仅兼容保留）',
    MODIFY COLUMN `pay_status` VARCHAR(20) NOT NULL DEFAULT 'UNPAID' COMMENT '支付状态：UNPAID 未支付 / PAID 已支付 / REFUNDED 已退款',
    MODIFY COLUMN `delivery_date` DATE COMMENT '期望配送日期',
    MODIFY COLUMN `appointment_start` DATETIME NULL COMMENT '预约送达开始时间',
    MODIFY COLUMN `appointment_end` DATETIME NULL COMMENT '预约送达结束时间',
    MODIFY COLUMN `longitude` DECIMAL(10,6) NULL COMMENT '收货地址经度快照，用于分单聚类',
    MODIFY COLUMN `latitude` DECIMAL(10,6) NULL COMMENT '收货地址纬度快照，用于分单聚类',
    MODIFY COLUMN `equivalent_total` DECIMAL(10,2) NOT NULL DEFAULT 0 COMMENT '订单总当量',
    MODIFY COLUMN `wave_id` BIGINT COMMENT '关联配送波次ID，未分配波次时为 NULL',
    MODIFY COLUMN `total_amount` DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '订单总金额（元）',
    MODIFY COLUMN `total_boxes` INT NOT NULL DEFAULT 0 COMMENT '订单总箱数',
    MODIFY COLUMN `total_weight_kg` DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '订单总重量（kg）',
    MODIFY COLUMN `total_volume_m3` DECIMAL(12,3) NOT NULL DEFAULT 0 COMMENT '订单总体积（m³）',
    MODIFY COLUMN `version` INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号，用于并发更新控制',
    MODIFY COLUMN `pushed` TINYINT NOT NULL DEFAULT 0 COMMENT '是否已推送（关联）到配送波次：0 否，1 是',
    MODIFY COLUMN `origin` VARCHAR(20) NOT NULL DEFAULT 'CUSTOMER' COMMENT '订单来源：CUSTOMER 客户下单 / ADMIN 管理员代下单',
    MODIFY COLUMN `cancel_reason` VARCHAR(255) COMMENT '取消原因，仅已取消订单有值',
    MODIFY COLUMN `abnormal_reason` VARCHAR(255) COMMENT '异常原因，仅异常订单有值',
    MODIFY COLUMN `remark` VARCHAR(255) COMMENT '订单备注',
    MODIFY COLUMN `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '下单时间',
    COMMENT = '订单表：含地址/联系人快照、状态、支付状态、配送日期、金额与货量汇总';

ALTER TABLE `order_item`
    MODIFY COLUMN `id` BIGINT AUTO_INCREMENT COMMENT '订单明细ID，主键自增',
    MODIFY COLUMN `order_id` BIGINT NOT NULL COMMENT '所属订单ID，关联 orders.id',
    MODIFY COLUMN `product_id` BIGINT NOT NULL COMMENT '商品ID，关联 product.id',
    MODIFY COLUMN `product_name_snapshot` VARCHAR(100) NOT NULL COMMENT '商品名称快照',
    MODIFY COLUMN `unit_price_snapshot` DECIMAL(12,2) NOT NULL COMMENT '成交单价快照（元/箱），可能为客户专属价',
    MODIFY COLUMN `spec_snapshot` VARCHAR(100) COMMENT '商品规格快照',
    MODIFY COLUMN `quantity` INT NOT NULL COMMENT '购买数量（箱）',
    MODIFY COLUMN `amount` DECIMAL(12,2) NOT NULL COMMENT '明细金额（元），等于单价 × 数量',
    MODIFY COLUMN `box_weight_kg` DECIMAL(10,2) NOT NULL DEFAULT 0 COMMENT '单箱重量（kg）快照',
    MODIFY COLUMN `box_volume_m3` DECIMAL(10,3) NOT NULL DEFAULT 0 COMMENT '单箱体积（m³）快照',
    MODIFY COLUMN `equivalent_factor` DECIMAL(10,2) NOT NULL DEFAULT 1 COMMENT '当量系数快照',
    MODIFY COLUMN `equivalent_total` DECIMAL(10,2) NOT NULL DEFAULT 0 COMMENT '明细当量小计',
    COMMENT = '订单明细表：保存下单时的商品名、单价、规格、当量等快照，避免改价影响历史订单';

ALTER TABLE `payment_record`
    MODIFY COLUMN `id` BIGINT AUTO_INCREMENT COMMENT '支付记录ID，主键自增',
    MODIFY COLUMN `payment_no` VARCHAR(64) NOT NULL COMMENT '支付流水号，业务唯一编号',
    MODIFY COLUMN `order_id` BIGINT NOT NULL COMMENT '关联订单ID，关联 orders.id',
    MODIFY COLUMN `amount` DECIMAL(12,2) NOT NULL COMMENT '支付金额（元）',
    MODIFY COLUMN `pay_method` VARCHAR(20) NOT NULL DEFAULT 'MOCK' COMMENT '支付方式：MOCK 模拟支付（后续可扩展微信/支付宝）',
    MODIFY COLUMN `pay_status` VARCHAR(20) NOT NULL DEFAULT 'PAID' COMMENT '支付状态：UNPAID 未支付 / PAID 已支付 / REFUNDED 已退款',
    MODIFY COLUMN `raw_payload` TEXT COMMENT '第三方支付回调原始报文（JSON）',
    MODIFY COLUMN `paid_at` DATETIME COMMENT '支付完成时间，未支付时为 NULL',
    MODIFY COLUMN `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    COMMENT = '支付记录表：支付单号唯一，记录支付方式、状态、回调报文与支付时间';

ALTER TABLE `order_status_log`
    MODIFY COLUMN `id` BIGINT AUTO_INCREMENT COMMENT '状态日志ID，主键自增',
    MODIFY COLUMN `order_id` BIGINT NOT NULL COMMENT '订单ID，关联 orders.id',
    MODIFY COLUMN `from_status` VARCHAR(30) COMMENT '变更前状态，订单首次创建时可为 NULL',
    MODIFY COLUMN `to_status` VARCHAR(30) NOT NULL COMMENT '变更后状态，取值见订单状态枚举',
    MODIFY COLUMN `operator_id` BIGINT COMMENT '操作人ID（员工或客户）',
    MODIFY COLUMN `remark` VARCHAR(255) COMMENT '备注（如流转原因、操作说明）',
    MODIFY COLUMN `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '记录时间',
    COMMENT = '订单状态日志表：记录订单状态流转的时间轴';

ALTER TABLE `delivery_review`
    MODIFY COLUMN `id` BIGINT AUTO_INCREMENT COMMENT '评价ID，主键自增',
    MODIFY COLUMN `order_id` BIGINT NOT NULL COMMENT '订单ID，关联 orders.id，唯一（一单一评）',
    MODIFY COLUMN `customer_id` BIGINT NOT NULL COMMENT '商户ID，关联 customer.id，从订单取',
    MODIFY COLUMN `vehicle_id` BIGINT NULL COMMENT '车辆ID，关联 vehicle.id，从订单批次取',
    MODIFY COLUMN `driver_id` BIGINT NULL COMMENT '司机ID，关联 employee.id，从订单批次取',
    MODIFY COLUMN `rating` TINYINT NOT NULL COMMENT '评分，1–5 星',
    MODIFY COLUMN `content` VARCHAR(500) COMMENT '文字评价内容',
    MODIFY COLUMN `tags` VARCHAR(255) COMMENT '评价标签，逗号分隔（如：准时、态度好、包装完好）',
    MODIFY COLUMN `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '评价时间',
    COMMENT = '配送评价表：商户对已完成订单的评价，一单一评';

-- ---------------------------------------------------------------------
-- 配送调度与履约
-- ---------------------------------------------------------------------
ALTER TABLE `vehicle`
    MODIFY COLUMN `id` BIGINT AUTO_INCREMENT COMMENT '车辆ID，主键自增',
    MODIFY COLUMN `plate_number` VARCHAR(20) NOT NULL COMMENT '车牌号，唯一',
    MODIFY COLUMN `load_capacity_kg` DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '载重上限（kg）',
    MODIFY COLUMN `volume_capacity_m3` DECIMAL(12,3) NOT NULL DEFAULT 0 COMMENT '容积上限（m³）',
    MODIFY COLUMN `equivalent_capacity` DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '当量上限：车辆单次最多可装载的当量总数',
    MODIFY COLUMN `region_id` BIGINT COMMENT '所属配送区域ID，关联 region.id',
    MODIFY COLUMN `default_driver_id` BIGINT COMMENT '默认司机ID，关联 employee.id',
    MODIFY COLUMN `status` VARCHAR(20) NOT NULL DEFAULT 'ENABLED' COMMENT '车辆状态：ENABLED 启用 / DISABLED 停用',
    COMMENT = '车辆表：车牌唯一，记录载重/容积上限、所属区域与默认司机';

ALTER TABLE `delivery_wave`
    MODIFY COLUMN `id` BIGINT AUTO_INCREMENT COMMENT '波次ID，主键自增',
    MODIFY COLUMN `wave_no` VARCHAR(40) NOT NULL COMMENT '波次编号',
    MODIFY COLUMN `delivery_date` DATE COMMENT '配送日期',
    MODIFY COLUMN `region_id` BIGINT COMMENT '配送区域ID，关联 region.id',
    MODIFY COLUMN `vehicle_id` BIGINT COMMENT '车辆ID，关联 vehicle.id',
    MODIFY COLUMN `driver_id` BIGINT COMMENT '司机ID，关联 employee.id',
    MODIFY COLUMN `order_count` INT NOT NULL DEFAULT 0 COMMENT '波次包含的订单数量',
    MODIFY COLUMN `total_boxes` INT NOT NULL DEFAULT 0 COMMENT '总箱数',
    MODIFY COLUMN `total_weight_kg` DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '总重量（kg）',
    MODIFY COLUMN `total_volume_m3` DECIMAL(12,3) NOT NULL DEFAULT 0 COMMENT '总体积（m³）',
    MODIFY COLUMN `loaded_count` INT NOT NULL DEFAULT 0 COMMENT '已装车条目数',
    MODIFY COLUMN `loading_rate` DECIMAL(6,2) NOT NULL DEFAULT 0 COMMENT '装载率',
    MODIFY COLUMN `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT '波次状态：PENDING 待处理 / READY 待发车 / DEPARTED 已发车 / COMPLETED 已完成 / VOID 已作废',
    MODIFY COLUMN `algorithm_degraded` TINYINT NOT NULL DEFAULT 0 COMMENT '是否算法降级：0 否，1 是（如手工分车或算法不可用）',
    MODIFY COLUMN `version` INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号，用于并发控制',
    MODIFY COLUMN `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    COMMENT = '配送波次表：按日期/区域/车辆/司机汇总订单数、货量与装载率';

ALTER TABLE `wave_order`
    MODIFY COLUMN `id` BIGINT AUTO_INCREMENT COMMENT '波次订单ID，主键自增',
    MODIFY COLUMN `wave_id` BIGINT NOT NULL COMMENT '所属波次ID，关联 delivery_wave.id',
    MODIFY COLUMN `order_id` BIGINT NOT NULL COMMENT '订单ID，关联 orders.id',
    MODIFY COLUMN `sort_no` INT NOT NULL COMMENT '配送顺序号，从 1 开始递增',
    MODIFY COLUMN `eta` DATETIME COMMENT '预计送达时间（ETA）',
    MODIFY COLUMN `distance_from_prev_km` DECIMAL(10,2) NOT NULL DEFAULT 0 COMMENT '距上一站距离（km），首站为距仓库距离',
    MODIFY COLUMN `duration_from_prev_min` INT NOT NULL DEFAULT 0 COMMENT '距上一站行驶时长（分钟）',
    MODIFY COLUMN `late_risk` TINYINT NOT NULL DEFAULT 0 COMMENT '是否有迟到风险：0 否，1 是',
    COMMENT = '波次订单表：记录波次内站点的配送顺序、ETA 与晚点风险';

ALTER TABLE `route`
    MODIFY COLUMN `id` BIGINT AUTO_INCREMENT COMMENT '路线方案ID，主键自增',
    MODIFY COLUMN `wave_id` BIGINT NOT NULL COMMENT '所属波次ID，关联 delivery_wave.id',
    MODIFY COLUMN `version` INT NOT NULL DEFAULT 1 COMMENT '路线版本号',
    MODIFY COLUMN `total_distance_km` DECIMAL(10,2) NOT NULL DEFAULT 0 COMMENT '路线总距离（km）',
    MODIFY COLUMN `total_duration_min` INT NOT NULL DEFAULT 0 COMMENT '路线总时长（分钟）',
    MODIFY COLUMN `polyline` TEXT COMMENT '路线折线（编码后的坐标串）',
    MODIFY COLUMN `algorithm` VARCHAR(50) COMMENT '使用的算法名称',
    MODIFY COLUMN `algorithm_params` VARCHAR(255) COMMENT '算法参数（JSON 字符串）',
    MODIFY COLUMN `baseline_distance_km` DECIMAL(10,2) COMMENT '基准方案距离（km），用于对比优化效果',
    MODIFY COLUMN `improvement_percent` DECIMAL(6,2) COMMENT '相对基准距离的优化百分比',
    MODIFY COLUMN `compute_ms` INT NOT NULL DEFAULT 0 COMMENT '算法计算耗时（ms）',
    MODIFY COLUMN `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    COMMENT = '路线方案表：记录总里程、总耗时、折线坐标与算法参数';

ALTER TABLE `route_task`
    MODIFY COLUMN `id` BIGINT AUTO_INCREMENT COMMENT '排线任务ID，主键自增',
    MODIFY COLUMN `wave_id` BIGINT NOT NULL COMMENT '关联波次ID，关联 delivery_wave.id',
    MODIFY COLUMN `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT '任务状态：PENDING 排队中 / RUNNING 执行中 / SUCCESS 成功 / FAILED 失败',
    MODIFY COLUMN `progress` INT NOT NULL DEFAULT 0 COMMENT '执行进度，0~100 的百分比',
    MODIFY COLUMN `error_message` VARCHAR(500) COMMENT '失败原因，成功时为空',
    MODIFY COLUMN `retry_count` INT NOT NULL DEFAULT 0 COMMENT '重试次数',
    MODIFY COLUMN `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    COMMENT = '排线任务表：记录排线任务状态、进度、报错与重试次数（当前仅有表和演示数据）';

ALTER TABLE `loading_item`
    MODIFY COLUMN `id` BIGINT AUTO_INCREMENT COMMENT '装车项ID，主键自增',
    MODIFY COLUMN `wave_id` BIGINT NOT NULL COMMENT '所属波次ID，关联 delivery_wave.id',
    MODIFY COLUMN `order_id` BIGINT NOT NULL COMMENT '订单ID，关联 orders.id',
    MODIFY COLUMN `product_id` BIGINT NOT NULL COMMENT '商品ID，关联 product.id',
    MODIFY COLUMN `item_no` INT NOT NULL COMMENT '装车项序号（按倒序装车顺序）',
    MODIFY COLUMN `box_count` INT NOT NULL COMMENT '箱数',
    MODIFY COLUMN `weight_kg` DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '重量（kg）',
    MODIFY COLUMN `volume_m3` DECIMAL(12,3) NOT NULL DEFAULT 0 COMMENT '体积（m³）',
    MODIFY COLUMN `checked` TINYINT NOT NULL DEFAULT 0 COMMENT '是否已勾选装车：0 否，1 是',
    MODIFY COLUMN `operator_id` BIGINT COMMENT '装车操作人ID（员工），关联 employee.id',
    MODIFY COLUMN `checked_at` DATETIME COMMENT '装车勾选时间',
    COMMENT = '装车项表：按倒序装车序号记录波次商品、箱数、重量/体积与勾选状态';

ALTER TABLE `delivery_proof`
    MODIFY COLUMN `id` BIGINT AUTO_INCREMENT COMMENT '签收凭证ID，主键自增',
    MODIFY COLUMN `order_id` BIGINT NOT NULL COMMENT '订单ID，关联 orders.id',
    MODIFY COLUMN `wave_id` BIGINT COMMENT '所属波次ID，关联 delivery_wave.id',
    MODIFY COLUMN `receiver_name` VARCHAR(50) COMMENT '签收人姓名',
    MODIFY COLUMN `received_at` DATETIME COMMENT '签收时间',
    MODIFY COLUMN `photo_url` VARCHAR(255) COMMENT '签收照片URL',
    MODIFY COLUMN `remark` VARCHAR(255) COMMENT '签收备注',
    MODIFY COLUMN `abnormal_type` VARCHAR(30) COMMENT '异常类型（如拒收、破损、少货）',
    MODIFY COLUMN `submitter_id` BIGINT COMMENT '提交人ID（员工），关联 employee.id',
    COMMENT = '签收凭证表：记录签收人、签收时间、照片、备注与异常类型';

-- ---------------------------------------------------------------------
-- 系统
-- ---------------------------------------------------------------------
ALTER TABLE `sys_config`
    MODIFY COLUMN `id` BIGINT AUTO_INCREMENT COMMENT '系统参数ID，主键自增',
    MODIFY COLUMN `config_key` VARCHAR(64) NOT NULL COMMENT '参数键，唯一',
    MODIFY COLUMN `config_value` VARCHAR(255) COMMENT '参数值',
    MODIFY COLUMN `description` VARCHAR(255) COMMENT '参数说明',
    MODIFY COLUMN `built_in` TINYINT NOT NULL DEFAULT 0 COMMENT '是否内置参数：0 否，1 是',
    MODIFY COLUMN `updated_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    COMMENT = '系统参数表：参数键唯一，区分内置参数与自定义参数';

ALTER TABLE `audit_log`
    MODIFY COLUMN `id` BIGINT AUTO_INCREMENT COMMENT '操作日志ID，主键自增',
    MODIFY COLUMN `operator_id` BIGINT COMMENT '操作人ID（员工），关联 employee.id',
    MODIFY COLUMN `action` VARCHAR(50) NOT NULL COMMENT '操作类型，取值见 AuditAction 枚举',
    MODIFY COLUMN `entity` VARCHAR(50) COMMENT '目标实体名称',
    MODIFY COLUMN `target_id` BIGINT COMMENT '目标实体ID',
    MODIFY COLUMN `before_value` TEXT COMMENT '改动前值（JSON）',
    MODIFY COLUMN `after_value` TEXT COMMENT '改动后值（JSON）',
    MODIFY COLUMN `reason` VARCHAR(255) COMMENT '操作原因',
    MODIFY COLUMN `ip` VARCHAR(64) COMMENT '操作人IP地址',
    MODIFY COLUMN `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
    COMMENT = '操作日志表：记录操作人、操作类型、目标、改动前/后值、原因与 IP';
