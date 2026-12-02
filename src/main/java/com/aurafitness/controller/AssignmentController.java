package com.aurafitness.controller;

import com.aurafitness.dto.AssignmentResponse;
import com.aurafitness.dto.CreateAssignmentRequest;
import com.aurafitness.model.AppUser;
import com.aurafitness.model.TrainerClientAssignment;
import com.aurafitness.service.AccessControl;
import com.aurafitness.service.AssignmentService;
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
@RequestMapping("/api/v1/organizations/{organizationId}/assignments")
public class AssignmentController {
    private final AssignmentService assignments;
    private final AccessControl access;

    public AssignmentController(AssignmentService assignments, AccessControl access) {
        this.assignments = assignments; this.access = access;
    }

    @PostMapping
    public ResponseEntity<AssignmentResponse> create(@PathVariable UUID organizationId, @AuthenticationPrincipal Jwt jwt,
                                                      @Valid @RequestBody CreateAssignmentRequest request) {
        access.requireOwner(jwt, organizationId);
        TrainerClientAssignment assignment = assignments.create(organizationId, request.trainerId(), request.clientId());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(assignment.getId()).toUri();
        return ResponseEntity.created(location).body(AssignmentResponse.from(assignment));
    }

    @GetMapping
    public List<AssignmentResponse> list(@PathVariable UUID organizationId, @AuthenticationPrincipal Jwt jwt) {
        AppUser actor = access.requireMember(jwt, organizationId);
        return assignments.list(organizationId, actor).stream().map(AssignmentResponse::from).toList();
    }

    @GetMapping("/{id}")
    public AssignmentResponse get(@PathVariable UUID organizationId, @PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        AppUser actor = access.requireMember(jwt, organizationId);
        TrainerClientAssignment assignment = assignments.get(organizationId, id);
        if (!assignments.canView(actor, assignment)) throw new AccessDeniedException("Assignment access denied");
        return AssignmentResponse.from(assignment);
    }

    @PatchMapping("/{id}/end")
    public AssignmentResponse end(@PathVariable UUID organizationId, @PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        access.requireOwner(jwt, organizationId);
        return AssignmentResponse.from(assignments.end(organizationId, id));
    }
}
