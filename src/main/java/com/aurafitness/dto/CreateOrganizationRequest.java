package com.aurafitness.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

public record CreateOrganizationRequest(
        @NotBlank(message = "name is required")
        @Size(max = 120, message = "name must be at most 120 characters")
        String name,

        @NotBlank(message = "slug is required")
        @Size(max = 80, message = "slug must be at most 80 characters")
        @Pattern(
                regexp = "^[A-Za-z0-9]+(?:-[A-Za-z0-9]+)*$",
                message = "slug must contain letters, numbers, and single hyphens only"
        )
        String slug,

        @NotBlank(message = "timezone is required")
        @Size(max = 50, message = "timezone must be at most 50 characters")
        String timezone,

        @Valid @NotNull(message = "owner is required") CreateOwnerRequest owner
) {
}
