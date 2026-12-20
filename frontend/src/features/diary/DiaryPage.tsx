import { useEffect, useState, type FormEvent } from 'react';
import PageTitle from '../../components/PageTitle';
import { ErrorState, LoadingState } from '../../components/StatusMessage';
import {
  addWorkoutNote, getPersonalRecords, getWeightHistory, getWorkoutHistory, getWorkoutSummary,
} from '../../api/index';
import type {
  BodyWeightEntry, CustomExerciseInput, PersonalRecord, Workout, WorkoutSummary,
} from '../../api/types';

export default function DiaryPage({ token, onStartCustomWorkout }: {
  token: string;
  onStartCustomWorkout: (title: string, exercises: CustomExerciseInput[]) => Promise<void>;
}) {
  const [workouts, setWorkouts] = useState<Workout[]>([]);
  const [summary, setSummary] = useState<WorkoutSummary | null>(null);
  const [records, setRecords] = useState<PersonalRecord[]>([]);
  const [weightHistory, setWeightHistory] = useState<BodyWeightEntry[]>([]);
  const [noteDrafts, setNoteDrafts] = useState<Record<number, string>>({});
  const [loading, setLoading] = useState(true);
  const [savingNoteId, setSavingNoteId] = useState<number | null>(null);
  const [error, setError] = useState('');
  const [showCustomForm, setShowCustomForm] = useState(false);

  useEffect(() => {
    let active = true;
    Promise.all([
      getWorkoutHistory(token),
      getWorkoutSummary(token),
      getPersonalRecords(token),
      getWeightHistory(token),
    ]).then(([history, stats, personalRecords, weights]) => {
      if (!active) return;
      setWorkouts(history);
      setSummary(stats);
      setRecords(personalRecords);
      setWeightHistory(weights);
    }).catch((requestError: unknown) => {
      if (active) setError(requestError instanceof Error ? requestError.message : 'Не удалось загрузить дневник.');
    }).finally(() => {
      if (active) setLoading(false);
    });
    return () => { active = false; };
  }, [token]);

  async function saveNote(event: FormEvent<HTMLFormElement>, workoutId: number) {
    event.preventDefault();
    const content = noteDrafts[workoutId]?.trim();
    if (!content) return;
    setSavingNoteId(workoutId);
    setError('');
    try {
      const updated = await addWorkoutNote(token, workoutId, content);
      setWorkouts((current) => current.map((workout) => workout.id === updated.id ? updated : workout));
      setNoteDrafts((current) => ({ ...current, [workoutId]: '' }));
    } catch (requestError) {
      setError(requestError instanceof Error ? requestError.message : 'Не удалось сохранить заметку.');
    } finally {
      setSavingNoteId(null);
    }
  }

  const newestWeight = weightHistory[0];
  const oldestWeight = weightHistory[weightHistory.length - 1];
  const weightChange = newestWeight && oldestWeight && newestWeight.id !== oldestWeight.id
    ? newestWeight.weightKg - oldestWeight.weightKg
    : null;

  return (
    <section className="page diary-page">
      <PageTitle eyebrow="ТВОЯ ИСТОРИЯ" title="Дневник" />
      {error && <ErrorState message={error} onDismiss={() => setError('')} />}
      <button className="custom-workout-toggle" onClick={() => setShowCustomForm((shown) => !shown)}>
        {showCustomForm ? '− Закрыть форму' : '＋ Своя тренировка'}
      </button>
      {showCustomForm && <CustomWorkoutForm onCancel={() => setShowCustomForm(false)} onCreate={onStartCustomWorkout} />}
      {loading ? <LoadingState message="Загружаем историю и статистику…" /> : (
        <>
          <div className="stats-grid">
            <div className="stats-tile"><span>ЭТА НЕДЕЛЯ</span><strong>{summary?.workoutsThisWeek ?? 0}</strong><small>тренировок</small></div>
            <div className="stats-tile"><span>ЭТОТ МЕСЯЦ</span><strong>{summary?.workoutsThisMonth ?? 0}</strong><small>тренировок</small></div>
          </div>
          <div className="section-heading diary-section-heading"><div><p className="eyebrow">ТВОИ ЗАНЯТИЯ</p><h2>История</h2></div><span className="history-count">{workouts.length} всего</span></div>
          {workouts.length === 0 ? (
            <div className="diary-empty diary-empty-compact">
              <div className="diary-illustration"><span>01</span><div /></div>
              <h2>Начни с первой тренировки</h2>
              <p>Завершённые занятия появятся здесь вместе с упражнениями и результатами подходов.</p>
            </div>
          ) : (
            <div className="history-list">
              {workouts.map((workout) => (
                <article className="history-card" key={workout.id}>
                  <div className="history-card-head">
                    <div><p className="eyebrow">{formatWorkoutDate(workout.completedAt ?? workout.startedAt)}</p><h3>{workout.title}</h3></div>
                    <span className="history-duration">{formatDuration(workout.durationSeconds)}</span>
                  </div>
                  <p className="history-subtitle">{workout.exercises.filter((exercise) => !exercise.skipped).length} упражнений · {workout.exercises.reduce((total, exercise) => total + exercise.sets.filter((set) => set.completed).length, 0)} подходов выполнено</p>
                  <details className="history-details">
                    <summary>Результаты и заметки <span>⌄</span></summary>
                    <div className="history-exercises">
                      {workout.exercises.map((exercise) => (
                        <article className="history-exercise" key={exercise.id}>
                          <div className="history-exercise-head"><strong>{exercise.name}</strong>{exercise.skipped && <span>пропущено</span>}</div>
                          {!exercise.skipped && exercise.sets.filter((set) => set.completed).map((set) => (
                            <p className="history-set-result" key={set.id}>
                              Подход {set.setNo} <span>{set.actualWeightKg === null ? '' : `${set.actualWeightKg} кг · `}{set.actualReps ?? '—'} повт.</span>
                            </p>
                          ))}
                        </article>
                      ))}
                    </div>
                    {workout.notes.map((note) => <p className="saved-note" key={note.id}>{note.content}</p>)}
                    <form className="note-form" onSubmit={(event) => void saveNote(event, workout.id)}>
                      <input maxLength={4000} value={noteDrafts[workout.id] ?? ''} onChange={(event) => setNoteDrafts((current) => ({ ...current, [workout.id]: event.target.value }))} placeholder="Добавить заметку" aria-label="Заметка к тренировке" />
                      <button disabled={savingNoteId === workout.id || !noteDrafts[workout.id]?.trim()}>{savingNoteId === workout.id ? '…' : '＋'}</button>
                    </form>
                  </details>
                </article>
              ))}
            </div>
          )}
          <div className="section-heading diary-section-heading"><div><p className="eyebrow">СИЛА В ДИНАМИКЕ</p><h2>Личные рекорды</h2></div></div>
          {records.length === 0 ? <div className="empty-card">Рекорды появятся после сохранения результатов выполненных подходов.</div> : (
            <div className="record-list">
              {records.map((record) => (
                <div className="record-row" key={record.exerciseName}>
                  <span>{record.exerciseName}</span>
                  <strong>{record.maxWeightKg !== null ? `${record.maxWeightKg} кг` : ''}{record.maxWeightKg !== null && record.maxReps !== null ? ' · ' : ''}{record.maxReps !== null ? `${record.maxReps} повт.` : ''}</strong>
                </div>
              ))}
            </div>
          )}
          <div className="section-heading diary-section-heading"><div><p className="eyebrow">ИЗМЕНЕНИЕ МАССЫ ТЕЛА</p><h2>Вес</h2></div>
            {weightChange !== null && <span className={`weight-change ${weightChange <= 0 ? 'weight-down' : ''}`}>{weightChange > 0 ? '+' : ''}{weightChange.toFixed(1)} кг</span>}
          </div>
          {weightHistory.length < 2 ? (
            <div className="empty-card">{weightHistory.length ? `Последнее измерение: ${weightHistory[0].weightKg} кг` : 'Добавьте измерения веса в профиле, чтобы увидеть динамику.'}</div>
          ) : <WeightChart entries={weightHistory} />}
        </>
      )}
    </section>
  );
}

function CustomWorkoutForm({ onCancel, onCreate }: {
  onCancel: () => void;
  onCreate: (title: string, exercises: CustomExerciseInput[]) => Promise<void>;
}) {
  const [title, setTitle] = useState('');
  const [exercises, setExercises] = useState<CustomExerciseInput[]>([newCustomExercise()]);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');

  function updateExercise(index: number, patch: Partial<CustomExerciseInput>) {
    setExercises((current) => current.map((exercise, currentIndex) =>
      currentIndex === index ? { ...exercise, ...patch } : exercise
    ));
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSaving(true);
    setError('');
    try {
      await onCreate(title.trim(), exercises);
    } catch (requestError) {
      setError(requestError instanceof Error ? requestError.message : 'Не удалось создать тренировку.');
    } finally {
      setSaving(false);
    }
  }

  return (
    <form className="custom-workout-form" onSubmit={(event) => void submit(event)}>
      <label>Название тренировки<input required maxLength={180} value={title} onChange={(event) => setTitle(event.target.value)} placeholder="Например, Верх тела" /></label>
      {exercises.map((exercise, index) => (
        <fieldset className="custom-exercise-fields" key={index}>
          <legend>Упражнение {index + 1}</legend>
          <label>Название<input required maxLength={180} value={exercise.name} onChange={(event) => updateExercise(index, { name: event.target.value })} placeholder="Жим гантелей" /></label>
          <label>Техника выполнения<textarea required maxLength={5000} value={exercise.technique} onChange={(event) => updateExercise(index, { technique: event.target.value })} placeholder="Опишите технику и важные подсказки" rows={3} /></label>
          <div className="form-grid">
            <label>Подходы<input type="number" min={1} max={30} required value={exercise.sets} onChange={(event) => updateExercise(index, { sets: Number(event.target.value) })} /></label>
            <label>Повторения<input required maxLength={40} value={exercise.reps} onChange={(event) => updateExercise(index, { reps: event.target.value })} /></label>
          </div>
          <div className="form-grid">
            <label>Отдых, сек<input type="number" min={0} max={3600} required value={exercise.restSeconds} onChange={(event) => updateExercise(index, { restSeconds: Number(event.target.value) })} /></label>
            <label>Рабочий вес, кг<input type="number" min={0} max={9999.99} step="0.1" value={exercise.recommendedWeightKg ?? ''} onChange={(event) => updateExercise(index, { recommendedWeightKg: event.target.value ? Number(event.target.value) : null })} /></label>
          </div>
          {exercises.length > 1 && <button className="remove-exercise" type="button" onClick={() => setExercises((current) => current.filter((_, currentIndex) => currentIndex !== index))}>Убрать упражнение</button>}
        </fieldset>
      ))}
      <button className="add-custom-exercise" type="button" disabled={exercises.length >= 50} onClick={() => setExercises((current) => [...current, newCustomExercise()])}>＋ Добавить упражнение</button>
      {error && <p className="form-error" role="alert">{error}</p>}
      <div className="custom-form-actions">
        <button className="cancel-custom" type="button" onClick={onCancel}>Отмена</button>
        <button className="primary-button" disabled={saving}>{saving ? 'Создаём…' : 'Начать тренировку →'}</button>
      </div>
    </form>
  );
}

function newCustomExercise(): CustomExerciseInput {
  return { name: '', technique: '', mediaUrl: null, sets: 3, reps: '8-12', restSeconds: 60, recommendedWeightKg: null };
}

function WeightChart({ entries }: { entries: BodyWeightEntry[] }) {
  const points = [...entries].reverse().slice(-8);
  const weights = points.map((entry) => entry.weightKg);
  const minimum = Math.min(...weights);
  const maximum = Math.max(...weights);
  const spread = maximum - minimum || 1;
  return (
    <div className="weight-chart">
      <div className="weight-chart-bars">
        {points.map((entry) => (
          <div className="weight-chart-point" key={entry.id}>
            <strong>{entry.weightKg.toFixed(1)}</strong>
            <span className="weight-bar" style={{ height: `${18 + ((entry.weightKg - minimum) / spread) * 55}px` }} />
            <small>{new Date(`${entry.measuredOn}T12:00:00`).toLocaleDateString('ru-RU', { day: 'numeric', month: 'short' })}</small>
          </div>
        ))}
      </div>
    </div>
  );
}

function formatWorkoutDate(value: string) {
  return new Date(value).toLocaleDateString('ru-RU', { day: 'numeric', month: 'long', year: 'numeric' });
}

function formatDuration(seconds: number | null) {
  if (seconds === null) return '—';
  const minutes = Math.floor(seconds / 60);
  return minutes ? `${minutes} мин` : `${seconds} сек`;
}