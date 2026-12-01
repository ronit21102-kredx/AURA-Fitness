package com.aurafitness.repository;

import com.aurafitness.model.TrainerProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface TrainerProfileRepository extends JpaRepository<TrainerProfile, UUID> {
}
