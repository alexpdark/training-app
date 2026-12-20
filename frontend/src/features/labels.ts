import type { FitnessLevel, TrainingGoal } from '../api/types';

export const goalLabels: Record<TrainingGoal, string> = {
  MUSCLE_GAIN: 'Набор мышечной массы',
  WEIGHT_LOSS: 'Снижение веса',
  STRENGTH: 'Развитие силы',
  GENERAL_FITNESS: 'Общая форма',
};

export const levelLabels: Record<FitnessLevel, string> = {
  BEGINNER: 'Начальный',
  INTERMEDIATE: 'Средний',
  ADVANCED: 'Продвинутый',
};