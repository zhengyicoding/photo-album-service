# InsertHeavy 20261222T175612Z

- ids.mode: hilo; insert.batching: off; commit `76f0517f73f90a78a29998cec9556bdc223aa5e7` (0 dirty files); offered 120/s for 180 s
- album creates: 10911 rows, 10922 round trips = 1.0010 per create
- photo uploads: 10789 rows (10789 COMPLETED), 21588 round trips = 2.0009 per upload
- statement calls: {'album_insert': 10911, 'photo_insert': 10789, 'photo_complete': 10789, 'hilo_nextval': 21}; hi-lo blocks: album 11, photo 10
- client executions (album.db.statements, a batch counts once): {'select/batch=false': 95, 'insert/batch=false': 21700, 'update/batch=false': 10789}
- insert batches (album.insert.batch.size): none (batching off)

Latency over 201 responses only (ms, nearest rank); ok/s = 201s / measured duration.

| request | n | 201 | not 201 | no response | p50 | p95 | p99 | max | ok/s |
|---|---|---|---|---|---|---|---|---|---|
| album_create | 10811 | 10811 | 0 | 0 | 2 | 5 | 9 | 159 | 60.06 |
| photo_upload | 10789 | 10789 | 0 | 0 | 10 | 18 | 45 | 290 | 59.94 |
| all | 21600 | 21600 | 0 | 0 | 7 | 15 | 29 | 290 | 120.0 |

Other statements in the window (not attributed to an operation):

- 10789 × `SELECT 1 FROM ONLY "public"."album" x WHERE "id" OPERATOR(pg_catalog.=) $1 FOR KEY SHARE OF x` (nested: the photo FK check inside the INSERT, not a round trip)
- 38 × `SELECT id, album_id, s3_key, size_bytes, content_type, status, created_at, updated_at FROM photo WHERE status = $3 AND u`
- 38 × `SELECT id, album_id, s3_key, size_bytes, content_type, status, created_at, updated_at FROM photo WHERE status = $2 ORDER`
- 1 × `SELECT (SELECT last_value FROM album_id_seq), (SELECT last_value FROM photo_id_seq), (SELECT count(*) FROM album), (SELE`
- 1 × `SELECT pg_stat_statements_reset()`
