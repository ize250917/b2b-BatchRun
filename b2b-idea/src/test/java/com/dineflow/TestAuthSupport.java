package com.dineflow;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Shared login helper for integration tests. It performs the real login request
 * through the security filter chain and returns the JWT only; callers assert
 * whatever role/claims they need themselves.
 */
public final class TestAuthSupport {

    private TestAuthSupport() {
    }

    public static String login(MockMvc mvc, ObjectMapper json, String username, String password, String type)
            throws Exception {
        Map<String, String> body = new LinkedHashMap<>();
        body.put("username", username);
        body.put("password", password);
        body.put("type", type);

        String response = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        return json.readTree(response).path("data").path("token").asText();
    }
}
