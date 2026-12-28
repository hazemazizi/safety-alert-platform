# SafetyAlert

People report emergencies (fire, medical, accident, threat) with their location. Responders see open alerts
near them, acknowledge them and resolve them. A dashboard shows counts, trends and response times.

Work in progress: `discovery-service` (Eureka registry), `config-service` (shared settings),
`api-gateway` (single entry point, token check), `user-service` (accounts, login, roles, emergency contacts),
`alert-service` (report, find nearby, acknowledge and resolve alerts) and `analytics-service` (statistics)
exist so far.
See [docs/PLAN.md](docs/PLAN.md) for the plan and [docs/PROGRESS.md](docs/PROGRESS.md) for what is done.

## Requirements
Windows, JDK 25, PostgreSQL 18 and Docker Desktop (for RabbitMQ). If PostgreSQL is not in its default folder, set `PG_BIN` to its `bin` folder.

## Start
```powershell
scripts\db.ps1 start            # private PostgreSQL on port 5433, data in .data\
scripts\rabbitmq.ps1 start          # needs Docker Desktop; http://localhost:15672, guest / guest
scripts\run.ps1 discovery-service   # http://localhost:8761 (run each service in its own terminal)
scripts\run.ps1 config-service      # http://localhost:8888
scripts\run.ps1 user-service    # http://localhost:8081
scripts\run.ps1 alert-service       # http://localhost:8082
scripts\run.ps1 analytics-service   # http://localhost:8083
scripts\run.ps1 api-gateway         # http://localhost:8080, the entry point for clients
scripts\rabbitmq.ps1 stop
scripts\db.ps1 stop
```

If another program already uses port 8080, set another one for that terminal first:
`$env:SERVER_PORT = 8090`, then start api-gateway.

To create the first administrator, set `ADMIN_EMAIL` and `ADMIN_PASSWORD` before starting user-service.

## Test
```powershell
scripts\test.ps1                # starts its own temporary PostgreSQL
```
