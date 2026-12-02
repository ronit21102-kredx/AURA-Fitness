package com.aurafitness.model;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "memberships")
public class Membership {
    @Id private UUID id;
    @Column(name = "organization_id", nullable = false) private UUID organizationId;
    @Column(name = "client_id", nullable = false) private UUID clientId;
    @Column(name = "plan_id", nullable = false) private UUID planId;
    @Column(name = "starts_on", nullable = false) private LocalDate startsOn;
    @Column(name = "ends_on", nullable = false) private LocalDate endsOn;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private MembershipStatus status;
    @Enumerated(EnumType.STRING) @Column(name = "payment_status", nullable = false, length = 20) private PaymentStatus paymentStatus;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    protected Membership() {}
    public Membership(UUID organizationId, UUID clientId, UUID planId, LocalDate startsOn, LocalDate endsOn, Instant now) {
        this.id = UUID.randomUUID(); this.organizationId = organizationId; this.clientId = clientId; this.planId = planId;
        this.startsOn = startsOn; this.endsOn = endsOn; this.status = MembershipStatus.PENDING;
        this.paymentStatus = PaymentStatus.PENDING; this.createdAt = now; this.updatedAt = now;
    }
    public void setStatus(MembershipStatus status, Instant now) { this.status = status; this.updatedAt = now; }
    public void setPaymentStatus(PaymentStatus paymentStatus, Instant now) { this.paymentStatus = paymentStatus; this.updatedAt = now; }
    public UUID getId() { return id; }
    public UUID getOrganizationId() { return organizationId; }
    public UUID getClientId() { return clientId; }
    public UUID getPlanId() { return planId; }
    public LocalDate getStartsOn() { return startsOn; }
    public LocalDate getEndsOn() { return endsOn; }
    public MembershipStatus getStatus() { return status; }
    public PaymentStatus getPaymentStatus() { return paymentStatus; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
