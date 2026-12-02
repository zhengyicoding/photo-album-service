# Database schema

This document describes the PostgreSQL 16 schema **as implemented** on `main`. Sources: the Flyway migrations in `api/src/main/resources/db/migration/`, `AlbumRepository`, `PhotoRepository`, `ConstraintViolations`, `PhotoService`, `PendingUploadSweeper`, and their tests. Constraint and index definitions were checked against a live database migrated to V2. For the HTTP view of the same data see [API.md](API.md); for the reasoning behind the upload flow see [ARCHITECTURE.md](ARCHITECTURE.md). Differences from SPEC.md are [at the end](#differences-from-specmd).

> **Rule:** any PR that adds a migration or changes a photo status transition must update this file in the same PR (see CLAUDE.md).

## Contents
- [Migrations](#migrations)
- [Tables](#tables)
- [Photo status lifecycle](#photo-status-lifecycle)
- [Invariants](#invariants)
- [ID allocation](#id-allocation)
- [Constraints and indexes the code depends on](#constraints-and-indexes-the-code-depends-on)
- [Migration rules](#migration-rules)
- [Differences from SPEC.md](#differences-from-specmd)

---

## Migrations

| Version | File | What it does |
|---|---|---|
| V1 | `V1__album_photo.sql` | `album_id_seq` and `photo_id_seq` (`INCREMENT BY 1000`), the `album` and `photo` tables, and `photo_album_id_idx` |
| V2 | `V2__photo_expiring_status.sql` | Adds `EXPIRING` to `photo_status_check`; adds the partial index `photo_inflight_idx` |

The api runs Flyway on startup. There's no `ddl-auto`, and JPA isn't used.

---

## Tables

### `album`
| Column | Type | Null | Default | Meaning |
|---|---|---|---|---|
| `id` | `BIGINT` | no | `nextval('album_id_seq')` | Primary key. Taken from the default under `ids.mode=identity`, and supplied from a hi-lo block under `hilo` ([ID allocation](#id-allocation)). |
| `title` | `VARCHAR(200)` | no | | As sent by the client, not trimmed. The API rejects blank values. |
| `artist` | `VARCHAR(200)` | no | | As sent, not trimmed. |
| `year` | `INTEGER` | no | | The API enforces 1800–2100; the DB has no CHECK. |
| `description` | `VARCHAR(2000)` | yes | | Optional. A PUT without it stores `NULL`. |
| `created_at` | `TIMESTAMPTZ` | no | `now()` | Insert transaction's start time. Never updated, including by PUT. |

There's no `updated_at` on `album`, so PUTs aren't timestamped.

### `photo`
| Column | Type | Null | Default | Meaning |
|---|---|---|---|---|
| `id` | `BIGINT` | no | `nextval('photo_id_seq')` | Primary key. Always supplied explicitly by `PhotoService`: from `reserveIdForAlbum` (`identity`) or a hi-lo block (`hilo`). The default is never used. |
| `album_id` | `BIGINT` | no | | References `album(id)` (`photo_album_id_fkey`), with **no `ON DELETE CASCADE`**. |
| `s3_key` | `VARCHAR(512)` | no | | **Always the final key**, `photos/<albumId>/<photoId>`, from the moment the row is inserted. The object only exists there once the row is COMPLETED. The staging key `staging/<photoId>` is derived from `id` and isn't stored. |
| `size_bytes` | `BIGINT` | no | | Size of the uploaded file. CHECK `>= 0`; the API also rejects 0-byte files. |
| `content_type` | `VARCHAR(100)` | no | | **Detected** from magic bytes (`image/jpeg`, `image/png`, `image/gif`, `image/webp`), never the client's declared type. |
| `status` | `VARCHAR(16)` | no | | `PENDING`, `EXPIRING`, `COMPLETED` or `FAILED` (`photo_status_check`). See the [lifecycle](#photo-status-lifecycle). |
| `created_at` | `TIMESTAMPTZ` | no | `now()` | Time of the INSERT. |
| `updated_at` | `TIMESTAMPTZ` | no | `now()` | Set by the INSERT and by **every** status UPDATE (`updated_at = now()`). The sweeper's staleness clock is `updated_at`, not `created_at`. |

`now()` is the transaction's start time. Every status change is a single autocommit statement, so in practice it's the statement's time.

### Flyway's table
`flyway_schema_history` is owned by Flyway. Never edit it by hand.

---

## Photo status lifecycle

```mermaid
stateDiagram-v2
    [*] --> PENDING: request INSERT after staging PUT
    PENDING --> COMPLETED: request markCompleted after CopyObject (WHERE status = PENDING)
    PENDING --> EXPIRING: sweeper claimForExpiry, stale 30 s + fenced 5 s (WHERE status = PENDING)
    EXPIRING --> FAILED: sweeper markFailed after final object deleted (WHERE status = EXPIRING)
    COMPLETED --> [*]
    FAILED --> [*]: row deleted with its album
```

### Who sets each status
| Status | Set by | SQL | Meaning |
|---|---|---|---|
| `PENDING` | `PhotoService.upload` → `PhotoRepository.insert`, after the staging PUT | `INSERT … status='PENDING'` | The upload is in progress, or was abandoned after the row was written (the request failed or the process died). No final object yet, unless the copy ran and the COMPLETED update didn't. |
| `COMPLETED` | `PhotoService.upload` → `PhotoRepository.markCompleted`, after `CopyObject` succeeded | `UPDATE photo SET status='COMPLETED', updated_at=now() WHERE id=? AND status='PENDING' RETURNING …` | The object exists at `s3_key`. The 201 is sent only after this commits. **0 rows** means the sweeper claimed the row first, and the request answers `503 UPLOAD_EXPIRED`. |
| `EXPIRING` | `PendingUploadSweeper` → `PhotoRepository.claimForExpiry` | `UPDATE photo SET status='EXPIRING', updated_at=now() WHERE id=? AND status='PENDING'` | Claimed as abandoned. The final object is being deleted, or has been. The row can never go back to PENDING. |
| `FAILED` | `PendingUploadSweeper` → `PhotoRepository.markFailed`, after deleting the final object | `UPDATE photo SET status='FAILED', updated_at=now() WHERE id=? AND status='EXPIRING'` | Abandoned and cleaned up; there is no object. |

### Allowed transitions
Only these exist, and **every transition is a conditional UPDATE** on the expected current status:
- `PENDING → COMPLETED` (request) and `PENDING → EXPIRING` (sweeper) **race**. Both are conditional on `status='PENDING'`, and Postgres serializes them on the row lock, so exactly one wins:
  - If the request wins, the sweeper's claim matches 0 rows and it leaves the row alone.
  - If the sweeper wins, the request's update matches 0 rows and it returns 503.
- `EXPIRING → FAILED` only (sweeper).
- `COMPLETED` and `FAILED` are terminal. Nothing updates them.

**Row deletion.** Only `FAILED` rows are deleted, and only together with their album (`AlbumRepository.delete`, one transaction). There's no photo delete; COMPLETED rows are never deleted.

### The sweeper's order
`PendingUploadSweeper` runs on its own single-thread scheduler in every api replica, every 10 s:
1. **Retry:** `findExpiring` (`status='EXPIRING'`, any age): delete the final object, then `markFailed`.
2. **Fence:** `findStalePending` (`status='PENDING' AND updated_at < now() - 30 s`): delete `staging/<id>`. If S3 refuses, the row stays PENDING and isn't claimed.
3. **Resolve**, scheduled 5 s after the fence: `claimForExpiry`, then delete the final object (no lock or DB connection held), then `markFailed`.

If any step fails, the row stays PENDING or EXPIRING for the next cycle, never FAILED with an object.

### What `GET /albums/{id}/photos/{photoId}` returns
| Status | HTTP | `url` |
|---|---|---|
| `PENDING` | 200 | `null` |
| `EXPIRING` | 200 | `null` |
| `COMPLETED` | 200 | freshly presigned GET URL (15 min) |
| `FAILED` | 200 | `null` |

The lookup is `WHERE id = ? AND album_id = ?`, so a photo is never visible through another album (404).

### Effect on `DELETE /albums/{id}`
| Photo statuses in the album | Result |
|---|---|
| none, or only `FAILED` | album and `FAILED` rows deleted together, 204 |
| any `PENDING`, `EXPIRING` or `COMPLETED` | 409 `ALBUM_HAS_PHOTOS`; nothing deleted |

---

## Invariants

These are the invariants the chaos auditor checks (`chaos-bench/rubric.yaml`, `definitions.auditor`). The auditor runs only once load has stopped and drained, and at least 55 s after faults stop.

| # | Invariant | Can it be temporarily violated? | For how long |
|---|---|---|---|
| I1 | Every `COMPLETED` row has its object at `s3_key` | **No.** COMPLETED is set only after the copy succeeded, and nothing deletes a COMPLETED row's object. | — |
| I2 | Every object under `photos/` has a `COMPLETED` row with that `s3_key` (no orphans) | **Yes.** Between a successful copy and the COMPLETED commit, the object exists with a PENDING row. Also when a request fails or dies after its copy, and while an EXPIRING row's object is being deleted. | Normally milliseconds. After a failure or crash, **≤ 45 s** after the row's last update (30 s stale + ≤ 10 s interval + 5 s grace), once S3 and the DB are reachable. EXPIRING rows are retried every 10 s while S3 is down. |
| I3 | No row is `PENDING` or `EXPIRING` | **Yes**, for any in-flight upload, and for abandoned uploads until the sweeper resolves them | Same as I2: ≤ 45 s after the last update once dependencies are reachable. Outage time adds to it. |
| I4 | A `FAILED` row has no object | **No**, given the one assumption below: FAILED is set only after the final object was deleted | — |
| I5 | No photo row references a missing album | **No.** Enforced by `photo_album_id_fkey`. | — |
| I6 | Every album that got a 201 is stored exactly as sent | **No.** Single-statement INSERT/UPDATE with `RETURNING`. | — |
| I7 | No duplicate rows or objects for one upload request | **No** on the sync path: each request reserves its own id. Redelivery duplicates are an M5 concern. | — |

- **Not an invariant:** objects under `staging/` may exist without a row, for example after an upload lost a race with an album delete, or after a failed staging delete. The auditor ignores them. On AWS the bucket lifecycle rule (M8) deletes them after 1 day. **Locally, LocalStack has no lifecycle rule**, so they accumulate until the bucket is reset.
- **Assumption behind I2 and I4:** S3 finishes a CopyObject it has already accepted within the sweeper's 5 s grace. The fence (deleting the staging object) stops any later copy.

---

## ID allocation

`album.ids.mode` (`IDS_MODE`) selects one of two modes, `identity` (the default and the baseline) or `hilo` (M4). Both draw from the **same** sequences, and hi-lo blocks never overlap the values identity mode takes, so the flag can be flipped on a live database without collisions. That's why the sequences have `INCREMENT BY 1000`. No migration was needed for M4.

### `ids.mode=identity` (default)
- **Albums:** the INSERT omits `id`, so each album takes `nextval('album_id_seq')` inside the INSERT (no extra round trip). Because the sequence increments by 1000, ids go 1, 1001, 2001, … Each insert consumes a whole block.
- **Photos:** `PhotoRepository.reserveIdForAlbum` runs `SELECT nextval('photo_id_seq') FROM album WHERE id = ?`. One round trip both checks that the album exists and reserves the id. For an unknown album it returns nothing (consuming no id), so an unknown album is rejected before any S3 traffic. The id is needed before the S3 upload because it's part of both object keys.
- **Round trips per sync upload: 3** (reserve and check, INSERT, conditional UPDATE to COMPLETED).

### `ids.mode=hilo`
- `HiLoIdAllocator` (common), one per sequence per api replica:
  - One `nextval()` reserves the block `[v, v + increment)`. The increment is read from `pg_sequences` (1000).
  - Ids are handed out from an `AtomicLong`.
  - A lock guards the switch to the next block, which is prefetched asynchronously when 10% of the current block remains.
  - The first block is fetched on first use, not at startup.
- **Albums:** the INSERT supplies an explicit `id`. That's still **1 round trip**, the same as identity, plus one `nextval` per 1000 albums.
- **Photos: the album check is folded into the INSERT.** There is no separate check. `photo_album_id_fkey` is the check: a violation maps to `AlbumNotFoundException` (404), as for the delete race.
  - **Round trips per sync upload: 2** (INSERT, conditional UPDATE), plus one `nextval` per 1000 photos.
  - **Cost:** an upload to an unknown album now gets its 404 only after the whole file has been streamed to `staging/<photoId>`. `PhotoService` then deletes that staging object best effort, and the lifecycle rule catches any it misses. That's 1 DB round trip and 2 S3 calls for a bad request (see ARCHITECTURE.md).
  - A separate existence check before S3 would keep 3 round trips, so hi-lo would save nothing per upload.
- Visible effects:
  - Ids are consecutive within a block, but ids from different replicas interleave, so `ORDER BY id`, which the album list uses, no longer matches creation order.
  - A block that is prefetched and then abandoned (a failed prefetch, a restart) leaves a gap.

### In both modes
- IDs are unique across replicas because every block or value comes from the shared sequence.
- They're **not contiguous**, and a reserved id is consumed even if the upload later fails.
- `insert.batching` (micro-batched INSERTs) isn't implemented yet; see docs/PLAN.md.

---

## Constraints and indexes the code depends on

### Constraints
| Name | Definition | Depended on by |
|---|---|---|
| `album_pkey` | `PRIMARY KEY (id)` | Every album lookup; `FOR UPDATE` in delete |
| `photo_pkey` | `PRIMARY KEY (id)` | Photo lookups and every status UPDATE (`WHERE id = ?`) |
| `photo_album_id_fkey` | `FOREIGN KEY (album_id) REFERENCES album(id)`, no cascade | **Referenced by name in code:** `ConstraintViolations.PHOTO_ALBUM_FK`. `PhotoRepository.insert` maps exactly this violation (SQLSTATE 23503) to `AlbumNotFoundException` (404). `AlbumRepository.delete` maps it to `AlbumInUseException` (409). Any other integrity error surfaces as a 500. The FK check takes `FOR KEY SHARE` on the album row, which serializes uploads against album deletes. The name is pinned by `AlbumApiIntegrationTest.albumForeignKeyHasTheNameTheRepositoriesMatchOn`. |
| `photo_status_check` | `CHECK (status IN ('PENDING','EXPIRING','COMPLETED','FAILED'))` | Rejects unknown statuses. **Referenced by name in V2** (dropped and re-added), so renaming it breaks migration history. |
| `photo_size_bytes_check` | `CHECK (size_bytes >= 0)` | Defense in depth; the API already rejects empty files |

### Indexes
| Name | Definition | Serves |
|---|---|---|
| `album_pkey` | unique btree `(id)` | `findById`, `update`, `delete`: `SELECT id FROM album WHERE id = ? FOR UPDATE`, `DELETE FROM album WHERE id = ?`. Also `findPage` (`ORDER BY id LIMIT ? OFFSET ?`), the FK check on every photo INSERT, and `reserveIdForAlbum` (`… FROM album WHERE id = ?`) |
| `photo_pkey` | unique btree `(id)` | `markCompleted`, `claimForExpiry`, `markFailed` (`WHERE id = ? AND status = …`); duplicate-id protection on INSERT |
| `photo_album_id_idx` | btree `(album_id)` | `AlbumRepository.delete`: the blocking check `SELECT EXISTS (SELECT 1 FROM photo WHERE album_id = ? AND status <> 'FAILED')` and `DELETE FROM photo WHERE album_id = ? AND status = 'FAILED'`. Also the FK's `ON DELETE NO ACTION` check when an album row is deleted. `find` (`WHERE id = ? AND album_id = ?`) can use either this or `photo_pkey`; the planner picks. |
| `photo_inflight_idx` | btree `(updated_at) WHERE status IN ('PENDING','EXPIRING')`, **partial** | The sweeper: `findStalePending` (`WHERE status='PENDING' AND updated_at < now() - ? ORDER BY updated_at LIMIT ?`) and `findExpiring` (`WHERE status='EXPIRING' ORDER BY updated_at LIMIT ?`). Only in-flight rows are indexed, so the index stays tiny however many photos exist. |

The query plans for the sweeper queries and the delete check were verified with `EXPLAIN` against the migrated schema.

---

## Migration rules
1. **Forward-only and immutable.** Add `V<n>__<description>.sql` under `api/src/main/resources/db/migration/`. Never edit, rename or delete an applied migration: Flyway validates checksums at startup, so the api would refuse to start.
2. **Only the api migrates.** It runs Flyway on startup, and Flyway's lock makes concurrent replica startup safe. When the worker gets a datasource in M5, it must set `spring.flyway.enabled=false`.
3. **Compatible with the running version.** Rolling deploys (M9) run the old and new app side by side against the migrated schema, so use expand/contract:
   - add before use, remove after the last reader is gone
   - make new columns nullable or give them defaults
   - never rename in place
   - **Adding a status value** is a breaking change for old readers: `PhotoStatus.valueOf` throws on an unknown value. First deploy code that understands the value, then start writing it. V2 (`EXPIRING`) predates any deployed environment, so it didn't matter then.
4. **Don't rename names the code depends on:** `photo_album_id_fkey` (matched by name in Java) and `photo_status_check` (referenced by name in V2). Constraint and index names are part of the contract in this file.
5. **Large tables:** create indexes with `CREATE INDEX CONCURRENTLY` in a migration marked non-transactional (Flyway script config `executeInTransaction=false`), so writes aren't blocked. This doesn't matter yet; it will once there's data on RDS.
6. **Every migration is exercised:** each Testcontainers test context applies all migrations from scratch, and the compose database applies them incrementally.
7. **Update this file** in the same PR (CLAUDE.md rule), along with `docs/API.md` if the API's view changes.

---

## Differences from SPEC.md

| Area | SPEC.md (§4.2, §4.5) | Implemented |
|---|---|---|
| Photo statuses | `PENDING`, `COMPLETED`, `FAILED` | Adds `EXPIRING`, the sweeper's claimed-and-cleaning state, so a row never returns to PENDING after its object is deleted. |
| `photo.s3_key` | Not defined beyond the column name | Always the **final** key, even while PENDING. The staging key is derived (`staging/<id>`), not stored. |
| `photo.updated_at` | Listed | Updated by every status transition; it's the sweeper's staleness clock. |
| Sequences `INCREMENT BY 1000` | For the hi-lo block size | Same. Under the default `ids.mode=identity`, album ids step by 1000. |
| `ids.mode`, `insert.batching` | Specified (§4.3) | `ids.mode` is implemented (M4). `insert.batching` isn't yet. |
| Album delete | Not specified | No `ON DELETE CASCADE`. FAILED photo rows are deleted with the album; other statuses block with 409. |
| Constraints | Only PK, FK and the `album_id` index are implied | Also `photo_status_check`, `photo_size_bytes_check`, and the partial `photo_inflight_idx` for the sweeper. |
| Column types and lengths | Not specified | `VARCHAR(200)` title/artist, `VARCHAR(2000)` description, `VARCHAR(512)` `s3_key`, `VARCHAR(100)` `content_type`, `VARCHAR(16)` status, `TIMESTAMPTZ` timestamps. |
| `album.updated_at` | Not specified | Doesn't exist; PUTs aren't timestamped. |
| Staging cleanup | "lifecycle rule deleting `staging/` after 1 day" (M8, AWS) | Not present locally: LocalStack's bucket has no lifecycle rule, so staging leftovers accumulate in local runs. |
