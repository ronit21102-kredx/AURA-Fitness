package com.aurafitness.controller;

import com.aurafitness.service.PlatformStore;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/v1")
public class AuditController {
    private final PlatformStore s;
    public AuditController(PlatformStore s) { this.s=s; }
    @GetMapping("/me/audit-events") public List<Map<String,Object>> mine(@AuthenticationPrincipal Jwt jwt,@RequestParam(defaultValue="50") int limit) {
        if(limit<1||limit>100) throw s.bad("limit must be 1-100");
        return s.rows("SELECT * FROM audit_events WHERE actor_account_id=? ORDER BY occurred_at DESC LIMIT ?",s.actor(jwt),limit);
    }
    @GetMapping("/organizations/{orgId}/audit-events") public List<Map<String,Object>> organization(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID orgId,@RequestParam(defaultValue="50") int limit) {
        s.membership(s.actor(jwt),orgId,"OWNER"); if(limit<1||limit>100) throw s.bad("limit must be 1-100");
        return s.rows("SELECT a.* FROM audit_events a WHERE (a.subject_type='COACHING_RELATIONSHIP' AND a.subject_id IN (SELECT id FROM coaching_relationships WHERE organization_id=?)) OR (a.subject_type='MEMBER_INVITATION' AND a.subject_id IN (SELECT id FROM member_invitations WHERE organization_id=?)) ORDER BY a.occurred_at DESC LIMIT ?",orgId,orgId,limit);
    }
}
