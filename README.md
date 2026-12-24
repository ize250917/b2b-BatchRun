# 批运 BatchRun · B端同城批量履约调度平台

> 给小型同城配送服务商做批量派单：商户小程序下单，平台夜间自动汇总，按「当量 + 地理聚类」分车，司机按路线配送，商户评价，AI 客服全程可查可改。
>
> ⚠️ 以上是产品完整形态。当前实际进度以第 1 节为准：**评价、Redis 已完成；自动分单/路线、RAG 尚未开发**。

## 0. 项目简介

批运面向中小同城配送服务商，把「一批订单怎么快速分车、怎么跟踪、怎么处理异常」做成一条完整链路：

- 商户在微信小程序里浏览商品、加购物车、下单并完成模拟支付；
- 平台每天在截单时间（默认 23:59）自动汇总当日已支付订单；（规划中）
- 按货物「当量系数」和收货地址「地理聚类」把订单分成若干配送批次；（规划中）
- 每辆车按预约时间顺序装车、配送，管理端可查看批次、车辆和地图路线；（规划中）
- 商户在订单完成后对配送服务评价；
- AI 客服可以查询实时订单、触发异常改派，复杂问题转人工；RAG 知识问答规划中。

### 核心能力

| 模块 | 能力 | 当前状态 |
|---|---|---|
| 商户小程序 | 登录、商品/购物车/地址、下单、模拟支付、我的订单、详情、取消/删除、评价、智能客服 | ✅ 已完成（含评价页） |
| 管理端 | 商户、商品、库存、区域、车辆、订单列表/详情、状态流转、手工分车、评价管理、系统设置/审计 | ✅ 已完成（含评价管理）；批次/路线页未做 |
| 智能调度 | 当量系数、车辆当量上限、K-Means 地理聚类、按预约时间贪心装车、23:59 定时汇总、地图路线展示 | ❌ 未开始（暂缓） |
| AI 客服 | 按订单号查实时状态、异常改派、关键词转人工 | ✅ 基础版；RAG、多轮会话未做 |
| 评价与缓存 | 商户对完成订单评价、评价汇总、订单状态/评价热点 Redis 缓存 | ✅ 已完成 |
| 基础设施 | JWT 登录与角色权限、MySQL 事务、统一响应/异常/审计 | ✅ 已完成 |

### 设计取舍

- **不做三维装箱**：用「当量系数 + 车辆当量上限」代替复杂体积约束，中小服务商够用。
- **不自研 TSP**：聚类和装车自己写，最优路线交给高德等成熟地图服务，只做展示。
- **不做真实支付**：模拟支付跑通订单生命周期，真实微信支付后续再接。

### 技术栈

Java 21 · Spring Boot 3.5 · Spring Security + JWT · MyBatis-Plus · MySQL 8 · Redis（待接入） · Vue 3 · Element Plus · 原生微信小程序 · Python · FastAPI · LangChain

---

## 1. 开发进度

> 以下是当前实际开发状态，不是产品能力边界。状态图例：✅ 已完成 · ❌ 未开始 · ⏸ 暂缓

| 顺序 | 阶段 | 做什么 | 状态 |
|---|---|---|---|
| — | 基础底座 | 登录、商户、商品、库存、区域、车辆 | ✅ 后端 + 管理端页面 |
| — | 小程序基础 | 商品、购物车、地址、下单、模拟支付 | ✅ |
| **1** | **管理端订单** | 订单列表、详情、状态流转、手工分车 | ✅ 后端 + 页面完成 |
| **2** | **小程序订单** | 我的订单、详情、删除、按单号查询、改派 | ✅ 后端 + 小程序页面 |
| **3** | **评价** | 商户对完成订单评价、管理端评价列表/汇总 | ✅ 后端 + 管理端页面 + 小程序评价页 |
| **4** | **Redis** | 订单详情（状态）、评价汇总缓存 | ✅ 后端完成（含降级与测试） |
| **5** | **智能客服** | Java 网关 + Python/LangChain + 小程序聊天页 | ✅ 基础版；多轮会话/RAG 未做（见 8.5） |
| **6** | **分单/路线** | K-Means、当量装车、波次、地图 | ⏸ 暂缓（待办见第 9 节） |

**当前：基础底座、管理端/小程序订单、评价、Redis 缓存、当量字段、智能客服基础版已完成；下一步做智能客服增强或分单/路线；RAG 按后续计划推进。**

---

## 2. 环境与基线

### 2.1 技术栈

| 部分 | 技术 |
|---|---|
| 后端 | Java 21 · Spring Boot 3.5 · MyBatis-Plus · Spring Security + JWT |
| 数据库 | MySQL 8（唯一数据源） |
| 管理端 | Vue 3 + Element Plus（`b2b-web`） |
| 用户端 | 原生微信小程序（`b2b-miniprogram`） |

### 2.2 启动后端

先设置环境变量（**不要写进代码/仓库**）：

```bash
# Git Bash
export MYSQL_PASSWORD='你的数据库密码'
export JWT_SECRET="$(openssl rand -base64 48)"
# Java → Python 内部鉴权共享密钥，必须与 b2b-agent/.env 的 AGENT_SECRET 一致
export AGENT_SECRET="$(openssl rand -base64 32)"
```

```powershell
# PowerShell
$env:MYSQL_PASSWORD="你的数据库密码"
$env:JWT_SECRET="$(openssl rand -base64 48)"
$env:AGENT_SECRET="你的内部共享密钥（与 b2b-agent/.env 一致）"
```

IDEA：Run → Edit Configurations → Environment variables，填入上面三个变量（`AGENT_SECRET` 与 `b2b-agent/.env` 保持一致）。

```bash
cd F:/idea-project/b2b-take/b2b-idea

# 首次：建库 + 建账号（先把 create-database.sql 里的 CHANGE_ME_STRONG_PASSWORD 改成你的密码）
mysql -u root -p < src/main/resources/mysql/create-database.sql

# 首次：建表
mysql -u dineflow -p dineflow < src/main/resources/mysql/schema-mysql.sql

# 需要演示数据时
mysql -u dineflow -p dineflow < src/main/resources/mysql/seed-mysql.sql

# 启动（需要 MYSQL_PASSWORD / JWT_SECRET / AGENT_SECRET）
mvn spring-boot:run
```

> 已有 `dineflow` 用户时，`CREATE USER IF NOT EXISTS` 不会改密码；需要时执行：
> ```sql
> ALTER USER 'dineflow'@'localhost' IDENTIFIED BY '你的新密码';
> ```

- 后端：`http://localhost:8080`
- 健康检查：`GET /api/health`
- 当前没有 H2，也不再使用 `schema.sql` / `application-mysql.yml`。

### 2.3 测试

测试使用独立 MySQL 库 `dineflow_test`：

```bash
# 首次
mysql -u root -p < src/main/resources/mysql/create-test-database.sql
mysql -u dineflow -p dineflow_test < src/main/resources/mysql/schema-mysql.sql

# 跑测试（设置测试库密码；测试 JWT 有专用兜底）
cd F:/idea-project/b2b-take/b2b-idea
MYSQL_PASSWORD='你的测试库密码' mvn test
```

当前 132 个测试全绿。测试数据由 `src/test/java/com/dineflow/seed/DataSeeder.java` 在空库时写入。

### 2.4 演示账号

| 入口 | 账号 | 密码 | 角色 |
|---|---|---|---|
| 管理端 | `admin` | `123456` | OWNER |
| 管理端 | `dispatcher` | `123456` | DISPATCHER |
| 小程序 | `13800000001` ~ `13800000030` | `123456` | CUSTOMER |

---

## 3. 已完成模块速查

已完成模块不逐个展开，只列接口和代码位置；需要改的时候按位置找。

| 模块 | 接口 | 代码位置 |
|---|---|---|
| 认证 | `POST /api/auth/login`、`GET /api/auth/me`、`POST /api/auth/password` | `security/AuthController`、`AuthService`、`JwtAuthFilter` |
| 员工/系统 | `/api/admin/employees/**`、`/api/admin/sys-configs`、`/api/admin/audit-logs` | `system/EmployeeController`、`SysConfigController`、`AuditLogController` |
| 商户/地址 | `/api/admin/customers/**` | `customer/CustomerController`、`CustomerService`、`CustomerAddressService` |
| 商品/分类/库存 | `/api/admin/products/**`、`/api/admin/product-categories/**`、`/api/admin/stock-logs` | `product/ProductController`、`CategoryController`、`StockService` |
| 区域/车辆 | `/api/admin/regions/**`、`/api/admin/vehicles/**` | `dispatch/RegionController`、`VehicleController` |
| 小程序商品 | `GET /api/mobile/categories`、`GET /api/mobile/products`、`GET /api/mobile/products/{id}` | `mobile/MobileCatalogController`、`MobileCatalogService` |
| 小程序购物车 | `/api/mobile/cart/**` | `mobile/MobileCartController`、`MobileCartService` |
| 小程序地址 | `/api/mobile/addresses/**` | `mobile/MobileAddressController`、`customer/CustomerAddressService` |
| 小程序下单 | `POST /api/mobile/orders` | `order/MobileOrderController`、`MobileOrderService` |
| 小程序支付 | `POST /api/mobile/orders/{id}/pay` | `payment/MobilePaymentService` |
| 小程序我的订单 | `GET /api/mobile/orders`、`GET /api/mobile/orders/{id}`、`DELETE /api/mobile/orders/{id}` | `order/MobileOrderController`、`MobileOrderQueryService`、`MobileOrderService` |
| 小程序订单工具 | `GET /api/mobile/orders/by-no/{orderNo}`、`POST /api/mobile/orders/by-no/{orderNo}/reassign` | `order/MobileOrderController`、`MobileOrderQueryService`、`MobileOrderService` |
| 小程序页面 | 登录/商品/购物车/我的订单/订单详情/确认订单/支付 | `b2b-miniprogram/pages/` |

---

## 4. 管理端订单 ✅

### 4.1 总览

| 方法 | 路径 | 作用 |
|---|---|---|
| GET | `/api/admin/tasks` | 订单列表 |
| GET | `/api/admin/tasks/{id}` | 订单详情 |
| PATCH | `/api/admin/tasks/{id}/status` | 状态流转 |
| POST | `/api/admin/tasks/{id}/assign` | 手工分车 |

权限统一：`OWNER` / `DISPATCHER`。

错误码统一：`400` 参数/原因缺失，`403` 非管理员，`404` 订单/车辆不存在，`409` 状态不允许/已分车/车辆停用。

---

### 4.2 `GET /api/admin/tasks` 订单列表

**做什么**：管理员分页查订单，支持订单号、状态、商户名称、下单日期范围。

**请求**：`orderNo`（订单号，模糊）、`status`（订单状态）、`customerName`（商户名称，模糊）、`startDate`（下单开始日期）、`endDate`（下单结束日期，包含当天）、`page`（页码）、`size`（每页条数）

**筛选逻辑**：
- `orderNo` → `orders.order_no` 模糊匹配
- `status` → `orders.status` 精确匹配
- `customerName` → 先按 `customer.name` 模糊查出商户 ID，再按 `orders.customer_id in (...)`
- `startDate` / `endDate` → `orders.created_at` 日期范围，`endDate` 包含当天

**返回**：`id`（订单 ID）、`orderNo`（订单号）、`customerName`（商户名称）、`contactName`（联系人）、`contactPhone`（联系电话）、`status`（订单状态）、`payStatus`（支付状态）、`totalAmount`（总金额）、`equivalentTotal`（总当量）、`deliveryDate`（配送日期）、`waveNo`（批次号）、`plateNumber`（车牌）、`createdAt`（下单时间）

**涉及表**：`orders`、`customer`、`delivery_wave`、`vehicle`

**代码位置**：
- `order/AdminTaskController.list()`
- `order/OrderQueryService.list()`
- `order/dto/TaskQuery.java`、`TaskResponse.java`

**测试**：`AdminTaskQueryTest`（按订单号/状态/商户名/日期、403）

---

### 4.3 `GET /api/admin/tasks/{id}` 订单详情

**做什么**：看单个订单的明细、状态时间轴、批次/车辆。

**返回**：`TaskResponse`（基础信息）+ `items[]`（明细）+ `statusLogs[]`（状态时间轴）+ `wave`（批次/车辆）

**涉及表**：`orders`、`order_item`、`order_status_log`、`customer`、`delivery_wave`、`vehicle`、`employee`

**代码位置**：
- `order/AdminTaskController.detail()`
- `order/OrderQueryService.detail()`
- `order/dto/TaskDetailResponse.java`、`TaskItemResponse.java`、`TaskStatusLogResponse.java`、`TaskWaveResponse.java`

**测试**：`AdminTaskQueryTest`（详情、404）

> 当前进度：4 个接口后端 ✅ 已实现（查询 7 个测试 + 状态/分车 12 个测试）；管理端页面 ✅（`npm run build` 通过）。

---

### 4.4 `PATCH /api/admin/tasks/{id}/status` 状态流转

**做什么**：管理员推进状态：`DELIVERING` / `COMPLETED` / `ABNORMAL` / `PENDING_ASSIGN` / `CANCELED`。

**请求**：`toStatus`（目标状态）、`reason`（原因）

**规则**：
- 只允许状态机里的流转，非法 `409`。
- `ABNORMAL` / `CANCELED` / `PENDING_ASSIGN` 必须传 `reason`。
- 取消已支付订单：回补库存，`payStatus=REFUNDED`。
- `ABNORMAL → PENDING_ASSIGN`：清空 `wave_id`。
- `ASSIGNED` 不在这里改，走手工分车。

**涉及表**：`orders`、`order_item`、`product`、`order_status_log`

**代码位置**：
- `order/AdminTaskController.updateStatus()`
- `order/AdminTaskService.updateStatus()`
- `order/TaskStateMachine.assertTransition()`
- `order/dto/TaskStatusRequest.java`

**测试**：`AdminTaskStatusTest`（完成、非法流转、取消回补、改派）

---

### 4.5 `POST /api/admin/tasks/{id}/assign` 手工分车

**做什么**：分单算法暂缓，先把订单挂到一辆车，订单变 `ASSIGNED`。

**请求**：`vehicleId`（车辆 ID，必填）、`driverId`（司机 ID，可不传，默认用车辆司机）；**司机不强制**，默认司机为空也允许。

**规则**：
- 车辆必须存在且启用。
- 订单必须处于 `PENDING_ASSIGN`（旧数据 `PENDING_DELIVERY` 兼容）。
- 已分车 `409`。
- 生成一条 `delivery_wave` 和一条 `wave_order`。

**涉及表**：`orders`、`delivery_wave`、`wave_order`、`order_status_log`

**代码位置**：
- `order/AdminTaskController.assign()`
- `order/AdminTaskService.assign()`
- `order/dto/TaskAssignRequest.java`

**测试**：`AdminTaskStatusTest`（分车成功、车辆停用、重复分车、默认司机为空）

---

### 4.6 状态机

| 当前状态 | 允许改为 |
|---|---|
| `PENDING_PAYMENT` | `PENDING_ASSIGN`、`CANCELED`、`ABNORMAL` |
| `PENDING_ASSIGN` | `ASSIGNED`、`CANCELED`、`ABNORMAL` |
| `ASSIGNED` | `DELIVERING`、`ABNORMAL` |
| `DELIVERING` | `COMPLETED`、`ABNORMAL` |
| `ABNORMAL` | `PENDING_ASSIGN`、`CANCELED` |
| `COMPLETED` / `CANCELED` | 不允许再变 |

---

### 4.7 管理端订单开发步骤

1. ✅ `order/TaskStateMachine.java` + 2 个单元测试。
2. ✅ `order/OrderQueryService.java`：列表和详情。
3. ✅ `order/AdminTaskController.java`：两个 GET。
4. ✅ `order/AdminTaskService.java`：状态流转、取消回补、手工分车。
5. ✅ `AdminTaskController` 补 `PATCH /status`、`POST /assign`。
6. ✅ 状态/分车测试（12 个）；curl 待重启后端后验证。
7. ✅ `b2b-web/src/views/TasksView.vue`（含路由、菜单、类型）。

### 4.8 管理端页面 `TasksView.vue`

已实现：

- 顶部筛选：订单号、商户名、订单状态、下单日期范围；
- 表格：订单号、商户、联系人、状态、支付状态、配送日期、金额、当量、批次、车牌；
- 分页；
- 详情抽屉：基础信息 + 地址 + 明细 + 状态时间轴 + 批次/车辆；
- 操作按钮：发车、完成、异常、改派、取消、手工分车；
- 状态中文映射写在前端 `statusLabels`；
- 登录后默认进入 `/tasks`。

代码位置：

- `b2b-web/src/views/TasksView.vue`
- `b2b-web/src/router.ts` 加 `/tasks`
- `b2b-web/src/layouts/AdminLayout.vue` 加菜单
- `b2b-web/src/types.ts` 加 `TaskRow` / `TaskItem` / `TaskStatusLog` / `TaskWave` / `TaskDetail`

---

## 5. 小程序端订单

### 5.1 `GET /api/mobile/orders` 我的订单 ✅

**状态**：已实现（默认不显示已取消；`status=CANCELED` 可查已取消）。

**做什么**：当前商户分页查自己的订单。

**请求**：`status`（订单状态）、`page`（页码）、`size`（每页条数）

**返回**：订单号、状态、支付状态、金额、当量、配送日期、批次号、车牌、创建时间

**涉及表**：`orders`、`delivery_wave`、`vehicle`

**代码位置**：
- `order/MobileOrderController.list()`
- `order/MobileOrderQueryService.list()`（内部复用 `OrderQueryService`，并强制 `customerId = 当前用户`）

**测试**：`MobileOrderQueryTest`（只能看自己的订单、状态筛选）

---

### 5.2 `GET /api/mobile/orders/{id}` 我的订单详情 ✅

**做什么**：看自己订单的明细、状态时间轴、批次/车辆。

**返回**：`TaskDetailResponse`

**涉及表**：同管理端详情

**代码位置**：
- `order/MobileOrderController.detail()`
- `order/MobileOrderQueryService.detail()`（校验订单属于当前商户）

**测试**：`MobileOrderQueryTest`（详情、越权 404）

---

### 5.3 `DELETE /api/mobile/orders/{id}` 删除订单 ✅

**做什么**：商户删除自己的订单。不物理删除，改为 `CANCELED`；默认列表不再显示，传 `status=CANCELED` 可查。

**请求**：`reason`（删除/取消原因，可选，默认「用户删除订单」）

**规则**：
- 只允许 `PENDING_PAYMENT` / `PENDING_ASSIGN`，且 `wave_id` 必须为空。
- 已支付订单：回补库存，`payStatus=REFUNDED`。
- 未支付订单：只改状态。
- 写状态日志。

**涉及表**：`orders`、`order_item`、`product`、`order_status_log`

**代码位置**：
- `order/MobileOrderController.delete()`
- `order/MobileOrderService.cancel()`
- `order/TaskStateMachine`

**测试**：`MobileOrderQueryTest`（未支付删除、已支付回补、越权 404、状态不允许 409）

> 待付款订单可在订单列表/详情点「去支付」重新进入支付页；支付页按 id 调 `GET /api/mobile/orders/{id}` 补全信息，再调 `POST /api/mobile/orders/{id}/pay`。

---

### 5.4 `GET /api/mobile/orders/by-no/{orderNo}` 按单号查询 ✅

**做什么**：给智能客服的 `query_order` 工具用，商户只能查自己的订单。

**返回**：`TaskDetailResponse`（状态、车辆、批次、预约时间、明细、状态时间轴）

**涉及表**：`orders`、`order_item`、`order_status_log`、`delivery_wave`、`vehicle`、`employee`

**代码位置**：
- `order/MobileOrderController.detailByNo()`
- `order/MobileOrderQueryService.detailByNo()`

**测试**：`MobileOrderAgentToolTest`（按单号查、查别人的 404）

---

### 5.5 `POST /api/mobile/orders/by-no/{orderNo}/reassign` 异常改派 ✅

**做什么**：给智能客服的 `reassign_order` 工具用，商户反馈送不了时把订单改回待分配。

**请求**：`reason`（改派原因，必填）

**规则**：
- 只允许 `ASSIGNED` / `DELIVERING` / `ABNORMAL`。
- 改为 `PENDING_ASSIGN`，清空 `wave_id`，写异常原因。
- 写状态日志。

**涉及表**：`orders`、`order_status_log`

**代码位置**：
- `order/MobileOrderController.reassign()`
- `order/MobileOrderService.reassign()`
- `order/TaskStateMachine`

**测试**：`MobileOrderAgentToolTest`（改派成功、越权 404、状态不允许 409、原因必填 400）

> 这两个接口就是 Agent 的 `query_order` / `reassign_order` 工具，已经可以开始 Java-Python 客服开发。

**小程序页面**：
- `b2b-miniprogram/pages/orders/orders`：我的订单列表 + 状态筛选
- `b2b-miniprogram/pages/order-detail/order-detail`：订单详情 + 删除

---

## 6. 评价 ✅

**当前状态**：已完成——`delivery_review` 表、后端 3 个接口、管理端 `ReviewsView.vue`、小程序 `pages/review` 评价页与订单详情入口均已实现。
**规则**：商户对 `COMPLETED` 订单打星 + 写评价，一单一评；车辆/司机从订单批次取；管理端可按车辆查看评价列表和评分汇总。

### 6.1 完成情况（按端）

#### ① 后端 `b2b-idea` ✅

- [x] **建表 `delivery_review`**：含表和字段 `COMMENT`、`order_id` 唯一、`rating` 1–5 CHECK，已同步到 `schema-mysql.sql` 和 `comment-mysql.sql`。
- [x] **新增 `review` 包**：`entity/DeliveryReview`、`mapper/DeliveryReviewMapper`、`ReviewService`、`MobileReviewController`、`AdminReviewController`（请求/响应类型内嵌在 `ReviewService` 中）。
- [x] **小程序评价接口** `POST /api/mobile/orders/{id}/review`（权限 `CUSTOMER`），规则见 6.3。
- [x] **管理端两个查询接口**（权限 `OWNER` / `DISPATCHER`），见 6.4。
- [x] **订单详情返回评价信息**：`TaskDetailResponse` 增加 `review` 字段（`TaskReviewResponse`：`id/rating/content/tags/createdAt`），未评价时为 `null`。
- [x] **并发重复评价处理**：先查后插 + `order_id` 唯一约束兜底，撞唯一约束时转 409「订单已评价」。
- [x] **测试**：`ReviewTest`（18 个用例）：评价成功、未完成订单 409、重复评价 409、越权 404、评分越界 400、内容超长 400、管理端列表筛选/汇总、权限 403。

#### ② 管理端 `b2b-web` ✅

- [x] `views/ReviewsView.vue`：评价分页列表（订单号、商户、车辆/司机、评分、内容、标签、时间），支持车辆、评分、评价日期筛选。
- [x] 页面顶部评分汇总：平均分、评价数、1–5 星分布条（随车辆筛选联动，调 `/api/admin/reviews/summary`）。
- [x] `router.ts` 加 `/reviews` 路由，`AdminLayout.vue` 加「评价管理」菜单，`types.ts` 加 `ReviewRow` / `ReviewSummary` / `TaskReview`；`TasksView.vue` 订单详情抽屉增加「评价」区块。

#### ③ 小程序 `b2b-miniprogram` ✅

- [x] 新增评价页 `pages/review/review` 并在 `app.json` 注册：1–5 星选择、标签多选（准时 / 态度好 / 包装完好）、文字输入（最多 500 字）、提交调 `POST /api/mobile/orders/{id}/review`；已评价订单进入时提示并返回。
- [x] 订单详情页 `pages/order-detail/order-detail`：`COMPLETED` 且未评价时显示「去评价」按钮；已评价展示评分星级、标签、内容和评价时间。

### 6.2 数据表 `delivery_review`（已创建）

| 字段 | 类型建议 | 说明 |
|---|---|---|
| `id` | `BIGINT AUTO_INCREMENT` | 主键 |
| `order_id` | `BIGINT NOT NULL`，唯一 | 订单 ID，一单一评 |
| `customer_id` | `BIGINT NOT NULL` | 商户 ID，从订单取 |
| `vehicle_id` | `BIGINT NULL` | 车辆 ID，从订单批次取 |
| `driver_id` | `BIGINT NULL` | 司机 ID，从订单批次取 |
| `rating` | `TINYINT NOT NULL` | 评分 1–5 星 |
| `content` | `VARCHAR(500)` | 文字评价 |
| `tags` | `VARCHAR(255)` | 逗号分隔：准时、态度好、包装完好 |
| `created_at` | `DATETIME` | 评价时间 |

### 6.3 `POST /api/mobile/orders/{id}/review` 小程序评价

**请求**：`rating`（1–5）、`content`（文字，可空）、`tags`（标签，可空）

**规则与错误码**：
- 订单不存在或不属于当前商户 → `404`
- 订单状态不是 `COMPLETED` → `409`
- 该订单已评价过 → `409`
- `rating` 不在 1–5 → `400`
- `customerId` 从当前登录商户取，不从请求传；`vehicleId` / `driverId` 从订单批次取。

### 6.4 管理端评价接口

| 方法 | 路径 | 权限 | 作用 |
|---|---|---|---|
| GET | `/api/admin/reviews` | `OWNER` / `DISPATCHER` | 分页列表，支持车辆、评分、时间筛选 |
| GET | `/api/admin/reviews/summary?vehicleId=` | `OWNER` / `DISPATCHER` | 平均分、评价数、星级分布 |

---

## 7. Redis 缓存 ✅

**当前状态**：已完成（后端 `b2b-idea`，管理端和小程序端无需改动，接口路径与返回结构不变）。
**策略**：Cache-Aside 旁路缓存；读：先查 Redis，未命中查库并回写；写：先更新 MySQL，再删除缓存（不使用分布式锁/乐观锁/悲观锁，靠 TTL 兜底）。
**防穿透**：订单不存在时写入空值标记 `__NULL__`，短 TTL 60 秒，期间同一 id 直接 404，不查库。

### 7.1 实现内容

- [x] `pom.xml` 加 `spring-boot-starter-data-redis`；`application.yml` 加 `spring.data.redis`（host/port/password/超时，均可用 `REDIS_HOST`/`REDIS_PORT`/`REDIS_PASSWORD` 覆盖）和 `app.cache.enabled` 开关。
- [x] `common/cache/CacheService.java`：封装 `get`（返回命中/空值/未命中）、`set`、`setNull`、`delete`；Redis 连不上、超时、序列化异常全部捕获并降级查库，不抛 500。
- [x] 订单详情缓存：key `task:status:{orderId}`，值 `TaskDetailResponse` JSON，TTL 10 分钟；读入口 `OrderQueryService.detail()`（管理端详情、小程序详情、智能客服 `query_order` 共用）；不存在时缓存空值 60 秒。
- [x] 订单缓存失效点：`AdminTaskService.updateStatus`、`AdminTaskService.assign`、`MobilePaymentService.pay`、`MobileOrderService.cancel`、`MobileOrderService.reassign`，以及 `ReviewService.create`（评价会改变详情中的 `review` 字段）。
- [x] 评价汇总缓存：key `review:summary:vehicle:{vehicleId}`，不传车辆用 `review:summary:vehicle:all`，TTL 10 分钟；读入口 `ReviewService.summary()`；新增评价时删除对应车辆 key 和 `all` key。
- [x] 测试：`RedisCacheTest`（5 个：详情命中与改状态失效、取消失效、新增评价同时失效详情与两处汇总、汇总命中缓存、不存在订单空值短 TTL）与 `RedisFallbackTest`（2 个：Redis 不可用时详情/汇总降级查库仍返回 200）。普通测试关闭缓存（`application-test.yml` 的 `app.cache.enabled=false`，缓存测试使用 database 15），避免回滚测试间串缓存。

---

## 8. 智能客服

### 8.1 架构

```
微信小程序
  │ POST /api/agent/chat + 商户 JWT
  ▼
Spring Boot（8080）
  │ POST http://localhost:8000/chat + 转发 JWT
  ▼
Python FastAPI + LangChain（8000）
  │ RAG + 大模型 + 工具
  ├─ query_order   → Spring Boot /api/mobile/orders/by-no/{orderNo}
  └─ reassign_order → Spring Boot /api/mobile/orders/by-no/{orderNo}/reassign
```

原则：

- 小程序只调 `8080`，不直接调 Python。
- 大模型 Key 只放 Python `.env`。
- Python 服务只被 Java 调，不对外暴露。

### 8.2 Java 网关 ✅

**接口**：`POST /api/agent/chat`

**请求**：`sessionId`（会话 ID）、`message`（用户消息）

**返回**：`reply`（回复）、`handoff`（是否转人工）、`toolCalls`（工具调用记录）

**代码位置**：
- `agent/AgentController`（从 JWT 取 `CurrentUser.id()` 作为 `userId`）
- `agent/AgentClient`（`RestClient` 调 Python，转发 JWT + `userId`；4xx 单独打日志）
- `agent/AgentConfig`（Python 服务地址 + 超时 + `X-Agent-Secret` 默认请求头）
- `agent/dto/AgentChatRequest`、`AgentChatResponse`
- 配置：`app.agent.url = http://localhost:8000`、`app.agent.secret = ${AGENT_SECRET}`
- 测试：`AgentControllerTest`（2 个）

Python 挂了或鉴权失败返回 `503`，消息「客服暂时不可用」。

**内部鉴权**：Java 每次请求默认带 `X-Agent-Secret: <AGENT_SECRET>`；Python 校验不匹配返回 `401`。`AGENT_SECRET` 缺失时 Java 启动报错、Python import 直接失败（fail closed）。

### 8.3 Python + LangChain ✅

**代码位置**：`b2b-agent/`

- `main.py`：FastAPI `/chat`（校验 `X-Agent-Secret`）+ LangChain 1.x `create_agent` + `query_order` / `reassign_order` + 短期记忆（`InMemorySaver`，`thread_id = {userId}:{sessionId}`）
- `requirements.txt`：固定已验证可用的依赖版本（`langchain 1.7.1` / `langchain-core 1.9.6` / `langchain-openai 1.8.11` / `langgraph 1.3.5`）
- `.env`：`LLM_API_KEY` / `LLM_MODEL` / `LLM_BASE_URL` / `JAVA_BASE` / `AGENT_SECRET`

> 已升级到 LangChain 1.x 的 `create_agent`（底层仍为 LangGraph，支持 `checkpointer` + `thread_id` 多轮记忆）。

启动：

```bash
cd b2b-agent
.venv\Scripts\activate
python main.py
# 或
uvicorn main:app --host 0.0.0.0 --port 8000
```

> 已联调通过：退款转人工、`query_order`、`reassign_order`；改派后 `status=PENDING_ASSIGN`、`wave_id=NULL`。

### 8.4 小程序聊天页 ✅

- 页面：`b2b-miniprogram/pages/agent/agent`
- 入口：商品页 / 订单页右下角「客服」浮动按钮
- 调 `POST /api/agent/chat`
- `handoff=true` 显示「已转人工」
- 会话连续性：`sessionId` 与消息按用户持久化在本地存储，重进恢复；头部「清空会话」换新 `sessionId` 并清空消息；登出/401 清理本地会话
- 代码：`pages/agent/agent.js`、`.wxml`、`.wxss`、`.json`

### 8.5 智能客服待开发（按端拆分）

**当前局限**：短期记忆在 Python 进程内存（`InMemorySaver`），重启清空且历史无限增长；没有 RAG 知识库；`handoff` 只是返回一个标记，没有落库或处理人。

#### 后端 Java `b2b-idea`

- [x] 多轮会话：`userId` 从 JWT 透传给 Python，Python 按 `userId:sessionId` 保存短期记忆。
- [ ] 转人工落库：`handoff=true` 时记录转人工请求（商户、消息、时间），提供管理端查询接口。
- [x] Java ↔ Python 鉴权：共享密钥 Header `X-Agent-Secret`，Python 拒绝无密钥请求。
- [ ] 客服接口限流 / 防刷。

#### Python `b2b-agent`

- [x] 会话记忆：按 `thread_id` 读写历史消息，支持多轮对话（滑动窗口/TTL 待补）。
- [ ] RAG 知识库：整理配送/收费/售后规则文档 → 检索 → 注入 System Prompt。
- [ ] 关键词转人工改为优先查知识库回答，确实需要时再 `handoff`。
- [ ] 工具调 Java 前对 `order_no` 做 URL 编码；记录工具调用日志。

#### 管理端 `b2b-web`

- [ ] 转人工记录页面（依赖后端转人工落库接口）。

#### 小程序 `b2b-miniprogram`

- [ ] 聊天页已有；补稳定的 `sessionId`（同一会话保持不变）和「清空会话」入口。

---

## 9. 暂缓模块（尚未开始）

| 模块 | 后端 `b2b-idea` 要做 | 管理端 `b2b-web` 要做 | 小程序/其他端要做 |
|---|---|---|---|
| 自动分单 | K-Means 地理聚类、当量贪心装车、`DispatchService`；手工分车改为合并到已有波次（现在是一单一波次） | 调度/分单操作页，按批次查看订单 | — |
| 定时汇总 | 按 `cutoff_time` 的 23:59 定时任务；手动触发分单接口 | 手动触发按钮 | — |
| 路线 | 高德路线 API，写 `route.polyline`、`route_task` | 批次详情页 + 地图展示 | — |
| 报表 | 经营 / 配送统计接口 | 经营与配送看板 | — |
| 司机/装卸端 | 发车、签收、装车清单接口（`loading_item`、`delivery_proof` 已有表和实体） | 查看签收/装车结果 | 新增司机/装卸端页面（小程序或独立端） |
| 真实支付 | 微信支付下单、回调、退款 | 支付记录查看（可选） | 小程序调起支付 |
| 订单超时关闭 | 按 `order_timeout_minutes` 定时取消超时未付款订单 | — | — |

---

## 10. 数据库与测试

### 10.1 当前状态

- 数据库：MySQL 8，唯一数据源。
- 建库：`mysql/create-database.sql`
- 建表：`mysql/schema-mysql.sql`
- 补表/字段注释：`mysql/comment-mysql.sql`（给已有库补 `COMMENT`，可重复执行）
- 演示数据：`mysql/seed-mysql.sql`
- 测试库：`dineflow_test`，`mysql/create-test-database.sql`
- 已无 H2、`schema.sql`、`migration-v2.sql`、主 `DataSeeder`。

### 10.2 需要补的表/字段

| 位置 | 状态 |
|---|---|
| `delivery_review` 表 | ✅ 已创建（含表/字段注释、`order_id` 唯一、`rating` CHECK），后端接口和页面已完成 |
| `vehicle.equivalent_capacity` | ✅ 已加（含注释与种子值），`dineflow` 和 `dineflow_test` 已执行；车辆页可录入 |
| 全部表/字段的 SQL 注释 | ✅ 已补（23 张表 / 235 个字段），`dineflow` 和 `dineflow_test` 已执行 |
| Redis 缓存 | ✅ 已完成（订单详情 `task:status:{orderId}`、评价汇总 `review:summary:vehicle:{vehicleId}`，带空值防穿透与降级） |
| `seed-mysql.sql` 的 `cutoff_time` | ✅ 已改为 `23:59` |
| 新状态种子订单 | 建议补几条 `PENDING_ASSIGN` / `ASSIGNED` |

---

## 11. 关键约定

1. **订单不做物理删除**，取消用 `CANCELED`。
2. **状态变更必须过状态机**，非法流转 `409`。
3. **已支付订单取消要回补库存**，`payStatus=REFUNDED`。
4. **管理端读写分离**：`OrderQueryService` 只读，`AdminTaskService` 只写。
5. **管理端订单列表**：订单号模糊、状态精确、商户名模糊、下单日期范围。
6. **手工分车不强制司机**，默认用车辆司机，默认司机为空也允许。
7. **状态中文名由前端映射**，后端返回枚举。
8. **小程序只调 Spring Boot 8080**，大模型 Key 只在 Python。
9. **权限**：管理端 `OWNER` / `DISPATCHER`，小程序 `CUSTOMER`。
10. **文档只保留这一份**；接口变了回来改这里。
11. **改表结构时两个脚本同步改**：`schema-mysql.sql`（新库）和 `comment-mysql.sql`（已有库），表和字段都要写 `COMMENT`。

---

## 12. 下一步

已完成（截至 2026-12-20）：

- ✅ 基础底座、小程序基础
- ✅ 管理端订单 4 个接口 + `TasksView.vue`
- ✅ 小程序我的订单 / 详情 / 删除 + 页面 `pages/orders`、`pages/order-detail`
- ✅ Agent 工具接口（按单号查询 + 异常改派）
- ✅ Java Agent 网关、Python FastAPI + LangChain `/chat`、小程序客服聊天页
- ✅ 全部 23 张表 / 235 个字段补充 SQL 注释（已应用到 `dineflow`、`dineflow_test`）；评价表 `delivery_review` 已创建
- ✅ **评价模块**：后端 `review` 包 + 3 个接口 + 订单详情评价信息 + `ReviewTest`（18 个）；管理端 `ReviewsView.vue`；小程序 `pages/review` 评价页与订单详情入口（见第 6 节）
- ✅ **Redis 缓存**：`CacheService` + 订单详情/评价汇总缓存 + 空值防穿透 + 降级 + `RedisCacheTest`（5 个）/`RedisFallbackTest`（2 个）（见第 7 节）
- ✅ **当量字段管理端**：商品 `equivalentFactor`（新增默认 1、大于 0 校验、编辑、复制保留）、车辆 `equivalent_capacity`（建列 + 注释 + 种子值）及管理端商品/车辆页录入展示 + 对应测试

待开发（按建议顺序）：

1. ❌ **智能客服增强**：多轮会话、RAG、转人工落库、Java-Python 鉴权（见 8.5）
2. ⏸ **分单/路线**：K-Means、23:59 定时汇总、高德路线（见第 9 节）
