package com.aurafitness.service;

import com.aurafitness.exception.CoachingException;
import com.aurafitness.model.*;
import com.aurafitness.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Clock;
import java.util.List;
import java.util.UUID;

@Service
public class AssignmentService {
    private final AssignmentRepository assignments;
    private final AppUserRepository users;
    private final TrainerProfileRepository trainers;
    private final ClientProfileRepository clients;
    private final Clock clock;

    public AssignmentService(AssignmentRepository assignments, AppUserRepository users,
                             TrainerProfileRepository trainers, ClientProfileRepository clients, Clock clock) {
        this.assignments = assignments; this.users = users; this.trainers = trainers; this.clients = clients; this.clock = clock;
    }

    @Transactional
    public TrainerClientAssignment create(UUID organizationId, UUID trainerId, UUID clientId) {
        // Lock the client first to serialize concurrent attempts to assign the same client.
        AppUser client = lockRole(organizationId, clientId, RoleName.CLIENT);
        if (!clients.existsById(client.getId())) throw bad("CLIENT_PROFILE_REQUIRED", "Client profile is required");
        if (assignments.existsByOrganizationIdAndClientIdAndStatus(organizationId, clientId, AssignmentStatus.ACTIVE)) {
            throw conflict("CLIENT_ALREADY_ASSIGNED", "Client already has an active trainer");
        }
        AppUser trainer = lockRole(organizationId, trainerId, RoleName.TRAINER);
        TrainerProfile profile = trainers.findById(trainer.getId())
                .orElseThrow(() -> bad("TRAINER_PROFILE_REQUIRED", "Trainer profile is required"));
        if (assignments.countByOrganizationIdAndTrainerIdAndStatus(organizationId, trainerId, AssignmentStatus.ACTIVE)
                >= profile.getCapacity()) {
            throw conflict("TRAINER_AT_CAPACITY", "Trainer has reached capacity");
        }
        return assignments.save(new TrainerClientAssignment(organizationId, trainerId, clientId, clock.instant()));
    }

    @Transactional(readOnly = true)
    public TrainerClientAssignment get(UUID organizationId, UUID id) {
        return assignments.findByIdAndOrganizationId(id, organizationId)
                .orElseThrow(() -> new CoachingException(HttpStatus.NOT_FOUND, "ASSIGNMENT_NOT_FOUND", "Assignment not found"));
    }

    @Transactional(readOnly = true)
    public List<TrainerClientAssignment> list(UUID organizationId, AppUser actor) {
        if (hasRole(actor, RoleName.OWNER)) return assignments.findByOrganizationIdOrderByCreatedAtDesc(organizationId);
        if (hasRole(actor, RoleName.TRAINER)) return assignments.findByOrganizationIdAndTrainerIdOrderByCreatedAtDesc(organizationId, actor.getId());
        return assignments.findByOrganizationIdAndClientIdOrderByCreatedAtDesc(organizationId, actor.getId());
    }

    @Transactional
    public TrainerClientAssignment end(UUID organizationId, UUID id) {
        TrainerClientAssignment assignment = get(organizationId, id);
        if (assignment.getStatus() != AssignmentStatus.ACTIVE) throw conflict("ASSIGNMENT_NOT_ACTIVE", "Assignment is not active");
        assignment.end(clock.instant());
        return assignment;
    }

    public boolean canView(AppUser actor, TrainerClientAssignment assignment) {
        return hasRole(actor, RoleName.OWNER) || actor.getId().equals(assignment.getTrainerId())
                || actor.getId().equals(assignment.getClientId());
    }

    private AppUser lockRole(UUID organizationId, UUID userId, RoleName role) {
        AppUser user = users.lockByIdAndOrganizationId(userId, organizationId)
                .orElseThrow(() -> bad("INVALID_ASSIGNMENT_PARTICIPANT", "Participant must belong to this organization"));
        if (user.getStatus() != UserStatus.ACTIVE || user.getRoles().stream().map(Role::getName).noneMatch(role::equals)) {
            throw bad("INVALID_ASSIGNMENT_PARTICIPANT", "Participant must be active and have the required role");
        }
        return user;
    }

    private static boolean hasRole(AppUser user, RoleName role) {
        return user.getRoles().stream().map(Role::getName).anyMatch(role::equals);
    }
    private static CoachingException bad(String code, String message) { return new CoachingException(HttpStatus.BAD_REQUEST, code, message); }
    private static CoachingException conflict(String code, String message) { return new CoachingException(HttpStatus.CONFLICT, code, message); }
}
