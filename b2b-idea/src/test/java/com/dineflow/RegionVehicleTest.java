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
import java.util.LinkedHashMap;
import java.util.Map;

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
class RegionVehicleTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    private String login(String username, String password, String type) throws Exception {
        return TestAuthSupport.login(mvc, json, username, password, type);
    }

    private String body(Object value) throws Exception {
        return json.writeValueAsString(value);
    }

    // ----------------------------------------------------------------- regions

    @Test
    void region_crud_round_trip() throws Exception {
        String token = login("admin", "123456", "ADMIN");

        mvc.perform(get("/api/admin/regions").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.length()").value(3))
                .andExpect(jsonPath("$.data[0].name").value("城东"))
                .andExpect(jsonPath("$.data[0].status").value("ENABLED"));

        Map<String, Object> create = new LinkedHashMap<>();
        create.put("name", "城北");
        create.put("depotLng", 118.810000);
        create.put("depotLat", 32.100000);
        create.put("sort", 4);

        String created = mvc.perform(post("/api/admin/regions")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(create)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.name").value("城北"))
                .andExpect(jsonPath("$.data.status").value("ENABLED"))
                .andExpect(jsonPath("$.data.sort").value(4))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        long id = json.readTree(created).path("data").path("id").asLong();

        Map<String, Object> update = new LinkedHashMap<>();
        update.put("name", "城北新区");
        update.put("sort", 5);
        update.put("status", "DISABLED");

        mvc.perform(put("/api/admin/regions/" + id)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(update)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("城北新区"))
                .andExpect(jsonPath("$.data.sort").value(5))
                .andExpect(jsonPath("$.data.status").value("DISABLED"));

        mvc.perform(get("/api/admin/regions").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(4));

        mvc.perform(delete("/api/admin/regions/" + id)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        mvc.perform(get("/api/admin/regions").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(3));
    }

    @Test
    void referenced_region_cannot_be_deleted() throws Exception {
        String token = login("admin", "123456", "ADMIN");

        mvc.perform(delete("/api/admin/regions/1")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(409));
    }

    // ---------------------------------------------------------------- vehicles

    @Test
    void vehicle_crud_round_trip_exposes_region_and_driver_names() throws Exception {
        String token = login("dispatcher", "123456", "ADMIN");

        mvc.perform(get("/api/admin/vehicles").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.length()").value(4))
                .andExpect(jsonPath("$.data[0].plateNumber").value("苏A12345"))
                .andExpect(jsonPath("$.data[0].regionName").value("城东"))
                .andExpect(jsonPath("$.data[0].driverName").value("王司机"))
                .andExpect(jsonPath("$.data[0].loadingRate").value(0))
                .andExpect(jsonPath("$.data[3].status").value("DISABLED"));

        Map<String, Object> create = new LinkedHashMap<>();
        create.put("plateNumber", "苏A99999");
        create.put("loadCapacityKg", 6000.00);
        create.put("volumeCapacityM3", 25.5);
        create.put("regionId", 2);
        create.put("defaultDriverId", 3);

        String created = mvc.perform(post("/api/admin/vehicles")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(create)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.plateNumber").value("苏A99999"))
                .andExpect(jsonPath("$.data.status").value("ENABLED"))
                .andExpect(jsonPath("$.data.regionId").value(2))
                .andExpect(jsonPath("$.data.regionName").value("城西"))
                .andExpect(jsonPath("$.data.driverName").value("王司机"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        long id = json.readTree(created).path("data").path("id").asLong();

        Map<String, Object> update = new LinkedHashMap<>();
        update.put("plateNumber", "苏A99998");
        update.put("regionId", 3);
        update.put("volumeCapacityM3", 30.0);

        mvc.perform(put("/api/admin/vehicles/" + id)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(update)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.plateNumber").value("苏A99998"))
                .andExpect(jsonPath("$.data.regionId").value(3))
                .andExpect(jsonPath("$.data.regionName").value("城南"))
                .andExpect(jsonPath("$.data.driverName").value("王司机"));

        mvc.perform(patch("/api/admin/vehicles/" + id + "/status")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DISABLED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DISABLED"));

        mvc.perform(get("/api/admin/vehicles").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(5));
    }

    @Test
    void duplicate_plate_returns_409() throws Exception {
        String token = login("admin", "123456", "ADMIN");

        mvc.perform(post("/api/admin/vehicles")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"plateNumber\":\"苏A12345\",\"loadCapacityKg\":5000,"
                                + "\"volumeCapacityM3\":20,\"regionId\":1}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(409));
    }

    @Test
    void vehicle_delete_requires_no_wave_references() throws Exception {
        String token = login("admin", "123456", "ADMIN");

        // Seeded vehicle 4 has no delivery wave and can be removed physically.
        mvc.perform(delete("/api/admin/vehicles/4")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        mvc.perform(get("/api/admin/vehicles").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(3));

        // Seeded vehicle 1 is referenced by a seeded delivery wave.
        mvc.perform(delete("/api/admin/vehicles/1")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(409));
    }

    @Test
    void default_driver_must_have_driver_role() throws Exception {
        String token = login("admin", "123456", "ADMIN");

        mvc.perform(post("/api/admin/vehicles")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"plateNumber\":\"苏A88888\",\"loadCapacityKg\":5000,"
                                + "\"volumeCapacityM3\":20,\"regionId\":1,\"defaultDriverId\":1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void driver_cannot_manage_regions_or_vehicles() throws Exception {
        String token = login("driver01", "123456", "ADMIN");

        mvc.perform(get("/api/admin/regions").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));

        mvc.perform(get("/api/admin/vehicles").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));
    }

    @Test
    void vehicle_equivalent_capacity_create_read_update_and_validation() throws Exception {
        String token = login("admin", "123456", "ADMIN");

        Map<String, Object> create = new LinkedHashMap<>();
        create.put("plateNumber", "苏A70001");
        create.put("loadCapacityKg", 6000.00);
        create.put("volumeCapacityM3", 25.5);
        create.put("equivalentCapacity", 120.5);
        create.put("regionId", 2);
        create.put("defaultDriverId", 3);

        String created = mvc.perform(post("/api/admin/vehicles")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(create)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.equivalentCapacity").value(120.5))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        long id = json.readTree(created).path("data").path("id").asLong();

        String listed = mvc.perform(get("/api/admin/vehicles").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode found = null;
        for (JsonNode row : json.readTree(listed).path("data")) {
            if (row.path("id").asLong() == id) {
                found = row;
            }
        }
        assertThat(found).isNotNull();
        assertThat(found.path("equivalentCapacity").decimalValue()).isEqualByComparingTo("120.5");

        Map<String, Object> update = new LinkedHashMap<>();
        update.put("equivalentCapacity", 160.0);
        mvc.perform(put("/api/admin/vehicles/" + id)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(update)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.equivalentCapacity").value(160.0));

        Map<String, Object> negative = new LinkedHashMap<>();
        negative.put("equivalentCapacity", -1);
        mvc.perform(put("/api/admin/vehicles/" + id)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(negative)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));

        Map<String, Object> negativeCreate = new LinkedHashMap<>();
        negativeCreate.put("plateNumber", "苏A70003");
        negativeCreate.put("equivalentCapacity", -5);
        negativeCreate.put("regionId", 1);
        mvc.perform(post("/api/admin/vehicles")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(negativeCreate)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void vehicle_equivalent_capacity_defaults_to_zero() throws Exception {
        String token = login("admin", "123456", "ADMIN");
        Map<String, Object> create = new LinkedHashMap<>();
        create.put("plateNumber", "苏A70002");
        create.put("regionId", 1);

        mvc.perform(post("/api/admin/vehicles")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(create)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.equivalentCapacity").value(0));
    }
}
