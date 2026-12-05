# AURA Fitness mobile app: Expo setup

This is the step by step setup for the TypeScript mobile app in `mobile/`.
The repository now includes working navigation, account sign in, secure session,
API client, and a live Today screen. The code blocks below also show how to
recreate and extend that foundation; the files under `mobile/src` are the
current implementation. Use the account API for this app, not the
older organization slug login. See [mobile-app-plan.md](mobile-app-plan.md) for
the full screen and endpoint roadmap and [openapi.json](openapi.json) for the
current server contract.

## 1. Prepare the backend and development machine

Install Node.js LTS, npm, Expo Go on a phone (or an Android emulator / iOS
Simulator), Java 17+, Maven 3.9+, and Docker. From the repository root:

```bash
docker compose up -d
export JWT_SECRET="$(openssl rand -base64 32)"
export AURA_VERIFICATION_INLINE=true # local development only
mvn spring-boot:run
```

Keep `JWT_SECRET` the same across backend restarts or existing sessions will
become invalid. Check `http://localhost:8000/health` in a browser or with curl.
For real email verification, configure SMTP instead of enabling the inline
token. The backend signup password must contain at least 12 characters.

## 2. Create the Expo project

The `mobile/` app has already been created. To install its dependencies, run
`cd mobile && npm install`. To recreate it from scratch in another checkout,
run this in the repository root and choose SDK 58 if prompted:

```bash
npx create-expo-app@latest mobile --template default
cd mobile
```

The default template already includes TypeScript, Expo Router, and the native
navigation dependencies. Keep its generated `package.json`, `app.json`,
`tsconfig.json`, and assets. The examples below use `src/app`; remove the
template's sample routes and components first. If the generated app uses a
root `app/` directory, move its routes into `src/app/` before adding the files
below. Have only one app route directory.

Install the foundation dependencies from `mobile/`:

```bash
npx expo install expo-secure-store react-native-safe-area-context @tanstack/react-query
```

`expo install` chooses versions compatible with the selected Expo SDK. The
default template already provides `expo-router`; check `package.json` before
adding it again. Use `npx expo install expo-router` only if starting from a
different template without Router. No separate React Navigation installation is
needed for this Router setup.

| Module | Why AURA uses it | Import |
| --- | --- | --- |
| `expo-router` | Stack, tabs, links, redirects | `import { Stack, Tabs, Link, Redirect } from 'expo-router'` |
| `expo-secure-store` | Store the account JWT on iOS/Android | `import * as SecureStore from 'expo-secure-store'` |
| `@tanstack/react-query` | Cache API reads and manage loading/errors | `import { QueryClient, QueryClientProvider, useQuery } from '@tanstack/react-query'` |
| `react-native-safe-area-context` | Keep content clear of notches and bars | `import { SafeAreaView } from 'react-native-safe-area-context'` |
| `react-native` | Text, views, buttons, inputs | `import { View, Text, TextInput, Pressable } from 'react-native'` |

Add feature modules when their screens are built:

```bash
npx expo install expo-image-picker expo-file-system expo-image
```

Use `expo-image-picker` to select progress photos, `expo-file-system` to read
the selected bytes for AURA's authenticated binary upload, and `expo-image` to
render images. These are **not** required for the first sign in / Today slice.
Do not add camera, location, notifications, or payments until a feature needs
them. Native module or config plugin changes may require a fresh development
build; restarting Metro alone may not install new native code.

## 3. Point the app at the backend

Create `mobile/.env.local` (and ensure `.env*.local` is in `mobile/.gitignore`):

```dotenv
EXPO_PUBLIC_API_URL=http://192.168.1.50:8000
```

Replace the sample IP with your computer's LAN address when using a phone on
the same Wi-Fi. For an Android emulator, use `http://10.0.2.2:8000`; for an
iOS Simulator, `http://localhost:8000` normally works. The phone's `localhost`
points to the phone. Test `http://<computer-LAN-IP>:8000/health` from the phone
browser first, and check the computer firewall if it does not load. Use HTTPS
for staging and production. `EXPO_PUBLIC_` values are embedded in the app:
never place `JWT_SECRET`, database passwords, or SMTP credentials there.

## 4. Create the navigation and source tree

Create this tree under `mobile/`:

```text
src/
  app/
    _layout.tsx
    index.tsx
    (auth)/
      sign-in.tsx
      sign-up.tsx
      verify-email.tsx
    (app)/
      _layout.tsx
      today.tsx
      journal.tsx
      profile.tsx
  lib/
    api.ts
    session.tsx
```

Folders in parentheses organize routes but do not appear in URLs. The root
Stack protects the signed-in tab group; the group layout creates the bottom
tabs. `router.replace('/today')` can change screens without leaving a sign in
page in navigation history. The server still enforces authorization on every
request; route protection is only a UI behavior.

### `src/lib/api.ts`

```ts
const origin = process.env.EXPO_PUBLIC_API_URL;

export class ApiError extends Error {
  constructor(public status: number, message: string) {
    super(message);
  }
}

export async function api<T>(
  path: string,
  options: RequestInit = {},
  token?: string,
): Promise<T> {
  if (!origin) throw new Error('Set EXPO_PUBLIC_API_URL in mobile/.env.local');
  const headers = new Headers(options.headers);
  if (options.body && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }
  if (token) headers.set('Authorization', `Bearer ${token}`);

  const response = await fetch(`${origin}/api/v1${path}`, { ...options, headers });
  if (response.status === 204) return undefined as T;
  const raw = await response.text();
  const body = raw ? JSON.parse(raw) : null;
  if (!response.ok) {
    throw new ApiError(response.status, body?.message ?? `HTTP ${response.status}`);
  }
  return body as T;
}
```

This helper is for JSON requests. Pass `JSON.stringify(data)` as `body`. Use a
separate helper for photo bytes; the media `PUT` requires the exact JPEG, PNG,
or WebP bytes and matching `Content-Type`, not JSON or multipart data.

### `src/lib/session.tsx`

```tsx
import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import * as SecureStore from 'expo-secure-store';
import { api, ApiError } from './api';

const key = 'aura.account.session';
type Login = { accessToken: string; expiresAt: string; tokenType: string };
type Account = { id: string; email: string; display_name: string; status: string };
type Session = { token: string | null; account: Account | null; loading: boolean;
  signIn: (email: string, password: string) => Promise<void>;
  signOut: () => Promise<void> };
const Context = createContext<Session | null>(null);

export function SessionProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient();
  const [token, setToken] = useState<string | null>(null);
  const [account, setAccount] = useState<Account | null>(null);
  const [loading, setLoading] = useState(true);

  const signOut = useCallback(async () => {
    await SecureStore.deleteItemAsync(key);
    queryClient.clear();
    setToken(null);
    setAccount(null);
  }, [queryClient]);

  useEffect(() => {
    (async () => {
      try {
        const saved = await SecureStore.getItemAsync(key);
        if (!saved) return;
        const session = JSON.parse(saved) as Login;
        if (Date.parse(session.expiresAt) <= Date.now()) {
          await SecureStore.deleteItemAsync(key);
          return;
        }
        const me = await api<Account>('/me', {}, session.accessToken);
        setToken(session.accessToken);
        setAccount(me);
      } catch (error) {
        if (error instanceof ApiError && error.status !== 401) {
          console.warn('Could not restore session', error.message);
        }
        await SecureStore.deleteItemAsync(key);
      } finally {
        setLoading(false);
      }
    })();
  }, []);

  async function signIn(email: string, password: string) {
    const login = await api<Login>('/auth/account-login', {
      method: 'POST', body: JSON.stringify({ email, password }),
    });
    const me = await api<Account>('/me', {}, login.accessToken);
    await SecureStore.setItemAsync(key, JSON.stringify(login));
    setToken(login.accessToken);
    setAccount(me);
  }

  return <Context.Provider value={{ token, account, loading, signIn, signOut }}>
    {children}
  </Context.Provider>;
}

export function useSession() {
  const value = useContext(Context);
  if (!value) throw new Error('SessionProvider is missing');
  return value;
}
```

The current `/me` response uses `display_name` even though requests such as
signup use `displayName`. Normalize response fields in API adapters as screens
grow. The account token expires after one hour; there is no refresh endpoint.
On a `401` or expiry, clear the session and show sign in again.

### `src/app/_layout.tsx` and `src/app/index.tsx`

```tsx
// src/app/_layout.tsx
import { Stack } from 'expo-router';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { ActivityIndicator } from 'react-native';
import { SessionProvider, useSession } from '../lib/session';

const queryClient = new QueryClient();

function Routes() {
  const { token, loading } = useSession();
  if (loading) return <ActivityIndicator style={{ flex: 1 }} />;
  return <Stack screenOptions={{ headerShown: false }}>
    <Stack.Screen name="index" />
    <Stack.Protected guard={!token}>
      <Stack.Screen name="(auth)" />
    </Stack.Protected>
    <Stack.Protected guard={!!token}>
      <Stack.Screen name="(app)" />
    </Stack.Protected>
  </Stack>;
}

export default function RootLayout() {
  return <QueryClientProvider client={queryClient}>
    <SessionProvider><Routes /></SessionProvider>
  </QueryClientProvider>;
}
```

```tsx
// src/app/index.tsx
import { Redirect } from 'expo-router';
import { useSession } from '../lib/session';

export default function Index() {
  const { token } = useSession();
  return <Redirect href={token ? '/today' : '/sign-in'} />;
}
```

This example follows the current default Expo template and its Router API.
If you choose an older Expo SDK, check that version's authentication guide
before copying this layout unchanged.

### `src/app/(app)/_layout.tsx`

```tsx
import { Tabs } from 'expo-router';

export default function AppTabs() {
  return <Tabs>
    <Tabs.Screen name="today" options={{ title: 'Today' }} />
    <Tabs.Screen name="journal" options={{ title: 'Journal' }} />
    <Tabs.Screen name="profile" options={{ title: 'Profile' }} />
  </Tabs>;
}
```

The three route files must exist or the tab layout will refer to missing
screens. To start, make `journal.tsx` a simple placeholder:

```tsx
import { Text, View } from 'react-native';
export default function Journal() {
  return <View style={{ flex: 1, justifyContent: 'center', alignItems: 'center' }}>
    <Text>Journal</Text>
  </View>;
}
```

### `src/app/(auth)/sign-in.tsx`

```tsx
import { useState } from 'react';
import { Link } from 'expo-router';
import { Button, Text, TextInput, View } from 'react-native';
import { useSession } from '../../lib/session';

export default function SignIn() {
  const { signIn } = useSession();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  async function submit() {
    setBusy(true); setError('');
    try { await signIn(email.trim(), password); }
    catch (e) { setError(e instanceof Error ? e.message : 'Sign in failed'); }
    finally { setBusy(false); }
  }
  return <View style={{ flex: 1, justifyContent: 'center', padding: 24, gap: 12 }}>
    <Text style={{ fontSize: 28, fontWeight: 'bold' }}>AURA Fitness</Text>
    <TextInput placeholder="Email" autoCapitalize="none" keyboardType="email-address"
      value={email} onChangeText={setEmail} style={{ padding: 12, borderWidth: 1 }} />
    <TextInput placeholder="Password" secureTextEntry value={password}
      onChangeText={setPassword} style={{ padding: 12, borderWidth: 1 }} />
    {error ? <Text style={{ color: 'red' }}>{error}</Text> : null}
    <Button title={busy ? 'Signing in…' : 'Sign in'} disabled={busy} onPress={submit} />
    <Link href="/sign-up">Create account</Link>
    <Link href="/verify-email">Verify email</Link>
  </View>;
}
```

### `src/app/(auth)/sign-up.tsx` and `verify-email.tsx`

```tsx
// src/app/(auth)/sign-up.tsx
import { useState } from 'react';
import { Link, router } from 'expo-router';
import { Button, Text, TextInput, View } from 'react-native';
import { api } from '../../lib/api';

export default function SignUp() {
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [displayName, setDisplayName] = useState('');
  const [message, setMessage] = useState('');
  const [busy, setBusy] = useState(false);
  async function submit() {
    setBusy(true); setMessage('');
    try {
      const result = await api<{ verificationToken?: string }>('/auth/signup', {
        method: 'POST', body: JSON.stringify({ email: email.trim(), password, displayName }),
      });
      if (result.verificationToken) {
        setMessage(`Local verification token: ${result.verificationToken}`);
      } else {
        router.replace('/verify-email');
      }
    } catch (e) { setMessage(e instanceof Error ? e.message : 'Signup failed'); }
    finally { setBusy(false); }
  }
  return <View style={{ flex: 1, justifyContent: 'center', padding: 24, gap: 12 }}>
    <Text style={{ fontSize: 24 }}>Create account</Text>
    <TextInput placeholder="Name" value={displayName} onChangeText={setDisplayName}
      style={{ padding: 12, borderWidth: 1 }} />
    <TextInput placeholder="Email" autoCapitalize="none" keyboardType="email-address"
      value={email} onChangeText={setEmail} style={{ padding: 12, borderWidth: 1 }} />
    <TextInput placeholder="Password (12+ characters)" secureTextEntry
      value={password} onChangeText={setPassword} style={{ padding: 12, borderWidth: 1 }} />
    {message ? <Text>{message}</Text> : null}
    <Button title="Sign up" disabled={busy} onPress={submit} />
    <Link href="/verify-email">Continue to verification</Link>
  </View>;
}
```

```tsx
// src/app/(auth)/verify-email.tsx
import { useState } from 'react';
import { router } from 'expo-router';
import { Button, Text, TextInput, View } from 'react-native';
import { api } from '../../lib/api';

export default function VerifyEmail() {
  const [verificationToken, setVerificationToken] = useState('');
  const [message, setMessage] = useState('');
  const [busy, setBusy] = useState(false);
  async function submit() {
    setBusy(true); setMessage('');
    try {
      await api('/auth/verify-email', {
        method: 'POST', body: JSON.stringify({ token: verificationToken.trim() }),
      });
      router.replace('/sign-in');
    } catch (e) { setMessage(e instanceof Error ? e.message : 'Verification failed'); }
    finally { setBusy(false); }
  }
  return <View style={{ flex: 1, justifyContent: 'center', padding: 24, gap: 12 }}>
    <Text style={{ fontSize: 24 }}>Verify email</Text>
    <TextInput placeholder="Email verification token" value={verificationToken}
      onChangeText={setVerificationToken} autoCapitalize="none"
      style={{ padding: 12, borderWidth: 1 }} />
    {message ? <Text>{message}</Text> : null}
    <Button title="Verify" disabled={busy} onPress={submit} />
  </View>;
}
```

For local development, copy the token shown after signup into the verification
screen. With SMTP enabled, use the token sent by email. The app should never
display or log verification tokens in a production build.

### `src/app/(app)/today.tsx` and `profile.tsx`

```tsx
// src/app/(app)/today.tsx
import { useEffect } from 'react';
import { useQuery } from '@tanstack/react-query';
import { ActivityIndicator, Button, Text, View } from 'react-native';
import { api, ApiError } from '../../lib/api';
import { useSession } from '../../lib/session';

type Dashboard = { scheduledWorkouts: number; completedWorkouts: number;
  mealLogs: number; waterMl: number; measurements: number };
const today = () => new Date().toISOString().slice(0, 10);

export default function Today() {
  const { token, account, signOut } = useSession();
  const date = today();
  const { data, error, isPending, refetch } = useQuery({
    queryKey: ['dashboard', account?.id, date],
    queryFn: () => api<Dashboard>(`/me/dashboard?from=${date}&to=${date}`, {}, token!),
    enabled: !!token,
    retry: (failures, error) => !(error instanceof ApiError && error.status === 401)
      && failures < 2,
  });
  useEffect(() => { if (error instanceof ApiError && error.status === 401) void signOut(); },
    [error, signOut]);
  return <View style={{ flex: 1, padding: 24, gap: 12 }}>
    <Text style={{ fontSize: 24 }}>Today</Text>
    <Text>Welcome, {account?.display_name}</Text>
    {isPending ? <ActivityIndicator /> : error ? <>
      <Text>{error.message}</Text><Button title="Try again" onPress={() => void refetch()} />
    </> : <>
      <Text>Scheduled workouts: {data?.scheduledWorkouts}</Text>
      <Text>Completed workouts: {data?.completedWorkouts}</Text>
      <Text>Meals logged: {data?.mealLogs}</Text>
      <Text>Water: {data?.waterMl} ml</Text>
    </>}
  </View>;
}
```

```tsx
// src/app/(app)/profile.tsx
import { Button, Text, View } from 'react-native';
import { useSession } from '../../lib/session';

export default function Profile() {
  const { account, signOut } = useSession();
  return <View style={{ flex: 1, padding: 24, gap: 12 }}>
    <Text style={{ fontSize: 24 }}>Profile</Text>
    <Text>{account?.display_name}</Text><Text>{account?.email}</Text>
    <Button title="Sign out" onPress={() => void signOut()} />
  </View>;
}
```

`toISOString()` uses UTC. For date-sensitive journal features, replace this
starter date helper with the account's intended local date / timezone policy.
The first dashboard read proves that navigation, session, API URL, JWT header,
and server connectivity are working together.

## 5. Run and check the app

From `mobile/`:

```bash
npx expo start
```

Scan the QR code with Expo Go, or press `a` for Android emulator / `i` for iOS
Simulator. Then check these flows in order:

1. Sign up with an email, display name, and password of at least 12 characters.
2. Verify the token and sign in. The app should open **Today**.
3. Today should show real dashboard counts from `GET /api/v1/me/dashboard`.
4. Close and reopen the app. The saved token should restore the session.
5. Sign out, then confirm that Today is inaccessible until sign in.

Run `npx expo-doctor` if dependencies fail to resolve. If API calls fail, check
the backend health URL from the device, `EXPO_PUBLIC_API_URL`, and the phone's
network. A `401` means the token is missing, invalid, or expired; `403` means
the account lacks permission for that server operation. An unverified account
cannot sign in. Expo Go is suitable for this initial flow; use a development
build when adding native functionality that Expo Go does not include.

## 6. Build the remaining AURA features

After the foundation passes, implement feature screens in this order:

1. Client journal: goals, workout assignments and logs, meals, water, and measurements.
2. Trainer profile, invitation/acceptance, consent-scoped client list, plans, and reviews.
3. Progress photos: image pick, upload intent, binary `PUT`, finalize, authorized display.
4. Better form validation, loading/error states, query invalidation, and app design tokens.
5. EAS preview builds, device testing, then store release.

For the photo flow, the backend accepts `POST /me/media/upload-intents`, binary
`PUT /me/media/{id}/content`, and `POST /me/media/{id}/finalize`. Read the
exact request fields in [openapi.json](openapi.json) and the implementation in
`ProgressController` before coding it. Do not copy the JSON `api` helper for
the binary request.

The current backend has **no refresh-token endpoint**. A long-lived production
session needs a backend refresh flow; until then, return users to sign in on
expiry. Also, account-owned endpoints currently have generic OpenAPI schemas
and some snake_case responses, so use explicit response types/adapters until
the server contract is normalized. Never expose trainer data without the
server's active consent grant. Clear account-specific query caches when users
sign out or switch accounts.

For distributable preview builds, configure a unique Android package and iOS
bundle identifier in `app.json`, install `expo-dev-client`, and follow the
[EAS build setup](https://docs.expo.dev/build/setup/). Point preview builds at
an HTTPS backend reachable outside your LAN.

## Official references

- [Create an Expo project](https://docs.expo.dev/get-started/create-a-project/)
- [Expo Router route layout](https://docs.expo.dev/router/basics/core-concepts/)
- [Expo Router protected routes](https://docs.expo.dev/router/advanced/protected/)
- [Expo Router tabs](https://docs.expo.dev/router/advanced/tabs/)
- [Expo environment variables](https://docs.expo.dev/guides/environment-variables/)
- [Expo SecureStore](https://docs.expo.dev/versions/latest/sdk/securestore/)
- [TanStack Query for React Native](https://tanstack.com/query/latest/docs/framework/react/react-native)
- [Expo ImagePicker](https://docs.expo.dev/versions/latest/sdk/imagepicker/)
- [Expo FileSystem](https://docs.expo.dev/versions/latest/sdk/filesystem/)
