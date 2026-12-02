package com.aurafitness.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record CreateAssignmentRequest(@NotNull UUID trainerId, @NotNull UUID clientId) {}
