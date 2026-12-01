package com.aurafitness.service;

import com.aurafitness.dto.LoginResponse;
import com.aurafitness.exception.InvalidCredentialsException;
import com.aurafitness.model.AppUser;
import com.aurafitness.model.Organization;
import com.aurafitness.model.OrganizationStatus;
import com.aurafitness.model.Role;
import com.aurafitness.model.UserStatus;
import com.aurafitness.repository.AppUserRepository;
import com.aurafitness.repository.OrganizationRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

@Service
public class AuthenticationService {
    private final OrganizationRepository organizations;
    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final Clock clock;

    public AuthenticationService(OrganizationRepository organizations, AppUserRepository users,
                                 PasswordEncoder passwordEncoder, JwtEncoder jwtEncoder, Clock clock) {
        this.organizations = organizations;
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public LoginResponse login(String organizationSlug, String email, String password) {
        String slug = organizationSlug.trim().toLowerCase(Locale.ROOT);
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        Organization organization = organizations.findBySlug(slug)
                .orElseThrow(InvalidCredentialsException::new);
        AppUser user = users.findByOrganizationIdAndEmail(organization.getId(), normalizedEmail)
                .orElseThrow(InvalidCredentialsException::new);
        if (!passwordEncoder.matches(password, user.getPasswordHash())
                || organization.getStatus() != OrganizationStatus.ACTIVE
                || user.getStatus() != UserStatus.ACTIVE) {
            throw new InvalidCredentialsException();
        }

        Instant issuedAt = clock.instant();
        Instant expiresAt = issuedAt.plus(1, ChronoUnit.HOURS);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("aura-fitness")
                .subject(user.getId().toString())
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .claim("organizationId", organization.getId().toString())
                .claim("roles", user.getRoles().stream().map(Role::getName).map(Enum::name).sorted().toList())
                .build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        return new LoginResponse(token, "Bearer", expiresAt);
    }
}
