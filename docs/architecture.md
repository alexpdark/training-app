# Архитектура Fitness Platform

## Архитектурная схема

```mermaid
flowchart LR
    TG[Telegram client] -->|initData| FE[React + TypeScript Mini App]
    FE -->|HTTPS REST /api/v1 + JWT| API[Spring Boot modular monolith]
    API -->|JPA| DB[(PostgreSQL)]
    API -->|Bot API: invoice and webhook| BOT[Telegram Bot API / Stars]
    MIG[Flyway migrations] --> DB
```

Клиент отправляет исходную строку Telegram `initData` backend-сервису при входе. Сервер проверяет подпись по правилам Telegram, допустимый возраст данных и только после этого связывает запрос с Telegram ID. Сервер выдаёт access JWT (по умолчанию 30 минут) и refresh token (по умолчанию 30 дней); в PostgreSQL сохраняется только SHA-256-хэш refresh token. Refresh-ротация отзывает предыдущий token, а повторно использованный token отзывает активные токены пользователя. Telegram ID из произвольного поля запроса не является основанием для аутентификации.

Backend — модульный монолит с PostgreSQL. Домены auth, user, program, workout, payment, admin и common разделены по пакетам, но используют общий процесс и транзакционную базу; дневник/статистика пока реализованы в user/workout, а nutrition, recovery, analytics и notification как отдельные backend-модули отсутствуют. Клиент и API разворачиваются отдельно. Flyway управляет версиями схемы.

Платная программа доступна только после проверки сервером наличия покупки. Telegram Stars invoice создаётся backend через Bot API. Доступ выдаётся по обработанному Telegram webhook `successful_payment`, а не по сообщению клиента. Webhook проверяется секретным заголовком; обработка платежей идемпотентна по Telegram charge ID и invoice payload.

## Структура проекта

```text
fitness-platform/
├── backend/
│   └── src/main/
│       ├── java/.../
│       │   ├── auth/       # Telegram initData, JWT, security
│       │   ├── user/       # учётная запись, профиль, измерения
│       │   ├── program/    # каталог, шаблоны занятий и упражнений
│       │   ├── workout/    # фактические занятия, упражнения и подходы
│       │   ├── payment/    # Telegram Stars и покупки
│       │   ├── admin/      # управление пользователями и каталогом
│       │   └── common/     # DTO, ошибки, конфигурация
│       └── resources/db/migration/
├── frontend/
│   └── src/
│       ├── App.tsx         # существующая оболочка и экраны (декомпозиция в работе)
│       ├── api.ts + api/   # legacy API facade и новый модульный API client
│       ├── features/       # auth, programs, workout, diary, profile, admin
│       ├── components/     # переиспользуемые компоненты
│       └── main.tsx        # HashRouter и entry point
├── infra/
│   ├── docker-compose.yml
│   └── nginx/              # reverse proxy при необходимости
└── docs/
    └── architecture.md
```

## Модель данных

```mermaid
erDiagram
    USERS ||--o| USER_PROFILES : has
    USERS ||--o{ BODY_WEIGHT_ENTRIES : records
    USERS ||--o{ PROGRAM_PURCHASES : owns
    USERS ||--o{ WORKOUTS : performs
    USERS ||--o{ PAYMENT_TRANSACTIONS : pays
    USERS ||--o{ REFRESH_TOKENS : authenticates
    WORKOUT_PROGRAMS ||--o{ PROGRAM_WORKOUTS : contains
    PROGRAM_WORKOUTS ||--o{ PROGRAM_EXERCISES : includes
    EXERCISES ||--o{ PROGRAM_EXERCISES : referenced_by
    WORKOUT_PROGRAMS ||--o{ PROGRAM_PURCHASES : purchased
    WORKOUTS ||--o{ WORKOUT_EXERCISES : contains
    EXERCISES o|--o{ WORKOUT_EXERCISES : based_on
    WORKOUT_EXERCISES ||--o{ WORKOUT_SETS : records
    WORKOUTS ||--o{ USER_NOTES : has
    PAYMENT_TRANSACTIONS o|--o| PROGRAM_PURCHASES : grants_access

    USERS {
        bigint id PK
        bigint telegram_user_id UK
        enum role
        timestamptz created_at
        timestamptz updated_at
    }
    USER_PROFILES {
        bigint user_id PK, FK
        varchar name
        enum gender
        smallint age
        smallint height_cm
        enum training_goal
        enum fitness_level
        varchar timezone
        timestamptz created_at
        timestamptz updated_at
    }
    BODY_WEIGHT_ENTRIES {
        bigint id PK
        bigint user_id FK
        numeric weight_kg
        date measured_on
        timestamptz created_at
    }
    WORKOUT_PROGRAMS {
        bigint id PK
        varchar title
        text description
        varchar cover_url
        enum difficulty
        smallint duration_weeks
        enum access_type
        integer price_stars
        boolean published
        timestamptz created_at
        timestamptz updated_at
    }
    PROGRAM_WORKOUTS {
        bigint id PK
        bigint program_id FK
        varchar title
        smallint sequence_no
    }
    EXERCISES {
        bigint id PK
        varchar name
        text technique
        varchar media_url
        timestamptz created_at
        timestamptz updated_at
    }
    PROGRAM_EXERCISES {
        bigint id PK
        bigint program_workout_id FK
        bigint exercise_id FK
        smallint sequence_no
        smallint sets
        varchar reps
        integer rest_seconds
        numeric recommended_weight_kg
    }
    PROGRAM_PURCHASES {
        bigint id PK
        bigint user_id FK
        bigint program_id FK
        bigint payment_transaction_id FK
        timestamptz purchased_at
        timestamptz revoked_at
    }
    PAYMENT_TRANSACTIONS {
        bigint id PK
        bigint user_id FK
        bigint program_id FK
        varchar invoice_payload UK
        varchar telegram_charge_id UK
        integer amount_stars
        enum status
        timestamptz expires_at
        timestamptz refund_confirmed_at
        timestamptz created_at
        timestamptz updated_at
    }
    REFRESH_TOKENS {
        bigint id PK
        bigint user_id FK
        char token_hash UK
        timestamptz expires_at
        timestamptz revoked_at
        bigint replaced_by FK
        timestamptz created_at
    }
    WORKOUTS {
        bigint id PK
        bigint user_id FK
        bigint program_workout_id FK
        varchar title_snapshot
        enum source
        timestamptz started_at
        timestamptz completed_at
        integer duration_seconds
        timestamptz created_at
    }
    WORKOUT_EXERCISES {
        bigint id PK
        bigint workout_id FK
        bigint exercise_id FK
        varchar name_snapshot
        text technique_snapshot
        smallint prescribed_sets
        varchar prescribed_reps
        numeric recommended_weight_kg
        integer rest_seconds
        boolean skipped
        smallint sequence_no
    }
    WORKOUT_SETS {
        bigint id PK
        bigint workout_exercise_id FK
        smallint set_no
        numeric actual_weight_kg
        smallint actual_reps
        boolean completed
    }
    USER_NOTES {
        bigint id PK
        bigint workout_id FK
        text content
        timestamptz created_at
        timestamptz updated_at
    }
```

### Основные сущности и ограничения

- `User` хранит уникальный Telegram ID и роль `USER`/`ADMIN`; `UserProfile` — анкету и тренировочные предпочтения.
- `WorkoutProgram` — опубликованный каталог, тип доступа `FREE`/`PAID`, цену в Stars и метаданные. `ProgramWorkout` и `ProgramExercise` определяют шаблон занятий и предписания для упражнений.
- `Exercise` — справочник. Привязка к шаблону задаётся отдельно через `ProgramExercise`.
- `ProgramPurchase` даёт право доступа только пока `revoked_at` не установлен и создаётся после подтверждения платежа. `PaymentTransaction` хранит сумму, валюту `XTR`, payload, уникальный Telegram charge ID, срок invoice и момент подтверждения возврата.
- `RefreshToken` хранит только SHA-256-хэш случайного токена; сроки действия, отзыв и связь с заменившей записью позволяют отзывать повторно использованную цепочку.
- Профиль хранит IANA `timezone` (по умолчанию `UTC`); фильтры истории и границы статистики вычисляются в часовом поясе пользователя.
- `Workout`, `WorkoutExercise` и `WorkoutSet` — фактические результаты; они не изменяют шаблоны. Снимки названия и техники в записи занятия сохраняют контекст истории при редактировании справочника.
- `BodyWeightEntry` хранит историю массы тела; `UserNote` привязывает заметки к занятию.
- Для частых выборок индексируются Telegram ID, `(user_id, started_at)`, `(program_id, published)` и `(user_id, program_id)`. Уникальные ограничения защищают charge ID, invoice payload и не допускают более одной активной покупки программы; после подтверждённого возврата её можно купить снова.
- Программы и упражнения, используемые историей, архивируются, а не физически удаляются. Статистика недели/месяца и рекорды на MVP вычисляются по дневнику.

## REST API

Все пользовательские endpoints имеют префикс `/api/v1`. Защищённые запросы передают `Authorization: Bearer <JWT>`. Входные DTO валидируются; ошибки имеют единый JSON-формат. `401` означает отсутствие действительной аутентификации, `403` — недостаточную роль/доступ, `404` — отсутствующий ресурс, `400` — некорректный запрос.

| Метод и путь | Назначение | Доступ |
|---|---|---|
| `POST /auth/telegram` | Тело `{ "initData": "..." }`; проверить подпись и срок действия, создать/найти пользователя, выдать access и refresh tokens | Публичный, подпись Telegram обязательна |
| `POST /auth/refresh` | Тело `{ "refreshToken": "..." }`; ротировать refresh token и выдать access JWT с текущей ролью пользователя из БД | Публичный, действующий refresh token |
| `POST /auth/logout` | Тело `{ "refreshToken": "..." }`; отозвать переданный refresh token | Публичный, отзывается только совпавший token |
| `GET /me` | Текущая учётная запись и состояние анкеты | Авторизованный |
| `GET /profile` | Получить профиль | Авторизованный |
| `PUT /profile` | Создать/обновить анкету (`name`, `gender`, `age`, `heightCm`, `weightKg`, `trainingGoal`, `fitnessLevel`, IANA `timezone`); вес записывается в историю | Авторизованный |
| `GET /profile/weight` | История массы тела | Авторизованный |
| `POST /profile/weight` | Добавить измерение | Авторизованный |
| `GET /programs?access=FREE\|PAID` | Каталог программ, включая число занятий | Публичный |
| `GET /programs/{id}` | Описание программы | Публичный |
| `GET /programs/{id}/workouts` | Содержимое программы | Авторизованный; покупка для `PAID` |
| `POST /programs/{id}/purchase` | Создать Stars invoice | Авторизованный |
| `GET /me/purchases` | Купленные программы | Авторизованный |
| `POST /purchases/{programId}/refund` | Запросить возврат Stars и отозвать доступ после подтверждения Bot API | Владелец покупки |
| `POST /workouts` | Начать занятие по шаблону или собственное (название и список упражнений) | Авторизованный |
| `GET /workouts/active` | Получить текущую незавершённую тренировку или `204 No Content` | Авторизованный |
| `GET /workouts?from=&to=` | История завершённых занятий; обе даты должны быть заданы вместе, границы трактуются в timezone профиля | Авторизованный |
| `GET /workouts/{id}` | Получить текущее/завершённое занятие с подходами и заметками | Владелец |
| `POST /workouts/{id}/exercises` | Добавить упражнение к собственной тренировке | Владелец |
| `PATCH /workouts/{id}/exercises/{exerciseId}` | Пропустить/изменить упражнение | Владелец |
| `POST /workouts/{id}/exercises/{exerciseId}/sets` | Записать подход | Владелец |
| `PATCH /workouts/{id}/sets/{setId}` | Изменить результат подхода | Владелец |
| `POST /workouts/{id}/complete` | Завершить занятие | Владелец |
| `POST /workouts/{id}/notes` | Добавить заметку | Владелец |
| `GET /stats/summary` | Статистика недели и месяца | Авторизованный |
| `GET /stats/records` | Личные рекорды по упражнениям | Авторизованный |
| `GET /stats/weight` | Динамика массы тела | Авторизованный |
| `POST /telegram/webhook` | Обработать pre-checkout, успешный платёж и `/paysupport` | Telegram secret header |
| `GET /admin/users` | Список пользователей | `ADMIN` |
| `GET/POST /admin/programs` | Просмотр/создание программ | `ADMIN` |
| `GET/PUT/DELETE /admin/programs/{id}` | Просмотр/редактирование/архивация программы | `ADMIN` |
| `POST /admin/programs/{id}/workouts`, `DELETE /admin/program-workouts/{id}` | Создание/удаление занятия шаблона | `ADMIN` |
| `GET/POST /admin/exercises`, `PUT/DELETE /admin/exercises/{id}` | Просмотр, создание, редактирование и архивирование упражнений | `ADMIN` |
| `POST /admin/program-workouts/{id}/exercises`, `PUT/DELETE /admin/program-exercises/{id}` | Управление назначениями, подходами и повторениями | `ADMIN` |

Удаление программы из admin API означает снятие с публикации/архивацию. Упражнения также архивируются, чтобы сохранить ссылки фактической истории. Перед обработкой платежа сервер проверяет payload, пользователя, валюту и ожидаемую сумму; webhook проверяется через `X-Telegram-Bot-Api-Secret-Token`. Успешная оплата привязывается к Telegram charge ID и обрабатывается идемпотентно; подтверждённый Telegram платёж по истёкшему invoice всё равно обрабатывается. Срок invoice по умолчанию один час, истёкшие PENDING периодически становятся FAILED, повторно используется существующий payload действующего invoice. Возврат по умолчанию разрешён в течение 48 часов и при не более чем одной завершённой тренировке программы. После внешнего подтверждения возврата запись помечается подтверждённой, затем транзакция завершается и доступ отзывается; при неопределённом результате операция остаётся `REFUND_PENDING` для безопасного повтора.

Реализованы Telegram login/JWT с refresh lifecycle, профиль с timezone и историей веса, каталог, серверная проверка доступа, тренировки с восстановлением активной сессии, история/заметки и базовая статистика, Telegram Stars, возвраты с retry/reconciliation и часть admin API. Миграции V1–V9 — исходная схема и изменения, V10 — refresh tokens и expiry счетов, V11 — timezone пользователя, V12 — фиксация подтверждённого Telegram возврата, V13 — сохранение `program_id` в истории тренировок. V1–V13 не редактировать; следующие изменения схемы оформлять миграциями V14+. Экран dashboard использует реальные счётчики/историю/вес, но активная программа, календарь и аналитика объёма пока отсутствуют. Nutrition, recovery, полноценная библиотека и полная admin-коммерция не реализованы.

## План реализации

1. Этап A — аудит исходного проекта: `docs/PROJECT_AUDIT.md`.
2. Этап B — критические исправления auth/payment/workout, защита данных и тесты; в работе.
3. Этап C — модульный UI, Dashboard, маршрутизация и режим тренировки; частично реализован.
4. Этапы D–E — календарь/фильтры/аналитика и полноценная библиотека упражнений.
5. Этапы F–G — питание, восстановление и rule-based рекомендации.
6. Этапы H–I — полная admin-коммерция, интеграционные/security tests и эксплуатация; прогресс фиксируется в `docs/IMPLEMENTATION_PROGRESS.md`.
