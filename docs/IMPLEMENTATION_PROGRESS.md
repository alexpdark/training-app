# Прогресс реализации Fitness Platform

Актуально на 2026-12-21. Подробные исходные находки: [`PROJECT_AUDIT.md`](PROJECT_AUDIT.md).

## Этапы

| Этап | Статус | Результат / следующий шаг |
|---|---|---|
| A — аудит | Завершён | Добавлен `docs/PROJECT_AUDIT.md`; зафиксированы пути, приоритеты, имеющиеся функции и результаты доступных проверок. |
| B — критические ошибки и техдолг | В работе | Реализованы backend refresh/logout, access checks с `revokedAt`, expiry invoice/оплаты, refund policy/reconciliation, timezone, active workout, rate-limit wiring, security headers и validation; новая миграция `V12`. Требуется полноценный запуск backend tests и исправление выявленных compile/runtime проблем. |
| C — UI, Dashboard, тренировка | В работе | Добавлены HashRouter/BackButton, активная тренировка и resume prompt, sessionStorage retry для подходов, реальные dashboard summary/history/weight; legacy `App.tsx` и API по-прежнему требуют декомпозиции. |
| D — календарь, история, аналитика | Ожидает | API фильтров/пагинации, расписание и реальные пользовательские агрегаты. |
| E — библиотека упражнений | Ожидает | Метаданные/поиск/фильтры/альтернативы и admin CRUD. |
| F — питание | Ожидает | Цели, продукты, дневник и историю через PostgreSQL/API. |
| G — восстановление и рекомендации | Ожидает | Ручные показатели восстановления и простые объяснимые рекомендации. |
| H — admin и коммерция | Ожидает | Полная панель admin, история платежей/продаж и оценка программ. |
| I — безопасность, тесты, production | Ожидает | Security/controller/integration tests, CI, полноценный Compose, backup/restore и deployment docs. |

## Ограничения проверки

- Исходный frontend production build проходил; в ходе текущей реализации добавлены scripts Vitest и ESLint, текущая проверка запускается.
- Backend-команды тестирования пока нельзя выполнить: Maven и wrapper отсутствуют; наличие Docker CLI не подтверждает доступный daemon.
- Не менять применённые миграции `V1`–`V11`; schema changes оформлять миграциями `V12+`.