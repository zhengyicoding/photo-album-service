# SPEC.md — Horizontally Scalable Album Store on AWS (Java / Spring Boot)

**IDE:** IntelliJ IDEA + Claude Code plugin (JetBrains)
**Stack:** Java 21, Spring Boot 4.x, Gradle (Kotlin DSL), PostgreSQL 16, Flyway, HikariCP, AWS SDK v2 (S3, SQS), Testcontainers + LocalStack, Gatling, Docker, Terraform, AWS (ECS Fargate, ALB, RDS, S3, SQS, CloudWatch, ECR), GitHub Actions

---

## 0. How to use this spec with Claude Code

1. Put this file at the repo root as `SPEC.md`. Open the project in IntelliJ, install the **Claude Code** plugin from the JetBrains Marketplace, and run `claude` in IntelliJ's terminal (diffs open in IntelliJ's diff viewer).
2. Run `/init`, then add to `CLAUDE.md`: `Always follow SPEC.md. One milestone at a time. Use ./gradlew for everything.`
3. Prompt per milestone: *"Read SPEC.md. Plan M<n>, show the plan, implement it, and run ./gradlew check plus the milestone's acceptance checks."*
4. Use plan mode for M4 (ID allocator), M5 (sync/async routing), and M8 (Terraform).

### Rules for Claude
- A milestone is done only when its acceptance checks pass. `./gradlew check` must be green (unit + integration tests, Spotless, Checkstyle or Error Prone).
- Never invent performance numbers. Every load-test result goes in `docs/RESULTS.md` with Gatling report path, commit hash, environment (local vs AWS, task count/size, RDS class), and date.
- Each performance change (M4, M5, M7) must have a **before/after** run with the same load profile, using a feature flag to switch the old behavior back on.
- Ask before `terraform apply` or anything that costs money.

### Chaos benchmark
There is no external benchmark. Claude builds its own chaos benchmark (`chaos-bench/`, see §6) that scores throughput, latency, and fault tolerance. The scoring rubric is written and committed **before** any tuning work (M7b) and is not loosened afterwards to make the score look better. Any rubric change needs a written reason in `chaos-bench/RUBRIC_CHANGELOG.md`.

---

## 1. Goal

A REST API for album metadata and photo uploads that scales out horizontally on ECS Fargate, keeps the hot path fast by handling small photos synchronously and offloading large ones through S3 + SQS, and survives chaos testing.

### Target results (must be measured)

| Claim | Target | Measured in |
|---|---|---|
| Sustained throughput | ≥ 10K req/s on the benchmark mix | M7 / M9 (AWS) |
| Fewer DB round-trips per insert | batched inserts + hi-lo IDs vs. baseline | M4 |
| Hot-path p99 latency | ~70% lower than sync-only baseline | M5 |
| Chaos benchmark score | record actual score out of the rubric total | M7b (local), M10 (AWS) |

---

## 2. Repo layout

```
.
├── api/                     # Spring Boot web service
│   └── src/main/java/.../album
│       ├── web/             # controllers, DTOs, exception handlers
│       ├── domain/          # Album, Photo, PhotoStatus
│       ├── persistence/     # repositories (JdbcTemplate), HiLoIdAllocator
│       ├── storage/         # S3 client wrapper
│       ├── messaging/       # SQS publisher
│       └── config/
├── worker/                  # Spring Boot SQS consumer (large-photo processing)
├── common/                  # shared domain + persistence code
├── load-tests/              # Gatling simulations
├── chaos-bench/             # in-house chaos benchmark: scenarios, fault injectors, auditor, scorer
├── infra/terraform/         # modules: network, ecs, rds, s3_sqs, observability
├── docker/                  # Dockerfiles, docker-compose.yml (postgres + localstack)
├── .github/workflows/       # ci.yml, deploy.yml
├── docs/ARCHITECTURE.md, docs/RESULTS.md
└── SPEC.md
```

---

## 3. Architecture

```
client ─► ALB ─► ECS service "api" (N Fargate tasks)
                    │  size ≤ threshold: S3 PutObject + DB insert → 201
                    │  size > threshold: stream to S3 staging/ → DB row PENDING
                    │                    → SQS message → 202 + status URL
                    ▼
                 RDS PostgreSQL ◄──── ECS service "worker" ◄── SQS (+ DLQ)
                                        processes, moves to final key,
                                        marks COMPLETED / FAILED
CloudWatch: logs, metrics, alarms, dashboard
```

---

## 4. Functional requirements

### 4.1 API
- `POST /albums` `{title, artist, year, description}` → 201 `{albumId}`
- `GET /albums/{id}`, `GET /albums?page=&size=`, `PUT /albums/{id}`, `DELETE /albums/{id}`
- `POST /albums/{id}/photos` (multipart `image`) → 201 `{photoId, url}` (sync) or 202 `{photoId, status: "PROCESSING", statusUrl}` (async)
- `GET /albums/{id}/photos/{photoId}` → metadata + status + presigned URL when complete
- `GET /actuator/health/liveness`, `/actuator/health/readiness` (readiness checks DB)
- Errors as RFC 7807 problem JSON. Validation with Jakarta Validation.

### 4.2 Data model (Flyway migrations)
- `album(id BIGINT PK, title, artist, year, description, created_at)`
- `photo(id BIGINT PK, album_id FK, s3_key, size_bytes, content_type, status, created_at, updated_at)`, index on `album_id`
- Sequences `album_id_seq`, `photo_id_seq` with `INCREMENT BY 1000` (block size for hi-lo).

### 4.3 Hi-lo ID allocator + batching
- `HiLoIdAllocator`: one `SELECT nextval(seq)` reserves a block of 1000 IDs; hands them out from an `AtomicLong`; fetches the next block under a lock when exhausted (pre-fetch when 10% remain). Safe across many tasks because blocks never overlap.
- Inserts use `JdbcTemplate.batchUpdate` with a short micro-batch (flush at 50 rows or 5 ms, whichever first) behind a flag; pgjdbc `reWriteBatchedInserts=true`.
- Flag `ids.mode=identity|hilo` and `insert.batching=on|off` for before/after tests.
- Measure round-trips with `pg_stat_statements` and a datasource-proxy counter metric.

### 4.4 HikariCP tuning
- Externalize all pool settings. Start with `maximumPoolSize = 10` per task, `minimumIdle = maximumPoolSize`, `connectionTimeout = 2s`, `maxLifetime` below RDS/idle limits, `leakDetectionThreshold` in dev.
- Total connections (tasks × pool size) must stay under RDS `max_connections` minus headroom — document the math in ARCHITECTURE.md.
- Expose Hikari metrics (active, pending, timeouts) via Micrometer → CloudWatch.

### 4.5 Sync/async routing
- Threshold `photos.sync-threshold-bytes` (default 1 MB, configurable). Decide from `Content-Length`; if missing, buffer up to the threshold then switch to streaming.
- Large uploads stream to `s3://<bucket>/staging/<photoId>` with the S3 multipart upload API (no full in-memory buffering), insert row `PENDING`, publish SQS message `{photoId, albumId, stagingKey}`, return 202.
- Worker: long-poll SQS, validate image, generate thumbnail, copy to `photos/<albumId>/<photoId>`, update row `COMPLETED`; on repeated failure → DLQ and `FAILED`. Idempotent (safe if a message is delivered twice). Visibility timeout > max processing time.
- Flag `photos.routing=sync-only|threshold` for the baseline comparison.

### 4.6 Resilience
- Timeouts on every outbound call (S3, SQS, DB). Retries with backoff for S3/SQS (SDK retry policy), none for non-idempotent DB writes.
- Graceful shutdown (`server.shutdown=graceful`, 20 s) so ECS deploys and chaos kills drain in-flight requests.
- Bulkhead: cap concurrent large uploads per task (semaphore) and return 503 + `Retry-After` when full instead of falling over.
- Structured JSON logs with request ID.

---

## 5. Milestones

### M0 — Scaffolding
Gradle multi-module (`api`, `worker`, `common`, `load-tests`), Spotless, Error Prone, CI on GitHub Actions running `./gradlew check`.
**Accept:** CI green; app starts with `./gradlew :api:bootRun`.

### M1 — Local environment
`docker-compose.yml` with Postgres and LocalStack (S3, SQS). Spring profile `local`.
**Accept:** `docker compose up` + bootRun connects to both; readiness is UP.

### M2 — Album CRUD
Flyway migrations, repositories, controllers, validation, error handling.
**Accept:** integration tests with Testcontainers Postgres cover all endpoints and error cases.

### M3 — Photo uploads (sync only)
Upload to S3, metadata row, presigned GET URL.
**Accept:** Testcontainers + LocalStack test uploads, fetches, and verifies the object in S3.

### M4 — Hi-lo allocator + batching + Hikari tuning
**Accept:**
- Concurrency test: 64 threads × 10,000 IDs across 3 allocator instances → no duplicates.
- Gatling insert-heavy run locally with flags off vs on; RESULTS.md shows DB round-trips per insert, throughput, and p99 for both.

### M5 — Sync/async routing + worker
**Accept:**
- Integration test: large file → 202 → worker completes → status COMPLETED, object at final key. Duplicate SQS message doesn't create duplicates. Poison message lands in DLQ.
- Gatling mixed-size run (`sync-only` vs `threshold`, same load): RESULTS.md records hot-path p99 for both and the % change.

### M6 — Containers
Multi-stage Dockerfiles (Eclipse Temurin JRE 21, non-root user, container-aware JVM flags like `-XX:MaxRAMPercentage=75`).
**Accept:** images build in CI; compose runs api + worker + deps end to end.

### M7 — Load test suite
Gatling simulations: `ReadHeavy`, `WriteHeavy`, `MixedUploads`, `Soak` (30 min). Parameterized base URL and rate.
**Accept:** all run locally against compose; reports saved; numbers in RESULTS.md (local, clearly labeled).

### M7b — Chaos benchmark harness (local)
**Build order: do this right after M3, before M4.** Build `chaos-bench/` per §6, local fault injectors first. Commit `rubric.yaml` in its own PR before any M4/M5 tuning, and record a baseline score with all performance flags off. Re-run after M4, M5, and M7 to show the score change.
**Accept:** `./gradlew :chaos-bench:run --args="--target=local --all"` runs every scenario against docker compose, produces `chaos-bench/reports/<timestamp>/report.md` + `report.json`, and the auditor passes. RESULTS.md has the baseline score and the score after M4/M5 flags are on.

### M8 — AWS infrastructure (Terraform)
Modules:
- **network:** VPC, 2 public + 2 private subnets across 2 AZs. Use S3 gateway endpoint and SQS/ECR/CloudWatch interface endpoints, or public-IP tasks — pick one and document cost tradeoff (NAT Gateway is expensive).
- **ecs:** cluster, `api` and `worker` services on Fargate, task definitions, IAM task roles with least privilege (only this bucket/queue), ALB + target group with health check on readiness path, autoscaling (`api`: ALB request count per target + CPU; `worker`: SQS `ApproximateNumberOfMessagesVisible`).
- **rds:** PostgreSQL in private subnets, parameter group with `pg_stat_statements`, SG allowing 5432 from tasks only, credentials in Secrets Manager.
- **s3_sqs:** bucket (block public access, lifecycle rule deleting `staging/` after 1 day), queue + DLQ (maxReceiveCount 5).
- **observability:** log groups, CloudWatch dashboard (ALB RPS, p99 target response time, 5xx, ECS CPU/mem, RDS CPU/connections, queue depth), alarms.
- Remote state in S3 with locking. AWS Budget alarm at $25.
**Accept:** `terraform plan` clean; after my approval, `apply` brings the stack up and the ALB URL passes a smoke test.

### M9 — CI/CD
`deploy.yml`: on merge to `main`, build, test, push images to ECR tagged with git SHA, update ECS services (rolling deploy, min healthy 100%), wait for stability. AWS auth via GitHub OIDC (no long-lived keys).
**Accept:** a merged PR deploys automatically with zero failed requests during a Gatling run in parallel.

### M10 — Scale and chaos on AWS
- Run M7 simulations against AWS, scaling `api` tasks up until 10K+ req/s is sustained for ≥ 10 minutes (or until a bottleneck is found — record it honestly, e.g. RDS CPU, connection limit, ALB).
- Run the full chaos benchmark (§6) with the AWS fault injectors.
**Accept:** RESULTS.md has throughput, p50/p99, error rate, task count/size, RDS class, cost per hour estimate, and the AWS chaos benchmark report (score + per-scenario breakdown + audit result). Then `terraform destroy` (or scale to zero).

### M11 — Docs
ARCHITECTURE.md (Mermaid diagrams for request flow, async pipeline, AWS topology), README quickstart, design decisions (why hi-lo, threshold choice, pool sizing math).
**Accept:** a fresh clone can run the full local stack and tests from README.

---

## 6. Chaos benchmark (`chaos-bench/`)

A Java (Gradle) module that drives load with Gatling, injects faults on a schedule, then audits data and scores the run. Same scenarios run locally and on AWS; only the fault injectors differ.

### 6.1 Components
- **Load driver:** Gatling simulation with the standard mix: 60% album reads, 15% album list, 15% album creates, 8% small photo uploads, 2% large photo uploads (sizes drawn from a fixed seed so runs are repeatable). Every request and response is logged (id, status, latency, returned IDs) for the auditor.
- **Fault injector interface** `Fault { start(); stop(); }` with two implementations:
  - *Local:* Toxiproxy (Testcontainers) placed between the app and Postgres, and between the app and LocalStack, for latency, bandwidth limits, and connection cuts; Docker API to kill/pause containers.
  - *AWS:* ECS `StopTask` (random api/worker tasks), RDS reboot (with failover if Multi-AZ is enabled), security-group rule swap or AWS FIS actions to cut network paths, SQS queue policy temporarily denying `SendMessage`.
- **Auditor** (runs after every scenario, against the DB, S3, and request log):
  - Every album that got a 201 is readable with the same data.
  - Every photo that got a 201 has its S3 object at the final key.
  - Every photo that got a 202 reaches COMPLETED or FAILED within 60 s after faults stop; none stuck in PENDING.
  - No duplicate photo rows or objects from SQS redelivery.
  - No objects outside `staging/` without a matching DB row (orphans).
  - Any audit failure = scenario scores 0 for fault tolerance, regardless of latency.
- **Scorer:** reads `rubric.yaml`, computes points per scenario, writes `report.md` / `report.json`.

### 6.2 Scenarios
| ID | Scenario | What "good" looks like |
|---|---|---|
| T1 | Throughput ramp: increase rate in steps until error rate > 0.1% or p99 > SLO | Highest stable step recorded as max sustainable RPS |
| L1 | Fixed-rate latency run (e.g. 70% of T1 max, 10 min) | p50/p99 per endpoint under SLO (reads p99 < 50 ms, small upload p99 < 300 ms locally; set AWS SLOs after first AWS run, before tuning) |
| F1 | Kill one api instance/task mid-load | Error spike < 1% and ≤ 5 s; ALB/compose routes around it |
| F2 | DB unavailable for 30 s | Fast 503s (no hung threads, Hikari timeouts fire), full recovery within 10 s of DB return |
| F3 | DB latency +200 ms for 60 s | No pool exhaustion cascade; reads degrade, don't fail |
| F4 | S3 latency/errors for 60 s | Small uploads fail fast with 503; reads unaffected |
| F5 | SQS unavailable for 60 s | Large uploads return 503 (or retry safely); no PENDING rows without a message |
| F6 | Kill worker mid-processing | Messages redelivered after visibility timeout; no duplicates; all reach a final state |
| F7 | 5× traffic spike for 30 s | Bulkhead sheds load with 503 + Retry-After instead of crashing; latency recovers after spike |
| F8 | Bad input flood: malformed JSON, missing fields, wrong content type, oversized files, unknown IDs | Always 4xx, never 5xx; service stays healthy |
| F9 | Slow clients: uploads trickled at 1 KB/s | Server timeouts reclaim threads; other traffic unaffected |

### 6.3 Rubric (`chaos-bench/rubric.yaml`)
- Points per category: **throughput** (T1, scaled against the 10K target on AWS and a local target set from the baseline), **latency** (L1, points per endpoint meeting SLO), **fault tolerance** (F1–F9, points for error-rate bound, recovery time bound, and passing audit).
- Thresholds are concrete numbers in the YAML, not judgment calls. The total is whatever the rubric adds up to; report as `score / total`.
- Freeze rules: see §0 "Chaos benchmark".

### 6.4 Running
`./gradlew :chaos-bench:run --args="--target=local|aws --scenario=F2"` or `--all`. AWS target reads the ALB URL and resource names from Terraform outputs. Each run tags reports with commit hash and flag settings.

## 7. Non-goals
Auth/multi-tenancy, image search, CDN, multi-region.

## 8. Definition of done
All milestones accepted, CI/CD green, every resume number backed by a before/after or AWS run in RESULTS.md, chaos benchmark baseline and final reports committed, infrastructure torn down or scaled to zero.
