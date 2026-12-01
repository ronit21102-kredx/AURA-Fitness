package com.aurafitness.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateTrainerProfileRequest(
        @Size(max = 160) String certification,
        @Size(max = 1000) String bio,
        @NotNull @Min(0) Integer capacity
) {
}
