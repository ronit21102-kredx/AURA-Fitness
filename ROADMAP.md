# AURA Fitness Roadmap

This is the original milestone list. The architecture-driven phase definitions
in `docs/architecture/12-implementation-roadmap.md` supersede the phase names
below. Account-owned coaching APIs through its Phase 6 are implemented; see
`README.md` and `docs/operations.md` for contracts and operational limits.

The application starts as a modular monolith with one PostgreSQL database.
Infrastructure is introduced when a product workflow needs it, keeping each
phase useful as a learning milestone and a demonstrable product increment.

## Delivery phases

- [x] Phase 0 — Foundation: Java 17, Spring Boot, Maven, PostgreSQL, Flyway,
  environment configuration, and migration tests.
- [x] Phase 1 — Identity and coaching core: organizations, owners, trainers,
  clients, memberships, assignments, validation, and REST APIs.
- [ ] Phase 2 — Workout engine: exercises, plans, sessions, completion logs,
  trainer approval, and progress history.
- [ ] Phase 3 — Security and production habits: JWT, role authorization,
  consistent errors, broader tests, audit fields, and OpenAPI.
- [ ] Phase 4 — Events and notifications: expiry jobs, Kafka, outbox events,
  retries, and idempotency.
- [ ] Phase 5 — Commerce: catalog, variants, inventory, carts, orders, and
  concurrency control.
- [ ] Phase 6 — AI assistant: approved knowledge, pgvector RAG, authorized
  tools, grounded answers, and citations.
- [ ] Phase 7 — Analytics and delivery: dashboards, caching, CI, deployment,
  and architecture documentation.

## Next slice

Completed organization creation as the first end-to-end vertical slice:

- [x] Organization JPA entity and repository.
- [x] Application service with slug uniqueness and timezone rules.
- [x] `POST /api/v1/organizations` and `GET /api/v1/organizations/{id}`.
- [x] Bean Validation request contracts and a consistent API error response.
- [x] Repository, service, and HTTP integration tests.

The organization-scoped user slice is complete:

- [x] User and role JPA mappings.
- [x] Owner, trainer, and client creation rules.
- [x] Password hashing.
- [x] Create and retrieve user APIs.
- [x] Service and HTTP integration tests.

Trainer and client profile APIs create and retrieve role-matched profiles under
organization-scoped users. Login verifies credentials and issues signed one-hour
JWTs. Bearer-token verification checks current account status, role, and
organization on protected routes. Public registration creates the first owner
atomically. Owners can list users and suspend or reactivate other users.

The coaching core now includes trainer/client assignment creation, scoped lists,
detail retrieval, and ending an assignment. It prevents duplicate active client
assignments and enforces trainer capacity. Membership plan APIs create, list,
retrieve, update, and archive plans. Membership APIs enroll clients, list and
retrieve records, record manual payment status, activate, cancel, and expire
memberships. Overlapping current memberships are rejected. HTTP tests cover
role access and the main lifecycle rules.

Next: define explicit API contracts for the workout engine before Phase 2
implementation. Payment processing and automatic expiration remain later phases.
