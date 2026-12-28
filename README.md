# SafetyAlert

People report emergencies (fire, medical, accident, threat) with their location. Responders see open alerts
near them, acknowledge them and resolve them. A dashboard shows counts, trends and response times.

A portfolio project: six Spring Boot services, RabbitMQ, PostgreSQL and an Angular app. The whole stack uses about
1.5 GB of memory, so it runs on a PC with 8 GB.

![A responder's map and list of open alerts nearby](docs/screenshots/nearby.png)

| Dashboard | Report an alert | My alerts |
|---|---|---|
| ![Dashboard](docs/screenshots/dashboard.png) | ![Report](docs/screenshots/report.png) | ![My alerts](docs/screenshots/my-alerts.png) |

The screenshots show made-up demo data.

## How it fits together
```mermaid
flowchart LR
    browser([Browser]) --> frontend["frontend<br/>Angular, nginx"]
    frontend -->|/api| gateway["api-gateway<br/>checks the token"]
    gateway --> users[user-service]
    gateway --> alerts[alert-service]
    gateway --> analytics[analytics-service]
    users --> userdb[(user_db)]
    alerts --> alertdb[(alert_db)]
    analytics --> analyticsdb[(analytics_db)]
    alerts -->|alert events| rabbit{{RabbitMQ}}
    rabbit --> analytics
```
To keep the diagram readable it leaves out two services that all the others use: `discovery-service` (where is each
service?) and `config-service` (shared settings).

| Service | Port | What it does |
|---|---|---|
| `frontend` | 3000 (Docker), 4200 (development) | The app for citizens, responders and administrators |
| `api-gateway` | 8080 | The only way in to the API. Checks the token and forwards the request |
| `user-service` | 8081 | Accounts, login, roles and emergency contacts. Signs the tokens |
| `alert-service` | 8082 | Report, find nearby, acknowledge and resolve alerts. Publishes an event for every change |
| `analytics-service` | 8083 | Reads the events and calculates counts, the daily trend and response times |
| `discovery-service` | 8761 | Eureka: services register here and find each other by name |
| `config-service` | 8888 | Spring Cloud Config: settings shared by the services |

### Design choices
- **Tokens without a shared secret.** user-service signs JWTs with a private key (RS256). The gateway and every
  service check them with the public key, so no other service can create a token.
- **No lost events.** alert-service saves each event in the same transaction as the alert (transactional outbox) and
  sends it to RabbitMQ afterwards, again and again until RabbitMQ confirms it. Reporting keeps working while RabbitMQ is
  down.
- **No double counting.** An event can therefore arrive twice. analytics-service stores the message id and skips an
  event it already has. Messages it cannot read go to a dead-letter queue.
- **One database per service**, each with its own login. analytics-service never reads the alert database.
- **Two responders, one alert.** The row is locked while its status changes, so the second responder gets a
  conflict (409) instead of overwriting the first.

## Run it with Docker
Needs Docker with at least 3 GB of memory. The two scripts are for Windows PowerShell.
```powershell
copy .env.example .env          # then choose your own passwords in .env
docker compose up -d --build    # the first build takes a few minutes
scripts\seed.ps1 -Docker        # demo users and 30 alerts around Tunis
scripts\smoke-test.ps1          # optional: checks the whole flow, adds two test users and an alert
docker compose down             # add -v to delete the data too
```
Open http://localhost:3000. The API is on http://localhost:8080 and RabbitMQ's page on http://localhost:15672
(guest / guest).

| Sign in as | Password, from `.env` | To see |
|---|---|---|
| `citizen@example.com` | `DEMO_PASSWORD` | Report an alert, my alerts, emergency contacts |
| `responder@example.com` | `DEMO_PASSWORD` | Alerts nearby, dashboard |
| `ADMIN_EMAIL` from `.env` | `ADMIN_PASSWORD` | The same as a responder, and users with their roles |

Only ports 3000, 8080 and 15672 are open, and only on this PC. If one is already in use, stop the other program first.

## Run it for development
Without Docker for the services, so that one can be restarted quickly. Needs Windows, JDK 25, Node 24, PostgreSQL 18
and Docker Desktop (for RabbitMQ). If PostgreSQL is not in its default folder, set `PG_BIN` to its `bin` folder.
```powershell
copy .env.example .env
scripts\start-all.ps1           # builds, then runs everything in the background; output in logs\
scripts\seed.ps1                # demo users and alerts
cd frontend
npm ci
npm start                       # the app, on http://localhost:4200 (Ctrl+C to stop)
cd ..
scripts\stop-all.ps1
```
To work on one service, run it in its own terminal: `scripts\run.ps1 alert-service`. The two ways of running use
the same ports, so stop one before starting the other.

## Test
```powershell
scripts\test.ps1                # all services and the frontend
```
The service tests start their own temporary PostgreSQL. GitHub Actions builds and tests everything on every push.

## API
All routes go through the gateway. Except for register and login they need the header `Authorization: Bearer <token>`.

| Route | Who | What |
|---|---|---|
| `POST /api/auth/register` | anyone | Create an account (always as citizen) |
| `POST /api/auth/login` | anyone | Get a token, valid for one hour |
| `GET`, `PUT /api/users/me` | signed in | See or change your own details |
| `GET`, `POST /api/users/me/contacts` | signed in | List or add emergency contacts |
| `DELETE /api/users/me/contacts/{id}` | signed in | Remove a contact |
| `GET /api/users?page=&size=` | admin | List the users |
| `PUT /api/users/{id}/role` | admin | Change a role |
| `POST /api/alerts` | signed in | Report an alert |
| `POST /api/alerts/triage` | signed in | Suggest a type, severity and key facts from a description |
| `GET /api/alerts/mine` | signed in | Alerts you reported |
| `GET /api/alerts/nearby?lat=&lng=&radiusKm=&status=` | responder, admin | Alerts in a circle, closest first |
| `POST /api/alerts/{id}/acknowledge` | responder, admin | Take an open alert |
| `POST /api/alerts/{id}/resolve` | responder, admin | Close an acknowledged alert |
| `GET /api/alerts?page=&size=` | admin | List all alerts |
| `GET /api/analytics/summary` | responder, admin | Counts by status and by type |
| `GET /api/analytics/trend?days=` | responder, admin | Alerts reported per day |
| `GET /api/analytics/response-times` | responder, admin | Median and average time to acknowledge and to resolve |

## AI triage
While a citizen describes the emergency in their own words, alert-service suggests the type and the severity, and pulls
out a few key facts for responders ("Someone may be trapped", "Floor 3"). Responders see those facts first in the list.
- **It only suggests.** The citizen sees "Suggested" next to the choices and can change them; a choice made by hand is
  never replaced. Nothing else in the system acts on the model's answer.
- **Any OpenAI-compatible API** (Groq, OpenRouter, Gemini and others have a free tier), called with Spring's
  `RestClient`: no AI library. Set `AI_API_KEY` and `AI_MODEL` in `.env` (see `.env.example`) to turn it on.
- **Reporting never depends on it.** Without a key, or when the model is slow (over 4 seconds), down, out of quota or
  answers something invalid, keyword rules in English, French and Arabic (Tunisian words too) answer instead.
- **Privacy:** phone numbers and email addresses are replaced with `[removed]` before the text leaves the platform, and
  the form asks people not to type names. The description and the model's answer are never logged.
- **Prompt injection:** the description is treated as untrusted data. The model is told to ignore instructions in it,
  and its answer must fit the enums and limits (at most 5 facts of 60 characters), or the rules are used. Facts are
  shown as plain text.
- **Quota:** at most 10 suggestions per user per minute.
- The suggested type and severity are stored with each report, to measure later how often people change them.

## What I'd add next
This is a demo, not something to rely on in a real emergency. What is missing, most important first:
- **Limits on login and reporting.** Nothing slows down password guessing or a flood of false alerts yet.
- **HTTPS**, and passwords for RabbitMQ and the config service when they are not on a private network.
- **Tokens that can be withdrawn.** A token stays valid for up to an hour, also after a role change.
- **Pushing alerts to responders.** The app asks for new alerts every 10 seconds; WebSockets or push notifications would
  be faster. The emergency contacts are only stored: nobody is notified yet.
- **Checking who resolves.** Any responder can resolve any acknowledged alert, not only the one who took it.
- **Browser tests in CI.** The full flow in the browser was checked with a script, but that is not part of the repo.
- **Tracing across services**, to follow one request through the gateway, the services and RabbitMQ.
- **Measuring the triage**: how often people change the suggested type or severity, shown on the dashboard.

How it was built, step by step: [docs/PLAN.md](docs/PLAN.md). What was checked, with measurements:
[docs/PROGRESS.md](docs/PROGRESS.md).
