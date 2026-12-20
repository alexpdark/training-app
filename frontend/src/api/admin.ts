import { request } from './client';
import type {
  AdminExercise, AdminExerciseAssignment, AdminProgramDetails, AdminProgramInput,
  AdminProgramWorkout, AdminUser, PageResult, Program,
} from './types';

export function getAdminUsers(token: string): Promise<PageResult<AdminUser>> {
  return request('/admin/users?page=0&size=50', token);
}

export function getAdminPrograms(token: string): Promise<PageResult<Program>> {
  return request('/admin/programs?page=0&size=100', token);
}

export function saveAdminProgram(token: string, program: AdminProgramInput, id?: number): Promise<Program> {
  return request(id ? `/admin/programs/${id}` : '/admin/programs', token, {
    method: id ? 'PUT' : 'POST', body: JSON.stringify(program),
  });
}

export function archiveAdminProgram(token: string, programId: number): Promise<void> {
  return request(`/admin/programs/${programId}`, token, { method: 'DELETE' });
}

export function getAdminProgramDetails(token: string, programId: number): Promise<AdminProgramDetails> {
  return request(`/admin/programs/${programId}`, token);
}

export function createAdminWorkout(token: string, programId: number, title: string): Promise<AdminProgramWorkout> {
  return request(`/admin/programs/${programId}/workouts`, token, {
    method: 'POST', body: JSON.stringify({ title }),
  });
}

export function deleteAdminWorkout(token: string, workoutId: number): Promise<void> {
  return request(`/admin/program-workouts/${workoutId}`, token, { method: 'DELETE' });
}

export function getAdminExercises(token: string): Promise<PageResult<AdminExercise>> {
  return request('/admin/exercises?page=0&size=100', token);
}

export function updateAdminExercise(token: string, exerciseId: number,
                                    exercise: { name: string; technique: string; mediaUrl: string | null }): Promise<AdminExercise> {
  return request(`/admin/exercises/${exerciseId}`, token, { method: 'PUT', body: JSON.stringify(exercise) });
}

export function archiveAdminExercise(token: string, exerciseId: number): Promise<void> {
  return request(`/admin/exercises/${exerciseId}`, token, { method: 'DELETE' });
}

export function createAdminExercise(token: string,
                                    exercise: { name: string; technique: string; mediaUrl: string | null }): Promise<AdminExercise> {
  return request('/admin/exercises', token, { method: 'POST', body: JSON.stringify(exercise) });
}

export function assignAdminExercise(token: string, workoutId: number,
                                     assignment: { exerciseId: number; sets: number; reps: string; restSeconds: number; recommendedWeightKg: number | null }): Promise<AdminExerciseAssignment> {
  return request(`/admin/program-workouts/${workoutId}/exercises`, token, {
    method: 'POST', body: JSON.stringify(assignment),
  });
}

export function updateAdminAssignment(token: string, assignmentId: number,
                                      assignment: { sets: number; reps: string; restSeconds: number; recommendedWeightKg: number | null }): Promise<AdminExerciseAssignment> {
  return request(`/admin/program-exercises/${assignmentId}`, token, {
    method: 'PUT', body: JSON.stringify(assignment),
  });
}

export function deleteAdminAssignment(token: string, assignmentId: number): Promise<void> {
  return request(`/admin/program-exercises/${assignmentId}`, token, { method: 'DELETE' });
}