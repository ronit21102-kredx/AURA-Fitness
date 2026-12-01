package com.aurafitness.service;

import com.aurafitness.model.AppUser;
import com.aurafitness.model.OrganizationStatus;
import com.aurafitness.model.Role;
import com.aurafitness.model.RoleName;
import com.aurafitness.model.UserStatus;
import com.aurafitness.repository.AppUserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class AccessControl {
    private final AppUserRepository users;

    public AccessControl(AppUserRepository users) {
        this.users = users;
    }

    @Transactional(readOnly = true)
    public AppUser requireMember(Jwt jwt, UUID organizationId) {
        if (jwt == null || !organizationId.toString().equals(jwt.getClaimAsString("organizationId"))) {
            throw new AccessDeniedException("Organization access denied");
        }
        UUID userId;
        try {
            userId = UUID.fromString(jwt.getSubject());
        } catch (RuntimeException exception) {
            throw new AccessDeniedException("Invalid user identity");
        }
        AppUser user = users.findByIdAndOrganizationId(userId, organizationId)
                .orElseThrow(() -> new AccessDeniedException("User access denied"));
        if (user.getStatus() != UserStatus.ACTIVE || user.getOrganization().getStatus() != OrganizationStatus.ACTIVE) {
            throw new AccessDeniedException("Account is inactive");
        }
        return user;
    }

    @Transactional(readOnly = true)
    public void requireOwner(Jwt jwt, UUID organizationId) {
        AppUser user = requireMember(jwt, organizationId);
        if (!isOwner(user)) {
            throw new AccessDeniedException("Owner role required");
        }
    }

    @Transactional(readOnly = true)
    public void requireOwnerOrSelf(Jwt jwt, UUID organizationId, UUID targetUserId) {
        AppUser user = requireMember(jwt, organizationId);
        if (!user.getId().equals(targetUserId) && !isOwner(user)) {
            throw new AccessDeniedException("User access denied");
        }
    }

    private boolean isOwner(AppUser user) {
        return user.getRoles().stream().map(Role::getName).anyMatch(RoleName.OWNER::equals);
    }
}
