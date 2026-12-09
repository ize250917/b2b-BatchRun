package com.dineflow;

import com.dineflow.customer.entity.Customer;
import com.dineflow.customer.mapper.CustomerAddressMapper;
import com.dineflow.customer.mapper.CustomerMapper;
import com.dineflow.customer.mapper.CustomerPriceMapper;
import com.dineflow.delivery.mapper.DeliveryProofMapper;
import com.dineflow.delivery.mapper.LoadingItemMapper;
import com.dineflow.dispatch.mapper.DeliveryWaveMapper;
import com.dineflow.dispatch.mapper.RegionMapper;
import com.dineflow.dispatch.mapper.RouteMapper;
import com.dineflow.dispatch.mapper.RouteTaskMapper;
import com.dineflow.dispatch.mapper.VehicleMapper;
import com.dineflow.dispatch.mapper.WaveOrderMapper;
import com.dineflow.order.mapper.CartItemMapper;
import com.dineflow.order.mapper.OrderItemMapper;
import com.dineflow.order.mapper.OrderMapper;
import com.dineflow.order.mapper.OrderStatusLogMapper;
import com.dineflow.payment.mapper.PaymentRecordMapper;
import com.dineflow.product.mapper.ProductCategoryMapper;
import com.dineflow.product.mapper.ProductMapper;
import com.dineflow.product.mapper.StockLogMapper;
import com.dineflow.system.entity.Employee;
import com.dineflow.system.mapper.AuditLogMapper;
import com.dineflow.system.mapper.EmployeeMapper;
import com.dineflow.system.mapper.SysConfigMapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.dineflow.system.entity.SysConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class SeedDataTest {
    @Autowired EmployeeMapper employeeMapper;
    @Autowired SysConfigMapper sysConfigMapper;
    @Autowired AuditLogMapper auditLogMapper;
    @Autowired CustomerMapper customerMapper;
    @Autowired CustomerAddressMapper customerAddressMapper;
    @Autowired CustomerPriceMapper customerPriceMapper;
    @Autowired ProductCategoryMapper productCategoryMapper;
    @Autowired ProductMapper productMapper;
    @Autowired StockLogMapper stockLogMapper;
    @Autowired CartItemMapper cartItemMapper;
    @Autowired OrderMapper orderMapper;
    @Autowired OrderItemMapper orderItemMapper;
    @Autowired OrderStatusLogMapper orderStatusLogMapper;
    @Autowired PaymentRecordMapper paymentRecordMapper;
    @Autowired RegionMapper regionMapper;
    @Autowired VehicleMapper vehicleMapper;
    @Autowired DeliveryWaveMapper waveMapper;
    @Autowired WaveOrderMapper waveOrderMapper;
    @Autowired RouteMapper routeMapper;
    @Autowired RouteTaskMapper routeTaskMapper;
    @Autowired LoadingItemMapper loadingItemMapper;
    @Autowired DeliveryProofMapper deliveryProofMapper;

    @Test
    void seed_contains_demo_data() {
        assertThat(employeeMapper.selectCount(null)).isEqualTo(4);
        assertThat(customerMapper.selectCount(null)).isGreaterThanOrEqualTo(30);
        assertThat(productMapper.selectCount(null)).isGreaterThanOrEqualTo(12);
        assertThat(waveMapper.selectCount(null)).isGreaterThanOrEqualTo(2);
    }

    @Test
    void seed_ids_are_deterministic_and_flags_are_correct() {
        Employee admin = employeeMapper.selectById(1L);
        assertThat(admin).isNotNull();
        assertThat(admin.getUsername()).isEqualTo("admin");
        assertThat(admin.getRole()).isEqualTo("OWNER");

        Employee dispatcher = employeeMapper.selectById(2L);
        Employee driver = employeeMapper.selectById(3L);
        Employee loader = employeeMapper.selectById(4L);
        assertThat(dispatcher.getUsername()).isEqualTo("dispatcher");
        assertThat(driver.getUsername()).isEqualTo("driver01");
        assertThat(loader.getUsername()).isEqualTo("loader01");

        Customer disabled = customerMapper.selectById(30L);
        assertThat(disabled.getStatus()).isEqualTo("DISABLED");
        Customer arrears = customerMapper.selectById(29L);
        assertThat(arrears.getHasArrears()).isTrue();

        assertThat(regionMapper.selectById(1L).getName()).isEqualTo("城东");
        assertThat(productMapper.selectById(12L).getBarcode()).isEqualTo("P012");
        assertThat(vehicleMapper.selectById(4L).getStatus()).isEqualTo("DISABLED");
    }

    @Test
    void seed_counts_are_stable() {
        assertThat(customerAddressMapper.selectCount(null)).isEqualTo(30);
        assertThat(regionMapper.selectCount(null)).isEqualTo(3);
        assertThat(productCategoryMapper.selectCount(null)).isEqualTo(3);
        assertThat(customerPriceMapper.selectCount(null)).isEqualTo(10);
        assertThat(vehicleMapper.selectCount(null)).isEqualTo(4);
        assertThat(sysConfigMapper.selectCount(null)).isEqualTo(5);
        assertThat(orderMapper.selectCount(null)).isEqualTo(12);
        assertThat(orderStatusLogMapper.selectCount(null)).isEqualTo(12);
        assertThat(waveOrderMapper.selectCount(null)).isEqualTo(4);
        assertThat(routeMapper.selectCount(null)).isEqualTo(2);
        assertThat(loadingItemMapper.selectCount(null)).isGreaterThanOrEqualTo(8);
        assertThat(deliveryProofMapper.selectCount(null)).isGreaterThanOrEqualTo(2);
        assertThat(auditLogMapper.selectCount(null)).isEqualTo(5);
        assertThat(stockLogMapper.selectCount(null)).isEqualTo(5);
        assertThat(cartItemMapper.selectCount(null)).isZero();
        assertThat(paymentRecordMapper.selectCount(null)).isZero();
        assertThat(routeTaskMapper.selectCount(null)).isZero();
    }

    @Test
    void seed_orders_cover_all_required_states() {
        assertThat(productMapper.selectCount(null)).isEqualTo(12);
        assertThat(orderItemMapper.selectCount(null)).isEqualTo(27);

        Map<String, Long> byStatus = orderMapper.selectList(null).stream()
                .collect(Collectors.groupingBy(order -> order.getStatus(), Collectors.counting()));
        assertThat(byStatus)
                .containsEntry("PENDING_PAYMENT", 3L)
                .containsEntry("PENDING_DELIVERY", 3L)
                .containsEntry("DELIVERING", 2L)
                .containsEntry("COMPLETED", 2L)
                .containsEntry("CANCELED", 1L)
                .containsEntry("ABNORMAL", 1L);

        SysConfig cutoff = sysConfigMapper.selectOne(
                new QueryWrapper<SysConfig>().eq("config_key", "cutoff_time"));
        assertThat(cutoff).isNotNull();
        assertThat(cutoff.getConfigValue()).isEqualTo("23:59");
    }
}
