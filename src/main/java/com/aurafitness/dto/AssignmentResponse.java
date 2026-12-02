package com.aurafitness.dto;

import com.aurafitness.model.AssignmentStatus;
import com.aurafitness.model.TrainerClientAssignment;
import java.time.Instant;
import java.util.UUID;

public record AssignmentResponse(UUID id, UUID organizationId, UUID trainerId, UUID clientId,
                                 Instant startsAt, Instant endsAt, AssignmentStatus status, Instant createdAt) {
    public static AssignmentResponse from(TrainerClientAssignment value) {
        return new AssignmentResponse(value.getId(), value.getOrganizationId(), value.getTrainerId(),
                value.getClientId(), value.getStartsAt(), value.getEndsAt(), value.getStatus(), value.getCreatedAt());
    }
}
