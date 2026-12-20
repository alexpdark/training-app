import { useState } from 'react';
import type { AdminExercise } from '../../api/types';

export default function AdminExerciseRow({ exercise, onSave, onArchive }: {
  exercise: AdminExercise;
  onSave: (values: { name: string; technique: string; mediaUrl: string | null }) => Promise<void>;
  onArchive: () => void;
}) {
  const [values, setValues] = useState({ name: exercise.name, technique: exercise.technique, mediaUrl: exercise.mediaUrl ?? '' });
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');

  return (
    <form className="admin-exercise-row" onSubmit={(event) => {
      event.preventDefault();
      setSaving(true);
      setError('');
      void onSave({ ...values, mediaUrl: values.mediaUrl || null })
        .catch((requestError: unknown) => setError(requestError instanceof Error ? requestError.message : 'Не удалось сохранить упражнение.'))
        .finally(() => setSaving(false));
    }}>
      <strong>{exercise.name}</strong>
      <label>Название<input required maxLength={180} value={values.name} onChange={(event) => setValues((current) => ({ ...current, name: event.target.value }))} /></label>
      <label>Техника<textarea required maxLength={5000} rows={2} value={values.technique} onChange={(event) => setValues((current) => ({ ...current, technique: event.target.value }))} /></label>
      <label>URL медиа<input maxLength={2048} value={values.mediaUrl} onChange={(event) => setValues((current) => ({ ...current, mediaUrl: event.target.value }))} /></label>
      {error && <p className="form-error" role="alert">{error}</p>}
      <div className="custom-form-actions"><button className="primary-button" disabled={saving}>{saving ? '…' : 'Сохранить'}</button><button type="button" className="admin-danger" onClick={onArchive}>Архив</button></div>
    </form>
  );
}