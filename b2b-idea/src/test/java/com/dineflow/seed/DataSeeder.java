/**
 * 文件：DataSeeder.java
 * 模块：seed（演示数据）
 * 作用：应用启动时写入演示数据，覆盖店长/调度/司机/装卸工账号、客户、区域、车辆、
 *       商品分类/商品、客户专属价、波次/路线等。仅在 app.seed.enabled=true 且 employee 表为空时执行；
 *       MySQL 主库的演示数据由 mysql/seed-mysql.sql 初始化，本类主要供测试/空库初始化使用。
 * 主要内容：
 *   - 各 seedXxx 方法及写入顺序
 * 依赖：各模块 Mapper、PasswordEncoder。
 * 被谁使用：Spring Boot 启动流程（ApplicationRunner）。
 */
package com.dineflow.seed;

import com.dineflow.common.enums.AuditAction;
import com.dineflow.common.enums.EmployeeRole;
import com.dineflow.common.enums.OrderStatus;
import com.dineflow.common.enums.OriginType;
import com.dineflow.common.enums.PayStatus;
import com.dineflow.common.enums.ProductStatus;
import com.dineflow.common.enums.StockChangeType;
import com.dineflow.common.enums.UserStatus;
import com.dineflow.common.enums.WaveStatus;
import com.dineflow.customer.entity.Customer;
import com.dineflow.customer.entity.CustomerAddress;
import com.dineflow.customer.entity.CustomerPrice;
import com.dineflow.customer.mapper.CustomerAddressMapper;
import com.dineflow.customer.mapper.CustomerMapper;
import com.dineflow.customer.mapper.CustomerPriceMapper;
import com.dineflow.delivery.entity.DeliveryProof;
import com.dineflow.delivery.entity.LoadingItem;
import com.dineflow.delivery.mapper.DeliveryProofMapper;
import com.dineflow.delivery.mapper.LoadingItemMapper;
import com.dineflow.dispatch.entity.DeliveryWave;
import com.dineflow.dispatch.entity.Region;
import com.dineflow.dispatch.entity.Route;
import com.dineflow.dispatch.entity.Vehicle;
import com.dineflow.dispatch.entity.WaveOrder;
import com.dineflow.dispatch.mapper.DeliveryWaveMapper;
import com.dineflow.dispatch.mapper.RegionMapper;
import com.dineflow.dispatch.mapper.RouteMapper;
import com.dineflow.dispatch.mapper.VehicleMapper;
import com.dineflow.dispatch.mapper.WaveOrderMapper;
import com.dineflow.order.entity.Order;
import com.dineflow.order.entity.OrderItem;
import com.dineflow.order.entity.OrderStatusLog;
import com.dineflow.order.mapper.OrderItemMapper;
import com.dineflow.order.mapper.OrderMapper;
import com.dineflow.order.mapper.OrderStatusLogMapper;
import com.dineflow.product.entity.Product;
import com.dineflow.product.entity.ProductCategory;
import com.dineflow.product.entity.StockLog;
import com.dineflow.product.mapper.ProductCategoryMapper;
import com.dineflow.product.mapper.ProductMapper;
import com.dineflow.product.mapper.StockLogMapper;
import com.dineflow.system.entity.AuditLog;
import com.dineflow.system.entity.Employee;
import com.dineflow.system.entity.SysConfig;
import com.dineflow.system.mapper.AuditLogMapper;
import com.dineflow.system.mapper.EmployeeMapper;
import com.dineflow.system.mapper.SysConfigMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 演示数据写入器。
 *
 * <p>触发时机：实现 {@link ApplicationRunner}，由 Spring Boot 在应用启动、Bean 初始化完成后
 * 回调 {@link #run(ApplicationArguments)}；且仅在配置项 {@code app.seed.enabled=true} 时才会实例化
 * （见类上的 {@link ConditionalOnProperty}）。
 *
 * <p>幂等/空库判断：{@link #run} 先检查 employee 表是否为空，非空（测试上下文共享或 MySQL 已写过）
 * 直接返回，保证重启不重复写入、id 稳定。
 *
 * <p>演示账号：admin（店长）、dispatcher（调度）、driver01（司机）、loader01（装卸工），客户手机号
 * 13800000001~13800000030，默认密码均为 {@link #DEMO_PASSWORD}（123456）。
 */
/**
 * Seeds the demo database. Only runs when app.seed.enabled=true and the
 * employee table is empty, so restarts (and shared test contexts) never duplicate data.
 * Rows are inserted in a fixed order so ids stay deterministic for the frontend demo.
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true")
public class DataSeeder implements ApplicationRunner {

    /** 所有演示账号（员工与客户）的统一默认密码。 */
    private static final String DEMO_PASSWORD = "123456";
    /** 保留两位小数的零值，用作金额/重量/体积累加的初始值。 */
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    private final EmployeeMapper employeeMapper;
    private final SysConfigMapper sysConfigMapper;
    private final AuditLogMapper auditLogMapper;
    private final CustomerMapper customerMapper;
    private final CustomerAddressMapper customerAddressMapper;
    private final CustomerPriceMapper customerPriceMapper;
    private final ProductCategoryMapper productCategoryMapper;
    private final ProductMapper productMapper;
    private final StockLogMapper stockLogMapper;
    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final OrderStatusLogMapper orderStatusLogMapper;
    private final RegionMapper regionMapper;
    private final VehicleMapper vehicleMapper;
    private final DeliveryWaveMapper deliveryWaveMapper;
    private final WaveOrderMapper waveOrderMapper;
    private final RouteMapper routeMapper;
    private final LoadingItemMapper loadingItemMapper;
    private final DeliveryProofMapper deliveryProofMapper;
    private final PasswordEncoder passwordEncoder;

    /**
     * 启动回调：空库时按固定顺序写入全部演示数据。
     *
     * <p>写入顺序为：员工 → 客户 → 地址 → 区域 → 分类 → 商品 → 客户专属价 → 车辆 → 系统参数 →
     * 订单（含明细与状态日志）→ 波次/路线/装车/签收 → 库存流水 → 操作日志；先写基础资料，
     * 再写依赖它们自增 id 的订单与配送数据，保证 id 确定、可供前端演示引用。
     */
    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (employeeMapper.selectCount(null) > 0) {
            return;
        }

        String password = passwordEncoder.encode(DEMO_PASSWORD);
        LocalDateTime now = LocalDateTime.now();

        List<Employee> employees = seedEmployees(password, now);
        List<Customer> customers = seedCustomers(password, now);
        List<CustomerAddress> addresses = seedAddresses(customers, now);
        seedRegions();
        List<ProductCategory> categories = seedCategories(now);
        List<Product> products = seedProducts(categories, now);
        Map<String, BigDecimal> priceOverrides = seedCustomerPrices(customers, products);
        List<Vehicle> vehicles = seedVehicles(employees);
        seedSysConfigs(now);

        Map<Long, List<OrderItem>> itemsByOrder = new LinkedHashMap<>();
        List<Order> orders = seedOrders(customers, addresses, products, priceOverrides, itemsByOrder, now);

        seedWavesAndDelivery(orders, itemsByOrder, employees, vehicles, now);
        seedStockLogs(products, orders, employees, now);
        seedAuditLogs(employees, orders, now);
    }

    // ------------------------------------------------------------------ system

    /**
     * 写入 4 个员工演示账号：admin（店长 OWNER）、dispatcher（调度 DISPATCHER）、
     * driver01（司机 DRIVER）、loader01（装卸工 LOADER），密码统一为 {@link #DEMO_PASSWORD}，
     * 状态启用、无需首次改密。
     */
    private List<Employee> seedEmployees(String password, LocalDateTime now) {
        List<Employee> employees = new ArrayList<>();
        employees.add(insertEmployee("管理员", "admin", "13900000001", EmployeeRole.OWNER, password, now));
        employees.add(insertEmployee("李调度", "dispatcher", "13900000002", EmployeeRole.DISPATCHER, password, now));
        employees.add(insertEmployee("王司机", "driver01", "13900000003", EmployeeRole.DRIVER, password, now));
        employees.add(insertEmployee("赵装卸", "loader01", "13900000004", EmployeeRole.LOADER, password, now));
        return employees;
    }

    /** 构造并插入单个员工，返回带自增 id 的实体，供后续（如车辆默认司机）引用。 */
    private Employee insertEmployee(String name, String username, String phone, EmployeeRole role,
                                    String password, LocalDateTime now) {
        Employee employee = new Employee();
        employee.setName(name);
        employee.setUsername(username);
        employee.setPassword(password);
        employee.setPhone(phone);
        employee.setRole(role.name());
        employee.setStatus(UserStatus.ENABLED.name());
        employee.setMustChangePassword(false);
        employee.setCreatedAt(now);
        employeeMapper.insert(employee);
        return employee;
    }

    /** 写入 5 条系统参数：截单时间、发车时间、待付款超时分钟数、排线算法距离/时间权重。 */
    private void seedSysConfigs(LocalDateTime now) {
        insertSysConfig("cutoff_time", "23:59", "截单时间", now);
        insertSysConfig("depart_time", "06:00", "发车时间", now);
        insertSysConfig("order_timeout_minutes", "30", "待付款超时分钟数", now);
        insertSysConfig("algorithm_weight_distance", "0.6", "排线算法距离权重", now);
        insertSysConfig("algorithm_weight_time", "0.4", "排线算法时间权重", now);
    }

    private void insertSysConfig(String key, String value, String description, LocalDateTime now) {
        SysConfig config = new SysConfig();
        config.setConfigKey(key);
        config.setConfigValue(value);
        config.setDescription(description);
        config.setBuiltIn(true);
        config.setUpdatedAt(now);
        sysConfigMapper.insert(config);
    }

    // ----------------------------------------------------------------- customer

    /**
     * 写入 30 个客户：名称“张记便利店01”~“张记便利店30”，手机号 13800000001~13800000030
     * （即登录账号），密码统一 123456；区域 1/2/3 轮转；营业时间 08:00–22:00；
     * 第 29 个标记存在欠款，第 30 个停用（对应手机号 13800000030 无法登录）。
     */
    private List<Customer> seedCustomers(String password, LocalDateTime now) {
        List<Customer> customers = new ArrayList<>();
        for (int i = 1; i <= 30; i++) {
            Customer customer = new Customer();
            customer.setName(String.format("张记便利店%02d", i));
            customer.setContactName(String.format("张老板%02d", i));
            customer.setPhone(String.format("138%08d", i));
            customer.setPassword(password);
            customer.setRegionId((long) ((i - 1) % 3 + 1));
            customer.setBusinessOpenTime("08:00");
            customer.setBusinessCloseTime("22:00");
            customer.setStatus(i == 30 ? UserStatus.DISABLED.name() : UserStatus.ENABLED.name());
            customer.setHasArrears(i == 29);
            customer.setRemark(i == 29 ? "存在历史欠款" : null);
            customer.setMustChangePassword(false);
            customer.setCreatedAt(now);
            customerMapper.insert(customer);
            customers.add(customer);
        }
        return customers;
    }

    /**
     * 为每个客户写入 1 个默认收货地址：地址名“默认地址”，详细地址“南京市示范路 N 号”，
     * 经纬度在南京附近按序号小幅递进（便于前端地图演示），区域与客户默认区域一致。
     */
    private List<CustomerAddress> seedAddresses(List<Customer> customers, LocalDateTime now) {
        List<CustomerAddress> addresses = new ArrayList<>();
        for (int i = 0; i < customers.size(); i++) {
            Customer customer = customers.get(i);
            int sequence = i + 1;
            CustomerAddress address = new CustomerAddress();
            address.setCustomerId(customer.getId());
            address.setName("默认地址");
            address.setDetailAddress(String.format("南京市示范路%d号", sequence));
            address.setContactName(customer.getContactName());
            address.setPhone(customer.getPhone());
            address.setRegionId(customer.getRegionId());
            address.setLongitude(BigDecimal.valueOf(118.700000 + sequence * 0.001).setScale(6, RoundingMode.HALF_UP));
            address.setLatitude(BigDecimal.valueOf(32.000000 + sequence * 0.0005).setScale(6, RoundingMode.HALF_UP));
            address.setIsDefault(true);
            address.setCreatedAt(now);
            customerAddressMapper.insert(address);
            addresses.add(address);
        }
        return addresses;
    }

    /**
     * 为前 5 个客户（索引 0~4）各写 2 条专属价，其余客户无专属价、下单时回落商品基础价。
     * 返回以 "customerId:productId" 为键的覆盖价表，供 {@link #seedOrders} 取值并快照。
     */
    private Map<String, BigDecimal> seedCustomerPrices(List<Customer> customers, List<Product> products) {
        Map<String, BigDecimal> overrides = new HashMap<>();
        Object[][] rows = {
                {0, 0, "55.00"}, {0, 4, "68.00"},
                {1, 1, "42.00"}, {1, 5, "66.00"},
                {2, 2, "39.00"}, {2, 6, "90.00"},
                {3, 3, "54.00"}, {3, 7, "82.00"},
                {4, 8, "60.00"}, {4, 9, "50.00"}
        };
        for (Object[] row : rows) {
            Customer customer = customers.get((Integer) row[0]);
            Product product = products.get((Integer) row[1]);
            BigDecimal price = new BigDecimal((String) row[2]).setScale(2, RoundingMode.HALF_UP);

            CustomerPrice customerPrice = new CustomerPrice();
            customerPrice.setCustomerId(customer.getId());
            customerPrice.setProductId(product.getId());
            customerPrice.setPrice(price);
            customerPrice.setCreatedAt(LocalDateTime.now());
            customerPriceMapper.insert(customerPrice);

            overrides.put(customer.getId() + ":" + product.getId(), price);
        }
        return overrides;
    }

    // ----------------------------------------------------------------- dispatch

    /** 写入 3 个配送区域：城东/城西/城南，仓库经纬度取南京附近固定值，状态启用。 */
    private List<Region> seedRegions() {
        List<Region> regions = new ArrayList<>();
        regions.add(insertRegion("城东", "118.796900", "32.060300", 1));
        regions.add(insertRegion("城西", "118.758000", "32.063000", 2));
        regions.add(insertRegion("城南", "118.790000", "31.980000", 3));
        return regions;
    }

    private Region insertRegion(String name, String lng, String lat, int sort) {
        Region region = new Region();
        region.setName(name);
        region.setDepotLng(new BigDecimal(lng));
        region.setDepotLat(new BigDecimal(lat));
        region.setSort(sort);
        region.setStatus(UserStatus.ENABLED.name());
        regionMapper.insert(region);
        return region;
    }

    /**
     * 写入 4 辆车：3 辆启用、默认司机均为 driver01（employees.get(2)），载重/容积差异化；
     * 1 辆（苏A45678）停用且无默认司机，用于演示“停用车辆不参与分配”。
     */
    private List<Vehicle> seedVehicles(List<Employee> employees) {
        Long driverId = employees.get(2).getId();
        List<Vehicle> vehicles = new ArrayList<>();
        vehicles.add(insertVehicle("苏A12345", "5000.00", "20.000", "100.00", 1L, driverId, UserStatus.ENABLED.name()));
        vehicles.add(insertVehicle("苏A23456", "8000.00", "30.000", "160.00", 2L, driverId, UserStatus.ENABLED.name()));
        vehicles.add(insertVehicle("苏A34567", "3000.00", "12.000", "60.00", 3L, driverId, UserStatus.ENABLED.name()));
        vehicles.add(insertVehicle("苏A45678", "10000.00", "40.000", "200.00", 1L, null, UserStatus.DISABLED.name()));
        return vehicles;
    }

    private Vehicle insertVehicle(String plateNumber, String capacityKg, String capacityM3,
                                  String equivalentCapacity, Long regionId,
                                  Long driverId, String status) {
        Vehicle vehicle = new Vehicle();
        vehicle.setPlateNumber(plateNumber);
        vehicle.setLoadCapacityKg(new BigDecimal(capacityKg));
        vehicle.setVolumeCapacityM3(new BigDecimal(capacityM3));
        vehicle.setEquivalentCapacity(new BigDecimal(equivalentCapacity));
        vehicle.setRegionId(regionId);
        vehicle.setDefaultDriverId(driverId);
        vehicle.setStatus(status);
        vehicleMapper.insert(vehicle);
        return vehicle;
    }

    // ------------------------------------------------------------------ product

    /** 写入 3 个商品分类：饮料/食品/日用品（无父级、平铺，状态启用）。 */
    private List<ProductCategory> seedCategories(LocalDateTime now) {
        List<ProductCategory> categories = new ArrayList<>();
        categories.add(insertCategory("饮料", 1, now));
        categories.add(insertCategory("食品", 2, now));
        categories.add(insertCategory("日用品", 3, now));
        return categories;
    }

    private ProductCategory insertCategory(String name, int sort, LocalDateTime now) {
        ProductCategory category = new ProductCategory();
        category.setName(name);
        category.setParentId(null);
        category.setSort(sort);
        category.setStatus(UserStatus.ENABLED.name());
        category.setCreatedAt(now);
        productCategoryMapper.insert(category);
        return category;
    }

    /**
     * 写入 12 个商品：P001~P012，覆盖饮料（P001~P004）、食品（P005~P008）、日用品（P009~P012）
     * 三个分类；每条含条码、规格、换算率、起订量、步长、单箱重量/体积、基础价、初始库存与预警阈值。
     */
    private List<Product> seedProducts(List<ProductCategory> categories, LocalDateTime now) {
        List<Product> products = new ArrayList<>();
        products.add(insertProduct(categories.get(0), "可口可乐 500ml", "P001", "24瓶/箱", 24, 1, 1,
                "12.50", "0.020", "60.00", 200, 20, now));
        products.add(insertProduct(categories.get(0), "农夫山泉 550ml", "P002", "24瓶/箱", 24, 1, 1,
                "13.00", "0.020", "45.00", 300, 30, now));
        products.add(insertProduct(categories.get(0), "康师傅冰红茶 500ml", "P003", "15瓶/箱", 15, 1, 1,
                "8.00", "0.015", "42.00", 150, 20, now));
        products.add(insertProduct(categories.get(0), "百事可乐 500ml", "P004", "24瓶/箱", 24, 1, 1,
                "12.50", "0.020", "58.00", 120, 20, now));
        products.add(insertProduct(categories.get(1), "康师傅红烧牛肉面", "P005", "24包/箱", 24, 1, 1,
                "6.50", "0.030", "72.00", 180, 20, now));
        products.add(insertProduct(categories.get(1), "统一老坛酸菜面", "P006", "24包/箱", 24, 2, 2,
                "6.80", "0.030", "70.00", 160, 20, now));
        products.add(insertProduct(categories.get(1), "奥利奥原味饼干", "P007", "12盒/箱", 12, 1, 1,
                "4.20", "0.020", "96.00", 90, 10, now));
        products.add(insertProduct(categories.get(1), "乐事薯片原味", "P008", "20包/箱", 20, 1, 1,
                "2.50", "0.040", "88.00", 80, 10, now));
        products.add(insertProduct(categories.get(2), "维达抽纸 3层", "P009", "24包/箱", 24, 1, 1,
                "5.60", "0.050", "65.00", 220, 30, now));
        products.add(insertProduct(categories.get(2), "心相印卷纸", "P010", "20卷/箱", 20, 1, 1,
                "6.00", "0.050", "55.00", 200, 30, now));
        products.add(insertProduct(categories.get(2), "立白洗衣液 2kg", "P011", "6瓶/箱", 6, 1, 1,
                "12.00", "0.030", "108.00", 70, 10, now));
        products.add(insertProduct(categories.get(2), "舒肤佳香皂", "P012", "36块/箱", 36, 1, 1,
                "4.50", "0.020", "90.00", 60, 10, now));
        return products;
    }

    private Product insertProduct(ProductCategory category, String name, String barcode, String spec,
                                  int conversionRate, int minOrderQty, int stepQty, String boxWeight,
                                  String boxVolume, String basePrice, int stock, int warningThreshold,
                                  LocalDateTime now) {
        Product product = new Product();
        product.setCategoryId(category.getId());
        product.setName(name);
        product.setBarcode(barcode);
        product.setImageUrl("/images/products/" + barcode.toLowerCase() + ".svg");
        product.setUnit("箱");
        product.setSpec(spec);
        product.setConversionRate(conversionRate);
        product.setMinOrderQty(minOrderQty);
        product.setStepQty(stepQty);
        product.setBoxWeightKg(new BigDecimal(boxWeight));
        product.setBoxVolumeM3(new BigDecimal(boxVolume));
        product.setBasePrice(new BigDecimal(basePrice));
        product.setStock(stock);
        product.setWarningThreshold(warningThreshold);
        product.setStatus(ProductStatus.ON_SALE.name());
        product.setCreatedAt(now);
        productMapper.insert(product);
        return product;
    }

    // ------------------------------------------------------------------- order

    /**
     * 写入 12 个订单，覆盖各状态：待付款 3、待配送 3、配送中 2、已完成 2、已取消 1、异常单 1。
     *
     * <p>每个订单 2~3 条明细：单价优先取专属价（没有则回落基础价）并快照到 order_item；
     * 金额、总箱数、总重量、总体积逐项汇总。客户与地址由 customerIndexes 指定，商品与数量由
     * productIndexes/quantities 两个平行二维数组给出（下标与 statuses 对齐）。
     *
     * <p>配送日期按状态由 {@link #deliveryDateFor} 推算；下单时间统一设为 3 天前、逐单错开 1 小时；
     * 已取消/异常单分别填写取消原因与异常原因。同时为每个订单写一条初始状态日志（from=null，操作人固定 1L 即 admin）。
     */
    private List<Order> seedOrders(List<Customer> customers, List<CustomerAddress> addresses,
                                   List<Product> products, Map<String, BigDecimal> priceOverrides,
                                   Map<Long, List<OrderItem>> itemsByOrder, LocalDateTime now) {
        int[] customerIndexes = {1, 2, 3, 4, 5, 6, 7, 10, 8, 11, 12, 9};
        String[] statuses = {
                OrderStatus.PENDING_PAYMENT.name(), OrderStatus.PENDING_PAYMENT.name(), OrderStatus.PENDING_PAYMENT.name(),
                OrderStatus.PENDING_DELIVERY.name(), OrderStatus.PENDING_DELIVERY.name(), OrderStatus.PENDING_DELIVERY.name(),
                OrderStatus.DELIVERING.name(), OrderStatus.DELIVERING.name(),
                OrderStatus.COMPLETED.name(), OrderStatus.COMPLETED.name(),
                OrderStatus.CANCELED.name(), OrderStatus.ABNORMAL.name()
        };
        String[] payStatuses = {
                PayStatus.UNPAID.name(), PayStatus.UNPAID.name(), PayStatus.UNPAID.name(),
                PayStatus.PAID.name(), PayStatus.PAID.name(), PayStatus.PAID.name(),
                PayStatus.PAID.name(), PayStatus.PAID.name(), PayStatus.PAID.name(), PayStatus.PAID.name(),
                PayStatus.UNPAID.name(), PayStatus.PAID.name()
        };
        int[][] productIndexes = {
                {1, 5}, {2, 6, 9}, {3, 7}, {4, 8}, {9, 10}, {11, 12},
                {1, 2, 3}, {5, 6}, {7, 8, 9}, {10, 11}, {12, 4}, {2, 3}
        };
        int[][] quantities = {
                {2, 1}, {3, 2, 1}, {2, 1}, {1, 2}, {2, 1}, {1, 2},
                {3, 2, 1}, {2, 1}, {2, 1, 2}, {2, 1}, {1, 2}, {2, 2}
        };
        LocalDate today = LocalDate.now();

        List<Order> orders = new ArrayList<>();
        for (int i = 0; i < statuses.length; i++) {
            Customer customer = customers.get(customerIndexes[i] - 1);
            CustomerAddress address = addresses.get(customerIndexes[i] - 1);

            List<OrderItem> items = new ArrayList<>();
            BigDecimal totalAmount = ZERO;
            BigDecimal totalWeight = ZERO;
            BigDecimal totalVolume = ZERO;
            int totalBoxes = 0;

            for (int j = 0; j < productIndexes[i].length; j++) {
                Product product = products.get(productIndexes[i][j] - 1);
                int quantity = quantities[i][j];
                BigDecimal unitPrice = priceOverrides.getOrDefault(
                        customer.getId() + ":" + product.getId(), product.getBasePrice());

                OrderItem item = new OrderItem();
                item.setProductId(product.getId());
                item.setProductNameSnapshot(product.getName());
                item.setUnitPriceSnapshot(unitPrice);
                item.setSpecSnapshot(product.getSpec());
                item.setQuantity(quantity);
                item.setAmount(unitPrice.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP));
                item.setBoxWeightKg(product.getBoxWeightKg());
                item.setBoxVolumeM3(product.getBoxVolumeM3());
                items.add(item);

                totalAmount = totalAmount.add(item.getAmount());
                totalWeight = totalWeight.add(product.getBoxWeightKg().multiply(BigDecimal.valueOf(quantity)));
                totalVolume = totalVolume.add(product.getBoxVolumeM3().multiply(BigDecimal.valueOf(quantity)));
                totalBoxes += quantity;
            }

            LocalDateTime createdAt = now.minusDays(3).plusHours(i);
            Order order = new Order();
            order.setOrderNo(String.format("DF20261110%04d", i + 1));
            order.setCustomerId(customer.getId());
            order.setAddressId(address.getId());
            order.setAddressSnapshot(address.getDetailAddress());
            order.setContactNameSnapshot(address.getContactName());
            order.setContactPhoneSnapshot(address.getPhone());
            order.setRegionId(address.getRegionId());
            order.setStatus(statuses[i]);
            order.setPayStatus(payStatuses[i]);
            order.setDeliveryDate(deliveryDateFor(statuses[i], today));
            order.setTotalAmount(totalAmount.setScale(2, RoundingMode.HALF_UP));
            order.setTotalBoxes(totalBoxes);
            order.setTotalWeightKg(totalWeight.setScale(2, RoundingMode.HALF_UP));
            order.setTotalVolumeM3(totalVolume.setScale(3, RoundingMode.HALF_UP));
            order.setVersion(0);
            order.setPushed(false);
            order.setOrigin(OriginType.CUSTOMER.name());
            order.setCancelReason(OrderStatus.CANCELED.name().equals(statuses[i]) ? "客户主动取消" : null);
            order.setAbnormalReason(OrderStatus.ABNORMAL.name().equals(statuses[i]) ? "支付成功但库存不足" : null);
            order.setCreatedAt(createdAt);
            orderMapper.insert(order);

            for (OrderItem item : items) {
                item.setOrderId(order.getId());
                orderItemMapper.insert(item);
            }
            itemsByOrder.put(order.getId(), items);

            OrderStatusLog statusLog = new OrderStatusLog();
            statusLog.setOrderId(order.getId());
            statusLog.setFromStatus(null);
            statusLog.setToStatus(statuses[i]);
            statusLog.setOperatorId(1L);
            statusLog.setRemark("种子数据初始化");
            statusLog.setCreatedAt(createdAt);
            orderStatusLogMapper.insert(statusLog);

            orders.add(order);
        }
        return orders;
    }

    /** 根据订单状态推算配送日期：配送中=今天、已完成=昨天、其余（待付款/待配送/取消/异常）=明天。 */
    private LocalDate deliveryDateFor(String status, LocalDate today) {
        if (OrderStatus.DELIVERING.name().equals(status)) {
            return today;
        }
        if (OrderStatus.COMPLETED.name().equals(status)) {
            return today.minusDays(1);
        }
        return today.plusDays(1);
    }

    // ---------------------------------------------------------------- delivery

    /**
     * 为“配送中”与“已完成”订单各生成 1 个波次，并依次写入波次订单（站点/ETA）、路线方案、
     * 倒序装车项；为已完成波次写入签收凭证。司机取 driver01、装卸工取 loader01，车辆取前两辆。
     */
    private void seedWavesAndDelivery(List<Order> orders, Map<Long, List<OrderItem>> itemsByOrder,
                                      List<Employee> employees, List<Vehicle> vehicles, LocalDateTime now) {
        Employee driver = employees.get(2);
        Employee loader = employees.get(3);
        LocalDate today = LocalDate.now();

        List<Order> delivering = List.of(orders.get(6), orders.get(7));
        List<Order> completed = List.of(orders.get(8), orders.get(9));

        DeliveryWave deliveringWave = insertWave("W20261110001", today, 1L, vehicles.get(0).getId(),
                driver.getId(), delivering, itemsByOrder, WaveStatus.DEPARTED, new BigDecimal("65.50"), now);
        DeliveryWave completedWave = insertWave("W20261110002", today.minusDays(1), 2L, vehicles.get(1).getId(),
                driver.getId(), completed, itemsByOrder, WaveStatus.COMPLETED, new BigDecimal("72.30"), now);

        linkOrders(delivering, deliveringWave.getId());
        linkOrders(completed, completedWave.getId());

        seedWaveOrders(deliveringWave.getId(), delivering, today);
        seedWaveOrders(completedWave.getId(), completed, today.minusDays(1));

        insertRoute(deliveringWave.getId(), "28.40", 75, "118.796900,32.060300;118.801200,32.045100;118.812300,32.031200",
                "34.20", "16.96", 850, now);
        insertRoute(completedWave.getId(), "31.70", 88, "118.758000,32.063000;118.744500,32.055600;118.731200,32.043100",
                "38.50", "17.66", 910, now);

        seedLoadingItems(deliveringWave.getId(), delivering, itemsByOrder, loader, today);
        seedLoadingItems(completedWave.getId(), completed, itemsByOrder, loader, today.minusDays(1));

        seedDeliveryProofs(completedWave.getId(), completed, driver, today.minusDays(1));
    }

    /** 汇总波次内订单的总箱数/总重量/总体积与装车项数，构造并插入一个波次。 */
    private DeliveryWave insertWave(String waveNo, LocalDate deliveryDate, Long regionId, Long vehicleId,
                                    Long driverId, List<Order> waveOrders,
                                    Map<Long, List<OrderItem>> itemsByOrder, WaveStatus status,
                                    BigDecimal loadingRate, LocalDateTime now) {
        int totalBoxes = 0;
        BigDecimal totalWeight = ZERO;
        BigDecimal totalVolume = ZERO.setScale(3, RoundingMode.HALF_UP);
        int loadedCount = 0;
        for (Order order : waveOrders) {
            totalBoxes += order.getTotalBoxes();
            totalWeight = totalWeight.add(order.getTotalWeightKg());
            totalVolume = totalVolume.add(order.getTotalVolumeM3());
            loadedCount += itemsByOrder.get(order.getId()).size();
        }

        DeliveryWave wave = new DeliveryWave();
        wave.setWaveNo(waveNo);
        wave.setDeliveryDate(deliveryDate);
        wave.setRegionId(regionId);
        wave.setVehicleId(vehicleId);
        wave.setDriverId(driverId);
        wave.setOrderCount(waveOrders.size());
        wave.setTotalBoxes(totalBoxes);
        wave.setTotalWeightKg(totalWeight.setScale(2, RoundingMode.HALF_UP));
        wave.setTotalVolumeM3(totalVolume.setScale(3, RoundingMode.HALF_UP));
        wave.setLoadedCount(loadedCount);
        wave.setLoadingRate(loadingRate);
        wave.setStatus(status.name());
        wave.setAlgorithmDegraded(false);
        wave.setVersion(1);
        wave.setCreatedAt(now);
        deliveryWaveMapper.insert(wave);
        return wave;
    }

    /** 把订单的 waveId 回写到 orders 表，将订单归属到指定波次。 */
    private void linkOrders(List<Order> orders, Long waveId) {
        for (Order order : orders) {
            order.setWaveId(waveId);
            orderMapper.updateById(order);
        }
    }

    /**
     * 为波次内订单生成站点记录（wave_order）：站点序号从 1 起；ETA 首站 09:00，后续站小时数
     * 每站 +2、分钟为 30；距上一站距离/耗时用固定演示值，首站无晚点风险、后续站标记晚点风险。
     */
    private void seedWaveOrders(Long waveId, List<Order> orders, LocalDate deliveryDate) {
        for (int i = 0; i < orders.size(); i++) {
            WaveOrder waveOrder = new WaveOrder();
            waveOrder.setWaveId(waveId);
            waveOrder.setOrderId(orders.get(i).getId());
            waveOrder.setSortNo(i + 1);
            waveOrder.setEta(deliveryDate.atTime(9 + i * 2, i == 0 ? 0 : 30));
            waveOrder.setDistanceFromPrevKm(i == 0 ? new BigDecimal("3.50") : new BigDecimal("6.20"));
            waveOrder.setDurationFromPrevMin(i == 0 ? 12 : 20);
            waveOrder.setLateRisk(i > 0);
            waveOrderMapper.insert(waveOrder);
        }
    }

    /** 写入一条路线方案：总里程/耗时、折线坐标串、算法名与参数、基线里程与提升百分比、计算耗时。 */
    private void insertRoute(Long waveId, String distance, int duration, String polyline,
                             String baseline, String improvement, int computeMs, LocalDateTime now) {
        Route route = new Route();
        route.setWaveId(waveId);
        route.setVersion(1);
        route.setTotalDistanceKm(new BigDecimal(distance));
        route.setTotalDurationMin(duration);
        route.setPolyline(polyline);
        route.setAlgorithm("NEAREST_NEIGHBOR_2OPT");
        route.setAlgorithmParams("{\"weightDistance\":0.6,\"weightTime\":0.4}");
        route.setBaselineDistanceKm(new BigDecimal(baseline));
        route.setImprovementPercent(new BigDecimal(improvement));
        route.setComputeMs(computeMs);
        route.setCreatedAt(now);
        routeMapper.insert(route);
    }

    /**
     * 为波次生成装车项：按“最后送达最先装”的倒序站点规则遍历（见方法内注释），逐商品生成装车项并
     * 连续编号；重量/体积 = 单箱 × 数量；均标记已勾选，操作人为 loader、勾选时间为发车当日 05:30。
     */
    private void seedLoadingItems(Long waveId, List<Order> orders, Map<Long, List<OrderItem>> itemsByOrder,
                                  Employee loader, LocalDate deliveryDate) {
        int itemNo = 1;
        // Reverse station order: the last delivery is loaded first.
        for (int i = orders.size() - 1; i >= 0; i--) {
            Order order = orders.get(i);
            for (OrderItem item : itemsByOrder.get(order.getId())) {
                LoadingItem loadingItem = new LoadingItem();
                loadingItem.setWaveId(waveId);
                loadingItem.setOrderId(order.getId());
                loadingItem.setProductId(item.getProductId());
                loadingItem.setItemNo(itemNo++);
                loadingItem.setBoxCount(item.getQuantity());
                loadingItem.setWeightKg(item.getBoxWeightKg()
                        .multiply(BigDecimal.valueOf(item.getQuantity())).setScale(2, RoundingMode.HALF_UP));
                loadingItem.setVolumeM3(item.getBoxVolumeM3()
                        .multiply(BigDecimal.valueOf(item.getQuantity())).setScale(3, RoundingMode.HALF_UP));
                loadingItem.setChecked(true);
                loadingItem.setOperatorId(loader.getId());
                loadingItem.setCheckedAt(deliveryDate.atTime(5, 30));
                loadingItemMapper.insert(loadingItem);
            }
        }
    }

    /** 为已完成波次写入签收凭证：签收人、签收时间、照片占位 URL、备注“已签收，货物完好”。 */
    private void seedDeliveryProofs(Long waveId, List<Order> orders, Employee driver, LocalDate deliveryDate) {
        String[] receivers = {"李老板", "王老板"};
        String[] photos = {"/images/proof/sign-01.svg", "/images/proof/sign-02.svg"};
        for (int i = 0; i < orders.size(); i++) {
            DeliveryProof proof = new DeliveryProof();
            proof.setOrderId(orders.get(i).getId());
            proof.setWaveId(waveId);
            proof.setReceiverName(receivers[i % receivers.length]);
            proof.setReceivedAt(deliveryDate.atTime(10 + i * 4, i == 0 ? 30 : 0));
            proof.setPhotoUrl(photos[i % photos.length]);
            proof.setRemark("已签收，货物完好");
            proof.setAbnormalType(null);
            proof.setSubmitterId(driver.getId());
            deliveryProofMapper.insert(proof);
        }
    }

    // ------------------------------------------------------------ logs / audit

    /**
     * 写入 5 条库存流水：3 条订单支付扣减（关联配送中/已完成订单）、1 条补货入库、1 条盘点损耗；
     * 变动前后值手工给出，操作人统一为 admin。
     */
    private void seedStockLogs(List<Product> products, List<Order> orders, List<Employee> employees,
                               LocalDateTime now) {
        Long adminId = employees.get(0).getId();
        insertStockLog(products.get(0).getId(), 200, 198, -2, StockChangeType.ORDER,
                "订单支付扣减", orders.get(6).getOrderNo(), adminId, now.minusHours(6));
        insertStockLog(products.get(1).getId(), 300, 298, -2, StockChangeType.ORDER,
                "订单支付扣减", orders.get(7).getOrderNo(), adminId, now.minusHours(5));
        insertStockLog(products.get(6).getId(), 90, 88, -2, StockChangeType.ORDER,
                "订单支付扣减", orders.get(8).getOrderNo(), adminId, now.minusHours(4));
        insertStockLog(products.get(4).getId(), 180, 190, 10, StockChangeType.REPLENISH,
                "补货入库", null, adminId, now.minusHours(3));
        insertStockLog(products.get(2).getId(), 150, 149, -1, StockChangeType.ADJUST,
                "盘点损耗", null, adminId, now.minusHours(2));
    }

    private void insertStockLog(Long productId, int before, int after, int delta, StockChangeType type,
                                String reason, String relatedNo, Long operatorId, LocalDateTime createdAt) {
        StockLog stockLog = new StockLog();
        stockLog.setProductId(productId);
        stockLog.setBeforeStock(before);
        stockLog.setAfterStock(after);
        stockLog.setDelta(delta);
        stockLog.setType(type.name());
        stockLog.setReason(reason);
        stockLog.setRelatedNo(relatedNo);
        stockLog.setOperatorId(operatorId);
        stockLog.setCreatedAt(createdAt);
        stockLogMapper.insert(stockLog);
    }

    /**
     * 写入 5 条操作日志：客户专属价调整、库存调整（补货）、订单取消、系统参数调整、批量下架临期商品，
     * 操作人覆盖 admin（OWNER）与 dispatcher（DISPATCHER），均带改动前后值与原因。
     */
    private void seedAuditLogs(List<Employee> employees, List<Order> orders, LocalDateTime now) {
        Long ownerId = employees.get(0).getId();
        Long dispatcherId = employees.get(1).getId();
        insertAuditLog(ownerId, AuditAction.PRICE_UPDATE, "customer_price", 1L,
                "{\"price\":60.00}", "{\"price\":55.00}", "客户专属价调整", now.minusDays(2));
        insertAuditLog(ownerId, AuditAction.STOCK_ADJUST, "product", 5L,
                "{\"stock\":180}", "{\"stock\":190}", "补货入库", now.minusDays(2).plusHours(1));
        insertAuditLog(dispatcherId, AuditAction.ORDER_CANCEL, "orders", orders.get(10).getId(),
                "{\"status\":\"PENDING_PAYMENT\"}", "{\"status\":\"CANCELED\"}", "客户取消订单", now.minusDays(1));
        insertAuditLog(ownerId, AuditAction.CONFIG_UPDATE, "sys_config", 1L,
                "{\"value\":\"22:00\"}", "{\"value\":\"23:59\"}", "调整截单时间", now.minusDays(1).plusHours(2));
        insertAuditLog(ownerId, AuditAction.PRODUCT_BATCH, "product", null,
                null, "{\"action\":\"STATUS\",\"value\":\"OFF_SALE\"}", "批量下架临期商品", now.minusHours(8));
    }

    private void insertAuditLog(Long operatorId, AuditAction action, String entity, Long targetId,
                                String beforeValue, String afterValue, String reason, LocalDateTime createdAt) {
        AuditLog auditLog = new AuditLog();
        auditLog.setOperatorId(operatorId);
        auditLog.setAction(action.name());
        auditLog.setEntity(entity);
        auditLog.setTargetId(targetId);
        auditLog.setBeforeValue(beforeValue);
        auditLog.setAfterValue(afterValue);
        auditLog.setReason(reason);
        auditLog.setIp("127.0.0.1");
        auditLog.setCreatedAt(createdAt);
        auditLogMapper.insert(auditLog);
    }
}
