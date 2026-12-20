const API_BASE = (import.meta.env.VITE_API_BASE_URL ?? '/api/v1').replace(/\/$/, '');

export type Gender = 'MALE' | 'FEMALE' | 'OTHER' | 'PREFER_NOT_TO_SAY';
export type TrainingGoal = 'MUSCLE_GAIN' | 'WEIGHT_LOSS' | 'STRENGTH' | 'GENERAL_FITNESS';
export type FitnessLevel = 'BEGINNER' | 'INTERMEDIATE' | 'ADVANCED';
export type AccessType = 'FREE' | 'PAID';

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresAt: string;
  profileComplete: boolean;
}

export interface Program {
  id: number;
  title: string;
  description: string;
  coverUrl: string | null;
  difficulty: FitnessLevel;
  durationWeeks: number;
  accessType: AccessType;
  priceStars: number;
  workoutCount: number;
}

export interface CurrentUser {
  id: number;
  role: 'USER' | 'ADMIN';
  profileComplete: boolean;
}

export interface PurchaseInvoice {
  invoicePayload: string;
  amountStars: number;
  currency: 'XTR';
  invoiceLink: string;
}

export interface AdminExercise {
  id: number;
  name: string;
  technique: string;
  mediaUrl: string | null;
  active: boolean;
}

export interface AdminExerciseAssignment {
  id: number;
  exerciseId: number;
  name: string;
  sequenceNo: number;
  sets: number;
  reps: string;
  restSeconds: number;
  recommendedWeightKg: number | null;
}

export interface AdminProgramWorkout {
  id: number;
  title: string;
  sequenceNo: number;
  exercises: AdminExerciseAssignment[];
}

export interface AdminProgramDetails {
  program: Program;
  published: boolean;
  workouts: AdminProgramWorkout[];
}

export interface AdminUser {
  id: number;
  telegramUserId: number;
  name: string | null;
  role: 'USER' | 'ADMIN';
  createdAt: string;
}

export interface PageResult<T> {
  content: T[];
  totalElements: number;
}

export interface AdminProgramInput {
  title: string;
  description: string;
  coverUrl: string | null;
  difficulty: FitnessLevel;
  durationWeeks: number;
  accessType: AccessType;
  priceStars: number;
  published: boolean;
}

export interface ProgramExercise {
  id: number;
  sequenceNo: number;
  name: string;
  technique: string;
  mediaUrl: string | null;
  sets: number;
  reps: string;
  restSeconds: number;
  recommendedWeightKg: number | null;
}

export interface ProgramWorkout {
  id: number;
  title: string;
  sequenceNo: number;
  exercises: ProgramExercise[];
}

export interface CustomExerciseInput {
  name: string;
  technique: string;
  mediaUrl: string | null;
  sets: number;
  reps: string;
  restSeconds: number;
  recommendedWeightKg: number | null;
}

export interface WorkoutSet {
  id: number;
  setNo: number;
  actualWeightKg: number | null;
  actualReps: number | null;
  completed: boolean;
}

export interface WorkoutExercise {
  id: number;
  sequenceNo: number;
  name: string;
  technique: string;
  mediaUrl: string | null;
  skipped: boolean;
  prescribedSets: number;
  prescribedReps: string;
  recommendedWeightKg: number | null;
  restSeconds: number;
  sets: WorkoutSet[];
}

export interface Workout {
  id: number;
  programWorkoutId: number | null;
  title: string;
  source: 'PROGRAM' | 'CUSTOM';
  startedAt: string;
  completedAt: string | null;
  durationSeconds: number | null;
  exercises: WorkoutExercise[];
  notes: WorkoutNote[];
}

export interface WorkoutNote {
  id: number;
  content: string;
  createdAt: string;
}

export interface WorkoutSummary {
  workoutsThisWeek: number;
  workoutsThisMonth: number;
}

export interface PersonalRecord {
  exerciseName: string;
  maxWeightKg: number | null;
  maxReps: number | null;
}

export interface BodyWeightEntry {
  id: number;
  weightKg: number;
  measuredOn: string;
}

export interface Profile {
  userId: number;
  name: string;
  gender: Gender;
  age: number;
  heightCm: number;
  weightKg: number | null;
  trainingGoal: TrainingGoal;
  fitnessLevel: FitnessLevel;
}

export type ProfileInput = Omit<Profile, 'userId' | 'weightKg'> & { weightKg: number };

export class ApiError extends Error {
  constructor(message: string, readonly status: number) {
    super(message);
    this.name = 'ApiError';
  }
}

async function request<T>(path: string, token?: string, init?: RequestInit): Promise<T> {
  const headers = new Headers(init?.headers);
  if (init?.body) headers.set('Content-Type', 'application/json');
  if (token) headers.set('Authorization', `Bearer ${token}`);

  const response = await fetch(`${API_BASE}${path}`, { ...init, headers });
  if (!response.ok) {
    const body = await response.json().catch(() => null) as { detail?: string; message?: string } | null;
    throw new ApiError(body?.detail ?? body?.message ?? `Ошибка запроса (${response.status})`, response.status);
  }
  if (response.status === 204) return undefined as T;
  return response.json() as Promise<T>;
}

export function authenticate(initData: string): Promise<AuthResponse> {
  return request('/auth/telegram', undefined, {
    method: 'POST',
    body: JSON.stringify({ initData }),
  });
}

export function getPrograms(access?: AccessType): Promise<Program[]> {
  const query = access ? `?access=${access}` : '';
  return request(`/programs${query}`);
}

export function getCurrentUser(token: string): Promise<CurrentUser> {
  return request('/me', token);
}

export function createPurchaseInvoice(token: string, programId: number): Promise<PurchaseInvoice> {
  return request(`/programs/${programId}/purchase`, token, { method: 'POST' });
}

export function getAdminUsers(token: string): Promise<PageResult<AdminUser>> {
  return request('/admin/users?page=0&size=50', token);
}

export function getAdminPrograms(token: string): Promise<PageResult<Program>> {
  return request('/admin/programs?page=0&size=100', token);
}

export function saveAdminProgram(token: string, program: AdminProgramInput, id?: number): Promise<Program> {
  return request(id ? `/admin/programs/${id}` : '/admin/programs', token, {
    method: id ? 'PUT' : 'POST',
    body: JSON.stringify(program),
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
    method: 'POST',
    body: JSON.stringify({ title }),
  });
}

export function deleteAdminWorkout(token: string, workoutId: number): Promise<void> {
  return request(`/admin/program-workouts/${workoutId}`, token, { method: 'DELETE' });
}

export function getAdminExercises(token: string): Promise<PageResult<AdminExercise>> {
  return request('/admin/exercises?page=0&size=100', token);
}

export function updateAdminExercise(
  token: string,
  exerciseId: number,
  exercise: { name: string; technique: string; mediaUrl: string | null },
): Promise<AdminExercise> {
  return request(`/admin/exercises/${exerciseId}`, token, { method: 'PUT', body: JSON.stringify(exercise) });
}

export function archiveAdminExercise(token: string, exerciseId: number): Promise<void> {
  return request(`/admin/exercises/${exerciseId}`, token, { method: 'DELETE' });
}

export function createAdminExercise(
  token: string,
  exercise: { name: string; technique: string; mediaUrl: string | null },
): Promise<AdminExercise> {
  return request('/admin/exercises', token, { method: 'POST', body: JSON.stringify(exercise) });
}

export function assignAdminExercise(
  token: string,
  workoutId: number,
  assignment: { exerciseId: number; sets: number; reps: string; restSeconds: number; recommendedWeightKg: number | null },
): Promise<AdminExerciseAssignment> {
  return request(`/admin/program-workouts/${workoutId}/exercises`, token, {
    method: 'POST',
    body: JSON.stringify(assignment),
  });
}

export function updateAdminAssignment(
  token: string,
  assignmentId: number,
  assignment: { sets: number; reps: string; restSeconds: number; recommendedWeightKg: number | null },
): Promise<AdminExerciseAssignment> {
  return request(`/admin/program-exercises/${assignmentId}`, token, {
    method: 'PUT',
    body: JSON.stringify(assignment),
  });
}

export function deleteAdminAssignment(token: string, assignmentId: number): Promise<void> {
  return request(`/admin/program-exercises/${assignmentId}`, token, { method: 'DELETE' });
}

export function getProgramWorkouts(token: string, programId: number): Promise<ProgramWorkout[]> {
  return request(`/programs/${programId}/workouts`, token);
}

export function startWorkout(token: string, programWorkoutId: number): Promise<Workout> {
  return request('/workouts', token, {
    method: 'POST',
    body: JSON.stringify({ programWorkoutId }),
  });
}

export function startCustomWorkout(token: string, title: string, exercises: CustomExerciseInput[]): Promise<Workout> {
  return request('/workouts', token, {
    method: 'POST',
    body: JSON.stringify({ title, exercises }),
  });
}

export function updateWorkoutSet(
  token: string,
  workoutId: number,
  setId: number,
  result: { actualWeightKg: number | null; actualReps: number | null; completed: boolean },
): Promise<Workout> {
  return request(`/workouts/${workoutId}/sets/${setId}`, token, {
    method: 'PATCH',
    body: JSON.stringify(result),
  });
}

export function addWorkoutSet(
  token: string,
  workoutId: number,
  exerciseId: number,
  setNo: number,
): Promise<Workout> {
  return request(`/workouts/${workoutId}/exercises/${exerciseId}/sets`, token, {
    method: 'POST',
    body: JSON.stringify({ setNo, actualWeightKg: null, actualReps: null, completed: false }),
  });
}

export function updateWorkoutExercise(
  token: string,
  workoutId: number,
  exerciseId: number,
  skipped: boolean,
): Promise<Workout> {
  return request(`/workouts/${workoutId}/exercises/${exerciseId}`, token, {
    method: 'PATCH',
    body: JSON.stringify({ skipped }),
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
    method: 'POST',
    body: JSON.stringify({ content }),
  });
}

export function getWorkoutSummary(token: string): Promise<WorkoutSummary> {
  return request('/stats/summary', token);
}

export function getPersonalRecords(token: string): Promise<PersonalRecord[]> {
  return request('/stats/records', token);
}

export function getWeightHistory(token: string): Promise<BodyWeightEntry[]> {
  return request('/stats/weight', token);
}

export function getProfile(token: string): Promise<Profile> {
  return request('/profile', token);
}

export function saveProfile(token: string, profile: ProfileInput): Promise<Profile> {
  return request('/profile', token, { method: 'PUT', body: JSON.stringify(profile) });
}
