package com.aurafitness.exception;

public class DuplicateUserEmailException extends RuntimeException {

    public DuplicateUserEmailException(String email) {
        super("A user with email already exists in this organization: " + email);
    }
}
