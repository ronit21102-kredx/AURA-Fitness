# AURA Fitness

Learning-first fitness coaching platform built as a Spring Boot modular monolith.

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
    "timezone": "Asia/Kolkata"
  }'
```

The API returns `201 Created`, a `Location` header, and the organization JSON.
Use the returned `id` to retrieve it:

```bash
curl http://localhost:8000/api/v1/organizations/{id}
```

Organization slugs are normalized to lowercase and must be unique. Timezones
must be valid IANA identifiers such as `Asia/Kolkata` or `UTC`.

## User profiles

Create a user with `POST /api/v1/organizations/{organizationId}/users`, using
`OWNER`, `TRAINER`, or `CLIENT` as the `role`. A trainer or client can then have
one corresponding profile:

```bash
curl -i -X POST http://localhost:8000/api/v1/organizations/{organizationId}/users/{userId}/trainer-profile \
  -H 'Content-Type: application/json' \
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
inactive account returns `401 INVALID_CREDENTIALS`. The current APIs do not yet
verify bearer tokens or enforce role authorization; do not expose them publicly.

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
