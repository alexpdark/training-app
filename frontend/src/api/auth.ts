import { authenticate, getAuthSession, logout, onAuthSessionChange, setTelegramInitDataProvider, request } from './client';
import type { CurrentUser } from './types';

export { authenticate, getAuthSession, logout, onAuthSessionChange, setTelegramInitDataProvider };

export function getCurrentUser(token: string): Promise<CurrentUser> {
  return request('/me', token);
}