# Database design and migration

Proposed PostgreSQL schema; these are design definitions, not executed DDL. UUID PKs, `timestamptz` audit times, `date` for local calendar days, numeric measurements, bounded text, and `CHECK` constraints for enumerated states and nonnegative values. Foreign keys default to `RESTRICT`; historical records must not disappear through cascades.

## Tables and keys

- Identity: `accounts(id PK, verified_email NULL UNIQUE, password_hash, display_name, status, created_at, updated_at)`; `organization_memberships(id PK, account_id FK, organization_id FK, role, status, joined_at, left_at, legacy_user_id UNIQUE NULL)`. Use a partial unique index for one active account/organization pair. Existing `users` and `user_roles` coexist until migration is proven; duplicate legacy emails remain separate unverified accounts until claimed.
- Coaching: `coaching_relationships(id PK, client_account_id FK, trainer_account_id FK, organization_id FK NULL, status, grant_scopes text[], history_visible_from date NULL, invited_by FK, invited_at, accepted_at, ended_at, version)`. Null organization ID is a direct freelance relationship. Partial unique index on `client_account_id` where status is `ACTIVE` for the initial one-trainer-across-platform policy. Index `(trainer_account_id, status)` and `(client_account_id, status)`.
- Personal profile/goals: `personal_fitness_profiles(account_id PK/FK, ...)`; `fitness_goals(id PK, client_account_id FK, ...)`; `goal_progress(id PK, goal_id FK, recorded_on, value, source_type, created_at)`. Index goals by `(client_account_id, status)` and progress by `(goal_id, recorded_on DESC)`.
- Workout: `exercises(id PK, organization_id FK NULL, ...)`, `workout_templates`, `template_exercises`, `template_set_targets`, `workout_plans`, `workout_plan_revisions` with `UNIQUE(plan_id, revision_no)`, `workout_days`, `prescribed_exercises`, `prescribed_sets`, `workout_assignments`, `workout_logs`, `performed_sets`. Child order is unique per parent. `workout_logs.assignment_id` is unique for one submitted log per dated assignment; a draft may be edited before final submission. Index assignments `(client_account_id, scheduled_on DESC)`, logs `(client_account_id, performed_on DESC)`, plans `(client_account_id, status)`.
- Nutrition: `nutrition_plans`, `nutrition_plan_revisions` with `UNIQUE(plan_id, revision_no)`, `nutrition_assignments`, `meal_logs`, `meal_items`, `water_intakes`. Index assignments `(client_account_id, starts_on, ends_on)`, meals `(client_account_id, local_date DESC)`, and water `(client_account_id, local_date DESC)`. Meal item values are nullable when unknown; known amounts and water volume must be nonnegative.
- Progress/media: `body_measurements(id PK, client_account_id FK, measured_on, type, value, unit, source_type, source_record_id NULL, supersedes_id FK NULL, recorded_at)`; `media_assets(id PK, client_account_id FK, object_key UNIQUE, purpose, status, size_bytes, sha256, ...)`; `progress_photos(id PK, client_account_id FK, asset_id UNIQUE FK, taken_on, ...)`. Index measurements `(client_account_id, type, measured_on DESC)` and photos `(client_account_id, taken_on DESC)`.
- Feedback/audit: `feedback`, `reviews`, and `audit_events(id PK, actor_account_id, action, subject_type, subject_id, occurred_at, request_id, metadata_json)` with indexes for context/client and `(subject_type, subject_id, occurred_at DESC)`.

## New-column contract

The compact definitions below make nullability and relations explicit. `id uuid PK`, `created_at timestamptz NOT NULL`, and `updated_at timestamptz` on editable roots are common columns; FKs refer to `id` unless a different key is named. Every `client_account_id` references `accounts(id)`. No new personal-history table has an organization ownership FK.

- `personal_fitness_profiles`: `account_id uuid PK/FK`, `height_cm numeric(5,1) NULL`, `fitness_level varchar(20) NULL`, `equipment text NULL`, `preferences text NULL`, `limitations_private text NULL`, `updated_at timestamptz NOT NULL`. Height range and text lengths checked.
- `platform_trainer_profiles`: `account_id uuid PK/FK`, `bio varchar(1000) NULL`, `certification varchar(160) NULL`, `capacity int`, `status varchar(20)`, `created_at timestamptz`, `updated_at timestamptz`; capacity nonnegative. It has no organization FK. A legacy trainer profile backfills into this table once its account is mapped. Multiple legacy gym profiles for one verified account require an explicit merge decision.
- `fitness_goals`: `client_account_id uuid FK`, `type varchar(30)`, `target_value numeric(12,3) NULL`, `unit varchar(20) NULL`, `baseline_value numeric(12,3) NULL`, `starts_on date`, `target_on date NULL`, `status varchar(20)`, `created_by uuid FK`, `version bigint`. Require `target_on >= starts_on` when present. `goal_progress`: `goal_id uuid FK`, `value numeric(12,3)`, `recorded_on date`, `source_type varchar(20)`, `created_at timestamptz`.
- `exercises`: `scope varchar(20)`, `organization_id uuid FK NULL`, `creator_trainer_account_id uuid FK NULL`, `name varchar(160)`, `movement_type varchar(30)`, `equipment varchar(100) NULL`, `instructions text NULL`, `status varchar(20)`. Check that `GLOBAL` has neither owner, `ORGANIZATION` has an organization, and `PERSONAL` has a trainer creator. Unique active name within the applicable scope/owner.
- `workout_templates`: `owner_trainer_account_id uuid FK`, `name varchar(160)`, `description text NULL`, `status varchar(20)`, `version bigint`. `template_exercises`: `template_id uuid FK`, `exercise_id uuid FK`, `position int`, `instructions text NULL`; unique `(template_id, position)`. `template_set_targets`: `template_exercise_id uuid FK`, `position int`, `reps int NULL`, `target_weight_kg numeric(7,2) NULL`, `duration_seconds int NULL`, `distance_m numeric(10,2) NULL`, `rest_seconds int NULL`; unique `(template_exercise_id, position)`.
- `workout_plans`: `client_account_id uuid FK`, `author_trainer_account_id uuid FK`, `relationship_id uuid FK`, `name varchar(160)`, `status varchar(20)`, `current_revision_id uuid FK NULL`. `workout_plan_revisions`: `plan_id uuid FK`, `revision_no int`, `effective_from date`, `note text NULL`, `published_at timestamptz`; unique `(plan_id, revision_no)`. `workout_days`: `revision_id uuid FK`, `day_of_week varchar(10) NULL`, `position int`, `is_rest_day boolean`; unique `(revision_id, position)`. `prescribed_exercises`: `day_id uuid FK`, `exercise_id uuid FK`, `position int`, `instructions text NULL`; unique `(day_id, position)`. `prescribed_sets`: `prescribed_exercise_id uuid FK`, `position int`, target metrics as in `template_set_targets`; unique `(prescribed_exercise_id, position)`.
- `workout_assignments`: `client_account_id uuid FK`, `plan_revision_id uuid FK`, `workout_day_id uuid FK`, `scheduled_on date`, `timezone_id varchar(50)`, `status varchar(20)`, `created_at timestamptz`; partial unique `(client_account_id, workout_day_id, scheduled_on)` for noncancelled assignments. `workout_logs`: `assignment_id uuid UNIQUE FK`, `client_account_id uuid FK`, `performed_on date`, `started_at timestamptz NULL`, `completed_at timestamptz NULL`, `status varchar(20)`, `client_feedback text NULL`, `created_at timestamptz`. `performed_sets`: `log_id uuid FK`, `prescribed_set_id uuid FK NULL`, `exercise_id uuid FK`, `position int`, actual metrics plus `rpe numeric(3,1) NULL`; unique `(log_id, position)`.
- `nutrition_plans`: `client_account_id uuid FK`, `author_trainer_account_id uuid FK`, `relationship_id uuid FK`, `name varchar(160)`, `status varchar(20)`, `current_revision_id uuid FK NULL`. `nutrition_plan_revisions`: `plan_id uuid FK`, `revision_no int`, `daily_kcal numeric(8,1) NULL`, `protein_g numeric(7,1) NULL`, `carbs_g numeric(7,1) NULL`, `fat_g numeric(7,1) NULL`, `water_ml int NULL`, `meal_guidance text NULL`, `published_at timestamptz`; unique `(plan_id, revision_no)`. `nutrition_assignments`: `client_account_id uuid FK`, `revision_id uuid FK`, `starts_on date`, `ends_on date NULL`, `status varchar(20)`; check `ends_on >= starts_on`.
- `meal_logs`: `client_account_id uuid FK`, `eaten_at timestamptz`, `local_date date`, `timezone_id varchar(50)`, `meal_type varchar(20)`, `note text NULL`, `photo_asset_id uuid FK NULL`, `source_type varchar(20)`, `source_record_id varchar(255) NULL`. `meal_items`: `meal_log_id uuid FK`, `name varchar(160)`, `quantity numeric(10,2) NULL`, `unit varchar(30) NULL`, `kcal numeric(8,1) NULL`, `protein_g numeric(7,1) NULL`, `carbs_g numeric(7,1) NULL`, `fat_g numeric(7,1) NULL`. `water_intakes`: `client_account_id uuid FK`, `consumed_at timestamptz`, `local_date date`, `timezone_id varchar(50)`, `volume_ml int`, `source_type varchar(20)`, `source_record_id varchar(255) NULL`.
- `body_measurements`: `client_account_id uuid FK`, `measured_on date`, `timezone_id varchar(50)`, `type varchar(30)`, `value numeric(10,3)`, `unit varchar(20)`, `source_type varchar(20)`, `source_record_id varchar(255) NULL`, `supersedes_id uuid FK NULL`, `recorded_at timestamptz`. `media_assets`: `client_account_id uuid FK`, `object_key varchar(255) UNIQUE`, `media_type varchar(80)`, `purpose varchar(30)`, `status varchar(20)`, `size_bytes bigint`, `sha256 varchar(64) NULL`, `created_at timestamptz`, `deleted_at timestamptz NULL`. `progress_photos`: `client_account_id uuid FK`, `asset_id uuid UNIQUE FK`, `taken_on date`, `note text NULL`.
- `feedback`: `context_type varchar(30)`, `context_id uuid`, `author_account_id uuid FK`, `client_account_id uuid FK`, `text varchar(2000)`, `created_at timestamptz`, `edited_at timestamptz NULL`. `reviews`: `context_type varchar(30)`, `context_id uuid`, `trainer_account_id uuid FK`, `status varchar(20)`, `reviewed_at timestamptz NULL`. Context IDs are validated in service; separate typed FK tables may replace polymorphic context if the workload grows.

Use explicit state `CHECK`s, numeric range checks, and FK indexes in each migration. App-level validation must ensure metric combinations make sense (for example, repetitions or duration) and that a referenced set belongs to the assignment's pinned revision.

```mermaid
erDiagram
  ACCOUNTS ||--o{ ORGANIZATION_MEMBERSHIPS : joins
  ORGANIZATIONS ||--o{ ORGANIZATION_MEMBERSHIPS : includes
  ACCOUNTS ||--o| PLATFORM_TRAINER_PROFILES : coaches_as
  ACCOUNTS ||--o| PERSONAL_FITNESS_PROFILES : owns
  ACCOUNTS ||--o{ COACHING_RELATIONSHIPS : client
  ACCOUNTS ||--o{ FITNESS_GOALS : owns
  FITNESS_GOALS ||--o{ GOAL_PROGRESS : tracks
  COACHING_RELATIONSHIPS ||--o{ WORKOUT_PLANS : authorizes
  WORKOUT_PLANS ||--o{ WORKOUT_PLAN_REVISIONS : versions
  WORKOUT_PLAN_REVISIONS ||--o{ WORKOUT_ASSIGNMENTS : schedules
  WORKOUT_ASSIGNMENTS ||--o| WORKOUT_LOGS : performed_as
  WORKOUT_LOGS ||--o{ PERFORMED_SETS : contains
  ACCOUNTS ||--o{ NUTRITION_PLANS : receives
  NUTRITION_PLANS ||--o{ NUTRITION_PLAN_REVISIONS : versions
  ACCOUNTS ||--o{ MEAL_LOGS : records
  MEAL_LOGS ||--o{ MEAL_ITEMS : contains
  ACCOUNTS ||--o{ BODY_MEASUREMENTS : records
  ACCOUNTS ||--o{ MEDIA_ASSETS : owns
  MEDIA_ASSETS ||--o| PROGRESS_PHOTOS : backs
```

## Consistency and history

Composite FK or transaction validation must ensure a workout assignment's client matches its plan and a performed set belongs to the pinned revision. Use database uniqueness for ordinal positions and one final log per assignment. `source_type + source_record_id + client_account_id` is unique for imported records when `source_record_id` exists. Application validation is still needed for intelligible errors. Consider PostgreSQL range exclusion constraints for overlapping active membership periods after checking V1 data; PostgreSQL supports exclusion constraints for overlap prevention ([PostgreSQL documentation](https://www.postgresql.org/docs/current/ddl-constraints.html#DDL-CONSTRAINTS-EXCLUSION)).

## Safe rollout

1. Add tables and nullable mapping columns in V2+, leaving V1 untouched.
2. Backfill one account per legacy user; never merge same-email users across organizations without verified ownership. Map `legacy_user_id` and preserve IDs in API responses. Map existing trainer profiles to account-owned platform profiles. Audit legacy active assignments for conflicts before adding the platform-wide active-client constraint. Existing active assignments remain administrative relationships only; they grant no access to new private fitness records until client acceptance.
3. Run dual-read or compatibility translation for existing endpoints; new fitness records use account IDs only.
4. Add constraints after data audit, switch authentication principal to account ID behind a controlled rollout, and keep old token handling for their one-hour lifetime.
5. Verify counts, cross-tenant isolation, rollback path, and backup restore before dropping legacy columns/tables in a later release.

H2 does not prove PostgreSQL partial indexes, exclusion constraints, or locking semantics. Run those migrations and concurrency tests against real PostgreSQL in CI.
