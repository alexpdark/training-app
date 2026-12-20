# Fitness Platform

Telegram Mini App для тренировочных программ, учёта занятий и прогресса. Проект разделён на React-клиент и Spring Boot API; полное архитектурное описание, схема данных и REST API находятся в [`docs/architecture.md`](docs/architecture.md).

## Технологии

- Backend: Java 21, Spring Boot 3, Spring Security, Spring Data JPA, Flyway.
- Frontend: React, TypeScript, Vite, Telegram Mini Apps SDK.
- Хранилище: PostgreSQL.
- Инфраструктура: Docker Compose.

## Структура репозитория

```text
backend/       Spring Boot API
frontend/      React Telegram Mini App
infra/         Docker Compose и конфигурация инфраструктуры
docs/          архитектура, ER-диаграмма и контракт API
```

## Запуск через Docker Compose

1. Создайте локальный файл окружения: `Copy-Item .env.example .env`.
2. Задайте уникальные `POSTGRES_PASSWORD`, случайный `JWT_SECRET` минимум 32 байта, `TELEGRAM_BOT_TOKEN` и отдельный `TELEGRAM_WEBHOOK_SECRET`.
3. Соберите и запустите весь стек: `docker compose --env-file .env -f infra/docker-compose.yml up --build -d`.
4. Откройте `http://localhost:8081` (или порт из `FRONTEND_PORT`) и проверьте состояние: `docker compose --env-file .env -f infra/docker-compose.yml ps`.

Compose запускает PostgreSQL 16, Spring Boot backend и nginx frontend; backend ждёт успешного healthcheck PostgreSQL, frontend — backend. PostgreSQL доступен с хоста только через `127.0.0.1:${POSTGRES_PORT:-5432}`; backend-порт наружу не публикуется. Flyway применяет миграции при старте API. Для публичного Telegram webhook настройте HTTPS reverse proxy перед frontend/backend и укажите правильный `CORS_ALLOWED_ORIGINS`.

`.env` содержит только локальные секреты и не должен попадать в Git. Production-контейнер запускается с профилем `prod`; Springdoc отключён. Параметры настройки: `JWT_EXPIRATION` (по умолчанию `PT30M`), `JWT_REFRESH_EXPIRATION` (`P30D`), `PAYMENT_INVOICE_TTL` (`PT1H`), `PAYMENT_REFUND_WINDOW` (`PT48H`), `PAYMENT_REFUND_MAX_COMPLETED_WORKOUTS` (`1`) и `PAYMENT_REFUND_RECONCILE_AFTER` (`PT10M`). Доступны также переменные rate limit из `application.yml` (`RATE_LIMIT_*`).

## Frontend Mini App

Запустите Vite-клиент из отдельного терминала:

```powershell
Set-Location frontend
npm install
npm run dev
```

Dev-сервер проксирует `/api` на `http://localhost:8080`; для другого адреса задайте `VITE_API_PROXY_TARGET`. Для доступа через Cloudflare Quick Tunnel перед запуском укажите только hostname из выданной ссылки: `$env:VITE_ALLOWED_HOSTS = "example.trycloudflare.com"`. Несколько разрешённых hostname можно перечислить через запятую. Клиент использует Telegram `initData` для входа и не подменяет его тестовыми данными. Для проверки авторизации откройте приложение через Telegram; вне Telegram отобразится подсказка. В production задайте `VITE_API_BASE_URL` (по умолчанию `/api/v1`, same-origin) и укажите публичный origin фронтенда в `CORS_ALLOWED_ORIGINS`.

`npm run lint`, `npm test` и `npm run build` запускают ESLint, Vitest/Testing Library и проверку типов с production-сборкой соответственно.

## Backend API

Для запуска backend отдельно от Compose требуются Java 21, Maven, PostgreSQL и environment variables. В dev включите профиль `dev`:

```powershell
$env:DATABASE_URL = 'jdbc:postgresql://localhost:5432/fitness'
$env:DATABASE_USERNAME = 'fitness'
$env:DATABASE_PASSWORD = '<локальный пароль PostgreSQL>'
$env:JWT_SECRET = '<случайная строка минимум 32 байта>'
$env:TELEGRAM_BOT_TOKEN = '<токен бота>'
$env:TELEGRAM_WEBHOOK_SECRET = '<секрет Telegram webhook>'
$env:CORS_ALLOWED_ORIGINS = 'http://localhost:5173'
$env:SPRING_PROFILES_ACTIVE = 'dev'
mvn -f backend/pom.xml spring-boot:run
```

Swagger UI включён только для разработки (`dev` profile). В `prod` OpenAPI endpoints отключены. Реализованные маршруты:

- `POST /api/v1/auth/telegram` — тело `{ "initData": "<Telegram.WebApp.initData>" }`; проверяет подпись/срок действия и выдаёт access JWT + refresh token.
- `POST /api/v1/auth/refresh` — тело `{ "refreshToken": "..." }`; ротирует token, повторное использование отзывает активную цепочку пользователя.
- `POST /api/v1/auth/logout` — тело `{ "refreshToken": "..." }`; отзывает переданный token.
- `GET /api/v1/me` — текущий пользователь и состояние анкеты.
- `GET/PUT /api/v1/profile` — получение и заполнение анкеты. PUT принимает `name`, `gender`, `age`, `heightCm`, `weightKg`, `trainingGoal`, `fitnessLevel`, `timezone`; текущий вес сохраняется в истории.
- `GET/POST /api/v1/profile/weight` — история измерений и новая запись `{ "weightKg": 75.5, "measuredOn": "2026-12-04" }`.
- `GET /api/v1/programs?access=FREE|PAID` и `GET /api/v1/programs/{id}` — каталог и публичное описание программы.
- `GET /api/v1/programs/{id}/workouts` — содержимое программы; требует JWT, платная программа также требует подтверждённую запись о покупке.
- `POST /api/v1/workouts` — начать занятие по шаблону `{ "programWorkoutId": 1 }` или создать собственную тренировку с названием и упражнениями; backend копирует назначения в запись пользователя.
- `GET /api/v1/workouts/active` — получить незавершённое занятие для восстановления после перезапуска (ответ `204` при отсутствии активной сессии).
- Пример своей тренировки: `{ "title": "Верх тела", "exercises": [{ "name": "Жим гантелей", "technique": "Опускайте вес подконтрольно.", "sets": 3, "reps": "8-12", "restSeconds": 60 }] }`. Упражнения и подходы сохраняются в фактической тренировке отдельно от каталога шаблонов.
- `GET /api/v1/workouts?from=YYYY-MM-DD&to=YYYY-MM-DD` и `GET /api/v1/workouts/{id}` — история завершённых тренировок (границы периода задаются вместе и интерпретируются в timezone профиля) и подробности занятия.
- `PATCH /api/v1/workouts/{id}/exercises/{exerciseId}`, `POST /api/v1/workouts/{id}/exercises/{exerciseId}/sets`, `PATCH /api/v1/workouts/{id}/sets/{setId}`, `POST /api/v1/workouts/{id}/complete`, `POST /api/v1/workouts/{id}/notes` — пропуск упражнения, запись подхода, завершение занятия и заметки. Все операции ограничены владельцем записи.
- `GET /api/v1/stats/summary`, `/stats/records`, `/stats/weight` — число занятий за неделю/месяц, личные рекорды и динамика веса.
- `POST /api/v1/programs/{id}/purchase` — создать Telegram Stars invoice в валюте `XTR`. После открытия ссылки Mini App показывает результат оплаты только как UX-событие; полный доступ выдаётся исключительно после обработки Telegram `successful_payment`.
- `POST /api/v1/telegram/webhook` — принимать `pre_checkout_query`, `successful_payment` и `/paysupport`. Настройте Telegram webhook на этот URL с заголовком `X-Telegram-Bot-Api-Secret-Token`, совпадающим с `TELEGRAM_WEBHOOK_SECRET`. Не публикуйте секрет и используйте HTTPS.
- `POST /api/v1/purchases/{programId}/refund` — запросить возврат Stars для собственной покупки; сервис отзывает доступ только после подтверждения Bot API.
- `/api/v1/admin/**` — управление пользователями, программами, занятиями, справочником упражнений и назначениями. Доступ ограничен ролью `ADMIN` на backend.

Flyway автоматически создаёт схему и начальный каталог программ при запуске API. `V10` добавляет hashed refresh tokens и срок invoice, `V11` — timezone профиля, `V12` — фиксацию подтверждённого Telegram возврата, `V13` — сохранение `program_id` в истории тренировок. Уже применённые миграции не редактировать; следующие изменения схемы оформлять `V14+`. Возврат по умолчанию ограничен 48 часами и одной завершённой тренировкой программы; подтверждённый возврат завершает access revoke, а неопределённый результат остаётся в reconciliation retry.

## Проверки

Backend unit и integration tests (PostgreSQL Testcontainers требует работающий Docker daemon): `mvn -f backend/pom.xml test`. Полная frontend-проверка из каталога `frontend`: `npm ci`, `npm run lint`, `npm test`, `npm run build`. GitHub Actions выполняет backend `mvn verify` и все три frontend-проверки.

## Статус разработки

- [x] Основные MVP-сценарии: Telegram login, каталог, профиль/вес, выполнение и история тренировок, Stars и базовый admin API.
- [x] Refresh lifecycle, timezone, invoice TTL, политики/сверка возвратов, восстановление активной тренировки, CI frontend checks и Docker Compose.
- [ ] Завершить разделение монолитного `App.tsx`, полный Dashboard, календарь и аналитика.
- [ ] Реализовать питание, восстановление, рекомендации и расширенную библиотеку упражнений.
- [ ] Расширить admin-коммерцию и backend integration/security/workout-flow coverage; backend проверки требуют Maven и Docker daemon.

Текущий подробный аудит и незавершённые работы: [`docs/PROJECT_AUDIT.md`](docs/PROJECT_AUDIT.md) и [`docs/IMPLEMENTATION_PROGRESS.md`](docs/IMPLEMENTATION_PROGRESS.md).
