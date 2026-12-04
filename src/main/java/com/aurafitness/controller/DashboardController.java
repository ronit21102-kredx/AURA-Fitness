package com.aurafitness.controller;

import com.aurafitness.service.PlatformStore;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.*;

@RestController
@RequestMapping("/api/v1")
public class DashboardController {
    private final PlatformStore s;
    public DashboardController(PlatformStore s) { this.s=s; }
    private void range(LocalDate from,LocalDate to) { if(to.isBefore(from)||from.plusDays(366).isBefore(to)) throw s.bad("Date range must be at most one year"); }
    private long count(String sql,Object... args) { return ((Number)s.one(sql,args).get("n")).longValue(); }
    @GetMapping("/me/dashboard")
    public Map<String,Object> client(@AuthenticationPrincipal Jwt jwt,@RequestParam LocalDate from,@RequestParam LocalDate to) {
        range(from,to); UUID client=s.actor(jwt);
        Map<String,Object> response=new LinkedHashMap<>(); response.put("from",from); response.put("to",to); response.put("asOf",s.now());
        response.put("scheduledWorkouts",count("SELECT COUNT(*) AS n FROM workout_assignments WHERE client_account_id=? AND scheduled_on BETWEEN ? AND ?",client,from,to));
        response.put("completedWorkouts",count("SELECT COUNT(*) AS n FROM workout_logs WHERE client_account_id=? AND performed_on BETWEEN ? AND ? AND status='COMPLETED'",client,from,to));
        response.put("mealLogs",count("SELECT COUNT(*) AS n FROM meal_logs WHERE client_account_id=? AND local_date BETWEEN ? AND ?",client,from,to));
        response.put("waterMl",count("SELECT COALESCE(SUM(volume_ml),0) AS n FROM water_intakes WHERE client_account_id=? AND local_date BETWEEN ? AND ?",client,from,to));
        response.put("measurements",count("SELECT COUNT(*) AS n FROM body_measurements WHERE client_account_id=? AND measured_on BETWEEN ? AND ?",client,from,to));
        return response;
    }
    @GetMapping("/trainers/me/dashboard")
    public Map<String,Object> trainer(@AuthenticationPrincipal Jwt jwt,@RequestParam LocalDate from,@RequestParam LocalDate to) {
        range(from,to); UUID actor=s.actor(jwt); s.trainer(actor);
        List<Map<String,Object>> clients=s.rows("SELECT client_account_id,grant_scopes,accepted_at FROM coaching_relationships WHERE trainer_account_id=? AND status='ACTIVE' ORDER BY accepted_at DESC LIMIT 100",actor);
        long scheduled=0,completed=0,pending=0;
        for(Map<String,Object> client:clients) {
            UUID id=s.uid(client,"client_account_id"); String scopes=String.valueOf(client.get("grant_scopes"));
            if(!Arrays.asList(scopes.split(",")).contains("workouts:read")) continue;
            var since=s.historySince(client);
            scheduled+=count("SELECT COUNT(*) AS n FROM workout_assignments WHERE client_account_id=? AND scheduled_on BETWEEN ? AND ? AND created_at>=?",id,from,to,since);
            completed+=count("SELECT COUNT(*) AS n FROM workout_logs WHERE client_account_id=? AND performed_on BETWEEN ? AND ? AND status='COMPLETED' AND created_at>=?",id,from,to,since);
            pending+=count("SELECT COUNT(*) AS n FROM workout_logs l WHERE l.client_account_id=? AND l.performed_on BETWEEN ? AND ? AND l.created_at>=? AND NOT EXISTS (SELECT 1 FROM workout_reviews v WHERE v.log_id=l.id)",id,from,to,since);
        }
        return Map.of("from",from,"to",to,"asOf",s.now(),"activeClients",clients.size(),"scheduledWorkouts",scheduled,"completedWorkouts",completed,"pendingReviews",pending);
    }
}
