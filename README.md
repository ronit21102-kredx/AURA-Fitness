# AURA Fitness

A fitness journal and coaching app with an Expo mobile client, a Spring Boot API,
and PostgreSQL. Clients can track workouts, meals, water, goals, and progress;
trainers can assign plans and review client activity after an invitation is
accepted.

## Try the working preview

You need Java 17+, Maven 3.9+, Docker Desktop, and Node.js 22.13+ (or 24.3+).
Run these commands in separate terminals from a fresh clone:

```bash
# Terminal 1, repository root
docker compose up -d --wait
export JWT_SECRET="$(openssl rand -base64 32)"
export AURA_VERIFICATION_INLINE=true
mvn spring-boot:run
```

```bash
# Terminal 2, after http://localhost:8000/health reports UP
cd mobile
npm ci
cp .env.example .env.local
npm run seed:preview
npm run smoke:preview
npm run web
```

Open the URL printed by Expo and sign in with either account in
`mobile/.preview-accounts.json`. The seed script creates a client, a trainer,
their coaching relationship, a workout, a nutrition plan, and sample journal
entries. It generates a new pair of accounts on every run and stores their
credentials only in that ignored local file. For Expo Go on a physical phone,
set `EXPO_PUBLIC_API_URL` in `mobile/.env.local` to your computer's LAN URL
(`http://<LAN-IP>:8000`), then run `npm start -- --lan`; the phone and computer
must share a network. See the [mobile guide](mobile/README.md) for emulator
addresses and optional one-tap preview sign-in.

`AURA_VERIFICATION_INLINE=true` exposes verification tokens in signup responses
for local development. Leave it disabled on a public server and configure SMTP.
`JWT_SECRET` must remain stable across backend restarts or existing sessions
will expire. This preview runs on your computer; cloning the GitHub repository
does not host the app or API.

## Prerequisites

- Java 17+
- Maven 3.9+
- Docker with Compose

## Run locally

```bash
docker compose up -d
export JWT_SECRET="$(openssl rand -base64 32)"
mvn spring-boot:run
```

The PostgreSQL container listens on port `5432`. Flyway applies the versioned
schema migrations when the application starts. The server listens on port
`8000`. Keep `JWT_SECRET` stable across restarts; changing it invalidates
previously issued tokens. Set it in the environment before running the JAR too.

The local defaults are defined in `compose.yml`. To override them, export:

```bash
export DATABASE_URL=jdbc:postgresql://localhost:5432/aura_fitness
export DATABASE_USERNAME=aura
export DATABASE_PASSWORD=aura
```

## Health check

```bash
curl http://localhost:8000/health
```

Expected response:

```json
{"status":"UP"}
```

## Organization API

Create the first organization:

```bash
curl -i -X POST http://localhost:8000/api/v1/organizations \
  -H 'Content-Type: application/json' \
  -d '{
    "name": "AURA Fitness",
    "slug": "aura-fitness",
    "timezone": "Asia/Kolkata",
    "owner": {
      "email": "owner@aura.fit",
      "password": "a-secure-password",
      "displayName": "AURA Owner"
    }
  }'
```

The API creates the organization and first owner together, returning `201
Created`, a `Location` header, and the organization JSON. Log in as that owner
and use the returned `id` to retrieve the organization:

```bash
curl http://localhost:8000/api/v1/organizations/{id} \
  -H 'Authorization: Bearer <accessToken>'
```

Organization slugs are normalized to lowercase and must be unique. Timezones
must be valid IANA identifiers such as `Asia/Kolkata` or `UTC`.

## User profiles

Create a user with `POST /api/v1/organizations/{organizationId}/users`, using
an owner token and `OWNER`, `TRAINER`, or `CLIENT` as the `role`. A trainer or
client can then have one corresponding profile:

```bash
curl -i -X POST http://localhost:8000/api/v1/organizations/{organizationId}/users/{userId}/trainer-profile \
  -H 'Content-Type: application/json' \
  -H 'Authorization: Bearer <accessToken>' \
  -d '{"certification":"NASM","bio":"Strength coach","capacity":12}'
```

For clients, use `/client-profile` with optional `dateOfBirth`, `goals`, and
`emergencyContact` fields. `GET` on either profile URL retrieves the profile.
Profile creation requires the matching user role and returns `409` when the
profile already exists. Medical notes are not exposed by these APIs.

## Login

After creating an organization and user, request an access token:

```bash
curl -X POST http://localhost:8000/api/v1/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"organizationSlug":"aura-fitness","email":"trainer@aura.fit","password":"secure-password"}'
```

The response contains `accessToken`, `tokenType: Bearer`, and `expiresAt`.
Tokens last one hour. An unknown organization or user, wrong password, or
inactive account returns `401 INVALID_CREDENTIALS`. Send the access token as
`Authorization: Bearer <accessToken>` on protected requests. Missing or invalid
tokens return `401`; authenticated requests outside the user's organization or
permissions return `403`.

Owners can create users and access users and profiles in their organization.
Trainers and clients can access their own user and profile records. The API
checks the current user and organization status for each protected request, so
suspending either blocks existing tokens. Public organization registration
creates its first owner in the same transaction. Organizations created before
this registration flow need an existing owner to be manageable through the API.

## Phase 1 coaching APIs

All paths below start with `/api/v1/organizations/{organizationId}` and require a
bearer token for that organization. Owners can list users with `GET /users` and
change another user's status with `PATCH /users/{userId}/status`, using
`{"status":"SUSPENDED"}` or `{"status":"ACTIVE"}`. A suspended user's existing
token stops working immediately.

| Area | Method and path | Access |
| --- | --- | --- |
| Assignments | `POST /assignments` with `trainerId`, `clientId` | Owner |
| Assignments | `GET /assignments`, `GET /assignments/{id}` | Owner or involved trainer/client; lists are scoped to the caller |
| Assignments | `PATCH /assignments/{id}/end` | Owner |
| Plans | `POST /membership-plans`, `PUT /membership-plans/{id}`, `PATCH /membership-plans/{id}/archive` | Owner |
| Plans | `GET /membership-plans`, `GET /membership-plans/{id}` | Any organization member |
| Memberships | `POST /memberships` with `clientId`, `planId`, `startsOn` | Owner |
| Memberships | `GET /memberships`, `GET /memberships/{id}` | Owner or enrolled client; client lists are scoped |
| Memberships | `PATCH /memberships/{id}/payment-status` with `paymentStatus` | Owner |
| Memberships | `PATCH /memberships/{id}/activate`, `/cancel`, `/expire` | Owner |

An assignment requires active trainer and client accounts with matching profiles.
A client may have one active trainer, and a trainer's active assignments may not
exceed their profile capacity. Ending an assignment frees that capacity.

A plan requires `name`, positive `durationDays`, and nonnegative `price`; `features`
is optional. Archived plans remain readable but cannot accept new enrollments.
Enrollment uses the plan duration to calculate an inclusive `endsOn` date and
starts in `PENDING` status with `PENDING` payment status. Current memberships for
the same client cannot have overlapping dates. The owner may record `PAID` or
`FAILED`, and may record `REFUNDED` after `PAID` (which cancels the membership).
Activation requires `PAID` and a current date within the membership period in
the organization's timezone. Cancellation applies to pending or active records.
Expiration can be marked after `endsOn`. Payment status is a manual record; no
payment provider or automatic expiration job is connected in Phase 1.

## Package and run

```bash
mvn clean package
java -jar target/aura-fitness-0.0.1-SNAPSHOT.jar
```

## Test

```bash
mvn test
```

Tests use an isolated H2 database in PostgreSQL compatibility mode and run the
same Flyway migrations used by the application.

## Database changes

Add a new numbered SQL file under `src/main/resources/db/migration`; do not edit
a migration after it has been applied to a shared database. Hibernate validates
entity mappings but does not create or update the schema.

See [ROADMAP.md](ROADMAP.md) for milestone status and the next implementation
slice.

## Account-owned coaching API (architecture phases 1–6)

The new API uses global accounts so freelance trainers and clients can use the
journal without an organization. Existing organization routes and login remain
available. The architecture phase plan is in
[docs/architecture/12-implementation-roadmap.md](docs/architecture/12-implementation-roadmap.md).

1. `POST /api/v1/auth/signup` creates a pending account. Verify the emailed token
   with `POST /api/v1/auth/verify-email` (`{"token":"..."}`), then obtain an
   account JWT from `POST /api/v1/auth/account-login` (`{"email":"...","password":"..."}`).
2. A trainer creates `POST /api/v1/me/trainer-profile`, then sends
   `POST /api/v1/me/coaching-invitations` with `clientAccountId` and grant
   `scopes`. The client accepts at
   `POST /api/v1/me/coaching-invitations/{id}/accept` before any personal record
   becomes available to the trainer. `POST /api/v1/me/coaching-relationships/{id}/revoke`
   removes that access immediately. `history:read` must be granted explicitly
   to read records from before acceptance.
3. Fitness APIs include `/me/fitness-profile`, `/me/goals`, `/exercises`,
   `/workout-templates`, `/clients/{id}/workout-plans`,
   `/workout-plans/{id}/revisions`, `/workout-plans/{id}/assignments`,
   `/me/workout-assignments`, `/me/workout-logs`,
   `/clients/{id}/nutrition-plans`, `/me/nutrition-assignments`, `/me/meal-logs`,
   `/me/water-intakes`, `/me/measurements`, and `/me/progress-photos`.
   Client history is owned by the account. Prescriptions are revisioned and
   actual logs are separate records.
4. Photo upload uses `POST /me/media/upload-intents`, authenticated binary
   `PUT /me/media/{id}/content`, and `POST /me/media/{id}/finalize`. Downloads
   require a current grant. Images are stored in the private directory set by
   `MEDIA_PRIVATE_DIRECTORY`; use a persistent private volume in deployment.
5. `GET /api/v1/me/dashboard` and `GET /api/v1/trainers/me/dashboard` accept
   `from` and `to` ISO dates (at most one year). `GET /api/v1/me/audit-events`
   returns recent actions. The generated API contract is at `/v3/api-docs` and
   Swagger UI at `/swagger-ui.html`; `/prometheus` exposes metrics to an
   authenticated caller.

Account registration requires SMTP configuration (`SPRING_MAIL_HOST` and
related `SPRING_MAIL_*` settings). For local development only, set
`AURA_VERIFICATION_INLINE=true`; signup then returns `verificationToken` in its
response. Production should leave this false and set
`AURA_VERIFICATION_FROM`. Tokens expire after 24 hours. Authentication routes
are limited to 30 requests per minute per remote address per process.

An existing organization user can link a new verified account with
`POST /api/v1/me/organization-memberships/link-legacy` using
`organizationId` and `legacyPassword`. The email must match. This preserves
the old user ID while enabling the new gym membership and invitation routes.

See [docs/operations.md](docs/operations.md) for deployment, backup, restore,
and current operational limits.

The complete exported [OpenAPI JSON](docs/openapi.json) can be imported into
Postman or used to inspect all routes. Regenerate it with
`mvn -Dtest=ExportOpenApiTests -DexportOpenApi=true test` after changing API
controllers. See [the Expo mobile integration plan](docs/mobile-app-plan.md)
for screen-to-endpoint wiring and current contract improvements needed for
generated TypeScript clients.

For a step by step Expo project setup, dependencies, navigation, session, and
starter screens, see [the mobile setup guide](docs/expo-setup.md).
