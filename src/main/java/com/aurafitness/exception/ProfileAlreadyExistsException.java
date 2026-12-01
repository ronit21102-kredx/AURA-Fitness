package com.aurafitness.exception;

public class ProfileAlreadyExistsException extends RuntimeException {
    public ProfileAlreadyExistsException(String type) {
        super(type + " profile already exists for this user");
    }
}
