# Existing backend analysis

Verified against source at design time (2026-12-02); the working tree contains uncommitted Phase 1 changes. `mvn test -q` passed locally. This is an inventory of current code, not a claim that all proposed behavior exists.

## Stack and structure

Java 17 target, Spring Boot 3.5.6, Maven, MVC controllers, services with `@Transactional`, Spring Data JPA repositories, PostgreSQL 17 in Compose, one Flyway V1 migration, and H2 PostgreSQL-mode tests. Packages are technical layers (`controller`, `service`, `model`, `repository`, `dto`), so the application is a layered monolith, not yet domain modules. Hibernate validates the schema. `/health` is exposed through Actuator.

## Existing modules

- Organization registration: public `POST /api/v1/organizations` creates an organization and owner atomically; `GET /{id}` is protected. Slug is unique and timezone validated.
- Identity: organization-scoped `users`, global role dictionary, `user_roles`, BCrypt password hashing, normalized emails, status changes, login by organization slug/email/password. HS256 JWT has subject=user ID, organization ID, role claims, one-hour lifetime.
- Profiles: one trainer or client profile keyed by user ID. Trainer capacity is stored. Client profile has birth date, free-text goals, emergency contact. The V1 schema also contains `medical_notes`, but the entity/API do not expose it.
- Assignments: owner creates and ends assignments. Creation locks the client and trainer user rows, checks active status, matching profiles, a single active trainer per client, and trainer capacity. Lists are actor scoped. The relationship becomes active immediately; invitation/consent is absent.
- Membership: owner manages plans and manually records payment, activation, cancellation, expiration. Enrollment locks the client user and checks overlapping pending/active dates. Membership is business administration, not fitness-data ownership.
- API/security: `/api/v1/organizations/{organizationId}/...`, bean validation, consistent `ApiError`; Spring Security authenticates all non-public routes and controller/service checks enforce organization and role. `AccessControl` re-reads current user and organization status, so suspended users lose access even with a live token.
- Tests: migration, repository, service and HTTP integration tests cover the current core, including major role and lifecycle cases. Tests use H2 rather than PostgreSQL, so PostgreSQL-only constraints still need PostgreSQL integration coverage.

## Current relationships

```mermaid
erDiagram
  ORGANIZATIONS ||--o{ USERS : contains
  USERS ||--o{ USER_ROLES : has
  ROLES ||--o{ USER_ROLES : names
  USERS ||--o| TRAINER_PROFILES : has
  USERS ||--o| CLIENT_PROFILES : has
  ORGANIZATIONS ||--o{ TRAINER_CLIENT_ASSIGNMENTS : scopes
  TRAINER_PROFILES ||--o{ TRAINER_CLIENT_ASSIGNMENTS : trainer
  CLIENT_PROFILES ||--o{ TRAINER_CLIENT_ASSIGNMENTS : client
  ORGANIZATIONS ||--o{ MEMBERSHIP_PLANS : offers
  MEMBERSHIP_PLANS ||--o{ MEMBERSHIPS : selected
  CLIENT_PROFILES ||--o{ MEMBERSHIPS : enrolled
```

## Important limitations from code

`users.organization_id` is non-null, and client/trainer profiles are keyed to those users. This prevents a single personal account spanning organizations. The current owner role can read client profile data in its organization, which is too broad for future private fitness history. Assignment exclusivity is enforced by row locks in application logic, without a PostgreSQL partial unique constraint. Membership overlap likewise relies on locking/application queries rather than a database exclusion constraint. There is no file storage, job runner, outbox, exercise, goal, nutrition, progress, or analytics code. No audit log, OpenAPI contract, pagination, or backup configuration was found. The V1 migration must remain immutable after deployment.
