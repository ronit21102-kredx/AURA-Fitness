package com.aurafitness.dto;

import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record CreateClientProfileRequest(
        @Past LocalDate dateOfBirth,
        @Size(max = 1000) String goals,
        @Size(max = 255) String emergencyContact
) {
}
