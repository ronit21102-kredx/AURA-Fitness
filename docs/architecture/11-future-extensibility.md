# Future extensibility and deferred work

## Identity and marketplace

Global accounts, platform trainer profiles, and optional organization memberships support independent trainers in the first identity phase. Direct coaching relationships have `organization_id=NULL` and require client acceptance; an organization may later invite the same trainer without duplicating their profile. Public discovery, direct-coaching billing, and portfolios remain later work. Public trainer profiles should be a separate opt-in publication model, not a projection of private trainer profile rows. Identity verification, qualification verification, coaching history, and client reviews are distinct evidence types. No generic credibility score is proposed.

## Multiple coaches

The domain has relationship-specific grants and plan authorship IDs; the initial partial unique active-client rule can later be replaced by an explicit grant policy allowing several trainers. Each trainer sees only the scopes and historical window approved by the client. Conflicting prescriptions require a chosen primary plan or explicit attribution, not silent merging.

## External data

Create a provider adapter boundary only when the first integration is scheduled. A connection belongs to an account, stores encrypted OAuth credentials in a secret-backed store, scopes consent, sync cursor, status and last error. Normalize provider activity/measurement into typed internal records with original source, provider ID, observed timestamp and import batch ID. Deduplicate on `(account, provider, provider_record_id)` and use idempotent retries. Permit manual correction and label imported versus manual records. Provider APIs, permissions and terms must be reviewed at implementation time.

## Analytics and scale

Dashboards first read indexed source tables. When measured query cost warrants it, add asynchronously refreshed projections sourced from outbox events; expose freshness timestamps. Do not treat counters as source of truth. Use keyset pagination for histories and consider partitioning only after real volume evidence. Stateless API replicas and one PostgreSQL primary are enough for the initial product; media bytes live outside the DB.

## Deferred decisions

Retention/deletion periods by jurisdiction, client export semantics, verified account linking across legacy organizations, whether a suspended gym client can access `/me`, invitation expiry, whether billing gates coaching, exact sharing defaults for past history, nutrition data accuracy disclaimers, and photo moderation all need product/legal decisions before corresponding release gates. No infrastructure is prescribed for AI, Kafka, commerce, or wearable vendors in the initial build.
