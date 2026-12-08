# Task Management System (TaskFlow)

Fullstack-система управления задачами для команд: проекты, канбан-доска, подзадачи, приглашения в команды, уведомления и админ-панель.

## Возможности

- Регистрация и аутентификация по JWT (stateless, Spring Security)
- Роли и права доступа: администратор, тимлид, участник команды (проверки на уровне методов через `@PreAuthorize`)
- Команды: создание, приглашения по email, управление составом
- Проекты и задачи: приоритеты, дедлайны, статусы (NEW → IN_PROGRESS → REVIEW → DONE), подзадачи-чеклисты
- Личная статистика: счётчики задач в работе, просроченных, топ приоритетных
- Уведомления внутри системы и журнал аудита действий (для администратора)
- Канбан-доска с drag-and-drop, тёмная/светлая темы оформления
- Swagger UI с автогенерацией OpenAPI-документации

## Технологии

| Слой | Стек |
|---|---|
| Бэкенд | Java 17, Spring Boot 3.2 (Web, Data JPA, Security, Validation), MapStruct, Lombok |
| База данных | PostgreSQL, миграции — Flyway |
| Аутентификация | JWT (jjwt), BCrypt |
| Фронтенд | Next.js 16, React 19, TypeScript, Tailwind CSS 4, Radix UI / shadcn, @hello-pangea/dnd |
| Тесты | JUnit 5, Spring Boot Test (интеграционные, H2) |
| Инфраструктура | Docker, Docker Compose, Maven, npm |

## Архитектура

```
front/                     Next.js-приложение (App Router)
  app/                     страницы и layout
  components/              UI-компоненты (в т.ч. shadcn/ui)
  lib/api.ts               централизованный API-клиент (fetch + JWT)
src/main/java/org/example/tms/
  controllers/             REST-контроллеры (тонкие, валидация входа)
  service/                 бизнес-логика, транзакции
  repository/              Spring Data JPA
  entity/                  JPA-сущности
  dto/                     request/response DTO
  mapper/                  MapStruct-мапперы entity ↔ DTO
  security/                JWT-фильтр, SecurityConfig, проверки прав
  exception/               единый обработчик ошибок (@RestControllerAdvice)
src/main/resources/
  db/migration/            Flyway-миграции (V1…V16)
```

## Быстрый старт (Docker Compose)

Требуется только Docker.

```bash
cp .env.example .env   # при необходимости поменяйте значения
docker compose up --build
```

После запуска:

- Фронтенд: http://localhost:3000
- API: http://localhost:8080
- Swagger UI: http://localhost:8080/swagger-ui.html

PostgreSQL поднимается автоматически, схема накатывается Flyway-миграциями. Данные сохраняются в volume `db_data`.

## Локальный запуск без Docker

Требуется Java 17+, Maven 3.9+, Node.js 22+, PostgreSQL 14+.

### Бэкенд

```bash
# Создайте БД
createdb tms_db

# Задайте переменные окружения (Windows PowerShell: $env:JWT_SECRET="...")
export DB_URL=jdbc:postgresql://localhost:5432/tms_db
export DB_USERNAME=postgres
export DB_PASSWORD=postgres
export JWT_SECRET=$(openssl rand -base64 48)   # минимум 32 символа

mvn spring-boot:run
```

### Фронтенд

```bash
cd front
cp .env.example .env.local   # укажите NEXT_PUBLIC_API_BASE_URL
npm install
npm run dev                  # http://localhost:3000
```

## Тесты

```bash
mvn verify
```

Интеграционные тесты поднимают всё приложение на H2 в памяти и проходят основной сценарий: регистрация → логин → команда → проект → задача → смена статуса, а также негативные случаи (неверный пароль, запрос без токена, невалидные данные).

## Переменные окружения

| Переменная | По умолчанию | Описание |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/tms_db` | JDBC-URL базы данных |
| `DB_USERNAME` / `DB_PASSWORD` | `postgres` / `postgres` | Учётные данные БД |
| `JWT_SECRET` | — (обязательная) | Ключ подписи JWT, минимум 32 символа |
| `JWT_EXPIRATION_MS` | `86400000` | Время жизни токена (24 ч) |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:3000` | Разрешённые источники CORS, через запятую |
| `SERVER_PORT` | `8080` | Порт бэкенда |
| `NEXT_PUBLIC_API_BASE_URL` | `http://localhost:8080` | URL API для фронтенда (на этапе сборки) |

## Известные ограничения

- Комментарии к задачам и пользовательские настройки на фронтенде хранятся локально (эндпоинты на бэкенде пока не реализованы).
