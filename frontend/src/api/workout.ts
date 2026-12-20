import { request } from './client';
import type { CustomExerciseInput, Workout } from './types';

export function startWorkout(token: string, programWorkoutId: number): Promise<Workout> {
  return request('/workouts', token, { method: 'POST', body: JSON.stringify({ programWorkoutId }) });
}

export function startCustomWorkout(token: string, title: string, exercises: CustomExerciseInput[]): Promise<Workout> {
  return request('/workouts', token, { method: 'POST', body: JSON.stringify({ title, exercises }) });
}

export function getActiveWorkout(token: string): Promise<Workout | null> {
  return request<Workout | undefined>('/workouts/active', token).then((workout) => workout ?? null);
}

export function updateWorkoutSet(token: string, workoutId: number, setId: number,
                                 result: { actualWeightKg: number | null; actualReps: number | null; completed: boolean }): Promise<Workout> {
  return request(`/workouts/${workoutId}/sets/${setId}`, token, { method: 'PATCH', body: JSON.stringify(result) });
}

export function addWorkoutSet(token: string, workoutId: number, exerciseId: number, setNo: number): Promise<Workout> {
  return request(`/workouts/${workoutId}/exercises/${exerciseId}/sets`, token, {
    method: 'POST', body: JSON.stringify({ setNo, actualWeightKg: null, actualReps: null, completed: false }),
  });
}

export function updateWorkoutExercise(token: string, workoutId: number, exerciseId: number, skipped: boolean): Promise<Workout> {
  return request(`/workouts/${workoutId}/exercises/${exerciseId}`, token, {
    method: 'PATCH', body: JSON.stringify({ skipped }),
  });
}

export function completeWorkout(token: string, workoutId: number): Promise<Workout> {
  return request(`/workouts/${workoutId}/complete`, token, { method: 'POST' });
}

export function getWorkoutHistory(token: string): Promise<Workout[]> {
  return request('/workouts', token);
}

export function addWorkoutNote(token: string, workoutId: number, content: string): Promise<Workout> {
  return request(`/workouts/${workoutId}/notes`, token, {
    method: 'POST', body: JSON.stringify({ content }),
  });
}