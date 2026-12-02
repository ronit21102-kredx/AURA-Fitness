package com.aurafitness.dto;

import com.aurafitness.model.Membership;
import com.aurafitness.model.MembershipStatus;
import com.aurafitness.model.PaymentStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record MembershipResponse(UUID id, UUID organizationId, UUID clientId, UUID planId,
                                 LocalDate startsOn, LocalDate endsOn, MembershipStatus status,
                                 PaymentStatus paymentStatus, Instant createdAt, Instant updatedAt) {
    public static MembershipResponse from(Membership value) {
        return new MembershipResponse(value.getId(), value.getOrganizationId(), value.getClientId(), value.getPlanId(),
                value.getStartsOn(), value.getEndsOn(), value.getStatus(), value.getPaymentStatus(),
                value.getCreatedAt(), value.getUpdatedAt());
    }
}
