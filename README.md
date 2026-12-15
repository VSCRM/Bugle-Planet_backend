# Bugle Planet — Backend

<p align="center">
  <img alt="Java" src="https://img.shields.io/badge/Java-25-437291?logo=openjdk&logoColor=white" />
  <img alt="Spring Boot" src="https://img.shields.io/badge/Spring_Boot-4.1.3-6DB33F?logo=springboot&logoColor=white" />
  <img alt="PostgreSQL" src="https://img.shields.io/badge/PostgreSQL-18-4169E1?logo=postgresql&logoColor=white" />
  <img alt="Flyway" src="https://img.shields.io/badge/Flyway-migrations-CC0200?logo=flyway&logoColor=white" />
  <img alt="JWT" src="https://img.shields.io/badge/JWT-HS256-000000?logo=jsonwebtokens&logoColor=white" />
  <img alt="OpenAPI" src="https://img.shields.io/badge/API%20docs-OpenAPI%203-85EA2D?logo=swagger&logoColor=black" />
  <img alt="Docker" src="https://img.shields.io/badge/Docker-Compose%20%2B%20image-2496ED?logo=docker&logoColor=white" />
  <img alt="Cloudinary" src="https://img.shields.io/badge/Cloudinary-pictures-3448C5?logo=cloudinary&logoColor=white" />
  <img alt="Tests" src="https://img.shields.io/badge/tests-258%20%28JUnit%20%2B%20Testcontainers%29-25A162?logo=junit5&logoColor=white" />
  <a href="./LICENSE"><img alt="License: MIT" src="https://img.shields.io/badge/license-MIT-green" /></a>
</p>

The server side of **Bugle Planet**, a news portal for the Ukrainian city of Kalush: a Spring Boot monolith with a JSON
REST API for three roles (reader / journalist / administrator) — news in two languages, registration and sign-in with
email and password or with Google, saved news, a journalist's editor with picture uploads, password recovery by email,
and an administrator's area for users, moderation and statistics.

**🔗 Frontend repository:** [https://github.com/VSCRM/Bugle-Planet](https://github.com/VSCRM/Bugle-Planet) — the React
app that consumes this API (see [Frontend Integration](#frontend-integration)).

**🌐 Frontend demo:** [https://vscrm.github.io/Bugle-Planet/](https://vscrm.github.io/Bugle-Planet/)

**📦 Backend repository:**
[https://github.com/VSCRM/Bugle-Planet_backend](https://github.com/VSCRM/Bugle-Planet_backend)

**📘 Swagger UI (once the app is running):**
[http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html) · raw spec:
[http://localhost:8080/v3/api-docs](http://localhost:8080/v3/api-docs)

---

## Table of Contents

- [Bugle Planet — Backend](#bugle-planet--backend)
    - [Table of Contents](#table-of-contents)
    - [Features](#features)
    - [Tech Stack](#tech-stack)
    - [Architecture](#architecture)
        - [Layers](#layers)
        - [Design Patterns](#design-patterns)
    - [Authentication and Roles](#authentication-and-roles)
    - [Business Rules](#business-rules)
    - [API Endpoints](#api-endpoints)
    - [Errors](#errors)
    - [Database and Migrations](#database-and-migrations)
    - [Getting Started](#getting-started)
    - [Choosing the Database](#choosing-the-database)
    - [Environment Variables](#environment-variables)
    - [Google Sign-In Setup](#google-sign-in-setup)
    - [Mail Setup](#mail-setup)
    - [Pictures and Cloudinary Setup](#pictures-and-cloudinary-setup)
    - [Testing](#testing)
    - [API Documentation](#api-documentation)
    - [Deployment](#deployment)
    - [Releases and Docker Image](#releases-and-docker-image)
    - [Project Structure](#project-structure)
    - [Security](#security)
    - [Known Limitations](#known-limitations)
    - [Author](#author)
    - [License](#license)

---

## Features

**Reader**

- Registration and sign-in (email + password) or sign-in with Google
- News in Ukrainian and English: the language comes from the `Accept-Language` header; a news item that exists in one
  language only is shown in that language to everybody
- A personal list of saved news
- Profile: nickname, password (a Google-only account creates its first one), profile photo
- Password recovery with a one-time code sent by email

**Journalist**

- Everything a reader can do
- Publishing, editing and deleting **own** news (headline, summary, text, category, one picture with a credit line and a
  confirmation of the rights to the picture)
- Uploading article pictures; a full name that is shown as the author of the news

**Administrator**

- Everything a journalist can do
- A list of users with a search; changing a role; blocking and unblocking an account (takes effect on the very next
  request)
- Moderation: every news item can be deleted, the demo news included
- Statistics: every journalist with the number of news items, total views and headlines

**Across the board**

- Every error is `application/problem+json` (RFC 9457) with a stable machine-readable `code`
- Sign-in protection: five wrong passwords block the email for 15 minutes; unknown emails are counted too, so the answer
  never tells which accounts exist
- Pictures (JPEG, PNG, WebP, up to 8 MB) are kept in the database or in **Cloudinary** (free plan); the type is decided
  from the first bytes of the file, not from what the client claims
- The recovery email is sent in the background (`@Async`) over SMTP or, where SMTP ports are blocked (Render free), over
  the EmailJS HTTPS API; an unreachable mail server never blocks a request
- One setting chooses the database: the Postgres container of `compose.yaml` or a hosted one (Neon)
- Swagger UI with an Authorize button, a Docker image, a Render Blueprint and a script that packs a GitHub Release

## Tech Stack

| Technology                                                                              |         Version          | Purpose                                                                     |
|-----------------------------------------------------------------------------------------|:------------------------:|-----------------------------------------------------------------------------|
| [Java](https://openjdk.org/)                                                            |    25 (JDK 25.0.4.1)     | Language and runtime                                                        |
| [Spring Boot](https://spring.io/projects/spring-boot)                                   |          4.1.3           | Application framework, dependency management                                |
| [Spring Web MVC](https://docs.spring.io/spring-framework/reference/web/webmvc.html)     |     managed by Boot      | REST controllers, validation, multipart uploads                             |
| [Spring Security](https://spring.io/projects/spring-security)                           |     managed by Boot      | Resource Server (JWT), OAuth2 Client (Google), two filter chains            |
| [Spring Data JPA](https://spring.io/projects/spring-data-jpa)                           |     managed by Boot      | Repositories                                                                |
| [Hibernate ORM](https://hibernate.org/orm/)                                             |       7.4.15.Final       | JPA provider; the schema is only validated (`ddl-auto = validate`)          |
| [Hibernate Validator](https://hibernate.org/validator/)                                 |     managed by Boot      | Request body validation (`@Valid` + records)                                |
| [Flyway](https://flywaydb.org/)                                                         |     managed by Boot      | Database schema migrations                                                  |
| [PostgreSQL](https://www.postgresql.org/)                                               | 18 (image `postgres:18`) | Database                                                                    |
| [Spring Boot Actuator](https://docs.spring.io/spring-boot/reference/actuator/)          |     managed by Boot      | `health` endpoint only                                                      |
| [Nimbus JOSE + JWT](https://connect2id.com/products/nimbus-jose-jwt)                    |     managed by Boot      | Signing and verifying JWT (HS256)                                           |
| [springdoc-openapi](https://springdoc.org/)                                             |          3.0.0           | OpenAPI 3 spec and Swagger UI                                               |
| [Spring Mail](https://docs.spring.io/spring-framework/reference/integration/email.html) |     managed by Boot      | HTML emails with the recovery code (SMTP)                                   |
| [EmailJS](https://www.emailjs.com/) REST API                                            |            —             | The same email over HTTPS, where SMTP ports are blocked                     |
| [Cloudinary](https://cloudinary.com/) REST API                                          |            —             | Picture storage on the free plan, signed upload and delete, no SDK          |
| [Lombok](https://projectlombok.org/)                                                    |     managed by Boot      | Boilerplate reduction                                                       |
| [Log4j2](https://logging.apache.org/log4j/2.x/)                                         |     managed by Boot      | Logging (Logback is excluded)                                               |
| [dotenv-java](https://github.com/cdimascio/dotenv-java)                                 |          3.2.0           | Loading `.env` and `JWT.env`                                                |
| [Docker Compose](https://docs.docker.com/compose/)                                      |            —             | PostgreSQL for development (started by Spring Boot itself)                  |
| [Docker](https://www.docker.com/) (`eclipse-temurin:25-jdk` / `25-jre`)                 |            —             | Two-stage production image (see [Deployment](#deployment))                  |
| [Render](https://render.com/) + [Neon](https://neon.com/)                               |            —             | Hosting of the API and of the PostgreSQL database (free tiers)              |
| [JUnit Jupiter](https://junit.org/) + [Testcontainers](https://testcontainers.com/)     |     managed by Boot      | Integration tests against a real PostgreSQL 18, MockMvc                     |
| [Maven](https://maven.apache.org/) via the Maven Wrapper                                |  3.10.2 (wrapper 3.3.4)  | Build tool, no local install needed                                         |
| spring-boot-maven-plugin, maven-compiler-plugin, maven-surefire-plugin                  |     managed by Boot      | Run and package (`-Duser.timezone=UTC`), compile with Lombok, run the tests |

Libraries without their own number are pinned by the Spring Boot 4.1.3 parent. To list every exact version run
`./mvnw dependency:tree` (libraries) or `./mvnw help:effective-pom` (plugins).

## Architecture

A single monolith with no external services except PostgreSQL and, optionally, an SMTP server or EmailJS (recovery
emails) and Cloudinary (pictures). The browser talks to the API directly; the server keeps no sessions — every request
is
authenticated by its JWT.

### Layers

```
HTTP → web (controllers) → service (business logic) → repository (JPA) → PostgreSQL
            ↑                          ↑                    ↘ storage → Cloudinary
       dto (records)             entity + error
```

- **`web`** — thin controllers: input validation and a call to a service. The user id always comes from the JWT, never
  from the request body.
- **`service`** — all business logic and transactions.
- **`repository`** — Spring Data; row locking (`SELECT … FOR UPDATE`) where two requests could race (sign-in counter,
  recovery code, the administrators).
- **`entity` / `dto`** — database entities are kept apart from public responses (the password hash never leaves the
  server).
- **`storage`** — where the bytes of pictures live when they are not in the database (Cloudinary).
- **`error`** — `ApiException` with an `ErrorCode`, and a single `GlobalExceptionHandler`.
- **`security` / `config`** — JWT, password rules, the two Spring Security chains, OpenAPI, the first administrator.

### Design Patterns

- **Strategy** — `PasswordResetMailer` (`SmtpPasswordResetMailer` / `EmailJsPasswordResetMailer` /
  `LoggingPasswordResetMailer`, chosen by `MAIL_ENABLED` and `MAIL_PROVIDER`) and `ImageStorage` (
  `CloudinaryImageStorage`,
  present only with `IMAGE_STORAGE=cloudinary`; without it the pictures stay in the database).
- **Repository** — Spring Data repositories over the entities.
- **DTO** — requests and responses are `record`s, entities never leave the service layer.
- **Translations table** — a news item has one row per language (`article_translations`), so a language can be added
  without touching the article.
- **Idempotency** — saving a news item that is already saved and removing one that is not saved are not errors; the view
  counter answers `204` whether or not it counted.
- **After-commit side effects** — an object in Cloudinary is deleted only after the transaction that removed the picture
  has committed, so a rolled-back request never loses a picture.
- **Fail fast** — a missing required setting stops the start with its name (for example `DB_URL` with `DATABASE=neon`).

## Authentication and Roles

1. `POST /api/auth/register` or `/api/auth/login` returns a `token` (JWT, HS256) and the user's data. The token is sent
   in
   every request as `Authorization: Bearer <token>`. No cookie is set.
2. The token contains `sub` (user id), `role`, `email`, `iss = bugle-planet`, `iat` and `exp` (1 hour by default). The
   user is loaded again on **every** request, so a blocked, demoted or deleted account is cut off at once.
3. **Sign-in with Google:** the frontend opens `/oauth2/authorization/google`. On success the browser returns to
   `FRONTEND_URL/oauth-callback#token=<JWT>`, on failure to `FRONTEND_URL/login?error=google`. `FRONTEND_URL` must
   include the frontend's base path (for the Vite dev server: `http://localhost:5173`; on GitHub Pages
   `https://vscrm.github.io/Bugle-Planet`). A new Google account gets the `USER` role and no password; an account with
   the
   same verified email is linked to the existing one, and its old password is dropped. See
   [Google Sign-In Setup](#google-sign-in-setup).
4. There are two Spring Security chains: the first serves only the Google handshake (a short-lived session for
   `state`/`nonce`), the second serves the whole JSON API: stateless, Bearer JWT only, deny by default.
5. Roles: `USER`, `JOURNALIST`, `ADMIN`. Nobody becomes an administrator through the API: registration always creates a
   `USER`; roles are changed by an administrator, and the first administrator comes from `.env`.

| Role       | Can do                                                                                                   |
|------------|----------------------------------------------------------------------------------------------------------|
| Anonymous  | Read the news, count a view, register, sign in, recover a password, open a picture and the documentation |
| User       | Everything above, plus own profile, saved news, own profile photo                                        |
| Journalist | Everything a user can, plus publish, edit and delete own news, upload article pictures                   |
| Admin      | Everything a journalist can, plus users (role, blocking), deleting any news item, journalist statistics  |

The first administrator is created on startup from `BOOTSTRAP_ADMIN_EMAIL` / `BOOTSTRAP_ADMIN_PASSWORD` if no account
with that email exists yet (the password follows the usual rules). An existing account with that email is never changed.

## Business Rules

- **Registration.** The email is the login (case-insensitive, unique). The nickname is optional (2–32 characters without
  `<` and `>`); when it is missing, the part of the email before `@` is used. The role is always `USER`.
- **Password.** 8–72 Latin characters (72 is the BCrypt limit) without spaces, with an uppercase letter, a lowercase
  letter
  and a digit — the same rules as the frontend. Passwords are stored as BCrypt hashes. A Google-only account has no
  password until its owner sets one in the profile.
- **Sign-in protection.** Five wrong passwords for one email block it for 15 minutes (`429`, with `Retry-After`).
  Unknown
  emails are counted too, and the hash comparison always runs, so neither the answer nor the time tells which accounts
  exist. A correct password clears the counter. Guessing the *current* password in the profile has its own counter.
- **News.** A news item belongs to a category (17 categories, with Ukrainian and English names) and has one text per
  language: headline, summary, content (the content is returned only when one item is opened, not in the list). The list
  is
  newest first. 16 demo news items are created by migration `V6`.
- **Language.** `Accept-Language` starting with `en` gives English, anything else Ukrainian. A news item that exists in
  one language only is shown in that language to readers of both.
- **Views.** `POST /api/articles/{id}/view` increases the counter. Opening the news item never changes it. The author's
  own openings and an administrator's are not counted, and the answer is the same `204` either way, so it does not tell
  who is who.
- **Saved news.** One news item can be saved by one user once. The list is newest saved first. Saving twice and removing
  what is not saved are not errors; saving an unknown item is `404`.
- **Journalist's news.** A journalist sees and changes only their own news; somebody else's item is answered exactly
  like a
  missing one (`404`), so its existence is not revealed. Limits (checked again on the server, the frontend is only a
  convenience): headline 5–150, summary 20–300, text 100–20 000 characters, category must be one of the known ones. The
  author, dates, views and "featured" are never taken from the request. The text is stored in the language of the site
  at
  that moment.
- **Article pictures.** A picture is attached by the id of a previous upload (`POST /api/images`, kind `article`). It
  must be
  uploaded by this very journalist and not used by another news item, and `rightsConfirmed` must be `true`. A replaced
  or
  removed picture is deleted; so is the picture of a deleted news item.
- **Profile.** Nickname (2–32), full name (up to 120, shown as the author of the journalist's news, an empty string
  clears it),
  password and profile photo; only what is sent changes. Changing an existing password needs the current one (a wrong
  one
  is `400 wrong_password`, not `401`, because the frontend signs the user out on any `401` that carried a token). A
  photo
  must be an avatar picture this very user uploaded; an empty `avatarImageId` removes it.
- **Pictures.** JPEG, PNG and WebP only (SVG and GIF are refused on purpose: an SVG can carry a script), up to 8 MB, the
  type is read from the file's first bytes. Article pictures need the journalist or administrator role; a profile photo
  needs only a signed-in user. `GET /api/images/{id}` is public (an `<img>` tag cannot send a token); with Cloudinary it
  answers `302` to the picture there.
- **Administration.** An administrator cannot change their own account in the admin area (`cannot_modify_self`), and the
  last active administrator stays an active administrator (`last_admin`); administrators who change accounts at the same
  moment queue up on a row lock, so the check is reliable.
- **Password recovery.** A 6-digit code, valid for 15 minutes, single-use, only its hash is stored, locked after 5 wrong
  attempts. The request always answers `200`, even for an unknown or blocked email, and a new code is not issued within
  60
  seconds of the previous one. The reset signs the user in and lifts a sign-in block.
- **First administrator.** Created once on startup; if both `BOOTSTRAP_ADMIN_*` values are not set, nothing is created.

## API Endpoints

Base URL: `http://localhost:8080`. Everything except the rows marked "—" requires the `Authorization: Bearer <token>`
header. 26 API endpoints, plus the documentation and the Actuator health.

| Method   | Endpoint                           |   Access   | Description                                                                     |
|----------|------------------------------------|:----------:|---------------------------------------------------------------------------------|
| `GET`    | `/api/health`                      |     —      | Liveness check                                                                  |
| `POST`   | `/api/auth/register`               |     —      | Register a reader, returns a token                                              |
| `POST`   | `/api/auth/login`                  |     —      | Sign in, returns a token                                                        |
| `GET`    | `/api/auth/me`                     |  Any role  | The signed-in user (also the way to check that a stored token still works)      |
| `POST`   | `/api/auth/forgot-password`        |     —      | Send a recovery code by email                                                   |
| `POST`   | `/api/auth/reset-password`         |     —      | Set a new password with the code, returns a token                               |
| `GET`    | `/oauth2/authorization/google`     |     —      | Start the Google sign-in                                                        |
| `GET`    | `/api/articles`                    |     —      | All news, newest first, cards without the full text                             |
| `GET`    | `/api/articles/{id}`               |     —      | One news item with the full text                                                |
| `POST`   | `/api/articles/{id}/view`          |     —      | Count a view (`204`; a token is optional: the author and admins are skipped)    |
| `GET`    | `/api/users/me/saved`              |  Any role  | My saved news, newest saved first                                               |
| `PUT`    | `/api/users/me/saved/{articleId}`  |  Any role  | Save a news item (`204`, idempotent)                                            |
| `DELETE` | `/api/users/me/saved/{articleId}`  |  Any role  | Remove from my list (`204`, idempotent)                                         |
| `PUT`    | `/api/users/me`                    |  Any role  | Update my profile: nickname, full name, password, photo                         |
| `POST`   | `/api/images`                      |  Any role  | Upload a picture (`multipart/form-data`: `file`, `kind` = `article` / `avatar`) |
| `GET`    | `/api/images/{id}`                 |     —      | The picture itself (or `302` to Cloudinary)                                     |
| `GET`    | `/api/journalist/articles`         | Journalist | My news, newest first                                                           |
| `GET`    | `/api/journalist/articles/{id}`    | Journalist | One of my news items for editing                                                |
| `POST`   | `/api/journalist/articles`         | Journalist | Publish a news item (`201`)                                                     |
| `PUT`    | `/api/journalist/articles/{id}`    | Journalist | Change my news item                                                             |
| `DELETE` | `/api/journalist/articles/{id}`    | Journalist | Delete my news item (`204`)                                                     |
| `GET`    | `/api/admin/users?query=`          |   Admin    | Users; `query` is a part of the email, nickname or full name                    |
| `PATCH`  | `/api/admin/users/{id}`            |   Admin    | Change a role and/or block or unblock a user                                    |
| `GET`    | `/api/admin/articles`              |   Admin    | Every news item, for moderation                                                 |
| `DELETE` | `/api/admin/articles/{id}`         |   Admin    | Delete any news item (`204`)                                                    |
| `GET`    | `/api/admin/stats/journalists`     |   Admin    | Journalists with their numbers, the most productive first                       |
| `GET`    | `/swagger-ui.html`, `/v3/api-docs` |     —      | Documentation (off with `SWAGGER_ENABLED=false`)                                |
| `GET`    | `/actuator/health`                 |     —      | Spring Boot health (the only exposed actuator endpoint)                         |

Searching, filtering by category and sorting of the news happen in the frontend: the list endpoint returns everything.

## Errors

Every error is an RFC 9457 problem (`application/problem+json`) with an extra `code` that the frontend translates; the
text is for people and logs only. Validation errors also carry `fieldErrors`, and a blocked sign-in carries
`retryAfterMinutes` and a `Retry-After` header.

```json
{
    "type": "about:blank",
    "title": "Conflict",
    "status": 409,
    "detail": "This email is already registered",
    "code": "email_taken"
}
```

| `code`                                             | Status | When                                                                          |
|----------------------------------------------------|:------:|-------------------------------------------------------------------------------|
| `invalid_input`                                    |  400   | Validation failed, unknown category or picture, bad `kind` or `imageId`       |
| `weak_password`, `wrong_password`                  |  400   | The new password breaks the rules; the current password is wrong              |
| `invalid_code`, `code_expired`, `code_not_found`   |  400   | Password recovery code problems                                               |
| `cannot_modify_self`, `last_admin`                 |  400   | Administration rules                                                          |
| `rights_required`, `image_type`                    |  400   | A picture without confirmed rights; not a JPEG, PNG or WebP                   |
| `unauthorized`, `invalid_credentials`              |  401   | Missing or invalid token; wrong email or password                             |
| `forbidden`, `account_disabled`                    |  403   | Not enough permissions; the account is blocked                                |
| `not_found`, `user_not_found`, `article_not_found` |  404   | Not found (also somebody else's journalist news)                              |
| `email_taken`                                      |  409   | The email is already registered                                               |
| `image_size`                                       |  413   | A picture is larger than 8 MB                                                 |
| `rate_limit`                                       |  429   | Five wrong passwords in a row                                                 |
| `internal_error`                                   |  500   | Unexpected error, or Cloudinary refused a picture (the upload is rolled back) |

## Database and Migrations

The schema is managed by Flyway; Hibernate only validates it (`ddl-auto = validate`, `open-in-view = false`). Never edit
a
migration that has already been applied — add a new one (`V10__…`): Flyway checks their checksums, and a changed file
stops the start.

| Migration                             | What it creates                                                                                                        |
|---------------------------------------|------------------------------------------------------------------------------------------------------------------------|
| `V1__init.sql`                        | Baseline (empty) version                                                                                               |
| `V2__create_users.sql`                | `users`: accounts, role (`USER` / `JOURNALIST` / `ADMIN`), blocking, Google id, unique lower-case email                |
| `V3__create_login_attempts.sql`       | `login_attempts`: failed sign-ins per email and the end of the block                                                   |
| `V4__create_password_reset_codes.sql` | `password_reset_codes`: hashes of recovery codes, one active code per user                                             |
| `V5__create_news.sql`                 | `categories` (17, reference data), `articles` (views, featured, author, picture), `article_translations` (`uk` / `en`) |
| `V6__seed_demo_articles.sql`          | 16 demo news items about Kalush in both languages (delete the file before the first run to start empty)                |
| `V7__create_saved_articles.sql`       | `saved_articles`: a reader's list, `ON DELETE CASCADE` on both sides                                                   |
| `V8__create_images.sql`               | `images` (kind, type, size, bytes) and the picture columns of `users` and `articles`                                   |
| `V9__images_in_object_storage.sql`    | `images.data` may be empty: the bytes are then in Cloudinary                                                           |

Pictures survive their uploader's account (`owner_id` becomes `NULL`), because they may still illustrate news. The old
`image_url` of the demo news (outside photos) keeps working: the picture shown is `image_id` when it is set, else
`image_url`.

The development database comes from `compose.yaml` (PostgreSQL 18, host port `5434`, development-only credentials).
Spring
Boot starts it automatically and points the datasource at it.

## Getting Started

Requirements: **JDK 25** and **Docker Desktop** (for the database container and for the tests). There is no need to
install Maven: the wrapper downloads Maven 3.10.2 on the first run.

```bash
git clone https://github.com/VSCRM/Bugle-Planet_backend.git
cd Bugle-Planet_backend
```

1. Create the files with your settings. Copy the template and fill it in (
   see [Environment Variables](#environment-variables)):

   ```bash
   cp .env.example .env
   ```

   Generate the token secret: run `SecretGenerator.main()` from the IDE (it writes `JWT.env`, git-ignored), or put
   `JWT_SECRET=<at least 32 characters>` into `.env` (`openssl rand -base64 32`). For a first administrator set
   `BOOTSTRAP_ADMIN_EMAIL` and `BOOTSTRAP_ADMIN_PASSWORD`.

2. Run the application. PostgreSQL starts automatically from `compose.yaml` (Spring Boot Docker Compose support) and the
   Flyway migrations run by themselves:

   ```bash
   ./mvnw spring-boot:run
   ```

   On Windows: `mvnw.cmd spring-boot:run`, or the run configuration of IntelliJ IDEA.

3. Open Swagger UI: [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html).

**First sign-in:** `POST /api/auth/login` with `BOOTSTRAP_ADMIN_EMAIL` and `BOOTSTRAP_ADMIN_PASSWORD`. Copy the `token`,
press **Authorize** in Swagger UI and paste it **without the word `Bearer`**.

To run the whole portal, start the [frontend](https://github.com/VSCRM/Bugle-Planet) next to it
([Frontend Integration](#frontend-integration)).

## Choosing the Database

One setting, `DATABASE` in `.env`, decides which database the backend uses. The values of each choice are the
`database.<choice>.*` lines of `application.properties`; only the chosen one is read.

| `DATABASE=`       | What happens                                                                                                                                          |
|-------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------|
| `local` (default) | Spring Boot starts the Postgres container of `compose.yaml` itself (Docker Desktop must run); nothing else to set                                     |
| `neon`            | No container at all: the application connects to a hosted Postgres with `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` (pool of 5 by default, `DB_POOL_SIZE`) |

With `neon` a missing `DB_URL`, `DB_USERNAME` or `DB_PASSWORD` stops the start and names the key. Neon shows
`postgresql://USER:PASSWORD@HOST/DB?sslmode=require`; write it as `DB_URL=jdbc:postgresql://HOST/DB?sslmode=require`
with
the user and the password as separate values, and turn **Connection pooling off** in Neon (Flyway needs a direct
connection). Pictures and news are not copied between the two databases: switching `DATABASE` means a different set of
data.

The tests never use either one: they start their own throwaway PostgreSQL (`app.database = local` in the test
configuration), so `./mvnw test` cannot touch Neon.

## Environment Variables

All values come from `.env`, `JWT.env` and the environment. A real environment variable always wins over the files. Only
`JWT_SECRET` has no default; every other key has a default that lets a fresh checkout start. **Write comments on their
own
lines, never after a value:** `dotenv` treats a trailing comment as part of the value.

| Variable                                            | Purpose                                                                                                           | Example                                         |
|-----------------------------------------------------|-------------------------------------------------------------------------------------------------------------------|-------------------------------------------------|
| `JWT_SECRET` (in `.env` or `JWT.env`)               | Secret that signs the tokens, at least 32 characters. **Required.** Do not change it after a deploy               | `openssl rand -base64 32`                       |
| `DATABASE`                                          | `local` (default) or `neon`, see [Choosing the Database](#choosing-the-database)                                  | `local`                                         |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`              | The hosted database, required with `DATABASE=neon`                                                                | `jdbc:postgresql://<host>/<db>?sslmode=require` |
| `DB_POOL_SIZE`                                      | Connection pool size with `DATABASE=neon` (default `5`)                                                           | `5`                                             |
| `CORS_ALLOWED_ORIGINS`                              | Allowed frontend origins (scheme + host + port only, no path), comma-separated. Default is the Vite dev server    | `http://localhost:5173`                         |
| `BOOTSTRAP_ADMIN_EMAIL`, `BOOTSTRAP_ADMIN_PASSWORD` | The first administrator, created on startup when both are set                                                     | `admin@example.com`                             |
| `PUBLIC_BASE_URL`                                   | Where the browser reaches **this** backend; picture addresses are built from it (no trailing slash)               | `http://localhost:8080`                         |
| `FRONTEND_URL`                                      | Where the browser returns after Google sign-in, **with the frontend's base path**                                 | `http://localhost:5173`                         |
| `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`          | OAuth client from Google Cloud Console (empty: the app starts, Google sign-in fails at Google)                    | —                                               |
| `IMAGE_STORAGE`                                     | `database` (default) or `cloudinary`                                                                              | `cloudinary`                                    |
| `CLOUDINARY_URL`                                    | With `IMAGE_STORAGE=cloudinary`: `cloudinary://<api key>:<api secret>@<cloud name>`. Contains a secret            | —                                               |
| `CLOUDINARY_FOLDER`                                 | Folder of the pictures in Cloudinary (default `bugle-planet`); use another one for development                    | `bugle-planet-dev`                              |
| `MAIL_ENABLED`                                      | `true` sends real emails, `false` only writes the code to the log (default `false`)                               | `true`                                          |
| `MAIL_PROVIDER`                                     | `smtp` (default) or `emailjs`: email over HTTPS, needed where SMTP ports are blocked (Render free)                | `emailjs`                                       |
| `EMAILJS_SERVICE_ID`, `EMAILJS_TEMPLATE_ID`         | EmailJS service and template (only for `MAIL_PROVIDER=emailjs`)                                                   | `service_xxxxxxx`, `template_xxxxxxx`           |
| `EMAILJS_PUBLIC_KEY`, `EMAILJS_PRIVATE_KEY`         | EmailJS keys; the private key stays on the server                                                                 | —                                               |
| `MAIL_FROM`                                         | Sender address (SMTP only)                                                                                        | `you@gmail.com`                                 |
| `MAIL_HOST`, `MAIL_PORT`                            | SMTP server (only for `MAIL_PROVIDER=smtp`)                                                                       | `smtp.gmail.com`, `587`                         |
| `MAIL_USERNAME`, `MAIL_PASSWORD`                    | SMTP login and password (an App Password for Gmail)                                                               | —                                               |
| `MAIL_SMTP_AUTH`, `MAIL_STARTTLS`                   | `true` or `false`                                                                                                 | `true`                                          |
| `MAIL_EXPOSE_DEV_CODE`                              | **Development only:** return the recovery code in the response (it also reveals which emails exist)               | `false`                                         |
| `SWAGGER_ENABLED`                                   | `true` (default) / `false`: Swagger UI and `/v3/api-docs`. Use `false` on a server if you do not want them public | `true`                                          |
| `PORT` *(optional)*                                 | HTTP port; hosting platforms set it themselves, default `8080`                                                    | `8080`                                          |

The complete template with comments is [`.env.example`](.env.example). **Never commit `.env` or `JWT.env`**: both are in
`.gitignore` and in `.dockerignore`.

## Google Sign-In Setup

1. In [Google Cloud Console](https://console.cloud.google.com/apis/credentials) create an **OAuth client ID** of type
   **Web application**.
2. Add this **Authorized redirect URI** (Spring Security's default callback of this backend):

   ```
   http://localhost:8080/login/oauth2/code/google
   ```

   On a server add `https://<your-service>.onrender.com/login/oauth2/code/google` as well.
3. Copy the client id and secret into `GOOGLE_CLIENT_ID` and `GOOGLE_CLIENT_SECRET` in `.env`.
4. Start the sign-in from a browser at `http://localhost:8080/oauth2/authorization/google`. After a successful sign-in
   you
   are redirected to `FRONTEND_URL/oauth-callback#token=<JWT>`.

The token travels in the URL fragment (`#…`), which browsers never send to a server. The frontend has to read it, store
it
and send it as a Bearer header. Behind a proxy (Render ends HTTPS there) the application trusts `X-Forwarded-*`
(`server.forward-headers-strategy=framework`), so the redirect address is built as `https://`, not `http://`.

## Mail Setup

The recovery email is sent in the background (`@Async`), so a slow or unreachable mail server never holds a request or a
database connection. `MAIL_PROVIDER` chooses the delivery:

- **`smtp`** (default): `SmtpPasswordResetMailer` sends an HTML email styled like the portal (template
  `src/main/resources/mail/password-reset.html`) with a plain-text copy. Connect and read timeouts are 10 seconds.
- **`emailjs`**: `EmailJsPasswordResetMailer` calls the EmailJS REST API over HTTPS (port 443). Use it where SMTP ports
  are
  blocked, for example on Render free. In EmailJS take the Service ID, Template ID, Public Key and Private Key (
  Account →
  General) and allow API calls from non-browser applications in Account → Security.
- **Gmail.** Turn on 2-Step Verification in your Google account, create an App Password at
  [myaccount.google.com/apppasswords](https://myaccount.google.com/apppasswords) and paste it (without spaces) into
  `MAIL_PASSWORD`. The regular account password will not work.
- **Local testing without real emails.** Run [Mailpit](https://mailpit.axllent.org)
  (`docker run -p 1025:1025 -p 8025:8025 axllent/mailpit`), set `MAIL_ENABLED=true`, `MAIL_HOST=localhost`,
  `MAIL_PORT=1025`, `MAIL_SMTP_AUTH=false`, `MAIL_STARTTLS=false` and
  open [http://localhost:8025](http://localhost:8025).
- **No mail at all.** `MAIL_ENABLED=false`: the code is written to the application console (development only).
  `MAIL_EXPOSE_DEV_CODE=true` additionally returns it in the response, so the frontend can show it.

Sending errors go to the log while the `forgot-password` response is always `200`, so look for them in the console.

## Pictures and Cloudinary Setup

Uploaded pictures (news and profile photos) can live in two places, chosen by `IMAGE_STORAGE`:

| `IMAGE_STORAGE=`     | Where the bytes are                                          | Good for                                                                   |
|----------------------|--------------------------------------------------------------|----------------------------------------------------------------------------|
| `database` (default) | In the `images` table; this backend serves them              | Local development, nothing to set up                                       |
| `cloudinary`         | In a Cloudinary account; the browser loads them from its CDN | A server: pictures survive redeploys and do not fill a small free database |

**Setup (Cloudinary free plan, no card):**

1. Sign up at [cloudinary.com](https://cloudinary.com).
2. *Settings* (the gear) → *API Keys* → copy the **API environment variable**:
   `cloudinary://<api key>:<api secret>@<cloud name>`. It contains the secret: keep it only in `.env` and in the
   server's
   environment.
3. In `.env` (locally) and in the server's environment:

   ```
   IMAGE_STORAGE=cloudinary
   CLOUDINARY_URL=cloudinary://<api key>:<api secret>@<cloud name>
   CLOUDINARY_FOLDER=bugle-planet-dev
   ```

   Use a different `CLOUDINARY_FOLDER` for development and for the server (`bugle-planet` is the default): a picture is
   stored as `<folder>/<image id>`, so two databases that share one folder overwrite each other's pictures.

**How it works.** An upload saves the `images` row first (its id is the name of the object), then sends the picture to
Cloudinary with a **signed** request (SHA-1 of the sorted parameters and the API secret; the secret never leaves the
server); if Cloudinary refuses, the whole upload is rolled back, so there is never a row that points at a missing
picture. The address of a picture is known from its id alone
(`https://res.cloudinary.com/<cloud>/image/upload/<folder>/<id>`). Deleting a picture removes the row and, once the
transaction has committed, the Cloudinary object (and its CDN copies).

**Switching an existing installation from `database` to `cloudinary` loses nothing:** on the next start the pictures
that
are still in the database are uploaded to Cloudinary and their bytes are removed from the database; a failure only
postpones it to the next start. **Do not switch back** to `database`: the pictures uploaded to Cloudinary stay there.

## Testing

```bash
./mvnw test
```

Docker must be running: the tests use a real PostgreSQL 18 through Testcontainers, and never touch the database named in
`.env`. Most integration tests run inside a transaction that is rolled back, so the database stays clean. The suite has
about 250 test methods in 38 classes; Maven reports **258 test runs** (parameterized tests run several times). The tests
that need no Docker are the pure ones (`JwtServiceTest`, the mailers, `DatabaseChoiceTest`, the Cloudinary classes, …).

| Area                        | Tests | What is checked                                                                                                                                   |
|-----------------------------|:-----:|---------------------------------------------------------------------------------------------------------------------------------------------------|
| Authentication and access   |  63   | Registration, sign-in, sign-in protection, roles and denials (`401`/`403`), JWT, the Google OAuth flow, linking by email, the first administrator |
| Password recovery and email |  21   | The full flow, single use, lock after 5 attempts, expiry, the cooldown, the HTML and text email (SMTP), the EmailJS request                       |
| Profile                     |  21   | Nickname, full name, password creation and change, profile photo rules                                                                            |
| News (public)               |  32   | The list and one item, the two languages and the fallback, views (author and admin are not counted), the 16 demo items, repository queries        |
| Saved news                  |  10   | Saving, idempotency, order, isolation between users, unknown items                                                                                |
| Journalist's news           |  17   | Publishing, editing, deleting, limits, somebody else's item answers `404`, picture rules and cleanup                                              |
| Administration              |  15   | Users and search, role and blocking, own account and last administrator, moderation, statistics                                                   |
| Pictures                    |  23   | Upload rules and types, size limit, public access, object-storage and database modes, redirect, cleanup after commit, migration to storage        |
| Cloudinary                  |  11   | The signature, signed upload and delete against a fake HTTP server, folder and URL handling, errors                                               |
| Configuration and docs      |  15   | The database choice (local / neon), the CORS default, forwarded headers, the OpenAPI document                                                     |
| Errors and repositories     |  17   | `ErrorCode` and the problem-details handler; the queries and the row lock of the user repository                                                  |
| Health and context          |   3   | `/api/health` and the application context starting                                                                                                |

## API Documentation

The interactive documentation is Swagger UI at `/swagger-ui.html`; the OpenAPI 3 spec is at `/v3/api-docs`. Everything
is
generated from the code: tags and summaries on the controllers, the Bearer scheme, a `Problem` schema and a default
error
response on every operation are configured in one class, `OpenApiConfig`. The lock is only on protected operations, so
Swagger UI does not send a token to the public ones. The token is kept in the browser between page reloads
(`persist-authorization`); when it expires press Authorize → Logout and paste a new one. On a server set
`SWAGGER_ENABLED=false` to hide both.

## Deployment

The repository contains a `Dockerfile`, a `render.yaml` (a [Render](https://render.com/) Blueprint) and
[DEPLOY.md](DEPLOY.md) with the step-by-step instructions. The target is a free stack: **Render** runs the API,
**Neon** keeps the PostgreSQL database, **Cloudinary** keeps the pictures; the frontend stays on GitHub Pages.

**Docker image.** Two stages: the first builds the jar with JDK 25 (dependencies are cached in their own layer, tests
are
skipped because they need Docker), the second runs it on a JRE as a non-root user. The image sets `DATABASE=neon` (a
container has no `compose.yaml`), `SPRING_DOCKER_COMPOSE_ENABLED=false` and JVM options that fit a 512 MB instance
(`JAVA_OPTS`, tunable without rebuilding).

```bash
docker build -t bugle-planet-api .
docker run --rm -p 8080:8080 --env-file .env bugle-planet-api
```

Put `DATABASE=neon` and the three `DB_*` values into `.env` first.

**Render + Neon + Cloudinary, in short** (the full text is in [DEPLOY.md](DEPLOY.md)):

1. In Neon create a project in the same region as Render (Frankfurt) and take the **direct** connection (no `-pooler`).
2. In Cloudinary copy the **API environment variable** (`CLOUDINARY_URL`).
3. In Render choose **New + → Blueprint** and pick this repository. The variables marked `sync: false` in `render.yaml`
   are
   asked in the dashboard: `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `BOOTSTRAP_ADMIN_EMAIL`, `BOOTSTRAP_ADMIN_PASSWORD`,
   `CORS_ALLOWED_ORIGINS`, `FRONTEND_URL`, `PUBLIC_BASE_URL`, `CLOUDINARY_URL`, `GOOGLE_CLIENT_ID`,
   `GOOGLE_CLIENT_SECRET` and the `EMAILJS_*` keys. `JWT_SECRET` is generated by Render. Preset in `render.yaml`:
   `DATABASE=neon`, `DB_POOL_SIZE=5`, `IMAGE_STORAGE=cloudinary`, `MAIL_PROVIDER=emailjs`, the health check
   `/api/health`.
4. After the first deploy put the service's own address into `PUBLIC_BASE_URL`, add
   `https://<service>.onrender.com/login/oauth2/code/google` to the Google OAuth client and redeploy.
5. Check `https://<service>.onrender.com/api/health` and `/swagger-ui.html`; build the frontend with
   `VITE_USE_MOCK=false` and `VITE_API_URL=https://<service>.onrender.com/api`.

The free plan puts the service to sleep after 15 minutes without requests; the first request after that takes about a
minute. Neon also suspends an idle database and wakes it on the next connection. Pictures do not wake anything: the
browser
loads them from Cloudinary.

## Releases and Docker Image

`pack-release.sh` builds everything to attach to a GitHub Release and, optionally, publishes it:

1. the git tag `v<version>` (created on the current commit, optionally pushed);
2. the source archive (tracked files only: no `.env`, no build output), taken from that tag;
3. the Docker image as a `.tar.gz` (loadable with `docker load`), after a check that no `.env` is inside the image;
4. `SHA256SUMS.txt` for both.

```bash
chmod +x pack-release.sh
./pack-release.sh <version>                           # tag locally and build the files in release-assets/
PUSH_TAG=1 ./pack-release.sh <version>                # + push the tag
PUSH_TAG=1 GH_RELEASE=1 ./pack-release.sh <version>   # + publish the release (needs the GitHub CLI: gh auth login)
```

Publishing a release starts the **Publish Docker image** workflow (`.github/workflows/publish-image.yml`), which pushes
the
image to GitHub Container Registry as `ghcr.io/<owner>/<repo>:<version>` and `:latest`. Make the package public once
(GitHub → Packages → the package → Package settings → Change visibility). `PLATFORM=linux/amd64` builds for a regular
Linux
server on an Apple Silicon Mac.

```bash
# verify and load a downloaded release
cd release-assets && sha256sum -c SHA256SUMS.txt
docker load -i bugle-planet-backend-<version>-docker-image.tar.gz
docker run --rm -p 8080:8080 --env-file .env bugle-planet-api:<version>
```

## Project Structure

The complete file tree without `target/`, `.idea/`, `release-assets/`, `HELP.md`, `.env` and `JWT.env`, which are either
build output or exist only locally and never reach the repository (see `.gitignore`).

```
Bugle-Planet_backend/
├── .github/
│   └── workflows/
│       └── publish-image.yml                         # Pushes the Docker image to ghcr.io when a release is published
├── .mvn/
│   └── wrapper/
│       └── maven-wrapper.properties
├── src/
│   ├── main/
│   │   ├── java/net/bugleplanet/backend/
│   │   │   ├── config/
│   │   │   │   ├── AdminBootstrap.java               # Creates the first administrator from .env
│   │   │   │   ├── AsyncConfig.java                  # Enables @Async (recovery emails)
│   │   │   │   ├── EnvFileLoader.java                # Reads JWT.env and .env into system properties
│   │   │   │   ├── JwtConfig.java                    # JWT encoder and decoder
│   │   │   │   ├── JwtProperties.java                # app.jwt.* (secret, lifetime, issuer)
│   │   │   │   ├── OpenApiConfig.java                # Swagger: Bearer scheme, Problem schema, error responses
│   │   │   │   ├── PasswordConfig.java               # BCrypt
│   │   │   │   └── SecurityConfig.java               # Two chains: Google OAuth2 and the JSON API; CORS
│   │   │   ├── dto/
│   │   │   │   ├── AdminArticleResponse.java
│   │   │   │   ├── AdminUserPatchRequest.java
│   │   │   │   ├── AdminUserResponse.java
│   │   │   │   ├── ArticleResponse.java              # A news card or one item (with the text)
│   │   │   │   ├── AuthResponse.java                 # token + user
│   │   │   │   ├── EditableArticleResponse.java      # A journalist's item as the editor loads it
│   │   │   │   ├── ForgotPasswordRequest.java
│   │   │   │   ├── ForgotPasswordResponse.java
│   │   │   │   ├── JournalistArticleRequest.java     # What the editor sends, with the limits
│   │   │   │   ├── JournalistStatResponse.java
│   │   │   │   ├── LoginRequest.java
│   │   │   │   ├── MyArticleResponse.java
│   │   │   │   ├── RegisterRequest.java
│   │   │   │   ├── ResetPasswordRequest.java
│   │   │   │   ├── UpdateProfileRequest.java
│   │   │   │   ├── UploadedImageResponse.java        # id + absolute address
│   │   │   │   └── UserResponse.java
│   │   │   ├── entity/
│   │   │   │   ├── Article.java
│   │   │   │   ├── ArticleTranslation.java           # One language of a news item
│   │   │   │   ├── ArticleTranslationId.java
│   │   │   │   ├── Category.java
│   │   │   │   ├── Image.java                        # kind article | avatar; bytes may be in Cloudinary
│   │   │   │   ├── LoginAttempt.java
│   │   │   │   ├── PasswordResetCode.java
│   │   │   │   ├── Role.java                         # USER / JOURNALIST / ADMIN
│   │   │   │   ├── SavedArticle.java
│   │   │   │   ├── SavedArticleId.java
│   │   │   │   └── User.java
│   │   │   ├── error/
│   │   │   │   ├── ApiException.java
│   │   │   │   ├── ErrorCode.java                    # Every error code with its HTTP status
│   │   │   │   └── GlobalExceptionHandler.java       # One place that maps errors to ProblemDetail
│   │   │   ├── repository/
│   │   │   │   ├── ArticleRepository.java
│   │   │   │   ├── CategoryRepository.java
│   │   │   │   ├── ImageRepository.java
│   │   │   │   ├── LoginAttemptRepository.java
│   │   │   │   ├── PasswordResetCodeRepository.java
│   │   │   │   ├── SavedArticleRepository.java
│   │   │   │   └── UserRepository.java               # Row lock, search, administrator queries
│   │   │   ├── security/
│   │   │   │   ├── ApiSecurityHandlers.java          # 401 and 403 as JSON
│   │   │   │   ├── GoogleLoginSuccessHandler.java    # Redirects to the frontend with a token
│   │   │   │   ├── JwtService.java                   # Issues tokens
│   │   │   │   ├── PasswordRules.java                # 8-72 characters, upper, lower, digit
│   │   │   │   ├── SecretGenerator.java              # Writes a random secret to JWT.env
│   │   │   │   ├── UserJwtAuthenticationConverter.java # Loads the user on every request
│   │   │   │   ├── ValidPassword.java
│   │   │   │   └── ValidPasswordValidator.java
│   │   │   ├── service/
│   │   │   │   ├── AdminService.java
│   │   │   │   ├── ArticleService.java               # Public news, language, view counter
│   │   │   │   ├── AuthService.java
│   │   │   │   ├── EmailJsPasswordResetMailer.java   # Recovery email over the EmailJS HTTPS API
│   │   │   │   ├── GoogleAccountService.java
│   │   │   │   ├── ImageMigration.java               # Moves old database pictures to Cloudinary on startup
│   │   │   │   ├── ImageService.java                 # Upload, type detection, delete after commit
│   │   │   │   ├── ImageUrls.java                    # The address of a picture
│   │   │   │   ├── JournalistArticleService.java
│   │   │   │   ├── LoggingPasswordResetMailer.java   # Development mode: the code goes to the log
│   │   │   │   ├── LoginThrottle.java                # 5 failures = 15 minutes
│   │   │   │   ├── PasswordRecoveryService.java
│   │   │   │   ├── PasswordResetMailer.java
│   │   │   │   ├── SavedArticleService.java
│   │   │   │   ├── SmtpPasswordResetMailer.java      # HTML email over SMTP (async)
│   │   │   │   └── UserService.java                  # Profile, password, avatar
│   │   │   ├── storage/
│   │   │   │   ├── CloudinaryClient.java             # Signed upload and destroy over HTTPS, JDK only
│   │   │   │   ├── CloudinaryImageStorage.java       # IMAGE_STORAGE=cloudinary
│   │   │   │   ├── CloudinarySigner.java             # SHA-1 signature of a request
│   │   │   │   ├── ImageStorage.java                 # put / delete / url
│   │   │   │   └── StorageException.java
│   │   │   ├── web/
│   │   │   │   ├── AdminController.java
│   │   │   │   ├── ArticleController.java
│   │   │   │   ├── AuthController.java
│   │   │   │   ├── HealthController.java
│   │   │   │   ├── ImageController.java
│   │   │   │   ├── JournalistArticleController.java
│   │   │   │   ├── PasswordRecoveryController.java
│   │   │   │   ├── SavedArticleController.java
│   │   │   │   └── UserController.java
│   │   │   └── BackendApplication.java               # Entry point
│   │   └── resources/
│   │       ├── db/
│   │       │   └── migration/
│   │       │       ├── V1__init.sql
│   │       │       ├── V2__create_users.sql
│   │       │       ├── V3__create_login_attempts.sql
│   │       │       ├── V4__create_password_reset_codes.sql
│   │       │       ├── V5__create_news.sql
│   │       │       ├── V6__seed_demo_articles.sql
│   │       │       ├── V7__create_saved_articles.sql
│   │       │       ├── V8__create_images.sql
│   │       │       └── V9__images_in_object_storage.sql
│   │       ├── mail/
│   │       │   └── password-reset.html               # HTML template of the recovery email
│   │       └── application.properties                # Every value comes from .env or the environment
│   └── test/
│       ├── java/net/bugleplanet/backend/
│       │   ├── config/
│       │   │   ├── AdminBootstrapTest.java
│       │   │   ├── DatabaseChoiceTest.java
│       │   │   ├── OpenApiDocsTest.java
│       │   │   └── SecurityDefaultsTest.java
│       │   ├── error/
│       │   │   ├── ErrorCodeTest.java
│       │   │   └── GlobalExceptionHandlerTest.java
│       │   ├── repository/
│       │   │   ├── ArticleRepositoryTest.java
│       │   │   └── UserRepositoryTest.java
│       │   ├── security/
│       │   │   ├── ForwardedHeadersTest.java
│       │   │   ├── GoogleLoginSuccessHandlerTest.java
│       │   │   ├── GoogleOAuthFlowTest.java
│       │   │   ├── JwtServiceTest.java
│       │   │   ├── PasswordRulesTest.java
│       │   │   └── UserJwtAuthenticationConverterTest.java
│       │   ├── service/
│       │   │   ├── EmailJsPasswordResetMailerTest.java
│       │   │   ├── GoogleAccountServiceTest.java
│       │   │   ├── ImageUrlsTest.java
│       │   │   └── SmtpPasswordResetMailerTest.java
│       │   ├── storage/
│       │   │   ├── CloudinaryClientTest.java
│       │   │   ├── CloudinaryImageStorageTest.java
│       │   │   └── CloudinarySignerTest.java
│       │   ├── web/
│       │   │   ├── AdminControllerTest.java
│       │   │   ├── ArticleControllerTest.java
│       │   │   ├── AuthFlowTest.java
│       │   │   ├── HealthControllerTest.java
│       │   │   ├── ImageControllerTest.java
│       │   │   ├── ImageDatabaseStorageTest.java
│       │   │   ├── ImageObjectStorageTest.java
│       │   │   ├── JournalistArticleControllerTest.java
│       │   │   ├── LoginProtectionTest.java
│       │   │   ├── PasswordRecoveryDevCodeTest.java
│       │   │   ├── PasswordRecoveryTest.java
│       │   │   ├── ProfileAvatarTest.java
│       │   │   ├── ProfileUpdateTest.java
│       │   │   ├── RoleAccessTest.java
│       │   │   ├── SavedArticleControllerTest.java
│       │   │   └── SeedArticlesTest.java
│       │   ├── BackendApplicationTests.java
│       │   ├── TestBackendApplication.java           # Runs the app on a Testcontainers database (dev helper)
│       │   └── TestcontainersConfiguration.java      # The throwaway PostgreSQL 18 container
│       └── resources/
│           └── config/
│               └── application.properties            # Test configuration (always the local database)
├── .dockerignore
├── .env.example                                      # Template of .env
├── .gitattributes
├── .gitignore
├── compose.yaml                                      # PostgreSQL 18 for development (port 5434)
├── DEPLOY.md                                         # Render + Neon + Cloudinary, step by step
├── Dockerfile                                        # Two-stage image: build with JDK 25, run on a JRE as a non-root user
├── LICENSE
├── mvnw
├── mvnw.cmd
├── pack-release.sh                                   # Packs the source and the Docker image for a GitHub Release
├── pom.xml
├── README.md
└── render.yaml                                       # Render Blueprint: web service, health check, environment variables
```

## Security

- **Passwords:** BCrypt, never returned in responses; accounts created through Google have no password until the owner
  sets one. A password that was registered for an email later claimed through Google is dropped (only Google proved the
  mailbox).
- **Session:** stateless, Bearer JWT (HS256) only; CSRF is disabled on purpose because there are no cookie sessions.
  Everything is denied by default; only the news, pictures, sign-in, registration, password recovery, `health` and the
  documentation are open. `/api/admin/**` needs the administrator role and `/api/journalist/**` the journalist role.
- **Every request loads the user**, so blocking, demoting or deleting an account works at once, and a token cannot
  outlive
  its owner's rights.
- **Permissions in the service layer:** the user id comes from the token, never from the request; somebody else's
  journalist news, avatar or picture answers like a missing one.
- **Sign-in protection:** five wrong passwords block an email for 15 minutes; unknown emails are counted and the hash
  comparison always runs, so the answer and the time do not reveal which accounts exist.
- **Password recovery:** the code is stored as a hash, lives 15 minutes, is single-use and locked after 5 attempts; the
  response is identical for existing, unknown and blocked addresses.
- **Pictures:** the type comes from the first bytes of the file, never from the name or the `Content-Type` the client
  sends;
  SVG and GIF are refused; the size is limited to 8 MB; Cloudinary requests are signed on the server and the secret is
  never
  logged or repeated in an error message.
- **Input:** Bean Validation on every request body; nickname and full name may not contain `<` or `>`; a news source URL
  must
  start with `http(s)://` (a database constraint, because it becomes an `href`).
- **Errors:** one `ProblemDetail` format, no stack traces or internals in responses.
- **Secrets** (`JWT_SECRET`, `DB_PASSWORD`, `CLOUDINARY_URL`, Google, EmailJS and SMTP keys) live only in `.env` /
  `JWT.env`
  or the server environment; the local files are in `.gitignore` and `.dockerignore`, and `pack-release.sh` refuses to
  pack
  an image that contains one.
- **Docker image:** runs as a non-root user.

## Known Limitations

- **Tokens cannot be revoked and there is no refresh token.** A token lives one hour; a stolen token works until it
  expires
  (a blocked, demoted or deleted user is cut off at once, because the user is loaded on every request). After a password
  reset an old token stays valid until it expires. The frontend keeps the token in `localStorage`.
- **The view counter can be inflated.** A view is counted when the frontend calls `POST /api/articles/{id}/view`; the
  author's
  and administrators' openings are not counted, but a script that calls the endpoint directly can raise the number.
- **No pagination or search on the server.** The news list, the saved list, the journalist's list and the administrator'
  s
  lists return everything; searching and filtering happen in the frontend. Fine for a local news portal, not for
  hundreds of
  thousands of items.
- **Journalist statistics** load all the news of every journalist to count them.
- **Rich text is not sanitised on the server.** The editor stores the text as sent (the server limits the length, not
  the
  markup); safe rendering is the frontend's job.
- **Pictures in the database are limited.** The cap is 8 MB per picture and a free hosted database is small (Neon free:
  0.5 GB), so use Cloudinary on a server. Do not switch from Cloudinary back to `database`. The Cloudinary free plan is
  25 credits a month; a deleted news item's picture is removed from Cloudinary only if the request reaches it (a failure
  is
  logged and the object is only wasted space).
- **Shared Cloudinary account.** A picture is stored as `<folder>/<image id>`; two databases that share one account and
  one
  folder overwrite each other's pictures. Use a different `CLOUDINARY_FOLDER` for development.
- **`PUBLIC_BASE_URL` must be set on a server**, or pictures served by the backend get `http://localhost:8080` addresses
  (not needed with Cloudinary, whose addresses are absolute).
- **The recovery email has no queue or retries.** It is sent in a background task; if the mail provider is down, the
  code is
  lost and the user requests a new one (after the 60-second cooldown). Render free blocks SMTP ports: use EmailJS there.
- **Administrators.** An administrator cannot change their own account in the admin area; a second administrator is the
  way to change the first. The password of `BOOTSTRAP_ADMIN_*` is not applied to an account that already exists.
- **Two languages only** (Ukrainian and English), and the text of a news item is saved in the language of the site at
  the
  moment of publishing; readers of the other language see it too.
- **Flyway migrations are immutable.** Editing an applied migration (even a comment) breaks its checksum; add a new
  migration instead.

## Author

VSCRM ([@VSCRM](https://github.com/VSCRM)): [https://github.com/VSCRM](https://github.com/VSCRM)

## License

[MIT](./LICENSE) — do whatever you want with the code, attribution is appreciated, no warranty.
