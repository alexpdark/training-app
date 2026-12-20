import { useEffect, useState, type FormEvent } from 'react';
import PageTitle from '../../components/PageTitle';
import { goalLabels, levelLabels } from '../labels';
import type { FitnessLevel, Gender, Profile, ProfileInput, TrainingGoal } from '../../api/types';

const defaultProfile: ProfileInput = {
  name: '', gender: 'PREFER_NOT_TO_SAY', age: 25, heightCm: 170, weightKg: 70,
  trainingGoal: 'GENERAL_FITNESS', fitnessLevel: 'BEGINNER',
};

export default function ProfilePage({ profile, isSaving, onSave }: {
  profile: Profile | null;
  isSaving: boolean;
  onSave: (event: FormEvent<HTMLFormElement>, values: ProfileInput) => Promise<void>;
}) {
  const [values, setValues] = useState<ProfileInput>(profile ? {
    name: profile.name,
    gender: profile.gender,
    age: profile.age,
    heightCm: profile.heightCm,
    weightKg: profile.weightKg ?? defaultProfile.weightKg,
    trainingGoal: profile.trainingGoal,
    fitnessLevel: profile.fitnessLevel,
  } : defaultProfile);

  useEffect(() => {
    if (!profile) return;
    setValues({
      name: profile.name,
      gender: profile.gender,
      age: profile.age,
      heightCm: profile.heightCm,
      weightKg: profile.weightKg ?? defaultProfile.weightKg,
      trainingGoal: profile.trainingGoal,
      fitnessLevel: profile.fitnessLevel,
    });
  }, [profile]);

  function set<K extends keyof ProfileInput>(key: K, value: ProfileInput[K]) {
    setValues((current) => ({ ...current, [key]: value }));
  }

  return (
    <section className="page profile-page">
      <PageTitle eyebrow={profile ? 'ТВОИ ДАННЫЕ' : 'ПЕРВЫЙ ШАГ'} title={profile ? 'Профиль' : 'Расскажи о себе'} />
      <p className="page-intro">{profile ? 'Держи данные и цель в актуальном состоянии.' : 'Заполни короткую анкету — это поможет подобрать подходящую нагрузку.'}</p>
      {profile && <div className="profile-summary"><div className="profile-avatar">{profile.name.slice(0, 1).toUpperCase()}</div><div><strong>{profile.name}</strong><p>{goalLabels[profile.trainingGoal]}</p></div></div>}
      <form className="profile-form" onSubmit={(event) => void onSave(event, values)}>
        <label>Имя<input required maxLength={120} value={values.name} onChange={(event) => set('name', event.target.value)} placeholder="Как к тебе обращаться" /></label>
        <div className="form-grid">
          <label>Пол<select value={values.gender} onChange={(event) => set('gender', event.target.value as Gender)}><option value="PREFER_NOT_TO_SAY">Не указывать</option><option value="FEMALE">Женский</option><option value="MALE">Мужской</option><option value="OTHER">Другой</option></select></label>
          <label>Возраст<input required min={13} max={120} type="number" value={values.age} onChange={(event) => set('age', Number(event.target.value))} /></label>
        </div>
        <div className="form-grid">
          <label>Рост, см<input required min={80} max={250} type="number" value={values.heightCm} onChange={(event) => set('heightCm', Number(event.target.value))} /></label>
          <label>Вес, кг<input required min={20} max={500} step="0.1" type="number" value={values.weightKg} onChange={(event) => set('weightKg', Number(event.target.value))} /></label>
        </div>
        <label>Цель тренировок<select value={values.trainingGoal} onChange={(event) => set('trainingGoal', event.target.value as TrainingGoal)}>{Object.entries(goalLabels).map(([key, label]) => <option value={key} key={key}>{label}</option>)}</select></label>
        <label>Уровень подготовки<select value={values.fitnessLevel} onChange={(event) => set('fitnessLevel', event.target.value as FitnessLevel)}>{Object.entries(levelLabels).map(([key, label]) => <option value={key} key={key}>{label}</option>)}</select></label>
        <button className="primary-button save-button" type="submit" disabled={isSaving}>{isSaving ? 'Сохраняем…' : profile ? 'Сохранить изменения' : 'Сохранить профиль'} <span>→</span></button>
      </form>
    </section>
  );
}