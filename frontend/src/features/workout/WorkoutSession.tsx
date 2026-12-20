import { useEffect, useState } from 'react';
import BrandMark from '../../components/BrandMark';
import WorkoutSetEntry from './WorkoutSetEntry';
import { addWorkoutSet, updateWorkoutExercise, updateWorkoutSet } from '../../api/workout';
import type { Workout, WorkoutExercise } from '../../api/types';

export default function WorkoutSession({ token, workout, onChange, onComplete }: {
  token: string;
  workout: Workout;
  onChange: (workout: Workout) => void;
  onComplete: () => Promise<void>;
}) {
  const [exerciseIndex, setExerciseIndex] = useState(0);
  const [inputs, setInputs] = useState<Record<number, { weight: string; reps: string }>>({});
  const [savingSetId, setSavingSetId] = useState<number | null>(null);
  const [restUntil, setRestUntil] = useState<number | null>(null);
  const [now, setNow] = useState(Date.now);
  const [isFinishing, setIsFinishing] = useState(false);
  const [error, setError] = useState('');
  const activeExercises = workout.exercises.filter((exercise) => !exercise.skipped);
  const exercise = activeExercises[exerciseIndex];
  const restRemaining = restUntil === null ? 0 : Math.max(0, Math.ceil((restUntil - now) / 1000));
  const elapsedSeconds = Math.max(0, Math.floor((now - new Date(workout.startedAt).getTime()) / 1000));

  useEffect(() => {
    if (restUntil === null) return undefined;
    const timerId = window.setInterval(() => {
      const currentTime = Date.now();
      setNow(currentTime);
      if (currentTime >= restUntil) setRestUntil(null);
    }, 1000);
    return () => window.clearInterval(timerId);
  }, [restUntil]);

  useEffect(() => {
    const timerId = window.setInterval(() => setNow(Date.now()), 1000);
    return () => window.clearInterval(timerId);
  }, []);

  async function saveSet(exercise: WorkoutExercise, setId: number, completed: boolean) {
    const set = exercise.sets.find((item) => item.id === setId);
    if (!set) return;
    const values = inputs[setId];
    setSavingSetId(setId);
    setError('');
    try {
      const updated = await updateWorkoutSet(token, workout.id, setId, {
        actualWeightKg: values?.weight ? Number(values.weight) : set.actualWeightKg,
        actualReps: values?.reps ? Number(values.reps) : set.actualReps,
        completed,
      });
      onChange(updated);
      if (completed && exercise.restSeconds > 0) setRestUntil(Date.now() + exercise.restSeconds * 1000);
    } catch (requestError) {
      setError(requestError instanceof Error ? requestError.message : 'Не удалось сохранить подход.');
    } finally {
      setSavingSetId(null);
    }
  }

  async function addSet(exercise: WorkoutExercise) {
    setError('');
    try {
      const nextSetNo = Math.max(0, ...exercise.sets.map((set) => set.setNo)) + 1;
      onChange(await addWorkoutSet(token, workout.id, exercise.id, nextSetNo));
    } catch (requestError) {
      setError(requestError instanceof Error ? requestError.message : 'Не удалось добавить подход.');
    }
  }

  async function skipExercise(exercise: WorkoutExercise) {
    setError('');
    try {
      const updated = await updateWorkoutExercise(token, workout.id, exercise.id, true);
      onChange(updated);
      setExerciseIndex((index) => Math.min(index, Math.max(activeExercises.length - 2, 0)));
    } catch (requestError) {
      setError(requestError instanceof Error ? requestError.message : 'Не удалось пропустить упражнение.');
    }
  }

  async function finishWorkout() {
    setIsFinishing(true);
    try {
      await onComplete();
    } catch (requestError) {
      setError(requestError instanceof Error ? requestError.message : 'Не удалось завершить тренировку.');
    } finally {
      setIsFinishing(false);
    }
  }

  return (
    <main className="workout-screen">
      <header className="workout-topbar">
        <div className="brand"><BrandMark /><span>ТВОЯ ТРЕНИРОВКА</span></div>
        <span className="session-time">{formatTimer(elapsedSeconds)}</span>
      </header>
      <section className="workout-content">
        <div className="session-heading">
          <p className="eyebrow">{workout.title}</p>
          <h1>{exercise ? `Упражнение ${String(exerciseIndex + 1).padStart(2, '0')}` : 'Тренировка завершена'}</h1>
          <div className="session-progress"><span style={{ width: `${activeExercises.length ? ((exerciseIndex + 1) / activeExercises.length) * 100 : 100}%` }} /></div>
          <p className="session-progress-label">{exercise ? `${exerciseIndex + 1} из ${activeExercises.length} упражнений` : 'Все упражнения отмечены'}</p>
        </div>
        {error && <div className="inline-error" role="alert">{error}<button onClick={() => setError('')} aria-label="Закрыть">×</button></div>}
        {exercise ? (
          <>
            <article className="exercise-focus">
              <span className="exercise-sequence">{String(exercise.sequenceNo).padStart(2, '0')}</span>
              <h2>{exercise.name}</h2>
              <p>{exercise.technique}</p>
              {exercise.mediaUrl && <ExerciseMedia url={exercise.mediaUrl} name={exercise.name} />}
              {exercise.recommendedWeightKg !== null && <span className="recommended-weight">Рекомендуемый вес · {exercise.recommendedWeightKg} кг</span>}
            </article>
            <div className="set-heading"><h2>Подходы</h2><span>{exercise.sets.filter((set) => set.completed).length}/{exercise.sets.length} выполнено</span></div>
            <div className="session-sets">
              {exercise.sets.map((set) => (
                <WorkoutSetEntry
                  key={set.id}
                  set={set}
                  prescribedReps={exercise.prescribedReps}
                  weight={inputs[set.id]?.weight ?? set.actualWeightKg}
                  reps={inputs[set.id]?.reps ?? set.actualReps}
                  saving={savingSetId === set.id}
                  onWeightChange={(value) => setInputs((current) => ({
                    ...current,
                    [set.id]: { weight: value, reps: current[set.id]?.reps ?? String(set.actualReps ?? '') },
                  }))}
                  onRepsChange={(value) => setInputs((current) => ({
                    ...current,
                    [set.id]: { reps: value, weight: current[set.id]?.weight ?? String(set.actualWeightKg ?? '') },
                  }))}
                  onToggle={() => void saveSet(exercise, set.id, !set.completed)}
                />
              ))}
            </div>
            <button className="add-set-button" onClick={() => void addSet(exercise)}>＋ Добавить подход</button>
            {restRemaining > 0 && (
              <div className="rest-timer">
                <div><p className="eyebrow">ОТДЫХ МЕЖДУ ПОДХОДАМИ</p><strong>{formatTimer(restRemaining)}</strong></div>
                <button onClick={() => setRestUntil(null)}>Пропустить</button>
              </div>
            )}
            <div className="session-controls">
              <button className="skip-exercise" onClick={() => void skipExercise(exercise)}>Пропустить упражнение</button>
              {exerciseIndex < activeExercises.length - 1 && <button className="next-exercise" onClick={() => setExerciseIndex((index) => index + 1)}>Следующее →</button>}
            </div>
          </>
        ) : (
          <div className="workout-done-card"><div className="done-mark">✓</div><h2>Отличная работа!</h2><p>Тренировка готова к сохранению в дневник.</p></div>
        )}
        <button className="finish-workout-button" disabled={isFinishing} onClick={() => void finishWorkout()}>
          {isFinishing ? 'Сохраняем тренировку…' : 'Завершить тренировку'} <span>→</span>
        </button>
      </section>
    </main>
  );
}

function ExerciseMedia({ url, name }: { url: string; name: string }) {
  if (/\.(mp4|webm|mov)(\?.*)?$/i.test(url)) {
    return <video className="exercise-media" controls playsInline src={url} aria-label={`Видео: ${name}`} />;
  }
  return <img className="exercise-media" src={url} alt={name} loading="lazy" />;
}

function formatTimer(seconds: number) {
  return `${String(Math.floor(seconds / 60)).padStart(2, '0')}:${String(seconds % 60).padStart(2, '0')}`;
}