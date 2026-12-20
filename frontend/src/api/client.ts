import type { AuthResponse } from './types';

const API_BASE = (import.meta.env.VITE_API_BASE_URL ?? '/api/v1').replace(/\/$/, '');
const AUTH_SESSION_KEY = 'training-app-auth';
type AuthSession = Pick<AuthResponse, 'accessToken' | 'refreshToken' | 'expiresAt'>;

let authSession: AuthSession | null = readAuthSession();
let refreshInFlight: Promise<string | null> | null = null;
let initDataProvider: (() => string) | null = null;
const authSessionListeners = new Set<(session: AuthSession | null) => void>();

export class ApiError extends Error {
  constructor(message: string, readonly status: number) {
    super(message);
    this.name = 'ApiError';
  }
}

function readAuthSession(): AuthSession | null {
  try {
    const stored = sessionStorage.getItem(AUTH_SESSION_KEY);
    return stored ? JSON.parse(stored) as AuthSession : null;
  } catch {
    return null;
  }
}

function saveAuthSession(session: AuthSession | null): void {
  authSession = session;
  try {
    if (session) sessionStorage.setItem(AUTH_SESSION_KEY, JSON.stringify(session));
    else sessionStorage.removeItem(AUTH_SESSION_KEY);
  } catch {
    // Keep the session in memory if browser storage is unavailable.
  }
  authSessionListeners.forEach((listener) => listener(session));
}

export function getAuthSession(): AuthSession | null {
  return authSession;
}

export function onAuthSessionChange(listener: (session: AuthSession | null) => void): () => void {
  authSessionListeners.add(listener);
  return () => authSessionListeners.delete(listener);
}

export function setTelegramInitDataProvider(provider: () => string): void {
  initDataProvider = provider;
}

function authHeaders(token?: string, init?: RequestInit): Headers {
  const headers = new Headers(init?.headers);
  if (init?.body) headers.set('Content-Type', 'application/json');
  const activeToken = authSession?.accessToken ?? token;
  if (activeToken) headers.set('Authorization', `Bearer ${activeToken}`);
  return headers;
}

async function parseResponse<T>(response: Response): Promise<T> {
  if (!response.ok) {
    const body = await response.json().catch(() => null) as { detail?: string; message?: string } | null;
    throw new ApiError(body?.detail ?? body?.message ?? `Ошибка запроса (${response.status})`, response.status);
  }
  if (response.status === 204) return undefined as T;
  return response.json() as Promise<T>;
}

async function rawAuthRequest(path: string, body: unknown): Promise<Response> {
  return fetch(`${API_BASE}${path}`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  });
}

async function refreshOrReauthenticate(): Promise<string | null> {
  if (refreshInFlight) return refreshInFlight;
  refreshInFlight = (async () => {
    if (authSession?.refreshToken) {
      try {
        const response = await rawAuthRequest('/auth/refresh', { refreshToken: authSession.refreshToken });
        if (response.ok) {
          const renewed = await response.json() as AuthResponse;
          saveAuthSession(renewed);
          return renewed.accessToken;
        }
      } catch {
        // Continue with Telegram initData when the refresh endpoint is unavailable.
      }
    }

    saveAuthSession(null);
    const initData = initDataProvider?.();
    if (!initData) return null;
    try {
      const response = await rawAuthRequest('/auth/telegram', { initData });
      const renewed = await parseResponse<AuthResponse>(response);
      saveAuthSession(renewed);
      return renewed.accessToken;
    } catch {
      saveAuthSession(null);
      return null;
    }
  })().finally(() => {
    refreshInFlight = null;
  });
  return refreshInFlight;
}

export async function request<T>(path: string, token?: string, init?: RequestInit): Promise<T> {
  const tokenUsed = authSession?.accessToken ?? token;
  const response = await fetch(`${API_BASE}${path}`, { ...init, headers: authHeaders(token, init) });
  if (response.status === 401 && tokenUsed && !path.startsWith('/auth/')) {
    const latestToken = authSession?.accessToken;
    const renewedToken = latestToken && latestToken !== tokenUsed
      ? latestToken
      : await refreshOrReauthenticate();
    if (renewedToken) {
      const retryResponse = await fetch(`${API_BASE}${path}`, { ...init, headers: authHeaders(renewedToken, init) });
      return parseResponse<T>(retryResponse);
    }
  }
  return parseResponse<T>(response);
}

export async function authenticate(initData: string): Promise<AuthResponse> {
  const auth = await parseResponse<AuthResponse>(await rawAuthRequest('/auth/telegram', { initData }));
  saveAuthSession(auth);
  return auth;
}

export async function logout(): Promise<void> {
  if (!authSession) return;
  try {
    await rawAuthRequest('/auth/logout', { refreshToken: authSession.refreshToken });
  } finally {
    saveAuthSession(null);
  }
}