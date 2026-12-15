# API Sentinel

API Sentinel is a full-stack API availability and performance monitoring platform. Users create monitors for public HTTP endpoints; the backend checks them on a schedule, records response status and latency, and opens or resolves incidents when a check changes state.

## Why it is useful

An API can fail or slow down without a user noticing until a dependent application breaks. API Sentinel periodically checks configured endpoints and gives the owner a dashboard, history, and incident timeline to help spot outages and recovery.

## Features

- Registration, login, BCrypt password hashing, and JWT protected APIs.
- User-owned monitor creation, editing, enabling/disabling, and deletion.
- Scheduled GET checks, response time and expected status evaluation, and stored history.
- Automatic incident opening and recovery with failure reason and duration.
- Dashboard counts, paginated monitor history and incidents, and response-time charts.
- PostgreSQL persistence managed by Flyway.
- Outbound URL protections: reject local/reserved addresses, pin checked DNS answers, do not follow redirects, and cap response reads.

## Technology and architecture

- Frontend: React, TypeScript, Vite, Axios, Recharts.
- Backend: Java 17, Spring Boot, Spring Web, Spring Security, Spring Data JPA, Bean Validation, Flyway, Maven.
- Database: PostgreSQL 16+.
- Tests: JUnit 5, Spring Boot Test, Mockito, MockMvc, Vitest, Testing Library.
- Containers: Docker Compose, Nginx.

```text
Browser -> Nginx/React -> Spring Boot REST API -> PostgreSQL
                                |                    Flyway migrations
                                +-> Scheduled HTTP checks -> public target APIs
```

The application has controller, service, repository, entity, DTO, security, and configuration layers. The scheduler and HTTP client use bounded worker pools. The current scheduler is process-local, so a multi-replica backend needs distributed coordination before scaling horizontally.

## Application workflow

1. A user registers or signs in and receives a JWT.
2. The frontend sends the JWT on protected requests.
3. The user creates a monitor with an HTTP URL, interval, timeout, expected status codes, and response-time threshold.
4. The scheduler records each check. DOWN checks open an incident; a later UP check resolves it.
5. The dashboard, monitor detail page, history chart, and incident views display saved backend data.

## Screenshots

Screenshots can be added here before publishing. No image files are currently included in the repository.

<!-- Example after adding images: ![Dashboard](docs/screenshots/dashboard.png) -->

## Run locally with Docker Compose

The root `docker-compose.yml` is the primary full-application Compose setup. Requirements: Docker Desktop with Docker Compose v2.

1. From the repository root, create a private `.env` file:

   ```powershell
   Copy-Item .env.example .env
   ```

2. Edit `.env` and set `DB_PASSWORD` and `JWT_SECRET` to private values. `JWT_SECRET` must contain at least 32 characters. Generate one in PowerShell 5.1 with:

   ```powershell
   $bytes = New-Object byte[] 48
   $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
   $rng.GetBytes($bytes)
   $env:JWT_SECRET = [Convert]::ToBase64String($bytes)
   $rng.Dispose()
   ```

   Set `DB_PASSWORD` to a strong local password in `.env` as well. Do not commit `.env`.

3. Build and start the app:

   ```powershell
   docker compose up --build
   ```

4. Open [http://localhost:5173](http://localhost:5173). The frontend proxies `/api` to the backend through Nginx. The database is only reachable on the internal Compose network and is not published to the host. PostgreSQL data persists in the `postgres_data` named volume. Flyway migrations run automatically when the backend starts after PostgreSQL becomes healthy.

The health endpoint is [http://localhost:5173/actuator/health](http://localhost:5173/actuator/health). API documentation is at [http://localhost:5173/swagger-ui.html](http://localhost:5173/swagger-ui.html), with the OpenAPI JSON at `/v3/api-docs`.

To stop the containers, use `docker compose down`. To also remove the persistent database, use `docker compose down -v` (this deletes local application data).

### PostgreSQL-only Compose helper

`backend/docker-compose.yml` is an optional database-only helper for running Spring Boot and the frontend directly on the host. It starts PostgreSQL by itself and publishes port 5432; it does not start the application. From `backend`, copy `.env.example` to `.env`, set a private `DB_PASSWORD`, then run `docker compose up -d postgres`. Use the root Compose setup above when you want the complete application in containers.

## Run without Docker

Requirements: Java 17+, Maven 3.9+, Node.js 20.19+ (or 22.12+), npm, and PostgreSQL 16+.

1. Create a PostgreSQL database and role, then set backend environment variables in PowerShell. Example (use your actual local role/password and an actual JWT secret):

   ```powershell
   $env:DB_URL = 'jdbc:postgresql://localhost:5432/api_sentinel'
   $env:DB_USERNAME = 'api_sentinel'
   $env:DB_PASSWORD = 'your-private-local-database-password'
   $env:JWT_SECRET = 'a-private-random-string-at-least-32-characters-long'
   Set-Location backend
   mvn spring-boot:run
   ```

   Flyway applies migrations at startup. Hibernate validates the migrated schema. `backend/start-local.ps1` is also provided for a Windows local PostgreSQL cluster. Set `POSTGRES_BIN` to the directory containing `pg_ctl.exe` and `pg_isready.exe`, or add `pg_ctl.exe` to `PATH`; the script also reads `POSTGRES_BIN` from the ignored `backend/.env.local` if supplied. Local administrator credentials are only needed when the bootstrap files are present.

2. In another terminal:

   ```powershell
   Set-Location frontend
   npm ci
   npm run dev
   ```

   Open [http://localhost:5173](http://localhost:5173). Vite proxies API and documentation routes to `http://localhost:8080`.

## Configuration

The root `.env.example` lists the variables used by Docker Compose. Copy it to `.env` and replace the sample values. Spring Boot also reads its configuration from environment variables; Spring itself does not load `.env` files. For a direct backend run, set the backend variables in the shell or your process manager.

| Variable | Purpose | Default / requirement |
|---|---|---|
| `DB_URL` | JDBC URL | Local default in `application.yml`; in Compose set internally to `jdbc:postgresql://postgres:5432/api_sentinel` |
| `DB_USERNAME` | PostgreSQL role | `api_sentinel` in Compose |
| `DB_PASSWORD` | PostgreSQL password | Required in Compose; provide a private value |
| `JWT_SECRET` | JWT signing key | Required; at least 32 characters |
| `JWT_EXPIRATION_MS` | Token lifetime | `86400000` (24 hours) |
| `SERVER_PORT` | Backend listen port | `8080` |
| `APP_CORS_ALLOWED_ORIGINS` | Exact browser origins allowed for direct cross-origin API use | Empty by default; comma-separated exact origins for a separately hosted frontend |
| `MONITORING_SCHEDULER_ENABLED` | Enable scheduled checks | `true` |
| `MONITORING_SCHEDULER_POLL_MS` | Scheduler poll delay | `1000` |
| `MONITORING_WORKER_THREADS` / `MONITORING_WORKER_QUEUE_CAPACITY` | Check worker sizing | `8` / `500` |
| `MONITORING_HTTP_THREADS` / `MONITORING_HTTP_QUEUE_CAPACITY` | Outbound HTTP worker sizing | `16` / `100` |
| `FRONTEND_PORT` | Published frontend host port in Compose | `5173` |
| `VITE_API_BASE_URL` | Frontend API base URL at build time | `/api/v1` for same-origin Nginx proxy |

For Vercel or another separate frontend host, build with `VITE_API_BASE_URL` set to the backend's public `/api/v1` URL and set `APP_CORS_ALLOWED_ORIGINS` on the backend to the exact frontend origin. Terminate HTTPS at the hosting platform or reverse proxy. Use managed PostgreSQL, durable storage, a strong random JWT secret, and network egress controls in production.

## API reference

Base path: `/api/v1`. Registration and login are public; other application endpoints require `Authorization: Bearer <accessToken>`. Swagger UI and the OpenAPI document are available from the backend.

### Authentication

| Method | Endpoint | Auth | Purpose |
|---|---|---|---|
| POST | `/auth/register` | No | Create an account and issue a JWT (201) |
| POST | `/auth/login` | No | Verify credentials and issue a JWT (200) |

Register request:

```json
{"name":"Ada Lovelace","email":"ada@example.com","password":"a-long-password"}
```

Login request:

```json
{"email":"ada@example.com","password":"a-long-password"}
```

Authentication response contains `tokenType`, `accessToken`, `expiresInSeconds`, and a safe `user` object with `id`, `name`, `email`, and `createdAt`. Passwords and password hashes are never returned.

### Monitors and history

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/monitors` | Create monitor (201) |
| GET | `/monitors` | List the authenticated user's monitors |
| GET | `/monitors/{id}` | Read an owned monitor |
| PUT | `/monitors/{id}` | Replace monitor configuration |
| PATCH | `/monitors/{id}/enabled` | Enable or disable a monitor |
| DELETE | `/monitors/{id}` | Delete an owned monitor (204) |
| GET | `/monitors/{id}/results/latest` | Latest saved check |
| GET | `/monitors/{id}/results/recent?limit=10&status=DOWN` | Up to 100 recent checks, optional `UP`/`DOWN` filter |
| GET | `/monitors/{id}/results?page=0&size=20&status=UP` | Paginated history, optional status filter |

Create/update monitor body:

```json
{"name":"Public health endpoint","url":"https://example.com/health","httpMethod":"GET","checkIntervalSeconds":60,"timeoutMs":3000,"expectedStatusCodes":[200,204],"responseTimeThresholdMs":2000}
```

### Incidents and dashboard

| Method | Endpoint | Purpose |
|---|---|---|
| GET | `/incidents?page=0&size=20&status=OPEN` | Paginated incidents, optional `OPEN`/`RESOLVED` filter |
| GET | `/incidents/{id}` | Read an owned incident |
| GET | `/incidents/open?page=0&size=20` | Paginated open incidents |
| GET | `/incidents/recent?limit=10&status=RESOLVED` | Recent incidents |
| GET | `/monitors/{id}/incidents?status=OPEN` | Paginated incidents for an owned monitor |
| GET | `/dashboard/stats` | Current user's monitor and incident statistics |

Incident example:

```json
{"id":"...","monitorId":"...","monitorName":"Payments API","startedAt":"2026-12-04T10:00:00Z","resolvedAt":null,"status":"OPEN","failureReason":"HTTP 500 was not an expected status.","durationMs":null,"createdAt":"2026-12-04T10:00:00Z"}
```

Paged responses have a `content` array and page metadata. Validation errors return 400, duplicate registration returns 409, unauthenticated requests return 401, and absent or foreign-owned records return 404. Responses use safe messages and do not include credentials.

## Tests and builds

```powershell
# Backend
Set-Location backend
mvn test

# Frontend
Set-Location ..\frontend
npm ci
npm test
npm run build
```

Backend integration tests use isolated H2 databases and controlled local HTTP endpoints. Frontend tests use Vitest and Testing Library. The Vite build runs `tsc -b` before bundling.

## Deployment preparation

The repository includes Dockerfiles and a Compose stack suitable for local demonstration and as a baseline for a single-host deployment. For cloud deployment, use a static frontend host or the included Nginx container, a Java 17-capable backend host, and managed PostgreSQL. Configure the environment variables above, set exact CORS origins when frontend and backend have different origins, and expose the backend health path `/actuator/health` to the platform's health checker. Migrations run on backend startup.

The scheduler runs in each backend process. Run a single backend replica unless distributed coordination is added. Keep PostgreSQL private, enable HTTPS, use persistent managed database storage, and restrict outbound network access to reduce SSRF impact. No cloud deployment has been performed by this repository setup.

## Known limitations

- Monitoring currently supports GET only. Monitor creation accepts the backend's supported methods, but outbound checks are implemented with GET; POST monitoring is not supported by the checking client.
- Multiple backend replicas can schedule duplicate checks; distributed scheduling/locking is not implemented.
- Email notifications are not implemented.
- Unsafe redirect destinations are not followed; a redirect's status is recorded and evaluated.
- Uptime percentage is not shown because a measurement window and denominator have not been defined.
- Outbound target checks are protected in application code; production network egress rules should also block private, link-local, and metadata ranges.
- The frontend stores its JWT in `sessionStorage`; this limits persistence to the browser tab session but still requires standard XSS prevention.
- No screenshots are checked into the repository yet.
