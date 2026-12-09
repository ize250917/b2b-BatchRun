package com.dineflow;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dineflow.common.enums.OriginType;
import com.dineflow.common.enums.PayStatus;
import com.dineflow.dispatch.entity.DeliveryWave;
import com.dineflow.dispatch.entity.Vehicle;
import com.dineflow.dispatch.entity.WaveOrder;
import com.dineflow.dispatch.mapper.DeliveryWaveMapper;
import com.dineflow.dispatch.mapper.VehicleMapper;
import com.dineflow.dispatch.mapper.WaveOrderMapper;
import com.dineflow.order.entity.Order;
import com.dineflow.order.entity.OrderItem;
import com.dineflow.order.mapper.OrderItemMapper;
import com.dineflow.order.mapper.OrderMapper;
import com.dineflow.product.entity.Product;
import com.dineflow.product.mapper.ProductMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminTaskStatusTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired OrderMapper orderMapper;
    @Autowired OrderItemMapper orderItemMapper;
    @Autowired ProductMapper productMapper;
    @Autowired VehicleMapper vehicleMapper;
    @Autowired DeliveryWaveMapper waveMapper;
    @Autowired WaveOrderMapper waveOrderMapper;

    private String adminToken() throws Exception {
        return TestAuthSupport.login(mvc, json, "admin", "123456", "ADMIN");
    }

    private Order findOrder(String status) {
        return orderMapper.selectList(new LambdaQueryWrapper<Order>()
                        .eq(Order::getStatus, status))
                .stream()
                .findFirst()
                .orElseThrow();
    }

    private Order createPendingAssignOrder() {
        Order order = new Order();
        order.setOrderNo("DFTEST" + System.nanoTime());
        order.setCustomerId(1L);
        order.setAddressId(1L);
        order.setAddressSnapshot("测试地址");
        order.setContactNameSnapshot("测试联系人");
        order.setContactPhoneSnapshot("13800000001");
        order.setRegionId(1L);
        order.setStatus("PENDING_ASSIGN");
        order.setPayStatus(PayStatus.PAID.name());
        order.setDeliveryDate(LocalDate.now().plusDays(1));
        order.setTotalAmount(new BigDecimal("20.00"));
        order.setTotalBoxes(2);
        order.setTotalWeightKg(new BigDecimal("5.00"));
        order.setTotalVolumeM3(new BigDecimal("0.200"));
        order.setEquivalentTotal(new BigDecimal("2.00"));
        order.setPushed(false);
        order.setOrigin(OriginType.CUSTOMER.name());
        order.setVersion(0);
        order.setCreatedAt(LocalDateTime.now());
        orderMapper.insert(order);
        return order;
    }

    private void addItem(Order order, int quantity) {
        Product product = productMapper.selectById(1L);
        OrderItem item = new OrderItem();
        item.setOrderId(order.getId());
        item.setProductId(product.getId());
        item.setProductNameSnapshot(product.getName());
        item.setUnitPriceSnapshot(product.getBasePrice());
        item.setSpecSnapshot(product.getSpec());
        item.setQuantity(quantity);
        item.setAmount(product.getBasePrice().multiply(BigDecimal.valueOf(quantity)));
        item.setBoxWeightKg(product.getBoxWeightKg());
        item.setBoxVolumeM3(product.getBoxVolumeM3());
        item.setEquivalentFactor(product.getEquivalentFactor());
        item.setEquivalentTotal(product.getEquivalentFactor()
                .multiply(BigDecimal.valueOf(quantity)));
        orderItemMapper.insert(item);
    }

    // ------------------------------------------------------------ 手工分车

    @Test
    void assignCreatesWaveAndMarksOrderAssigned() throws Exception {
        String token = adminToken();
        Order order = createPendingAssignOrder();

        mvc.perform(post("/api/admin/tasks/" + order.getId() + "/assign")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"vehicleId\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.task.status").value("ASSIGNED"))
                .andExpect(jsonPath("$.data.wave.waveNo").isNotEmpty())
                .andExpect(jsonPath("$.data.wave.plateNumber").value("苏A12345"));

        Order stored = orderMapper.selectById(order.getId());
        assertThat(stored.getWaveId()).isNotNull();
        assertThat(stored.getPushed()).isTrue();

        DeliveryWave wave = waveMapper.selectById(stored.getWaveId());
        assertThat(wave).isNotNull();
        assertThat(wave.getOrderCount()).isEqualTo(1);
        assertThat(waveOrderMapper.selectCount(new LambdaQueryWrapper<WaveOrder>()
                .eq(WaveOrder::getWaveId, wave.getId()))).isEqualTo(1);
    }

    @Test
    void assignWithoutDriverIsAllowed() throws Exception {
        Vehicle vehicle = new Vehicle();
        vehicle.setPlateNumber("TEST-NO-DRIVER");
        vehicle.setLoadCapacityKg(new BigDecimal("1000.00"));
        vehicle.setVolumeCapacityM3(new BigDecimal("5.000"));
        vehicle.setRegionId(1L);
        vehicle.setDefaultDriverId(null);
        vehicle.setStatus("ENABLED");
        vehicleMapper.insert(vehicle);

        String token = adminToken();
        Order order = createPendingAssignOrder();

        mvc.perform(post("/api/admin/tasks/" + order.getId() + "/assign")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"vehicleId\":" + vehicle.getId() + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.task.status").value("ASSIGNED"));

        Order stored = orderMapper.selectById(order.getId());
        DeliveryWave wave = waveMapper.selectById(stored.getWaveId());
        assertThat(wave.getDriverId()).isNull();
    }

    @Test
    void rejectsDisabledVehicle() throws Exception {
        String token = adminToken();
        Order order = createPendingAssignOrder();

        mvc.perform(post("/api/admin/tasks/" + order.getId() + "/assign")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"vehicleId\":4}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("车辆已停用"));
    }

    @Test
    void rejectsAssigningTwice() throws Exception {
        String token = adminToken();
        Order order = createPendingAssignOrder();

        mvc.perform(post("/api/admin/tasks/" + order.getId() + "/assign")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"vehicleId\":1}"))
                .andExpect(status().isOk());

        mvc.perform(post("/api/admin/tasks/" + order.getId() + "/assign")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"vehicleId\":2}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("订单已分车"));
    }

    @Test
    void rejectsAssigningUnpaidOrder() throws Exception {
        String token = adminToken();
        Order order = findOrder("PENDING_PAYMENT");

        mvc.perform(post("/api/admin/tasks/" + order.getId() + "/assign")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"vehicleId\":1}"))
                .andExpect(status().isConflict());
    }

    // ------------------------------------------------------------ 状态流转

    @Test
    void completesDeliveringOrder() throws Exception {
        String token = adminToken();
        Order order = findOrder("DELIVERING");

        mvc.perform(patch("/api/admin/tasks/" + order.getId() + "/status")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"toStatus\":\"COMPLETED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.task.status").value("COMPLETED"));

        assertThat(orderMapper.selectById(order.getId()).getStatus()).isEqualTo("COMPLETED");
    }

    @Test
    void rejectsIllegalTransition() throws Exception {
        String token = adminToken();
        Order order = findOrder("COMPLETED");

        mvc.perform(patch("/api/admin/tasks/" + order.getId() + "/status")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"toStatus\":\"DELIVERING\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void cancelsUnpaidOrderWithoutTouchingStock() throws Exception {
        String token = adminToken();
        Order order = findOrder("PENDING_PAYMENT");
        int stockBefore = productMapper.selectById(1L).getStock();

        mvc.perform(patch("/api/admin/tasks/" + order.getId() + "/status")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"toStatus\":\"CANCELED\",\"reason\":\"客户不要了\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.task.status").value("CANCELED"))
                .andExpect(jsonPath("$.data.task.payStatus").value("UNPAID"));

        assertThat(productMapper.selectById(1L).getStock()).isEqualTo(stockBefore);
    }

    @Test
    void cancellingPaidOrderRestoresStock() throws Exception {
        String token = adminToken();
        Order order = createPendingAssignOrder();
        addItem(order, 2);
        int stockBefore = productMapper.selectById(1L).getStock();

        mvc.perform(patch("/api/admin/tasks/" + order.getId() + "/status")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"toStatus\":\"CANCELED\",\"reason\":\"退款\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.task.status").value("CANCELED"))
                .andExpect(jsonPath("$.data.task.payStatus").value("REFUNDED"));

        assertThat(productMapper.selectById(1L).getStock()).isEqualTo(stockBefore + 2);
    }

    @Test
    void reassignClearsWave() throws Exception {
        String token = adminToken();
        Order order = orderMapper.selectList(new LambdaQueryWrapper<Order>()
                        .eq(Order::getStatus, "DELIVERING")
                        .isNotNull(Order::getWaveId))
                .stream().findFirst().orElseThrow();

        mvc.perform(patch("/api/admin/tasks/" + order.getId() + "/status")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"toStatus\":\"ABNORMAL\",\"reason\":\"送不了\"}"))
                .andExpect(status().isOk());

        mvc.perform(patch("/api/admin/tasks/" + order.getId() + "/status")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"toStatus\":\"PENDING_ASSIGN\",\"reason\":\"重新派车\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.task.status").value("PENDING_ASSIGN"));

        assertThat(orderMapper.selectById(order.getId()).getWaveId()).isNull();
    }

    @Test
    void cancelRequiresReason() throws Exception {
        String token = adminToken();
        Order order = findOrder("PENDING_PAYMENT");

        mvc.perform(patch("/api/admin/tasks/" + order.getId() + "/status")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"toStatus\":\"CANCELED\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("请填写原因"));
    }

    @Test
    void customerCannotUpdateStatus() throws Exception {
        String token = TestAuthSupport.login(mvc, json, "13800000001", "123456", "CUSTOMER");
        Order order = findOrder("DELIVERING");

        mvc.perform(patch("/api/admin/tasks/" + order.getId() + "/status")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"toStatus\":\"COMPLETED\"}"))
                .andExpect(status().isForbidden());
    }
}
