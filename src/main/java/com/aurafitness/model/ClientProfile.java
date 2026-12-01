package com.aurafitness.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "client_profiles")
public class ClientProfile {
    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    @Column(length = 1000)
    private String goals;

    @Column(name = "emergency_contact", length = 255)
    private String emergencyContact;

    protected ClientProfile() {
    }

    public ClientProfile(UUID userId, LocalDate dateOfBirth, String goals, String emergencyContact) {
        this.userId = userId;
        this.dateOfBirth = dateOfBirth;
        this.goals = goals;
        this.emergencyContact = emergencyContact;
    }

    public UUID getUserId() { return userId; }
    public LocalDate getDateOfBirth() { return dateOfBirth; }
    public String getGoals() { return goals; }
    public String getEmergencyContact() { return emergencyContact; }
}
