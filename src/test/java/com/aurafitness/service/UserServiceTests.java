package com.aurafitness.service;

import com.aurafitness.exception.DuplicateUserEmailException;
import com.aurafitness.exception.UserNotFoundException;
import com.aurafitness.model.AppUser;
import com.aurafitness.model.Organization;
import com.aurafitness.model.Role;
import com.aurafitness.model.RoleName;
import com.aurafitness.repository.AppUserRepository;
import com.aurafitness.repository.RoleRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTests {

    @Mock
    private OrganizationService organizationService;

    @Mock
    private AppUserRepository userRepository;

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private Role role;

    private final Clock clock = Clock.fixed(Instant.parse("2026-11-05T08:00:00Z"), ZoneOffset.UTC);

    @Test
    void normalizesEmailHashesPasswordAndCreatesUser() {
        UUID organizationId = UUID.randomUUID();
        Organization organization = Organization.create("AURA", "aura", "UTC", clock.instant());
        when(organizationService.get(organizationId)).thenReturn(organization);
        when(userRepository.existsByOrganizationIdAndEmail(organizationId, "owner@aura.fit"))
                .thenReturn(false);
        when(roleRepository.findByName(RoleName.OWNER)).thenReturn(Optional.of(role));
        when(passwordEncoder.encode("secure-password")).thenReturn("hashed-password");
        when(userRepository.saveAndFlush(any(AppUser.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        UserService service = createService();
        AppUser created = service.create(
                organizationId,
                " Owner@AURA.fit ",
                "secure-password",
                " AURA Owner ",
                RoleName.OWNER
        );

        assertThat(created.getEmail()).isEqualTo("owner@aura.fit");
        assertThat(created.getPasswordHash()).isEqualTo("hashed-password");
        assertThat(created.getDisplayName()).isEqualTo("AURA Owner");
        assertThat(created.getCreatedAt()).isEqualTo(clock.instant());
        verify(passwordEncoder).encode("secure-password");
    }

    @Test
    void rejectsDuplicateEmailBeforeHashingPassword() {
        UUID organizationId = UUID.randomUUID();
        Organization organization = Organization.create("AURA", "aura", "UTC", clock.instant());
        when(organizationService.get(organizationId)).thenReturn(organization);
        when(userRepository.existsByOrganizationIdAndEmail(organizationId, "owner@aura.fit"))
                .thenReturn(true);

        UserService service = createService();

        assertThatThrownBy(() -> service.create(
                organizationId,
                "OWNER@AURA.FIT",
                "secure-password",
                "Owner",
                RoleName.OWNER
        ))
                .isInstanceOf(DuplicateUserEmailException.class)
                .hasMessageContaining("owner@aura.fit");
        verify(passwordEncoder, never()).encode(any());
    }

    @Test
    void scopesUserLookupToOrganization() {
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        when(userRepository.findByIdAndOrganizationId(userId, organizationId))
                .thenReturn(Optional.empty());

        UserService service = createService();

        assertThatThrownBy(() -> service.get(organizationId, userId))
                .isInstanceOf(UserNotFoundException.class);
        verify(userRepository).findByIdAndOrganizationId(userId, organizationId);
    }

    private UserService createService() {
        return new UserService(
                organizationService,
                userRepository,
                roleRepository,
                passwordEncoder,
                clock
        );
    }
}
