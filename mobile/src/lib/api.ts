const apiOrigin = process.env.EXPO_PUBLIC_API_URL?.replace(/\/$/, '');

export function apiUrl(path: string) {
  if (!apiOrigin) throw new Error('Set EXPO_PUBLIC_API_URL in mobile/.env.local');
  return `${apiOrigin}/api/v1${path}`;
}

export class ApiError extends Error {
  constructor(public readonly status: number, message: string) {
    super(message);
    this.name = 'ApiError';
  }
}

export async function api<T>(path: string, options: RequestInit = {}, token?: string): Promise<T> {
  const headers = new Headers(options.headers);
  if (options.body && !headers.has('Content-Type')) headers.set('Content-Type', 'application/json');
  if (token) headers.set('Authorization', `Bearer ${token}`);

  const response = await fetch(apiUrl(path), { ...options, headers });
  const raw = response.status === 204 ? '' : await response.text();
  let body: unknown = null;
  if (raw) {
    try { body = JSON.parse(raw); } catch { body = raw; }
  }
  if (!response.ok) {
    const message = body && typeof body === 'object' && 'message' in body
      ? String(body.message) : `Request failed (${response.status})`;
    throw new ApiError(response.status, message);
  }
  return body as T;
}
