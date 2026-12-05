# AURA Fitness mobile

Expo SDK 58 app connected to the account JWT API in this repository.

The UI uses gluestack-ui v5 with UniWind and an editorial neutral theme. Shared screen,
form, and action components live in `src/components/aura.tsx`. The five main
tabs cover Today, workouts, nutrition journal, progress, and coaching. The
trainer workspace supports client invitations, exercises, workout and
nutrition assignments, and workout reviews. All these screens use the account
API; progress photos upload to and download from the backend media API.
Web previews keep the account token in memory for that tab; iOS and Android
continue to persist it with SecureStore.

## Run locally

1. Use Node.js 22.13+ in the Node 22 line, or 24.3+ in the Node 24 line
   (Node 25 is outside React Native's supported engine range). Run
   `npm install` in this directory.
2. Start the Spring Boot backend from the repository root using the instructions
   in the root README. Set a stable `JWT_SECRET`. For local signup without SMTP,
   set `AURA_VERIFICATION_INLINE=true` on the backend.
3. Copy `.env.example` to `.env.local`, then set `EXPO_PUBLIC_API_URL` for your
   simulator or phone. A physical phone needs the computer's LAN IP and access
   to port 8000. The URL is public app configuration; never put the JWT signing
   secret in the mobile environment.
4. Run `npx expo start --lan` and open the displayed `exp://` URL in Expo Go
   on a phone on the same Wi-Fi network. The backend must also be reachable
   from the phone at the `EXPO_PUBLIC_API_URL` address.

For a populated local preview, start the backend with
`AURA_VERIFICATION_INLINE=true`, then run `npm run seed:preview`. The script
creates a synthetic client and trainer, a coaching relationship, plans, an
assigned workout, and journal and progress entries. Their credentials are
written to the ignored `.preview-accounts.json` file. Run
`npm run smoke:preview` to check the main API reads with those accounts.

To skip account forms in a local Expo Go session, set these backend variables
to the emails in `.preview-accounts.json`, then restart the backend:

```bash
AURA_DEMO_ENABLED=true
AURA_DEMO_CLIENT_EMAIL=<seeded client email>
AURA_DEMO_TRAINER_EMAIL=<seeded trainer email>
```

The sign-in screen then offers **Preview as client** and **Preview as trainer**.
Demo access is disabled by default on the backend and the buttons appear only
in development builds. Keep this feature off on any public API deployment.

Sign up, verify the token, and sign in. The backend returns a one-hour account
JWT from `POST /api/v1/auth/account-login`. The app stores it in SecureStore,
sends it as `Authorization: Bearer <token>` on protected requests, checks `/me`
when restoring a session, and clears it on sign out, expiry, or a 401 response.
The Today tab uses the protected `/me/dashboard` endpoint. The app uses the
phone's local timezone for new entries; the sample data uses Asia/Kolkata.

The backend has no refresh-token endpoint. After an hour, sign in again. The
older `/auth/login` endpoint is for organization users and is not used here.

Run `npx tsc --noEmit`, `npx expo lint`, and `npx expo export --platform all`
to check mobile code and both native bundles. The full setup
and feature roadmap are in [docs/expo-setup.md](../docs/expo-setup.md) and
[docs/mobile-app-plan.md](../docs/mobile-app-plan.md).
