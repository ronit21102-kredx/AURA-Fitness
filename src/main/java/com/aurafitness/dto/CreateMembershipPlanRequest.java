package com.aurafitness.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record CreateMembershipPlanRequest(
        @NotBlank @Size(max = 120) String name,
        @NotNull @Min(1) Integer durationDays,
        @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal price,
        @Size(max = 2000) String features) {}
