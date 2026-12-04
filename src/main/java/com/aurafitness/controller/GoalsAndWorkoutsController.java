package com.aurafitness.controller;

import com.aurafitness.service.PlatformStore;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

@RestController
@RequestMapping("/api/v1")
public class GoalsAndWorkoutsController {
    private static final Map<String,String> GOAL_UNITS=Map.of("WEIGHT","kg","BODY_FAT","percent","STEPS","count","DISTANCE","km","WORKOUTS","count");
    private final PlatformStore s;
    public GoalsAndWorkoutsController(PlatformStore s) { this.s=s; }
    private LocalDate date(Object value) { try { return LocalDate.parse(String.valueOf(value)); } catch(Exception e) { throw s.bad("Valid ISO date required"); } }
    private void goalAccess(UUID actor,UUID client,String scope) { if(!actor.equals(client)) s.grant(actor,client,scope); }

    @PostMapping("/me/goals") @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> goal(@AuthenticationPrincipal Jwt jwt,@RequestBody Map<String,Object> body) { UUID actor=s.actor(jwt); return makeGoal(actor,actor,body); }
    @PostMapping("/clients/{clientId}/goals") @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> clientGoal(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID clientId,@RequestBody Map<String,Object> body) { UUID actor=s.actor(jwt); s.grant(actor,clientId,"goals:write"); return makeGoal(actor,clientId,body); }
    private Map<String,Object> makeGoal(UUID actor,UUID client,Map<String,Object> b) {
        String type=s.required(b,"type"),unit=s.required(b,"unit"); Number target=s.number(b,"targetValue",true);
        if(!unit.equals(GOAL_UNITS.get(type))) throw s.bad("Goal type and unit do not match");
        LocalDate start=date(b.get("startsOn")), end=b.get("targetOn")==null?null:date(b.get("targetOn"));
        if(end!=null&&end.isBefore(start)) throw s.bad("targetOn precedes startsOn");
        UUID id=s.id(); s.db.update("INSERT INTO fitness_goals(id,client_account_id,type,target_value,unit,baseline_value,starts_on,target_on,status,created_by,created_at) VALUES(?,?,?,?,?,?,?,?,?,?,?)",id,client,type,target,unit,b.get("baselineValue"),start,end,"ACTIVE",actor,s.now());
        return s.one("SELECT * FROM fitness_goals WHERE id=?",id);
    }
    @GetMapping("/me/goals") public List<Map<String,Object>> goals(@AuthenticationPrincipal Jwt jwt) { return goals(s.actor(jwt)); }
    @GetMapping("/clients/{clientId}/goals") public List<Map<String,Object>> clientGoals(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID clientId) {
        Map<String,Object> grant=s.grant(s.actor(jwt),clientId,"goals:read");
        return s.rows("SELECT * FROM fitness_goals WHERE client_account_id=? AND created_at>=? ORDER BY created_at DESC",clientId,s.historySince(grant));
    }
    private List<Map<String,Object>> goals(UUID client) { return s.rows("SELECT * FROM fitness_goals WHERE client_account_id=? ORDER BY created_at DESC",client); }
    @PatchMapping("/me/goals/{id}") public Map<String,Object> editGoal(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id,@RequestBody Map<String,Object> b) {
        UUID actor=s.actor(jwt); Map<String,Object> g=goalRow(id); s.owner(actor,s.uid(g,"client_account_id")); return updateGoal(id,g,b);
    }
    @PatchMapping("/clients/{clientId}/goals/{id}") public Map<String,Object> editClientGoal(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID clientId,@PathVariable UUID id,@RequestBody Map<String,Object> b) {
        Map<String,Object> g=goalRow(id); if(!clientId.equals(s.uid(g,"client_account_id"))) throw new com.aurafitness.exception.CoachingException(HttpStatus.NOT_FOUND,"NOT_FOUND","Resource not found");
        s.grant(s.actor(jwt),clientId,"goals:write"); return updateGoal(id,g,b);
    }
    private Map<String,Object> updateGoal(UUID id,Map<String,Object> g,Map<String,Object> b) {
        Number target=b.containsKey("targetValue")?s.number(b,"targetValue",true):(Number)g.get("target_value");
        LocalDate end=b.containsKey("targetOn")?date(b.get("targetOn")):(LocalDate)g.get("target_on");
        if(end!=null&&end.isBefore((LocalDate)g.get("starts_on"))) throw s.bad("targetOn precedes startsOn");
        String status=String.valueOf(b.getOrDefault("status",g.get("status")));
        if(!Set.of("ACTIVE","COMPLETED","CANCELLED").contains(status)) throw s.bad("Invalid goal status");
        s.db.update("UPDATE fitness_goals SET target_value=?,target_on=?,status=?,version=version+1 WHERE id=?",target,end,status,id);
        return goalRow(id);
    }
    @PostMapping("/me/goals/{id}/progress") @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> progress(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id,@RequestBody Map<String,Object> b) {
        UUID actor=s.actor(jwt); Map<String,Object> g=goalRow(id); s.owner(actor,s.uid(g,"client_account_id"));
        UUID progress=s.id(); s.db.update("INSERT INTO goal_progress(id,goal_id,progress_value,recorded_on,source_type,created_at) VALUES(?,?,?,?,?,?)",progress,id,s.number(b,"value",true),date(b.get("recordedOn")),"MANUAL",s.now());
        return s.one("SELECT * FROM goal_progress WHERE id=?",progress);
    }
    @GetMapping("/me/goals/{id}/progress") public List<Map<String,Object>> goalProgress(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id) {
        s.owner(s.actor(jwt),s.uid(goalRow(id),"client_account_id")); return s.rows("SELECT * FROM goal_progress WHERE goal_id=? ORDER BY recorded_on DESC",id);
    }
    private Map<String,Object> goalRow(UUID id) { return s.one("SELECT * FROM fitness_goals WHERE id=?",id); }

    @PostMapping("/me/exercises") @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> personalExercise(@AuthenticationPrincipal Jwt jwt,@RequestBody Map<String,Object> b) { UUID actor=s.actor(jwt); s.trainer(actor); return exercise(actor,null,"PERSONAL",b); }
    @PostMapping("/organizations/{orgId}/exercises") @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> orgExercise(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID orgId,@RequestBody Map<String,Object> b) {
        UUID actor=s.actor(jwt); try { s.membership(actor,orgId,"TRAINER"); } catch(AccessDeniedException e) { s.membership(actor,orgId,"OWNER"); }
        return exercise(actor,orgId,"ORGANIZATION",b);
    }
    private Map<String,Object> exercise(UUID actor,UUID org,String scope,Map<String,Object> b) {
        UUID id=s.id(); s.db.update("INSERT INTO exercises(id,scope,organization_id,creator_account_id,name,movement_type,equipment,instructions,status,created_at) VALUES(?,?,?,?,?,?,?,?,?,?)",id,scope,org,actor,s.required(b,"name"),s.required(b,"movementType"),b.get("equipment"),b.get("instructions"),"ACTIVE",s.now());
        return s.one("SELECT * FROM exercises WHERE id=?",id);
    }
    @GetMapping("/exercises") public List<Map<String,Object>> exercises(@AuthenticationPrincipal Jwt jwt) {
        UUID actor=s.actor(jwt);
        return s.rows("SELECT e.* FROM exercises e WHERE e.status='ACTIVE' AND (e.scope='GLOBAL' OR e.creator_account_id=? OR e.organization_id IN (SELECT organization_id FROM organization_memberships WHERE account_id=? AND status='ACTIVE')) ORDER BY e.name",actor,actor);
    }
    @PostMapping("/workout-templates") @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> template(@AuthenticationPrincipal Jwt jwt,@RequestBody Map<String,Object> b) {
        UUID actor=s.actor(jwt); s.trainer(actor); UUID id=s.id();
        s.db.update("INSERT INTO workout_templates(id,owner_account_id,name,description,content_json,created_at) VALUES(?,?,?,?,?,?)",id,actor,s.required(b,"name"),b.get("description"),s.json(b.getOrDefault("days",List.of())),s.now());
        return templateRow(id);
    }
    @GetMapping("/workout-templates/{id}") public Map<String,Object> template(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id) {
        Map<String,Object> row=templateRow(id); s.owner(s.actor(jwt),s.uid(row,"owner_account_id")); return row;
    }
    @PatchMapping("/workout-templates/{id}") public Map<String,Object> editTemplate(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id,@RequestBody Map<String,Object> b) {
        Map<String,Object> row=templateRow(id); s.owner(s.actor(jwt),s.uid(row,"owner_account_id"));
        s.db.update("UPDATE workout_templates SET name=?,description=?,content_json=?,version=version+1 WHERE id=?",b.getOrDefault("name",row.get("name")),b.getOrDefault("description",row.get("description")),b.containsKey("days")?s.json(b.get("days")):row.get("content_json"),id);
        return templateRow(id);
    }
    private Map<String,Object> templateRow(UUID id) { return s.one("SELECT * FROM workout_templates WHERE id=?",id); }

    @PostMapping("/clients/{clientId}/workout-plans") @ResponseStatus(HttpStatus.CREATED) @Transactional
    public Map<String,Object> plan(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID clientId,@RequestBody Map<String,Object> b) {
        UUID actor=s.actor(jwt),relation=s.uid(b.get("relationshipId")); s.grant(actor,clientId,"workouts:write",relation);
        UUID id=s.id(), rev=s.id(); Object days=validatedDays(b.get("days"),actor);
        s.db.update("INSERT INTO workout_plans(id,client_account_id,author_account_id,relationship_id,name,current_revision_id,created_at) VALUES(?,?,?,?,?,?,?)",id,clientId,actor,relation,s.required(b,"name"),rev,s.now());
        s.db.update("INSERT INTO workout_plan_revisions(id,plan_id,revision_no,content_json,published_at) VALUES(?,?,?,?,?)",rev,id,1,s.json(days),s.now());
        s.audit(actor,"PUBLISH","WORKOUT_PLAN",id); return planRow(id);
    }
    @PostMapping("/workout-plans/{id}/revisions") @ResponseStatus(HttpStatus.CREATED) @Transactional
    public Map<String,Object> revision(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id,@RequestBody Map<String,Object> b) {
        UUID actor=s.actor(jwt); Map<String,Object> plan=planRow(id); s.grant(actor,s.uid(plan,"client_account_id"),"workouts:write",s.uid(plan,"relationship_id"));
        s.one("SELECT id FROM workout_plans WHERE id=? FOR UPDATE",id);
        int no=((Number)s.one("SELECT COUNT(*) AS n FROM workout_plan_revisions WHERE plan_id=?",id).get("n")).intValue()+1;
        UUID rev=s.id(); s.db.update("INSERT INTO workout_plan_revisions(id,plan_id,revision_no,content_json,published_at) VALUES(?,?,?,?,?)",rev,id,no,s.json(validatedDays(b.get("days"),actor)),s.now());
        s.db.update("UPDATE workout_plans SET current_revision_id=? WHERE id=?",rev,id);
        return revisionRow(rev);
    }
    @GetMapping("/workout-plans/{id}") public Map<String,Object> getPlan(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id) {
        Map<String,Object> p=planRow(id); UUID actor=s.actor(jwt),client=s.uid(p,"client_account_id");
        if(!actor.equals(client)) { Map<String,Object> grant=s.grant(actor,client,"workouts:read"); if(s.instant(p.get("created_at")).isBefore(s.historySince(grant))) throw new com.aurafitness.exception.CoachingException(HttpStatus.NOT_FOUND,"NOT_FOUND","Resource not found"); }
        return p;
    }
    @GetMapping("/workout-plans/{id}/revisions") public List<Map<String,Object>> revisions(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id) {
        getPlan(jwt,id); return s.rows("SELECT * FROM workout_plan_revisions WHERE plan_id=? ORDER BY revision_no",id);
    }
    @PostMapping("/workout-plans/{id}/assignments") @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> assign(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id,@RequestBody Map<String,Object> b) {
        UUID actor=s.actor(jwt); Map<String,Object> plan=planRow(id); UUID client=s.uid(plan,"client_account_id"); s.grant(actor,client,"workouts:write",s.uid(plan,"relationship_id"));
        UUID rev=s.uid(b.get("revisionId")); Map<String,Object> revision=revisionRow(rev);
        if(!id.equals(s.uid(revision,"plan_id"))) throw s.bad("Revision does not belong to plan");
        String day=s.required(b,"workoutDayId"); if(!dayIds(revision).contains(day)) throw s.bad("Workout day is not in revision");
        LocalDate scheduled=date(b.get("scheduledOn")); String tz=String.valueOf(b.getOrDefault("timezoneId","UTC")); try { ZoneId.of(tz); } catch(Exception e) { throw s.bad("Invalid timezoneId"); }
        UUID assignment=s.id(); return s.unique(() -> {
            s.db.update("INSERT INTO workout_assignments(id,client_account_id,plan_revision_id,workout_day_id,scheduled_on,timezone_id,status,created_at) VALUES(?,?,?,?,?,?,?,?)",assignment,client,rev,day,scheduled,tz,"SCHEDULED",s.now());
            return s.one("SELECT * FROM workout_assignments WHERE id=?",assignment);
        });
    }
    @GetMapping("/me/workout-assignments") public List<Map<String,Object>> assignments(@AuthenticationPrincipal Jwt jwt,@RequestParam LocalDate from,@RequestParam LocalDate to) {
        UUID actor=s.actor(jwt); if(to.isBefore(from)||from.plusDays(366).isBefore(to)) throw s.bad("Date range must be at most one year");
        return s.rows("SELECT * FROM workout_assignments WHERE client_account_id=? AND scheduled_on BETWEEN ? AND ? ORDER BY scheduled_on",actor,from,to);
    }
    @GetMapping("/clients/{clientId}/workout-assignments") public List<Map<String,Object>> clientAssignments(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID clientId,@RequestParam LocalDate from,@RequestParam LocalDate to) {
        Map<String,Object> grant=s.grant(s.actor(jwt),clientId,"workouts:read"); if(to.isBefore(from)||from.plusDays(366).isBefore(to)) throw s.bad("Date range must be at most one year");
        return s.rows("SELECT * FROM workout_assignments WHERE client_account_id=? AND scheduled_on BETWEEN ? AND ? AND created_at>=? ORDER BY scheduled_on",clientId,from,to,s.historySince(grant));
    }
    @GetMapping("/me/workout-assignments/{id}") public Map<String,Object> assignment(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id) {
        Map<String,Object> row=s.one("SELECT * FROM workout_assignments WHERE id=?",id); s.owner(s.actor(jwt),s.uid(row,"client_account_id"));
        row.put("revision",revisionRow(s.uid(row,"plan_revision_id"))); return row;
    }
    private Map<String,Object> planRow(UUID id) { return s.one("SELECT * FROM workout_plans WHERE id=?",id); }
    private Map<String,Object> revisionRow(UUID id) { Map<String,Object> r=s.one("SELECT * FROM workout_plan_revisions WHERE id=?",id); r.put("days",s.parsed(String.valueOf(r.get("content_json")))); return r; }
    @SuppressWarnings("unchecked") private List<String> dayIds(Map<String,Object> rev) {
        return ((List<Map<String,Object>>)rev.get("days")).stream().map(d->String.valueOf(d.get("id"))).toList();
    }
    @SuppressWarnings("unchecked") private Object validatedDays(Object value,UUID actor) {
        if(!(value instanceof List<?> list)||list.isEmpty()) throw s.bad("days must be a nonempty array");
        List<Map<String,Object>> result=new ArrayList<>();
        for(Object item:list) {
            if(!(item instanceof Map<?,?> raw)) throw s.bad("Invalid workout day");
            Map<String,Object> day=new LinkedHashMap<>((Map<String,Object>)raw);
            day.put("id",UUID.randomUUID().toString());
            if(!(day.get("exercises") instanceof List<?> exercises)) throw s.bad("Each day needs exercises");
            for(Object ex:exercises) {
                if(!(ex instanceof Map<?,?> exercise)) throw s.bad("Invalid exercise");
                UUID exerciseId=s.uid(exercise.get("exerciseId")); s.one("SELECT id FROM exercises WHERE id=? AND status='ACTIVE' AND (scope='GLOBAL' OR creator_account_id=? OR organization_id IN (SELECT organization_id FROM organization_memberships WHERE account_id=? AND status='ACTIVE'))",exerciseId,actor,actor);
                if(!(exercise.get("sets") instanceof List<?> sets)||sets.isEmpty()) throw s.bad("Each exercise needs sets");
                for(Object set:sets) {
                    if(!(set instanceof Map<?,?> target)) throw s.bad("Invalid set");
                    Object reps=target.get("reps"),duration=target.get("durationSeconds"),distance=target.get("distanceM");
                    if(reps==null&&duration==null&&distance==null) throw s.bad("Set needs reps, durationSeconds, or distanceM");
                    if(reps instanceof Number r&&r.doubleValue()<=0 || duration instanceof Number d&&d.doubleValue()<=0 || distance instanceof Number m&&m.doubleValue()<=0) throw s.bad("Set targets must be positive");
                    ((Map<String,Object>)target).put("id",UUID.randomUUID().toString());
                }
            }
            result.add(day);
        }
        return result;
    }
}
