import type { WorkoutSet } from '../../api/types';

export default function WorkoutSetEntry({ set, prescribedReps, weight, reps, saving, onWeightChange, onRepsChange, onToggle }: {
  set: WorkoutSet;
  prescribedReps: string;
  weight: string | number | null;
  reps: string | number | null;
  saving: boolean;
  onWeightChange: (value: string) => void;
  onRepsChange: (value: string) => void;
  onToggle: () => void;
}) {
  return (
    <article className={`session-set ${set.completed ? 'set-complete' : ''}`}>
      <div className="set-number">ПОДХОД {String(set.setNo).padStart(2, '0')}</div>
      <div className="set-inputs">
        <label>Вес, кг<input type="number" min="0" max="9999.99" step="0.1" inputMode="decimal" placeholder="—" value={weight ?? ''} onChange={(event) => onWeightChange(event.target.value)} /></label>
        <label>Повторения<input type="number" min="0" max="32767" inputMode="numeric" placeholder={prescribedReps} value={reps ?? ''} onChange={(event) => onRepsChange(event.target.value)} /></label>
      </div>
      <button className={`set-action ${set.completed ? 'completed' : ''}`} disabled={saving} onClick={onToggle}>
        {saving ? 'Сохраняем…' : set.completed ? '✓ Выполнен · изменить' : 'Отметить подход'}
      </button>
    </article>
  );
}