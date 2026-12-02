package com.aurafitness.service;

import com.aurafitness.dto.CreateMembershipPlanRequest;
import com.aurafitness.exception.CoachingException;
import com.aurafitness.model.*;
import com.aurafitness.repository.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

@Service
public class MembershipService {
    private final MembershipPlanRepository plans;
    private final MembershipRepository memberships;
    private final AppUserRepository users;
    private final ClientProfileRepository clients;
    private final Clock clock;
    private final OrganizationService organizations;

    public MembershipService(MembershipPlanRepository plans, MembershipRepository memberships,
                             AppUserRepository users, ClientProfileRepository clients, Clock clock,
                             OrganizationService organizations) {
        this.plans = plans; this.memberships = memberships; this.users = users; this.clients = clients;
        this.clock = clock; this.organizations = organizations;
    }

    @Transactional
    public MembershipPlan createPlan(UUID organizationId, CreateMembershipPlanRequest request) {
        String name = request.name().trim();
        if (plans.existsByOrganizationIdAndName(organizationId, name)) throw conflict("PLAN_NAME_EXISTS", "Plan name already exists");
        try {
            return plans.saveAndFlush(new MembershipPlan(organizationId, name, request.durationDays(),
                    request.price(), request.features(), clock.instant()));
        } catch (DataIntegrityViolationException exception) {
            throw conflict("PLAN_NAME_EXISTS", "Plan name already exists");
        }
    }

    @Transactional(readOnly = true)
    public MembershipPlan getPlan(UUID organizationId, UUID planId) {
        return plans.findByIdAndOrganizationId(planId, organizationId)
                .orElseThrow(() -> notFound("PLAN_NOT_FOUND", "Membership plan not found"));
    }

    @Transactional(readOnly = true)
    public List<MembershipPlan> listPlans(UUID organizationId) {
        return plans.findByOrganizationIdOrderByNameAsc(organizationId);
    }

    @Transactional
    public MembershipPlan archivePlan(UUID organizationId, UUID planId) {
        MembershipPlan plan = getPlan(organizationId, planId);
        if (plan.getStatus() != MembershipPlanStatus.ACTIVE) throw conflict("PLAN_NOT_ACTIVE", "Plan is not active");
        plan.archive(clock.instant());
        return plan;
    }

    @Transactional
    public MembershipPlan updatePlan(UUID organizationId, UUID planId, CreateMembershipPlanRequest request) {
        MembershipPlan plan = getPlan(organizationId, planId);
        if (plan.getStatus() != MembershipPlanStatus.ACTIVE) throw conflict("PLAN_NOT_ACTIVE", "Plan is not active");
        String name = request.name().trim();
        if (!plan.getName().equals(name) && plans.existsByOrganizationIdAndName(organizationId, name)) {
            throw conflict("PLAN_NAME_EXISTS", "Plan name already exists");
        }
        plan.update(name, request.durationDays(), request.price(), request.features(), clock.instant());
        try {
            return plans.saveAndFlush(plan);
        } catch (DataIntegrityViolationException exception) {
            throw conflict("PLAN_NAME_EXISTS", "Plan name already exists");
        }
    }

    @Transactional
    public Membership enroll(UUID organizationId, UUID clientId, UUID planId, LocalDate startsOn) {
        AppUser client = users.lockByIdAndOrganizationId(clientId, organizationId)
                .orElseThrow(() -> bad("INVALID_MEMBERSHIP_CLIENT", "Client must belong to this organization"));
        if (client.getStatus() != UserStatus.ACTIVE || client.getRoles().stream().map(Role::getName).noneMatch(RoleName.CLIENT::equals)
                || !clients.existsById(clientId)) {
            throw bad("INVALID_MEMBERSHIP_CLIENT", "Active client with a profile is required");
        }
        MembershipPlan plan = getPlan(organizationId, planId);
        if (plan.getStatus() != MembershipPlanStatus.ACTIVE) throw conflict("PLAN_NOT_ACTIVE", "Plan is not active");
        LocalDate endsOn = startsOn.plusDays(plan.getDurationDays() - 1L);
        if (memberships.overlaps(organizationId, clientId, List.of(MembershipStatus.PENDING, MembershipStatus.ACTIVE), startsOn, endsOn)) {
            throw conflict("MEMBERSHIP_OVERLAP", "Client already has a membership for these dates");
        }
        return memberships.save(new Membership(organizationId, clientId, planId, startsOn, endsOn, clock.instant()));
    }

    @Transactional(readOnly = true)
    public Membership get(UUID organizationId, UUID id) {
        return memberships.findByIdAndOrganizationId(id, organizationId)
                .orElseThrow(() -> notFound("MEMBERSHIP_NOT_FOUND", "Membership not found"));
    }

    @Transactional(readOnly = true)
    public List<Membership> list(UUID organizationId, AppUser actor) {
        if (actor.getRoles().stream().map(Role::getName).anyMatch(RoleName.OWNER::equals)) {
            return memberships.findByOrganizationIdOrderByCreatedAtDesc(organizationId);
        }
        return memberships.findByOrganizationIdAndClientIdOrderByCreatedAtDesc(organizationId, actor.getId());
    }

    @Transactional
    public Membership changePayment(UUID organizationId, UUID id, PaymentStatus next) {
        Membership membership = get(organizationId, id);
        PaymentStatus current = membership.getPaymentStatus();
        boolean allowed = current != next && ((current == PaymentStatus.PENDING || current == PaymentStatus.FAILED)
                && (next == PaymentStatus.PAID || next == PaymentStatus.FAILED)
                || current == PaymentStatus.PAID && next == PaymentStatus.REFUNDED);
        if (!allowed || membership.getStatus() == MembershipStatus.CANCELLED || membership.getStatus() == MembershipStatus.EXPIRED) {
            throw conflict("INVALID_PAYMENT_TRANSITION", "Payment status transition is not allowed");
        }
        membership.setPaymentStatus(next, clock.instant());
        if (next == PaymentStatus.REFUNDED) membership.setStatus(MembershipStatus.CANCELLED, clock.instant());
        return membership;
    }

    @Transactional
    public Membership activate(UUID organizationId, UUID id) {
        Membership membership = get(organizationId, id);
        LocalDate today = today(organizationId);
        if (membership.getStatus() != MembershipStatus.PENDING || membership.getPaymentStatus() != PaymentStatus.PAID
                || today.isBefore(membership.getStartsOn()) || today.isAfter(membership.getEndsOn())) {
            throw conflict("MEMBERSHIP_CANNOT_ACTIVATE", "Paid membership must be within its date range to activate");
        }
        membership.setStatus(MembershipStatus.ACTIVE, clock.instant());
        return membership;
    }

    @Transactional
    public Membership cancel(UUID organizationId, UUID id) {
        Membership membership = get(organizationId, id);
        if (membership.getStatus() != MembershipStatus.PENDING && membership.getStatus() != MembershipStatus.ACTIVE) {
            throw conflict("MEMBERSHIP_NOT_CURRENT", "Membership is not pending or active");
        }
        membership.setStatus(MembershipStatus.CANCELLED, clock.instant());
        return membership;
    }

    @Transactional
    public Membership expire(UUID organizationId, UUID id) {
        Membership membership = get(organizationId, id);
        if ((membership.getStatus() != MembershipStatus.PENDING && membership.getStatus() != MembershipStatus.ACTIVE)
                || !today(organizationId).isAfter(membership.getEndsOn())) {
            throw conflict("MEMBERSHIP_CANNOT_EXPIRE", "Membership has not passed its end date");
        }
        membership.setStatus(MembershipStatus.EXPIRED, clock.instant());
        return membership;
    }

    private static CoachingException bad(String code, String message) { return new CoachingException(HttpStatus.BAD_REQUEST, code, message); }
    private LocalDate today(UUID organizationId) {
        return LocalDate.now(clock.withZone(ZoneId.of(organizations.get(organizationId).getTimezone())));
    }
    private static CoachingException conflict(String code, String message) { return new CoachingException(HttpStatus.CONFLICT, code, message); }
    private static CoachingException notFound(String code, String message) { return new CoachingException(HttpStatus.NOT_FOUND, code, message); }
}
