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

## Локальная инфраструктура

1. Создайте локальный файл окружения: `Copy-Item .env.example .env`.
2. Замените `JWT_SECRET` криптографически случайным значением не короче 32 байт, задайте токен бота в `TELEGRAM_BOT_TOKEN` и отдельный секрет webhook в `TELEGRAM_WEBHOOK_SECRET`.
3. Запустите PostgreSQL: `docker compose --env-file .env -f infra/docker-compose.yml up -d postgres`.
4. Проверьте готовность контейнера: `docker compose --env-file .env -f infra/docker-compose.yml ps`.

`.env` содержит только локальные настройки и не должен попадать в git. Секреты Telegram Bot API и JWT задаются через окружение.

## Frontend Mini App

Запустите Vite-клиент из отдельного терминала:

```powershell
Set-Location frontend
npm install
npm run dev
```

Dev-сервер проксирует `/api` на `http://localhost:8080`; для другого адреса задайте `VITE_API_PROXY_TARGET`. Для доступа через Cloudflare Quick Tunnel перед запуском укажите только hostname из выданной ссылки: `$env:VITE_ALLOWED_HOSTS = "example.trycloudflare.com"`. Несколько разрешённых hostname можно перечислить через запятую. Клиент использует Telegram `initData` для входа и не подменяет его тестовыми данными. Для проверки авторизации откройте приложение через Telegram; вне Telegram отобразится подсказка. В production задайте `VITE_API_BASE_URL` (по умолчанию `/api/v1`, same-origin) и укажите публичный origin фронтенда в `CORS_ALLOWED_ORIGINS`.

`npm run build` проверяет типы TypeScript и создаёт production-сборку в `frontend/dist`.

## Backend API

При запущенном PostgreSQL запустите backend из корня репозитория:

```powershell
$env:JWT_SECRET = (Get-Content .env | Where-Object { $_ -match '^JWT_SECRET=' }).Split('=', 2)[1]
$env:TELEGRAM_BOT_TOKEN = (Get-Content .env | Where-Object { $_ -match '^TELEGRAM_BOT_TOKEN=' }).Split('=', 2)[1]
mvn -f backend/pom.xml spring-boot:run
```

Swagger UI доступен по адресу `http://localhost:8080/swagger-ui.html`. Реализованные маршруты:

- `POST /api/v1/auth/telegram` — тело `{ "initData": "<Telegram.WebApp.initData>" }`; проверяет подпись и срок действия, затем выдаёт JWT.
- `GET /api/v1/me` — текущий пользователь и состояние анкеты.
- `GET/PUT /api/v1/profile` — получение и заполнение анкеты. PUT принимает `name`, `gender`, `age`, `heightCm`, `weightKg`, `trainingGoal`, `fitnessLevel`; текущий вес сохраняется в истории.
- `GET/POST /api/v1/profile/weight` — история измерений и новая запись `{ "weightKg": 75.5, "measuredOn": "2026-12-04" }`.
- `GET /api/v1/programs?access=FREE|PAID` и `GET /api/v1/programs/{id}` — каталог и публичное описание программы.
- `GET /api/v1/programs/{id}/workouts` — содержимое программы; требует JWT, платная программа также требует подтверждённую запись о покупке.
- `POST /api/v1/workouts` — начать занятие по шаблону `{ "programWorkoutId": 1 }` или создать собственную тренировку с названием и упражнениями; backend копирует назначения в запись пользователя.
- Пример своей тренировки: `{ "title": "Верх тела", "exercises": [{ "name": "Жим гантелей", "technique": "Опускайте вес подконтрольно.", "sets": 3, "reps": "8-12", "restSeconds": 60 }] }`. Упражнения и подходы сохраняются в фактической тренировке отдельно от каталога шаблонов.
- `GET /api/v1/workouts?from=YYYY-MM-DD&to=YYYY-MM-DD` и `GET /api/v1/workouts/{id}` — история завершённых тренировок (границы периода задаются вместе) и подробности занятия.
- `PATCH /api/v1/workouts/{id}/exercises/{exerciseId}`, `POST /api/v1/workouts/{id}/exercises/{exerciseId}/sets`, `PATCH /api/v1/workouts/{id}/sets/{setId}`, `POST /api/v1/workouts/{id}/complete`, `POST /api/v1/workouts/{id}/notes` — пропуск упражнения, запись подхода, завершение занятия и заметки. Все операции ограничены владельцем записи.
- `GET /api/v1/stats/summary`, `/stats/records`, `/stats/weight` — число занятий за неделю/месяц, личные рекорды и динамика веса.
- `POST /api/v1/programs/{id}/purchase` — создать Telegram Stars invoice в валюте `XTR`. После открытия ссылки Mini App показывает результат оплаты только как UX-событие; полный доступ выдаётся исключительно после обработки Telegram `successful_payment`.
- `POST /api/v1/telegram/webhook` — принимать `pre_checkout_query`, `successful_payment` и `/paysupport`. Настройте Telegram webhook на этот URL с заголовком `X-Telegram-Bot-Api-Secret-Token`, совпадающим с `TELEGRAM_WEBHOOK_SECRET`. Не публикуйте секрет и используйте HTTPS.
- `POST /api/v1/purchases/{programId}/refund` — запросить возврат Stars для собственной покупки; сервис отзывает доступ только после подтверждения Bot API.
- `/api/v1/admin/**` — управление пользователями, программами, занятиями, справочником упражнений и назначениями. Доступ ограничен ролью `ADMIN` на backend.

Flyway автоматически создаёт схему и пять демонстрационных программ при запуске API. Миграции V3–V4 добавляют снимки назначений и название занятия в факт тренировки; V5–V8 добавляют отзыв доступа после возврата, архивирование упражнений, защиту от повторных открытых invoice и возможность повторной покупки после возврата; V9 согласует тип валюты платежа в PostgreSQL с JPA-моделью. Команда тестов: `mvn -f backend/pom.xml test`.

## Статус разработки

- [x] Этап 1: архитектура, модель данных, контракт API и локальный PostgreSQL.
- [x] Этап 2: Spring Boot backend, Telegram-аутентификация, профиль и каталог.
- [x] Этап 3: React Mini App, Telegram SDK, мобильная навигация, каталог и профиль.
- [x] Этап 4: режим тренировки, подходы, таймер отдыха, пропуск упражнений и сохранение результатов.
- [x] Этап 5: дневник, собственные тренировки, заметки и статистика.
- [x] Этап 6: Telegram Stars, обработка webhook/возвратов и администрирование.
- [ ] Этап 7: интеграционные проверки и production-развёртывание.
