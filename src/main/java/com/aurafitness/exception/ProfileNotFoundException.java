package com.aurafitness.exception;

public class ProfileNotFoundException extends RuntimeException {
    public ProfileNotFoundException(String type) {
        super(type + " profile was not found for this user");
    }
}
