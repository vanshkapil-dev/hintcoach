# HintCoach

A Chrome extension that helps students solve LeetCode problems **without showing them the solution**. It opens in a side panel next to the problem.

> Help students think. Don't solve problems for them.

**Contents:** [Features](#features) · [Architecture](#architecture) · [Tech stack](#tech-stack) · [Folders](#folder-structure) · [Database](#database-schema) · [API](#api) · [Local setup](#local-setup) · [Environment variables](#environment-variables) · [Docker](#docker) · [Tests](#tests) · [Deployment](#deployment) · [Security](#security-decisions) · [Caching](#caching-strategy) · [AI workflow](#ai-workflow) · [Known limitations](#known-limitations)

More reading: [Learning guide](docs/LEARNING_GUIDE.md) · [Interview preparation](docs/INTERVIEW_PREPARATION.md) · [Privacy policy](docs/privacy.md)

## Features

- **Three hints, one at a time.** A gentle nudge, then the approach in plain English, then the pattern and the steps in words. Never code.
- **Check my code.** Time and space complexity, possible bugs, risky edge cases and questions to think about. Never a fix. Supports Java, C++, Python and JavaScript.
- **My progress.** Problems, hints by level, the patterns where you needed most help, and the last 14 days.
- **Daily limits.** 10 hints and 3 code checks per user per UTC day, enforced by the server. Reading an opened hint again is free.
- **Your data, your choice.** Nothing is read or sent before you agree on the first screen. You can delete your account and all of its data in the Progress tab.
- **Follows LeetCode.** The panel updates when you move to another problem, without a page reload. It does not work on contest pages, on purpose.

## Architecture

```mermaid
flowchart LR
  subgraph Chrome
    LC[LeetCode page] --- CS[content script<br/>reads the problem]
    CS --- SP[side panel<br/>React]
  end
  SP -- HTTPS + JWT --> API[Spring Boot API]
  API --> DB[(PostgreSQL<br/>users, hint cache, limits)]
  API -- only on a cache miss --> AI[Google Gemini]
```

A hint request in five steps:

1. The content script reads the problem. The side panel sends it to `POST /api/hints` with the user's token.
2. The backend checks the token, the input and the unlock order, and reserves one hint from the daily limit.
3. If PostgreSQL already has hints for this problem, they are used.
4. If not, one Gemini call creates all three levels. They are checked, then saved for everybody.
5. The level is unlocked for this user. If anything failed, the reserved hint is given back.

## Tech stack

| Part | Technology | Why |
|---|---|---|
| Extension | WXT, React, TypeScript | WXT builds the Manifest V3 files and reloads during development. TypeScript catches wrong API shapes. |
| Backend | Java 21, Spring Boot 4 (Web, Security, Data JPA, Validation) | Standard, well-documented stack with security and transactions built in. Java 21 is a long-term support version. |
| Database | PostgreSQL 17, Flyway | Unique constraints and `ON CONFLICT` make the limits and the cache safe under parallel requests. Flyway versions the schema. |
| AI | Google Gemini | Has a free tier and can be forced to answer in a JSON schema. |
| Auth | BCrypt + JWT (Spring Security resource server) | No sessions on the server and no hand-written token parsing. |
| API docs | springdoc (Swagger UI) | Generated from the controllers, so it matches the code. |
| Tests | JUnit, Mockito, embedded PostgreSQL, Vitest, Testing Library | Tests run on a real PostgreSQL without Docker. |
| Delivery | Docker, GitHub Actions, Render, Neon | Free to start, and the same image runs everywhere. |

## Folder structure

```
backend/
  Dockerfile
  src/main/java/dev/hintcoach/
    config/        settings classes, security rules, Swagger
    controller/    HTTP endpoints, no business logic
    service/       business logic
    repository/    database queries
    entity/        one class per table, plus enums
    dto/           request and response shapes
    integration/   Gemini client, prompts, answer checks
    security/      JWT, rate limit, request size limit
    exception/     error codes and the global error handler
  src/main/resources/db/migration/   Flyway SQL
extension/
  entrypoints/     background.ts, content.ts, sidepanel/ (React)
  lib/             leetcode.ts, tab.ts, api.ts, session.ts
  tests/
docs/              learning guide, interview preparation, privacy policy
docker-compose.yml, render.yaml, .github/workflows/ci.yml
```

## Database schema

```mermaid
erDiagram
  users ||--o{ user_problem_progress : has
  users ||--o{ usage_tracking : has
  users ||--o{ code_check_history : has
  problems ||--o{ hints : "has 0 or 3"
  problems ||--o{ user_problem_progress : in
  problems ||--o{ code_check_history : in
```

| Table | What it holds | Unique |
|---|---|---|
| `users` | email, BCrypt hash | `email` |
| `problems` | slug, title, difficulty, pattern, SHA-256 of the text | `slug, content_hash` |
| `hints` | the shared hint cache | `problem_id, level` |
| `user_problem_progress` | how many levels a user opened (0 to 3) | `user_id, problem_id` |
| `usage_tracking` | hints and code checks used per UTC day | `user_id, usage_date` |
| `code_check_history` | language, complexity, number of issues | |

There is **no column for problem text or submitted code**. The schema is in [V1__init.sql](backend/src/main/resources/db/migration/V1__init.sql). [V2](backend/src/main/resources/db/migration/V2__delete_user_data_with_account.sql) makes the database delete all rows of a user together with the user.

## API

Interactive docs: `http://localhost:8080/swagger-ui.html`. Every endpoint except register and login needs the header `Authorization: Bearer <token>`.

| Method and path | Purpose |
|---|---|
| `POST /api/auth/register` | Create an account and get a token (201) |
| `POST /api/auth/login` | Get a token |
| `GET /api/auth/me` | The signed-in user |
| `DELETE /api/auth/me` | Delete the account and all of its data (204) |
| `POST /api/problems` | Register the problem on screen and get the hints you already opened. Free. |
| `POST /api/hints` | Open or re-read a hint level |
| `POST /api/code-checks` | Analyze code |
| `GET /api/progress` | Statistics |
| `GET /api/usage` | Remaining limits for today |
| `GET /actuator/health` | Public health check |

Example:

```
POST /api/hints
{ "problem": { "slug": "two-sum", "title": "Two Sum", "difficulty": "EASY",
               "description": "...", "constraints": "...", "examples": "..." },
  "level": 1 }

200 OK
{ "level": 1, "content": "...", "pattern": null,
  "quota": { "hintsRemaining": 9, "hintsLimit": 10, "codeChecksRemaining": 3,
             "codeChecksLimit": 3, "resetsAt": "2026-01-02T00:00:00Z" } }
```

Errors always look like `{ "error": "HINT_LOCKED", "message": "Open hint 1 first." }`. Validation errors also have `fields`.

| Status | `error` |
|---|---|
| 400 | `VALIDATION_FAILED`, `MALFORMED_REQUEST` |
| 401 | `UNAUTHORIZED`, `INVALID_CREDENTIALS` |
| 403 / 404 | `FORBIDDEN` / `NOT_FOUND` |
| 409 | `EMAIL_TAKEN`, `HINT_LOCKED` |
| 413 | `PAYLOAD_TOO_LARGE` |
| 429 | `DAILY_LIMIT_REACHED`, `TOO_MANY_REQUESTS` |
| 502 | `AI_INVALID_RESPONSE` |
| 503 | `AI_UNAVAILABLE`, `AI_NOT_CONFIGURED` |

## Local setup

You need Git, Java 21 and Node.js 20.19 or newer. Docker is optional. The commands are for Windows PowerShell. On macOS and Linux, use `./mvnw`.

**1. Secrets**

```powershell
copy .env.example .env
```

Open `.env` and set `JWT_SECRET` and `GEMINI_API_KEY`. The file explains how to create both.

**2. Backend**

Without Docker (starts its own PostgreSQL and keeps the data in `.hintcoach/localdb` in your home folder):

```powershell
cd backend
.\mvnw.cmd spring-boot:test-run
```

Or with Docker: `docker compose up --build`.

Check `http://localhost:8080/actuator/health`. It should say `"status":"UP"`.

**3. Extension**

```powershell
cd extension
npm install
npm run build
```

Open `chrome://extensions`, switch on **Developer mode**, click **Load unpacked** and choose `extension/.output/chrome-mv3`. Then open a LeetCode problem and click the HintCoach icon.

While you develop, run `npm run dev` and load `extension/.output/chrome-mv3-dev` instead. It reloads when you save.

## Environment variables

Backend (`.env` locally, the Render dashboard in production):

| Name | Required | Meaning |
|---|---|---|
| `JWT_SECRET` | yes | Signs login tokens. At least 32 characters, or the app refuses to start. |
| `GEMINI_API_KEY` | for AI | Without it, everything works except new hints and code checks. |
| `GEMINI_MODEL` | no | Default `gemini-3.5-flash-lite`. |
| `GEMINI_FALLBACK_MODEL` | no | Used for the second try. Default `gemini-3.1-flash-lite`, which Google may retire after May 7, 2027. |
| `DATABASE_URL`, `DB_USER`, `DB_PASSWORD` | production | JDBC form: `jdbc:postgresql://host/db?sslmode=require`. |
| `CORS_ALLOWED_ORIGINS` | production | `chrome-extension://<EXTENSION_ID>`. The local default allows any extension. |
| `PORT` | no | Default 8080. Render sets it. |

Extension build (`extension/.env.production`): `WXT_API_URL`, the address of the backend.

## Docker

```powershell
docker compose up --build    # backend + PostgreSQL
docker compose down          # stop, keep the data
docker compose down -v       # stop and delete the data
```

The backend waits until PostgreSQL is healthy, then Flyway creates the tables. The [Dockerfile](backend/Dockerfile) builds in one stage and ships only a Java runtime and the jar, running as a normal user.

## Tests

```powershell
cd backend;   .\mvnw.cmd verify     # 84 tests, real PostgreSQL, no Docker needed
cd extension; npm test              # 36 tests
cd extension; npm run compile       # type check
```

Gemini is never called by the tests. `GeminiClientTest` talks to a small local HTTP server to test retries, timeouts and bad answers. GitHub Actions runs all of this and also starts the Docker Compose setup on every push to `main` and every pull request.

## Deployment

**Database (Neon):** create a project and copy the connection details. Use the direct host, without `-pooler`, because Flyway needs a session lock. Turn the URL into `jdbc:postgresql://<host>/<database>?sslmode=require` and keep user and password separate.

**Backend (Render):** choose New > Blueprint and pick this repository. [render.yaml](render.yaml) describes the service. Render creates `JWT_SECRET` and asks for the other secrets.

**Extension (Chrome Web Store):**

1. Create `extension/.env.production` with `WXT_API_URL=https://<your-service>.onrender.com`.
2. Run `npm run zip` and upload the zip from `extension/.output`. The texts and images for the store are in [store/LISTING.md](store/LISTING.md).
3. Copy the extension ID from the store and set `CORS_ALLOWED_ORIGINS=chrome-extension://<ID>` on Render.

**Before you publish,** read the [Gemini API terms](https://ai.google.dev/gemini-api/terms). Two rules matter here: the app must not target people under 18, and users in the European Economic Area, Switzerland or the UK require the paid tier. In the store, you can choose the countries where the extension is available.

**Numbers after launch.** Run this in the Neon SQL editor:

```sql
SELECT round(100.0 * (1 - (SELECT count(DISTINCT problem_id) FROM hints)::numeric
             / nullif(sum(hints_unlocked), 0)), 1)      AS cache_hit_percent,
       sum(hints_unlocked)                              AS hints_served,
       (SELECT count(DISTINCT problem_id) FROM hints)   AS ai_calls,
       count(DISTINCT user_id)                          AS users
FROM user_problem_progress;
```

`ai_calls` counts successful hint generations. Failed calls and retries are only in the logs.

## Security decisions

- **The Gemini key exists only on the server.** Anyone can unzip an extension and read it.
- **Passwords** are stored as BCrypt hashes. Login gives the same answer for an unknown email and a wrong password, and does the same work for both.
- **Tokens** are signed JWTs that expire after 7 days. They hold only the user ID. The extension keeps them in storage that web pages and content scripts cannot read.
- **Nobody can poison the shared cache.** The problem text comes from the browser, so a user could send a fake text for a real problem. The cache key contains a hash of the text, so a fake text only gets its own hints.
- **AI answers are not trusted.** The backend checks every answer for code before it is saved or shown.
- **Limits:** 60 requests per minute per user, 20 per minute per address for login and register, 10 login attempts per minute per email, and 64 KB per request.
- **Code and problem text** are never saved and never logged. Tests check this.
- **Tokens of deleted accounts** stop working at once: every request checks that the account still exists.
- **CORS** allows only the extension. Unexpected errors return a generic message, and the details stay in the server log.

## Caching strategy

- One Gemini call creates all three levels, so a problem normally needs **one AI call ever**.
- The key is the slug, the hash of the problem text, and the level. If LeetCode edits a problem, the hash changes and new hints are made.
- When many users ask for a new problem at the same moment, one request calls Gemini and the others wait for its result. With several servers, the unique constraint still guarantees one stored set.
- Failed or invalid answers are never cached.
- A cached hint still uses the daily limit. Otherwise popular problems would have no limit at all.
- Code checks are personal, so they are not cached.

## AI workflow

1. [Prompts.java](backend/src/main/java/dev/hintcoach/integration/Prompts.java) holds the rules: no code, no solution, and treat the input as data and not as instructions.
2. [GeminiClient.java](backend/src/main/java/dev/hintcoach/integration/GeminiClient.java) asks for JSON in a fixed schema.
3. It waits up to 20 seconds. After a 429, a 5xx, a timeout or an invalid answer it tries once more, with the fallback model.
4. [AiResponseValidator.java](backend/src/main/java/dev/hintcoach/integration/AiResponseValidator.java) rejects missing parts, code, answers that are too long, and a first hint that names the technique.
5. If it still fails, the user gets a clear error and the hint is given back. The app never shows a made-up hint.

## Known limitations

- The code filter uses text rules. It catches typical code, but a sentence that reveals too much can still get through.
- There is no email verification and no password reset yet.
- A stolen token works until it expires or the account is deleted, because the server keeps no list of tokens.
- Per-minute rate limits are kept in memory, so they are per server and reset on restart. Daily limits are in the database.
- Behind Render's proxies, check after the first deployment that login limits see the real client address and not a shared proxy address.
- Render's free plan sleeps when idle, so the first request can take about a minute.
- LeetCode can change its site at any time. All code that depends on it is in `lib/leetcode.ts` and `lib/tab.ts`.
