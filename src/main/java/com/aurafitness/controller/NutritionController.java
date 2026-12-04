package com.aurafitness.controller;

import com.aurafitness.service.PlatformStore;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.*;
import java.util.*;

@RestController
@RequestMapping("/api/v1")
public class NutritionController {
    private final PlatformStore s;
    public NutritionController(PlatformStore s) { this.s=s; }
    private LocalDate date(Object value) { try { return LocalDate.parse(String.valueOf(value)); } catch(Exception e) { throw s.bad("Valid ISO date required"); } }
    private Instant instant(Object value) { try { return OffsetDateTime.parse(String.valueOf(value)).toInstant(); } catch(Exception e) { throw s.bad("Valid timestamp with offset required"); } }
    private ZoneId zone(Object value) { try { return ZoneId.of(String.valueOf(value)); } catch(Exception e) { throw s.bad("Invalid timezoneId"); } }
    private String content(Map<String,Object> b) {
        for(String field:List.of("dailyKcal","proteinG","carbsG","fatG","waterMl")) if(b.get(field)!=null) s.number(b,field,false);
        return s.json(b);
    }
    @PostMapping("/clients/{clientId}/nutrition-plans") @ResponseStatus(HttpStatus.CREATED) @Transactional
    public Map<String,Object> plan(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID clientId,@RequestBody Map<String,Object> b) {
        UUID actor=s.actor(jwt),relation=s.uid(b.get("relationshipId")); s.grant(actor,clientId,"nutrition:write",relation);
        UUID id=s.id(),revision=s.id();
        s.db.update("INSERT INTO nutrition_plans(id,client_account_id,author_account_id,relationship_id,name,current_revision_id,created_at) VALUES(?,?,?,?,?,?,?)",id,clientId,actor,relation,s.required(b,"name"),revision,s.now());
        s.db.update("INSERT INTO nutrition_plan_revisions(id,plan_id,revision_no,content_json,published_at) VALUES(?,?,?,?,?)",revision,id,1,content(b),s.now());
        return planRow(id);
    }
    @PostMapping("/nutrition-plans/{id}/revisions") @ResponseStatus(HttpStatus.CREATED) @Transactional
    public Map<String,Object> revision(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id,@RequestBody Map<String,Object> b) {
        Map<String,Object> p=planRow(id); s.grant(s.actor(jwt),s.uid(p,"client_account_id"),"nutrition:write",s.uid(p,"relationship_id"));
        s.one("SELECT id FROM nutrition_plans WHERE id=? FOR UPDATE",id);
        int no=((Number)s.one("SELECT COUNT(*) AS n FROM nutrition_plan_revisions WHERE plan_id=?",id).get("n")).intValue()+1;
        UUID revision=s.id(); s.db.update("INSERT INTO nutrition_plan_revisions(id,plan_id,revision_no,content_json,published_at) VALUES(?,?,?,?,?)",revision,id,no,content(b),s.now());
        s.db.update("UPDATE nutrition_plans SET current_revision_id=? WHERE id=?",revision,id); return revisionRow(revision);
    }
    @GetMapping("/nutrition-plans/{id}") public Map<String,Object> getPlan(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id) {
        Map<String,Object> p=planRow(id); UUID actor=s.actor(jwt),client=s.uid(p,"client_account_id");
        if(!actor.equals(client)) { Map<String,Object> grant=s.grant(actor,client,"nutrition:read"); if(s.instant(p.get("created_at")).isBefore(s.historySince(grant))) throw new com.aurafitness.exception.CoachingException(HttpStatus.NOT_FOUND,"NOT_FOUND","Resource not found"); }
        return p;
    }
    @GetMapping("/nutrition-plans/{id}/revisions") public List<Map<String,Object>> revisions(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id) {
        getPlan(jwt,id); return s.rows("SELECT * FROM nutrition_plan_revisions WHERE plan_id=? ORDER BY revision_no",id);
    }
    @PostMapping("/nutrition-plans/{id}/assignments") @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> assign(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id,@RequestBody Map<String,Object> b) {
        Map<String,Object> p=planRow(id); UUID client=s.uid(p,"client_account_id"); s.grant(s.actor(jwt),client,"nutrition:write",s.uid(p,"relationship_id"));
        UUID revision=s.uid(b.get("revisionId")); Map<String,Object> r=s.one("SELECT * FROM nutrition_plan_revisions WHERE id=?",revision);
        if(!id.equals(s.uid(r,"plan_id"))) throw s.bad("Revision does not belong to plan");
        LocalDate start=date(b.get("startsOn")),end=b.get("endsOn")==null?null:date(b.get("endsOn")); if(end!=null&&end.isBefore(start)) throw s.bad("endsOn precedes startsOn");
        UUID assignment=s.id(); s.db.update("INSERT INTO nutrition_assignments(id,client_account_id,revision_id,starts_on,ends_on,status) VALUES(?,?,?,?,?,?)",assignment,client,revision,start,end,"ACTIVE");
        return s.one("SELECT * FROM nutrition_assignments WHERE id=?",assignment);
    }
    @GetMapping("/me/nutrition-assignments") public List<Map<String,Object>> assignments(@AuthenticationPrincipal Jwt jwt,@RequestParam LocalDate date) {
        List<Map<String,Object>> result=s.rows("SELECT * FROM nutrition_assignments WHERE client_account_id=? AND starts_on<=? AND (ends_on IS NULL OR ends_on>=?) AND status='ACTIVE'",s.actor(jwt),date,date);
        result.forEach(r -> r.put("revision",revisionRow(s.uid(r,"revision_id")))); return result;
    }
    @PostMapping("/me/meal-logs") @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> meal(@AuthenticationPrincipal Jwt jwt,@RequestBody Map<String,Object> b) {
        UUID actor=s.actor(jwt); Instant eaten=instant(b.get("eatenAt")); ZoneId tz=zone(b.getOrDefault("timezoneId","UTC"));
        String mealType=s.required(b,"mealType"); if(!(b.get("items") instanceof List<?> items)||items.isEmpty()) throw s.bad("items must be a nonempty array");
        for(Object item:items) {
            if(!(item instanceof Map<?,?> raw)||!(raw.get("name") instanceof String)) throw s.bad("Each meal item needs a name");
            for(String field:List.of("quantity","kcal","proteinG","carbsG","fatG")) if(raw.get(field)!=null && (!(raw.get(field) instanceof Number n)||n.doubleValue()<0)) throw s.bad(field+" must be nonnegative");
        }
        UUID id=s.id(); s.db.update("INSERT INTO meal_logs(id,client_account_id,eaten_at,local_date,timezone_id,meal_type,note,items_json,source_type,created_at) VALUES(?,?,?,?,?,?,?,?,?,?)",id,actor,eaten,eaten.atZone(tz).toLocalDate(),tz.getId(),mealType,b.get("note"),s.json(items),"MANUAL",s.now());
        s.audit(actor,"CREATE","MEAL_LOG",id);
        return mealRow(id);
    }
    @GetMapping("/me/meal-logs") public List<Map<String,Object>> meals(@AuthenticationPrincipal Jwt jwt,@RequestParam(defaultValue="50") int limit) { return meals(s.actor(jwt),limit); }
    @GetMapping("/clients/{clientId}/meal-logs") public List<Map<String,Object>> clientMeals(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID clientId,@RequestParam(defaultValue="50") int limit) {
        Map<String,Object> grant=s.grant(s.actor(jwt),clientId,"nutrition:read");
        if(limit<1||limit>100) throw s.bad("limit must be 1-100");
        List<Map<String,Object>> rows=s.rows("SELECT * FROM meal_logs WHERE client_account_id=? AND created_at>=? ORDER BY eaten_at DESC LIMIT ?",clientId,s.historySince(grant),limit);
        rows.forEach(r->r.put("items",s.parsed(String.valueOf(r.get("items_json"))))); return rows;
    }
    private List<Map<String,Object>> meals(UUID client,int limit) {
        if(limit<1||limit>100) throw s.bad("limit must be 1-100");
        List<Map<String,Object>> rows=s.rows("SELECT * FROM meal_logs WHERE client_account_id=? ORDER BY eaten_at DESC LIMIT ?",client,limit);
        rows.forEach(r->r.put("items",s.parsed(String.valueOf(r.get("items_json"))))); return rows;
    }
    private Map<String,Object> mealRow(UUID id) { Map<String,Object> r=s.one("SELECT * FROM meal_logs WHERE id=?",id); r.put("items",s.parsed(String.valueOf(r.get("items_json")))); return r; }
    @PostMapping("/me/water-intakes") @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> water(@AuthenticationPrincipal Jwt jwt,@RequestBody Map<String,Object> b) {
        UUID actor=s.actor(jwt); Instant at=instant(b.get("consumedAt")); ZoneId tz=zone(b.getOrDefault("timezoneId","UTC")); int volume=s.number(b,"volumeMl",true).intValue();
        UUID id=s.id(); s.db.update("INSERT INTO water_intakes(id,client_account_id,consumed_at,local_date,timezone_id,volume_ml,source_type) VALUES(?,?,?,?,?,?,?)",id,actor,at,at.atZone(tz).toLocalDate(),tz.getId(),volume,"MANUAL");
        s.audit(actor,"CREATE","WATER_INTAKE",id);
        return s.one("SELECT * FROM water_intakes WHERE id=?",id);
    }
    @GetMapping("/me/water-intakes") public List<Map<String,Object>> waters(@AuthenticationPrincipal Jwt jwt,@RequestParam LocalDate date) { return waters(s.actor(jwt),date); }
    @GetMapping("/clients/{clientId}/water-intakes") public List<Map<String,Object>> clientWaters(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID clientId,@RequestParam LocalDate date) {
        Map<String,Object> grant=s.grant(s.actor(jwt),clientId,"nutrition:read");
        return s.rows("SELECT * FROM water_intakes WHERE client_account_id=? AND local_date=? AND consumed_at>=? ORDER BY consumed_at",clientId,date,s.historySince(grant));
    }
    private List<Map<String,Object>> waters(UUID client,LocalDate date) { return s.rows("SELECT * FROM water_intakes WHERE client_account_id=? AND local_date=? ORDER BY consumed_at",client,date); }
    private Map<String,Object> planRow(UUID id) { return s.one("SELECT * FROM nutrition_plans WHERE id=?",id); }
    private Map<String,Object> revisionRow(UUID id) { Map<String,Object> r=s.one("SELECT * FROM nutrition_plan_revisions WHERE id=?",id); r.put("content",s.parsed(String.valueOf(r.get("content_json")))); return r; }
}
