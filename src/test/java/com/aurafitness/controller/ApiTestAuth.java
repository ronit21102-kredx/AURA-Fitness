package com.aurafitness.controller;

import com.jayway.jsonpath.JsonPath;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

final class ApiTestAuth {
    private ApiTestAuth() {
    }

    static String registration(String slug) {
        return """
                {"name":"AURA Fitness","slug":"%s","timezone":"UTC",
                 "owner":{"email":"owner@example.com","password":"secure-password","displayName":"Owner"}}
                """.formatted(slug);
    }

    static String token(MockMvc mockMvc, String slug, String email) throws Exception {
        String response = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"organizationSlug":"%s","email":"%s","password":"secure-password"}
                                """.formatted(slug, email)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(response, "$.accessToken");
    }

    static String ownerToken(MockMvc mockMvc, String slug) throws Exception {
        return token(mockMvc, slug, "owner@example.com");
    }
}
