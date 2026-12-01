package com.aurafitness.dto;

import com.aurafitness.model.TrainerProfile;

import java.util.UUID;

public record TrainerProfileResponse(UUID userId, String certification, String bio, int capacity) {
    public static TrainerProfileResponse from(TrainerProfile profile) {
        return new TrainerProfileResponse(profile.getUserId(), profile.getCertification(), profile.getBio(), profile.getCapacity());
    }
}
