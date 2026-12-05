# Expo mobile app integration plan

The source contract is [`openapi.json`](openapi.json), generated from the running
Spring application with:

```bash
mvn -Dtest=ExportOpenApiTests -DexportOpenApi=true test
```

It currently contains 88 paths and 109 operations, including the legacy gym
administration API. It describes routing and authentication accurately, but the
newer account-owned endpoints use `Map<String,Object>` and therefore publish
generic request and response object schemas. Their database-backed response
fields are currently `snake_case`, while request bodies are `camelCase`. Use
handwritten adapters for the first mobile slice; convert those controllers to
typed DTOs and normalize response casing before generating a complete client.

## Recommended app shape

The `mobile/` TypeScript Expo app is now present. Use Expo Router
for `(auth)`, `(client)`, and `(trainer)` screen groups, gluestack-ui for shared
UI components and tokens, and TanStack Query for API read/write state. Put API
calls and normalization in `src/lib/api`, and feature hooks in `src/features`.

```text
mobile/
  src/app/(auth)/          signup, verify, sign-in
  src/app/(client)/        today, journal, nutrition, progress, coach
  src/app/(trainer)/       clients, schedule, reviews, plans
  src/features/            screen-level data hooks and forms
  src/lib/api/             fetch wrapper, auth, request/response adapters
  src/components/ui/       gluestack components and app theme
```

The current gluestack v5 CLI supports Expo and offers UniWind for an Expo-only
app. Initialize it after creating the Expo project:

```bash
npx create-expo-app@latest mobile
cd mobile
npx gluestack-ui@latest init
npx expo install expo-secure-store expo-image-picker expo-file-system
npm install @tanstack/react-query
npx expo start
```

Set `EXPO_PUBLIC_API_URL=http://<computer-LAN-IP>:8000` in `mobile/.env.local`
for a physical phone on the same network. The phone's `localhost` is the phone,
not the backend machine. Use a hosted HTTPS origin for preview and production.
`EXPO_PUBLIC_` values are visible in the app bundle; put only the API origin
there, never the JWT secret, SMTP password, or database credentials.

## Auth and API transport

The new mobile app should use the global account endpoints. The legacy
organization-slug login is only for existing gym administration routes.

| Step | Endpoint | Mobile behavior |
| --- | --- | --- |
| Register | `POST /api/v1/auth/signup` | Collect email, password (12+ characters), display name. |
| Verify | `POST /api/v1/auth/verify-email` | Ask for the emailed UUID token; production signup does not return it. |
| Sign in | `POST /api/v1/auth/account-login` | Store `accessToken` and `expiresAt` using SecureStore. |
| Restore session | `GET /api/v1/me` | Check the stored token and route to the signed-in area. |
| Trainer setup | `POST /api/v1/me/trainer-profile` | Create a trainer profile before sending invitations. |
| Gym migration | `POST /api/v1/me/organization-memberships/link-legacy` | Optional one-time link for an existing organization user. |

All new protected requests use `Authorization: Bearer <accessToken>`. The
account JWT expires after one hour and there is no refresh-token endpoint yet.
For the first app slice, return to sign-in when it expires or on `401`. Add
refresh-token rotation before a long-lived production session. Keep the token
out of URLs and logs. Handle `403` as missing consent, `409` as a lifecycle or
duplicate conflict, and `429` as authentication throttling.

One request wrapper can start as:

```ts
const API_ORIGIN = process.env.EXPO_PUBLIC_API_URL!;

export async function api<T>(path: string, init: RequestInit = {}, token?: string): Promise<T> {
  const response = await fetch(`${API_ORIGIN}/api/v1${path}`, {
    ...init,
    headers: {
      ...(init.body ? { 'Content-Type': 'application/json' } : {}),
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...init.headers,
    },
  });
  if (response.status === 204) return undefined as T;
  const body = await response.json();
  if (!response.ok) throw { status: response.status, ...body };
  return body as T;
}
```

Use a separate binary-upload helper: the photo content `PUT` must send image
bytes with `Content-Type: image/jpeg`, `image/png`, or `image/webp`, not JSON or
multipart form data. The intent declares the exact byte size and MIME type.

## Feature-to-API map

| Client screen | Reads | Writes |
| --- | --- | --- |
| Today | `/me/dashboard?from=&to=`, `/me/workout-assignments?from=&to=`, `/me/nutrition-assignments?date=` | Workout submission through `/me/workout-assignments/{id}/logs` with `Idempotency-Key`. |
| Goals | `/me/goals`, `/me/goals/{id}/progress` | `POST /me/goals`, `PATCH /me/goals/{id}`, `POST /me/goals/{id}/progress`. |
| Journal | `/me/workout-logs`, `/me/meal-logs`, `/me/water-intakes?date=` | Meal and water records; append-only workout corrections. |
| Progress | `/me/measurements`, `/me/progress-photos` | Measurement, upload intent → binary PUT → finalize, delete photo. |
| Coach | `/me/coaching-invitations`, `/me/coaching-relationships` | Accept, reject, revoke, or end relationship. |

| Trainer screen | Reads | Writes |
| --- | --- | --- |
| Overview | `/trainers/me/dashboard?from=&to=`, `/me/coaching-relationships` | Direct or gym invitation. |
| Plans | `/exercises`, `/workout-templates/{id}`, `/workout-plans/{id}/revisions` | Exercises, templates, published workout plans and revisions, dated assignments. |
| Nutrition | `/nutrition-plans/{id}/revisions`, authorized client meal/water lists | Nutrition plans, revisions, date assignments. |
| Reviews | `/trainers/me/pending-reviews`, authorized client workout logs | Feedback and review. |
| Client progress | Authorized client profile, goals, measurements, photos | Goal edits where `goals:write` is granted. |

The client must accept a coaching invitation before trainer reads or writes.
Scopes such as `workouts:read`, `nutrition:read`, and `photos:read` determine
which screens can show data. A new trainer sees records from acceptance onward
unless the client also grants `history:read`. A revoked grant must immediately
remove trainer screens and invalidate their cached client data.

## Integration order

1. **Backend contract pass:** replace generic maps with typed DTOs on the new
   endpoints, publish camelCase responses and error schemas, add cursor
   pagination where lists may grow, and rerun the OpenAPI export. Add a session
   refresh endpoint and a usable client invitation flow that does not require
   manually sharing an account UUID.
2. **Foundation:** create Expo app, gluestack theme, API transport, SecureStore
   session, protected routes, query keys, and loading/error states. Verify
   signup → email verification → login → `/me` on both iOS and Android.
3. **Client journal:** Today, goals, workout assignment detail/logging, meals,
   water, measurements. Keep prescribed values and actual values visually
   separate. Use the server's ISO date and timezone fields.
4. **Coaching:** trainer profile, invitations, client acceptance/revocation,
   scoped client list, plan authoring, review queue, and trainer dashboard.
5. **Photos and release:** image selection, exact-size binary upload, finalize,
   authenticated download, deletion, device tests, API error tests, and EAS
   preview builds. Clear per-client query caches on revocation or account swap.

Do not queue offline meal/water/photo writes yet: those create routes lack
idempotency keys. Workout log submission supports `Idempotency-Key`; reuse the
same key for retries of the same assignment. The PostgreSQL CI migration gate,
SMTP delivery, private media volume, and HTTPS deployment should be verified
before a production mobile release.

## References

- Expo project creation: <https://docs.expo.dev/get-started/create-a-project/>
- Expo Router protected routes: <https://docs.expo.dev/router/advanced/protected/>
- Expo SecureStore: <https://docs.expo.dev/versions/latest/sdk/securestore/>
- Expo environment variables: <https://docs.expo.dev/guides/environment-variables/>
- gluestack-ui installation: <https://v5.gluestack.io/ui/docs/home/getting-started/installation>
- Expo image picker and file upload: <https://docs.expo.dev/versions/latest/sdk/imagepicker/>, <https://docs.expo.dev/versions/latest/sdk/filesystem/>
