package com.aurafitness.exception;

public class InvalidCredentialsException extends RuntimeException {
    public InvalidCredentialsException() {
        super("Invalid organization, email, or password");
    }
}
