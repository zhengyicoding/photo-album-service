# Architecture

Living document; diagrams and the full write-up land in M11. Design decisions are recorded here as they are made.

## Design decisions

### IDs: one sequence per table, sized for hi-lo (M2)
`album_id_seq` and `photo_id_seq` use `INCREMENT BY 1000`. With `ids.mode=hilo` (M4) one `nextval()` reserves the block `[v, v+999]` for a single api task, so N tasks never hand out the same ID. With `ids.mode=identity` (the baseline) the column default calls `nextval()` per insert, so IDs step by 1000 (1, 1001, 2001, …). That looks odd, but it lets both modes share one sequence with no overlap, so the flag can be flipped on a live database. A separate per-row sequence would need an offset scheme to avoid colliding with hi-lo blocks.

### Hi-lo ids and the album check (M4)
`ids.mode=hilo` (`IDS_MODE`, default `identity`) assigns album and photo ids in the app from `HiLoIdAllocator` blocks (docs/SCHEMA.md "ID allocation"). Under identity, the photo id reservation doubles as the album-existence check (`SELECT nextval('photo_id_seq') FROM album WHERE id = ?`). Hi-lo removes that query, so the check has to go somewhere else.

**Decision: fold the check into the INSERT.** The `photo_album_id_fkey` violation is the check, mapped to 404 exactly as for the delete race.

| Per sync upload | DB round trips | S3 calls | Unknown album |
|---|---|---|---|
| identity (baseline) | 3: reserve+check, INSERT, UPDATE | 3 | 404 after 1 round trip, no S3 traffic |
| hilo, check folded into the INSERT (chosen) | **2**: INSERT, UPDATE (+1 `nextval` per 1000 photos) | 3 | 404 after a full staging PUT, 1 round trip, then a best-effort staging DELETE |
| hilo with a separate check before S3 (rejected) | 3: check, INSERT, UPDATE | 3 | 404 after 1 round trip, no S3 traffic |

A separate check would make hi-lo save nothing per upload. That would leave only the album path, which is 1 round trip in both modes because identity's `nextval` runs inside the INSERT.

**Tradeoff:** under hilo, an upload to an unknown album streams the **full file** to `staging/<photoId>` before its 404. A bad request costs the client's upload bandwidth, our ingress, and an S3 PUT and DELETE (plus storage until the DELETE or the staging lifecycle rule). Chaos F8 sends such uploads.
- If that cost matters, a positive cache of known album ids could skip the check only for albums seen before. The FK still guarantees correctness, and unknown ids would always be checked before S3.
- That cache isn't built.

Measured round trips per operation are in docs/RESULTS.md (M4).

### Insert batching (M4)
`insert.batching=on` (`INSERT_BATCHING`, default `off`) sends album and photo INSERTs from concurrent requests to Postgres together, as one JDBC batch (`BatchingInserter`, SPEC §4.3). pgjdbc's `reWriteBatchedInserts=true` (always set) turns the batch into multi-row INSERTs, sent before a single Sync, so a whole batch is one client round trip.

- **Flush rule:** at `max-batch` rows (50) or `max-delay` (5 ms) after the batch's first row, whichever comes first. One flusher thread per table and replica collects rows, and up to `max-in-flight` (2) batches per table run at once.
- **Durability is unchanged:** the request thread blocks until its batch has committed, so a `201` still means the row is in the database. Batching adds up to `max-delay` of latency per INSERT and saves round trips (and connection hold time) only when requests arrive close together.
- **Requires `ids.mode=hilo`.** A batch returns no rows, so every value, including the id, must be known before the INSERT. Under `identity` the id would come from `RETURNING`, and multi-row `RETURNING` order isn't guaranteed. The app refuses to start with `batching=on` under `identity`.
- **No explicit transaction.** In autocommit mode Postgres runs everything before the Sync as one implicit transaction, so a batch (even one rewritten into 32 + 16 + 2 rows) is all-or-nothing without BEGIN/COMMIT round trips. `BatchingInserterTest.anAutocommitBatchIsAtomicAcrossRewrittenStatements` pins this.
- **One bad row fails only itself.** If a batch fails with an integrity error, every row in it is retried as its own INSERT and gets its own outcome. Under hilo the photo FK is the album check, so an upload to an unknown album must not take its batch-mates down with it (`album.insert.batch.fallback` counts these retries). A side effect: rows in a batch with a photo whose album is being deleted wait together on that album's row lock (see "Album deletion is restricted while photos exist").
- **Any other failure (connection, pool or query timeout) fails the batch and every row queued behind it,** with no retry. An outage then costs no extra load, and queued requests get their `503 DATABASE_UNAVAILABLE` after one pool timeout instead of several.
- **Bounded:** at most `queue-capacity` (1000) rows wait per table. A full queue rejects at once with `503 DATABASE_UNAVAILABLE` (`album.insert.batch.rejected`). A request waits at most `wait-timeout` (32 s = Hikari's 2 s connection timeout + pgjdbc's 30 s socket timeout, the worst case of a direct INSERT) and then gets `503 DATABASE_UNAVAILABLE`. As with a socket timeout on a direct INSERT, the outcome is then unknown: the batch may still commit. A late PENDING photo row is resolved by the sweeper like any other.
- **Shutdown:** the inserters close after Tomcat's graceful drain. They write every queued row first, so no accepted request loses its INSERT.
- **Connections:** batches take connections from the same Hikari pool as request threads, at most `max-in-flight` per table (4 per replica with the defaults). See "Connection pool sizing".

Measured round trips per insert, batching off vs. on: docs/RESULTS.md (M4).

### Album deletion is restricted while photos exist (M2)
`photo.album_id` references `album(id)` without `ON DELETE CASCADE`. A cascading delete would remove photo rows but leave their S3 objects behind, which the chaos auditor counts as orphans. `DELETE /albums/{id}` returns `409 ALBUM_HAS_PHOTOS` instead.

### Pagination without totals (M2)
`GET /albums?page=&size=` uses `ORDER BY id LIMIT size+1 OFFSET page*size` and returns `hasNext`. It deliberately has no `COUNT(*)`: listing is 15% of the benchmark mix, and a count per list call would be the most expensive query on the read path.

### Sync upload ordering: no orphans at the final key
**Guarantee.** An object reaches the final key `photos/<albumId>/<photoId>` only by CopyObject from `staging/<photoId>`, and only after the photo's row exists. Once every failure has been resolved, the objects under `photos/` are exactly the COMPLETED rows' keys, and no row is PENDING or EXPIRING. A row never gives a client a URL for a missing object: presigned URLs are built only for COMPLETED rows, and a row becomes COMPLETED only after its copy succeeds.

`POST /albums/{id}/photos` (`PhotoService.upload`) runs these steps:

| # | Step | Round trip |
|---|---|---|
| 0 | `SELECT nextval('photo_id_seq') FROM album WHERE id = ?`: reserve the id and check the album. Unknown albums are rejected before any S3 traffic (F8). | DB |
| 1 | PUT `staging/<photoId>`, streamed | S3 |
| 2 | INSERT the row as `PENDING` (`s3_key` = the final key) | DB |
| 3 | CopyObject staging → final key (server side; the bytes don't pass through the api) | S3 |
| 4 | `UPDATE … SET status='COMPLETED' WHERE id=? AND status='PENDING'`. **201 is returned only after this commits.** 0 rows means the sweeper already claimed the upload → 503 `UPLOAD_EXPIRED`. | DB |
| 5 | Delete `staging/<photoId>`, best effort | S3 |

**The request never compensates.** Once the row exists, a failed call has an unknown outcome: a timed-out copy may still land, and a timed-out UPDATE may have committed. Cleanup that guessed wrong could delete the object behind a COMPLETED row. Every abandoned upload is left to a single owner, the sweeper.

**`PendingUploadSweeper`** runs in every api task on its own single thread, so it never blocks a shared scheduler. Each cycle (every 10 s):
1. **Retry** EXPIRING rows left by an earlier cycle: delete the final object, then mark the row FAILED.
2. **Fence** PENDING rows not updated for 30 s by deleting `staging/<id>`. Final objects are created only by copying from staging, so no copy issued after the fence can create one. If S3 refuses the delete, the row stays PENDING and is not claimed.
3. **Resolve**, scheduled 5 s after the fence (a grace period so that any copy S3 had already accepted has finished):
   - `PENDING → EXPIRING`, conditional. This UPDATE and the request's step-4 UPDATE are serialized by the row lock, so exactly one wins.
   - Delete the final object, with no lock or DB connection held.
   - `EXPIRING → FAILED`.

EXPIRING exists so a row can never fall back to PENDING after its object is deleted. If the FAILED update fails, the row stays EXPIRING and the next cycle retries it. A stalled request's `WHERE status='PENDING'` can therefore never mark it COMPLETED with its object gone. Concurrent sweepers are safe: deletes are idempotent, and the transitions are conditional.

**Bounds and assumption.** A stuck row is resolved at most 30 + 10 + 5 = **45 s** after its last update, once S3 and the DB are reachable. The 30 s threshold only trades false failures (a live upload older than 30 s gets fenced and returns 503) against cleanup delay. Correctness rests on the fence and the grace period. The one assumption: S3 finishes a CopyObject it has accepted (≤ 25 MB, same bucket) within the 5 s grace.

**Failure at each step.** "Audit" means after the sweeper has run:

| Failure (exception or SIGKILL) | Left behind | Client gets | Resolved by | Audit |
|---|---|---|---|---|
| 0: id or album check | nothing | 503 `DATABASE_UNAVAILABLE` / 404 | none needed | pass |
| 1: staging PUT | maybe a staging object | 503 `STORAGE_UNAVAILABLE` | lifecycle rule; the auditor ignores `staging/` | pass |
| 2: INSERT (may have committed) | staging object, maybe a PENDING row | 503 `DATABASE_UNAVAILABLE` | sweeper → FAILED | pass |
| 3: copy (may have completed) | PENDING row, staging object, maybe a final object | 503 `STORAGE_UNAVAILABLE` | sweeper: fence, delete final, FAILED | pass |
| 4: UPDATE not committed | PENDING row, final and staging objects | 503 `DATABASE_UNAVAILABLE` | sweeper | pass |
| 4: UPDATE committed, response lost | COMPLETED row and final object | 503 (502 if killed) | none (the sweeper ignores COMPLETED) | pass: no orphan, and the client was promised nothing |
| 4: 0 rows (sweeper won) | EXPIRING/FAILED row, objects deleted | 503 `UPLOAD_EXPIRED` | sweeper | pass |
| 5: staging delete | COMPLETED row, final object, staging object | **201** | lifecycle rule | pass |
| Sweeper: FAILED update fails after the final delete | EXPIRING row, no final object | (the stalled request gets 503 `UPLOAD_EXPIRED`) | next cycle | pass |

`PhotoUploadFailureIntegrationTest` covers each row above against Postgres and LocalStack.

An upload that loses a race with an album delete gets 404: its INSERT fails on `photo_album_id_fkey`, which `PhotoRepository` maps and no other integrity error. It may leave `staging/<photoId>` behind; that's expected, since the auditor ignores `staging/` and the lifecycle rule removes it (forced in `AlbumDeleteUploadRaceIntegrationTest`).

**Cost: a deliberate correctness cost, with no flag.** A sync upload makes 3 S3 calls (PUT staging, COPY, DELETE staging) instead of 1, and 3 DB round trips (reserve, insert, update) instead of 2. This is the baseline that M4, M5 and the M7b rubric measure against. Under `ids.mode=hilo` (M4) the reserve round trip goes away (2 DB round trips); see "Hi-lo ids and the album check".

**Scope.** The sweeper treats every PENDING row as a sync upload. M5's async uploads must be excluded (a marker column) or given their own, much longer timeout.

The image format comes from the file's magic bytes, not the client's Content-Type.

Parts up to 1 MB stay in memory, and larger ones spool to a temp file. The body goes to S3 as a stream from there, never as one big array.

### Failing fast when dependencies are down
S3 errors (after SDK timeouts and retries) become `503 STORAGE_UNAVAILABLE`. DB connection failures, pool timeouts, and query timeouts become `503 DATABASE_UNAVAILABLE`. Both carry `Retry-After: 1`. This keeps overload and outages distinguishable from bugs (500) in load tests and chaos runs.

### Presigned URLs
A presigned GET URL is computed locally by `S3Presigner`, with no call to S3. The URL carries a SigV4 signature over the method, the object path, the expiry (15-minute TTL), and the **`Host` header**. A URL is therefore only valid at the exact host it was signed for. That's why the api uses two different S3 endpoints:

| Setting | Used by | docker compose (`--profile app`) | `bootRun` / Testcontainers | AWS |
|---|---|---|---|---|
| `album.aws.endpoint` (`ALBUM_AWS_ENDPOINT`) | `S3Client`: the api's own PutObject, DeleteObject, HeadBucket calls | `http://localstack:4566` (compose DNS name, reachable only inside the compose network) | `http://localhost:4566` / the container's mapped port | unset: the SDK's regional endpoint |
| `album.aws.s3.public-endpoint` (`ALBUM_AWS_S3_PUBLICENDPOINT`) | `S3Presigner`: the host signed into GET URLs that clients download from | `http://localhost:4566` (what the host machine can reach) | unset (falls back to `endpoint`, already client-reachable) | unset |

Inside compose, the api uploads to `localstack:4566`, but it signs download URLs for `localhost:4566`, because that's the address the client on the host will request. Both addresses reach the same LocalStack bucket. If the presigner used `localstack:4566`, the URL would fail to resolve on the host. Rewriting the host afterwards would break the signature and return 403.

LocalStack skips presigned-URL signature checks by default, so it would accept any URL. Compose and Testcontainers set `S3_SKIP_SIGNATURE_VALIDATION=0` to enforce them the way AWS does. With that on:
- a correctly signed URL returns 200
- a tampered signature returns 403
- the same URL fetched as `127.0.0.1:4566` or `localstack:4566` instead of `localhost:4566` returns 403

Path-style URLs (`host/bucket/key`) are used whenever an endpoint override is set, because LocalStack doesn't serve virtual-hosted buckets on `localhost`.

**On AWS this changes** (M8):
- **Endpoints:** neither override is set. `S3Client` and `S3Presigner` both use the SDK's regional endpoint, and URLs are virtual-hosted (`https://<bucket>.s3.<region>.amazonaws.com/<key>?X-Amz-...`). The api reaches S3 privately through the VPC gateway endpoint, while clients download over the public internet. Both resolve to the same S3 hostname, so one signature works for both.
- **Credentials:** they come from the ECS task role and are temporary, so URLs include `X-Amz-Security-Token`. A URL stops working when the TTL or the role session expires, whichever comes first. The SDK refreshes the session a few minutes before expiry, so a URL minted just before a refresh can live slightly less than 15 minutes.
- **Access:** the bucket blocks all public access. Downloads work only because the URL is signed by a principal that has `s3:GetObject` on `photos/*`. The task role's least-privilege policy must include it.
- **A CDN in front would change this again.** CloudFront signed URLs are a different scheme, but CDNs are a non-goal (SPEC §7).

### Containers and local load balancing (M6a)
One multi-stage `docker/Dockerfile` (`--build-arg MODULE=api|worker`):
- The build stage runs on the Temurin 21 JDK; the runtime is the Temurin 21 JRE.
- Boot's layered jar puts dependencies in their own layers, so a code change ships only the application layer.
- The process runs as non-root UID 10001, with `-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError`.

`docker compose --profile app` runs two api replicas behind nginx, the local stand-in for the ALB:
- Health checks are passive: `max_fails=1 fail_timeout=5s`.
- A request moves to the other replica only when the first can't be reached (`error timeout`). It never moves on a 503, which is the app's deliberate "dependency down" answer.
- POSTs are never retried once any bytes have been sent.
- Request bodies stream straight through (`proxy_request_buffering off`), matching the ALB rather than hiding slow clients behind an nginx buffer.

**Shutdown timing.** On SIGTERM, Spring runs its shutdown phases in order. These are the four phases observed with lifecycle TRACE logging:
1. `webServerGracefulShutdown`: stops accepting connections, then waits for in-flight requests, bounded by `spring.lifecycle.timeout-per-shutdown-phase: 20s`. This is the only phase that waits on requests.
2. `webServerStartStop`: stops Tomcat.
3. `applicationTaskExecutor`: stops the task executor.
4. `springBootLoggingLifecycle`: stops logging.

After the phases, the context closes Hikari and the SDK clients. Phases 2–4 and the context close take milliseconds (an idle stop took 0.2 s in total), so the worst case is about 20 s plus 1 s. Compose sets `stop_grace_period: 30s`, which leaves about 10 s of margin before Docker sends SIGKILL.

`docker/shutdown-drain-test.sh` proves it. A ~1.5 MB upload throttled to 150 KB/s goes straight to `api-1`. `docker compose stop api-1` is issued 3 s into the upload and blocks about 7 s until the upload finishes with **201**. The photo is then COMPLETED with the right size. As a negative control, `STOP_TIMEOUT=2` makes Docker SIGKILL mid-upload, and the script fails.

In an informal local probe at about 850 req/s, a graceful stop of one replica produced 0 errors. A SIGKILL produced 2 errors, both in-flight requests that got a 502. The real numbers will come from chaos scenario F1 in M7b.

### Errors
All errors are RFC 7807 `application/problem+json` with a stable `code` property (`VALIDATION_FAILED` with per-field `errors`, `MALFORMED_BODY`, `ALBUM_NOT_FOUND`, `ALBUM_HAS_PHOTOS`, `UNSUPPORTED_MEDIA_TYPE`, …). Parser messages and stack traces are never returned; unexpected errors are logged and return a generic 500.

### Health and readiness (M1)
Readiness checks only the DB. S3 and SQS have their own indicators (`/actuator/health/{s3,sqs}`) but are not part of readiness, so an S3 or SQS outage degrades uploads (fast 503s) instead of draining every task from the load balancer.

### Logging
JSON (ECS) logs by default (`LOG_FORMAT`, default `ecs`); the `local` profile uses plain text. `RequestIdFilter` puts `requestId` in the MDC (reusing a well-formed `X-Request-Id`, otherwise a UUID) and echoes it in the response.

## Connection pool sizing
Every api replica has one Hikari pool. All settings are externalized (`DB_POOL_*`, application.yml); the defaults follow SPEC §4.4: `maximum-pool-size` 10, `minimum-idle` = max (a fixed-size pool, no ramp-up under a burst), `connection-timeout` 2 s (a request fails fast with `503 DATABASE_UNAVAILABLE` instead of queuing behind a stuck pool), and `max-lifetime` 25 min, below RDS, NAT and LB idle limits. Leak detection is off by default (`DB_POOL_LEAK_DETECTION_THRESHOLD_MS`; set it in dev). Pool metrics are exposed as `hikaricp.connections.{active,idle,pending,timeout}` (`/actuator/metrics`), and client round trips as `album.db.statements`.

**Who uses a replica's pool:** request threads (Tomcat allows up to 200, so the pool, not Tomcat, bounds DB concurrency); with `insert.batching=on`, up to `max-in-flight` × 2 tables = 4 batch writers; the `PendingUploadSweeper` (one thread); and health checks.

**The budget:** every pool's maximum must fit under the server's limit at the worst moment, not the average one:

```
(max api tasks during a deploy) × DB_POOL_MAX_SIZE
  + (worker tasks × worker pool size)              # M5
  + admin headroom (migrations, psql, monitoring, the chaos auditor)
  ≤ max_connections − superuser_reserved_connections
```

- **During a rolling deploy** ECS starts new tasks before stopping old ones (minimum healthy 100%), so the task count can briefly reach twice the desired count. With autoscaling, use the maximum task count, doubled.
- **Local (compose):** 2 replicas × 10 = 20 connections, against `max_connections=200` set in docker-compose.yml (Postgres reserves 3 of them for superusers by default). There is room for the load-test and chaos-bench tooling.
- **AWS (M8):** RDS sets `max_connections` from instance memory by default, so the instance class decides the budget. M8 records the value (`SHOW max_connections`) and the task maximum next to this formula. No number is claimed here before that.

**Why 10 per replica.** By Little's law, the connections busy on average = statement rate × time each statement holds a connection. A replica therefore saturates its pool at 10 ÷ (statement time) statements per second. At sub-millisecond statements that's far above the load the local stack sees. The pool is sized for when statements slow down instead: with +200 ms of DB latency (chaos F3), a connection completes about 5 statements per second, so 10 connections carry about 50 per second per replica. Beyond that, requests wait up to `connection-timeout` and then fail fast. Batching (`insert.batching=on`) lowers that rate for INSERTs, because one connection holds a whole batch. A bigger pool wouldn't help an overloaded database. It would only move the queue from Hikari, where it is bounded and observable, into Postgres.
