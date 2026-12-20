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

Клиент отправляет исходную строку Telegram `initData` backend-сервису при входе. Сервер проверяет подпись по правилам Telegram, допустимый возраст данных и только после этого связывает запрос с Telegram ID. Сервер выдаёт access JWT (30 минут по умолчанию) и refresh-токен (30 дней); в БД хранится только SHA-256-хэш refresh-токена. При обновлении refresh-токен ротируется, а повторное использование отозванного токена отзывает активную цепочку пользователя. Telegram ID из произвольного поля запроса не является основанием для аутентификации.

Backend — модульный монолит с PostgreSQL. Модули auth, user, program, workout, diary, payment и admin разделены по доменам, но используют общий процесс и транзакционную базу. Клиент и API разворачиваются отдельно. Flyway управляет версиями схемы. Питание, активность и восстановление можно добавлять как новые доменные модули без изменения модели истории тренировок.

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
│       │   ├── diary/      # история, заметки и статистика
│       │   ├── payment/    # Telegram Stars и покупки
│       │   ├── admin/      # управление пользователями и каталогом
│       │   └── common/     # DTO, ошибки, конфигурация
│       └── resources/db/migration/
├── frontend/
│   └── src/
│       ├── app/            # маршрутизация и оболочка Mini App
│       ├── features/       # auth, programs, workout, diary, profile
│       ├── components/     # переиспользуемые компоненты
│       └── api/            # HTTP-клиент и типы API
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
    REFRESH_TOKENS o|--o| REFRESH_TOKENS : replaced_by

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
        timestamptz created_at
        timestamptz updated_at
    }
    REFRESH_TOKENS {
        bigint id PK
        bigint user_id FK
        varchar token_hash UK
        timestamptz expires_at
        timestamptz revoked_at
        timestamptz created_at
        bigint replaced_by FK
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
- `ProgramPurchase` даёт право доступа и создаётся только после подтверждения платежа. `PaymentTransaction` хранит сумму, валюту `XTR`, payload и уникальный Telegram charge ID.
- `Workout`, `WorkoutExercise` и `WorkoutSet` — фактические результаты; они не изменяют шаблоны. Снимки названия и техники в записи занятия сохраняют контекст истории при редактировании справочника.
- `BodyWeightEntry` хранит историю массы тела; `UserNote` привязывает заметки к занятию.
- `UserProfile.timezone` хранит валидный IANA timezone; неделя, месяц и даты истории вычисляются в локальном календаре пользователя.
- Для частых выборок индексируются Telegram ID, `(user_id, started_at)`, `(program_id, published)` и `(user_id, program_id)`. Уникальные ограничения защищают charge ID, invoice payload и не допускают более одной активной покупки программы; после подтверждённого возврата её можно купить снова.
- Программы и упражнения, используемые историей, архивируются, а не физически удаляются. Статистика недели/месяца и рекорды на MVP вычисляются по дневнику.

## REST API

Все пользовательские endpoints имеют префикс `/api/v1`. Защищённые запросы передают `Authorization: Bearer <JWT>`. Входные DTO валидируются; ошибки имеют единый JSON-формат, ошибки полей перечисляются в `errors`, конфликты ограничений БД возвращают `409`. `401` означает отсутствие действительной аутентификации, `403` — недостаточную роль/доступ, `404` — отсутствующий ресурс, `400` — некорректный запрос.

| Метод и путь | Назначение | Доступ |
|---|---|---|
| `POST /auth/telegram` | Тело `{ "initData": "..." }`; проверить подпись и срок действия, создать/найти пользователя и выдать access- и refresh-токены | Публичный, подпись Telegram обязательна |
| `POST /auth/refresh` | Тело `{ "refreshToken": "..." }`; ротировать refresh-токен и выдать новые access- и refresh-токены | Публичный, требуется действительный refresh token |
| `POST /auth/logout` | Тело `{ "refreshToken": "..." }`; отозвать refresh token | Публичный, неизвестный токен не раскрывается |
| `GET /me` | Текущая учётная запись и состояние анкеты | Авторизованный |
| `GET /profile` | Получить профиль | Авторизованный |
| `PUT /profile` | Создать/обновить анкету (`name`, `gender`, `age`, `heightCm`, `weightKg`, `trainingGoal`, `fitnessLevel`, `timezone`, по умолчанию `UTC` для старых клиентов); вес записывается в историю | Авторизованный |
| `GET /profile/weight` | История массы тела | Авторизованный |
| `POST /profile/weight` | Добавить измерение | Авторизованный |
| `GET /programs?access=FREE\|PAID` | Каталог программ, включая число занятий | Публичный |
| `GET /programs/{id}` | Описание программы | Публичный |
| `GET /programs/{id}/workouts` | Содержимое программы | Авторизованный; покупка для `PAID` |
| `POST /programs/{id}/purchase` | Создать Stars invoice | Авторизованный |
| `GET /me/purchases` | Купленные программы | Авторизованный |
| `POST /purchases/{programId}/refund` | Запросить возврат Stars и отозвать доступ после подтверждения Bot API | Владелец покупки |
| `POST /workouts` | Начать занятие по шаблону или собственное (название и список упражнений) | Авторизованный |
| `GET /workouts?from=&to=` | История завершённых занятий; фильтр принимает обе даты или ни одной | Авторизованный |
| `GET /workouts/active` | Получить последнюю незавершённую тренировку (204, если её нет) | Авторизованный |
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

Счет действует один час по умолчанию (`app.payment.invoice-ttl`); просроченные PENDING переводятся в FAILED плановой задачей каждые 10 минут. Для действующего PENDING повторный запрос возвращает новую ссылку Bot API с тем же payload, а счет после истечения закрывается перед созданием нового, сохраняя уникальный индекс V7. Pre-checkout отклоняет просроченный счет, но подтвержденный Telegram `successful_payment` обрабатывается даже для FAILED/просроченного счета и выдаёт доступ с предупреждением в логе. Удаление программы из admin API означает снятие с публикации/архивацию. Упражнения также архивируются, чтобы сохранить ссылки фактической истории. Перед обработкой платежа сервер проверяет payload, пользователя, валюту и ожидаемую сумму; webhook проверяется через `X-Telegram-Bot-Api-Secret-Token`. Успешная оплата привязывается к Telegram charge ID и обрабатывается идемпотентно. Индекс не допускает создания нескольких открытых invoice для одной пары пользователь/программа. Возврат разрешён в течение 48 часов (`app.payment.refund-window`) и пока не завершено более одной тренировки (`app.payment.refund-max-completed-workouts`); после ответа Telegram завершение повторяется, а задача-сверка обрабатывает застрявшие `REFUND_PENDING`.

Удаление `ProgramWorkout` сохраняет фактическую тренировку: FK `workouts.program_workout_id` использует `ON DELETE SET NULL`. Новые номера workout и exercise выдаются как `MAX(sequence_no) + 1`, а не по числу оставшихся строк.

Swagger UI и `/v3/api-docs` включены только в профиле `dev`; в `prod` они отключены и не открыты в security rules. Rate limit работает в памяти процесса отдельно по IP и user ID: начальные лимиты (`app.rate-limit.*`) — 10 auth/IP/мин, 60 auth/user/час, 30 refresh/IP/мин, 120 refresh/user/час, 20 purchase/IP/час и 5 purchase/user/час. Это process-local ограничитель для одного backend-инстанса; при горизонтальном масштабировании нужен общий store.

Реализованы вход Telegram/JWT с ротацией refresh-токенов, профиль с timezone и история массы тела, каталог, серверная проверка доступа, выполнение и история тренировок, заметки и статистика, Telegram Stars, возвраты с временным/тренировочным ограничением и административный API. Миграции V3–V11 сохраняют снимки шаблонов в тренировках, поддерживают отзыв покупок и архивирование, предотвращают дублирующие открытые платежи, разрешают повторную покупку после возврата, приводят тип валюты платежа к JPA-модели, добавляют refresh_tokens/срок действия счетов и timezone профиля. Питание, активность и восстановление остаются отдельными будущими доменными модулями.

## План реализации

1. Этап 1 — архитектура, модель данных, API-контракт, проектная структура и Docker Compose.
2. Этап 2 — Spring Boot, PostgreSQL/Flyway, доменная модель и репозитории, Telegram initData/JWT, REST API.
3. Этап 3 — React, Telegram SDK, маршрутизация и мобильная навигация.
4. Этапы 4–5 — выполнение занятий, дневник, заметки и прогресс.
5. Этап 6 — Stars, идемпотентные webhook-и, административные функции.
6. Этап 7 — тесты, безопасность, Docker deployment и production-настройки.
