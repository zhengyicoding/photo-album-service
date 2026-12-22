# InsertHeavy 20261222T180913Z

- ids.mode: hilo; insert.batching: on; commit `76f0517f73f90a78a29998cec9556bdc223aa5e7` (0 dirty files); offered 240/s for 180 s
- album creates: 21647 rows, 20565 round trips = 0.9500 per create
- photo uploads: 21651 rows (21651 COMPLETED), 41441 round trips = 1.9140 per upload
- statement calls: {'photo_complete': 21651, 'album_insert': 20542, 'photo_insert': 19767, 'hilo_nextval': 46}; hi-lo blocks: album 23, photo 23
- client executions (album.db.statements, a batch counts once): {'select/batch=false': 120, 'insert/batch=true': 39937, 'update/batch=false': 21651}
- insert batches (album.insert.batch.size): {'album': {'batches': 20398, 'rows': 21647, 'rows_per_batch': 1.061}, 'photo': {'batches': 19539, 'rows': 21651, 'rows_per_batch': 1.108}}

Latency over 201 responses only (ms, nearest rank); ok/s = 201s / measured duration.

| request | n | 201 | not 201 | no response | p50 | p95 | p99 | max | ok/s |
|---|---|---|---|---|---|---|---|---|---|
| album_create | 21549 | 21547 | 2 | 0 | 7 | 15 | 133 | 465 | 119.71 |
| photo_upload | 21651 | 21651 | 0 | 0 | 14 | 119 | 441 | 785 | 120.28 |
| all | 43200 | 43198 | 2 | 0 | 12 | 48 | 349 | 785 | 239.99 |

Other statements in the window (not attributed to an operation):

- 21651 × `SELECT 1 FROM ONLY "public"."album" x WHERE "id" OPERATOR(pg_catalog.=) $1 FOR KEY SHARE OF x` (nested: the photo FK check inside the INSERT, not a round trip)
- 38 × `SELECT id, album_id, s3_key, size_bytes, content_type, status, created_at, updated_at FROM photo WHERE status = $2 ORDER`
- 38 × `SELECT id, album_id, s3_key, size_bytes, content_type, status, created_at, updated_at FROM photo WHERE status = $3 AND u`
- 1 × `SELECT (SELECT last_value FROM album_id_seq), (SELECT last_value FROM photo_id_seq), (SELECT count(*) FROM album), (SELE`
- 1 × `SELECT pg_stat_statements_reset()`
