package com.aurafitness.repository;

import com.aurafitness.model.Membership;
import com.aurafitness.model.MembershipStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MembershipRepository extends JpaRepository<Membership, UUID> {
    Optional<Membership> findByIdAndOrganizationId(UUID id, UUID organizationId);
    List<Membership> findByOrganizationIdOrderByCreatedAtDesc(UUID organizationId);
    List<Membership> findByOrganizationIdAndClientIdOrderByCreatedAtDesc(UUID organizationId, UUID clientId);
    @Query("select count(m) > 0 from Membership m where m.organizationId = :organizationId and m.clientId = :clientId " +
            "and m.status in :statuses and m.startsOn <= :endsOn and m.endsOn >= :startsOn")
    boolean overlaps(UUID organizationId, UUID clientId, List<MembershipStatus> statuses,
                     LocalDate startsOn, LocalDate endsOn);
}
