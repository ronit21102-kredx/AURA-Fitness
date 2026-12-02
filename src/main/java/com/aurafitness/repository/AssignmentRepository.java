package com.aurafitness.repository;

import com.aurafitness.model.AssignmentStatus;
import com.aurafitness.model.TrainerClientAssignment;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AssignmentRepository extends JpaRepository<TrainerClientAssignment, UUID> {
    Optional<TrainerClientAssignment> findByIdAndOrganizationId(UUID id, UUID organizationId);
    List<TrainerClientAssignment> findByOrganizationIdOrderByCreatedAtDesc(UUID organizationId);
    List<TrainerClientAssignment> findByOrganizationIdAndTrainerIdOrderByCreatedAtDesc(UUID organizationId, UUID trainerId);
    List<TrainerClientAssignment> findByOrganizationIdAndClientIdOrderByCreatedAtDesc(UUID organizationId, UUID clientId);
    boolean existsByOrganizationIdAndClientIdAndStatus(UUID organizationId, UUID clientId, AssignmentStatus status);
    long countByOrganizationIdAndTrainerIdAndStatus(UUID organizationId, UUID trainerId, AssignmentStatus status);
}
