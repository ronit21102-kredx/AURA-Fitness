package com.aurafitness.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(name = "trainer_profiles")
public class TrainerProfile {
    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Column(length = 160)
    private String certification;

    @Column(length = 1000)
    private String bio;

    @Column(nullable = false)
    private int capacity;

    protected TrainerProfile() {
    }

    public TrainerProfile(UUID userId, String certification, String bio, int capacity) {
        this.userId = userId;
        this.certification = certification;
        this.bio = bio;
        this.capacity = capacity;
    }

    public UUID getUserId() { return userId; }
    public String getCertification() { return certification; }
    public String getBio() { return bio; }
    public int getCapacity() { return capacity; }
}
