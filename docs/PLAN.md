# SafetyAlert platform: build plan

Build SafetyAlert step by step in this repo, so it runs on an **8 GB Windows PC** and Hazem can explain
every part of it in an interview. Work **one step at a time**: each step ends with a check that must pass,
then one commit. Don't start the next step until the check passes, and stop after each step so Hazem can
review it.

## What it is
People report emergencies (fire, medical, accident, threat) with their location. Responders see open alerts
near them, acknowledge them and resolve them. A dashboard shows counts, trends and response times.

## Keep what's already here
The existing setup is the base; follow its choices instead of replacing them:
- Maven multi-module build (root `pom.xml`), **Spring Boot 4.2.x, Java 25**. New services become modules.
- **PostgreSQL**, one database and one login per service (`scripts/db.ps1` creates them), schema through
  **Flyway** migrations, `ddl-auto: validate`.
- **user-service** issues **RS256** JWTs and publishes its public key (`JwksController`). Other services and
  the gateway validate tokens with that key (OAuth2 resource server with a JWK set URI). No shared secret.
- Services run without Docker during development: `scripts/run.ps1 <service>` with small memory limits.
- Tests use the embedded PostgreSQL (zonky). `scripts/test.ps1` runs everything.
- Same code style as user-service: small classes grouped by feature (`account`, `auth`, `contact`), records
  for request and response bodies, no Lombok, no generated boilerplate.

## Model and effort for each step
Each step below names the model and effort it needs. To save usage, most steps use Sonnet; the tricky ones
use Opus.
- **Before starting a step**, stop and tell Hazem in one line which model and effort that step needs, for
  example: "Step 3 needs Opus, high effort. Switch with /model, then say go." Wait for "go" before doing any
  work, even if you think you're already on the right model.
- **Switch up when stuck**: if a step's check fails twice, or a problem needs a decision this plan doesn't
  cover (a version conflict, a design change), stop, explain the problem in a few lines, and tell Hazem:
  "Switch to Opus, high effort, then say go."
- **Switch back down**: after a step that used Opus, the next step's line tells him to go back to Sonnet.
- Each step starts in a fresh conversation. Read this plan and `docs/PROGRESS.md` first to see where things
  stand.

## Rules for every step
- Commit identity: `hazem <147672692+hazemazizi@users.noreply.github.com>`. Never another email.
- Never commit `target/`, `.data/` (it holds the database and the JWT private key), `node_modules/`, `dist/`,
  `.env`, `.vscode/`, `.idea/`, `.github/modernize/`, `*.pem`.
- No secrets in the repo: passwords and keys come from environment variables or `.data/`.
- Keep it small. No feature outside this plan (no Redis, Prometheus, Grafana, Traefik, Kubernetes,
  email/SMS) unless Hazem asks.
- Line endings: LF, except `.ps1`, `.bat`, `.cmd` (CRLF). Add a `.gitattributes` for this.
- After each step, add a short entry to `docs/PROGRESS.md`: what was done and how it was checked.
- Spring Cloud: use the release train that supports Spring Boot 4.2 (check
  https://spring.io/projects/spring-cloud for the compatibility table). If no Spring Cloud release supports
  4.2 yet, stop, tell Hazem before changing the Boot version, and ask him to switch to Opus, high effort.

## Services and ports
| Service | Tech | Port | Job |
|---|---|---|---|
| discovery-service | Spring Cloud Netflix Eureka server | 8761 | service registry |
| config-service | Spring Cloud Config server, `native` profile | 8888 | central config from `config-service/src/main/resources/configs/` |
| api-gateway | Spring Cloud Gateway (WebFlux) | 8080 | single entry point, token check, CORS |
| user-service | Spring Boot (exists) | 8081 | accounts, login, roles, emergency contacts |
| alert-service | Spring Boot + JPA + AMQP | 8082 | create and manage alerts, publish events |
| analytics-service | Spring Boot + JPA + AMQP | 8083 | consume events, stats endpoints |
| frontend | Angular | 4200 dev / 3000 Docker | UI |
| PostgreSQL | local install (dev), `postgres:18-alpine` (Docker) | 5433 | one database per service |
| RabbitMQ | `rabbitmq:4-management-alpine` in Docker, even in dev | 5672 / 15672 | events |

## Events
- alert-service publishes JSON to topic exchange `safetyalert.events` with routing keys `alert.created`,
  `alert.acknowledged`, `alert.resolved`.
- Event body: `alertId, type, severity, status, lat, lng, reporterId, responderId, occurredAt`.
- analytics-service binds queue `analytics.alert-events` to `alert.*` and stores each event. Use a
  dead-letter queue for messages that fail. Each service keeps its own small event record (no shared library).

## Memory budget
- Every Java service: `-Xmx160m -Xss512k -XX:+UseSerialGC -XX:TieredStopAtLevel=1` (as in `run.ps1`);
  in Docker, `mem_limit: 320m` and the same flags through `JAVA_TOOL_OPTIONS`.
- PostgreSQL: `shared_buffers = 32MB` (as in `db.ps1`). RabbitMQ: `mem_limit: 384m`.
- Target: the whole stack under **2.5 GB**.

---

## Step 0: first commit
**Model:** Sonnet, medium effort.

1. Set the identity for this repo only:
   `git config user.name "hazem"` and
   `git config user.email "147672692+hazemazizi@users.noreply.github.com"`.
2. Add `.github/modernize/` and `*.pem` to `.gitignore`. Add `.gitattributes`, `docs/PROGRESS.md` and a
   short `README.md` stub (what it is, how to start the database, run and test).
3. Run `scripts\test.ps1` and fix anything that fails.

**Check:** tests pass; `git status --ignored` shows `.data/` and `target/` as ignored; nothing in
`git ls-files` under `.data/`, `target/` or `.github/modernize/`.
**Commit:** `chore: user-service with auth, roles and emergency contacts`

## Step 1: discovery-service
**Model:** Sonnet, medium effort.

Eureka server module, `@EnableEurekaServer`, doesn't register itself. Add it to `run.ps1`.

**Check:** `scripts\run.ps1 discovery-service`, then http://localhost:8761 shows the Eureka page.
**Commit:** `feat(discovery): eureka server`

## Step 2: config-service
**Model:** Sonnet, medium effort.

Config server with the `native` profile reading `classpath:/configs/`: `application.yml` for shared settings
(Eureka URL, actuator health) and one file per service. Registers with Eureka. Move user-service's
shareable settings there and make it a config client
(`spring.config.import=optional:configserver:http://localhost:8888`) and a Eureka client.

**Check:** `curl http://localhost:8888/user-service/default` returns the config; config-service and
user-service both appear in Eureka; user-service tests still pass.
**Commit:** `feat(config): config server, user-service uses it`

## Step 3: api-gateway
**Model:** Opus, high effort.

Spring Cloud Gateway (WebFlux). Routes: `/api/auth/**`, `/api/users/**`, `/api/contacts/**` (match the
actual user-service paths) → `lb://user-service`; `/api/alerts/**` → `lb://alert-service`;
`/api/analytics/**` → `lb://analytics-service`. Validate the token on every route except login, register
and the JWKS endpoint, using user-service's JWK set URI. CORS for `http://localhost:4200` and
`http://localhost:3000`.

**Check:** login through `http://localhost:8080` works; a protected user-service route returns 401 without a
token and 200 with it.
**Commit:** `feat(gateway): routing and token check`

## Step 4: alert-service
**Model:** Opus, high effort.

Database `alert_db` (add `alert` to the loop in `db.ps1`). Table `alerts`: id, type (`FIRE`, `MEDICAL`,
`ACCIDENT`, `THREAT`, `OTHER`), severity (`LOW`, `MEDIUM`, `HIGH`, `CRITICAL`), description, latitude,
longitude, reporter_id, responder_id, status (`OPEN` → `ACKNOWLEDGED` → `RESOLVED`), created_at,
acknowledged_at, resolved_at. Index on (status, created_at). Nearby search: bounding box on latitude and
longitude, then exact distance with the haversine formula (no PostGIS needed).
Resource server: user id and role come from the token.
- `POST /api/alerts` (any signed-in user): report an alert.
- `GET /api/alerts/mine`: the reporter's own alerts.
- `GET /api/alerts/nearby?lat=&lng=&radiusKm=5&status=OPEN` (RESPONDER, ADMIN).
- `POST /api/alerts/{id}/acknowledge` and `/resolve` (RESPONDER, ADMIN). Invalid transitions return 409.
- `GET /api/alerts` (ADMIN, paged).
Publishes the events above after each change (after the database commit). Tests: status transitions, role
checks, nearby search, event published (mock the RabbitTemplate).

**Check:** through the gateway, a citizen reports an alert, a responder finds it nearby, acknowledges and
resolves it; a citizen gets 403 on acknowledge; the messages show in the RabbitMQ UI
(http://localhost:15672); tests pass.
**Commit:** `feat(alerts): report, nearby, acknowledge, resolve, events`

## Step 5: analytics-service
**Model:** Sonnet, medium effort.

Database `analytics_db`. Consumes `alert.*` events into an `alert_events` table. Endpoints (RESPONDER,
ADMIN):
- `GET /api/analytics/summary`: counts by status and by type.
- `GET /api/analytics/trend?days=14`: alerts created per day.
- `GET /api/analytics/response-times`: average and median minutes to acknowledge and to resolve.
Tests for the consumer (including a duplicate message) and the stats.

**Check:** after the step 4 flow, the summary and trend include that alert, and response times are non-zero;
tests pass.
**Commit:** `feat(analytics): event consumer and stats`

## Step 6: run everything, and Docker Compose for other people
**Model:** Opus, high effort.

- `scripts\start-all.ps1` and `scripts\stop-all.ps1` for development: database, RabbitMQ container, then
  config, discovery, the services and the gateway, in that order, each waiting for the previous one's health.
- `docker-compose.yml` at the root for anyone who clones the repo: PostgreSQL (an init script creating the
  three databases and logins), RabbitMQ, all services (multi-stage Dockerfiles, JDK 25 build image and JRE 25
  runtime), healthchecks, `depends_on: condition: service_healthy`, memory limits. Only the gateway (8080),
  frontend (3000) and RabbitMQ UI (15672) publish ports.
- `scripts\smoke-test.ps1`: registers a citizen and a responder, runs the step 4 flow through the gateway,
  and checks the analytics summary.
- `scripts\seed.ps1`: demo users and about 30 alerts around Tunis over the last 14 days, so the dashboard
  has data for screenshots (a `seed` Spring profile in alert-service that inserts them and publishes the
  matching events).

**Check:** the smoke test passes with `start-all.ps1`, and again with `docker compose up -d --build` from a
clean state; total memory under 2.5 GB.
**Commit:** `feat: start scripts, compose stack, smoke test, seed data`

## Step 7: frontend (Angular)
**Model:** Sonnet, medium effort (Opus, high effort if the build or routing gets stuck).

Current stable Angular in `frontend/`: standalone components, signals, no NgRx. Leaflet with OpenStreetMap
tiles for maps, Chart.js for charts. Pages:
- Login and register.
- Citizen: "Report an alert" (type, severity, description, location from the browser or a click on the map),
  "My alerts" with their status, and emergency contacts.
- Responder: map and list of open alerts nearby, with Acknowledge and Resolve; refreshes every 10 seconds.
- Admin and responder: dashboard (summary cards, 14-day trend, response times, alerts by type).
- Admin: users list with role change.
Route guards by role, an HTTP interceptor for the token, clear loading and error states, usable on a phone.
Docker image: build stage + `nginx:alpine`, nginx proxies `/api/` to the gateway.

**Check:** the full flow works at http://localhost:4200 (dev) and http://localhost:3000 (Docker); no console
errors; usable at 390 px wide.
**Commit:** `feat(frontend): angular app for citizens, responders and admins`

## Step 8: polish for the portfolio
**Model:** Sonnet, medium effort.

- README: what it does, an architecture diagram (Mermaid), how to run it (scripts and Docker), the API
  routes, what each service does, and an honest "what I'd add next".
- GitHub Actions: build and test every module on push.
- Screenshots (seeded data, no real personal data) and a short screen recording of the flow:
  report → responder acknowledges → resolves → dashboard updates.

**Check:** a fresh clone runs by following only the README; CI is green.
**Commit:** `docs: readme, ci, screenshots`

Hazem decides when to create the GitHub repo and push.
