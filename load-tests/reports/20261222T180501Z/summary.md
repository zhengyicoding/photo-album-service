# InsertHeavy 20261222T180501Z

- ids.mode: hilo; insert.batching: off; commit `76f0517f73f90a78a29998cec9556bdc223aa5e7` (0 dirty files); offered 240/s for 180 s
- album creates: 21649 rows, 21671 round trips = 1.0010 per create
- photo uploads: 21651 rows (21651 COMPLETED), 43324 round trips = 2.0010 per upload
- statement calls: {'photo_insert': 21651, 'photo_complete': 21651, 'album_insert': 21649, 'hilo_nextval': 44}; hi-lo blocks: album 22, photo 22
- client executions (album.db.statements, a batch counts once): {'select/batch=false': 116, 'insert/batch=false': 43300, 'update/batch=false': 22031}
- insert batches (album.insert.batch.size): none (batching off)

Latency over 201 responses only (ms, nearest rank); ok/s = 201s / measured duration.

| request | n | 201 | not 201 | no response | p50 | p95 | p99 | max | ok/s |
|---|---|---|---|---|---|---|---|---|---|
| album_create | 21549 | 21549 | 0 | 0 | 2 | 6 | 60 | 281 | 119.72 |
| photo_upload | 21651 | 21651 | 0 | 0 | 8 | 74 | 404 | 1050 | 120.28 |
| all | 43200 | 43200 | 0 | 0 | 6 | 31 | 259 | 1050 | 240.0 |

Other statements in the window (not attributed to an operation):

- 21651 × `SELECT 1 FROM ONLY "public"."album" x WHERE "id" OPERATOR(pg_catalog.=) $1 FOR KEY SHARE OF x` (nested: the photo FK check inside the INSERT, not a round trip)
- 380 × `UPDATE photo SET status = $2, updated_at = now() WHERE id = $1 AND status = $3`
- 36 × `SELECT id, album_id, s3_key, size_bytes, content_type, status, created_at, updated_at FROM photo WHERE status = $3 AND u`
- 36 × `SELECT id, album_id, s3_key, size_bytes, content_type, status, created_at, updated_at FROM photo WHERE status = $2 ORDER`
- 1 × `SELECT pg_stat_statements_reset()`
- 1 × `SELECT (SELECT last_value FROM album_id_seq), (SELECT last_value FROM photo_id_seq), (SELECT count(*) FROM album), (SELE`
