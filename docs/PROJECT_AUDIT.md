# Аудит Fitness Platform

Дата проверки: 2026-12-21. Это baseline-аудит состояния коммита `8f9e326` до реализации этапов B–I в текущей работе; рабочее дерево на момент аудита было чистым. `.env` не отслеживается Git; содержимое секретного файла не читалось. Для актуального состояния после изменений см. `docs/IMPLEMENTATION_PROGRESS.md`.

## Краткий вывод

Проект — работающий по основным сценариям MVP, а не законченная фитнес-платформа. Существуют Telegram-вход, профиль и вес, каталог, тренировки с записями подходов, дневник/базовая статистика, Telegram Stars и ограниченная панель администратора. Части более поздней реализации оставлены в дереве как неиспользуемые модули или фоновые задачи и не согласованы с backend/API.

Критические технические пробелы: backend содержит вызовы отсутствующих методов в задачах сверки платежей; серверные refresh/logout отсутствуют, хотя миграция и frontend-клиент для них заведены; задачи оплаты не могут быть запущены без исправления wiring. Полноценные CI-проверки сейчас также не воспроизводятся локально: frontend build проходит, но scripts `test`/`lint` отсутствуют; Maven недоступен, а POM не содержит Testcontainers, используемых интеграционным тестом.

## Проверки исходного состояния

| Проверка | Результат |
|---|---|
| `frontend`: `npm run build` | Успешно: `tsc -b` и Vite production build завершились без ошибок. |
| `frontend`: `npm test` | Не запустился: в `frontend/package.json` нет script `test`. |
| `frontend`: lint | Не запускался: script `lint` также отсутствует. |
| `mvn -f backend/pom.xml test` | Не запускался: `mvn` и Maven wrapper отсутствуют в окружении/репозитории. |
| `git diff --check` | Успешно; дерево было чистым. |
| Миграции | В репозитории есть `V1`–`V11`; новые изменения должны идти начиная с `V12`. |

## Реализовано или частично реализовано

| Область | Фактическое состояние | Местоположение |
|---|---|---|
| Архитектура | Один Spring Boot modular monolith; домены `auth`, `user`, `program`, `workout`, `payment`, `admin`, `common`. Отдельных backend-модулей `nutrition`, `recovery`, `analytics`, `notification` нет. | `backend/src/main/java/com/fitness/platform/` |
| Telegram auth | Проверка Telegram `initData` и выдача HS256 JWT реализованы. JWT имеет TTL `PT15M`; refresh/revoke endpoints не существуют. В БД/классе есть задел `refresh_tokens`, но он не используется. | `auth/AuthService.java`, `auth/AuthController.java`, `auth/RefreshToken.java`, `V10__add_refresh_tokens_and_invoice_expiry.sql` |
| Профиль | Сохраняются имя, пол, возраст, рост, цель, уровень и записи веса. Миграция `V11` добавила колонку `timezone`, но entity, DTO, service и statistics её не читают/сохраняют. | `user/ProfileController.java`, `user/ProfileService.java`, `user/UserProfile.java`, `user/WorkoutService.java` |
| Программы и оплата | Публичный каталог и описание, проверка платного доступа в каталоге, Stars invoice, webhook pre-checkout/success, список активных покупок и возврат присутствуют. Успешная оплата проверяется сервером и повтор по тому же charge идемпотентен. | `program/ProgramController.java`, `program/ProgramService.java`, `payment/PaymentService.java`, `payment/TelegramWebhookController.java` |
| Тренировки | Есть шаблонные/собственные тренировки, снимки упражнений, изменение/запись подхода, пропуск, заметки и завершение. UI умеет timer и посылает изменения на сервер. | `workout/WorkoutController.java`, `workout/WorkoutService.java`, `frontend/src/App.tsx` |
| История и аналитика | История завершённых занятий, счётчики за неделю/месяц, простые максимумы по упражнениям и история веса. Нет пагинации и полного набора аналитических метрик/графиков. | `workout/WorkoutController.java`, `user/StatsController.java`, `workout/WorkoutRepository.java` |
| Упражнения | Есть минимальный справочник `name`/`technique`/`mediaUrl`, назначение к занятию и архивирование в admin API. Публичного поиска/фильтров/альтернатив и полноценной классификации нет. | `program/Exercise.java`, `admin/AdminController.java`, `admin/AdminService.java` |
| Администрирование | Роль `ADMIN` проверяется на backend; доступны пользователи, программы, занятия, упражнения и назначения. Нет dashboard, управления ролями, медиа upload, платежей/покупок и статистики продаж. | `config/SecurityConfig.java`, `admin/AdminController.java` |
| Инфраструктурные заделы | Есть backend/frontend Dockerfiles, nginx static/proxy config, prod/dev YAML и workflow. Compose фактически запускает только PostgreSQL. | `backend/Dockerfile`, `frontend/Dockerfile`, `infra/nginx/default.conf`, `infra/docker-compose.yml`, `.github/workflows/ci.yml` |

## Проблемы по приоритету

| Приоритет | Проблема и место | Риск / предлагаемое решение |
|---|---|---|
| P0 | `PaymentInvoiceExpiryJob` вызывает несуществующий `PaymentTransactionRepository.failExpiredPending`; `RefundReconciliationJob` вызывает несуществующие `findRefundPendingIdsBefore`, `completeByTransactionId` и `cancelByTransactionId`. Scheduling не включён в `FitnessPlatformApplication`. | Backend main sources не согласованы, expiry/reconciliation не работают. Реализовать атомарные методы репозитория и сервиса, включить scheduling и покрыть переходы статусов тестами. |
| P0 | `backend/pom.xml` не содержит Testcontainers, хотя `DatabaseMigrationIntegrationTest` импортирует их; `AuthServiceTest` ожидает конструктор и refresh-методы, отсутствующие в `AuthService`. | Тестовая компиляция не пройдёт. Согласовать тесты/API и добавить совместимые Testcontainers dependencies; затем запускать `mvn verify` в окружении с Docker. |
| P1 | Нет `POST /auth/refresh` и `/auth/logout`; JWT TTL 15 минут. | Во время тренировки пользователь теряет возможность сохранять результаты. Реализовать hashed refresh token, ротацию, replay revoke/logout, endpoint security и общий refresh в API-клиенте. |
| P1 | `V10` добавила `payment_transactions.expires_at`, но `PaymentTransaction`/`PaymentInvoiceService` его не используют; повторный активный счёт приводит к 409, pre-checkout не проверяет expiry. Любой webhook success после перехода в `FAILED` сейчас отклоняется. | Можно заблокировать повторную покупку или принять просроченный pre-checkout; подтверждённая Telegram оплата может не выдать доступ. Подключить TTL и безопасную обработку подтверждённых webhook, сохранив статус/идемпотентность. |
| P1 | `WorkoutService.startProgramWorkout` использует `existsByUser_IdAndProgram_Id`, не учитывая `revokedAt`. | После возврата доступ может остаться. Использовать только активную покупку и покрыть сценарии отсутствующей/активной/отозванной покупки. |
| P1 | `WorkoutService` не предотвращает несколько незавершённых тренировок; GET `/workouts/active` отсутствует. Сохранение зависит от сетевого запроса и не имеет локальной очереди/повтора с idempotency key. | Дубли активных сессий и потеря изменений при offline/закрытии Mini App. Добавить серверную блокировку активной сессии, endpoint восстановления и устойчивую синхронизацию с серверной идемпотентностью. |
| P1 | `ApiRateLimiter` объявлен, но ни один endpoint не вызывает методы limiter. `SecurityConfig` не задаёт требуемые security headers. | Лимиты на login/refresh/purchase фактически не действуют; усилить endpoint wiring/filter и security headers, доверять proxy IP только в заданной схеме. |
| P1 | `WorkoutService` считает даты по UTC; профиль timezone не поддерживается API при том, что frontend-модуль пытается отправить его. | Ошибочные границы дня/недели. Подключить поле через validated DTO и вычислять интервалы в IANA timezone; добавить boundary-тесты. |
| P1 | `frontend/src/App.tsx` содержит 1431 строку и использует старый `frontend/src/api.ts`. Параллельные `frontend/src/features/*` и `frontend/src/api/*` не подключены к приложению. | Есть два расходящихся UI/API слоя: модульный API-client реализует часть refresh-поведения, но пользовательский экран его не использует. Переносить компоненты поэтапно с тестами; удалить дубли только после миграции. |
| P1 | CI вызывает `npm run lint` и `npm test`, но соответствующих scripts/dependencies/config в `frontend/package.json` нет. | Frontend job падает гарантированно на первом отсутствующем script. Добавить ESLint/Vitest/Testing Library scripts и подключить существующие тесты. |
| P2 | Dashboard в `App.tsx` отображает цель профиля и выбранную бесплатную программу, а не статистику/активность; дата/следующая тренировка/вес/питание/напоминания отсутствуют. | Это не dashboard из спецификации. Добавлять данные через реальные backend endpoint-ы; не подменять цифры демо-значениями. |
| P2 | Навигация в `App.tsx` ограничена «Главная/Тренировки/Дневник/Профиль» и admin; `HashRouter`, `BackButton`, `MainButton` не подключены. | Нет route-level навигации и системной Telegram-кнопки «Назад». Вводить маршруты без изменения существующих операций Mini App. |
| P2 | UI стилизован преимущественно под тёмный режим, Telegram theme colors читаются один раз; нет полноценной светлой темы/обработки themeChanged. Loading/error/empty states и inline errors используются непоследовательно; нет toast/подтверждений опасных действий. | Недостатки UX/accessibility и непредсказуемая смена Telegram-темы. Централизовать токены темы, статусы и feedback-компоненты. |
| P2 | Программа показывает стилизованный placeholder artwork вместо `coverUrl`; каталог не содержит цели, частоты в неделю, примера содержания/истории покупок/оценки. | Каталог не раскрывает коммерческие условия и часть реальных метаданных. Расширять DTO/схему только новыми миграциями и отображать реальные данные. |
| P2 | Нет календаря, расписания и переносов занятий; Diary запрашивает всю историю сразу и не предлагает date/program/type filters. | Пользователь не может планировать и фильтровать занятия. Нужны schedule entity/API, пагинация и UI календаря/фильтров. |
| P2 | Упражнения не имеют muscle groups, equipment, difficulty/type/alternatives; нет библиотеки поиска и публичного endpoint. | Справочник ограничен контентом админки. Расширять модель/DTO, фильтры, поиск и административные CRUD безопасными новыми миграциями. |
| P2 | Есть только простые count/max и история веса; нет объёма/длительности в агрегатах, streak, сравнений и датированных PR. | Аналитика неполная; создать пользовательские агрегаты с pagination и графиками из реальных данных PostgreSQL. |
| P2 | Не реализованы nutrition, food catalog/diary, recovery (pulse/sleep/fatigue), rule-based recommendations и reminder module. | Большие отсутствующие домены, не нужно имитировать локальными статическими значениями. Проектировать и добавлять отдельными vertical slices после базовой надёжности. |
| P2 | Admin API покрывает контент частично; нет платежных списков/продаж, статистики и загрузки/валидации файлов. | Административные задачи из спецификации не завершены; сначала определить безопасное storage-подключение, лимиты файлов и права. |
| P2 | `infra/docker-compose.yml` запускает только Postgres и публикует `${POSTGRES_PORT:-5432}:5432` без loopback bind; `application.yml` содержит локальный пароль по умолчанию. | Небезопасный/неполный prod deployment. Скрыть DB по умолчанию или привязать к `127.0.0.1`, добавить сервисы, healthchecks, secrets/backup/restore инструкции, убрать default password. |
| P2 | `application-prod.yml` отключает springdoc, но prod-профиль не активируется включённой Compose-конфигурацией; безопасность также permit-all для Swagger URL. | При запуске без профиля поведение зависит от конфигурации среды. Явно активировать prod profile и дополнительно закрыть документацию в prod. |
| P2 | Документация заявляет refresh/logout, а также не отражает `V10`/`V11`; есть повтор `GET /workouts?from=&to=`. README отмечает этапы как завершённые, хотя функциям недостаёт описанного контракта. | Документация вводит в заблуждение. Обновлять вместе с каждым vertical slice, отделять «реализовано» от «запланировано». |

## Порядок устранения

1. Этап B: восстановить согласованную компиляцию backend и критичные auth/payment/workout access сценарии; добавить тесты и обеспечить запускаемые frontend test/lint scripts.
2. Этап C: модульный интерфейс, реальный dashboard и безопасное восстановление workout session.
3. Этапы D–E: календарь/пагинация/аналитика и полноценный справочник упражнений.
4. Этапы F–G: nutrition, recovery и rule-based recommendations отдельными backend/frontend vertical slices.
5. Этап H: завершение коммерческих и административных функций.
6. Этап I: безопасность, integration/security tests, production Compose, backup/restore и документация deployment.

Все изменения схемы после текущей `V11` должны быть только новыми миграциями `V12+`; существующие `V1`–`V11` не редактировать.