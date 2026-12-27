# Progress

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
