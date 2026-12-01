package com.aurafitness.controller;

import com.aurafitness.dto.CreateOrganizationRequest;
import com.aurafitness.dto.OrganizationResponse;
import com.aurafitness.model.Organization;
import com.aurafitness.service.OrganizationService;
import com.aurafitness.service.OrganizationRegistrationService;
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
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/organizations")
public class OrganizationController {

    private final OrganizationService organizationService;
    private final OrganizationRegistrationService registrationService;
    private final AccessControl accessControl;

    public OrganizationController(OrganizationService organizationService,
                                  OrganizationRegistrationService registrationService, AccessControl accessControl) {
        this.organizationService = organizationService;
        this.registrationService = registrationService;
        this.accessControl = accessControl;
    }

    @PostMapping
    public ResponseEntity<OrganizationResponse> create(@Valid @RequestBody CreateOrganizationRequest request) {
        Organization organization = registrationService.register(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(organization.getId())
                .toUri();

        return ResponseEntity.created(location).body(OrganizationResponse.from(organization));
    }

    @GetMapping("/{id}")
    public OrganizationResponse get(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        accessControl.requireMember(jwt, id);
        return OrganizationResponse.from(organizationService.get(id));
    }
}
