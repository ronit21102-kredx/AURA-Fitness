package com.aurafitness.controller;

import com.aurafitness.repository.AppUserRepository;
import com.aurafitness.repository.OrganizationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class UserControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AppUserRepository userRepository;

    @Autowired
    private OrganizationRepository organizationRepository;

    @BeforeEach
    void cleanDatabase() {
        userRepository.deleteAll();
        organizationRepository.deleteAll();
    }

    @Test
    void createsAndRetrievesOrganizationUser() throws Exception {
        String organizationId = createOrganization("aura-fitness");
        String token = ApiTestAuth.ownerToken(mockMvc, "aura-fitness");

        String response = mockMvc.perform(post("/api/v1/organizations/{organizationId}/users", organizationId)
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "Owner@AURA.fit",
                                  "password": "secure-password",
                                  "displayName": "AURA Owner",
                                  "role": "OWNER"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string(
                        "Location",
                        matchesPattern(".*/api/v1/organizations/[0-9a-f-]+/users/[0-9a-f-]+$")
                ))
                .andExpect(jsonPath("$.organizationId").value(organizationId))
                .andExpect(jsonPath("$.email").value("owner@aura.fit"))
                .andExpect(jsonPath("$.displayName").value("AURA Owner"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.roles", hasItem("OWNER")))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andReturn()
                .getResponse()
                .getContentAsString();

        String userId = com.jayway.jsonpath.JsonPath.read(response, "$.id");

        mockMvc.perform(get(
                        "/api/v1/organizations/{organizationId}/users/{userId}",
                        organizationId,
                        userId
                ).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(userId))
                .andExpect(jsonPath("$.organizationId").value(organizationId));
    }

    @Test
    void returnsConflictForDuplicateEmailWithinOrganization() throws Exception {
        String organizationId = createOrganization("aura-fitness");
        String token = ApiTestAuth.ownerToken(mockMvc, "aura-fitness");
        String request = """
                {
                  "email": "owner@aura.fit",
                  "password": "secure-password",
                  "displayName": "Owner",
                  "role": "OWNER"
                }
                """;

        mockMvc.perform(post("/api/v1/organizations/{organizationId}/users", organizationId)
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/organizations/{organizationId}/users", organizationId)
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("USER_EMAIL_EXISTS"));
    }

    private String createOrganization(String slug) throws Exception {
        String response = mockMvc.perform(post("/api/v1/organizations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ApiTestAuth.registration(slug)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return com.jayway.jsonpath.JsonPath.read(response, "$.id");
    }
}
