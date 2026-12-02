package com.aurafitness.dto;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.UUID;

public record CreateMembershipRequest(@NotNull UUID clientId, @NotNull UUID planId,
                                      @NotNull LocalDate startsOn) {}
