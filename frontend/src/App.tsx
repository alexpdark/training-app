import { useCallback, useEffect, useMemo, useRef, useState, type FormEvent, type ReactNode } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import WebApp from '@twa-dev/sdk';
import {
  ApiError,
  archiveAdminExercise,
  archiveAdminProgram,
  assignAdminExercise,
  deleteAdminAssignment,
  deleteAdminWorkout,
  addWorkoutNote,
  authenticate,
  addWorkoutSet,
  createAdminExercise,
  createAdminWorkout,
  createPurchaseInvoice,
  completeWorkout,
  getAdminExercises,
  getAdminProgramDetails,
  getAdminPrograms,
  getAdminUsers,
  getCurrentUser,
  getActiveWorkout,
  getPersonalRecords,
  getProgramWorkouts,
  getPrograms,
  getProfile,
  getWeightHistory,
  getWorkoutHistory,
  getWorkoutSummary,
  updateAdminAssignment,
  updateAdminExercise,
  saveProfile,
  saveAdminProgram,
  startCustomWorkout,
  startWorkout,
  setTelegramInitDataProvider,
  updateWorkoutExercise,
  updateWorkoutSet,
  type AccessType,
  type AdminExercise,
  type AdminProgramDetails,
  type AdminProgramInput,
  type AdminUser,
  type BodyWeightEntry,
  type CustomExerciseInput,
  type FitnessLevel,
  type Gender,
  type PersonalRecord,
  type Program,
  type ProgramWorkout,
  type Profile,
  type ProfileInput,
  type TrainingGoal,
  type Workout,
  type WorkoutExercise,
  type WorkoutSummary,
} from './api';
import ResumeWorkoutPrompt from './features/workout/ResumeWorkoutPrompt';

type Tab = 'home' | 'programs' | 'diary' | 'profile';
type AppTab = Tab | 'admin';
type AuthState = 'loading' | 'ready' | 'failed';

function tabFromPath(path: string): AppTab {
  if (path.startsWith('/programs')) return 'programs';
  if (path.startsWith('/diary')) return 'diary';
  if (path.startsWith('/profile')) return 'profile';
  if (path.startsWith('/admin')) return 'admin';
  return 'home';
}

const tabLabels: Record<AppTab, string> = {
  home: 'Главная',
  programs: 'Тренировки',
  diary: 'Дневник',
  profile: 'Профиль',
  admin: 'Админ',
};

const goalLabels: Record<TrainingGoal, string> = {
  MUSCLE_GAIN: 'Набор мышечной массы',
  WEIGHT_LOSS: 'Снижение веса',
  STRENGTH: 'Развитие силы',
  GENERAL_FITNESS: 'Общая форма',
};

const levelLabels: Record<FitnessLevel, string> = {
  BEGINNER: 'Начальный',
  INTERMEDIATE: 'Средний',
  ADVANCED: 'Продвинутый',
};

const initialProfile: ProfileInput = {
  name: '',
  gender: 'PREFER_NOT_TO_SAY',
  age: 25,
  heightCm: 170,
  weightKg: 70,
  trainingGoal: 'GENERAL_FITNESS',
  fitnessLevel: 'BEGINNER',
};

function App() {
  const navigate = useNavigate();
  const location = useLocation();
  const [authState, setAuthState] = useState<AuthState>('loading');
  const [token, setToken] = useState<string | null>(null);
  const [isAdmin, setIsAdmin] = useState(false);
  const [profile, setProfile] = useState<Profile | null>(null);
  const [programs, setPrograms] = useState<Program[]>([]);
  const [tab, setTab] = useState<AppTab>(() => tabFromPath(location.pathname));
  const [selectedProgram, setSelectedProgram] = useState<Program | null>(null);
  const [programWorkouts, setProgramWorkouts] = useState<ProgramWorkout[] | null>(null);
  const [programWorkoutsLoading, setProgramWorkoutsLoading] = useState(false);
  const [activeWorkout, setActiveWorkout] = useState<Workout | null>(null);
  const [resumableWorkout, setResumableWorkout] = useState<Workout | null>(null);
  const [showResumePrompt, setShowResumePrompt] = useState(false);
  const [dashboardSummary, setDashboardSummary] = useState<WorkoutSummary | null>(null);
  const [dashboardWorkouts, setDashboardWorkouts] = useState<Workout[]>([]);
  const [dashboardWeights, setDashboardWeights] = useState<BodyWeightEntry[]>([]);
  const [dashboardLoading, setDashboardLoading] = useState(true);
  const [dashboardError, setDashboardError] = useState('');
  const [programFilter, setProgramFilter] = useState<'ALL' | AccessType>('ALL');
  const [pageError, setPageError] = useState('');
  const [isSavingProfile, setIsSavingProfile] = useState(false);
  const [isStartingWorkout, setIsStartingWorkout] = useState(false);
  const [isPurchasing, setIsPurchasing] = useState(false);
  const initialized = useRef(false);

  const loadProgramCatalog = useCallback(async () => {
    const result = await getPrograms();
    setPrograms(result);
  }, []);

  const loadDashboard = useCallback(async (accessToken: string) => {
    setDashboardLoading(true);
    setDashboardError('');
    try {
      const [summary, workouts, weights] = await Promise.all([
        getWorkoutSummary(accessToken),
        getWorkoutHistory(accessToken),
        getWeightHistory(accessToken),
      ]);
      setDashboardSummary(summary);
      setDashboardWorkouts(workouts.filter((workout) => workout.completedAt !== null));
      setDashboardWeights(weights);
    } catch (error) {
      setDashboardError(error instanceof Error ? error.message : 'Не удалось загрузить статистику.');
    } finally {
      setDashboardLoading(false);
    }
  }, []);

  const authenticateUser = useCallback(async () => {
    setAuthState('loading');
    setPageError('');
    if (!WebApp.initData) {
      setAuthState('failed');
      setPageError('Откройте приложение через Telegram, чтобы выполнить вход.');
      return;
    }

    try {
      WebApp.ready();
      WebApp.expand();
      const auth = await authenticate(WebApp.initData);
      setToken(auth.accessToken);
      const currentUser = await getCurrentUser(auth.accessToken);
      setIsAdmin(currentUser.role === 'ADMIN');
      const active = await getActiveWorkout(auth.accessToken);
      setResumableWorkout(active);
      setShowResumePrompt(active !== null);
      void loadDashboard(auth.accessToken);
      setAuthState('ready');
      if (currentUser.profileComplete) {
        try {
          setProfile(await getProfile(auth.accessToken));
        } catch (error) {
          if (!(error instanceof ApiError && error.status === 404)) throw error;
          setProfile(null);
        }
      } else {
        setProfile(null);
      }
    } catch (error) {
      setAuthState('failed');
      setPageError(error instanceof Error ? error.message : 'Не удалось выполнить вход.');
    }
  }, [loadDashboard]);

  useEffect(() => {
    if (initialized.current) return;
    initialized.current = true;
    setTelegramInitDataProvider(() => WebApp.initData);
    void authenticateUser();
    void loadProgramCatalog().catch((error: unknown) => {
      setPageError(error instanceof Error ? error.message : 'Не удалось загрузить программы.');
    });

    const theme = WebApp.themeParams;
    if (theme.bg_color) document.documentElement.style.setProperty('--tg-bg', theme.bg_color);
    if (theme.text_color) document.documentElement.style.setProperty('--tg-text', theme.text_color);
    if (theme.hint_color) document.documentElement.style.setProperty('--tg-hint', theme.hint_color);
    if (theme.button_color) document.documentElement.style.setProperty('--tg-button', theme.button_color);
  }, [authenticateUser, loadProgramCatalog]);

  useEffect(() => {
    if (location.pathname === '/') {
      navigate('/home', { replace: true });
      return;
    }
    setTab(tabFromPath(location.pathname));
  }, [location.pathname, navigate]);

  useEffect(() => {
    const handleBack = () => {
      if (activeWorkout) {
        setResumableWorkout(activeWorkout);
        setActiveWorkout(null);
        setShowResumePrompt(true);
        navigate('/home');
      } else if (selectedProgram) {
        setSelectedProgram(null);
        navigate('/programs');
      } else if (location.pathname !== '/home') {
        navigate('/home');
      }
    };
    if (activeWorkout || selectedProgram || location.pathname !== '/home') {
      WebApp.BackButton.show();
    } else {
      WebApp.BackButton.hide();
    }
    WebApp.BackButton.onClick(handleBack);
    return () => {
      WebApp.BackButton.offClick(handleBack);
    };
  }, [activeWorkout, location.pathname, navigate, selectedProgram]);

  const visiblePrograms = useMemo(
    () => programs.filter((program) => programFilter === 'ALL' || program.accessType === programFilter),
    [programFilter, programs],
  );

  function navigateToTab(nextTab: AppTab) {
    setSelectedProgram(null);
    setTab(nextTab);
    navigate(`/${nextTab}`);
  }

  const openProgram = useCallback(async (program: Program) => {
    setSelectedProgram(program);
    setProgramWorkouts(null);
    setPageError('');
    navigate(`/programs/${program.id}`);
    if (program.accessType === 'FREE' && token) {
      setProgramWorkoutsLoading(true);
      try {
        setProgramWorkouts(await getProgramWorkouts(token, program.id));
      } catch (error) {
        setProgramWorkouts([]);
        setPageError(error instanceof Error ? error.message : 'Не удалось загрузить программу.');
      } finally {
        setProgramWorkoutsLoading(false);
      }
    } else {
      setProgramWorkoutsLoading(false);
    }
  }, [navigate, token]);

  useEffect(() => {
    const match = location.pathname.match(/^\/programs\/(\d+)$/);
    if (!match) return;
    const program = programs.find((candidate) => candidate.id === Number(match[1]));
    const needsSelection = program && selectedProgram?.id !== program.id;
    const needsWorkoutLoad = program?.accessType === 'FREE'
      && token && programWorkouts === null && !programWorkoutsLoading;
    if (program && (needsSelection || needsWorkoutLoad)) void openProgram(program);
  }, [location.pathname, openProgram, programWorkouts, programWorkoutsLoading, programs, selectedProgram?.id, token]);

  async function handleStartWorkout(programWorkout: ProgramWorkout) {
    if (!token) return;
    setIsStartingWorkout(true);
    setPageError('');
    try {
      setActiveWorkout(await startWorkout(token, programWorkout.id));
      setResumableWorkout(null);
      setShowResumePrompt(false);
      navigate('/workout');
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
      setResumableWorkout(null);
      setShowResumePrompt(false);
      navigate('/workout');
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
      void loadDashboard(token);
      setActiveWorkout(null);
      setResumableWorkout(null);
      setShowResumePrompt(false);
      setSelectedProgram(null);
      navigateToTab('diary');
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
    return (
      <main className="auth-screen">
        <BrandMark />
        <p className="eyebrow">ВАША ФОРМА. ВАШ ТЕМП.</p>
        <h1>Тренируйся<br />с умом.</h1>
        <p className="muted">{pageError}</p>
        {WebApp.initData && <button className="primary-button" onClick={() => void authenticateUser()}>Повторить вход</button>}
      </main>
    );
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

  if (selectedProgram) {
    return (
      <AppShell activeTab="programs" onNavigate={(nextTab) => {
        navigateToTab(nextTab);
      }} isAdmin={isAdmin}>
        <ProgramDetails
          program={selectedProgram}
          workouts={programWorkouts}
          onBack={() => navigateToTab('programs')}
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
    <AppShell activeTab={tab} onNavigate={navigateToTab} isAdmin={isAdmin}>
      {pageError && <div className="inline-error" role="alert">{pageError}<button onClick={() => setPageError('')} aria-label="Закрыть">×</button></div>}
      {tab === 'home' && <Home
        profile={profile}
        programs={programs}
        summary={dashboardSummary}
        workouts={dashboardWorkouts}
        weightHistory={dashboardWeights}
        loading={dashboardLoading}
        error={dashboardError}
        onRetry={() => token && void loadDashboard(token)}
        resumableWorkout={resumableWorkout}
        onResumeWorkout={() => {
          if (resumableWorkout) {
            setActiveWorkout(resumableWorkout);
            navigate('/workout');
          }
        }}
        onOpenPrograms={() => navigateToTab('programs')}
        onOpenProgram={openProgram}
      />}
      {tab === 'programs' && (
        <Programs
          programs={visiblePrograms}
          filter={programFilter}
          onFilterChange={setProgramFilter}
          onOpenProgram={openProgram}
        />
      )}
      {tab === 'diary' && (token ? <DiaryPage token={token} onStartCustomWorkout={handleStartCustomWorkout} /> : <DiaryPlaceholder />)}
      {tab === 'profile' && (
        <ProfilePage
          profile={profile}
          isSaving={isSavingProfile}
          onSave={handleSaveProfile}
        />
      )}
      {tab === 'admin' && isAdmin && token && <AdminPage token={token} />}
      {showResumePrompt && resumableWorkout && (
        <ResumeWorkoutPrompt
          workout={resumableWorkout}
          onResume={() => {
            setActiveWorkout(resumableWorkout);
            setShowResumePrompt(false);
            navigate('/workout');
          }}
          onLater={() => setShowResumePrompt(false)}
        />
      )}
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

function Home({ profile, programs, summary, workouts, weightHistory, loading, error, onRetry,
  resumableWorkout, onResumeWorkout, onOpenPrograms, onOpenProgram }: {
  profile: Profile | null;
  programs: Program[];
  summary: WorkoutSummary | null;
  workouts: Workout[];
  weightHistory: BodyWeightEntry[];
  loading: boolean;
  error: string;
  onRetry: () => void;
  resumableWorkout: Workout | null;
  onResumeWorkout: () => void;
  onOpenPrograms: () => void;
  onOpenProgram: (program: Program) => void;
}) {
  const featured = programs.find((program) => program.accessType === 'FREE');
  const firstName = profile?.name.trim().split(/\s+/)[0] || WebApp.initDataUnsafe.user?.first_name || 'Атлет';
  const latestWeight = weightHistory[0]?.weightKg ?? profile?.weightKg ?? null;
  const oldestWeight = weightHistory.at(-1)?.weightKg ?? null;
  const weightChange = latestWeight !== null && oldestWeight !== null && weightHistory.length > 1
    ? latestWeight - oldestWeight
    : null;
  const totalTrainingSeconds = workouts.reduce((total, workout) => total + (workout.durationSeconds ?? 0), 0);
  const latestWorkout = workouts[0];
  const today = new Intl.DateTimeFormat('ru-RU', {
    weekday: 'long', day: 'numeric', month: 'long', timeZone: profile?.timezone || undefined,
  }).format(new Date());

  return (
    <section className="page home-page">
      <div className="welcome-row">
        <div><p className="eyebrow">{today.toLocaleUpperCase('ru-RU')}</p><h1>Привет, {firstName}<span className="accent">.</span></h1></div>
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
      {resumableWorkout && <button className="resume-workout-button" onClick={onResumeWorkout}>
        Продолжить занятие: {resumableWorkout.title} →
      </button>}
      <div className="section-heading"><div><p className="eyebrow">ТВОИ ДАННЫЕ</p><h2>Прогресс</h2></div></div>
      {loading ? (
        <div className="dashboard-loading" role="status">Загружаем статистику…</div>
      ) : error ? (
        <div className="dashboard-error" role="alert"><span>{error}</span><button className="text-button" onClick={onRetry}>Повторить</button></div>
      ) : (
        <>
          <div className="stats-grid">
            <div className="stats-tile"><span>ЭТА НЕДЕЛЯ</span><strong>{summary?.workoutsThisWeek ?? 0}</strong><small>тренировок</small></div>
            <div className="stats-tile"><span>ЭТОТ МЕСЯЦ</span><strong>{summary?.workoutsThisMonth ?? 0}</strong><small>тренировок</small></div>
            <div className="stats-tile"><span>ЗА ВСЁ ВРЕМЯ</span><strong>{formatDuration(totalTrainingSeconds)}</strong><small>{workouts.length} занятий завершено</small></div>
            <div className="stats-tile"><span>ТЕКУЩИЙ ВЕС</span><strong>{latestWeight === null ? '—' : `${latestWeight} кг`}</strong><small>{weightChange === null ? 'Добавьте измерение в профиле' : `${weightChange > 0 ? '+' : ''}${weightChange.toFixed(1)} кг за историю`}</small></div>
          </div>
          <div className="dashboard-recent">
            <p className="eyebrow">ПОСЛЕДНЯЯ ТРЕНИРОВКА</p>
            {latestWorkout ? (
              <div className="dashboard-recent-row">
                <div><strong>{latestWorkout.title}</strong><span>{new Intl.DateTimeFormat('ru-RU', {
                  dateStyle: 'medium', timeZone: profile?.timezone || undefined,
                }).format(new Date(latestWorkout.completedAt ?? latestWorkout.startedAt))}</span></div>
                <b>{formatDuration(latestWorkout.durationSeconds)}</b>
              </div>
            ) : <p className="muted">Завершённые тренировки появятся здесь.</p>}
          </div>
        </>
      )}
      <div className="section-heading">
        <div><p className="eyebrow">НАЧНИ СЕГОДНЯ</p><h2>Твоя программа</h2></div>
        <button className="text-button" onClick={onOpenPrograms}>Все <span>→</span></button>
      </div>
      {featured ? <ProgramCard program={featured} onClick={() => onOpenProgram(featured)} /> : <div className="empty-card">Загружаем программы…</div>}
      <div className="tip-card"><span className="tip-icon">✳</span><p><strong>Маленький шаг — тоже прогресс.</strong><br />Регулярность важнее идеального плана.</p></div>
    </section>
  );
}

interface PendingSetUpdate {
  setId: number;
  actualWeightKg: number | null;
  actualReps: number | null;
  completed: boolean;
}

function pendingSetUpdatesKey(workoutId: number): string {
  return `fitness-pending-set-updates:${workoutId}`;
}

function readPendingSetUpdates(workoutId: number): PendingSetUpdate[] {
  try {
    const stored = sessionStorage.getItem(pendingSetUpdatesKey(workoutId));
    return stored ? JSON.parse(stored) as PendingSetUpdate[] : [];
  } catch {
    return [];
  }
}

function Programs({ programs, filter, onFilterChange, onOpenProgram }: {
  programs: Program[];
  filter: 'ALL' | AccessType;
  onFilterChange: (filter: 'ALL' | AccessType) => void;
  onOpenProgram: (program: Program) => void;
}) {
  return (
    <section className="page">
      <PageTitle eyebrow="ДВИГАЙСЯ К ЦЕЛИ" title="Программы" />
      <div className="filter-row" role="tablist" aria-label="Тип программ">
        {([
          ['ALL', 'Все'],
          ['FREE', 'Бесплатные'],
          ['PAID', 'Платные'],
        ] as const).map(([value, label]) => (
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

function ProgramCard({ program, onClick }: { program: Program; onClick: () => void }) {
  return (
    <button className="program-card" onClick={onClick}>
      <div className={`program-art art-${program.id % 4}`} aria-hidden="true">
        <span className="art-index">{String(program.id).padStart(2, '0')}</span>
        <span className="art-lines" />
        <span className="art-label">TRAIN<br />SMART</span>
      </div>
      <div className="program-info">
        <div className="program-meta"><span>{program.accessType === 'FREE' ? 'БЕСПЛАТНО' : 'ПЛАН ПРО'}</span><span>{levelLabels[program.difficulty]}</span></div>
        <h3>{program.title}</h3>
        <p className="program-description">{program.description}</p>
        <div className="program-footer">
          <span>{program.durationWeeks} нед. <i /> {program.workoutCount} тренировок</span>
          <span className="program-price">{program.accessType === 'FREE' ? '0 ₽' : `${program.priceStars} ⭐`}</span>
        </div>
      </div>
    </button>
  );
}

function ProgramDetails({ program, workouts, onBack, onRefresh, onStartWorkout, onPurchase, isStartingWorkout, isPurchasing, error }: {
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
          {error && <div className="inline-error" role="alert">{error}<button onClick={onRefresh}>Обновить</button></div>}
        </div>
      ) : (
        <div className="workout-section">
          <div className="section-heading"><div><p className="eyebrow">ПЛАН ЗАНЯТИЙ</p><h2>В программе</h2></div></div>
          {error && <div className="inline-error">{error}<button onClick={onRefresh}>Повторить</button></div>}
          {!workouts && !error && <div className="empty-card">Загружаем занятия…</div>}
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

function WorkoutSession({ token, workout, onChange, onComplete }: {
  token: string;
  workout: Workout;
  onChange: (workout: Workout) => void;
  onComplete: () => Promise<void>;
}) {
  const [exerciseIndex, setExerciseIndex] = useState(0);
  const [inputs, setInputs] = useState<Record<number, { weight: string; reps: string }>>(() => {
    const savedInputs: Record<number, { weight: string; reps: string }> = {};
    for (const update of readPendingSetUpdates(workout.id)) {
      savedInputs[update.setId] = {
        weight: update.actualWeightKg?.toString() ?? '',
        reps: update.actualReps?.toString() ?? '',
      };
    }
    return savedInputs;
  });
  const [savingSetId, setSavingSetId] = useState<number | null>(null);
  const [pendingUpdates, setPendingUpdates] = useState(() => readPendingSetUpdates(workout.id));
  const [saveStatus, setSaveStatus] = useState<'saved' | 'saving' | 'pending'>('saved');
  const [restUntil, setRestUntil] = useState<number | null>(null);
  const [now, setNow] = useState(Date.now);
  const [isFinishing, setIsFinishing] = useState(false);
  const [error, setError] = useState('');
  const syncingPendingUpdates = useRef(false);
  const activeExercises = workout.exercises.filter((exercise) => !exercise.skipped);
  const exercise = activeExercises[exerciseIndex];
  const restRemaining = restUntil === null ? 0 : Math.max(0, Math.ceil((restUntil - now) / 1000));
  const elapsedSeconds = Math.max(0, Math.floor((now - new Date(workout.startedAt).getTime()) / 1000));

  const persistPendingUpdates = useCallback((updates: PendingSetUpdate[]) => {
    setPendingUpdates(updates);
    try {
      if (updates.length === 0) sessionStorage.removeItem(pendingSetUpdatesKey(workout.id));
      else sessionStorage.setItem(pendingSetUpdatesKey(workout.id), JSON.stringify(updates));
    } catch {
      setError('Не удалось сохранить очередь синхронизации в этом браузере.');
    }
  }, [workout.id]);

  const syncPendingChanges = useCallback(async (): Promise<boolean> => {
    if (syncingPendingUpdates.current) return false;
    const queue = readPendingSetUpdates(workout.id);
    if (queue.length === 0) {
      setSaveStatus('saved');
      return true;
    }
    if (!navigator.onLine) {
      setSaveStatus('pending');
      return false;
    }

    syncingPendingUpdates.current = true;
    setSaveStatus('saving');
    try {
      let remaining = queue;
      for (const update of queue) {
        const updatedWorkout = await updateWorkoutSet(token, workout.id, update.setId, {
          actualWeightKg: update.actualWeightKg,
          actualReps: update.actualReps,
          completed: update.completed,
        });
        onChange(updatedWorkout);
        remaining = remaining.filter((pending) => pending.setId !== update.setId);
        persistPendingUpdates(remaining);
      }
      setSaveStatus('saved');
      setError('');
      return true;
    } catch {
      setSaveStatus('pending');
      return false;
    } finally {
      syncingPendingUpdates.current = false;
    }
  }, [onChange, persistPendingUpdates, token, workout.id]);

  useEffect(() => {
    const handleOnline = () => { void syncPendingChanges(); };
    if (pendingUpdates.length > 0) handleOnline();
    window.addEventListener('online', handleOnline);
    return () => window.removeEventListener('online', handleOnline);
  }, [pendingUpdates.length, syncPendingChanges]);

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
    const update: PendingSetUpdate = {
      setId,
      actualWeightKg: values?.weight ? Number(values.weight) : set.actualWeightKg,
      actualReps: values?.reps ? Number(values.reps) : set.actualReps,
      completed,
    };
    setSavingSetId(setId);
    setSaveStatus('saving');
    setError('');
    try {
      const updated = await updateWorkoutSet(token, workout.id, setId, update);
      onChange(updated);
      persistPendingUpdates(readPendingSetUpdates(workout.id).filter((pending) => pending.setId !== setId));
      setSaveStatus('saved');
      if (completed && exercise.restSeconds > 0) setRestUntil(Date.now() + exercise.restSeconds * 1000);
    } catch (requestError) {
      const retryable = !(requestError instanceof ApiError)
        || requestError.status >= 500
        || [401, 408, 429].includes(requestError.status);
      if (retryable) {
        const next = [...readPendingSetUpdates(workout.id).filter((pending) => pending.setId !== setId), update];
        persistPendingUpdates(next);
        setSaveStatus('pending');
        setError('Нет связи с сервером. Подход сохранён на устройстве и синхронизируется автоматически.');
      } else {
        setSaveStatus('saved');
        setError(requestError instanceof Error ? requestError.message : 'Не удалось сохранить подход.');
      }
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
    if (pendingUpdates.length > 0 && !(await syncPendingChanges())) {
      setError('Завершение недоступно, пока несинхронизированные подходы не будут отправлены.');
      return;
    }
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
          <p className={`save-status save-status-${saveStatus}`} role="status">
            {saveStatus === 'saving' ? 'Синхронизируем подходы…' : saveStatus === 'pending'
              ? `Ожидает синхронизации: ${pendingUpdates.length}` : 'Данные тренировки сохранены'}
          </p>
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
                <article className={`session-set ${set.completed ? 'set-complete' : ''}`} key={set.id}>
                  <div className="set-number">ПОДХОД {String(set.setNo).padStart(2, '0')}</div>
                  <div className="set-inputs">
                    <label>Вес, кг<input type="number" min="0" max="9999.99" step="0.1" inputMode="decimal" placeholder="—" value={inputs[set.id]?.weight ?? set.actualWeightKg ?? ''} onChange={(event) => setInputs((current) => ({ ...current, [set.id]: { weight: event.target.value, reps: current[set.id]?.reps ?? String(set.actualReps ?? '') } }))} /></label>
                    <label>Повторения<input type="number" min="0" max="32767" inputMode="numeric" placeholder={exercise.prescribedReps} value={inputs[set.id]?.reps ?? set.actualReps ?? ''} onChange={(event) => setInputs((current) => ({ ...current, [set.id]: { reps: event.target.value, weight: current[set.id]?.weight ?? String(set.actualWeightKg ?? '') } }))} /></label>
                  </div>
                  <button className={`set-action ${set.completed ? 'completed' : ''}`} disabled={savingSetId === set.id} onClick={() => void saveSet(exercise, set.id, !set.completed)}>
                    {savingSetId === set.id ? 'Сохраняем…' : set.completed ? '✓ Выполнен · изменить' : 'Отметить подход'}
                  </button>
                </article>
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
        <button className="finish-workout-button" disabled={isFinishing || saveStatus === 'saving'} onClick={() => void finishWorkout()}>
          {isFinishing ? 'Сохраняем тренировку…' : 'Завершить тренировку'} <span>→</span>
        </button>
      </section>
    </main>
  );
}

function formatTimer(seconds: number) {
  return `${String(Math.floor(seconds / 60)).padStart(2, '0')}:${String(seconds % 60).padStart(2, '0')}`;
}

function ExerciseMedia({ url, name }: { url: string; name: string }) {
  if (/\.(mp4|webm|mov)(\?.*)?$/i.test(url)) {
    return <video className="exercise-media" controls playsInline src={url} aria-label={`Видео: ${name}`} />;
  }
  return <img className="exercise-media" src={url} alt={name} loading="lazy" />;
}

function ProfilePage({ profile, isSaving, onSave }: {
  profile: Profile | null;
  isSaving: boolean;
  onSave: (event: FormEvent<HTMLFormElement>, values: ProfileInput) => Promise<void>;
}) {
  const [values, setValues] = useState<ProfileInput>(profile ? {
    name: profile.name,
    gender: profile.gender,
    age: profile.age,
    heightCm: profile.heightCm,
    weightKg: profile.weightKg ?? initialProfile.weightKg,
    trainingGoal: profile.trainingGoal,
    fitnessLevel: profile.fitnessLevel,
  } : initialProfile);

  useEffect(() => {
    if (!profile) return;
    setValues({
      name: profile.name,
      gender: profile.gender,
      age: profile.age,
      heightCm: profile.heightCm,
      weightKg: profile.weightKg ?? initialProfile.weightKg,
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

function DiaryPlaceholder() {
  return <section className="page"><PageTitle eyebrow="ТВОЯ ИСТОРИЯ" title="Дневник" /><p className="muted">Войдите в приложение, чтобы увидеть свои занятия.</p></section>;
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

function AdminExerciseRow({ exercise, onSave, onArchive }: {
  exercise: AdminExercise;
  onSave: (values: { name: string; technique: string; mediaUrl: string | null }) => Promise<void>;
  onArchive: () => void;
}) {
  const [values, setValues] = useState({
    name: exercise.name,
    technique: exercise.technique,
    mediaUrl: exercise.mediaUrl ?? '',
  });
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

function AdminAssignmentRow({ assignment, onSave, onDelete }: {
  assignment: AdminProgramDetails['workouts'][number]['exercises'][number];
  onSave: (assignment: AdminProgramDetails['workouts'][number]['exercises'][number], values: { sets: number; reps: string; restSeconds: number; recommendedWeightKg: string }) => Promise<void>;
  onDelete: () => void;
}) {
  const [values, setValues] = useState({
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

function DiaryPage({ token, onStartCustomWorkout }: {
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
      {error && <div className="inline-error" role="alert">{error}<button onClick={() => setError('')} aria-label="Закрыть">×</button></div>}
      <button className="custom-workout-toggle" onClick={() => setShowCustomForm((shown) => !shown)}>
        {showCustomForm ? '− Закрыть форму' : '＋ Своя тренировка'}
      </button>
      {showCustomForm && <CustomWorkoutForm onCancel={() => setShowCustomForm(false)} onCreate={onStartCustomWorkout} />}
      {loading ? <div className="empty-card">Загружаем историю и статистику…</div> : (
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
  return {
    name: '',
    technique: '',
    mediaUrl: null,
    sets: 3,
    reps: '8-12',
    restSeconds: 60,
    recommendedWeightKg: null,
  };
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

function PageTitle({ eyebrow, title }: { eyebrow: string; title: string }) {
  return <div className="page-title"><p className="eyebrow">{eyebrow}</p><h1>{title}<span className="accent">.</span></h1></div>;
}

function Stat({ value, label }: { value: string; label: string }) {
  return <div className="stat"><strong>{value}</strong><span>{label}</span></div>;
}

function Splash({ message }: { message: string }) {
  return <main className="splash"><BrandMark /><div className="loader" /><p>{message}</p></main>;
}

function BrandMark() {
  return <span className="brand-mark" aria-hidden="true"><span /><span /><span /></span>;
}

function NavIcon({ tab }: { tab: AppTab }) {
  const shared = { width: 21, height: 21, viewBox: '0 0 24 24', fill: 'none', stroke: 'currentColor', strokeWidth: 1.7, strokeLinecap: 'round' as const, strokeLinejoin: 'round' as const };
  if (tab === 'home') return <svg {...shared}><path d="m3 10 9-7 9 7v10a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z" /></svg>;
  if (tab === 'programs') return <svg {...shared}><path d="M4 5h16M4 12h16M4 19h16" /><path d="M8 3v4m8 3v4m-5 3v4" /></svg>;
  if (tab === 'diary') return <svg {...shared}><rect x="4" y="4" width="16" height="17" rx="2" /><path d="M8 2v4m8-4v4M8 11h8m-8 4h5" /></svg>;
  if (tab === 'admin') return <svg {...shared}><path d="M12 3 4 7v5c0 5 3.5 8 8 9 4.5-1 8-4 8-9V7z" /><path d="m9 12 2 2 4-4" /></svg>;
  return <svg {...shared}><circle cx="12" cy="8" r="4" /><path d="M5 21v-2a7 7 0 0 1 14 0v2" /></svg>;
}

export default App;
