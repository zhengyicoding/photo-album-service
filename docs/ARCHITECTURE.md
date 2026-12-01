# Architecture

Living document; diagrams and the full write-up land in M11. Design decisions are recorded here as they are made.

## Design decisions

### IDs: one sequence per table, sized for hi-lo (M2)
`album_id_seq` and `photo_id_seq` use `INCREMENT BY 1000`. With `ids.mode=hilo` (M4) one `nextval()` reserves the block `[v, v+999]` for a single api task, so N tasks never hand out the same ID. With `ids.mode=identity` (the baseline) the column default calls `nextval()` per insert, so IDs step by 1000 (1, 1001, 2001, …). That looks odd, but it lets both modes share one sequence with no overlap, so the flag can be flipped on a live database. A separate per-row sequence would need an offset scheme to avoid colliding with hi-lo blocks.

### Album deletion is restricted while photos exist (M2)
`photo.album_id` references `album(id)` without `ON DELETE CASCADE`. A cascading delete would remove photo rows but leave their S3 objects behind, which the chaos auditor counts as orphans. `DELETE /albums/{id}` returns `409 ALBUM_HAS_PHOTOS` instead.

### Pagination without totals (M2)
`GET /albums?page=&size=` uses `ORDER BY id LIMIT size+1 OFFSET page*size` and returns `hasNext`. It deliberately has no `COUNT(*)`: listing is 15% of the benchmark mix, and a count per list call would be the most expensive query on the read path.

### Sync upload ordering (M3)
`POST /albums/{id}/photos` works in this order:
1. `SELECT nextval('photo_id_seq') FROM album WHERE id = ?` reserves the photo id and checks the album exists, in one round trip. Unknown albums are rejected before any S3 traffic, which matters for the bad-input flood (F8).
2. Stream the bytes to `photos/<albumId>/<photoId>`.
3. Insert the row as `COMPLETED`.

S3 comes before the row, so a row never points at a missing object. If the insert fails, the object is deleted on a best-effort basis; anything left over is what the chaos auditor's orphan check exists to catch. The image format comes from the file's magic bytes, not the client's Content-Type.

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
To be written in M4 (tasks × pool size vs. RDS `max_connections`).
