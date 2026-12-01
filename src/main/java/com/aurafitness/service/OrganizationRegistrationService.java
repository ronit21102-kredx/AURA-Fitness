package com.aurafitness.service;

import com.aurafitness.dto.CreateOrganizationRequest;
import com.aurafitness.model.Organization;
import com.aurafitness.model.RoleName;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrganizationRegistrationService {
    private final OrganizationService organizations;
    private final UserService users;

    public OrganizationRegistrationService(OrganizationService organizations, UserService users) {
        this.organizations = organizations;
        this.users = users;
    }

    @Transactional
    public Organization register(CreateOrganizationRequest request) {
        Organization organization = organizations.create(request.name(), request.slug(), request.timezone());
        users.create(organization.getId(), request.owner().email(), request.owner().password(),
                request.owner().displayName(), RoleName.OWNER);
        return organization;
    }
}
