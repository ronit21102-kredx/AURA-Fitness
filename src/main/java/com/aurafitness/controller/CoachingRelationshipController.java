package com.aurafitness.controller;

import com.aurafitness.service.PlatformStore;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/v1")
public class CoachingRelationshipController {
    private static final Set<String> SCOPES=Set.of("profile:read","goals:read","goals:write","workouts:read","workouts:write","nutrition:read","nutrition:write","progress:read","photos:read","feedback:write","history:read");
    private final PlatformStore s;
    public CoachingRelationshipController(PlatformStore s) { this.s=s; }

    @PostMapping("/me/coaching-invitations") @ResponseStatus(HttpStatus.CREATED) @Transactional
    public Map<String,Object> direct(@AuthenticationPrincipal Jwt jwt,@RequestBody Map<String,Object> body) {
        UUID trainer=s.actor(jwt); s.trainer(trainer);
        UUID client;
        if (body.get("clientAccountId")!=null) client=s.uid(body.get("clientAccountId"));
        else {
            String email=s.required(body,"clientEmail").toLowerCase(Locale.ROOT);
            client=s.uid(s.one("SELECT id FROM accounts WHERE email=? AND status='ACTIVE'",email),"id");
        }
        return invite(trainer,client,null,trainer,body.get("scopes"));
    }
    @PostMapping("/organizations/{orgId}/coaching-invitations") @ResponseStatus(HttpStatus.CREATED) @Transactional
    public Map<String,Object> gym(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID orgId,@RequestBody Map<String,Object> body) {
        UUID actor=s.actor(jwt),trainer=s.uid(body.get("trainerAccountId")),client=s.uid(body.get("clientAccountId"));
        if (!actor.equals(trainer)) s.membership(actor,orgId,"OWNER");
        else s.membership(actor,orgId,"TRAINER");
        s.membership(trainer,orgId,"TRAINER"); s.membership(client,orgId,"CLIENT");
        return invite(trainer,client,orgId,actor,body.get("scopes"));
    }
    protected Map<String,Object> invite(UUID trainer,UUID client,UUID org,UUID actor,Object scopeValue) {
        s.trainer(trainer); s.one("SELECT id FROM accounts WHERE id=? AND status='ACTIVE'",client);
        s.one("SELECT id FROM accounts WHERE id=? FOR UPDATE",client);
        if (trainer.equals(client)) throw s.bad("Trainer and client must differ");
        if (!(scopeValue instanceof List<?> list) || list.isEmpty() || list.stream().anyMatch(v -> !(v instanceof String) || !SCOPES.contains(v))) throw s.bad("Valid scopes required");
        String scopes=String.join(",",list.stream().map(String::valueOf).distinct().toList()); UUID id=s.id();
        if (!s.rows("SELECT id FROM coaching_relationships WHERE client_account_id=? AND trainer_account_id=? AND status IN ('INVITED','ACTIVE')",client,trainer).isEmpty()) throw s.conflict("Invitation already exists");
        s.db.update("INSERT INTO coaching_relationships(id,client_account_id,trainer_account_id,organization_id,status,grant_scopes,invited_by,invited_at) VALUES(?,?,?,?,?,?,?,?)",id,client,trainer,org,"INVITED",scopes,actor,s.now());
        s.audit(actor,"INVITE","COACHING_RELATIONSHIP",id); return relationship(id);
    }
    @GetMapping("/me/coaching-invitations")
    public List<Map<String,Object>> invitations(@AuthenticationPrincipal Jwt jwt) {
        return s.rows(RELATIONSHIP_SELECT+" WHERE r.client_account_id=? AND r.status='INVITED' ORDER BY r.invited_at DESC",s.actor(jwt));
    }
    @GetMapping("/me/coaching-relationships")
    public List<Map<String,Object>> relationships(@AuthenticationPrincipal Jwt jwt) {
        UUID actor=s.actor(jwt); return s.rows(RELATIONSHIP_SELECT+" WHERE r.client_account_id=? OR r.trainer_account_id=? ORDER BY r.invited_at DESC",actor,actor);
    }
    @PostMapping("/me/coaching-invitations/{id}/accept") @Transactional
    public Map<String,Object> accept(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id) {
        UUID actor=s.actor(jwt); Map<String,Object> r=relationship(id); s.owner(actor,s.uid(r,"client_account_id"));
        if (!"INVITED".equals(r.get("status"))) throw s.conflict("Invitation is no longer pending");
        UUID trainer=s.uid(r,"trainer_account_id");
        if(r.get("organization_id")!=null) {
            UUID org=s.uid(r,"organization_id"); s.membership(trainer,org,"TRAINER"); s.membership(actor,org,"CLIENT");
        }
        s.one("SELECT id FROM accounts WHERE id=? FOR UPDATE",actor);
        s.one("SELECT account_id FROM platform_trainer_profiles WHERE account_id=? FOR UPDATE",trainer);
        if (!s.rows("SELECT id FROM coaching_relationships WHERE client_account_id=? AND status='ACTIVE'",actor).isEmpty()) throw s.conflict("Client already has an active trainer");
        int capacity=((Number)s.one("SELECT capacity FROM platform_trainer_profiles WHERE account_id=?",trainer).get("capacity")).intValue();
        int active=s.rows("SELECT id FROM coaching_relationships WHERE trainer_account_id=? AND status='ACTIVE'",trainer).size();
        if (active>=capacity) throw s.conflict("Trainer capacity reached");
        s.db.update("UPDATE coaching_relationships SET status='ACTIVE',accepted_at=?,version=version+1 WHERE id=?",s.now(),id);
        s.audit(actor,"ACCEPT","COACHING_RELATIONSHIP",id); return relationship(id);
    }
    @PostMapping("/me/coaching-invitations/{id}/reject")
    public Map<String,Object> reject(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id) {
        UUID actor=s.actor(jwt); Map<String,Object> r=relationship(id); s.owner(actor,s.uid(r,"client_account_id"));
        if (!"INVITED".equals(r.get("status"))) throw s.conflict("Invitation is no longer pending");
        s.db.update("UPDATE coaching_relationships SET status='REJECTED',ended_at=?,version=version+1 WHERE id=?",s.now(),id);
        s.audit(actor,"REJECT","COACHING_RELATIONSHIP",id); return relationship(id);
    }
    @PostMapping("/me/coaching-relationships/{id}/revoke")
    public Map<String,Object> revoke(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id) { return end(jwt,id,true); }
    @PostMapping("/me/coaching-relationships/{id}/end")
    public Map<String,Object> end(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id) { return end(jwt,id,false); }
    private Map<String,Object> end(Jwt jwt,UUID id,boolean revoke) {
        UUID actor=s.actor(jwt); Map<String,Object> r=relationship(id);
        UUID client=s.uid(r,"client_account_id"),trainer=s.uid(r,"trainer_account_id");
        if (revoke) s.owner(actor,client);
        else if (!actor.equals(client)&&!actor.equals(trainer)) {
            if (r.get("organization_id")==null) throw new AccessDeniedException("Relationship access denied");
            s.membership(actor,s.uid(r,"organization_id"),"OWNER");
        }
        if (!"ACTIVE".equals(r.get("status"))) throw s.conflict("Relationship is not active");
        s.db.update("UPDATE coaching_relationships SET status=?,ended_at=?,version=version+1 WHERE id=?",revoke?"REVOKED":"ENDED",s.now(),id);
        s.audit(actor,revoke?"REVOKE":"END","COACHING_RELATIONSHIP",id); return relationship(id);
    }
    @PostMapping("/organizations/{orgId}/member-invitations") @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> memberInvite(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID orgId,@RequestBody Map<String,Object> body) {
        UUID actor=s.actor(jwt); s.membership(actor,orgId,"OWNER");
        UUID account=s.uid(body.get("accountId")); s.trainer(account); UUID id=s.id();
        s.db.update("INSERT INTO member_invitations(id,account_id,organization_id,role,status,created_at) VALUES(?,?,?,?,?,?)",id,account,orgId,"TRAINER","INVITED",s.now());
        s.audit(actor,"INVITE","MEMBER_INVITATION",id); return s.one("SELECT * FROM member_invitations WHERE id=?",id);
    }
    @PostMapping("/me/member-invitations/{id}/accept") @Transactional
    public Map<String,Object> acceptMembership(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id) {
        UUID actor=s.actor(jwt); Map<String,Object> inv=s.one("SELECT * FROM member_invitations WHERE id=?",id);
        s.owner(actor,s.uid(inv,"account_id")); if(!"INVITED".equals(inv.get("status"))) throw s.conflict("Invitation is not pending");
        UUID org=s.uid(inv,"organization_id");
        s.unique(() -> { s.db.update("INSERT INTO organization_memberships(id,account_id,organization_id,role,status,created_at) VALUES(?,?,?,?,?,?)",s.id(),actor,org,"TRAINER","ACTIVE",s.now()); return null; });
        s.db.update("UPDATE member_invitations SET status='ACCEPTED' WHERE id=?",id);
        s.audit(actor,"ACCEPT","MEMBER_INVITATION",id); return s.one("SELECT * FROM member_invitations WHERE id=?",id);
    }
    private static final String RELATIONSHIP_SELECT="SELECT r.*, c.display_name AS client_name, c.email AS client_email, t.display_name AS trainer_name, t.email AS trainer_email FROM coaching_relationships r JOIN accounts c ON c.id=r.client_account_id JOIN accounts t ON t.id=r.trainer_account_id";
    private Map<String,Object> relationship(UUID id) { return s.one(RELATIONSHIP_SELECT+" WHERE r.id=?",id); }
}
