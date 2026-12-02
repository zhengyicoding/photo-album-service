# InsertHeavy 20261202T040457Z

- ids.mode: identity; commit `f98b7187a9f96a2ed9bc443edbb8a94bf7423295` (0 dirty files); offered 120/s for 180 s
- album creates: 10911 rows, 10911 round trips = 1.0000 per create
- photo uploads: 10789 rows (10789 COMPLETED), 32367 round trips = 3.0000 per upload
- statement calls: {'album_insert': 10911, 'photo_insert': 10789, 'photo_reserve': 10789, 'photo_complete': 10789}; hi-lo blocks: album 0, photo 0

Latency over 201 responses only (ms, nearest rank); ok/s = 201s / measured duration.

| request | n | 201 | not 201 | no response | p50 | p95 | p99 | max | ok/s |
|---|---|---|---|---|---|---|---|---|---|
| album_create | 10811 | 10811 | 0 | 0 | 1 | 3 | 4 | 90 | 60.06 |
| photo_upload | 10789 | 10789 | 0 | 0 | 7 | 11 | 18 | 194 | 59.94 |
| all | 21600 | 21600 | 0 | 0 | 5 | 10 | 14 | 194 | 120.0 |

Other statements in the window (not attributed to an operation):

- 10789 × `SELECT 1 FROM ONLY "public"."album" x WHERE "id" OPERATOR(pg_catalog.=) $1 FOR KEY SHARE OF x` (nested: the photo FK check inside the INSERT, not a round trip)
- 36 × `SELECT id, album_id, s3_key, size_bytes, content_type, status, created_at, updated_at FROM photo WHERE status = 'EXPIRIN`
- 36 × `SELECT id, album_id, s3_key, size_bytes, content_type, status, created_at, updated_at FROM photo WHERE status = 'PENDING`
- 1 × `SELECT pg_stat_statements_reset()`
- 1 × `SELECT (SELECT last_value FROM album_id_seq), (SELECT last_value FROM photo_id_seq), (SELECT count(*) FROM album), (SELE`
