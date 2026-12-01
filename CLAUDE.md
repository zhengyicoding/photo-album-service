# CLAUDE.md

Always follow SPEC.md. One milestone at a time. Use ./gradlew for everything.

- Milestone plan and order: see SPEC.md §5 (M6a containers are built before M7b; see docs/learning-notes for history).
- A milestone is done only when its acceptance checks pass and `./gradlew check` is green (tests, Spotless, Error Prone).
- Format with `./gradlew spotlessApply` before committing.
- Never invent performance numbers; every load-test result goes in docs/RESULTS.md with report path, commit, environment, date.
- Ask before `terraform apply` or anything that costs money.

## Layout
- `common/` shared domain + persistence, `api/` REST service, `worker/` SQS consumer, `load-tests/` Gatling.
- Build conventions live in `build-logic/src/main/kotlin/album.java-conventions.gradle.kts`; versions in `gradle/libs.versions.toml`.
- Stack: Java 21, Spring Boot 4.x, Gradle Kotlin DSL, JdbcTemplate (no JPA), Flyway, PostgreSQL 16.
