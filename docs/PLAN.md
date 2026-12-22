# PLAN — Album Store rebuild

Living plan for the SPEC.md milestones. **Update the status table in every milestone PR**: set the status, add the PR link, and on merge fill in the acceptance date. Put noteworthy deviations, pins, and workarounds in Notes.

## Status

Status values: `Not started` · `In progress` · `In review` · `Accepted`

| Milestone | Status | PR | Accepted | Notes |
|---|---|---|---|---|
| M0 — Scaffolding | Accepted | [#1](https://github.com/zhengyicoding/photo-album-service/pull/1) | 2026-12-01 | Gradle 9.9.3, Spring Boot 4.1.3. google-java-format pinned to 1.36.0 because 1.37.0 throws `InvocationTargetException` under Spotless 8.12. |
| M1 — Local environment | Accepted | [#2](https://github.com/zhengyicoding/photo-album-service/pull/2) | 2026-12-01 | LocalStack pinned to 4.14: 2026.x images exit without `LOCALSTACK_AUTH_TOKEN`. Compose Postgres on host port 5433 to avoid a local Postgres on 5432. AWS SDK `apache-client` is deprecated in 2.59, so `apache5-client` is used. Hikari settings take milliseconds, not `2s`-style durations. |
| M2 — Album CRUD | Accepted | [#3](https://github.com/zhengyicoding/photo-album-service/pull/3) | 2026-12-01 | In identity mode, album IDs step by 1000 (1, 1001, …) because the sequences are sized for hi-lo blocks; see ARCHITECTURE.md. Deleting an album that has photos returns 409 (no cascade, so S3 objects are never orphaned). Lists return `hasNext` instead of a total count. `PhotoRepository` and domain move to M3, where they are first used. |
| M3 — Sync photo uploads | Accepted | [#4](https://github.com/zhengyicoding/photo-album-service/pull/4) | 2026-12-01 | The image format is detected from magic bytes (JPEG/PNG/GIF/WebP), not the declared Content-Type. Uploads are capped at 25 MB, all sync until M5. Sync uploads go staging → PENDING row → CopyObject → COMPLETED. A final-key object can only exist alongside a row, and every final-key object ends up with a COMPLETED row; the request never compensates, and `PendingUploadSweeper` resolves abandoned uploads to FAILED within 45 s (PENDING → EXPIRING → FAILED). This was added after M3 in [#7](https://github.com/zhengyicoding/photo-album-service/pull/7), replacing the original best-effort delete. Each upload costs 3 DB round trips and 3 S3 calls (a deliberate correctness cost, with no flag; M4 hi-lo removes one DB trip). S3 failures return 503 `STORAGE_UNAVAILABLE`, DB failures 503 `DATABASE_UNAVAILABLE`, and a lost race with the sweeper 503 `UPLOAD_EXPIRED`, all with `Retry-After: 1`. |
| M6a — Containers (minimal) | Accepted | [#5](https://github.com/zhengyicoding/photo-album-service/pull/5), [#6](https://github.com/zhengyicoding/photo-album-service/pull/6) | 2026-12-01 | Moved before M7b (needed for chaos F1). One `docker/Dockerfile` with `ARG MODULE` instead of separate api and worker files. nginx 1.30 `resolve` re-resolves replica IPs after restarts. Uploads are streamed (`proxy_request_buffering off`) like the ALB does, and requests are retried on another replica only when the first could not be reached. The worker image builds, but the worker joins compose in M5/M6b. Slow-client protection (F9) beyond Tomcat's 10 s connection timeout is designed in M7b. Compose `stop_grace_period: 30s` covers Spring's 20 s drain plus about 10 s of margin, and `docker/shutdown-drain-test.sh` shows an in-flight throttled upload completing during `docker compose stop`. Presigned URLs are signed for `album.aws.s3.public-endpoint` (`localhost:4566`, which the host can reach), while S3 calls go to `album.aws.endpoint` (`localstack:4566`). LocalStack signature validation is turned on (`S3_SKIP_SIGNATURE_VALIDATION=0`). See ARCHITECTURE.md "Presigned URLs". |
| Orphan-proof sync uploads | Accepted | [#7](https://github.com/zhengyicoding/photo-album-service/pull/7) | 2026-12-01 | Follow-up to M3, before the M7b rubric PR. |
| API cleanup | Accepted | [#8](https://github.com/zhengyicoding/photo-album-service/pull/8) | 2026-12-01 | Before the M7b rubric. FAILED photos no longer block album delete (deleted in the same transaction); strict JSON (no scalar coercion); nginx passes the client `X-Request-Id` through; a single status vocabulary (`PENDING`, no "PROCESSING"). Album delete vs. upload races are forced in `AlbumDeleteUploadRaceIntegrationTest`; only the `photo_album_id_fkey` violation is mapped (to 409 or 404), and other integrity errors surface. `docs/API.md` was added directly on `main` (a4a4b47). |
| M7b — Chaos benchmark + baseline | Accepted | Rubric v1 [#9](https://github.com/zhengyicoding/photo-album-service/pull/9), v1.1 [#11](https://github.com/zhengyicoding/photo-album-service/pull/11), harness [#12](https://github.com/zhengyicoding/photo-album-service/pull/12), harness fixes [#13](https://github.com/zhengyicoding/photo-album-service/pull/13) [#14](https://github.com/zhengyicoding/photo-album-service/pull/14) [#15](https://github.com/zhengyicoding/photo-album-service/pull/15) [#16](https://github.com/zhengyicoding/photo-album-service/pull/16), baseline [#17](https://github.com/zhengyicoding/photo-album-service/pull/17) | 2026-12-02 | Rubric frozen: v1 (#9), plus v1.1 machine-readable thresholds (#11, no value changed). F5/F6 are **N/A** under `photos.routing=sync-only` and excluded; every report shows the **core score out of 110** as well as the full score. Before the fill-once commit, only `--scenario=T1 --calibrate` (NOT SCORED) can run. The auditor waits at least 55 s after faults stop (45 s sweep bound + 10 s interval); PENDING and EXPIRING are allowed transiently, never at audit time. Local runs need a clean stack (`down -v`): LocalStack keeps no data across restarts while Postgres keeps its volume, and a pre-flight audit refuses to run otherwise. The baseline PR changes no code; harness bugs found during it are fixed in a separate PR, then the baseline reruns from T1. Audit failures at baseline are recorded in RESULTS.md as findings. Harness fixes found during the baseline: [#13](https://github.com/zhengyicoding/photo-album-service/pull/13) (median label of unscored runs), [#14](https://github.com/zhengyicoding/photo-album-service/pull/14) (duplicate attribution across runs), [#15](https://github.com/zhengyicoding/photo-album-service/pull/15) (run isolation: quiesce after every run; stack reset before each calibration run), and [#16](https://github.com/zhengyicoding/photo-album-service/pull/16) (tests independent of fill state). Fill-once `reference_rps` 140 / `target_rps` 280 from calibration `20261201T235040Z` (a381f3c). **Baseline: core 97.3 / 110** (report `20261202T012537Z`, commit a381f3c, all audits passed); findings (no request deadline, F2 slow 503s, F9, vacuous F7 shedding, T1 noise) in [RESULTS.md](RESULTS.md). |
| M4 — Hi-lo + batching + Hikari | In review | [#18](https://github.com/zhengyicoding/photo-album-service/pull/18), [#19](https://github.com/zhengyicoding/photo-album-service/pull/19) | | **Done:** `ids.mode=identity\|hilo` (default identity, baseline path unchanged). `HiLoIdAllocator` concurrency test: 64 threads × 10,000 ids × 3 allocators, 200 repetitions + 50 blocks-of-10 stress runs locally, 20 in `check`. Album check folded into the photo INSERT (FK): photo upload 3 → 2 DB round trips, but an unknown album's 404 comes after a full staging PUT (ARCHITECTURE.md "Hi-lo ids and the album check"). InsertHeavy identity vs hilo in RESULTS.md (upload 3.0000 → 2.0009 round trips, album 1.0000 → 1.0010). `insert.batching=on\|off` (default off, requires hilo): `BatchingInserter`, 50 rows / 5 ms, `reWriteBatchedInserts`, no explicit transaction (an autocommit batch is atomic, pinned by a test), per-row retry after an integrity error, and a non-integrity failure also fails the queued rows (fast 503s). `album.db.statements` datasource-proxy counter (a batch counts once); Hikari metrics covered by a test; pool-sizing formula in ARCHITECTURE.md (AWS numbers deferred to M8). InsertHeavy batching off vs on (hilo) at 120 and 240 req/s: batches average 1.0–1.1 rows, INSERT round trips −0.7% / −7.8%, and about +5 ms p50 per INSERT, so batching stays **off** by default. Chaos T1/L1/F3 with hilo + batching: 38.5 (L1 20, no stack-wide stalls), vs baseline 43.3, 2026-12-02 hilo 16.8, identity control 36.8. A first InsertHeavy attempt was discarded because the laptop slept mid-run, which is a lead for the 2026-12-02 hilo L1 stalls. **Left for later:** repeat the hilo/identity chaos pair with Hikari pending and Tomcat busy threads sampled during the runs and `pmset -g log` checked for the window, before enabling hilo anywhere. |
| M5 — Sync/async routing + worker | Not started | | | For chaos F5: add a second Toxiproxy proxy `sqs` with the same LocalStack upstream as `s3`, and give the app a separate SQS endpoint pointing at it, so S3 and SQS can be cut independently. `PendingUploadSweeper` currently treats every PENDING row as a sync upload; async rows must be excluded (marker column) or given their own timeout. The worker should reuse the staging → copy → conditional COMPLETED flow. |
| M6b — Containers (complete) | Not started | | | |
| M7 — Load test suite | Not started | | | |
| M8 — Terraform on AWS | Not started | | | Ask before `apply`. The task security group allows inbound only from the ALB security group; public IPs, no open ports. |
| M9 — CI/CD | Not started | | | Align ECS `stopTimeout`, ALB deregistration delay, and Spring shutdown timeout so rolling deploys drop zero requests. |
| M10 — Scale + chaos on AWS | Not started | | | Costs money; ask first. |
| M11 — Docs | Not started | | | |

---

## Approved plan: Album Store rebuild, milestone by milestone (per SPEC.md)

### Context
SPEC.md describes a horizontally scalable album and photo service on AWS. It must have measured performance claims and come with its own chaos benchmark. The current repo is an early learning project: a single Maven module on Spring Boot 4.1.1, JPA with `ddl-auto=update`, `User` and `Album` entities with String IDs, and a custom `ApiError` handler. Almost none of it matches the spec: no Gradle, no Flyway, no JdbcTemplate, no S3/SQS, no RFC 7807 errors, and a users table the spec doesn't have. We'll rebuild from scratch and reuse only ideas.

**Decisions made:**
- Stay on **Spring Boot 4.x**. Update SPEC.md's stack line to match.
- **Drop users.** Use the spec's `album` and `photo` model as written.
- Build tool is Gradle Kotlin DSL. Data access is JdbcTemplate, no JPA, because hi-lo and batching need direct SQL control.

**Order change from the spec (and why):** M0 → M1 → M2 → M3 → **M6a** → M7b → M4 → M5 → M6b → M7 → M8 → M9 → M10 → M11.
Chaos scenario F1 ("kill one api instance, traffic routes around it") needs containerized api replicas behind a local load balancer before the M7b baseline. So the container work in M6 is split: M6a comes before M7b, and the rest (M6b) comes later.

---

### M0 — Scaffolding (~1 day)
- Delete `pom.xml`, the `src/` tree, `requests.http`, and the `PROJECT_PROGRESS*.md` files. Optionally move the PROJECT_PROGRESS files to `docs/learning-notes/` instead.
- Gradle wrapper plus `settings.gradle.kts` with modules `common`, `api`, `worker`, `load-tests`, `chaos-bench`.
- `gradle/libs.versions.toml` version catalog: Boot 4.x, AWS SDK v2 BOM, Testcontainers BOM, Gatling, Flyway, datasource-proxy.
- Convention plugin in `build-logic/` (java-conventions): Java 21 toolchain, Spotless (google-java-format), Error Prone, JUnit 5. `check` depends on all of them.
- Package root `com.example.album`, with the subpackages `web/domain/persistence/storage/messaging/config` from spec §2.
- `.github/workflows/ci.yml` runs `./gradlew check` with Gradle caching. Docker is available on ubuntu runners, so Testcontainers works there.
- `CLAUDE.md` with the spec's rule lines. `.gitignore` for Gradle and Terraform.

**Accept:** CI green; `./gradlew :api:bootRun` starts (with a placeholder profile that doesn't need a DB).

### M1 — Local environment (~0.5 day)
- `docker/docker-compose.yml` with `postgres:16` (with `shared_preload_libraries=pg_stat_statements`) and `localstack/localstack` (S3, SQS). An init script creates the bucket, the queue, and a DLQ with redrive set to maxReceiveCount 5.
- `application-local.yml`: datasource, S3/SQS endpoint override, and the Hikari block with every setting externalized (spec §4.4).
- Actuator liveness and readiness probes, with the DB health indicator in the readiness group.

**Accept:** after `docker compose up` and bootRun, `/actuator/health/readiness` is UP. A small check confirms S3 and SQS are reachable.

### M2 — Album CRUD (~2 days)
- Flyway `V1__album_photo.sql`: the `album` and `photo` tables from §4.2, an index on `photo.album_id`, and `album_id_seq`/`photo_id_seq` with `INCREMENT BY 1000`. Under `ids.mode=identity` the IDs come from the sequence plus offset logic, so both modes share one schema. Note the decision in ARCHITECTURE.md.
- `common`: `Album`, `Photo`, `PhotoStatus` records, plus `AlbumRepository` and `PhotoRepository` on JdbcTemplate. Common is shared with the worker.
- `api/web`: `AlbumController` for POST, GET by id, GET with paging, PUT, DELETE. DTOs use Jakarta Validation.
- `ProblemDetail`-based `@RestControllerAdvice` (RFC 7807) for not-found, validation, malformed JSON, type mismatch, and wrong media type. Unknown errors return 500 with no stack trace leaked. This does the job of the old `GlobalExceptionHandler`.
- Request-ID filter (MDC) and JSON structured logging. Boot 4 has this built in (`logging.structured.format.console`).

**Accept:** Testcontainers Postgres integration tests cover every endpoint, including 400, 404, 415, and paging edges.

### M3 — Sync photo uploads (~2 days)
- `storage/S3PhotoStore`: PutObject plus an `S3Presigner` GET URL. Explicit API-call and attempt timeouts, and an SDK retry policy.
- `POST /albums/{id}/photos` (multipart `image`) uploads to `photos/<albumId>/<photoId>`, inserts a COMPLETED row, and returns 201 `{photoId, url}`.
- `GET /albums/{id}/photos/{photoId}` returns metadata plus a presigned URL.
- Ordering rule: upload to S3 first, then insert the row. On insert failure, delete the S3 object as best effort; the auditor's orphan check catches whatever is left.

**Accept:** a Testcontainers + LocalStack test uploads a photo, fetches its metadata, and checks the object bytes through S3 GetObject.

### M6a — Containers, minimal (~1 day, moved earlier)
- `docker/api.Dockerfile` and `docker/worker.Dockerfile`: multi-stage, Gradle build, then `eclipse-temurin:21-jre`, non-root user, `-XX:MaxRAMPercentage=75`, Boot layered jar.
- Compose profile `app`: 2 api replicas behind an **nginx** (or Traefik) load balancer with passive health checks, so F1 can kill one replica.
- Graceful shutdown (`server.shutdown=graceful`, 20 s timeout per phase) and server timeouts, since F9 depends on them. Compose `stop_grace_period: 30s`, proven by `docker/shutdown-drain-test.sh`.

### M7b — Chaos benchmark harness and frozen baseline (~4–5 days)
- `chaos-bench/` module with these pieces:
  - `LoadDriver`: Gatling with the §6.1 mix and a seeded size distribution. It logs every request (id, status, latency, returned IDs) as NDJSON.
  - `Fault` interface and the `local` implementations: `ToxiproxyFault` (Toxiproxy container between the app and Postgres, and between the app and LocalStack), and `DockerFault` (kill or pause a container via docker-java).
  - `Auditor`: checks the DB, S3, and the request log against the §6.1 invariants.
  - `Scorer`: reads `rubric.yaml` and writes `reports/<ts>/report.{md,json}` tagged with the commit hash and flag settings.
  - CLI: `--target=local|aws --scenario=X | --all`.
- Compose gets an override file that routes the api's DB and S3/SQS traffic through Toxiproxy.
- **PR #1: `rubric.yaml` only** (concrete thresholds for T1, L1, F1–F9) plus `RUBRIC_CHANGELOG.md`. Merge it before any tuning.
- Async scenarios (F5, F6) are **N/A** under `photos.routing=sync-only`: not run, excluded from the total. Reports show the core score out of 110 (F5/F6 excluded) as well as the full score.
- Run the baseline with every flag off and record the score in `docs/RESULTS.md`.

**Accept:** `./gradlew :chaos-bench:run --args="--target=local --all"` produces the reports, the auditor passes, and the baseline is in RESULTS.md.

### M4 — Hi-lo allocator, batching, Hikari (~3 days, plan mode)
- `persistence/HiLoIdAllocator`: one `nextval` per block of 1000. Current-block state lives in an `AtomicLong`, a `ReentrantLock` guards refills, and an async prefetch starts at 10% remaining. Flag `ids.mode=identity|hilo`.
- `persistence/BatchingInserter`: a queue plus a flusher that flushes at 50 rows or 5 ms. Callers block on a `CompletableFuture` so a 201 still means the row is durable. Writes go through `JdbcTemplate.batchUpdate`, with `reWriteBatchedInserts=true`. Flag `insert.batching=on|off`.
- datasource-proxy query-count Micrometer metric, `pg_stat_statements` snapshot script, Hikari metrics exposed, and the pool-sizing math written up.
- Tests: concurrency test with 64 threads × 10k IDs × 3 allocator instances sharing one DB, checking for duplicates. Also a batch-flush timing test.
- Gatling `InsertHeavy` run with flags off and then on, same profile, results in RESULTS.md (round-trips per insert, RPS, p99). Re-run chaos and record the score.

### M5 — Sync/async routing and worker (~4 days, plan mode)
- Routing on `photos.routing=sync-only|threshold` and `photos.sync-threshold-bytes` (default 1 MB). The decision uses Content-Length; if that's missing, buffer up to the threshold and then switch to streaming.
- Large path: S3 multipart streaming upload to `staging/<photoId>`. Use a streaming multipart parser so the whole file is never buffered. Then write a PENDING row, publish to SQS, and return 202 with a status URL. If the publish fails, mark the row FAILED, return 503, and keep the PENDING-without-message invariant intact.
- Bulkhead: a per-task semaphore on large uploads. When it's full, return 503 with `Retry-After`.
- `worker`: SQS long-poll listener (plain SDK loop or Spring Cloud AWS). For each message it validates the image, makes a thumbnail, copies to the final key, and runs a conditional update (`WHERE status='PENDING'`) so it's idempotent. Failures go to the DLQ after 5 receives, and a DLQ consumer marks the row FAILED. Visibility timeout is greater than the max processing time.
- Integration tests: happy path ending COMPLETED, duplicate message producing no duplicates, and a poison message landing in the DLQ with the row FAILED.
- Gatling `MixedUploads` with sync-only vs threshold, recording hot-path p99 and the % change in RESULTS.md. Re-run chaos.

### M6b — Containers, complete (~0.5 day)
- CI builds both images. Compose runs api, worker, and all dependencies end to end, with a smoke script.

### M7 — Load test suite (~2 days)
- `load-tests/`: `ReadHeavy`, `WriteHeavy`, `MixedUploads`, and `Soak` (30 min), with system properties for base URL and rate, and a seed-data helper.
- Run every simulation locally against compose. Save the reports and put the numbers in RESULTS.md labeled LOCAL. Re-run chaos.

### M8 — Terraform on AWS (~4 days, plan mode; ask before apply)
- `infra/terraform/bootstrap` holds the remote-state bucket with S3-native locking, plus modules `network`, `ecs`, `rds`, `s3_sqs`, `observability`, all wired in `envs/dev`.
- Network choice to recommend: **public-subnet tasks with public IPs and no NAT**, plus a free S3 gateway endpoint. This is the cheapest option; document the tradeoff against interface endpoints.
- The task security group allows inbound only from the ALB security group; public IPs, no open ports.
- `rds` with a `pg_stat_statements` parameter group and a Secrets Manager secret. `ecs` with least-privilege IAM roles, the ALB readiness health check, and autoscaling. `s3_sqs` with a staging lifecycle rule and the DLQ. `observability` with a dashboard and alarms. A $25 budget alarm.
- AWS chaos injectors: ECS `StopTask`, RDS reboot, SG rule swap, and an SQS deny policy.

**Accept:** `terraform plan` is clean. Apply only after your approval, then smoke-test the ALB URL.

### M9 — CI/CD (~1.5 days)
- GitHub OIDC role created in Terraform. `deploy.yml` builds and tests, pushes to ECR tagged with the SHA, renders the task definition, updates the services (min healthy 100%), and waits for stability.
- Align ECS `stopTimeout`, ALB deregistration delay, and Spring shutdown timeout so rolling deploys drop zero requests.

**Accept:** a merged PR deploys while a parallel Gatling run sees zero failed requests.

### M10 — Scale and chaos on AWS (~2–3 days; cost approval)
- Set the AWS SLOs in the rubric before any tuning, with a changelog entry. Scale out api tasks toward 10K req/s for at least 10 minutes and record the real bottleneck. Run the full AWS chaos benchmark and record everything in RESULTS.md, including cost per hour. Then run `terraform destroy`.

### M11 — Docs (~1 day)
- ARCHITECTURE.md with Mermaid diagrams for request flow, the async pipeline, and the AWS topology, plus the design decisions (hi-lo, threshold, pool math). A README quickstart, checked by a fresh-clone dry run.

---

### Verification (applies to every milestone)
- `./gradlew check` is green locally and in CI.
- The milestone's acceptance checks from SPEC.md pass.
- Any performance claim appears in RESULTS.md with the Gatling report path, commit, environment, and date, and has a before/after run behind a flag.
- Chaos score is re-recorded after M4, M5, and M7. The rubric is never loosened without a changelog entry.

### Critical files (new)
`settings.gradle.kts`, `build-logic/`, `gradle/libs.versions.toml`, `.github/workflows/{ci,deploy}.yml`, `docker/docker-compose.yml`, `api/src/main/resources/db/migration/V1__album_photo.sql`, `common/.../persistence/HiLoIdAllocator.java`, `api/.../web/ProblemDetailsAdvice.java`, `chaos-bench/rubric.yaml`, `infra/terraform/**`, `docs/{ARCHITECTURE,RESULTS}.md`.
