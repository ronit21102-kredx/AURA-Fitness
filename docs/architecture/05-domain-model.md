# Domain model and lifecycle

Identifiers are UUID. Time instants are UTC; `LocalDate` captures the user's intended day and `timezone_id` records the interpretation. Nulls below are optional; all other named attributes are required unless stated.

## Identity and coaching

- `Account(id, verified_email?, password_hash, display_name, status, created_at, updated_at)`: global login and personal data principal. One account has many organization memberships. `verified_email` is unique when present; migration must not merge same-email legacy users automatically. Legacy unverified accounts continue organization-slug login until claimed.
- `OrganizationMembership(id, account_id, organization_id, role, status, joined_at, left_at)`: an account's role in one organization. Unique active pair `(account_id, organization_id)`; one account can be a client in one gym and trainer in another.
- `PlatformTrainerProfile(account_id, bio, certification?, capacity, status, created_at, updated_at)`: one account-owned professional profile, available to a freelancer with no organization. Capacity counts all active direct and gym relationships for that trainer. Gym membership adds organizational context and permissions; it does not create a second trainer identity. The existing organization-scoped `trainer_profiles` table remains during migration.
- `PersonalFitnessProfile(account_id, height_cm?, fitness_level?, equipment?, preferences?, limitations_private?, updated_at)`: client-owned. Keep optional sensitive fields narrow and separately permissioned.
- `CoachingRelationship(id, client_account_id, trainer_account_id, organization_id?, status, invited_by, invited_at, accepted_at?, ended_at?, grant_scopes, history_visible_from?, version)`: invitation and explicit access grant. `organization_id=NULL` means direct freelance coaching; non-null means organization-mediated coaching and requires both active memberships. States `INVITED`, `ACTIVE`, `REJECTED`, `REVOKED`, `ENDED`. Only client acceptance activates; client may revoke. Previous periods remain. An active relationship is a permission edge, not the owner of fitness data.
- `MembershipPlan` and `Membership`: retain current organization product/payment records, mapped to membership/account identity as migration proceeds.

## Goals and workouts

- `FitnessGoal(id, client_account_id, type, target_value?, unit?, baseline_value?, starts_on, target_on?, status, created_by, created_at, version)`. Status `ACTIVE`, `ACHIEVED`, `PAUSED`, `CANCELLED`; `GoalProgress(id, goal_id, value, recorded_on, source_type, created_at)` is append-only.
- `Exercise(id, scope, organization_id?, creator_trainer_account_id?, name, movement_type, equipment?, instructions?, status)`: reusable library. `GLOBAL` exercises are curated, `ORGANIZATION` exercises belong to a gym, and `PERSONAL` exercises belong to a trainer account, including freelancers. Historical prescriptions pin the exercise identity and target snapshot.
- `WorkoutTemplate(id, owner_trainer_account_id, name, description, status, version)` and ordered `TemplateExercise`/`TemplateSetTarget`: reusable editable drafts. Templates never directly drive a client's history.
- `WorkoutPlan(id, client_account_id, author_trainer_account_id, relationship_id, status, current_revision_id?, created_at)`. `WorkoutPlanRevision(id, plan_id, revision_no, effective_from, created_at, note)` owns ordered workout days and prescribed exercise/set targets. Published revisions are immutable; modifying a plan publishes a new revision.
- `WorkoutAssignment(id, client_account_id, plan_revision_id, workout_day_id, scheduled_on, timezone_id, status, created_at)` pins a dated prescription; status `SCHEDULED`, `SKIPPED`, `COMPLETED`. A reschedule creates a new date assignment or explicit amendment before logging.
- `WorkoutLog(id, assignment_id, client_account_id, performed_on, started_at?, completed_at?, status, client_feedback?, created_at)` and `PerformedSet(id, log_id, prescribed_set_id?, exercise_id, sequence_no, reps?, weight_kg?, duration_seconds?, distance_m?, rpe?)`. Actual sets belong to a log and never rewrite prescribed targets. Allow ad hoc exercises with null prescribed set reference.

## Nutrition, progress, and feedback

- `NutritionPlan` and immutable `NutritionPlanRevision` contain daily energy and macro targets, water target, meal guidance, and effective dates. `NutritionAssignment` pins the revision to a client/date range.
- `MealLog(id, client_account_id, eaten_at, local_date, timezone_id, meal_type, note?, photo_asset_id?, source_type, source_record_id?)` and `MealItem(id, meal_log_id, name, quantity?, unit?, kcal?, protein_g?, carbs_g?, fat_g?)` store actual consumption independently of target.
- `WaterIntake(id, client_account_id, consumed_at, local_date, timezone_id, volume_ml, source_type, source_record_id?)` stores each intake event; daily totals are derived.
- `BodyMeasurement(id, client_account_id, measured_on, timezone_id, type, value, unit, source_type, source_record_id?, recorded_at)` is append-only. Types include weight and named circumferences; corrections create a superseding record with `supersedes_id`.
- `MediaAsset(id, client_account_id, object_key, media_type, purpose, status, size_bytes, sha256?, created_at, deleted_at?)` and `ProgressPhoto(id, client_account_id, asset_id, taken_on, note?)` keep private bytes separate.
- `Feedback(id, context_type, context_id, author_account_id, client_account_id, text, created_at, edited_at?)` attaches to a workout log, meal log, or progress record. `Review(id, context_type, context_id, trainer_account_id, status, reviewed_at?)` tracks pending trainer work.

## Invariants

All personal fitness entities carry `client_account_id`. Trainer access is derived through an active relationship and explicit scope at read time. Completed records, published revisions, and historical relationships are retained. Changes produce a new revision or superseding record. Hard deletion is reserved for uncommitted drafts and expired temporary uploads; privacy deletion follows a separate audited retention workflow.
