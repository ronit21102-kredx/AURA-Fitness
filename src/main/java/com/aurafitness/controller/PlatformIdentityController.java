package com.aurafitness.controller;

import com.aurafitness.dto.LoginResponse;
import com.aurafitness.exception.InvalidCredentialsException;
import com.aurafitness.service.PlatformStore;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

@RestController
@RequestMapping("/api/v1")
public class PlatformIdentityController {
    private final PlatformStore store;
    private final PasswordEncoder passwords;
    private final JwtEncoder encoder;
    private final com.aurafitness.repository.AppUserRepository legacyUsers;
    private final com.aurafitness.service.VerificationDelivery verification;
    public PlatformIdentityController(PlatformStore store, PasswordEncoder passwords, JwtEncoder encoder,
                                      com.aurafitness.repository.AppUserRepository legacyUsers,
                                      com.aurafitness.service.VerificationDelivery verification) {
        this.store=store; this.passwords=passwords; this.encoder=encoder; this.legacyUsers=legacyUsers; this.verification=verification;
    }

    @PostMapping("/auth/signup") @ResponseStatus(HttpStatus.CREATED) @Transactional
    public Map<String,Object> signup(@RequestBody Map<String,Object> body) {
        String email=store.required(body,"email").toLowerCase(Locale.ROOT);
        String password=store.required(body,"password");
        if (password.length()<12 || !email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) throw store.bad("Valid email and password of at least 12 characters required");
        String name=store.required(body,"displayName");
        UUID id=store.id(); String token=UUID.randomUUID().toString(); Instant now=store.now();
        return store.unique(() -> {
            store.db.update("INSERT INTO accounts(id,email,password_hash,display_name,status,verification_token,verification_expires_at,created_at,updated_at) VALUES(?,?,?,?,?,?,?,?,?)",id,email,passwords.encode(password),name,"PENDING",token,now.plus(24,ChronoUnit.HOURS),now,now);
            verification.send(email,token);
            Map<String,Object> result=new LinkedHashMap<>(); result.put("accountId",id); result.put("status","PENDING");
            if(verification.inline()) result.put("verificationToken",token);
            return result;
        });
    }

    @PostMapping("/auth/verify-email")
    public Map<String,Object> verify(@RequestBody Map<String,Object> body) {
        String token=store.required(body,"token");
        int count=store.db.update("UPDATE accounts SET status='ACTIVE',verification_token=NULL,verification_expires_at=NULL,updated_at=? WHERE verification_token=? AND verification_expires_at>? AND status='PENDING'",store.now(),token,store.now());
        if (count!=1) throw store.bad("Invalid verification token");
        return Map.of("status","ACTIVE");
    }

    @PostMapping("/auth/account-login")
    public LoginResponse login(@RequestBody Map<String,Object> body) {
        String email=store.required(body,"email").toLowerCase(Locale.ROOT);
        String password=store.required(body,"password");
        List<Map<String,Object>> found=store.rows("SELECT id,password_hash,status FROM accounts WHERE email=?",email);
        if (found.isEmpty() || !"ACTIVE".equals(found.get(0).get("status")) || !passwords.matches(password,String.valueOf(found.get(0).get("password_hash")))) throw new InvalidCredentialsException();
        Instant issued=store.now(), expires=issued.plus(1,ChronoUnit.HOURS);
        JwtClaimsSet claims=JwtClaimsSet.builder().issuer("aura-fitness").subject(found.get(0).get("id").toString()).issuedAt(issued).expiresAt(expires).claim("principalType","account").build();
        String token=encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(),claims)).getTokenValue();
        return new LoginResponse(token,"Bearer",expires);
    }

    @GetMapping("/me")
    public Map<String,Object> me(@AuthenticationPrincipal Jwt jwt) {
        return store.one("SELECT id,email,display_name,status,created_at FROM accounts WHERE id=?",store.actor(jwt));
    }

    @PostMapping("/me/organization-memberships/link-legacy") @Transactional
    public Map<String,Object> linkLegacy(@AuthenticationPrincipal Jwt jwt,@RequestBody Map<String,Object> body) {
        UUID actor=store.actor(jwt),orgId=store.uid(body.get("organizationId"));
        String password=store.required(body,"legacyPassword");
        String email=String.valueOf(me(jwt).get("email"));
        var legacy=legacyUsers.findByOrganizationIdAndEmail(orgId,email).orElseThrow(InvalidCredentialsException::new);
        if(!passwords.matches(password,legacy.getPasswordHash()) || legacy.getStatus()!=com.aurafitness.model.UserStatus.ACTIVE || legacy.getOrganization().getStatus()!=com.aurafitness.model.OrganizationStatus.ACTIVE) throw new InvalidCredentialsException();
        var role=legacy.getRoles().iterator().next().getName().name();
        UUID id=store.id();
        return store.unique(() -> {
            store.db.update("INSERT INTO organization_memberships(id,account_id,organization_id,role,status,legacy_user_id,created_at) VALUES(?,?,?,?,?,?,?)",id,actor,orgId,role,"ACTIVE",legacy.getId(),store.now());
            return store.one("SELECT * FROM organization_memberships WHERE id=?",id);
        });
    }

    @GetMapping("/me/organization-memberships")
    public List<Map<String,Object>> memberships(@AuthenticationPrincipal Jwt jwt) {
        return store.rows("SELECT * FROM organization_memberships WHERE account_id=? ORDER BY created_at",store.actor(jwt));
    }

    @PostMapping("/me/trainer-profile") @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> trainerProfile(@AuthenticationPrincipal Jwt jwt,@RequestBody Map<String,Object> body) {
        UUID actor=store.actor(jwt); int capacity=store.number(body,"capacity",false).intValue();
        if (capacity>10000) throw store.bad("capacity too large");
        return store.unique(() -> {
            store.db.update("INSERT INTO platform_trainer_profiles(account_id,bio,certification,capacity,created_at,updated_at) VALUES(?,?,?,?,?,?)",actor,body.get("bio"),body.get("certification"),capacity,store.now(),store.now());
            return trainerProfile(jwt);
        });
    }
    @GetMapping("/me/trainer-profile")
    public Map<String,Object> trainerProfile(@AuthenticationPrincipal Jwt jwt) {
        return store.one("SELECT * FROM platform_trainer_profiles WHERE account_id=?",store.actor(jwt));
    }
    @PatchMapping("/me/trainer-profile")
    public Map<String,Object> editTrainerProfile(@AuthenticationPrincipal Jwt jwt,@RequestBody Map<String,Object> body) {
        UUID actor=store.actor(jwt); Map<String,Object> existing=trainerProfile(jwt);
        int capacity=body.containsKey("capacity")?store.number(body,"capacity",false).intValue():((Number)existing.get("capacity")).intValue();
        int active=store.rows("SELECT id FROM coaching_relationships WHERE trainer_account_id=? AND status='ACTIVE'",actor).size();
        if(capacity<active) throw store.bad("capacity cannot be below active client count");
        store.db.update("UPDATE platform_trainer_profiles SET bio=?,certification=?,capacity=?,updated_at=? WHERE account_id=?",body.getOrDefault("bio",existing.get("bio")),body.getOrDefault("certification",existing.get("certification")),capacity,store.now(),actor);
        return trainerProfile(jwt);
    }

    @GetMapping("/me/fitness-profile")
    public Map<String,Object> fitnessProfile(@AuthenticationPrincipal Jwt jwt) { return fitnessProfile(store.actor(jwt)); }
    @PatchMapping("/me/fitness-profile") @Transactional
    public Map<String,Object> editFitnessProfile(@AuthenticationPrincipal Jwt jwt,@RequestBody Map<String,Object> body) {
        UUID actor=store.actor(jwt);
        if (body.containsKey("heightCm")) { double h=store.number(body,"heightCm",true).doubleValue(); if(h<50||h>300) throw store.bad("heightCm out of range"); }
        Map<String,Object> existing=fitnessProfile(actor);
        store.db.update("DELETE FROM personal_fitness_profiles WHERE account_id=?",actor);
        store.db.update("INSERT INTO personal_fitness_profiles(account_id,height_cm,fitness_level,equipment,preferences,limitations_private,updated_at) VALUES(?,?,?,?,?,?,?)",actor,body.getOrDefault("heightCm",existing.get("height_cm")),body.getOrDefault("fitnessLevel",existing.get("fitness_level")),body.getOrDefault("equipment",existing.get("equipment")),body.getOrDefault("preferences",existing.get("preferences")),body.getOrDefault("limitationsPrivate",existing.get("limitations_private")),store.now());
        return fitnessProfile(actor);
    }
    @GetMapping("/clients/{clientId}/fitness-profile")
    public Map<String,Object> clientFitnessProfile(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID clientId) {
        store.grant(store.actor(jwt),clientId,"profile:read");
        Map<String,Object> profile=new LinkedHashMap<>(fitnessProfile(clientId)); profile.remove("limitations_private"); return profile;
    }
    private Map<String,Object> fitnessProfile(UUID client) {
        List<Map<String,Object>> found=store.rows("SELECT * FROM personal_fitness_profiles WHERE account_id=?",client);
        return found.isEmpty()?Map.of("accountId",client):found.get(0);
    }
}
