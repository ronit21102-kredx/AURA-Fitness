# Gap analysis and migration priorities

## Reuse

Keep the Spring Boot/PostgreSQL/Flyway foundation, API version prefix, transaction approach, existing owner/trainer/client onboarding, password hashing, JWT signature validation, status recheck, error shape, assignment capacity checks, membership lifecycle, and current tests. Treat membership plans as an organization product, separate from workout and nutrition plans.

## Modify

- Identity and ownership: move toward a global account ID and separate organization membership ID so freelance trainer signup does not require a gym. Preserve legacy user IDs as stable mapping keys during expansion/backfill. Personal fitness rows reference account/client identity, never organization membership as owner.
- Assignment: model `INVITED -> ACTIVE -> ENDED/REJECTED/REVOKED`, actor consent, grant scope, and historical periods. Existing active rows need explicit migration handling. Keep current one-active-trainer policy as an initial rule.
- Authorization: centralize a policy service using current account status, organization membership, relationship status, client ownership, grant scope, and record owner. The existing owner-or-self checks are insufficient for fitness records.
- Profile: create an account-owned platform trainer profile, reusable when the trainer joins a gym; keep the existing organization-scoped profile during migration. Split administrative contact/profile fields from client-owned fitness profile. Replace free-text `goals` with measurable goal records; leave legacy text for compatibility until migrated.
- API: introduce standalone signup, `/api/v1/me/trainer-profile`, direct coaching invitations, and client-owned resources while keeping organization administration paths. Add pagination, optimistic versions where plans are edited, request idempotency for creates, and OpenAPI documentation.
- Database: add DB constraints for one active coaching relationship and single current membership where feasible; test on PostgreSQL. Keep historical rows and use tombstones for privacy deletion workflows.

## New

Fitness profile and goals; exercise library; immutable workout plan revisions, dated assignments and set-level logs; nutrition prescription revisions and meal entries; measurements and private media metadata; contextual feedback; dashboard queries; audit events; secure object storage adapter; job/outbox boundary for later asynchronous work.

## Risk order

1. Identity migration is the highest-cost reversal. Resolve it before storing new personal history.
2. Consent and access revocation must precede trainer reads of personal records.
3. Prescription revision semantics must precede logging; otherwise actuals can be misattributed.
4. Private photo storage must precede photo APIs.
5. Dashboards should derive from source records after writes and access policy stabilize.
