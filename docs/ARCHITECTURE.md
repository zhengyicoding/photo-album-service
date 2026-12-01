# Architecture

Living document; diagrams and the full write-up land in M11. Design decisions are recorded here as they are made.

## Design decisions

### IDs: one sequence per table, sized for hi-lo (M2)
`album_id_seq` and `photo_id_seq` use `INCREMENT BY 1000`. With `ids.mode=hilo` (M4) one `nextval()` reserves the block `[v, v+999]` for a single api task, so N tasks never hand out the same ID. With `ids.mode=identity` (the baseline) the column default calls `nextval()` per insert, so IDs step by 1000 (1, 1001, 2001, …). That looks odd, but it lets both modes share one sequence with no overlap, so the flag can be flipped on a live database. A separate per-row sequence would need an offset scheme to avoid colliding with hi-lo blocks.

### Album deletion is restricted while photos exist (M2)
`photo.album_id` references `album(id)` without `ON DELETE CASCADE`. A cascading delete would remove photo rows but leave their S3 objects behind, which the chaos auditor counts as orphans. `DELETE /albums/{id}` returns `409 ALBUM_HAS_PHOTOS` instead.

### Pagination without totals (M2)
`GET /albums?page=&size=` uses `ORDER BY id LIMIT size+1 OFFSET page*size` and returns `hasNext`. It deliberately has no `COUNT(*)`: listing is 15% of the benchmark mix, and a count per list call would be the most expensive query on the read path.

### Errors
All errors are RFC 7807 `application/problem+json` with a stable `code` property (`VALIDATION_FAILED` with per-field `errors`, `MALFORMED_BODY`, `ALBUM_NOT_FOUND`, `ALBUM_HAS_PHOTOS`, `UNSUPPORTED_MEDIA_TYPE`, …). Parser messages and stack traces are never returned; unexpected errors are logged and return a generic 500.

### Health and readiness (M1)
Readiness checks only the DB. S3 and SQS have their own indicators (`/actuator/health/{s3,sqs}`) but are not part of readiness, so an S3 or SQS outage degrades uploads (fast 503s) instead of draining every task from the load balancer.

### Logging
JSON (ECS) logs by default (`LOG_FORMAT`, default `ecs`); the `local` profile uses plain text. `RequestIdFilter` puts `requestId` in the MDC (reusing a well-formed `X-Request-Id`, otherwise a UUID) and echoes it in the response.

## Connection pool sizing
To be written in M4 (tasks × pool size vs. RDS `max_connections`).
