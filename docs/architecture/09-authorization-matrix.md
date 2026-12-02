# Authorization matrix

Organization roles are not blanket personal-data grants. A freelancer's trainer capability comes from an active platform trainer profile; a gym trainer also needs active gym membership for gym operations. `Self` means the account that owns the client history. `Trainer` means a current, accepted coaching relationship with the named scope. Every permission checks account status, applicable membership status, and resource ownership. All paths below imply authenticated access.

| Resource/action | Owner | Trainer | Client/self |
| --- | --- | --- | --- |
| Organization settings, members, membership plans/payments | Manage own organization | View own membership only | View own membership only |
| Platform trainer profile | No implicit access | Create/read/update own, gym membership optional | None unless client also has trainer profile |
| Invite/assign trainer to client | Initiate for own organization | Direct invite with active trainer profile; gym invite also needs gym membership | Accept/reject/revoke own invitation |
| Coaching relationship history | Organization metadata only | Own relationships | Own relationships |
| Client fitness profile | No implicit access | Read with `profile:read` | Read/write own |
| Goals and progress | No implicit access | Read/write with `goals:read/write` | Read/write own |
| Exercise library | Manage organization catalog | Read/create organization exercises | Read published exercises |
| Workout template | No implicit access | Own templates | None |
| Prescribed workout plan/assignment | No implicit access | Write/read with `workouts:write/read` | Read own published assignments |
| Actual workout log | No implicit access | Read/review with `workouts:read`/`feedback:write` | Create/read own |
| Nutrition prescription | No implicit access | Write/read with `nutrition:write/read` | Read own published plan |
| Meal log | No implicit access | Read with `nutrition:read` | Create/read own |
| Measurements/progress photos | No implicit access | Read with `progress:read`/`photos:read` | Create/read own |
| Contextual feedback | No implicit access | Write on authorized context | Reply/read own context |
| Dashboard | Aggregate organization counts without private detail | Scoped active clients only | Own history only |

Organization owner access to coaching metadata is for administration, not detailed fitness records. If a gym needs clinical/safety access, that requires a separate explicit client grant and auditable purpose.

## Transition behavior

- Relationship ends or client revokes: trainer loses all future access to the client's personal record immediately; client retains logs and published plans. Existing feedback remains in history for the client. Trainer may see only their own administrative relationship metadata.
- Client changes trainers: new trainer sees only scopes explicitly granted. Historical records are visible only if the client consents to historical scope; default should be current-forward access. Plan authorship remains attributed to former trainer, but former trainer cannot continue reading personal activity.
- Trainer suspended: current JWT no longer authorizes organization actions; grants cannot be exercised. Do not silently delete relationship history. Reactivation does not automatically restore revoked grants.
- Client suspended: organization-scoped APIs are denied. Whether personal `/me` export remains available is a policy/legal question; design supports a separate account-level path so gym suspension need not erase personal history.
- Client leaves organization: organization membership becomes inactive; coaching relationship for that organization ends/revokes. Personal records remain tied to account. Organization retains only the minimum billing/admin records required by policy.
- Freelancer joins or leaves a gym: the platform trainer profile persists. Direct client relationships are unaffected. Gym-mediated relationships end or pause according to that gym membership's status and the client's grant; none are silently converted into direct relationships.

## Enforcement points

Check at controller boundary for actor identity and again inside application service before writes. Repository queries must include the client account ID and allowed relationship ID where applicable. Media downloads are authorized per request. Never infer authority solely from a JWT role claim; Spring Security's request filter handles authentication, while domain policy handles resource authorization ([Spring Security reference](https://docs.spring.io/spring-security/reference/6.5/servlet/authorization/authorize-http-requests.html)).
