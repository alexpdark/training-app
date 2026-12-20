export type Gender = 'MALE' | 'FEMALE' | 'OTHER' | 'PREFER_NOT_TO_SAY';
export type TrainingGoal = 'MUSCLE_GAIN' | 'WEIGHT_LOSS' | 'STRENGTH' | 'GENERAL_FITNESS';
export type FitnessLevel = 'BEGINNER' | 'INTERMEDIATE' | 'ADVANCED';
export type AccessType = 'FREE' | 'PAID';

export interface AuthResponse {
  accessToken: string;
  refreshToken: string;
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
  timezone: string;
}

export type ProfileInput = Omit<Profile, 'userId' | 'weightKg' | 'timezone'> & { weightKg: number };