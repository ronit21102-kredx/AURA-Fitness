package com.aurafitness.repository;

import com.aurafitness.model.Organization;
import com.aurafitness.model.OrganizationStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
class OrganizationRepositoryTests {

    @Autowired
    private OrganizationRepository organizationRepository;

    @Test
    void savesAndFindsOrganizationBySlug() {
        Organization organization = Organization.create(
                "AURA Fitness",
                "aura-fitness",
                "Asia/Kolkata",
                Instant.parse("2026-11-05T00:00:00Z")
        );

        organizationRepository.saveAndFlush(organization);

        assertThat(organizationRepository.existsBySlug("aura-fitness")).isTrue();
        assertThat(organizationRepository.findById(organization.getId()))
                .get()
                .extracting(Organization::getName, Organization::getStatus)
                .containsExactly("AURA Fitness", OrganizationStatus.ACTIVE);
    }
}
