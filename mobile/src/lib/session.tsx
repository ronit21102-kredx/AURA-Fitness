import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import * as SecureStore from 'expo-secure-store';
import { Platform } from 'react-native';
import { api, ApiError } from './api';

const sessionKey = 'aura.account.session';
type LoginResponse = { accessToken: string; tokenType: string; expiresAt: string };
export type Account = { id: string; email: string; display_name: string; status: string };
type SessionContextValue = {
  token: string | null;
  account: Account | null;
  loading: boolean;
  signIn: (email: string, password: string) => Promise<void>;
  signInDemo: (role: 'client' | 'trainer') => Promise<void>;
  signOut: () => Promise<void>;
  request: <T>(path: string, options?: RequestInit) => Promise<T>;
};
const SessionContext = createContext<SessionContextValue | null>(null);

export function SessionProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient();
  const [token, setToken] = useState<string | null>(null);
  const [expiresAt, setExpiresAt] = useState<string | null>(null);
  const [account, setAccount] = useState<Account | null>(null);
  const [loading, setLoading] = useState(true);

  const signOut = useCallback(async () => {
    setToken(null);
    setExpiresAt(null);
    setAccount(null);
    queryClient.clear();
    if (Platform.OS !== 'web') await SecureStore.deleteItemAsync(sessionKey);
  }, [queryClient]);

  useEffect(() => {
    let active = true;
    async function restore() {
      try {
        if (Platform.OS === 'web') return;
        const stored = await SecureStore.getItemAsync(sessionKey);
        if (!stored) return;
        const saved = JSON.parse(stored) as LoginResponse;
        if (!saved.accessToken || !saved.expiresAt || Date.parse(saved.expiresAt) <= Date.now()) {
          await SecureStore.deleteItemAsync(sessionKey);
          return;
        }
        const me = await api<Account>('/me', {}, saved.accessToken);
        if (active) {
          setToken(saved.accessToken);
          setExpiresAt(saved.expiresAt);
          setAccount(me);
        }
      } catch {
        if (Platform.OS !== 'web') await SecureStore.deleteItemAsync(sessionKey);
      } finally {
        if (active) setLoading(false);
      }
    }
    void restore();
    return () => { active = false; };
  }, []);

  useEffect(() => {
    if (!expiresAt) return;
    const remaining = Date.parse(expiresAt) - Date.now();
    const timer = setTimeout(() => void signOut(), Math.max(0, remaining));
    return () => clearTimeout(timer);
  }, [expiresAt, signOut]);

  const establishSession = useCallback(async (login: LoginResponse) => {
    const me = await api<Account>('/me', {}, login.accessToken);
    if (Platform.OS !== 'web') await SecureStore.setItemAsync(sessionKey, JSON.stringify(login));
    queryClient.clear();
    setToken(login.accessToken);
    setExpiresAt(login.expiresAt);
    setAccount(me);
  }, [queryClient]);

  const signIn = useCallback(async (email: string, password: string) => {
    const login = await api<LoginResponse>('/auth/account-login', {
      method: 'POST', body: JSON.stringify({ email: email.trim(), password }),
    });
    await establishSession(login);
  }, [establishSession]);

  const signInDemo = useCallback(async (role: 'client' | 'trainer') => {
    if (!__DEV__) throw new Error('Demo access is available only in development.');
    let login: LoginResponse;
    try {
      login = await api<LoginResponse>('/auth/demo-login', {
        method: 'POST', body: JSON.stringify({ role }),
      });
    } catch (error) {
      if (error instanceof ApiError && error.status === 404) throw new Error('Preview access is not enabled on the API.');
      throw error;
    }
    await establishSession(login);
  }, [establishSession]);

  const request = useCallback(async <T,>(path: string, options: RequestInit = {}): Promise<T> => {
    if (!token) throw new ApiError(401, 'Sign in required');
    try { return await api<T>(path, options, token); }
    catch (error) {
      if (error instanceof ApiError && error.status === 401) void signOut();
      throw error;
    }
  }, [token, signOut]);

  return <SessionContext.Provider value={{ token, account, loading, signIn, signInDemo, signOut, request }}>
    {children}
  </SessionContext.Provider>;
}

export function useSession() {
  const context = useContext(SessionContext);
  if (!context) throw new Error('SessionProvider is missing');
  return context;
}
