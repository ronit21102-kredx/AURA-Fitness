package com.aurafitness.controller;

import com.aurafitness.repository.*;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CoachingCoreControllerTests {
    @Autowired MockMvc mvc;
    @Autowired AssignmentRepository assignments;
    @Autowired MembershipRepository memberships;
    @Autowired MembershipPlanRepository plans;
    @Autowired TrainerProfileRepository trainers;
    @Autowired ClientProfileRepository clients;
    @Autowired AppUserRepository users;
    @Autowired OrganizationRepository organizations;

    @AfterEach
    void clean() {
        assignments.deleteAll(); memberships.deleteAll(); plans.deleteAll();
        trainers.deleteAll(); clients.deleteAll(); users.deleteAll(); organizations.deleteAll();
    }

    @Test
    void assignmentLifecycleAndParticipantAccess() throws Exception {
        String org = organization("assignment-flow");
        String owner = ApiTestAuth.ownerToken(mvc, "assignment-flow");
        String trainer = user(org, owner, "trainer@example.com", "TRAINER");
        String client = user(org, owner, "client@example.com", "CLIENT");
        profile(org, trainer, owner, "trainer-profile", "{\"capacity\":1}");
        profile(org, client, owner, "client-profile", "{}");
        String path = base(org, "assignments");
        String id = id(mvc.perform(post(path).header("Authorization", owner).contentType(MediaType.APPLICATION_JSON)
                .content("{\"trainerId\":\"" + trainer + "\",\"clientId\":\"" + client + "\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("ACTIVE"))
                .andReturn().getResponse().getContentAsString());

        String trainerToken = ApiTestAuth.token(mvc, "assignment-flow", "trainer@example.com");
        String clientToken = ApiTestAuth.token(mvc, "assignment-flow", "client@example.com");
        mvc.perform(get(path).header("Authorization", trainerToken)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(id));
        mvc.perform(get(path + "/" + id).header("Authorization", clientToken)).andExpect(status().isOk());
        mvc.perform(get(base(org, "users")).header("Authorization", owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").exists());
        mvc.perform(get(base(org, "users")).header("Authorization", trainerToken)).andExpect(status().isForbidden());
        mvc.perform(post(path).header("Authorization", owner).contentType(MediaType.APPLICATION_JSON)
                .content("{\"trainerId\":\"" + trainer + "\",\"clientId\":\"" + client + "\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CLIENT_ALREADY_ASSIGNED"));
        mvc.perform(patch(path + "/" + id + "/end").header("Authorization", trainerToken)).andExpect(status().isForbidden());
        mvc.perform(patch(path + "/" + id + "/end").header("Authorization", owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ENDED"));
        mvc.perform(patch(path + "/" + id + "/end").header("Authorization", owner)).andExpect(status().isConflict());
        mvc.perform(patch(base(org, "users") + "/" + trainer + "/status").header("Authorization", owner)
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"SUSPENDED\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("SUSPENDED"));
        mvc.perform(get(path).header("Authorization", trainerToken)).andExpect(status().isForbidden());
    }

    @Test
    void assignmentRejectsCapacityAndCrossOrganizationParticipants() throws Exception {
        String org = organization("capacity-one");
        String other = organization("capacity-two");
        String owner = ApiTestAuth.ownerToken(mvc, "capacity-one");
        String otherOwner = ApiTestAuth.ownerToken(mvc, "capacity-two");
        String trainer = user(org, owner, "trainer@example.com", "TRAINER");
        String client = user(org, owner, "client@example.com", "CLIENT");
        profile(org, trainer, owner, "trainer-profile", "{\"capacity\":0}");
        profile(org, client, owner, "client-profile", "{}");
        mvc.perform(post(base(org, "assignments")).header("Authorization", owner).contentType(MediaType.APPLICATION_JSON)
                .content("{\"trainerId\":\"" + trainer + "\",\"clientId\":\"" + client + "\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("TRAINER_AT_CAPACITY"));
        mvc.perform(post(base(other, "assignments")).header("Authorization", owner).contentType(MediaType.APPLICATION_JSON)
                .content("{\"trainerId\":\"" + trainer + "\",\"clientId\":\"" + client + "\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(post(base(other, "assignments")).header("Authorization", otherOwner).contentType(MediaType.APPLICATION_JSON)
                .content("{\"trainerId\":\"" + trainer + "\",\"clientId\":\"" + client + "\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_ASSIGNMENT_PARTICIPANT"));
    }

    @Test
    void membershipPlanEnrollmentPaymentAndActivation() throws Exception {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        String org = organization("membership-flow");
        String owner = ApiTestAuth.ownerToken(mvc, "membership-flow");
        String client = user(org, owner, "client@example.com", "CLIENT");
        profile(org, client, owner, "client-profile", "{}");
        String planPath = base(org, "membership-plans");
        String plan = id(mvc.perform(post(planPath).header("Authorization", owner).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Monthly\",\"durationDays\":30,\"price\":999.00}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        mvc.perform(put(planPath + "/" + plan).header("Authorization", owner).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Monthly Plus\",\"durationDays\":30,\"price\":1099.00}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Monthly Plus"));
        String membershipPath = base(org, "memberships");
        String membership = id(mvc.perform(post(membershipPath).header("Authorization", owner).contentType(MediaType.APPLICATION_JSON)
                .content("{\"clientId\":\"" + client + "\",\"planId\":\"" + plan + "\",\"startsOn\":\"" + today + "\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.endsOn").value(today.plusDays(29).toString()))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn().getResponse().getContentAsString());
        String clientToken = ApiTestAuth.token(mvc, "membership-flow", "client@example.com");
        user(org, owner, "other@example.com", "CLIENT");
        String otherClientToken = ApiTestAuth.token(mvc, "membership-flow", "other@example.com");
        mvc.perform(get(membershipPath).header("Authorization", clientToken)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(membership));
        mvc.perform(get(membershipPath).header("Authorization", otherClientToken)).andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
        mvc.perform(get(membershipPath + "/" + membership).header("Authorization", otherClientToken))
                .andExpect(status().isForbidden());
        mvc.perform(patch(membershipPath + "/" + membership + "/activate").header("Authorization", owner))
                .andExpect(status().isConflict());
        mvc.perform(patch(membershipPath + "/" + membership + "/payment-status").header("Authorization", owner)
                .contentType(MediaType.APPLICATION_JSON).content("{\"paymentStatus\":\"PAID\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.paymentStatus").value("PAID"));
        mvc.perform(patch(membershipPath + "/" + membership + "/activate").header("Authorization", owner))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ACTIVE"));
        mvc.perform(post(membershipPath).header("Authorization", owner).contentType(MediaType.APPLICATION_JSON)
                .content("{\"clientId\":\"" + client + "\",\"planId\":\"" + plan + "\",\"startsOn\":\"" + today.plusDays(14) + "\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("MEMBERSHIP_OVERLAP"));
        mvc.perform(patch(planPath + "/" + plan + "/archive").header("Authorization", owner)).andExpect(status().isOk());
        mvc.perform(post(membershipPath).header("Authorization", owner).contentType(MediaType.APPLICATION_JSON)
                .content("{\"clientId\":\"" + client + "\",\"planId\":\"" + plan + "\",\"startsOn\":\"" + today.plusDays(31) + "\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PLAN_NOT_ACTIVE"));
        mvc.perform(patch(membershipPath + "/" + membership + "/cancel").header("Authorization", owner))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    void expiredMembershipCanBeClosedAndFollowedByNewEnrollment() throws Exception {
        LocalDate yesterday = LocalDate.now(ZoneOffset.UTC).minusDays(1);
        String org = organization("expiry-flow");
        String owner = ApiTestAuth.ownerToken(mvc, "expiry-flow");
        String client = user(org, owner, "client@example.com", "CLIENT");
        profile(org, client, owner, "client-profile", "{}");
        String plan = id(mvc.perform(post(base(org, "membership-plans")).header("Authorization", owner)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Day pass\",\"durationDays\":1,\"price\":0}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        String path = base(org, "memberships");
        String membership = id(mvc.perform(post(path).header("Authorization", owner).contentType(MediaType.APPLICATION_JSON)
                .content("{\"clientId\":\"" + client + "\",\"planId\":\"" + plan + "\",\"startsOn\":\"" + yesterday + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        mvc.perform(patch(path + "/" + membership + "/expire").header("Authorization", owner))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("EXPIRED"));
        mvc.perform(post(path).header("Authorization", owner).contentType(MediaType.APPLICATION_JSON)
                .content("{\"clientId\":\"" + client + "\",\"planId\":\"" + plan + "\",\"startsOn\":\"" + yesterday.plusDays(1) + "\"}"))
                .andExpect(status().isCreated());
    }

    private String organization(String slug) throws Exception {
        return id(mvc.perform(post("/api/v1/organizations").contentType(MediaType.APPLICATION_JSON)
                .content(ApiTestAuth.registration(slug))).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }
    private String user(String org, String token, String email, String role) throws Exception {
        return id(mvc.perform(post(base(org, "users")).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"secure-password\",\"displayName\":\"Member\",\"role\":\"" + role + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
    }
    private void profile(String org, String user, String token, String kind, String body) throws Exception {
        mvc.perform(post(base(org, "users") + "/" + user + "/" + kind).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isCreated());
    }
    private static String base(String org, String resource) { return "/api/v1/organizations/" + org + "/" + resource; }
    private static String id(String json) { return JsonPath.read(json, "$.id"); }
}
