package com.aurafitness.controller;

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

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest(properties = {
        "AURA_DEMO_ENABLED=true",
        "AURA_DEMO_CLIENT_EMAIL=demo-client@example.test",
        "AURA_DEMO_TRAINER_EMAIL=demo-trainer@example.test"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class DemoAuthControllerTests {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;

    private JsonNode postJson(String path, Map<String, ?> body, int status) throws Exception {
        var response = mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsBytes(body))).andReturn().getResponse();
        assertThat(response.getStatus()).as(path + " " + response.getContentAsString()).isEqualTo(status);
        return mapper.readTree(response.getContentAsString());
    }

    @Test void onlyConfiguredActiveAccountsCanUseDemoLogin() throws Exception {
        for (String email : new String[]{"demo-client@example.test", "demo-trainer@example.test", "other@example.test"}) {
            JsonNode signup = postJson("/api/v1/auth/signup", Map.of("email", email,
                    "password", "strong-password-123", "displayName", email), 201);
            postJson("/api/v1/auth/verify-email", Map.of("token", signup.get("verificationToken").asText()), 200);
        }
        postJson("/api/v1/auth/demo-login", Map.of("role", "other"), 400);
        for (String role : new String[]{"client", "trainer"}) {
            String token = postJson("/api/v1/auth/demo-login", Map.of("role", role), 200).get("accessToken").asText();
            var response = mvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + token)).andReturn().getResponse();
            assertThat(response.getStatus()).isEqualTo(200);
            assertThat(mapper.readTree(response.getContentAsString()).get("email").asText())
                    .isEqualTo("demo-" + role + "@example.test");
        }
    }
}
