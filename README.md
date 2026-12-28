# SafetyAlert

People report emergencies (fire, medical, accident, threat) with their location. Responders see open alerts
near them, acknowledge them and resolve them. A dashboard shows counts, trends and response times.

Work in progress: `discovery-service` (Eureka registry), `config-service` (shared settings),
`api-gateway` (single entry point, token check), `user-service` (accounts, login, roles, emergency contacts),
`alert-service` (report, find nearby, acknowledge and resolve alerts), `analytics-service` (statistics) and
`frontend` (Angular app) exist so far.
See [docs/PLAN.md](docs/PLAN.md) for the plan and [docs/PROGRESS.md](docs/PROGRESS.md) for what is done.

## Run it with Docker
Needs Docker with at least 3 GB of memory.
```powershell
copy .env.example .env          # then choose your own passwords in .env
docker compose up -d --build    # the first build takes a few minutes
scripts\smoke-test.ps1          # optional: checks the whole flow
scripts\seed.ps1 -Docker        # optional: demo users and 30 alerts around Tunis
docker compose down             # add -v to delete the data too
```
The app is on http://localhost:3000, the API on http://localhost:8080 and RabbitMQ's page on
http://localhost:15672 (guest / guest).

## Run it for development
Needs Windows, JDK 25, Node 24, PostgreSQL 18 and Docker Desktop (for RabbitMQ). If PostgreSQL is not in its
default folder, set `PG_BIN` to its `bin` folder.
```powershell
copy .env.example .env
scripts\start-all.ps1           # database, RabbitMQ and all services in the background, output in logs\
scripts\smoke-test.ps1
scripts\seed.ps1
cd frontend; npm install; npm start    # the app, on http://localhost:4200 (Ctrl+C to stop)
scripts\stop-all.ps1            # from the project folder
```
To work on one service, run it in its own terminal: `scripts\run.ps1 alert-service`. The two ways of running use
the same ports, so stop one before starting the other.

## Test
```powershell
scripts\test.ps1                # all services (with their own temporary PostgreSQL) and the frontend
```
