package com.aurafitness.service;

import com.aurafitness.exception.DuplicateOrganizationSlugException;
import com.aurafitness.exception.InvalidOrganizationTimezoneException;
import com.aurafitness.model.Organization;
import com.aurafitness.model.OrganizationStatus;
import com.aurafitness.repository.OrganizationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrganizationServiceTests {

    @Mock
    private OrganizationRepository organizationRepository;

    private final Clock clock = Clock.fixed(Instant.parse("2026-11-05T08:00:00Z"), ZoneOffset.UTC);

    @Test
    void normalizesSlugAndCreatesActiveOrganization() {
        when(organizationRepository.existsBySlug("aura-fitness")).thenReturn(false);
        when(organizationRepository.saveAndFlush(any(Organization.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        OrganizationService service = new OrganizationService(organizationRepository, clock);

        Organization created = service.create(" AURA Fitness ", "AURA-Fitness", "Asia/Kolkata");

        assertThat(created.getName()).isEqualTo("AURA Fitness");
        assertThat(created.getSlug()).isEqualTo("aura-fitness");
        assertThat(created.getTimezone()).isEqualTo("Asia/Kolkata");
        assertThat(created.getStatus()).isEqualTo(OrganizationStatus.ACTIVE);
        assertThat(created.getCreatedAt()).isEqualTo(clock.instant());
        verify(organizationRepository).existsBySlug("aura-fitness");
    }

    @Test
    void rejectsDuplicateSlug() {
        when(organizationRepository.existsBySlug("aura-fitness")).thenReturn(true);
        OrganizationService service = new OrganizationService(organizationRepository, clock);

        assertThatThrownBy(() -> service.create("AURA", "AURA-Fitness", "UTC"))
                .isInstanceOf(DuplicateOrganizationSlugException.class)
                .hasMessageContaining("aura-fitness");
    }

    @Test
    void rejectsInvalidTimezone() {
        OrganizationService service = new OrganizationService(organizationRepository, clock);

        assertThatThrownBy(() -> service.create("AURA", "aura", "Mars/Olympus"))
                .isInstanceOf(InvalidOrganizationTimezoneException.class);
    }
}
