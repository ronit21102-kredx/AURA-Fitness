package com.aurafitness.controller;

import com.aurafitness.dto.CreateUserRequest;
import com.aurafitness.dto.UserResponse;
import com.aurafitness.model.AppUser;
import com.aurafitness.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/organizations/{organizationId}/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping
    public ResponseEntity<UserResponse> create(
            @PathVariable UUID organizationId,
            @Valid @RequestBody CreateUserRequest request
    ) {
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
    public UserResponse get(@PathVariable UUID organizationId, @PathVariable UUID userId) {
        return UserResponse.from(userService.get(organizationId, userId));
    }
}
