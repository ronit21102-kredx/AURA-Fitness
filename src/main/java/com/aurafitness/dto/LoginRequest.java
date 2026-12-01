package com.aurafitness.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @NotBlank String organizationSlug,
        @NotBlank @Email String email,
        @NotBlank String password
) {
}
