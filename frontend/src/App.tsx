import { useCallback, useEffect, useMemo, useRef, useState, type FormEvent, type ReactNode } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import WebApp from '@twa-dev/sdk';
import BrandMark from './components/BrandMark';
import NavIcon, { type AppTab } from './components/NavIcon';
import PageTitle from './components/PageTitle';
import Splash from './components/Splash';
import ProfilePage from './features/profile/ProfilePage';
import AuthFailureScreen from './features/auth/AuthFailureScreen';
import DiaryPage from './features/diary/DiaryPage';
import AdminAssignmentRow from './features/admin/AdminAssignmentRow';
import AdminExerciseRow from './features/admin/AdminExerciseRow';
import { Home, ProgramDetails, Programs } from './features/programs/ProgramCatalog';
import ResumeWorkoutPrompt from './features/workout/ResumeWorkoutPrompt';
import WorkoutSession from './features/workout/WorkoutSession';
import { levelLabels } from './features/labels';
import {
  ApiError,
  archiveAdminExercise,
  archiveAdminProgram,
  assignAdminExercise,
  deleteAdminAssignment,
  deleteAdminWorkout,
  authenticate,
  createAdminExercise,
  createAdminWorkout,
  createPurchaseInvoice,
  completeWorkout,
  getAdminExercises,
  getAdminProgramDetails,
  getAdminPrograms,
  getAdminUsers,
  getCurrentUser,
  getProgramWorkouts,
  getPrograms,
  getProfile,
  getActiveWorkout,
  getAuthSession,
  onAuthSessionChange,
  setTelegramInitDataProvider,
  updateAdminAssignment,
  updateAdminExercise,
  saveProfile,
  saveAdminProgram,
  startCustomWorkout,
  startWorkout,
  type AccessType,
  type AdminExercise,
  type AdminProgramDetails,
  type AdminProgramInput,
  type AdminUser,
  type CustomExerciseInput,
  type FitnessLevel,
  type Program,
  type ProgramWorkout,
  type Profile,
  type ProfileInput,
  type Workout,
} from './api/index';

type AuthState = 'loading' | 'ready' | 'failed';
const tabLabels: Record<AppTab, string> = {
  home: 'Главная', programs: 'Тренировки', diary: 'Дневник', profile: 'Профиль', admin: 'Админ',
};

function App() {
  const [authState, setAuthState] = useState<AuthState>('loading');
  const [token, setToken] = useState<string | null>(null);
  const [isAdmin, setIsAdmin] = useState(false);
  const [profile, setProfile] = useState<Profile | null>(null);
  const [programs, setPrograms] = useState<Program[]>([]);
  const [tab, setTab] = useState<AppTab>('home');
  const [selectedProgram, setSelectedProgram] = useState<Program | null>(null);
  const [programWorkouts, setProgramWorkouts] = useState<ProgramWorkout[] | null>(null);
  const [activeWorkout, setActiveWorkout] = useState<Workout | null>(null);
  const [pendingWorkout, setPendingWorkout] = useState<Workout | null>(null);
  const [programFilter, setProgramFilter] = useState<'ALL' | AccessType>('ALL');
  const [pageError, setPageError] = useState('');
  const [isSavingProfile, setIsSavingProfile] = useState(false);
  const [isStartingWorkout, setIsStartingWorkout] = useState(false);
  const [isPurchasing, setIsPurchasing] = useState(false);
  const initialized = useRef(false);
  const navigate = useNavigate();
  const location = useLocation();

  const loadProgramCatalog = useCallback(async () => {
    const result = await getPrograms();
    setPrograms(result);
  }, []);

  const authenticateUser = useCallback(async () => {
    setAuthState('loading');
    setPageError('');
    setTelegramInitDataProvider(() => WebApp.initData);
    const storedSession = getAuthSession();
    if (!storedSession && !WebApp.initData) {
      setAuthState('failed');
      setPageError('Откройте приложение через Telegram, чтобы выполнить вход.');
      return;
    }

    try {
      WebApp.ready();
      WebApp.expand();
      const accessToken = storedSession
        ? storedSession.accessToken
        : (await authenticate(WebApp.initData)).accessToken;
      const currentUser = await getCurrentUser(accessToken);
      const currentAccessToken = getAuthSession()?.accessToken ?? accessToken;
      setToken(currentAccessToken);
      setIsAdmin(currentUser.role === 'ADMIN');
      setAuthState('ready');
      if (currentUser.profileComplete) {
        try {
          setProfile(await getProfile(currentAccessToken));
        } catch (error) {
          if (!(error instanceof ApiError && error.status === 404)) throw error;
          setProfile(null);
        }
      } else {
        setProfile(null);
      }
      try {
        setPendingWorkout(await getActiveWorkout(currentAccessToken));
      } catch (activeWorkoutError) {
        setPageError(activeWorkoutError instanceof Error
          ? activeWorkoutError.message
          : 'Не удалось проверить незавершённую тренировку.');
      }
    } catch (error) {
      setAuthState('failed');
      setPageError(error instanceof Error ? error.message : 'Не удалось выполнить вход.');
    }
  }, []);

  useEffect(() => {
    const route = location.pathname.split('/')[1] || 'home';
    if (['home', 'programs', 'diary', 'profile', 'admin'].includes(route)) setTab(route as AppTab);
  }, [location.pathname]);

  useEffect(() => {
    const workoutRoute = location.pathname.match(/^\/programs\/(\d+)$/);
    if (!workoutRoute) {
      setSelectedProgram(null);
      return;
    }
    const program = programs.find((item) => item.id === Number(workoutRoute[1]));
    if (!program || selectedProgram?.id === program.id) return;
    setSelectedProgram(program);
    setProgramWorkouts(null);
    if (program.accessType === 'FREE' && token) {
      void getProgramWorkouts(token, program.id).then(setProgramWorkouts).catch((error: unknown) => {
        setPageError(error instanceof Error ? error.message : 'Не удалось загрузить программу.');
      });
    }
  }, [location.pathname, programs, selectedProgram?.id, token]);

  useEffect(() => {
    const handleBack = () => {
      if (activeWorkout) return;
      if (selectedProgram) {
        setSelectedProgram(null);
        navigate('/programs');
        return;
      }
      navigate('/');
    };
    if (location.pathname !== '/' && !activeWorkout) {
      WebApp.BackButton.show();
      WebApp.BackButton.onClick(handleBack);
    } else {
      WebApp.BackButton.hide();
    }
    return () => { WebApp.BackButton.offClick(handleBack); };
  }, [activeWorkout, location.pathname, navigate, selectedProgram]);

  useEffect(() => {
    if (initialized.current) return;
    initialized.current = true;
    const unsubscribe = onAuthSessionChange((session) => setToken(session?.accessToken ?? null));
    void authenticateUser();
    void loadProgramCatalog().catch((error: unknown) => {
      setPageError(error instanceof Error ? error.message : 'Не удалось загрузить программы.');
    });

    const theme = WebApp.themeParams;
    if (theme.bg_color) document.documentElement.style.setProperty('--tg-bg', theme.bg_color);
    if (theme.text_color) document.documentElement.style.setProperty('--tg-text', theme.text_color);
    if (theme.hint_color) document.documentElement.style.setProperty('--tg-hint', theme.hint_color);
    if (theme.button_color) document.documentElement.style.setProperty('--tg-button', theme.button_color);
    return unsubscribe;
  }, [authenticateUser, loadProgramCatalog]);

  const visiblePrograms = useMemo(
    () => programs.filter((program) => programFilter === 'ALL' || program.accessType === programFilter),
    [programFilter, programs],
  );

  async function openProgram(program: Program) {
    setSelectedProgram(program);
    setProgramWorkouts(null);
    setPageError('');
    navigate(`/programs/${program.id}`);
    if (program.accessType === 'FREE' && token) {
      try {
        setProgramWorkouts(await getProgramWorkouts(token, program.id));
      } catch (error) {
        setPageError(error instanceof Error ? error.message : 'Не удалось загрузить программу.');
      }
    }
  }

  async function handleStartWorkout(programWorkout: ProgramWorkout) {
    if (!token) return;
    setIsStartingWorkout(true);
    setPageError('');
    try {
      setActiveWorkout(await startWorkout(token, programWorkout.id));
      setPendingWorkout(null);
    } catch (error) {
      setPageError(error instanceof Error ? error.message : 'Не удалось начать тренировку.');
    } finally {
      setIsStartingWorkout(false);
    }
  }

  async function handlePurchaseProgram(program: Program) {
    if (!token) return;
    setPageError('');
    setIsPurchasing(true);
    try {
      const invoice = await createPurchaseInvoice(token, program.id);
      WebApp.openInvoice(invoice.invoiceLink, (status) => {
        if (status === 'paid') {
          setPageError('Платёж подтверждён. Получаем доступ к программе…');
          void retryProgramAccess(token, program.id, 5).then((workouts) => {
            setProgramWorkouts(workouts);
            setPageError('');
          }).catch(() => {
            setPageError('Платёж принят Telegram. Доступ появится после подтверждения платежа сервером.');
          });
        } else if (status === 'failed') {
          setPageError('Telegram не завершил платёж. Попробуйте ещё раз.');
        }
      });
    } catch (error) {
      setPageError(error instanceof Error ? error.message : 'Не удалось создать счёт Telegram Stars.');
    } finally {
      setIsPurchasing(false);
    }
  }

  async function handleStartCustomWorkout(title: string, exercises: CustomExerciseInput[]) {
    if (!token) return;
    setPageError('');
    try {
      setActiveWorkout(await startCustomWorkout(token, title, exercises));
      setPendingWorkout(null);
    } catch (error) {
      setPageError(error instanceof Error ? error.message : 'Не удалось создать тренировку.');
      throw error;
    }
  }

  async function handleCompleteWorkout(workoutId: number) {
    if (!token) return;
    setPageError('');
    try {
      await completeWorkout(token, workoutId);
      setActiveWorkout(null);
      setSelectedProgram(null);
      setTab('diary');
      navigate('/diary');
    } catch (error) {
      setPageError(error instanceof Error ? error.message : 'Не удалось завершить тренировку.');
      throw error;
    }
  }

  async function handleSaveProfile(event: FormEvent<HTMLFormElement>, values: ProfileInput) {
    event.preventDefault();
    if (!token) return;
    setIsSavingProfile(true);
    setPageError('');
    try {
      setProfile(await saveProfile(token, values));
    } catch (error) {
      setPageError(error instanceof Error ? error.message : 'Не удалось сохранить профиль.');
    } finally {
      setIsSavingProfile(false);
    }
  }

  if (authState === 'loading') {
    return <Splash message="Подключаемся к Fitness Platform" />;
  }

  if (authState === 'failed') {
    return <AuthFailureScreen message={pageError} canRetry={Boolean(WebApp.initData)} onRetry={() => void authenticateUser()} />;
  }

  if (activeWorkout && token) {
    return (
      <WorkoutSession
        key={activeWorkout.id}
        token={token}
        workout={activeWorkout}
        onChange={setActiveWorkout}
        onComplete={() => handleCompleteWorkout(activeWorkout.id)}
      />
    );
  }

  if (pendingWorkout && token) {
    return <ResumeWorkoutPrompt workout={pendingWorkout}
      onResume={() => { setActiveWorkout(pendingWorkout); setPendingWorkout(null); }}
      onLater={() => setPendingWorkout(null)} />;
  }

  if (selectedProgram) {
    return (
      <AppShell activeTab="programs" onNavigate={(nextTab) => {
        setSelectedProgram(null);
        setTab(nextTab);
        navigate(nextTab === 'home' ? '/' : `/${nextTab}`);
      }} isAdmin={isAdmin}>
        <ProgramDetails
          program={selectedProgram}
          workouts={programWorkouts}
          onBack={() => { setSelectedProgram(null); navigate('/programs'); }}
          onRefresh={() => void openProgram(selectedProgram)}
          onStartWorkout={handleStartWorkout}
          onPurchase={handlePurchaseProgram}
          isStartingWorkout={isStartingWorkout}
          isPurchasing={isPurchasing}
          error={pageError}
        />
      </AppShell>
    );
  }

  return (
    <AppShell activeTab={tab} onNavigate={(nextTab) => {
      setSelectedProgram(null);
      setTab(nextTab);
      navigate(nextTab === 'home' ? '/' : `/${nextTab}`);
    }} isAdmin={isAdmin}>
      {pageError && <div className="inline-error" role="alert">{pageError}<button onClick={() => setPageError('')} aria-label="Закрыть">×</button></div>}
      {tab === 'home' && <Home profile={profile} programs={programs} onOpenPrograms={() => navigate('/programs')} onOpenProgram={openProgram} />}
      {tab === 'programs' && (
        <Programs
          programs={visiblePrograms}
          filter={programFilter}
          onFilterChange={setProgramFilter}
          onOpenProgram={openProgram}
        />
      )}
      {tab === 'diary' && token && <DiaryPage token={token} onStartCustomWorkout={handleStartCustomWorkout} />}
      {tab === 'profile' && (
        <ProfilePage
          profile={profile}
          isSaving={isSavingProfile}
          onSave={handleSaveProfile}
        />
      )}
      {tab === 'admin' && isAdmin && token && <AdminPage token={token} />}
    </AppShell>
  );
}

async function retryProgramAccess(token: string, programId: number, attempts: number): Promise<ProgramWorkout[]> {
  for (let attempt = 0; attempt < attempts; attempt++) {
    try {
      return await getProgramWorkouts(token, programId);
    } catch (error) {
      if (attempt === attempts - 1) throw error;
      await new Promise((resolve) => window.setTimeout(resolve, 1200));
    }
  }
  throw new Error('Program access is not available yet.');
}

function AppShell({ activeTab, onNavigate, isAdmin, children }: { activeTab: AppTab; onNavigate: (tab: AppTab) => void; isAdmin: boolean; children: ReactNode }) {
  return (
    <div className="app-shell">
      <header className="topbar">
        <div className="brand"><BrandMark /><span>FITNESS<span className="brand-accent">.</span></span></div>
        <span className="topbar-tag">ТВОЯ ПЛАТФОРМА</span>
      </header>
      <main className="content">{children}</main>
      <nav className={`bottom-nav ${isAdmin ? 'bottom-nav-admin' : ''}`} aria-label="Основная навигация">
        {(['home', 'programs', 'diary', 'profile', ...(isAdmin ? ['admin' as const] : [])] as const).map((item) => (
          <button key={item} className={`nav-item ${activeTab === item ? 'active' : ''}`} onClick={() => onNavigate(item)}>
            <NavIcon tab={item} />
            <span>{tabLabels[item]}</span>
          </button>
        ))}
      </nav>
    </div>
  );
}

function AdminPage({ token }: { token: string }) {
  const [programs, setPrograms] = useState<Program[]>([]);
  const [users, setUsers] = useState<AdminUser[]>([]);
  const [exercises, setExercises] = useState<AdminExercise[]>([]);
  const [selected, setSelected] = useState<AdminProgramDetails | null>(null);
  const [editing, setEditing] = useState<AdminProgramDetails | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const reload = useCallback(async () => {
    const [programPage, userPage, exercisePage] = await Promise.all([
      getAdminPrograms(token),
      getAdminUsers(token),
      getAdminExercises(token),
    ]);
    setPrograms(programPage.content);
    setUsers(userPage.content);
    setExercises(exercisePage.content);
  }, [token]);

  useEffect(() => {
    void reload().catch((requestError: unknown) => {
      setError(requestError instanceof Error ? requestError.message : 'Не удалось загрузить панель администратора.');
    }).finally(() => setLoading(false));
  }, [reload]);

  async function openProgram(program: Program) {
    setError('');
    try {
      setSelected(await getAdminProgramDetails(token, program.id));
      setEditing(null);
    } catch (requestError) {
      setError(requestError instanceof Error ? requestError.message : 'Не удалось открыть программу.');
    }
  }

  async function saveProgram(values: AdminProgramInput, id?: number) {
    try {
      await saveAdminProgram(token, values, id);
      setEditing(null);
      await reload();
      if (id) setSelected(await getAdminProgramDetails(token, id));
    } catch (requestError) {
      setError(requestError instanceof Error ? requestError.message : 'Не удалось сохранить программу.');
      throw requestError;
    }
  }

  async function archiveProgram(id: number) {
    setError('');
    try {
      await archiveAdminProgram(token, id);
      setSelected(null);
      await reload();
    } catch (requestError) {
      setError(requestError instanceof Error ? requestError.message : 'Не удалось архивировать программу.');
    }
  }

  async function refreshDetails(programId: number) {
    setSelected(await getAdminProgramDetails(token, programId));
    await reload();
  }

  async function createWorkout(programId: number, title: string) {
    try {
      await createAdminWorkout(token, programId, title);
      await refreshDetails(programId);
    } catch (requestError) {
      setError(requestError instanceof Error ? requestError.message : 'Не удалось добавить тренировку.');
      throw requestError;
    }
  }

  async function addExercise(exercise: { name: string; technique: string; mediaUrl: string | null }) {
    try {
      await createAdminExercise(token, exercise);
      await reload();
    } catch (requestError) {
      setError(requestError instanceof Error ? requestError.message : 'Не удалось добавить упражнение.');
      throw requestError;
    }
  }

  async function saveExercise(id: number, exercise: { name: string; technique: string; mediaUrl: string | null }) {
    try {
      await updateAdminExercise(token, id, exercise);
      await reload();
      if (selected) await refreshDetails(selected.program.id);
    } catch (requestError) {
      setError(requestError instanceof Error ? requestError.message : 'Не удалось изменить упражнение.');
      throw requestError;
    }
  }

  async function archiveExercise(id: number) {
    try {
      await archiveAdminExercise(token, id);
      await reload();
      if (selected) await refreshDetails(selected.program.id);
    } catch (requestError) {
      setError(requestError instanceof Error ? requestError.message : 'Не удалось архивировать упражнение.');
    }
  }

  return (
    <section className="page admin-page">
      <PageTitle eyebrow="УПРАВЛЕНИЕ ПЛАТФОРМОЙ" title="Админ-панель" />
      <p className="page-intro">Доступ доступен только аккаунтам с ролью ADMIN.</p>
      {error && <div className="inline-error" role="alert">{error}<button onClick={() => setError('')} aria-label="Закрыть">×</button></div>}
      {loading ? <div className="empty-card">Загружаем данные…</div> : (
        <>
          <div className="admin-summary"><strong>{users.length}</strong><span>пользователей</span><strong>{programs.length}</strong><span>программ</span></div>
          {editing ? (
            <AdminProgramForm
              key={editing.program.id}
              initial={{
                title: editing.program.title,
                description: editing.program.description,
                coverUrl: editing.program.coverUrl,
                difficulty: editing.program.difficulty,
                durationWeeks: editing.program.durationWeeks,
                accessType: editing.program.accessType,
                priceStars: editing.program.priceStars,
                published: editing.published,
              }}
              onCancel={() => setEditing(null)}
              onSave={(values) => saveProgram(values, editing.program.id)}
            />
          ) : selected ? (
            <AdminProgramEditor
              key={selected.program.id}
              token={token}
              details={selected}
              exercises={exercises}
              onBack={() => setSelected(null)}
              onEdit={() => setEditing(selected)}
              onArchive={() => void archiveProgram(selected.program.id)}
              onCreateWorkout={(title) => createWorkout(selected.program.id, title)}
              onDeleteWorkout={async (workoutId) => {
                try {
                  await deleteAdminWorkout(token, workoutId);
                  await refreshDetails(selected.program.id);
                } catch (requestError) {
                  setError(requestError instanceof Error ? requestError.message : 'Не удалось удалить занятие.');
                }
              }}
              onAddExercise={addExercise}
              onSaveExercise={saveExercise}
              onArchiveExercise={archiveExercise}
              onRefresh={() => void refreshDetails(selected.program.id)}
              onError={setError}
            />
          ) : (
            <>
              <AdminProgramForm onSave={(values) => saveProgram(values)} />
              <div className="section-heading diary-section-heading"><div><p className="eyebrow">КАТАЛОГ И КОНТЕНТ</p><h2>Программы</h2></div></div>
              <div className="admin-program-list">
                {programs.map((program) => (
                  <button className="admin-program-row" key={program.id} onClick={() => void openProgram(program)}>
                    <span><strong>{program.title}</strong><small>{program.accessType === 'FREE' ? 'Бесплатная' : `${program.priceStars} Stars`} · {program.workoutCount} занятий</small></span>
                    <b>→</b>
                  </button>
                ))}
                {programs.length === 0 && <div className="empty-card">В каталоге пока нет программ.</div>}
              </div>
              <div className="section-heading diary-section-heading"><div><p className="eyebrow">АККАУНТЫ</p><h2>Пользователи</h2></div></div>
              <div className="admin-user-list">
                {users.map((user) => <div className="admin-user-row" key={user.id}><strong>{user.name || `Telegram ${user.telegramUserId}`}</strong><span>{user.role}</span></div>)}
              </div>
            </>
          )}
        </>
      )}
    </section>
  );
}

function AdminProgramForm({ initial, onSave, onCancel }: {
  initial?: AdminProgramInput;
  onSave: (values: AdminProgramInput) => Promise<void>;
  onCancel?: () => void;
}) {
  const [values, setValues] = useState<AdminProgramInput>(initial ?? {
    title: '',
    description: '',
    coverUrl: null,
    difficulty: 'BEGINNER',
    durationWeeks: 4,
    accessType: 'FREE',
    priceStars: 0,
    published: false,
  });
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');

  function update<K extends keyof AdminProgramInput>(key: K, value: AdminProgramInput[K]) {
    setValues((current) => ({ ...current, [key]: value }));
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSaving(true);
    setError('');
    try {
      await onSave(values);
    } catch (requestError) {
      setError(requestError instanceof Error ? requestError.message : 'Не удалось сохранить программу.');
    } finally {
      setSaving(false);
    }
  }

  return (
    <form className="admin-form" onSubmit={(event) => void submit(event)}>
      <div className="admin-form-heading"><h2>{initial ? 'Параметры программы' : 'Новая программа'}</h2>{onCancel && <button type="button" onClick={onCancel}>Отмена</button>}</div>
      <label>Название<input required maxLength={180} value={values.title} onChange={(event) => update('title', event.target.value)} /></label>
      <label>Описание<textarea required maxLength={10000} rows={3} value={values.description} onChange={(event) => update('description', event.target.value)} /></label>
      <label>URL обложки<input maxLength={2048} value={values.coverUrl ?? ''} onChange={(event) => update('coverUrl', event.target.value || null)} /></label>
      <div className="form-grid">
        <label>Доступ<select value={values.accessType} onChange={(event) => {
          const accessType = event.target.value as AccessType;
          setValues((current) => ({ ...current, accessType, priceStars: accessType === 'FREE' ? 0 : Math.max(current.priceStars, 1) }));
        }}><option value="FREE">Бесплатно</option><option value="PAID">Платно</option></select></label>
        <label>Сложность<select value={values.difficulty} onChange={(event) => update('difficulty', event.target.value as FitnessLevel)}>{Object.entries(levelLabels).map(([key, label]) => <option value={key} key={key}>{label}</option>)}</select></label>
      </div>
      <div className="form-grid">
        <label>Длительность, недель<input type="number" min={1} max={104} required value={values.durationWeeks} onChange={(event) => update('durationWeeks', Number(event.target.value))} /></label>
        <label>Цена, Stars<input type="number" min={values.accessType === 'FREE' ? 0 : 1} max={100000} required disabled={values.accessType === 'FREE'} value={values.priceStars} onChange={(event) => update('priceStars', Number(event.target.value))} /></label>
      </div>
      <label className="admin-publish"><input type="checkbox" checked={values.published} onChange={(event) => update('published', event.target.checked)} /> Опубликовать программу</label>
      {error && <p className="form-error" role="alert">{error}</p>}
      <button className="primary-button" disabled={saving}>{saving ? 'Сохраняем…' : initial ? 'Сохранить параметры' : 'Создать программу'}</button>
    </form>
  );
}

function AdminProgramEditor({ token, details, exercises, onBack, onEdit, onArchive, onCreateWorkout, onDeleteWorkout, onAddExercise, onSaveExercise, onArchiveExercise, onRefresh, onError }: {
  token: string;
  details: AdminProgramDetails;
  exercises: AdminExercise[];
  onBack: () => void;
  onEdit: () => void;
  onArchive: () => void;
  onCreateWorkout: (title: string) => Promise<void>;
  onDeleteWorkout: (workoutId: number) => Promise<void>;
  onAddExercise: (exercise: { name: string; technique: string; mediaUrl: string | null }) => Promise<void>;
  onSaveExercise: (id: number, exercise: { name: string; technique: string; mediaUrl: string | null }) => Promise<void>;
  onArchiveExercise: (id: number) => void;
  onRefresh: () => void;
  onError: (message: string) => void;
}) {
  const [workoutTitle, setWorkoutTitle] = useState('');
  const [selectedWorkoutId, setSelectedWorkoutId] = useState<number | null>(details.workouts[0]?.id ?? null);
  const [selectedExerciseId, setSelectedExerciseId] = useState<number | null>(exercises[0]?.id ?? null);
  const [assignment, setAssignment] = useState({ sets: 3, reps: '8-12', restSeconds: 60, recommendedWeightKg: '' });
  const [newExercise, setNewExercise] = useState({ name: '', technique: '', mediaUrl: '' });
  const [busy, setBusy] = useState(false);
  const programId = details.program.id;

  async function createWorkout(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusy(true);
    try {
      await onCreateWorkout(workoutTitle);
      setWorkoutTitle('');
    } catch {
      onError('Не удалось создать занятие для программы.');
    } finally {
      setBusy(false);
    }
  }

  async function addAssignment(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!selectedWorkoutId || !selectedExerciseId) return;
    setBusy(true);
    try {
      await assignAdminExercise(token, selectedWorkoutId, {
        exerciseId: selectedExerciseId,
        ...assignment,
        recommendedWeightKg: assignment.recommendedWeightKg ? Number(assignment.recommendedWeightKg) : null,
      });
      onRefresh();
    } catch (requestError) {
      onError(requestError instanceof Error ? requestError.message : 'Не удалось добавить упражнение в занятие.');
    } finally {
      setBusy(false);
    }
  }

  async function submitExercise(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusy(true);
    try {
      await onAddExercise({ ...newExercise, mediaUrl: newExercise.mediaUrl || null });
      setNewExercise({ name: '', technique: '', mediaUrl: '' });
    } catch {
      onError('Не удалось создать упражнение.');
    } finally {
      setBusy(false);
    }
  }

  async function saveAssignment(item: AdminProgramDetails['workouts'][number]['exercises'][number], values: { sets: number; reps: string; restSeconds: number; recommendedWeightKg: string }) {
    try {
      await updateAdminAssignment(token, item.id, {
        sets: values.sets,
        reps: values.reps,
        restSeconds: values.restSeconds,
        recommendedWeightKg: values.recommendedWeightKg ? Number(values.recommendedWeightKg) : null,
      });
      onRefresh();
    } catch (requestError) {
      onError(requestError instanceof Error ? requestError.message : 'Не удалось изменить назначение.');
      throw requestError;
    }
  }

  async function removeAssignment(id: number) {
    try {
      await deleteAdminAssignment(token, id);
      onRefresh();
    } catch (requestError) {
      onError(requestError instanceof Error ? requestError.message : 'Не удалось удалить назначение.');
    }
  }

  return (
    <div className="admin-editor">
      <button className="back-button" onClick={onBack}>← <span>К списку программ</span></button>
      <div className="admin-detail-heading"><div><p className="eyebrow">{details.published ? 'ОПУБЛИКОВАНА' : 'ЧЕРНОВИК'}</p><h2>{details.program.title}</h2></div><div><button onClick={onEdit}>Изменить</button><button className="admin-danger" onClick={onArchive}>Архив</button></div></div>
      <AdminProgramForm
        key={`inline-${programId}`}
        initial={{
          title: details.program.title,
          description: details.program.description,
          coverUrl: details.program.coverUrl,
          difficulty: details.program.difficulty,
          durationWeeks: details.program.durationWeeks,
          accessType: details.program.accessType,
          priceStars: details.program.priceStars,
          published: details.published,
        }}
        onSave={async (values) => {
          await saveAdminProgram(token, values, programId);
          onRefresh();
        }}
      />
      <form className="admin-form" onSubmit={(event) => void createWorkout(event)}>
        <h3>Занятия программы</h3>
        <label>Новое занятие<input required maxLength={180} value={workoutTitle} onChange={(event) => setWorkoutTitle(event.target.value)} placeholder="Тренировка A" /></label>
        <button className="primary-button" disabled={busy}>Добавить занятие</button>
      </form>
      <div className="admin-workouts">
        {details.workouts.map((workout) => (
          <article className="admin-workout-card" key={workout.id}>
            <div className="admin-form-heading"><h3>{workout.title}</h3><div><span>{workout.exercises.length} упражнений</span><button type="button" className="admin-danger" onClick={() => void onDeleteWorkout(workout.id)}>Удалить занятие</button></div></div>
            {workout.exercises.map((item) => (
              <AdminAssignmentRow key={item.id} assignment={item} onSave={saveAssignment} onDelete={() => void removeAssignment(item.id)} />
            ))}
            <form className="admin-assignment-form" onSubmit={(event) => void addAssignment(event)}>
              <h4>Добавить упражнение</h4>
              <label>Занятие<select value={selectedWorkoutId ?? ''} onChange={(event) => setSelectedWorkoutId(Number(event.target.value) || null)}>{details.workouts.map((item) => <option value={item.id} key={item.id}>{item.title}</option>)}</select></label>
              <label>Упражнение<select value={selectedExerciseId ?? ''} onChange={(event) => setSelectedExerciseId(Number(event.target.value) || null)}>{exercises.map((exercise) => <option value={exercise.id} key={exercise.id}>{exercise.name}</option>)}</select></label>
              <div className="form-grid"><label>Подходы<input type="number" min={1} max={30} value={assignment.sets} onChange={(event) => setAssignment((current) => ({ ...current, sets: Number(event.target.value) }))} /></label><label>Повторения<input value={assignment.reps} onChange={(event) => setAssignment((current) => ({ ...current, reps: event.target.value }))} /></label></div>
              <div className="form-grid"><label>Отдых, сек<input type="number" min={0} max={3600} value={assignment.restSeconds} onChange={(event) => setAssignment((current) => ({ ...current, restSeconds: Number(event.target.value) }))} /></label><label>Вес, кг<input type="number" min={0} step="0.1" value={assignment.recommendedWeightKg} onChange={(event) => setAssignment((current) => ({ ...current, recommendedWeightKg: event.target.value }))} /></label></div>
              <button className="primary-button" disabled={busy || !selectedExerciseId}>Добавить в занятие</button>
            </form>
          </article>
        ))}
      </div>
      <form className="admin-form" onSubmit={(event) => void submitExercise(event)}>
        <h3>Новый элемент в справочник упражнений</h3>
        <label>Название<input required maxLength={180} value={newExercise.name} onChange={(event) => setNewExercise((current) => ({ ...current, name: event.target.value }))} /></label>
        <label>Техника<textarea required maxLength={5000} rows={3} value={newExercise.technique} onChange={(event) => setNewExercise((current) => ({ ...current, technique: event.target.value }))} /></label>
        <label>URL медиа<input maxLength={2048} value={newExercise.mediaUrl} onChange={(event) => setNewExercise((current) => ({ ...current, mediaUrl: event.target.value }))} /></label>
        <button className="primary-button" disabled={busy}>Создать упражнение</button>
      </form>
      <div className="admin-form">
        <h3>Справочник упражнений</h3>
        {exercises.map((exercise) => (
          <AdminExerciseRow key={exercise.id} exercise={exercise}
            onSave={(values) => onSaveExercise(exercise.id, values)}
            onArchive={() => onArchiveExercise(exercise.id)} />
        ))}
        {exercises.length === 0 && <p className="muted">Упражнений пока нет.</p>}
      </div>
    </div>
  );
}

export default App;
