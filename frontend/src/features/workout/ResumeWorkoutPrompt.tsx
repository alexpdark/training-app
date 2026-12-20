import type { Workout } from '../../api/types';

export default function ResumeWorkoutPrompt({ workout, onResume, onLater }: {
  workout: Workout;
  onResume: () => void;
  onLater: () => void;
}) {
  return (
    <div className="resume-workout-backdrop">
      <section className="resume-workout-dialog" role="dialog" aria-modal="true" aria-labelledby="resume-title">
        <p className="eyebrow">НЕЗАВЕРШЁННОЕ ЗАНЯТИЕ</p>
        <h2 id="resume-title">Продолжить тренировку?</h2>
        <p>{workout.title}</p>
        <button className="primary-button" onClick={onResume}>Продолжить →</button>
        <button className="cancel-custom" onClick={onLater}>Позже</button>
      </section>
    </div>
  );
}