package com.aurafitness.repository;

import com.aurafitness.model.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface AppUserRepository extends JpaRepository<AppUser, UUID> {

    boolean existsByOrganizationIdAndEmail(UUID organizationId, String email);

    Optional<AppUser> findByIdAndOrganizationId(UUID id, UUID organizationId);

    Optional<AppUser> findByOrganizationIdAndEmail(UUID organizationId, String email);
}
