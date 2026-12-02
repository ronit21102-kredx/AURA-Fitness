# High-level architecture

## Choice

Keep a modular monolith with one PostgreSQL database. Use package boundaries by domain (`identity`, `organizations`, `coaching`, `fitnessprofile`, `goals`, `workouts`, `nutrition`, `progress`, `feedback`, `reporting`). Each module exposes application services and DTOs; repositories and entities stay internal. Synchronous service calls serve the first product. Domain events in the same transaction may later feed an outbox for delayed jobs. This keeps local transactions simple and avoids distributed consistency work before there is a scale need.

Alternatives considered: microservices add operational and cross-service authorization cost now; an all-purpose generic activity table weakens validation and querying. Separate tables by domain are preferred. Trade-off: the monolith requires disciplined package boundaries and can scale only as a unit initially.

## Components

```mermaid
flowchart LR
  UI[Trainer and client apps] --> API[Spring MVC API]
  API --> AUTH[JWT authentication and policy service]
  API --> COACH[Coaching and identity modules]
  API --> FITNESS[Goals, workouts, nutrition, progress]
  API --> REPORT[Dashboard queries]
  COACH --> DB[(PostgreSQL)]
  FITNESS --> DB
  REPORT --> DB
  FITNESS --> MEDIA[Private object storage adapter]
  JOB[Future worker and outbox] --> DB
  JOB -.future.-> PROVIDER[External provider adapters]
```

```mermaid
flowchart TB
  CLIENT[HTTPS client] --> LB[Ingress / TLS]
  LB --> APP[One or more stateless Spring Boot replicas]
  APP --> PG[(Managed PostgreSQL + backups)]
  APP --> OBJ[(Private object storage)]
  APP --> OBS[Structured logs and metrics]
  WORKER[Optional scheduled worker] --> PG
```

## Ownership and security

Authenticate a global account. A freelancer needs an active platform trainer profile, not an organization membership. Resolve a selected organization membership only for organization APIs. The signed token identifies the account; it does not itself grant access to a client record. The policy service reads current account status, profile capability, optional organization membership status, and a currently active, consented coaching grant for trainer reads. Personal writes use account ownership, including after leaving an organization. Owner access covers organization administration and membership billing; it does not imply access to personal logs/photos. Apply row-level scoping in repository queries as defense in depth, and recheck authorization on every media upload/download.

## Storage and processing

Store metadata and object keys in PostgreSQL, bytes in a private bucket. Upload flow: authorize, create short-lived upload intent, validate size/type, finalize after server-side verification, then expose via short-lived authorized download URL or proxy. No public bucket URLs. First release can perform dashboard aggregation with indexed SQL. Later, use a transactional outbox and idempotent worker for reminders, expiry, and provider sync. Imported records carry `source_type`, `source_record_id`, observed time, and raw provenance pointer; a uniqueness rule prevents duplicates. Manual entry remains a first-class source.

## Cross-module interaction

```mermaid
sequenceDiagram
  participant C as Client
  participant A as API
  participant P as Policy
  participant W as Workout service
  participant D as PostgreSQL
  C->>A: POST actual workout log
  A->>P: account owns assignment?
  P->>D: current account and assignment
  P-->>A: allowed
  A->>W: validate and save actual sets
  W->>D: one transaction: log + sets + audit
  W-->>A: completed log
  A-->>C: 201 + immutable prescription revision ID
```

## Reliability

Use Flyway additive migrations, PostgreSQL integration tests for DB-specific guarantees, request IDs and structured audit records, no sensitive values in logs, bounded pagination, connection pooling, backups with periodic restore tests, and operational health checks. Scale reads and API replicas after measuring query latency; partition or cache high-volume logs only when needed.
