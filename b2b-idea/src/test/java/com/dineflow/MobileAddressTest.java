package com.dineflow;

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

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MobileAddressTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    private String customerToken() throws Exception {
        return TestAuthSupport.login(mvc, json, "13800000001", "123456", "CUSTOMER");
    }

    private String otherToken() throws Exception {
        return TestAuthSupport.login(mvc, json, "13800000002", "123456", "CUSTOMER");
    }

    private String body(String detail, boolean isDefault) {
        return """
                {"name":"测试地址","detailAddress":"%s","contactName":"张三",
                 "phone":"13800000001","regionId":1,"longitude":118.700000,
                 "latitude":32.000000,"isDefault":%s}
                """.formatted(detail, isDefault);
    }

    private JsonNode create(String token, String detail, boolean isDefault) throws Exception {
        String response = mvc.perform(post("/api/mobile/addresses")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(detail, isDefault)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return json.readTree(response).path("data");
    }

    @Test
    void listsOnlyOwnAddresses() throws Exception {
        String token = customerToken();

        String response = mvc.perform(get("/api/mobile/addresses")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode data = json.readTree(response).path("data");
        assertThat(data.size()).isGreaterThanOrEqualTo(1);
        data.forEach(address -> assertThat(address.path("customerId").asLong()).isEqualTo(1L));
    }

    @Test
    void createsAddressForCurrentCustomer() throws Exception {
        String token = customerToken();

        mvc.perform(post("/api/mobile/addresses")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("测试路 1 号", false)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.customerId").value(1))
                .andExpect(jsonPath("$.data.detailAddress").value("测试路 1 号"));
    }

    @Test
    void updatesOwnAddress() throws Exception {
        String token = customerToken();
        long id = create(token, "测试路 2 号", false).path("id").asLong();

        mvc.perform(put("/api/mobile/addresses/" + id)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("测试路 2 号-改", false)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.detailAddress").value("测试路 2 号-改"));
    }

    @Test
    void setsDefaultAddress() throws Exception {
        String token = customerToken();
        long id = create(token, "测试路 3 号", false).path("id").asLong();

        mvc.perform(patch("/api/mobile/addresses/" + id + "/default")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isDefault").value(true));
    }

    @Test
    void deletesOwnAddress() throws Exception {
        String token = customerToken();
        long id = create(token, "测试路 4 号", false).path("id").asLong();

        mvc.perform(delete("/api/mobile/addresses/" + id)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        String response = mvc.perform(get("/api/mobile/addresses")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode data = json.readTree(response).path("data");
        assertThat(data.findValuesAsText("id")).doesNotContain(String.valueOf(id));
    }

    @Test
    void cannotUpdateAnotherCustomersAddress() throws Exception {
        String token = customerToken();
        long id = create(token, "测试路 5 号", false).path("id").asLong();
        String other = otherToken();

        mvc.perform(put("/api/mobile/addresses/" + id)
                        .header("Authorization", "Bearer " + other)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("非法修改", false)))
                .andExpect(status().isNotFound());
    }

    @Test
    void cannotDeleteAnotherCustomersAddress() throws Exception {
        String token = customerToken();
        long id = create(token, "测试路 6 号", false).path("id").asLong();
        String other = otherToken();

        mvc.perform(delete("/api/mobile/addresses/" + id)
                        .header("Authorization", "Bearer " + other))
                .andExpect(status().isNotFound());
    }
}
