# Progress

## Summary (Dec 28)
**Done:** steps 0 to 8 of the plan, except the screen recording. Everything is on GitHub, in a private repo. Steps 5 to 8 each have
their own branch, merged into `main` with a merge commit. No branch was deleted.

**Tests:** 44, all passing: user-service 11, api-gateway 5, alert-service 10, analytics-service 8, frontend 10.

**Memory** with Docker Compose, in MiB (limit per service: 320):

| Service | After starting and a few requests | After 3,200 requests |
|---|---|---|
| alert-service | 276 | 294 |
| analytics-service | 278 | 276 |
| user-service | 260 | 271 |
| api-gateway | 195 | 205 |
| discovery-service | 180 | 179 |
| config-service | 152 | 163 |
| RabbitMQ | 91 | 102 |
| PostgreSQL | 80 | 85 |
| frontend | 11 | not measured |
| **Total** (target: under 2,500) | **1,524** | **1,573** without the frontend |

The numbers above are from before step 9.

**Left for Hazem**
1. Step 9 (AI triage) is on its own branch, `feat/step-9-ai-triage`. Its last checks are not done yet: see "Not checked"
   in its entry at the end. Merge its pull request once they are.
2. Step 10 (duplicate reports) is not started.
3. Take new screenshots: the ones in the README show the look from before the new palette.
4. Record the screen and make the GIF.
5. `.env` has random passwords; look there to sign in. An AI key is optional (`AI_API_KEY` and `AI_MODEL`).
6. The memory limit for Docker is now 3 GB, in `C:\Users\<you>\.wslconfig`.

## Step 0: first commit
Done:
- Repo-only commit identity, `.gitignore` additions, `.gitattributes` (LF, CRLF for Windows scripts), README stub.
- Memory limits for the 8 GB PC: Maven (`.mvn/jvm.config`) and the test JVM (`pom.xml`) get a 256 MB heap each.

Checked:
- `scripts\test.ps1`: 11 tests run, 0 failures, 0 errors.
- `.data/` and `target/` are ignored; nothing tracked under `.data/`, `target/` or `.github/modernize/`.

## Step 1: discovery-service
Done:
- New `discovery-service` module: Eureka server on port 8761 that does not register with itself, with actuator health.
- Spring Cloud 2026.0.1 (built against Spring Boot 4.2.1) imported in the root `pom.xml`; added to `run.ps1`.

Checked:
- `scripts\run.ps1 discovery-service`: http://localhost:8761 returns the Eureka page, health is `UP`, no apps registered.
- About 250 MB of private memory at idle (heap limit 160 MB).
- `scripts\test.ps1`: 11 tests run, 0 failures.

## Step 2: config-service
Done:
- New `config-service` module (port 8888, `native` profile) serving `resources/configs/`; registers with Eureka.
- user-service is a config client and a Eureka client. Moved out of its own `application.yml`: Tomcat threads and
  the connection pool size. What it needs to start stays local, so it runs and is tested without the config server.

Checked:
- `curl http://localhost:8888/user-service/default` returns both config files.
- config-service and user-service show as `UP` in Eureka; user-service fetched its settings from the config server.
- Register, login and `/api/users/me` work on the running service.
- Private memory at idle: discovery 245 MB, config 238 MB, user-service 313 MB.
- `scripts\test.ps1`: 11 tests run, 0 failures.

## Step 3: api-gateway
Done:
- New `api-gateway` module (port 8080): routes to user-service, alert-service and analytics-service through Eureka.
- Every route needs a valid token except register, login, the public key and health. The gateway checks the
  signature (public key from user-service), expiry and issuer; services still check roles themselves.
- CORS for `http://localhost:4200` and `http://localhost:3000`. No `/api/contacts` route: contacts are under
  `/api/users/me/contacts`.

Checked, with the gateway on port 8090 because another program (EDB PEM's web server) was using 8080:
- Register (201) and login work through the gateway.
- `/api/users/me`: 401 without a token, 200 with it, 401 with a tampered one. A citizen listing users gets 403.
- `/api/alerts/mine` answers 503 until alert-service exists.
- Private memory at idle: gateway 255 MB; the four services together about 1,055 MB.
- `scripts\test.ps1`: 16 tests run (11 user-service, 5 gateway), 0 failures.

## Step 4: alert-service
Done:
- New `alert-service` module (port 8082, database `alert_db`): report, mine, nearby, acknowledge, resolve, list.
  Nearby uses a bounding box in SQL, then the haversine formula. Invalid transitions return 409.
- Transactional outbox: the event is saved in the same transaction as the alert. A job sends waiting events every
  second, in order, and marks each one sent after RabbitMQ confirms it. No event is lost when RabbitMQ is down.
  Delivery is "at least once": after a crash at the wrong moment an event can be sent again with the same message
  id, so analytics-service must ignore ids it has already handled.
- `scripts\rabbitmq.ps1` runs RabbitMQ in Docker, limited to 384 MB.
- Fixed: without the config server, services registered in Eureka under the computer's network name, which the
  gateway could not resolve. The host name is now set in each service's own `application.yml`.

Checked, through the gateway on port 8080:
- Citizen reports (201); responder finds it nearby, acknowledges and resolves it (200); a citizen gets 403 on
  acknowledge. RabbitMQ received created, acknowledged and resolved, in that order.
- With RabbitMQ stopped, a report still returns 201. After RabbitMQ came back, its event arrived once.
- Health: 503 from user-service is normal for about half a second at startup, while it creates the first
  administrator. 503 from alert-service means that RabbitMQ is down.
- Private memory at idle: alert-service 323 MB. RabbitMQ uses about 115 MB.
- `scripts\test.ps1`: 26 tests run (11 user-service, 5 gateway, 10 alert-service), 0 failures.

Open point for Step 6:
- alert-service uses 323 MB, which is above the planned 320 MB Docker limit per service. Step 6 must either reduce
  the memory use or raise the limit. The WSL memory cap (`.wslconfig`, 2 GB for now) goes up to 3 GB at Step 6.

## Step 5: analytics-service
Done:
- alert-service: each event now has a random UUID as its message id, so ids stay unique even if `alert_db` is
  recreated.
- New `analytics-service` module (port 8083, database `analytics_db`). It stores each event of
  `analytics.alert-events` once: the message id is the primary key, and an id that is already stored is skipped.
- A message that still fails after 3 retries goes to the queue `analytics.alert-events.dlq`.
- `summary`, `trend` (days start at midnight in Tunis, empty days included) and `response-times` are SQL queries.

Checked, through the gateway on port 8080, with the real RabbitMQ:
- After the step 4 flow: summary shows 1 resolved fire, today's trend shows 1, response times are above zero. A
  citizen gets 403.
- The same message sent again was skipped. A broken message ended up in the dead-letter queue.
- Private memory at idle: analytics-service 316 MB.
- `scripts\test.ps1`: 34 tests run (11 user-service, 5 gateway, 10 alert-service, 8 analytics-service), 0 failures.

## Step 6: run everything, Docker Compose
Done:
- `start-all.ps1` and `stop-all.ps1` for development, `smoke-test.ps1`, and `seed.ps1` (demo users, 30 alerts).
  Passwords come from `.env`, which is not committed (`.env.example` shows what it needs).
- `docker-compose.yml` with one shared `Dockerfile`: Maven builds all modules once, then each image takes its own.
- Services notice started and stopped services within about 5 seconds instead of 30 or more.
- Memory: the heap limit is now 96 MB instead of the planned 160 MB. alert-service used only about 52 MB of its
  heap, but the heap could grow until the container passed 320 MB. The 320 MB limit per service stays.
- The WSL memory cap (`.wslconfig`) went from 2 GB to 3 GB. With 2 GB the stack ran, but about 700 MB was swapped.

Checked:
- Docker Compose from a clean state (`down -v`, then `up -d`): all healthy after 74 seconds, smoke test passed.
- `start-all.ps1`: all healthy after about 2 minutes with the build, smoke test passed.
- `docker stats` after 3,200 requests, in MiB: alert 294, analytics 276, user 271, gateway 205, discovery 179,
  config 163, RabbitMQ 102, PostgreSQL 85. **Total 1,573 MiB**, under the 2.5 GB target. No restarts.
- Running the seed twice adds nothing the second time.
- `scripts\test.ps1`: 34 tests run, 0 failures.

## Step 7: frontend
Done:
- Angular app in `frontend/`: standalone components, signals, lazy pages, guards by role, an interceptor that adds
  the token and sends you back to the login page when it has expired.
- Pages: login, register, report an alert, my alerts, emergency contacts (citizen); nearby alerts with a map, refreshed
  every 10 seconds (responder); dashboard (responder and admin); users with role change (admin).
- Docker image (Node build, then `nginx:alpine`) that also passes `/api/` on to the gateway, on port 3000.
- `scripts\test.ps1` now runs the frontend tests too.

Checked:
- A script drove Chrome through the whole flow, on http://localhost:4200 and on http://localhost:3000: register, report,
  acknowledge, resolve, dashboard, contacts, role change, sign out. All 19 checks passed on both, with no console errors
  and no sideways scrolling at 390 px. For the 4200 run the API was the Docker one.
- The screenshots showed two layout faults (sign-in panel too short, name and email run together); both are fixed.
- The whole stack with the frontend uses 1,524 MiB; the frontend itself 10 MiB.
- `scripts\test.ps1`: 44 tests run (34 for the services, 10 for the frontend), 0 failures.

## Step 8: polish
Done:
- README: what it does, screenshots, architecture diagram, both ways to run it, API routes, and what is missing.
- GitHub Actions (`.github/workflows/ci.yml`): one job builds and tests all services, one the frontend, on every push.
- Screenshots in `docs/screenshots/`, from a new database with only the seeded demo data.

Checked:
- A fresh clone, following only the README, with Docker: healthy in under 2 minutes with Docker's build cache already
  filled, seed and smoke test passed.
- The same clone in development mode with a new database: `start-all.ps1` took 3 minutes with the build, and the browser
  flow passed all 19 checks on http://localhost:4200.
- The commands of both CI jobs, run in Linux containers on only the committed files: all 44 tests passed.
- `scripts\test.ps1`: 44 tests run, 0 failures.

The workflow on GitHub was green on its first run on `main`, after the push on Dec 28.

## After step 8: new look and login fix
Done:
- `feat/frontend-look`: new palette and light effects. While a choice was pressed, its label covered the button and the
  browser check could not select it; the button now stays on top.
- `fix/login-origin`: signing in from http://127.0.0.1:3000 returned 403. nginx no longer passes the Origin header on,
  because the app and the API share one address. The message on the sign-in page no longer blames the account.

Checked:
- `scripts\smoke-test.ps1` now signs in through port 3000 from both addresses: it failed before the fix and passes after.
- The browser flow passed all 19 checks in Docker, also from http://127.0.0.1:3000. `scripts\test.ps1`: 45 tests, 0 failures.

## Step 9: AI triage
Done:
- alert-service suggests a type, a severity and key facts from the description: with a language model when a key is set,
  otherwise with keyword rules in English, French and Arabic. The report page pre-selects the suggestion.
- The review corrected the rules. They gave wrong facts for words that only look alike (a blocked road counted as someone
  trapped, "المنار" as a fire) and suggested "Low" for anything they did not understand; that is now "Medium".
- Also corrected: numbers such as 21620000001 and numbers in Arabic digits are removed too, a report can no longer close
  its own tag in the prompt, and clearing the description also clears the old suggestion.
- The phone numbers in `scripts/sample-data.sql` are now ones that nobody can have.

Checked:
- The 10 triage tests (with a fake AI server that is slow, broken, or stops halfway) and the 15 frontend tests pass.

Not checked, because the PC was needed:
- `scripts\test.ps1` as a whole, the smoke test, the browser flow, `scripts/sample-data.sql` and the memory of
  alert-service, all after the corrections.
- A real call to an AI API: there is no key in `.env` yet.
