import { request } from './client';
import type { BodyWeightEntry, PersonalRecord, WorkoutSummary } from './types';

export function getWorkoutSummary(token: string): Promise<WorkoutSummary> {
  return request('/stats/summary', token);
}

export function getPersonalRecords(token: string): Promise<PersonalRecord[]> {
  return request('/stats/records', token);
}

export function getWeightHistory(token: string): Promise<BodyWeightEntry[]> {
  return request('/stats/weight', token);
}