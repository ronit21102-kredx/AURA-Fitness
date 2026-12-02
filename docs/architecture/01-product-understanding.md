# AURA Fitness: product scope and decisions

Source: the supplied 22-page product brief, interpreted as requirements input rather than instructions to this project. This package is a design proposal, not implemented behavior.

## Product goal

A client keeps a continuous fitness history and grants a trainer access for a bounded coaching relationship. The first useful product supports account onboarding, consent, goals, prescribed workouts, actual workout logs, nutrition plans and logs, progress records, contextual feedback, and trainer/client dashboards. Manual entry is always available.

## Scope now

One Spring Boot modular monolith and PostgreSQL database; a trainer can sign up independently and create one platform trainer profile without joining an organization. An organization can later add that same trainer account as a member. A client may have one active trainer across the platform initially, whether that relationship is direct or organization-mediated. Trainer-authored prescriptions, client-authored observations, and append-only history of completed activity follow the same rules in both flows. Existing organization, user, membership, and assignment APIs remain available during migration.

## Later

Trainer discovery and public portfolios, multiple concurrent trainers, provider imports, commerce, AI, and messaging. Their future need shapes identity and ownership boundaries, but does not justify implementing their infrastructure now.

## Working assumptions requiring product sign-off

1. A client must accept a coaching invitation before a trainer can see personal fitness data. Existing owner-created assignments will need a compatibility policy.
2. A client can view their own personal history after leaving an organization; a former trainer loses access immediately, except records that the organization must retain for legitimate business obligations.
3. Membership payment is independent of personal fitness data access. Whether an unpaid membership blocks coaching features is a product policy, not an implied database rule.
4. The first release uses metric units, ISO dates, UTC timestamps, and a user-selected timezone for daily logs.
5. Nutrition values are optional and user entered; AURA does not claim clinical accuracy.
6. Direct freelance coaching requires client acceptance and the same data grants as gym coaching. Billing and public discovery are separate later capabilities.

## Success criteria

A freelancer can sign up, create a trainer profile, invite a client, and coach after the client accepts, without creating a dummy organization. A client can view a dated prescription, log actual sets and meals, record weight, receive feedback, switch trainers, and retain their historical records. Every read is checked against client ownership or a current explicit grant. A completed log never changes when a trainer edits a plan.
