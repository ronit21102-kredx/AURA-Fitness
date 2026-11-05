package com.aurafitness.exception;

import java.util.UUID;

public class OrganizationNotFoundException extends RuntimeException {

    public OrganizationNotFoundException(UUID id) {
        super("Organization '%s' was not found".formatted(id));
    }
}
