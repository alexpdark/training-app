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
2. Замените все примерные секреты: `POSTGRES_PASSWORD`, `JWT_SECRET` (не короче 32 байт), `TELEGRAM_BOT_TOKEN` и `TELEGRAM_WEBHOOK_SECRET`; укажите публичный frontend origin в `CORS_ALLOWED_ORIGINS`.
3. Соберите и запустите PostgreSQL, backend и frontend: `docker compose --env-file .env -f infra/docker-compose.yml up --build -d`.
4. Откройте Mini App по `http://localhost:8081` (или порту `FRONTEND_PORT`) и проверьте состояние: `docker compose --env-file .env -f infra/docker-compose.yml ps`.

PostgreSQL по умолчанию опубликован только на `127.0.0.1:5432`; backend доступен frontend внутри Docker-сети, наружу опубликован только frontend. `.env` не добавляйте в git. Compose использует профиль `prod`: Swagger отключён, а пароль БД, JWT secret, bot token и webhook secret обязательны. Для локальной разработки с Vite используйте `SPRING_PROFILES_ACTIVE=dev`.

## Frontend Mini App

Запустите Vite-клиент из отдельного терминала:

```powershell
Set-Location frontend
npm install
npm run dev
```

Dev-сервер проксирует `/api` на `http://localhost:8080`; для другого адреса задайте `VITE_API_PROXY_TARGET`. Для доступа через Cloudflare Quick Tunnel перед запуском укажите только hostname из выданной ссылки: `$env:VITE_ALLOWED_HOSTS = "example.trycloudflare.com"`. Несколько разрешённых hostname можно перечислить через запятую. Клиент использует Telegram `initData` для входа и не подменяет его тестовыми данными. Для проверки авторизации откройте приложение через Telegram; вне Telegram отобразится подсказка. В production задайте `VITE_API_BASE_URL` (по умолчанию `/api/v1`, same-origin) и укажите публичный origin фронтенда в `CORS_ALLOWED_ORIGINS`.

`npm run build` проверяет типы TypeScript и создаёт production-сборку в `frontend/dist`. Для проверок frontend выполните `npm test` и `npm run lint` из каталога `frontend`.

## Backend API

При запущенном PostgreSQL запустите backend из корня репозитория:

```powershell
$env:SPRING_PROFILES_ACTIVE = 'dev'
$env:DATABASE_PASSWORD = (Get-Content .env | Where-Object { $_ -match '^POSTGRES_PASSWORD=' }).Split('=', 2)[1]
$env:JWT_SECRET = (Get-Content .env | Where-Object { $_ -match '^JWT_SECRET=' }).Split('=', 2)[1]
$env:TELEGRAM_BOT_TOKEN = (Get-Content .env | Where-Object { $_ -match '^TELEGRAM_BOT_TOKEN=' }).Split('=', 2)[1]
$env:TELEGRAM_WEBHOOK_SECRET = (Get-Content .env | Where-Object { $_ -match '^TELEGRAM_WEBHOOK_SECRET=' }).Split('=', 2)[1]
mvn -f backend/pom.xml spring-boot:run
```

Swagger UI доступен по адресу `http://localhost:8080/swagger-ui.html` только при активном профиле `dev`; в `prod` UI и `/v3/api-docs` отключены. Реализованные маршруты:

- `POST /api/v1/auth/telegram` — тело `{ "initData": "<Telegram.WebApp.initData>" }`; проверяет подпись и срок действия, затем выдаёт access JWT и refresh token.
- `POST /api/v1/auth/refresh` и `/api/v1/auth/logout` — ротация refresh token и завершение сессии.
- `GET /api/v1/me` — текущий пользователь и состояние анкеты.
- `GET/PUT /api/v1/profile` — получение и заполнение анкеты. PUT принимает `name`, `gender`, `age`, `heightCm`, `weightKg`, `trainingGoal`, `fitnessLevel`, `timezone`; текущий вес сохраняется в истории.
- `GET/POST /api/v1/profile/weight` — история измерений и новая запись `{ "weightKg": 75.5, "measuredOn": "2026-12-04" }`.
- `GET /api/v1/programs?access=FREE|PAID` и `GET /api/v1/programs/{id}` — каталог и публичное описание программы.
- `GET /api/v1/programs/{id}/workouts` — содержимое программы; требует JWT, платная программа также требует подтверждённую запись о покупке.
- `POST /api/v1/workouts` — начать занятие по шаблону `{ "programWorkoutId": 1 }` или создать собственную тренировку с названием и упражнениями; backend копирует назначения в запись пользователя.
- Пример своей тренировки: `{ "title": "Верх тела", "exercises": [{ "name": "Жим гантелей", "technique": "Опускайте вес подконтрольно.", "sets": 3, "reps": "8-12", "restSeconds": 60 }] }`. Упражнения и подходы сохраняются в фактической тренировке отдельно от каталога шаблонов.
- `GET /api/v1/workouts?from=YYYY-MM-DD&to=YYYY-MM-DD` и `GET /api/v1/workouts/{id}` — история завершённых тренировок (границы периода задаются вместе) и подробности занятия.
- `GET /api/v1/workouts/active` — последняя незавершённая тренировка; Mini App предлагает её продолжить после перезагрузки.
- `PATCH /api/v1/workouts/{id}/exercises/{exerciseId}`, `POST /api/v1/workouts/{id}/exercises/{exerciseId}/sets`, `PATCH /api/v1/workouts/{id}/sets/{setId}`, `POST /api/v1/workouts/{id}/complete`, `POST /api/v1/workouts/{id}/notes` — пропуск упражнения, запись подхода, завершение занятия и заметки. Все операции ограничены владельцем записи.
- `GET /api/v1/stats/summary`, `/stats/records`, `/stats/weight` — число занятий за неделю/месяц, личные рекорды и динамика веса.
- `POST /api/v1/programs/{id}/purchase` — создать Telegram Stars invoice в валюте `XTR`. После открытия ссылки Mini App показывает результат оплаты только как UX-событие; полный доступ выдаётся исключительно после обработки Telegram `successful_payment`.
- `POST /api/v1/telegram/webhook` — принимать `pre_checkout_query`, `successful_payment` и `/paysupport`. Настройте Telegram webhook на этот URL с заголовком `X-Telegram-Bot-Api-Secret-Token`, совпадающим с `TELEGRAM_WEBHOOK_SECRET`. Не публикуйте секрет и используйте HTTPS.
- `POST /api/v1/purchases/{programId}/refund` — запросить возврат Stars для собственной покупки; сервис отзывает доступ только после подтверждения Bot API.
- `/api/v1/admin/**` — управление пользователями, программами, занятиями, справочником упражнений и назначениями. Доступ ограничен ролью `ADMIN` на backend.

Flyway автоматически создаёт схему и демонстрационные программы при запуске API. Миграции V3–V11 добавляют снимки тренировок, отзыв доступа, архивирование, защиту счетов, refresh tokens, TTL счетов и timezone профиля. Access JWT живёт 30 минут, refresh token — 30 дней; счёт действует час. Возврат доступен 48 часов и максимум после одной завершённой тренировки (оба значения настраиваются). Условия rate limiting задаются переменными `RATE_LIMIT_*`. Backend-тесты: `mvn -f backend/pom.xml test` (интеграционный тест требует Docker/Testcontainers); frontend: `npm run lint`, `npm test`, `npm run build` из `frontend`. GitHub Actions выполняет backend `verify` и все frontend-проверки.

## Статус разработки

- [x] Этап 1: архитектура, модель данных, контракт API и локальный PostgreSQL.
- [x] Этап 2: Spring Boot backend, Telegram-аутентификация, профиль и каталог.
- [x] Этап 3: React Mini App, Telegram SDK, мобильная навигация, каталог и профиль.
- [x] Этап 4: режим тренировки, подходы, таймер отдыха, пропуск упражнений и сохранение результатов.
- [x] Этап 5: дневник, собственные тренировки, заметки и статистика.
- [x] Этап 6: Telegram Stars, обработка webhook/возвратов и администрирование.
- [ ] Этап 7: интеграционные проверки и production-развёртывание.
