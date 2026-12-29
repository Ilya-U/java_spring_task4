# Платформа отзывов о фильмах

REST API для платформы отзывов о фильмах: PostgreSQL с миграциями Flyway,
документация OpenAPI и защита на Spring Security с JWT-аутентификацией и
разграничением доступа по ролям `USER` / `ADMIN`.

## Стек

- Java 17
- Spring Boot 3.x (Web, Data JPA, Security)
- Gradle Kotlin DSL
- PostgreSQL, Flyway
- JJWT (HS256, секрет не короче 32 байт)
- springdoc-openapi (Swagger UI)

## Быстрый старт

1. **Запустите PostgreSQL**

```bash
docker compose up -d
```

Это поднимет Postgres на `localhost:5432` с БД `moviereviews`
и пользователем/паролем `moviereviews`.

> Если база осталась от версии до Spring Security, в ней лежат пароли
> открытым текстом — такие пользователи не смогут войти. Проще начать
> с чистого тома: `docker compose down -v && docker compose up -d`.

2. **Задайте секрет JWT и запустите приложение**

Секрет подписи берётся из переменной окружения `JWT_SECRET`
(минимум 32 байта). Для локальной разработки есть значение по умолчанию,
в продакшене его обязательно нужно заменить своим.

```bash
# Linux/macOS
export JWT_SECRET='my-super-secret-value-at-least-32-bytes-long'
./gradlew bootRun

# Windows (cmd)
set JWT_SECRET=my-super-secret-value-at-least-32-bytes-long
gradlew.bat bootRun
```

Срок жизни токена — `app.jwt.expires-seconds` (по умолчанию 3600).

3. **API документация (Swagger UI)**

Откройте http://localhost:8080/docs

## Демонстрационные учётки

| Логин | Пароль      | Роль    |
|-------|-------------|---------|
| alice | Alice#2026  | USER    |
| bob   | Bob#2026    | USER    |
| admin | Admin#2026! | ADMIN   |

В БД хранятся только BCrypt-хеши паролей.

## Аутентификация

Получите токен через логин и передавайте его в заголовке
`Authorization: Bearer <JWT>` во всех защищённых запросах.

```bash
curl -s -X POST http://localhost:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"alice","password":"Alice#2026"}'
```

Ответ:

```json
{
  "token": "eyJhbGciOiJIUzI1NiJ9.<...>.<...>",
  "expiresAt": 1798000000
}
```

`expiresAt` — момент истечения токена в epoch-секундах. Выданные токены
не отзываются: после смены пароля старый токен действует до истечения срока.

Пример защищённого запроса с токеном-заглушкой:

```bash
curl -s http://localhost:8080/api/movies \
  -H 'Authorization: Bearer <JWT>'
```

## Правила доступа

| Операция                            | Кем доступна          |
|-------------------------------------|-----------------------|
| `POST /api/users/register`          | публично              |
| `POST /api/auth/login`              | публично              |
| Swagger UI, `/v3/api-docs`, `/error`| публично              |
| `GET /api/movies`, `GET /api/movies/{id}` | USER, ADMIN     |
| `POST/PUT/DELETE /api/movies...`    | только ADMIN          |
| `GET /api/movies/{movieId}/reviews`, `GET /api/reviews/{id}` | USER, ADMIN |
| `POST /api/reviews`                 | USER, ADMIN (один отзыв пользователя на фильм) |
| `PUT /api/reviews/{id}`             | только владелец       |
| `DELETE /api/reviews/{id}`          | владелец или ADMIN    |
| `PUT /api/users/me/password`        | любой аутентифицированный пользователь |

Текущий пользователь берётся из токена, заголовок `X-User-Id` больше не используется.

## Ключевые URL

### Auth
- `POST /api/auth/login` — логин, выдаёт JWT

### Users
- `POST /api/users/register` — регистрация (роль `USER`, 201; дубликат имени → 409)
- `PUT /api/users/me/password` — смена пароля: проверяет текущий пароль,
  успех → 204 без тела, неверный текущий пароль → 401, пустые поля → 400

### Movies
- `GET /api/movies` — список (с пагинацией; поддерживает page, size, sort)
- `GET /api/movies/{id}` — получить по id
- `POST /api/movies` — создать (ADMIN)
- `PUT /api/movies/{id}` — обновить (ADMIN)
- `DELETE /api/movies/{id}` — удалить (ADMIN)

### Reviews
- `GET /api/movies/{movieId}/reviews` — список отзывов к фильму (пагинация)
- `GET /api/reviews/{id}` — получить отзыв
- `POST /api/reviews` — создать отзыв от имени текущего пользователя
  (повторный отзыв на тот же фильм → 409)
- `PUT /api/reviews/{id}` — обновить отзыв (только владелец)
- `DELETE /api/reviews/{id}` — удалить отзыв (владелец или ADMIN)

Пример смены пароля:

```bash
curl -s -o /dev/null -w '%{http_code}\n' -X PUT http://localhost:8080/api/users/me/password \
  -H 'Authorization: Bearer <JWT>' \
  -H 'Content-Type: application/json' \
  -d '{"currentPassword":"Alice#2026","newPassword":"NewAlice#2026"}'
# 204
```

## Формат ошибок

Все ошибки возвращаются единым JSON-телом:

```json
{
  "timestamp": "2026-12-29T20:01:48+05:00",
  "status": 401,
  "error": "Unauthorized",
  "code": "UNAUTHORIZED",
  "message": "Authentication is required",
  "path": "/api/movies"
}
```

| HTTP | code                     | Когда                                   |
|------|--------------------------|-----------------------------------------|
| 400  | `BAD_REQUEST`            | пустые/некорректные поля запроса        |
| 401  | `UNAUTHORIZED`           | нет токена, токен испорчен или истёк    |
| 401  | `INVALID_CREDENTIALS`    | неверный логин или пароль               |
| 401  | `INVALID_CURRENT_PASSWORD` | неверный текущий пароль при смене     |
| 403  | `FORBIDDEN`              | недостаточно прав / чужой отзыв         |
| 404  | `NOT_FOUND`              | ресурс не найден                        |
| 409  | `CONFLICT`               | дубликат имени пользователя или отзыва  |

## Миграции и начальные данные

- `V1__init.sql` — создает таблицы `users`, `movies`, `reviews` + индексы.
- `V2__seed.sql` — начальные данные: пользователи alice и bob, фильмы, отзывы.
- `V3__add_user_roles.sql` — колонка `role` (`USER`/`ADMIN`), настоящие
  BCrypt-хеши демо-учёток и администратор `admin`.
- `V4__one_review_per_movie.sql` — уникальное ограничение `(movie_id, user_id)`;
  перед его добавлением старые дубликаты отзывов удаляются (остаётся самый новый).

## Тесты

```bash
./gradlew test        # Windows: gradlew.bat test
```

Покрыты регистрация с BCrypt, логин и выдача JWT, доступ без токена (401),
ролевой доступ к фильмам (403/201), владение отзывами, один отзыв на фильм (409)
и смена пароля (204/400/401).
