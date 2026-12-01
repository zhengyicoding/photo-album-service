# CLAUDE.md

Always follow SPEC.md. One milestone at a time. Use ./gradlew for everything.

- Milestone plan, order, and status: docs/PLAN.md. Update its status table in every milestone PR.
- A milestone is done only when its acceptance checks pass and `./gradlew check` is green (tests, Spotless, Error Prone).
- Format with `./gradlew spotlessApply` before committing.
- Any PR that changes API behavior (endpoints, request/response fields, status codes, error `code`s, headers, limits, photo statuses, or guarantees) must update docs/API.md in the same PR.
- Any PR that adds a Flyway migration or changes a photo status transition (who sets a status, its SQL condition, or the allowed transitions) must update docs/SCHEMA.md in the same PR.
- Never invent performance numbers; every load-test result goes in docs/RESULTS.md with report path, commit, environment, date.
- Ask before `terraform apply` or anything that costs money.

## Layout
- `common/` shared domain + persistence, `api/` REST service, `worker/` SQS consumer, `load-tests/` Gatling.
- Build conventions live in `build-logic/src/main/kotlin/album.java-conventions.gradle.kts`; versions in `gradle/libs.versions.toml`.
- Stack: Java 21, Spring Boot 4.x, Gradle Kotlin DSL, JdbcTemplate (no JPA), Flyway, PostgreSQL 16.

## Local environment
- `docker compose up -d --wait` from the repo root starts Postgres 16 (host port 5433) and LocalStack 4.14 (port 4566; bucket, queue, and DLQ are created by `docker/localstack/init-aws.sh`).
- `./gradlew :api:bootRun` uses the `local` profile by default. Health: `/actuator/health`, `/actuator/health/readiness` (DB only), `/actuator/health/{db,s3,sqs}`.
- `docker compose --profile app up -d --build --wait` also builds and runs 2 api replicas behind nginx on :8080 (stop bootRun first; same port). `docker/smoke.sh` checks it end to end; `docker/shutdown-drain-test.sh` (~15 s) checks graceful shutdown drains an in-flight upload.
- Integration tests start the same containers via Testcontainers (`api/src/test/.../TestInfrastructure.java`), so Docker must be running.
- LocalStack is pinned to 4.14 because newer images need an auth token. Don't bump it without asking.
