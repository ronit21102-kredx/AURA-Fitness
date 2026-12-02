package com.aurafitness.service;

import com.aurafitness.exception.DuplicateUserEmailException;
import com.aurafitness.exception.UserNotFoundException;
import com.aurafitness.model.AppUser;
import com.aurafitness.model.Organization;
import com.aurafitness.model.Role;
import com.aurafitness.model.RoleName;
import com.aurafitness.model.UserStatus;
import com.aurafitness.repository.AppUserRepository;
import com.aurafitness.repository.RoleRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Locale;
import java.util.UUID;
import java.util.List;

@Service
public class UserService {

    private final OrganizationService organizationService;
    private final AppUserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public UserService(
            OrganizationService organizationService,
            AppUserRepository userRepository,
            RoleRepository roleRepository,
            PasswordEncoder passwordEncoder,
            Clock clock
    ) {
        this.organizationService = organizationService;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    @Transactional
    public AppUser create(
            UUID organizationId,
            String email,
            String password,
            String displayName,
            RoleName roleName
    ) {
        Organization organization = organizationService.get(organizationId);
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);

        if (userRepository.existsByOrganizationIdAndEmail(organizationId, normalizedEmail)) {
            throw new DuplicateUserEmailException(normalizedEmail);
        }

        Role role = roleRepository.findByName(roleName)
                .orElseThrow(() -> new IllegalStateException("Required role is missing: " + roleName));
        AppUser user = AppUser.create(
                organization,
                normalizedEmail,
                passwordEncoder.encode(password),
                displayName.trim(),
                role,
                clock.instant()
        );

        try {
            return userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException exception) {
            // The database constraint closes the race between the exists check and insert.
            throw new DuplicateUserEmailException(normalizedEmail);
        }
    }

    @Transactional(readOnly = true)
    public AppUser get(UUID organizationId, UUID userId) {
        return userRepository.findByIdAndOrganizationId(userId, organizationId)
                .orElseThrow(() -> new UserNotFoundException(userId));
    }

    @Transactional(readOnly = true)
    public List<AppUser> list(UUID organizationId) {
        return userRepository.findByOrganizationIdOrderByDisplayNameAsc(organizationId);
    }

    @Transactional
    public AppUser changeStatus(UUID organizationId, UUID userId, UserStatus status) {
        AppUser user = get(organizationId, userId);
        user.changeStatus(status, clock.instant());
        return user;
    }
}
