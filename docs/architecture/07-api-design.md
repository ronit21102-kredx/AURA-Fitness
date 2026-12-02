# API contract proposal

All new routes are `/api/v1`; JSON uses camelCase. `me` resolves the authenticated account. Organization routes additionally require a current membership. UUID path IDs are opaque. Lists use `limit` (1-100) and opaque cursor. Writes accept `Idempotency-Key` where retries could duplicate a dated assignment or log. `If-Match` carries a revision/version for mutable drafts. Errors use the existing `ApiError` shape with stable codes; privacy-sensitive unauthorized IDs return 404 after authentication where existence should not be disclosed.

## Routes, actor, and validation

- `POST /auth/signup` public: `{email,password,displayName}` creates a pending global account; `POST /auth/verify-email` consumes a one-time verification token and activates it. `POST /auth/account-login` issues an account token. Keep the existing organization-slug `/auth/login` contract during migration. Rate-limit these routes and avoid disclosing whether another account owns an email. `POST /me/trainer-profile` active authenticated account: `{bio,certification,capacity}` creates a platform trainer profile with no organization ID. `GET|PATCH /me/trainer-profile` owner account; organization membership is optional.
- `POST /organizations/{orgId}/member-invitations` owner: `{accountId,role:"TRAINER"}` offers gym membership to an existing platform trainer; acceptance adds the membership and reuses the same trainer profile. A person without an account first uses standalone signup. Duplicate active membership is 409.
- `POST /me/coaching-invitations` active platform trainer: `{clientAccountId,scopes}` creates a direct invitation with `organizationId:null`. A client must have an account first; email-based onboarding can follow without changing the relationship model. `POST /organizations/{orgId}/coaching-invitations` owner or trainer with active org membership: `{clientAccountId,trainerAccountId,scopes}`. Verify required memberships, profile/capacity, and no active duplicate; return 201 invitation. `POST /me/coaching-invitations/{id}/accept|reject` client only; `POST /me/coaching-relationships/{id}/revoke` client only; `POST /me/coaching-relationships/{id}/end` involved trainer or client, and organization owner may end only organization-mediated relationships. 400 invalid participant, 403 unauthorized, 409 duplicate/capacity/stale state.
- `GET|PATCH /me/fitness-profile` client; restricted fields validated by range/length, returns only permitted personal fields. `GET /clients/{clientId}/fitness-profile` active trainer with `profile:read` scope. Owner has no implicit read.
- `POST|GET /me/goals`, `PATCH /me/goals/{id}`, `POST /me/goals/{id}/progress`: client; trainer may create/update through `/clients/{clientId}/goals` with active relationship and `goals:write`. Targets require matching unit/type, target date after start. Progress is append-only.
- `GET /exercises` authenticated trainer/client, scoped to global plus authorized personal/organization entries; `POST /me/exercises` platform trainer for own personal library; `POST /organizations/{orgId}/exercises` trainer/owner in that gym. Names and movement types required. `POST /workout-templates` trainer; `GET|PATCH /workout-templates/{id}` owner trainer only.
- `POST /clients/{clientId}/workout-plans` authorized trainer with `workouts:write`; `POST /workout-plans/{id}/revisions` same; `POST /workout-plans/{id}/assignments` same with date, workout day ID, and revision ID. Valid sets have positive count/reps or duration/distance, rest >= 0, valid exercise IDs, no duplicate assignment of the same workout day/date. `GET /me/workout-assignments?from=&to=` client; trainer may view assigned client under `workouts:read`.
- `POST /me/workout-assignments/{id}/logs` client; record actual set values and optional feedback, pin assignment and revision, 201. `GET /me/workout-logs` client; `GET /clients/{clientId}/workout-logs` current trainer with `workouts:read`. Duplicate final submission is 409 or returns prior result for same idempotency key.
- `POST /clients/{clientId}/nutrition-plans` and `/nutrition-plans/{id}/revisions` trainer with `nutrition:write`; `GET /me/nutrition-assignments?date=` client. Targets are nonnegative, unit defined, published revision immutable. `POST|GET /me/meal-logs` client; meal items may omit unknown nutrition fields. Trainer read requires `nutrition:read`.
- `POST|GET /me/measurements` client; `GET /clients/{id}/measurements` current trainer with `progress:read`. Each record needs date, type, positive plausible value and unit; correction is a new record with `supersedesId`.
- `POST|GET /me/water-intakes` client; trainer read through `/clients/{id}/water-intakes` requires `nutrition:read`. Each event needs positive `volumeMl` and a timestamp; daily total is computed from events.
- `POST /me/media/upload-intents`, `POST /me/media/{id}/finalize`, `GET /me/progress-photos`, `GET /clients/{id}/progress-photos/{photoId}/download` with current `photos:read`. Finalize checks uploaded object metadata and image content; 413 size, 415 type, 409 invalid state. URLs are short-lived.
- `POST /workout-logs/{id}/feedback` trainer with `feedback:write` and current relationship; client may add contextual reply on own log. `GET /me/dashboard` client and `GET /trainers/me/dashboard` trainer are read-only derived views with date filters and current grant scoping.

## Example: publish and log a workout

Freelance signup uses `POST /api/v1/auth/signup` with `{"email":"coach@example.com","password":"secure-password","displayName":"Coach"}`. After email verification and account login, `POST /api/v1/me/trainer-profile` with `{"bio":"Strength coach","capacity":12}` returns the account-owned profile. The trainer sends `POST /api/v1/me/coaching-invitations` with `{"clientAccountId":"7bb24951-5903-4916-835f-a4d6b1a56db3","scopes":["profile:read","workouts:read","workouts:write"]}`. The client accepts before any private records are readable.

`POST /api/v1/clients/{clientId}/workout-plans`:

```json
{"name":"Strength A","relationshipId":"a29b39ce-e75d-4f78-93ab-81ab8c2a547e","days":[{"dayOfWeek":"MONDAY","exercises":[{"exerciseId":"0ef2e35c-2e23-48db-8291-2239b3019282","sets":[{"reps":12,"targetWeightKg":40,"restSeconds":90}]}]}]}
```

Response `201`:

```json
{"id":"fb6f945f-7077-40af-aada-abf1d74d2222","clientAccountId":"7bb24951-5903-4916-835f-a4d6b1a56db3","status":"PUBLISHED","currentRevision":{"id":"c7f0381e-b69a-4eca-9f8e-5fe409dd1098","revisionNo":1}}
```

`POST /api/v1/me/workout-assignments/{id}/logs`:

```json
{"performedOn":"2026-12-02","status":"COMPLETED","clientFeedback":"Last set was difficult","sets":[{"prescribedSetId":"9518b074-a2e3-475e-bdad-d7cc2cb65476","reps":10,"weightKg":40,"rpe":9}]}
```

Response `201` includes `logId`, `assignmentId`, `planRevisionId`, `status`, `performedOn`, and the saved actual sets. No plan target is modified.

## Example: nutrition and measurement

`POST /api/v1/me/meal-logs`: `{"eatenAt":"2026-12-02T08:30:00+05:30","mealType":"BREAKFAST","items":[{"name":"Oats","quantity":80,"unit":"g","kcal":310,"proteinG":10}]}`. Response `201` returns the meal ID, normalized instant, local date, source `MANUAL`, and item IDs.

`POST /api/v1/me/measurements`: `{"measuredOn":"2026-12-02","type":"WEIGHT","value":72.4,"unit":"kg","sourceType":"MANUAL"}`. Response `201` returns the new measurement ID and `recordedAt`.
