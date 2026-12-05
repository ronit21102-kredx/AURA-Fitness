import { readFile } from 'node:fs/promises';
import { fileURLToPath } from 'node:url';

const credentials = JSON.parse(await readFile(fileURLToPath(new URL('../.preview-accounts.json', import.meta.url)), 'utf8'));
const base = `${credentials.apiUrl.replace(/\/$/, '')}/api/v1`;
const kolkataDate = date => new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Kolkata', year: 'numeric', month: '2-digit', day: '2-digit' }).format(date);
const today = kolkataDate(new Date());
const later = kolkataDate(new Date(Date.now() + 14 * 86400000));

async function get(path, token) {
  const response = await fetch(`${base}${path}`, { headers: { Authorization: `Bearer ${token}` } });
  const result = await response.json();
  if (!response.ok) throw new Error(`${path}: ${response.status} ${result.message || ''}`);
  return result;
}
async function login(account) {
  const response = await fetch(`${base}/auth/account-login`, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(account) });
  if (!response.ok) throw new Error(`Login failed: ${response.status}`);
  return (await response.json()).accessToken;
}

const client = await login(credentials.client);
const trainer = await login(credentials.trainer);
const checks = [
  ['Client account', '/me', client],
  ['Today', `/me/dashboard?from=${today}&to=${today}`, client],
  ['Workouts', `/me/workout-assignments?from=${today}&to=${later}`, client],
  ['Nutrition plan', `/me/nutrition-assignments?date=${today}`, client],
  ['Meals', '/me/meal-logs?limit=30', client],
  ['Water', `/me/water-intakes?date=${today}`, client],
  ['Goals', '/me/goals', client],
  ['Measurements', '/me/measurements?limit=30', client],
  ['Photos', '/me/progress-photos', client],
  ['Coaching', '/me/coaching-relationships', client],
  ['Trainer profile', '/me/trainer-profile', trainer],
  ['Trainer dashboard', `/trainers/me/dashboard?from=${today}&to=${today}`, trainer],
  ['Trainer clients', '/me/coaching-relationships', trainer],
  ['Trainer reviews', '/trainers/me/pending-reviews', trainer],
];
for (const [label, path, token] of checks) {
  const result = await get(path, token);
  console.log(`${label}: ${Array.isArray(result) ? `${result.length} items` : 'OK'}`);
}
