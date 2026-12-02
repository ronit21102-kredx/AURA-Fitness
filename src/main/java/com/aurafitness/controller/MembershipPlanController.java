package com.aurafitness.controller;

import com.aurafitness.dto.CreateMembershipPlanRequest;
import com.aurafitness.dto.MembershipPlanResponse;
import com.aurafitness.model.MembershipPlan;
import com.aurafitness.service.AccessControl;
import com.aurafitness.service.MembershipService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/organizations/{organizationId}/membership-plans")
public class MembershipPlanController {
    private final MembershipService memberships;
    private final AccessControl access;

    public MembershipPlanController(MembershipService memberships, AccessControl access) {
        this.memberships = memberships; this.access = access;
    }

    @PostMapping
    public ResponseEntity<MembershipPlanResponse> create(@PathVariable UUID organizationId, @AuthenticationPrincipal Jwt jwt,
                                                          @Valid @RequestBody CreateMembershipPlanRequest request) {
        access.requireOwner(jwt, organizationId);
        MembershipPlan plan = memberships.createPlan(organizationId, request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(plan.getId()).toUri();
        return ResponseEntity.created(location).body(MembershipPlanResponse.from(plan));
    }

    @GetMapping
    public List<MembershipPlanResponse> list(@PathVariable UUID organizationId, @AuthenticationPrincipal Jwt jwt) {
        access.requireMember(jwt, organizationId);
        return memberships.listPlans(organizationId).stream().map(MembershipPlanResponse::from).toList();
    }

    @GetMapping("/{id}")
    public MembershipPlanResponse get(@PathVariable UUID organizationId, @PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        access.requireMember(jwt, organizationId);
        return MembershipPlanResponse.from(memberships.getPlan(organizationId, id));
    }

    @PatchMapping("/{id}/archive")
    public MembershipPlanResponse archive(@PathVariable UUID organizationId, @PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        access.requireOwner(jwt, organizationId);
        return MembershipPlanResponse.from(memberships.archivePlan(organizationId, id));
    }

    @PutMapping("/{id}")
    public MembershipPlanResponse update(@PathVariable UUID organizationId, @PathVariable UUID id, @AuthenticationPrincipal Jwt jwt,
                                         @Valid @RequestBody CreateMembershipPlanRequest request) {
        access.requireOwner(jwt, organizationId);
        return MembershipPlanResponse.from(memberships.updatePlan(organizationId, id, request));
    }
}
