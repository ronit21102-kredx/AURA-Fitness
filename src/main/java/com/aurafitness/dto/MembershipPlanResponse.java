package com.aurafitness.dto;

import com.aurafitness.model.MembershipPlan;
import com.aurafitness.model.MembershipPlanStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record MembershipPlanResponse(UUID id, UUID organizationId, String name, int durationDays,
                                     BigDecimal price, String features, MembershipPlanStatus status,
                                     Instant createdAt, Instant updatedAt) {
    public static MembershipPlanResponse from(MembershipPlan value) {
        return new MembershipPlanResponse(value.getId(), value.getOrganizationId(), value.getName(),
                value.getDurationDays(), value.getPrice(), value.getFeatures(), value.getStatus(),
                value.getCreatedAt(), value.getUpdatedAt());
    }
}
