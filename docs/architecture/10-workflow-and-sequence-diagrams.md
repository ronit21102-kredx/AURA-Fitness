# End-to-end workflows and sequences

Every write is authenticated, validated, authorized, transactional within one database, and audited when it changes access or published guidance. `Account` is the client-owned principal; `Membership` is organization role; `Relationship` is coaching access.

1. **Trainer registration:** freelancer signs up for a global account, verifies email, logs in, and creates a platform trainer profile without an organization. A gym trainer uses the same account/profile and gains an organization membership by invitation. No client access exists until a coaching invitation is accepted.
2. **Client onboarding:** client creates/claims account and verifies email. They may use AURA independently, accept a direct freelancer invitation, or join an organization through invitation. Avoid automatic same-email legacy account merge.
3. **Fitness profile:** client adds optional height, experience, equipment and preferences; sensitive limitations are separately permissioned. Update retains audit metadata.
4. **Goals:** client or granted trainer defines measurable target/date. Progress entries append with source and date; goal status changes without deleting entries.
5. **Create/assign workout plan:** granted trainer builds from reusable exercises, publishes immutable revision, selects dates and pins revision. Invalid exercise/set or lost grant aborts the transaction.
6. **View daily workouts:** client queries date range in their timezone; result includes pinned revision, rest days, completed state, and no unrelated client's data.
7. **Log performance:** client submits actual sets against assigned workout; actuals are independent of prescribed targets. Retry key avoids duplicate logs; correction links an amendment.
8. **Trainer review:** current granted trainer sees pending logs, reads actual versus prescribed values, records contextual feedback and review status; relationship revocation blocks the read immediately.
9. **Assign nutrition:** granted trainer publishes target revision and effective dates; future changes create a new revision, while previous daily targets remain attributable.
10. **Log meals:** client records meal time, items, optional macros and photo. Unknown calories remain null; the plan is not mutated.
11. **Record measurements:** client inserts weight or circumference with source/date/unit; correction supersedes rather than overwrites.
12. **Upload progress photo:** client gets upload intent, uploads privately, finalizes after verification, then sees metadata; trainer downloads only with `photos:read` current grant.
13. **Review overall progress:** trainer dashboard queries active clients and derived adherence/measurement trends; client dashboard uses own records. Missing entries are not represented as zero performance.
14. **Modify a plan:** trainer publishes revision N+1; existing assignments/logs stay pinned to N. New assignments use N+1 after its effective date.
15. **End relationship:** client revokes or trainer/owner ends; state transition is audited, new prescriptions prohibited, trainer queries denied, client history preserved.

## Accept invitation

```mermaid
sequenceDiagram
  participant C as Client
  participant API as Coaching controller
  participant P as AccessPolicy
  participant S as CoachingService
  participant DB as PostgreSQL
  C->>API: POST /me/coaching-invitations/{id}/accept
  API->>P: require current account and invitation owner
  P->>DB: load current statuses
  P-->>API: allowed
  API->>S: accept(id, actor)
  S->>DB: lock invitation and client relationship key
  S->>DB: check trainer profile, optional gym memberships, capacity and active uniqueness
  alt valid
    S->>DB: set ACTIVE, accepted_at, scopes; insert audit
    S-->>API: accepted relationship
    API-->>C: 200
  else duplicate or stale
    S-->>API: domain conflict
    API-->>C: 409 ApiError
  end
```

## Publish, perform, review

```mermaid
sequenceDiagram
  participant T as Trainer
  participant C as Client
  participant API as API
  participant P as AccessPolicy
  participant W as Workout services
  participant DB as PostgreSQL
  T->>API: publish plan revision and dated assignment
  API->>P: require active workouts:write grant
  API->>W: validate and publish
  W->>DB: transaction: revision + targets + assignment
  C->>API: GET /me/workout-assignments?date=...
  API->>DB: owner-scoped query, pinned revision
  API-->>C: prescribed workout
  C->>API: POST actual log and sets
  API->>W: validate ownership and actual metrics
  W->>DB: transaction: log + sets + completion
  T->>API: GET client log and post feedback
  API->>P: recheck current workouts:read grant
  API->>DB: scoped log read and feedback insert
  API-->>T: review saved
```

## Photo access and revocation

```mermaid
sequenceDiagram
  participant T as Trainer
  participant API as Media API
  participant P as AccessPolicy
  participant DB as PostgreSQL
  participant O as Private object store
  T->>API: GET /clients/{id}/progress-photos/{photoId}/download
  API->>P: current photos:read grant?
  P->>DB: relationship, status, photo owner
  alt allowed
    API->>O: issue short-lived download URL
    API-->>T: 200 URL
  else revoked or absent
    API-->>T: 404/403 ApiError
  end
```
