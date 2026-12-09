package com.dineflow;

import com.dineflow.common.enums.OriginType;
import com.dineflow.common.enums.PayStatus;
import com.dineflow.order.entity.Order;
import com.dineflow.order.mapper.OrderMapper;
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
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MobileOrderAgentToolTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired OrderMapper orderMapper;

    private String customerToken() throws Exception {
        return TestAuthSupport.login(mvc, json, "13800000001", "123456", "CUSTOMER");
    }

    private Order createOrder(long customerId, String status, Long waveId) {
        Order order = new Order();
        order.setOrderNo("DFTEST" + System.nanoTime());
        order.setCustomerId(customerId);
        order.setAddressId(customerId);
        order.setAddressSnapshot("测试地址");
        order.setContactNameSnapshot("测试联系人");
        order.setContactPhoneSnapshot("13800000001");
        order.setRegionId(1L);
        order.setStatus(status);
        order.setPayStatus("PENDING_PAYMENT".equals(status)
                ? PayStatus.UNPAID.name() : PayStatus.PAID.name());
        order.setDeliveryDate(LocalDate.now().plusDays(1));
        order.setWaveId(waveId);
        order.setTotalAmount(new BigDecimal("20.00"));
        order.setTotalBoxes(2);
        order.setTotalWeightKg(new BigDecimal("5.00"));
        order.setTotalVolumeM3(new BigDecimal("0.200"));
        order.setEquivalentTotal(new BigDecimal("2.00"));
        order.setPushed(waveId != null);
        order.setOrigin(OriginType.CUSTOMER.name());
        order.setVersion(0);
        order.setCreatedAt(LocalDateTime.now());
        orderMapper.insert(order);
        return order;
    }

    @Test
    void byNoReturnsOwnOrder() throws Exception {
        String token = customerToken();
        Order order = createOrder(1L, "DELIVERING", 1L);

        mvc.perform(get("/api/mobile/orders/by-no/" + order.getOrderNo())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.task.orderNo").value(order.getOrderNo()))
                .andExpect(jsonPath("$.data.task.status").value("DELIVERING"));
    }

    @Test
    void byNoOfOtherCustomerReturns404() throws Exception {
        String token = customerToken();
        Order other = createOrder(2L, "DELIVERING", 1L);

        mvc.perform(get("/api/mobile/orders/by-no/" + other.getOrderNo())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void reassignDeliveringOrderClearsWave() throws Exception {
        String token = customerToken();
        Order order = createOrder(1L, "DELIVERING", 1L);

        mvc.perform(post("/api/mobile/orders/by-no/" + order.getOrderNo() + "/reassign")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"客户说今天送不了\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.task.status").value("PENDING_ASSIGN"));

        Order stored = orderMapper.selectById(order.getId());
        assertThat(stored.getStatus()).isEqualTo("PENDING_ASSIGN");
        assertThat(stored.getWaveId()).isNull();
        assertThat(stored.getAbnormalReason()).isEqualTo("客户说今天送不了");
    }

    @Test
    void reassignOtherCustomerOrderReturns404() throws Exception {
        String token = customerToken();
        Order other = createOrder(2L, "DELIVERING", 1L);

        mvc.perform(post("/api/mobile/orders/by-no/" + other.getOrderNo() + "/reassign")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"送不了\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void reassignPendingPaymentOrderIsRejected() throws Exception {
        String token = customerToken();
        Order order = createOrder(1L, "PENDING_PAYMENT", null);

        mvc.perform(post("/api/mobile/orders/by-no/" + order.getOrderNo() + "/reassign")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"送不了\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void reassignRequiresReason() throws Exception {
        String token = customerToken();
        Order order = createOrder(1L, "DELIVERING", 1L);

        mvc.perform(post("/api/mobile/orders/by-no/" + order.getOrderNo() + "/reassign")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }
}
