package com.aurafitness.controller;

import com.aurafitness.repository.AppUserRepository;
import com.aurafitness.repository.OrganizationRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthenticationControllerTests {
    @Autowired MockMvc mockMvc;
    @Autowired JwtDecoder jwtDecoder;
    @Autowired AppUserRepository users;
    @Autowired OrganizationRepository organizations;
    @Autowired JdbcTemplate jdbcTemplate;

    @BeforeEach
    void clean() {
        users.deleteAll();
        organizations.deleteAll();
    }

    @Test
    void logsInWithinOrganizationAndIssuesVerifiedToken() throws Exception {
        String organizationId = createOrganization("aura-fitness");
        String userId = createUser(organizationId);

        String response = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginRequest("AURA-Fitness", "Trainer@AURA.fit", "secure-password")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresAt").exists())
                .andReturn().getResponse().getContentAsString();

        Jwt jwt = jwtDecoder.decode(JsonPath.read(response, "$.accessToken"));
        assertThat(jwt.getSubject()).isEqualTo(userId);
        assertThat(jwt.getClaimAsString("organizationId")).isEqualTo(organizationId);
        assertThat(jwt.getClaimAsStringList("roles")).containsExactly("TRAINER");
        assertThat(jwt.getExpiresAt()).isAfter(jwt.getIssuedAt());
    }

    @Test
    void rejectsWrongPasswordAndUnknownOrganizationWithSameResponse() throws Exception {
        String organizationId = createOrganization("aura-fitness");
        createUser(organizationId);

        for (String request : new String[] {
                loginRequest("aura-fitness", "trainer@aura.fit", "wrong-password"),
                loginRequest("other-organization", "trainer@aura.fit", "secure-password")
        }) {
            mockMvc.perform(post("/api/v1/auth/login")
                            .contentType(MediaType.APPLICATION_JSON).content(request))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                    .andExpect(jsonPath("$.accessToken").doesNotExist());
        }
    }

    @Test
    void rejectsSuspendedUserAndOrganization() throws Exception {
        String organizationId = createOrganization("aura-fitness");
        String userId = createUser(organizationId);
        String request = loginRequest("aura-fitness", "trainer@aura.fit", "secure-password");

        jdbcTemplate.update("UPDATE users SET status = 'SUSPENDED' WHERE id = ?", java.util.UUID.fromString(userId));
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isUnauthorized());

        jdbcTemplate.update("UPDATE users SET status = 'ACTIVE' WHERE id = ?", java.util.UUID.fromString(userId));
        jdbcTemplate.update("UPDATE organizations SET status = 'SUSPENDED' WHERE id = ?", java.util.UUID.fromString(organizationId));
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void protectsRoutesAndEnforcesCurrentRoleAndOrganization() throws Exception {
        String organizationId = createOrganization("aura-fitness");
        String otherOrganizationId = createOrganization("other-aura");
        String trainerId = createUser(organizationId);
        String trainerToken = ApiTestAuth.token(mockMvc, "aura-fitness", "trainer@aura.fit");
        String ownUserPath = "/api/v1/organizations/" + organizationId + "/users/" + trainerId;

        mockMvc.perform(get(ownUserPath)).andExpect(status().isUnauthorized());
        mockMvc.perform(get(ownUserPath).header("Authorization", "Bearer invalid-token"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get(ownUserPath).header("Authorization", trainerToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/organizations/{id}/users", organizationId)
                        .header("Authorization", trainerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"new@aura.fit","password":"secure-password","displayName":"New","role":"OWNER"}
                                """))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/organizations/{id}", otherOrganizationId)
                        .header("Authorization", trainerToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        jdbcTemplate.update("UPDATE users SET status = 'SUSPENDED' WHERE id = ?", java.util.UUID.fromString(trainerId));
        mockMvc.perform(get(ownUserPath).header("Authorization", trainerToken))
                .andExpect(status().isForbidden());
    }

    private String createOrganization(String slug) throws Exception {
        String response = mockMvc.perform(post("/api/v1/organizations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ApiTestAuth.registration(slug)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.id");
    }

    private String createUser(String organizationId) throws Exception {
        String response = mockMvc.perform(post("/api/v1/organizations/{organizationId}/users", organizationId)
                        .header("Authorization", ApiTestAuth.ownerToken(mockMvc, "aura-fitness"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"trainer@aura.fit","password":"secure-password","displayName":"Trainer","role":"TRAINER"}
                                """))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.id");
    }

    private String loginRequest(String slug, String email, String password) {
        return "{\"organizationSlug\":\"" + slug + "\",\"email\":\"" + email + "\",\"password\":\"" + password + "\"}";
    }
}
