package com.aurafitness.controller;

import com.aurafitness.repository.AppUserRepository;
import com.aurafitness.repository.ClientProfileRepository;
import com.aurafitness.repository.OrganizationRepository;
import com.aurafitness.repository.TrainerProfileRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProfileControllerTests {
    @Autowired MockMvc mockMvc;
    @Autowired TrainerProfileRepository trainers;
    @Autowired ClientProfileRepository clients;
    @Autowired AppUserRepository users;
    @Autowired OrganizationRepository organizations;

    @AfterEach
    void clean() {
        trainers.deleteAll();
        clients.deleteAll();
        users.deleteAll();
        organizations.deleteAll();
    }

    @Test
    void createsAndRetrievesRoleMatchedProfiles() throws Exception {
        String org = organization("aura-profiles");
        String token = ApiTestAuth.ownerToken(mockMvc, "aura-profiles");
        String trainer = user(org, token, "trainer@aura.fit", "TRAINER");
        String client = user(org, token, "client@aura.fit", "CLIENT");

        mockMvc.perform(post(path(org, trainer, "trainer-profile"))
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(""" 
                                {"certification":"NASM","bio":"Strength coach","capacity":12}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.capacity").value(12));
        mockMvc.perform(get(path(org, trainer, "trainer-profile")).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.certification").value("NASM"));

        mockMvc.perform(post(path(org, client, "client-profile"))
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"dateOfBirth":"1998-04-12","goals":"Build strength","emergencyContact":"Family"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.goals").value("Build strength"));
        mockMvc.perform(get(path(org, client, "client-profile")).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dateOfBirth").value("1998-04-12"));
    }

    @Test
    void rejectsWrongRoleDuplicateInvalidCapacityAndCrossOrganizationLookup() throws Exception {
        String org = organization("aura-one");
        String otherOrg = organization("aura-two");
        String token = ApiTestAuth.ownerToken(mockMvc, "aura-one");
        String trainer = user(org, token, "trainer@aura.fit", "TRAINER");
        String endpoint = path(org, trainer, "trainer-profile");

        mockMvc.perform(post(path(org, trainer, "client-profile"))
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PROFILE_ROLE_MISMATCH"));
        mockMvc.perform(post(endpoint).header("Authorization", token).contentType(MediaType.APPLICATION_JSON).content("{\"capacity\":-1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        mockMvc.perform(post(endpoint).header("Authorization", token).contentType(MediaType.APPLICATION_JSON).content("{\"capacity\":3}"))
                .andExpect(status().isCreated());
        mockMvc.perform(post(endpoint).header("Authorization", token).contentType(MediaType.APPLICATION_JSON).content("{\"capacity\":3}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PROFILE_ALREADY_EXISTS"));
        mockMvc.perform(get(path(otherOrg, trainer, "trainer-profile")).header("Authorization", token))
                .andExpect(status().isForbidden());
    }

    private String path(String org, String user, String kind) {
        return "/api/v1/organizations/" + org + "/users/" + user + "/" + kind;
    }

    private String organization(String slug) throws Exception {
        String body = mockMvc.perform(post("/api/v1/organizations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ApiTestAuth.registration(slug)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private String user(String org, String token, String email, String role) throws Exception {
        String body = mockMvc.perform(post("/api/v1/organizations/{org}/users", org)
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"secure-password\",\"displayName\":\"Member\",\"role\":\"" + role + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }
}
