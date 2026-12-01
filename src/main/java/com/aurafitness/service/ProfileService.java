package com.aurafitness.service;

import com.aurafitness.dto.CreateClientProfileRequest;
import com.aurafitness.dto.CreateTrainerProfileRequest;
import com.aurafitness.exception.ProfileAlreadyExistsException;
import com.aurafitness.exception.ProfileNotFoundException;
import com.aurafitness.exception.ProfileRoleMismatchException;
import com.aurafitness.model.AppUser;
import com.aurafitness.model.ClientProfile;
import com.aurafitness.model.Role;
import com.aurafitness.model.RoleName;
import com.aurafitness.model.TrainerProfile;
import com.aurafitness.repository.ClientProfileRepository;
import com.aurafitness.repository.TrainerProfileRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class ProfileService {
    private final UserService userService;
    private final TrainerProfileRepository trainers;
    private final ClientProfileRepository clients;

    public ProfileService(UserService userService, TrainerProfileRepository trainers, ClientProfileRepository clients) {
        this.userService = userService;
        this.trainers = trainers;
        this.clients = clients;
    }

    @Transactional
    public TrainerProfile createTrainer(UUID organizationId, UUID userId, CreateTrainerProfileRequest request) {
        requireRole(organizationId, userId, RoleName.TRAINER);
        if (trainers.existsById(userId)) throw new ProfileAlreadyExistsException("Trainer");
        try {
            return trainers.saveAndFlush(new TrainerProfile(userId, request.certification(), request.bio(), request.capacity()));
        } catch (DataIntegrityViolationException exception) {
            throw new ProfileAlreadyExistsException("Trainer");
        }
    }

    @Transactional(readOnly = true)
    public TrainerProfile getTrainer(UUID organizationId, UUID userId) {
        userService.get(organizationId, userId);
        return trainers.findById(userId).orElseThrow(() -> new ProfileNotFoundException("Trainer"));
    }

    @Transactional
    public ClientProfile createClient(UUID organizationId, UUID userId, CreateClientProfileRequest request) {
        requireRole(organizationId, userId, RoleName.CLIENT);
        if (clients.existsById(userId)) throw new ProfileAlreadyExistsException("Client");
        try {
            return clients.saveAndFlush(new ClientProfile(userId, request.dateOfBirth(), request.goals(), request.emergencyContact()));
        } catch (DataIntegrityViolationException exception) {
            throw new ProfileAlreadyExistsException("Client");
        }
    }

    @Transactional(readOnly = true)
    public ClientProfile getClient(UUID organizationId, UUID userId) {
        userService.get(organizationId, userId);
        return clients.findById(userId).orElseThrow(() -> new ProfileNotFoundException("Client"));
    }

    private AppUser requireRole(UUID organizationId, UUID userId, RoleName roleName) {
        AppUser user = userService.get(organizationId, userId);
        if (user.getRoles().stream().map(Role::getName).noneMatch(roleName::equals)) {
            throw new ProfileRoleMismatchException(roleName.name());
        }
        return user;
    }
}
