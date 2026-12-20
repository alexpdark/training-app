import { useState } from 'react';
import type { AdminProgramDetails } from '../../api/types';

type Assignment = AdminProgramDetails['workouts'][number]['exercises'][number];
type AssignmentValues = { sets: number; reps: string; restSeconds: number; recommendedWeightKg: string };

export default function AdminAssignmentRow({ assignment, onSave, onDelete }: {
  assignment: Assignment;
  onSave: (assignment: Assignment, values: AssignmentValues) => Promise<void>;
  onDelete: () => void;
}) {
  const [values, setValues] = useState<AssignmentValues>({
    sets: assignment.sets,
    reps: assignment.reps,
    restSeconds: assignment.restSeconds,
    recommendedWeightKg: assignment.recommendedWeightKg?.toString() ?? '',
  });
  const [saving, setSaving] = useState(false);

  return (
    <form className="admin-assignment-row" onSubmit={(event) => {
      event.preventDefault();
      setSaving(true);
      void onSave(assignment, values).catch(() => undefined).finally(() => setSaving(false));
    }}>
      <strong>{assignment.name}</strong>
      <div className="form-grid"><label>Подходы<input type="number" min={1} max={30} value={values.sets} onChange={(event) => setValues((current) => ({ ...current, sets: Number(event.target.value) }))} /></label><label>Повторения<input value={values.reps} onChange={(event) => setValues((current) => ({ ...current, reps: event.target.value }))} /></label></div>
      <div className="form-grid"><label>Отдых, сек<input type="number" min={0} max={3600} value={values.restSeconds} onChange={(event) => setValues((current) => ({ ...current, restSeconds: Number(event.target.value) }))} /></label><label>Вес, кг<input type="number" min={0} step="0.1" value={values.recommendedWeightKg} onChange={(event) => setValues((current) => ({ ...current, recommendedWeightKg: event.target.value }))} /></label></div>
      <div className="custom-form-actions"><button className="primary-button" disabled={saving}>{saving ? '…' : 'Сохранить'}</button><button type="button" className="admin-danger" onClick={onDelete}>Удалить</button></div>
    </form>
  );
}