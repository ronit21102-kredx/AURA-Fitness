package com.aurafitness.repository;

import com.aurafitness.model.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AppUserRepository extends JpaRepository<AppUser, UUID> {

    boolean existsByOrganizationIdAndEmail(UUID organizationId, String email);

    Optional<AppUser> findByIdAndOrganizationId(UUID id, UUID organizationId);

    Optional<AppUser> findByOrganizationIdAndEmail(UUID organizationId, String email);

    List<AppUser> findByOrganizationIdOrderByDisplayNameAsc(UUID organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from AppUser u where u.id = :id and u.organization.id = :organizationId")
    Optional<AppUser> lockByIdAndOrganizationId(UUID id, UUID organizationId);
}
