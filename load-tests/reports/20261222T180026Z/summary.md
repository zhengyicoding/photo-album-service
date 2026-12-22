# InsertHeavy 20261222T180026Z

- ids.mode: hilo; insert.batching: on; commit `76f0517f73f90a78a29998cec9556bdc223aa5e7` (0 dirty files); offered 120/s for 180 s
- album creates: 10911 rows, 10875 round trips = 0.9967 per create
- photo uploads: 10789 rows (10789 COMPLETED), 21494 round trips = 1.9922 per upload
- statement calls: {'album_insert': 10865, 'photo_complete': 10789, 'photo_insert': 10695, 'hilo_nextval': 20}; hi-lo blocks: album 10, photo 10
- client executions (album.db.statements, a batch counts once): {'select/batch=false': 92, 'insert/batch=true': 21538, 'update/batch=false': 10789}
- insert batches (album.insert.batch.size): {'album': {'batches': 10857, 'rows': 10911, 'rows_per_batch': 1.005}, 'photo': {'batches': 10681, 'rows': 10789, 'rows_per_batch': 1.01}}

Latency over 201 responses only (ms, nearest rank); ok/s = 201s / measured duration.

| request | n | 201 | not 201 | no response | p50 | p95 | p99 | max | ok/s |
|---|---|---|---|---|---|---|---|---|---|
| album_create | 10811 | 10811 | 0 | 0 | 7 | 10 | 22 | 164 | 60.06 |
| photo_upload | 10789 | 10789 | 0 | 0 | 15 | 22 | 78 | 303 | 59.94 |
| all | 21600 | 21600 | 0 | 0 | 12 | 19 | 52 | 303 | 120.0 |

Other statements in the window (not attributed to an operation):

- 10789 × `SELECT 1 FROM ONLY "public"."album" x WHERE "id" OPERATOR(pg_catalog.=) $1 FOR KEY SHARE OF x` (nested: the photo FK check inside the INSERT, not a round trip)
- 38 × `SELECT id, album_id, s3_key, size_bytes, content_type, status, created_at, updated_at FROM photo WHERE status = $3 AND u`
- 38 × `SELECT id, album_id, s3_key, size_bytes, content_type, status, created_at, updated_at FROM photo WHERE status = $2 ORDER`
- 1 × `SELECT (SELECT last_value FROM album_id_seq), (SELECT last_value FROM photo_id_seq), (SELECT count(*) FROM album), (SELE`
- 1 × `SELECT pg_stat_statements_reset()`
