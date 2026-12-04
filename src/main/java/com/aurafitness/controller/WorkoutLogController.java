package com.aurafitness.controller;

import com.aurafitness.service.PlatformStore;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.*;

@RestController
@RequestMapping("/api/v1")
public class WorkoutLogController {
    private final PlatformStore s;
    public WorkoutLogController(PlatformStore s) { this.s=s; }
    @PostMapping("/me/workout-assignments/{assignmentId}/logs") @ResponseStatus(HttpStatus.CREATED) @Transactional
    public Map<String,Object> log(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID assignmentId,@RequestHeader(value="Idempotency-Key",required=false) String key,@RequestBody Map<String,Object> b) {
        UUID actor=s.actor(jwt);
        if(key!=null) {
            if(key.isBlank()||key.length()>100) throw s.bad("Invalid Idempotency-Key");
            List<Map<String,Object>> prior=s.rows("SELECT * FROM workout_logs WHERE client_account_id=? AND idempotency_key=?",actor,key);
            if(!prior.isEmpty()) { if(!assignmentId.equals(s.uid(prior.get(0),"assignment_id"))) throw s.conflict("Idempotency-Key reused for another assignment"); return prior.get(0); }
        }
        Map<String,Object> a=s.one("SELECT * FROM workout_assignments WHERE id=?",assignmentId); s.owner(actor,s.uid(a,"client_account_id"));
        if(!"SCHEDULED".equals(a.get("status"))) throw s.conflict("Assignment already logged");
        if(!(b.get("sets") instanceof List<?> sets)) throw s.bad("sets must be an array");
        Set<String> prescribed=prescribedSets(s.uid(a,"plan_revision_id"),String.valueOf(a.get("workout_day_id")));
        for(Object item:sets) {
            if(!(item instanceof Map<?,?> set)) throw s.bad("Invalid performed set");
            String target=String.valueOf(set.get("prescribedSetId")); if(!prescribed.contains(target)) throw s.bad("Set is not in pinned revision");
            if(set.get("reps")!=null && (!(set.get("reps") instanceof Number n)||n.intValue()<0)) throw s.bad("reps must be nonnegative");
            if(set.get("weightKg")!=null && (!(set.get("weightKg") instanceof Number n)||n.doubleValue()<0)) throw s.bad("weightKg must be nonnegative");
        }
        LocalDate performed; try { performed=LocalDate.parse(s.required(b,"performedOn")); } catch(Exception e) { throw s.bad("Invalid performedOn"); }
        String status=s.required(b,"status"); if(!Set.of("COMPLETED","PARTIAL","SKIPPED").contains(status)) throw s.bad("Invalid log status");
        UUID id=s.id(); String finalKey=key;
        return s.unique(() -> {
            s.db.update("INSERT INTO workout_logs(id,assignment_id,client_account_id,plan_revision_id,performed_on,status,client_feedback,actual_json,idempotency_key,created_at) VALUES(?,?,?,?,?,?,?,?,?,?)",id,assignmentId,actor,a.get("plan_revision_id"),performed,status,b.get("clientFeedback"),s.json(sets),finalKey,s.now());
            s.db.update("UPDATE workout_assignments SET status='LOGGED' WHERE id=?",assignmentId);
            s.audit(actor,"SUBMIT","WORKOUT_LOG",id);
            return logRow(id);
        });
    }
    @SuppressWarnings("unchecked") private Set<String> prescribedSets(UUID revision,String dayId) {
        Map<String,Object> r=s.one("SELECT content_json FROM workout_plan_revisions WHERE id=?",revision);
        Set<String> ids=new HashSet<>();
        for(Map<String,Object> day:(List<Map<String,Object>>)s.parsed(String.valueOf(r.get("content_json")))) if(dayId.equals(day.get("id")))
            for(Map<String,Object> ex:(List<Map<String,Object>>)day.get("exercises")) for(Map<String,Object> target:(List<Map<String,Object>>)ex.get("sets")) ids.add(String.valueOf(target.get("id")));
        return ids;
    }
    @GetMapping("/me/workout-logs") public List<Map<String,Object>> logs(@AuthenticationPrincipal Jwt jwt,@RequestParam(defaultValue="50") int limit) { return logs(s.actor(jwt),limit); }
    @GetMapping("/clients/{clientId}/workout-logs") public List<Map<String,Object>> clientLogs(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID clientId,@RequestParam(defaultValue="50") int limit) {
        Map<String,Object> grant=s.grant(s.actor(jwt),clientId,"workouts:read");
        if(limit<1||limit>100) throw s.bad("limit must be 1-100");
        List<Map<String,Object>> rows=s.rows("SELECT * FROM workout_logs WHERE client_account_id=? AND created_at>=? ORDER BY created_at DESC LIMIT ?",clientId,s.historySince(grant),limit);
        rows.forEach(r->r.put("sets",s.parsed(String.valueOf(r.get("actual_json"))))); return rows;
    }
    private List<Map<String,Object>> logs(UUID client,int limit) {
        if(limit<1||limit>100) throw s.bad("limit must be 1-100");
        List<Map<String,Object>> rows=s.rows("SELECT * FROM workout_logs WHERE client_account_id=? ORDER BY created_at DESC LIMIT ?",client,limit);
        rows.forEach(r->r.put("sets",s.parsed(String.valueOf(r.get("actual_json"))))); return rows;
    }
    @GetMapping("/me/workout-logs/{id}") public Map<String,Object> getLog(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id) {
        Map<String,Object> row=logRow(id); s.owner(s.actor(jwt),s.uid(row,"client_account_id")); return row;
    }
    @PostMapping("/me/workout-logs/{id}/corrections") @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> correction(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id,@RequestBody Map<String,Object> body) {
        UUID actor=s.actor(jwt); Map<String,Object> log=logRow(id); s.owner(actor,s.uid(log,"client_account_id"));
        if(!(body.get("sets") instanceof List<?> sets)) throw s.bad("sets must be an array");
        Map<String,Object> assignment=s.one("SELECT workout_day_id FROM workout_assignments WHERE id=?",s.uid(log,"assignment_id"));
        Set<String> prescribed=prescribedSets(s.uid(log,"plan_revision_id"),String.valueOf(assignment.get("workout_day_id")));
        for(Object item:sets) {
            if(!(item instanceof Map<?,?> target)||!prescribed.contains(String.valueOf(target.get("prescribedSetId")))) throw s.bad("Correction set is not in pinned revision");
        }
        UUID correction=s.id(); s.db.update("INSERT INTO workout_log_corrections(id,log_id,client_account_id,reason,actual_json,created_at) VALUES(?,?,?,?,?,?)",correction,id,actor,s.required(body,"reason"),s.json(sets),s.now());
        s.audit(actor,"CORRECT","WORKOUT_LOG",id);
        return s.one("SELECT * FROM workout_log_corrections WHERE id=?",correction);
    }
    @GetMapping("/me/workout-logs/{id}/corrections") public List<Map<String,Object>> corrections(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id) {
        Map<String,Object> log=logRow(id); s.owner(s.actor(jwt),s.uid(log,"client_account_id"));
        return s.rows("SELECT * FROM workout_log_corrections WHERE log_id=? ORDER BY created_at",id);
    }
    @GetMapping("/clients/{clientId}/workout-logs/{id}") public Map<String,Object> clientLog(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID clientId,@PathVariable UUID id) {
        Map<String,Object> grant=s.grant(s.actor(jwt),clientId,"workouts:read"); Map<String,Object> row=logRow(id);
        if(!clientId.equals(s.uid(row,"client_account_id"))) throw new com.aurafitness.exception.CoachingException(HttpStatus.NOT_FOUND,"NOT_FOUND","Resource not found");
        if(s.instant(row.get("created_at")).isBefore(s.historySince(grant))) throw new com.aurafitness.exception.CoachingException(HttpStatus.NOT_FOUND,"NOT_FOUND","Resource not found");
        return row;
    }
    @PostMapping("/workout-logs/{id}/feedback") @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> feedback(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id,@RequestBody Map<String,Object> b) {
        UUID actor=s.actor(jwt); Map<String,Object> log=logRow(id); UUID client=s.uid(log,"client_account_id");
        if(!actor.equals(client)) {
            Map<String,Object> grant=s.grant(actor,client,"feedback:write");
            if(s.instant(log.get("created_at")).isBefore(s.historySince(grant))) throw new com.aurafitness.exception.CoachingException(HttpStatus.NOT_FOUND,"NOT_FOUND","Resource not found");
        }
        UUID feedback=s.id(); s.db.update("INSERT INTO workout_feedback(id,log_id,author_account_id,client_account_id,text,created_at) VALUES(?,?,?,?,?,?)",feedback,id,actor,client,s.required(b,"text"),s.now());
        return s.one("SELECT * FROM workout_feedback WHERE id=?",feedback);
    }
    @GetMapping("/me/workout-logs/{id}/feedback") public List<Map<String,Object>> feedbackList(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id) {
        Map<String,Object> log=logRow(id); s.owner(s.actor(jwt),s.uid(log,"client_account_id"));
        return s.rows("SELECT * FROM workout_feedback WHERE log_id=? ORDER BY created_at",id);
    }
    @GetMapping("/trainers/me/pending-reviews") public List<Map<String,Object>> pending(@AuthenticationPrincipal Jwt jwt) {
        UUID actor=s.actor(jwt); s.trainer(actor);
        return s.rows("SELECT l.* FROM workout_logs l JOIN coaching_relationships r ON r.client_account_id=l.client_account_id WHERE r.trainer_account_id=? AND r.status='ACTIVE' AND r.grant_scopes LIKE '%workouts:read%' AND (l.created_at>=r.accepted_at OR r.grant_scopes LIKE '%history:read%') AND NOT EXISTS (SELECT 1 FROM workout_reviews v WHERE v.log_id=l.id) ORDER BY l.created_at LIMIT 100",actor);
    }
    @PostMapping("/workout-logs/{id}/review") public Map<String,Object> review(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id) {
        UUID actor=s.actor(jwt); Map<String,Object> log=logRow(id); Map<String,Object> grant=s.grant(actor,s.uid(log,"client_account_id"),"workouts:read");
        if(s.instant(log.get("created_at")).isBefore(s.historySince(grant))) throw new com.aurafitness.exception.CoachingException(HttpStatus.NOT_FOUND,"NOT_FOUND","Resource not found");
        return s.unique(() -> { s.db.update("INSERT INTO workout_reviews(log_id,trainer_account_id,status,reviewed_at) VALUES(?,?,?,?)",id,actor,"REVIEWED",s.now()); return s.one("SELECT * FROM workout_reviews WHERE log_id=?",id); });
    }
    private Map<String,Object> logRow(UUID id) { Map<String,Object> row=s.one("SELECT * FROM workout_logs WHERE id=?",id); row.put("sets",s.parsed(String.valueOf(row.get("actual_json")))); return row; }
}
