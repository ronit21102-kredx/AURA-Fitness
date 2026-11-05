package com.aurafitness.service;

import com.aurafitness.exception.DuplicateOrganizationSlugException;
import com.aurafitness.exception.InvalidOrganizationTimezoneException;
import com.aurafitness.exception.OrganizationNotFoundException;
import com.aurafitness.model.Organization;
import com.aurafitness.repository.OrganizationRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.Locale;
import java.util.UUID;

@Service
public class OrganizationService {

    private final OrganizationRepository organizationRepository;
    private final Clock clock;

    public OrganizationService(OrganizationRepository organizationRepository, Clock clock) {
        this.organizationRepository = organizationRepository;
        this.clock = clock;
    }

    @Transactional
    public Organization create(String name, String slug, String timezone) {
        String normalizedSlug = slug.trim().toLowerCase(Locale.ROOT);
        String normalizedTimezone = validateTimezone(timezone.trim());

        if (organizationRepository.existsBySlug(normalizedSlug)) {
            throw new DuplicateOrganizationSlugException(normalizedSlug);
        }

        Organization organization = Organization.create(
                name.trim(),
                normalizedSlug,
                normalizedTimezone,
                clock.instant()
        );

        try {
            return organizationRepository.saveAndFlush(organization);
        } catch (DataIntegrityViolationException exception) {
            // The database constraint closes the race between the exists check and insert.
            throw new DuplicateOrganizationSlugException(normalizedSlug);
        }
    }

    @Transactional(readOnly = true)
    public Organization get(UUID id) {
        return organizationRepository.findById(id)
                .orElseThrow(() -> new OrganizationNotFoundException(id));
    }

    private String validateTimezone(String timezone) {
        try {
            return ZoneId.of(timezone).getId();
        } catch (DateTimeException exception) {
            throw new InvalidOrganizationTimezoneException(timezone);
        }
    }
}
