package com.aurafitness.model;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "trainer_client_assignments")
public class TrainerClientAssignment {
    @Id private UUID id;
    @Column(name = "organization_id", nullable = false) private UUID organizationId;
    @Column(name = "trainer_id", nullable = false) private UUID trainerId;
    @Column(name = "client_id", nullable = false) private UUID clientId;
    @Column(name = "starts_at", nullable = false) private Instant startsAt;
    @Column(name = "ends_at") private Instant endsAt;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private AssignmentStatus status;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;

    protected TrainerClientAssignment() {}
    public TrainerClientAssignment(UUID organizationId, UUID trainerId, UUID clientId, Instant now) {
        this.id = UUID.randomUUID(); this.organizationId = organizationId; this.trainerId = trainerId;
        this.clientId = clientId; this.startsAt = now; this.createdAt = now; this.status = AssignmentStatus.ACTIVE;
    }
    public void end(Instant now) { this.endsAt = now; this.status = AssignmentStatus.ENDED; }
    public UUID getId() { return id; }
    public UUID getOrganizationId() { return organizationId; }
    public UUID getTrainerId() { return trainerId; }
    public UUID getClientId() { return clientId; }
    public Instant getStartsAt() { return startsAt; }
    public Instant getEndsAt() { return endsAt; }
    public AssignmentStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
}
