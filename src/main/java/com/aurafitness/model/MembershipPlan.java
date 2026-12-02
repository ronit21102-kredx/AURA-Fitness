package com.aurafitness.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "membership_plans")
public class MembershipPlan {
    @Id private UUID id;
    @Column(name = "organization_id", nullable = false) private UUID organizationId;
    @Column(nullable = false, length = 120) private String name;
    @Column(name = "duration_days", nullable = false) private int durationDays;
    @Column(nullable = false, precision = 12, scale = 2) private BigDecimal price;
    @Column(length = 2000) private String features;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private MembershipPlanStatus status;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    protected MembershipPlan() {}
    public MembershipPlan(UUID organizationId, String name, int durationDays, BigDecimal price, String features, Instant now) {
        this.id = UUID.randomUUID(); this.organizationId = organizationId; this.name = name; this.durationDays = durationDays;
        this.price = price; this.features = features; this.status = MembershipPlanStatus.ACTIVE;
        this.createdAt = now; this.updatedAt = now;
    }
    public void archive(Instant now) { this.status = MembershipPlanStatus.ARCHIVED; this.updatedAt = now; }
    public void update(String name, int durationDays, BigDecimal price, String features, Instant now) {
        this.name = name; this.durationDays = durationDays; this.price = price; this.features = features; this.updatedAt = now;
    }
    public UUID getId() { return id; }
    public UUID getOrganizationId() { return organizationId; }
    public String getName() { return name; }
    public int getDurationDays() { return durationDays; }
    public BigDecimal getPrice() { return price; }
    public String getFeatures() { return features; }
    public MembershipPlanStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
