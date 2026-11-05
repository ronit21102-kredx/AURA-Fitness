package com.aurafitness.exception;

public class DuplicateOrganizationSlugException extends RuntimeException {

    public DuplicateOrganizationSlugException(String slug) {
        super("An organization with slug '%s' already exists".formatted(slug));
    }
}
