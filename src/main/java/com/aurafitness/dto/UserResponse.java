package com.aurafitness.dto;

import com.aurafitness.model.AppUser;
import com.aurafitness.model.Role;
import com.aurafitness.model.RoleName;
import com.aurafitness.model.UserStatus;

import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

public record UserResponse(
        UUID id,
        UUID organizationId,
        String email,
        String displayName,
        UserStatus status,
        Set<RoleName> roles
) {
    public static UserResponse from(AppUser user) {
        Set<RoleName> roleNames = user.getRoles().stream()
                .map(Role::getName)
                .collect(Collectors.toUnmodifiableSet());

        return new UserResponse(
                user.getId(),
                user.getOrganization().getId(),
                user.getEmail(),
                user.getDisplayName(),
                user.getStatus(),
                roleNames
        );
    }
}
