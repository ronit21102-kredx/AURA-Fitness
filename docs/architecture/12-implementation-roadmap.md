# Phase-by-phase backend plan

This sequence supersedes the old broad phase labels in `ROADMAP.md` for the **next** architecture-driven work. Existing Phase 0/1 code is the baseline. Each phase ends with a demonstrable product slice and a gate; no feature implementation is included in this documentation change.

## Phase 0 — Baseline and contract freeze (current review)

- Features/modules: verify Phase 1 behavior, inventory legacy IDs/data, approve ownership/consent decisions, define compatibility contract.
- DB/API: no schema change; document current endpoints and error behavior.
- Dependency: none. Tests: existing `mvn test`, plus a PostgreSQL migration/concurrency test plan.
- Risk: uncommitted Phase 1 code and H2-only tests may hide production-only behavior.
- Accept when: product decisions in `01` and `11` are resolved, old routes are recorded, and architecture is approved.

## Phase 1 — Account ownership and coaching consent

- Features/modules: global account signup/login and email verification, account-owned platform trainer profile, optional organization memberships, client-owned fitness profile, direct and gym coaching invitations, acceptance/revocation, central access policy, audit of grants.
- DB: additive accounts/platform trainer profiles/memberships/relationship/personal profile/audit tables, legacy user mapping and backfill; partial uniqueness for one active trainer per client.
- API: `/auth/signup`, `/auth/verify-email`, `/auth/account-login`, `/me/trainer-profile`, direct and gym coaching invitation/relationship routes; old organization user/assignment/login routes preserved through compatibility mapping.
- Dependency: Phase 0 identity decisions. Tests: freelance signup with no organization, later gym join reusing the same trainer profile, verified migration fixtures, no cross-tenant reads, same-email collision, concurrent direct/gym acceptance and capacity, revoke-with-live-token, suspended actors, PostgreSQL integration.
- Risk: account linking or consent migration could expose data. Accept when a freelancer can sign up and coach a consenting client without a dummy organization, and a client can revoke access yet retain profile/history after leaving a gym.

## Phase 2 — Goals and workout prescription

- Features/modules: typed goals/progress, exercise library, trainer templates, published workout revisions and dated assignments.
- DB: goal/exercise/template/plan/revision/assignment tables and indexes; immutable published revision rule.
- API: goals, exercises, templates, workout plans/revisions/assignments, daily schedule read.
- Dependency: current grants from Phase 1. Tests: target validation, revision pinning, timezone boundaries, duplicate date/concurrent publish, unauthorized trainer. Risk: changing plan targets after scheduling. Accept when trainer can assign a week and client sees stable dated prescriptions.

## Phase 3 — Actual workout logging and review

- Features/modules: client set-level actual logs, feedback, trainer review queue and history.
- DB: workout log, performed set, feedback/review tables; unique final log per assignment and audit indexes.
- API: submit/list/detail logs, contextual feedback, pending reviews.
- Dependency: Phase 2 pinned revisions. Tests: prescribed-vs-actual separation, offline retry idempotency, duplicate submit race, revoked trainer read, correction history. Risk: accidental overwrite. Accept when a changed plan cannot alter completed logs and trainer can review authorized results.

## Phase 4 — Nutrition and daily tracking

- Features/modules: nutrition revision/assignment, meals/items, optional macros, water intake record.
- DB: nutrition plan/revision/assignment, meal/item and water observation tables with source fields.
- API: trainer prescription, client daily plan, meal/water writes and history.
- Dependency: Phase 1 grants and revision convention from Phase 2. Tests: unknown macro values, date/timezone, source attribution, revocation and history. Risk: false precision in nutrition totals. Accept when prescribed targets and actual meals are independently visible across dates.

## Phase 5 — Progress and private media

- Features/modules: body measurements, corrections, progress photos, secure upload/download and retention workflow.
- DB: measurement/media/photo metadata, provenance and supersession indexes.
- API: measurement history, upload intent/finalize, authorized photo retrieval.
- Dependency: Phase 1 ownership; private object store selected before photo API. Tests: wrong-client access, expired URL, file type/size, orphan cleanup, superseded records, backup/restore of metadata. Risk: privacy leakage. Accept when client history survives trainer changes and former trainer cannot fetch photo bytes.

## Phase 6 — Monitoring and production readiness

- Features/modules: client/trainer dashboards, adherence queries, OpenAPI, audit review, rate limits, observability, CI and deployment/restore runbook.
- DB: read indexes and optional derived projections only if measured. API: dashboard summaries with date range and freshness.
- Dependency: phases 1-5 source records. Tests: derived counts versus fixtures, permissions, pagination/load, production PostgreSQL migration, restore drill. Risk: expensive unbounded reads. Accept when dashboards reconcile with source records and operational recovery is demonstrated.

## Phase 7 — Future integrations and platform expansion (later)

- Features/modules: outbox/worker, provider adapters, account connection management, multi-coach grants, public discovery/portfolios and direct-coaching commerce if product demand validates them.
- DB/API: provider connection/cursor/source IDs, outbox, revised grant uniqueness, public portfolio publication model.
- Dependency: stable Phase 6 domain and explicit provider/product policies. Tests: duplicate imports, retries, token rotation, revoked consent, provenance and isolation. Risk: provider terms and distributed processing. Accept per integration after end-to-end sync/recovery and consent audit.

## Delivery rule

Each phase needs a versioned Flyway migration, contract examples, authorization tests, transaction/race tests for invariants, and rollback/compatibility notes. Do not edit V1. Build one vertical slice at a time and keep old Phase 1 behavior observable throughout the identity migration.
