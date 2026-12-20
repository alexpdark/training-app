import { request } from './client';
import type { AccessType, Program, ProgramWorkout, PurchaseInvoice } from './types';

export function getPrograms(access?: AccessType): Promise<Program[]> {
  const query = access ? `?access=${access}` : '';
  return request(`/programs${query}`);
}

export function createPurchaseInvoice(token: string, programId: number): Promise<PurchaseInvoice> {
  return request(`/programs/${programId}/purchase`, token, { method: 'POST' });
}

export function getProgramWorkouts(token: string, programId: number): Promise<ProgramWorkout[]> {
  return request(`/programs/${programId}/workouts`, token);
}