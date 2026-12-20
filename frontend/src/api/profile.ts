import { request } from './client';
import type { Profile, ProfileInput } from './types';

export function getProfile(token: string): Promise<Profile> {
  return request('/profile', token);
}

export function saveProfile(token: string, profile: ProfileInput): Promise<Profile> {
  const timezone = Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC';
  return request('/profile', token, { method: 'PUT', body: JSON.stringify({ ...profile, timezone }) });
}