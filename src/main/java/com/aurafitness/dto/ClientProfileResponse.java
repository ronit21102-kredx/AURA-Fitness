package com.aurafitness.dto;

import com.aurafitness.model.ClientProfile;

import java.time.LocalDate;
import java.util.UUID;

public record ClientProfileResponse(UUID userId, LocalDate dateOfBirth, String goals, String emergencyContact) {
    public static ClientProfileResponse from(ClientProfile profile) {
        return new ClientProfileResponse(profile.getUserId(), profile.getDateOfBirth(), profile.getGoals(), profile.getEmergencyContact());
    }
}
