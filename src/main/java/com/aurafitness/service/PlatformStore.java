package com.aurafitness.service;

import com.aurafitness.exception.CoachingException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;

@Service
public class PlatformStore {
    public final JdbcTemplate db;
    private final ObjectMapper json;

    public PlatformStore(JdbcTemplate db, ObjectMapper json) { this.db = db; this.json = json; }

    public UUID id() { return UUID.randomUUID(); }
    public Instant now() { return Instant.now(); }
    public String json(Object value) {
        try { return json.writeValueAsString(value); }
        catch (JsonProcessingException ex) { throw new IllegalArgumentException("Invalid JSON", ex); }
    }
    @SuppressWarnings("unchecked")
    public Object parsed(String value) {
        try { return json.readValue(value, Object.class); }
        catch (JsonProcessingException ex) { throw new IllegalStateException("Stored JSON is invalid", ex); }
    }
    public List<Map<String,Object>> rows(String sql, Object... args) { return db.queryForList(sql, args); }
    public Map<String,Object> one(String sql, Object... args) {
        List<Map<String,Object>> found = rows(sql, args);
        if (found.isEmpty()) throw new CoachingException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Resource not found");
        return found.get(0);
    }
    public UUID uid(Map<String,Object> row, String key) { return (UUID) row.get(key); }
    public UUID uid(Object value) {
        try { return UUID.fromString(String.valueOf(value)); }
        catch (RuntimeException ex) { throw bad("Invalid UUID"); }
    }
    public UUID actor(Jwt jwt) {
        if (jwt == null || !"account".equals(jwt.getClaimAsString("principalType")))
            throw new AccessDeniedException("Account token required");
        UUID id = uid(jwt.getSubject());
        Map<String,Object> account = one("SELECT status FROM accounts WHERE id=?", id);
        if (!"ACTIVE".equals(account.get("status"))) throw new AccessDeniedException("Account inactive");
        return id;
    }
    public void owner(UUID actor, UUID client) {
        if (!actor.equals(client)) throw new AccessDeniedException("Client owns this record");
    }
    public Map<String,Object> grant(UUID trainer, UUID client, String scope) {
        return grant(trainer, client, scope, null);
    }
    public Map<String,Object> grant(UUID trainer, UUID client, String scope, UUID relationshipId) {
        String sql = "SELECT r.* FROM coaching_relationships r WHERE r.trainer_account_id=? AND r.client_account_id=? AND r.status='ACTIVE'";
        Object[] args = relationshipId == null ? new Object[]{trainer,client} : new Object[]{trainer,client,relationshipId};
        if (relationshipId != null) sql += " AND r.id=?";
        for (Map<String,Object> row : rows(sql,args)) {
            Set<String> scopes = new HashSet<>(Arrays.asList(String.valueOf(row.get("grant_scopes")).split(",")));
            if (scopes.contains(scope) && !rows("SELECT id FROM accounts WHERE id=? AND status='ACTIVE'",client).isEmpty()) {
                if (row.get("organization_id") != null) {
                    UUID org=uid(row,"organization_id");
                    if (rows("SELECT id FROM organizations WHERE id=? AND status='ACTIVE'",org).isEmpty()) continue;
                    if (rows("SELECT id FROM organization_memberships WHERE account_id=? AND organization_id=? AND role='TRAINER' AND status='ACTIVE'",trainer,org).isEmpty()) continue;
                    if (rows("SELECT id FROM organization_memberships WHERE account_id=? AND organization_id=? AND role='CLIENT' AND status='ACTIVE'",client,org).isEmpty()) continue;
                }
                return row;
            }
        }
        throw new AccessDeniedException("Active coaching grant required");
    }
    public Instant historySince(Map<String,Object> grant) {
        Set<String> scopes=new HashSet<>(Arrays.asList(String.valueOf(grant.get("grant_scopes")).split(",")));
        return scopes.contains("history:read") ? Instant.EPOCH : instant(grant.get("accepted_at"));
    }
    public Instant instant(Object value) {
        if(value instanceof Instant i) return i;
        if(value instanceof java.time.OffsetDateTime d) return d.toInstant();
        if(value instanceof java.sql.Timestamp t) return t.toInstant();
        throw new IllegalStateException("Unexpected timestamp type");
    }
    public void trainer(UUID actor) {
        one("SELECT account_id FROM platform_trainer_profiles WHERE account_id=?", actor);
    }
    public void membership(UUID actor, UUID organization, String role) {
        List<Map<String,Object>> found = rows("SELECT m.id FROM organization_memberships m JOIN organizations o ON o.id=m.organization_id WHERE m.account_id=? AND m.organization_id=? AND m.role=? AND m.status='ACTIVE' AND o.status='ACTIVE'", actor, organization, role);
        if (found.isEmpty()) throw new AccessDeniedException("Active organization membership required");
    }
    public void audit(UUID actor, String action, String type, UUID subject) {
        db.update("INSERT INTO audit_events(id,actor_account_id,action,subject_type,subject_id,occurred_at) VALUES(?,?,?,?,?,?)", id(),actor,action,type,subject,now());
    }
    public CoachingException bad(String message) { return new CoachingException(HttpStatus.BAD_REQUEST,"INVALID_REQUEST",message); }
    public CoachingException conflict(String message) { return new CoachingException(HttpStatus.CONFLICT,"CONFLICT",message); }
    public String required(Map<String,Object> body, String key) {
        Object value = body.get(key);
        if (!(value instanceof String s) || s.isBlank()) throw bad(key + " is required");
        return s.trim();
    }
    public Number number(Map<String,Object> body, String key, boolean positive) {
        Object value = body.get(key);
        if (!(value instanceof Number n) || (positive ? n.doubleValue() <= 0 : n.doubleValue() < 0))
            throw bad(key + " must be " + (positive ? "positive" : "nonnegative"));
        return n;
    }
    public <T> T unique(java.util.function.Supplier<T> operation) {
        try { return operation.get(); }
        catch (DataIntegrityViolationException ex) { throw conflict("Duplicate or invalid resource"); }
    }
}
