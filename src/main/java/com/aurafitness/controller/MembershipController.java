package com.aurafitness.controller;

import com.aurafitness.dto.*;
import com.aurafitness.model.*;
import com.aurafitness.service.AccessControl;
import com.aurafitness.service.MembershipService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/organizations/{organizationId}/memberships")
public class MembershipController {
    private final MembershipService memberships;
    private final AccessControl access;

    public MembershipController(MembershipService memberships, AccessControl access) {
        this.memberships = memberships; this.access = access;
    }

    @PostMapping
    public ResponseEntity<MembershipResponse> create(@PathVariable UUID organizationId, @AuthenticationPrincipal Jwt jwt,
                                                      @Valid @RequestBody CreateMembershipRequest request) {
        access.requireOwner(jwt, organizationId);
        Membership membership = memberships.enroll(organizationId, request.clientId(), request.planId(), request.startsOn());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(membership.getId()).toUri();
        return ResponseEntity.created(location).body(MembershipResponse.from(membership));
    }

    @GetMapping
    public List<MembershipResponse> list(@PathVariable UUID organizationId, @AuthenticationPrincipal Jwt jwt) {
        AppUser actor = access.requireMember(jwt, organizationId);
        return memberships.list(organizationId, actor).stream().map(MembershipResponse::from).toList();
    }

    @GetMapping("/{id}")
    public MembershipResponse get(@PathVariable UUID organizationId, @PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        AppUser actor = access.requireMember(jwt, organizationId);
        Membership membership = memberships.get(organizationId, id);
        if (!isOwner(actor) && !actor.getId().equals(membership.getClientId())) throw new AccessDeniedException("Membership access denied");
        return MembershipResponse.from(membership);
    }

    @PatchMapping("/{id}/payment-status")
    public MembershipResponse payment(@PathVariable UUID organizationId, @PathVariable UUID id, @AuthenticationPrincipal Jwt jwt,
                                      @Valid @RequestBody UpdatePaymentStatusRequest request) {
        access.requireOwner(jwt, organizationId);
        return MembershipResponse.from(memberships.changePayment(organizationId, id, request.paymentStatus()));
    }

    @PatchMapping("/{id}/activate")
    public MembershipResponse activate(@PathVariable UUID organizationId, @PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        access.requireOwner(jwt, organizationId);
        return MembershipResponse.from(memberships.activate(organizationId, id));
    }

    @PatchMapping("/{id}/cancel")
    public MembershipResponse cancel(@PathVariable UUID organizationId, @PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        access.requireOwner(jwt, organizationId);
        return MembershipResponse.from(memberships.cancel(organizationId, id));
    }

    @PatchMapping("/{id}/expire")
    public MembershipResponse expire(@PathVariable UUID organizationId, @PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        access.requireOwner(jwt, organizationId);
        return MembershipResponse.from(memberships.expire(organizationId, id));
    }

    private boolean isOwner(AppUser actor) {
        return actor.getRoles().stream().map(Role::getName).anyMatch(RoleName.OWNER::equals);
    }
}
