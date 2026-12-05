import { randomBytes, randomUUID } from 'node:crypto';
import { writeFile } from 'node:fs/promises';
import { fileURLToPath } from 'node:url';

const origin = process.env.API_URL || 'http://localhost:8000';
const base = `${origin.replace(/\/$/, '')}/api/v1`;
const day = new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Kolkata', year: 'numeric', month: '2-digit', day: '2-digit' }).format(new Date());
const suffix = randomUUID().slice(0, 8);
const password = randomBytes(24).toString('base64url');

async function call(path, method = 'GET', body, token, headers = {}) {
  const response = await fetch(`${base}${path}`, {
    method,
    headers: { ...(body ? { 'Content-Type': 'application/json' } : {}), ...(token ? { Authorization: `Bearer ${token}` } : {}), ...headers },
    body: body ? JSON.stringify(body) : undefined,
  });
  const raw = await response.text();
  const result = raw ? JSON.parse(raw) : null;
  if (!response.ok) throw new Error(`${method} ${path}: ${response.status} ${result?.message || raw}`);
  return result;
}

async function account(role) {
  const email = `preview-${role}-${suffix}@example.test`;
  const displayName = role === 'trainer' ? 'Preview Trainer' : 'Preview Client';
  const signup = await call('/auth/signup', 'POST', { email, password, displayName });
  if (!signup.verificationToken) throw new Error('Start the API with AURA_VERIFICATION_INLINE=true for local preview seeding.');
  await call('/auth/verify-email', 'POST', { token: signup.verificationToken });
  const login = await call('/auth/account-login', 'POST', { email, password });
  const me = await call('/me', 'GET', undefined, login.accessToken);
  return { email, token: login.accessToken, id: me.id };
}

const trainer = await account('trainer');
const client = await account('client');
await call('/me/trainer-profile', 'POST', { capacity: 10, bio: 'Strength and sustainable habits' }, trainer.token);
const relation = await call('/me/coaching-invitations', 'POST', {
  clientEmail: client.email,
  scopes: ['profile:read', 'goals:read', 'workouts:read', 'workouts:write', 'nutrition:read', 'nutrition:write', 'progress:read', 'photos:read', 'feedback:write'],
}, trainer.token);
await call(`/me/coaching-invitations/${relation.id}/accept`, 'POST', {}, client.token);

const exercise = await call('/me/exercises', 'POST', { name: 'Goblet squat', movementType: 'STRENGTH', instructions: 'Keep your chest tall and move with control.' }, trainer.token);
const plan = await call(`/clients/${client.id}/workout-plans`, 'POST', {
  relationshipId: relation.id, name: 'Full body strength',
  days: [{ name: 'Strength day', exercises: [{ exerciseId: exercise.id, name: exercise.name, sets: [{ reps: 10 }, { reps: 10 }] }] }],
}, trainer.token);
const revisions = await call(`/workout-plans/${plan.id}/revisions`, 'GET', undefined, trainer.token);
const days = JSON.parse(revisions[0].content_json);
await call(`/workout-plans/${plan.id}/assignments`, 'POST', {
  revisionId: plan.current_revision_id, workoutDayId: days[0].id, scheduledOn: day, timezoneId: 'Asia/Kolkata',
}, trainer.token);

const nutrition = await call(`/clients/${client.id}/nutrition-plans`, 'POST', {
  relationshipId: relation.id, name: 'Balanced day', dailyKcal: 2200, proteinG: 130, waterMl: 2500,
}, trainer.token);
await call(`/nutrition-plans/${nutrition.id}/assignments`, 'POST', { revisionId: nutrition.current_revision_id, startsOn: day }, trainer.token);
await call('/me/meal-logs', 'POST', { eatenAt: new Date().toISOString(), timezoneId: 'Asia/Kolkata', mealType: 'BREAKFAST', items: [{ name: 'Oats and fruit', kcal: 350 }] }, client.token);
await call('/me/water-intakes', 'POST', { consumedAt: new Date().toISOString(), timezoneId: 'Asia/Kolkata', volumeMl: 500 }, client.token);
await call('/me/measurements', 'POST', { measuredOn: day, type: 'WEIGHT', value: 72.5, unit: 'kg' }, client.token);
await call('/me/goals', 'POST', { type: 'WORKOUTS', unit: 'count', targetValue: 12, startsOn: day }, client.token);

const credentials = { apiUrl: origin, trainer: { email: trainer.email, password }, client: { email: client.email, password } };
const output = fileURLToPath(new URL('../.preview-accounts.json', import.meta.url));
await writeFile(output, JSON.stringify(credentials, null, 2), { mode: 0o600 });
console.log(`Preview data is ready. Credentials saved to ${output}`);
