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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

@SpringBootTest(properties="media.private-directory=target/test-media") @AutoConfigureMockMvc @ActiveProfiles("test") @Transactional
class PlatformFlowTests {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Test void demoLoginIsDisabledByDefault() throws Exception {
        postJson("/api/v1/auth/demo-login", null, Map.of("role", "client"), 404);
    }
    JsonNode postJson(String path,String token,Object body,int status) throws Exception {
        var request=post(path).contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsBytes(body));
        if(token!=null) request.header("Authorization","Bearer "+token);
        var result=mvc.perform(request).andReturn();
        assertThat(result.getResponse().getStatus()).as(path+" "+result.getResponse().getContentAsString()).isEqualTo(status);
        return mapper.readTree(result.getResponse().getContentAsString());
    }
    JsonNode getJson(String path,String token,int status) throws Exception {
        var result=mvc.perform(get(path).header("Authorization","Bearer "+token)).andReturn();
        assertThat(result.getResponse().getStatus()).as(path+" "+result.getResponse().getContentAsString()).isEqualTo(status);
        return mapper.readTree(result.getResponse().getContentAsString());
    }
    String account(String email) throws Exception {
        JsonNode signup=postJson("/api/v1/auth/signup",null,Map.of("email",email,"password","strong-password-123","displayName",email),201);
        postJson("/api/v1/auth/verify-email",null,Map.of("token",signup.get("verificationToken").asText()),200);
        return postJson("/api/v1/auth/account-login",null,Map.of("email",email,"password","strong-password-123"),200).get("accessToken").asText();
    }
    @Test void publishesOpenApiContract() throws Exception {
        var response=mvc.perform(get("/v3/api-docs")).andReturn().getResponse();
        assertThat(response.getStatus()).isEqualTo(200);
        JsonNode spec=mapper.readTree(response.getContentAsString());
        assertThat(spec.path("paths").has("/api/v1/me/workout-assignments/{assignmentId}/logs")).isTrue();
    }
    @Test void directCoachingJournalAndRevocation() throws Exception {
        String trainer=account("platform-trainer@example.com"),client=account("platform-client@example.com");
        String trainerId=getJson("/api/v1/me",trainer,200).get("id").asText();
        String clientId=getJson("/api/v1/me",client,200).get("id").asText();
        postJson("/api/v1/me/trainer-profile",trainer,Map.of("capacity",2),201);
        JsonNode invitation=postJson("/api/v1/me/coaching-invitations",trainer,Map.of("clientEmail","platform-client@example.com","scopes",new String[]{"workouts:write","workouts:read","nutrition:write","nutrition:read","progress:read","profile:read","photos:read","feedback:write"}),201);
        String relation=invitation.get("id").asText();
        assertThat(invitation.get("client_name").asText()).isEqualTo("platform-client@example.com");
        assertThat(getJson("/api/v1/me/coaching-invitations",client,200).get(0).get("trainer_name").asText()).isEqualTo("platform-trainer@example.com");
        getJson("/api/v1/clients/"+clientId+"/fitness-profile",trainer,403);
        postJson("/api/v1/me/coaching-invitations/"+relation+"/accept",client,Map.of(),200);
        JsonNode exercise=postJson("/api/v1/me/exercises",trainer,Map.of("name","Squat","movementType","STRENGTH"),201);
        Object[] sets={Map.of("reps",10)};
        Object[] exercises={Map.of("exerciseId",exercise.get("id").asText(),"sets",sets)};
        Object[] days={Map.of("dayOfWeek","MONDAY","exercises",exercises)};
        JsonNode plan=postJson("/api/v1/clients/"+clientId+"/workout-plans",trainer,Map.of("name","Week A","relationshipId",relation,"days",days),201);
        String planId=plan.get("id").asText(); String revision=plan.get("current_revision_id").asText();
        JsonNode revisions=getJson("/api/v1/workout-plans/"+planId+"/revisions",client,200);
        String day;
        JsonNode detail=getJson("/api/v1/workout-plans/"+planId,client,200);
        assertThat(detail.get("id").asText()).isEqualTo(planId);
        String content=revisions.get(0).get("content_json").asText();
        day=mapper.readTree(content).get(0).get("id").asText();
        String set=mapper.readTree(content).get(0).get("exercises").get(0).get("sets").get(0).get("id").asText();
        JsonNode assignment=postJson("/api/v1/workout-plans/"+planId+"/assignments",trainer,Map.of("revisionId",revision,"workoutDayId",day,"scheduledOn","2026-12-02","timezoneId","Asia/Kolkata"),201);
        String assignmentId=assignment.get("id").asText();
        JsonNode log=postJson("/api/v1/me/workout-assignments/"+assignmentId+"/logs",client,Map.of("performedOn","2026-12-02","status","COMPLETED","sets",new Object[]{Map.of("prescribedSetId",set,"reps",10,"weightKg",40)}),201);
        postJson("/api/v1/me/workout-logs/"+log.get("id").asText()+"/corrections",client,Map.of("reason","Offline correction","sets",new Object[]{Map.of("prescribedSetId",set,"reps",9,"weightKg",40)}),201);
        assertThat(getJson("/api/v1/me/workout-logs/"+log.get("id").asText()+"/corrections",client,200).size()).isEqualTo(1);
        postJson("/api/v1/workout-logs/"+log.get("id").asText()+"/feedback",trainer,Map.of("text","Good form"),201);
        postJson("/api/v1/clients/"+clientId+"/nutrition-plans",trainer,Map.of("name","Fuel","relationshipId",relation,"dailyKcal",2200),201);
        postJson("/api/v1/me/meal-logs",client,Map.of("eatenAt","2026-12-02T08:30:00+05:30","timezoneId","Asia/Kolkata","mealType","BREAKFAST","items",new Object[]{Map.of("name","Oats","kcal",300)}),201);
        postJson("/api/v1/me/measurements",client,Map.of("measuredOn","2026-12-02","type","WEIGHT","value",72.4,"unit","kg"),201);
        byte[] png=java.util.Base64.getDecoder().decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAusB9Y9l6L8AAAAASUVORK5CYII=");
        JsonNode intent=postJson("/api/v1/me/media/upload-intents",client,Map.of("mediaType","image/png","sizeBytes",png.length),201);
        String mediaId=intent.get("id").asText();
        var uploaded=mvc.perform(put("/api/v1/me/media/"+mediaId+"/content").header("Authorization","Bearer "+client).contentType("image/png").content(png)).andReturn().getResponse();
        assertThat(uploaded.getStatus()).isEqualTo(200);
        JsonNode photo=postJson("/api/v1/me/media/"+mediaId+"/finalize",client,Map.of("takenOn","2026-12-02"),200);
        String photoId=photo.get("id").asText();
        assertThat(mvc.perform(get("/api/v1/clients/"+clientId+"/progress-photos/"+photoId+"/download").header("Authorization","Bearer "+trainer)).andReturn().getResponse().getStatus()).isEqualTo(200);
        JsonNode dashboard=getJson("/api/v1/me/dashboard?from=2026-12-01&to=2026-12-03",client,200);
        assertThat(dashboard.get("completedWorkouts").asInt()).isEqualTo(1);
        assertThat(dashboard.get("mealLogs").asInt()).isEqualTo(1);
        postJson("/api/v1/me/coaching-relationships/"+relation+"/revoke",client,Map.of(),200);
        getJson("/api/v1/clients/"+clientId+"/meal-logs",trainer,403);
        assertThat(mvc.perform(get("/api/v1/clients/"+clientId+"/progress-photos/"+photoId+"/download").header("Authorization","Bearer "+trainer)).andReturn().getResponse().getStatus()).isEqualTo(403);
        String nextTrainer=account("next-trainer@example.com");
        postJson("/api/v1/me/trainer-profile",nextTrainer,Map.of("capacity",1),201);
        String nextInvite=postJson("/api/v1/me/coaching-invitations",nextTrainer,Map.of("clientAccountId",clientId,"scopes",new String[]{"workouts:read","nutrition:read","photos:read"}),201).get("id").asText();
        postJson("/api/v1/me/coaching-invitations/"+nextInvite+"/accept",client,Map.of(),200);
        assertThat(getJson("/api/v1/clients/"+clientId+"/workout-logs",nextTrainer,200).size()).isZero();
        assertThat(getJson("/api/v1/clients/"+clientId+"/progress-photos",nextTrainer,200).size()).isZero();
        assertThat(mvc.perform(delete("/api/v1/me/progress-photos/"+photoId).header("Authorization","Bearer "+client)).andReturn().getResponse().getStatus()).isEqualTo(204);
        assertThat(mvc.perform(get("/api/v1/me/progress-photos/"+photoId+"/download").header("Authorization","Bearer "+client)).andReturn().getResponse().getStatus()).isEqualTo(409);
        java.nio.file.Files.deleteIfExists(java.nio.file.Path.of("target/test-media",clientId,mediaId));
        assertThat(trainerId).isNotBlank();
    }
}
