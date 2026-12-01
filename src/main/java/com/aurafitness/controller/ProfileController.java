package com.aurafitness.controller;

import com.aurafitness.dto.ClientProfileResponse;
import com.aurafitness.dto.CreateClientProfileRequest;
import com.aurafitness.dto.CreateTrainerProfileRequest;
import com.aurafitness.dto.TrainerProfileResponse;
import com.aurafitness.service.ProfileService;
import com.aurafitness.service.AccessControl;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/organizations/{organizationId}/users/{userId}")
public class ProfileController {
    private final ProfileService profiles;
    private final AccessControl accessControl;

    public ProfileController(ProfileService profiles, AccessControl accessControl) {
        this.profiles = profiles;
        this.accessControl = accessControl;
    }

    @PostMapping("/trainer-profile")
    public ResponseEntity<TrainerProfileResponse> createTrainer(@PathVariable UUID organizationId, @PathVariable UUID userId,
                                                                  @AuthenticationPrincipal Jwt jwt,
                                                                  @Valid @RequestBody CreateTrainerProfileRequest request) {
        accessControl.requireOwnerOrSelf(jwt, organizationId, userId);
        TrainerProfileResponse response = TrainerProfileResponse.from(profiles.createTrainer(organizationId, userId, request));
        return ResponseEntity.created(URI.create("/api/v1/organizations/" + organizationId + "/users/" + userId + "/trainer-profile"))
                .body(response);
    }

    @GetMapping("/trainer-profile")
    public TrainerProfileResponse getTrainer(@PathVariable UUID organizationId, @PathVariable UUID userId,
                                             @AuthenticationPrincipal Jwt jwt) {
        accessControl.requireOwnerOrSelf(jwt, organizationId, userId);
        return TrainerProfileResponse.from(profiles.getTrainer(organizationId, userId));
    }

    @PostMapping("/client-profile")
    public ResponseEntity<ClientProfileResponse> createClient(@PathVariable UUID organizationId, @PathVariable UUID userId,
                                                                @AuthenticationPrincipal Jwt jwt,
                                                                @Valid @RequestBody CreateClientProfileRequest request) {
        accessControl.requireOwnerOrSelf(jwt, organizationId, userId);
        ClientProfileResponse response = ClientProfileResponse.from(profiles.createClient(organizationId, userId, request));
        return ResponseEntity.created(URI.create("/api/v1/organizations/" + organizationId + "/users/" + userId + "/client-profile"))
                .body(response);
    }

    @GetMapping("/client-profile")
    public ClientProfileResponse getClient(@PathVariable UUID organizationId, @PathVariable UUID userId,
                                           @AuthenticationPrincipal Jwt jwt) {
        accessControl.requireOwnerOrSelf(jwt, organizationId, userId);
        return ClientProfileResponse.from(profiles.getClient(organizationId, userId));
    }
}
