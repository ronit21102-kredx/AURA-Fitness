package com.aurafitness.repository;

import com.aurafitness.model.MembershipPlan;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MembershipPlanRepository extends JpaRepository<MembershipPlan, UUID> {
    Optional<MembershipPlan> findByIdAndOrganizationId(UUID id, UUID organizationId);
    List<MembershipPlan> findByOrganizationIdOrderByNameAsc(UUID organizationId);
    boolean existsByOrganizationIdAndName(UUID organizationId, String name);
}
