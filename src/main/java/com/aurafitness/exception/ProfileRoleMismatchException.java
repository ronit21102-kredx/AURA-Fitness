package com.aurafitness.exception;

public class ProfileRoleMismatchException extends RuntimeException {
    public ProfileRoleMismatchException(String type) {
        super("User must have the " + type + " role to create this profile");
    }
}
