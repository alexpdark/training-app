import WebApp from '@twa-dev/sdk';
import PageTitle from '../../components/PageTitle';
import Stat from '../../components/Stat';
import { ErrorState, LoadingState } from '../../components/StatusMessage';
import { goalLabels, levelLabels } from '../labels';
import ProgramCard from './ProgramCard';
import type { AccessType, Profile, Program, ProgramWorkout } from '../../api/types';

export function Home({ profile, programs, onOpenPrograms, onOpenProgram }: {
  profile: Profile | null;
  programs: Program[];
  onOpenPrograms: () => void;
  onOpenProgram: (program: Program) => void;
}) {
  const featured = programs.find((program) => program.accessType === 'FREE');
  const firstName = profile?.name.trim().split(/\s+/)[0] || WebApp.initDataUnsafe.user?.first_name || 'Атлет';

  return (
    <section className="page home-page">
      <div className="welcome-row">
        <div><p className="eyebrow">РАБОТАЙ НАД СОБОЙ</p><h1>Привет, {firstName}<span className="accent">.</span></h1></div>
        <div className="avatar">{firstName.slice(0, 1).toUpperCase()}</div>
      </div>
      <div className="hero-card">
        <div className="hero-copy">
          <span className="pill"><span className="live-dot" /> ТВОЯ СЛЕДУЮЩАЯ ЦЕЛЬ</span>
          <h2>{profile ? goalLabels[profile.trainingGoal] : 'Сильнее с каждой тренировкой'}</h2>
          <p>Планируй занятия, следи за прогрессом и двигайся к своей цели.</p>
          <button className="hero-button" onClick={onOpenPrograms}>Выбрать тренировку <span>↗</span></button>
        </div>
        <div className="hero-shape" aria-hidden="true"><span>01</span></div>
      </div>
      <div className="section-heading">
        <div><p className="eyebrow">НАЧНИ СЕГОДНЯ</p><h2>Твоя программа</h2></div>
        <button className="text-button" onClick={onOpenPrograms}>Все <span>→</span></button>
      </div>
      {featured ? <ProgramCard program={featured} onClick={() => onOpenProgram(featured)} /> : <div className="empty-card">Загружаем программы…</div>}
      <div className="tip-card"><span className="tip-icon">✳</span><p><strong>Маленький шаг — тоже прогресс.</strong><br />Регулярность важнее идеального плана.</p></div>
    </section>
  );
}

export function Programs({ programs, filter, onFilterChange, onOpenProgram }: {
  programs: Program[];
  filter: 'ALL' | AccessType;
  onFilterChange: (filter: 'ALL' | AccessType) => void;
  onOpenProgram: (program: Program) => void;
}) {
  return (
    <section className="page">
      <PageTitle eyebrow="ДВИГАЙСЯ К ЦЕЛИ" title="Программы" />
      <div className="filter-row" role="tablist" aria-label="Тип программ">
        {([['ALL', 'Все'], ['FREE', 'Бесплатные'], ['PAID', 'Платные']] as const).map(([value, label]) => (
          <button key={value} role="tab" aria-selected={filter === value} className={`filter-chip ${filter === value ? 'selected' : ''}`} onClick={() => onFilterChange(value)}>{label}</button>
        ))}
      </div>
      <div className="program-list">
        {programs.map((program) => <ProgramCard key={program.id} program={program} onClick={() => onOpenProgram(program)} />)}
        {programs.length === 0 && <div className="empty-card">Программ пока нет.</div>}
      </div>
    </section>
  );
}

export function ProgramDetails({ program, workouts, onBack, onRefresh, onStartWorkout, onPurchase, isStartingWorkout, isPurchasing, error }: {
  program: Program;
  workouts: ProgramWorkout[] | null;
  onBack: () => void;
  onRefresh: () => void;
  onStartWorkout: (workout: ProgramWorkout) => void;
  onPurchase: (program: Program) => void;
  isStartingWorkout: boolean;
  isPurchasing: boolean;
  error: string;
}) {
  return (
    <section className="page details-page">
      <button className="back-button" onClick={onBack}>← <span>К программам</span></button>
      <div className={`details-art art-${program.id % 4}`}><span className="art-index">{String(program.id).padStart(2, '0')}</span><span className="details-art-title">TRAIN<br />SMART</span></div>
      <p className="eyebrow">{program.accessType === 'FREE' ? 'БЕСПЛАТНАЯ ПРОГРАММА' : 'ПРОГРАММА · STARS'}</p>
      <h1>{program.title}</h1>
      <p className="details-description">{program.description}</p>
      <div className="details-stats">
        <Stat value={`${program.durationWeeks}`} label="НЕДЕЛЬ" />
        <Stat value={`${program.workoutCount}`} label="ТРЕНИРОВОК" />
        <Stat value={levelLabels[program.difficulty]} label="УРОВЕНЬ" />
      </div>
      {program.accessType === 'PAID' && !workouts ? (
        <div className="purchase-card">
          <div className="locked-card"><span className="lock-icon">⌑</span><div><strong>Открой программу полностью</strong><p>Платёж проходит через Telegram Stars. Доступ подтвердит сервер после получения платежа.</p></div><b>{program.priceStars} ⭐</b></div>
          <button className="primary-button purchase-button" disabled={isPurchasing} onClick={() => onPurchase(program)}>
            {isPurchasing ? 'Создаём счёт…' : `Купить за ${program.priceStars} ⭐`} <span>→</span>
          </button>
          {error && <ErrorState message={error} onRetry={onRefresh} />}
        </div>
      ) : (
        <div className="workout-section">
          <div className="section-heading"><div><p className="eyebrow">ПЛАН ЗАНЯТИЙ</p><h2>В программе</h2></div></div>
          {error && <ErrorState message={error} onRetry={onRefresh} />}
          {!workouts && !error && <LoadingState message="Загружаем занятия…" />}
          {workouts?.map((workout) => (
            <article className="workout-card" key={workout.id}>
              <div className="workout-card-title"><span className="workout-number">{String(workout.sequenceNo).padStart(2, '0')}</span><h3>{workout.title}</h3></div>
              <div className="exercise-list">
                {workout.exercises.map((exercise) => (
                  <div className="exercise-row" key={exercise.id}>
                    <div><strong>{exercise.name}</strong><p>{exercise.sets} подхода · {exercise.reps} повт.</p></div>
                    <span>{exercise.restSeconds}с</span>
                  </div>
                ))}
              </div>
              <button className="primary-button workout-start-button" disabled={isStartingWorkout} onClick={() => onStartWorkout(workout)}>
                {isStartingWorkout ? 'Открываем тренировку…' : 'Начать занятие'} <span>→</span>
              </button>
            </article>
          ))}
        </div>
      )}
    </section>
  );
}