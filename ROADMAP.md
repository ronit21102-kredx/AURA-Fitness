# AURA Fitness Roadmap

The application starts as a modular monolith with one PostgreSQL database.
Infrastructure is introduced when a product workflow needs it, keeping each
phase useful as a learning milestone and a demonstrable product increment.

## Delivery phases

- [x] Phase 0 — Foundation: Java 17, Spring Boot, Maven, PostgreSQL, Flyway,
  environment configuration, and migration tests.
- [ ] Phase 1 — Identity and coaching core: organizations, owners, trainers,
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

The next vertical slice adds organization-scoped users and role assignments:

1. User and role JPA mappings.
2. Owner, trainer, and client creation rules.
3. Password hashing without authentication yet.
4. Create and retrieve user APIs.
5. Repository, service, and HTTP integration tests.

Trainer/client profiles, assignments, and memberships follow after the user
boundary is working.
