package com.aurafitness.exception;

public class InvalidOrganizationTimezoneException extends RuntimeException {

    public InvalidOrganizationTimezoneException(String timezone) {
        super("Timezone '%s' is not a valid IANA timezone".formatted(timezone));
    }
}
