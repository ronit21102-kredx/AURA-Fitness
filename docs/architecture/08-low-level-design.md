# Low-level design and execution rules

## Service boundaries

`AccountService` owns authentication identity; `PlatformTrainerProfileService` owns the account-level trainer capability; `OrganizationMembershipService` owns optional gym roles; `CoachingService` owns direct or gym invitations, acceptance, capacity, and relationship transitions; `AccessPolicy` owns current grant checks. `FitnessProfileService`, `GoalService`, `WorkoutCatalogService`, `WorkoutPlanService`, `WorkoutLogService`, `NutritionService`, `ProgressService`, and `FeedbackService` own their own repositories. `DashboardQueryService` performs read-only scoped projections. Controllers convert validated DTOs and delegate; they do not assemble multi-repository business transactions. Domain services share IDs and narrow read interfaces, not mutable JPA entities.

```mermaid
classDiagram
  class AccessPolicy {+requireSelf(accountId, clientId); +requireGrant(trainerId, clientId, scope)}
  class CoachingService {+invite(); +accept(); +revoke(); +end()}
  class WorkoutPlanService {+publishRevision(); +assignDate()}
  class WorkoutLogService {+submit(); +getHistory()}
  class NutritionService {+publishRevision(); +recordMeal()}
  class ProgressService {+recordMeasurement(); +finalizePhoto()}
  class DashboardQueryService {+trainerSummary(); +clientSummary()}
  CoachingService --> AccessPolicy
  WorkoutPlanService --> AccessPolicy
  WorkoutLogService --> AccessPolicy
  NutritionService --> AccessPolicy
  ProgressService --> AccessPolicy
  DashboardQueryService --> AccessPolicy
```

## Transactions and edge cases

- Signup/profile: account signup and verification are account transactions. Profile creation checks active account and uniqueness; it does not create an organization. Joining a gym later adds a membership referencing the same account and profile.
- Invite: one transaction loads the active trainer profile and account, checks organization memberships only when `organization_id` is present, locks the trainer capacity row and client relationship key, validates status and global active-relationship capacity, inserts `INVITED`, audits. Two concurrent invitations may exist, but only one can activate under the initial one-trainer policy.
- Accept: client-only transaction locks invitation/client key, checks invitation age and current accounts, checks gym memberships only for a gym invitation, checks trainer capacity and active uniqueness again, changes to `ACTIVE` and writes audit. A DB partial unique constraint closes races. Reject or revoke is idempotent for same actor/state where safe.
- Publish plan: trainer grant checked, draft validated (nonempty day, known exercises, valid metrics), next revision number allocated under plan lock, revision/day/exercise/set rows inserted in one transaction, then current revision pointer switched. Existing assignments keep their old revision.
- Assign date: verify relationship and plan client, pin published revision, validate local date/timezone, prevent duplicate active assignment by client/date under initial policy, insert once. A trainer ending the relationship stops new writes and reads, but existing client assignments remain visible to the client.
- Submit workout: client identity and assignment ownership checked; assignment/revision loaded; validate each actual set and referenced prescribed set, lock assignment/log uniqueness, insert log and sets atomically, mark assignment completed, audit. An offline retry with same key returns the saved response. A second different final submission returns 409; correction is a linked amendment, not overwrite.
- Record meal/measurement: self-only writes, normalize timestamps while retaining local day/timezone, validate numeric bounds, insert immutable observation and source. Never require a trainer or membership to record.
- Finalize photo: client-only, metadata row starts `PENDING_UPLOAD`; object inspection verifies type/size/checksum and ownership; transaction marks `READY` and creates photo metadata. Orphaned uploads expire via a later cleanup job. Every download rechecks account/grant and yields a short-lived URL.
- End/revoke relationship: lock relationship and transition to terminal state, audit, invalidate access by policy immediately (no token revocation required for record access). Retain historical plan/log links; former trainer's read returns 404/403 per API privacy policy.

## Error and observability rules

Use 400 for malformed/invalid content, 401 for absent/invalid auth, 403 for a known forbidden operation, 404 for inaccessible personal resources, 409 for state/version/uniqueness conflict, 413/415 for media violations. Map DB constraint errors to domain codes. Include request ID and actor ID in structured logs, but no photos, tokens, medical notes, meal text, or raw client measurements. Audit access-grant changes, plan publishing, and media access. Set server-side timeouts for external storage calls; keep database transactions free of network upload/download waits.
