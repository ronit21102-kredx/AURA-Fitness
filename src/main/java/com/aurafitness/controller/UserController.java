package com.aurafitness.controller;

import com.aurafitness.dto.CreateUserRequest;
import com.aurafitness.dto.UserResponse;
import com.aurafitness.dto.UpdateUserStatusRequest;
import com.aurafitness.exception.CoachingException;
import com.aurafitness.model.UserStatus;
import org.springframework.http.HttpStatus;
import com.aurafitness.model.AppUser;
import com.aurafitness.service.UserService;
import com.aurafitness.service.AccessControl;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.UUID;
import java.util.List;

@RestController
@RequestMapping("/api/v1/organizations/{organizationId}/users")
public class UserController {

    private final UserService userService;
    private final AccessControl accessControl;

    public UserController(UserService userService, AccessControl accessControl) {
        this.userService = userService;
        this.accessControl = accessControl;
    }

    @PostMapping
    public ResponseEntity<UserResponse> create(
            @PathVariable UUID organizationId,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateUserRequest request
    ) {
        accessControl.requireOwner(jwt, organizationId);
        AppUser user = userService.create(
                organizationId,
                request.email(),
                request.password(),
                request.displayName(),
                request.role()
        );
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{userId}")
                .buildAndExpand(user.getId())
                .toUri();

        return ResponseEntity.created(location).body(UserResponse.from(user));
    }

    @GetMapping("/{userId}")
    public UserResponse get(@PathVariable UUID organizationId, @PathVariable UUID userId,
                            @AuthenticationPrincipal Jwt jwt) {
        accessControl.requireOwnerOrSelf(jwt, organizationId, userId);
        return UserResponse.from(userService.get(organizationId, userId));
    }

    @GetMapping
    public List<UserResponse> list(@PathVariable UUID organizationId, @AuthenticationPrincipal Jwt jwt) {
        accessControl.requireOwner(jwt, organizationId);
        return userService.list(organizationId).stream().map(UserResponse::from).toList();
    }

    @PatchMapping("/{userId}/status")
    public UserResponse changeStatus(@PathVariable UUID organizationId, @PathVariable UUID userId,
                                     @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody UpdateUserStatusRequest request) {
        accessControl.requireOwner(jwt, organizationId);
        if (userId.toString().equals(jwt.getSubject())) {
            throw new CoachingException(HttpStatus.CONFLICT, "CANNOT_CHANGE_OWN_STATUS", "Owner cannot change their own status");
        }
        if (request.status() != UserStatus.ACTIVE && request.status() != UserStatus.SUSPENDED) {
            throw new CoachingException(HttpStatus.BAD_REQUEST, "INVALID_USER_STATUS", "Status must be ACTIVE or SUSPENDED");
        }
        return UserResponse.from(userService.changeStatus(organizationId, userId, request.status()));
    }
}
