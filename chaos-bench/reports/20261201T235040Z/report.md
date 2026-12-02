# Chaos benchmark report 20261201T235040Z

> **NOT SCORED** (NOT SCORED: calibrate). These numbers verify the harness; they are not a benchmark result.

| | |
|---|---|
| Mode | **NOT SCORED** (NOT SCORED: calibrate) |
| Target | local |
| Commit | `2fe5253e433f249d0cdbf12ee5eebd161e0df1b9` |
| Rubric | v1.1 |
| Flags | {insert.batching=off (M4 flag not implemented yet), ids.mode=identity (M4 flag not implemented yet), photos.routing=sync-only (routing flag not implemented yet)} |
| Environment | local docker compose: 2 api replicas (768 MB, 1 CPU) behind nginx, Postgres 16, LocalStack 4.14, Toxiproxy 2.13 |
| Started / finished | 2026-12-01T23:50:40.445199Z / 2026-12-02T00:23:18.415771Z |

## Score

- **Core score:** 0 / 110 (0.0%) (not scored)
- **Full score:** 0 / 110 (0.0%) (not scored)

| Scenario | Status | Points | Runs | Gate |
|---|---|---|---|---|
| T1 | NOT SCORED | 0 / 20 | 3 |  |

## T1

**Run 0:** not scored, T1 = 232.8 rps

| Step rps | Passed | Measured vs threshold |
|---|---|---|
| 25 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 17 ms < 50 ms; ✓ latency 87 ms < 300 ms; ✓ achieved_rate_ratio 100.000% ≥ 95.000% |
| 31.3 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 18 ms < 50 ms; ✓ latency 70 ms < 300 ms; ✓ achieved_rate_ratio 99.982% ≥ 95.000% |
| 39.1 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 13 ms < 50 ms; ✓ latency 228 ms < 300 ms; ✓ achieved_rate_ratio 100.017% ≥ 95.000% |
| 48.8 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 12 ms < 50 ms; ✓ latency 114 ms < 300 ms; ✓ achieved_rate_ratio 99.984% ≥ 95.000% |
| 61.0 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 12 ms < 50 ms; ✓ latency 94 ms < 300 ms; ✓ achieved_rate_ratio 99.971% ≥ 95.000% |
| 76.3 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 11 ms < 50 ms; ✓ latency 133 ms < 300 ms; ✓ achieved_rate_ratio 99.969% ≥ 95.000% |
| 95.4 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 19 ms < 50 ms; ✓ latency 190 ms < 300 ms; ✓ achieved_rate_ratio 99.985% ≥ 95.000% |
| 119.2 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 19 ms < 50 ms; ✓ latency 115 ms < 300 ms; ✓ achieved_rate_ratio 99.992% ≥ 95.000% |
| 149.0 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 16 ms < 50 ms; ✓ latency 263 ms < 300 ms; ✓ achieved_rate_ratio 99.993% ≥ 95.000% |
| 186.3 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 18 ms < 50 ms; ✓ latency 259 ms < 300 ms; ✓ achieved_rate_ratio 100.004% ≥ 95.000% |
| 232.8 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 43 ms < 50 ms; ✓ latency 226 ms < 300 ms; ✓ achieved_rate_ratio 100.006% ≥ 95.000% |
| 291.0 | **no** | ✓ error_rate 0.000% ≤ 0.100%; ✗ latency 325 ms < 50 ms; ✗ latency 548 ms < 300 ms; ✓ achieved_rate_ratio 99.994% ≥ 95.000% |

**Run 1 (median):** not scored, T1 = 149.0 rps

| Step rps | Passed | Measured vs threshold |
|---|---|---|
| 25 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 13 ms < 50 ms; ✓ latency 147 ms < 300 ms; ✓ achieved_rate_ratio 100.000% ≥ 95.000% |
| 31.3 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 14 ms < 50 ms; ✓ latency 61 ms < 300 ms; ✓ achieved_rate_ratio 99.982% ≥ 95.000% |
| 39.1 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 13 ms < 50 ms; ✓ latency 138 ms < 300 ms; ✓ achieved_rate_ratio 100.017% ≥ 95.000% |
| 48.8 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 14 ms < 50 ms; ✓ latency 161 ms < 300 ms; ✓ achieved_rate_ratio 99.984% ≥ 95.000% |
| 61.0 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 28 ms < 50 ms; ✓ latency 284 ms < 300 ms; ✓ achieved_rate_ratio 99.971% ≥ 95.000% |
| 76.3 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 7 ms < 50 ms; ✓ latency 120 ms < 300 ms; ✓ achieved_rate_ratio 99.969% ≥ 95.000% |
| 95.4 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 7 ms < 50 ms; ✓ latency 55 ms < 300 ms; ✓ achieved_rate_ratio 99.985% ≥ 95.000% |
| 119.2 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 6 ms < 50 ms; ✓ latency 78 ms < 300 ms; ✓ achieved_rate_ratio 99.992% ≥ 95.000% |
| 149.0 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 16 ms < 50 ms; ✓ latency 223 ms < 300 ms; ✓ achieved_rate_ratio 99.993% ≥ 95.000% |
| 186.3 | **no** | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 17 ms < 50 ms; ✗ latency 344 ms < 300 ms; ✓ achieved_rate_ratio 100.004% ≥ 95.000% |

**Run 2:** not scored, T1 = 95.4 rps

| Step rps | Passed | Measured vs threshold |
|---|---|---|
| 25 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 12 ms < 50 ms; ✓ latency 137 ms < 300 ms; ✓ achieved_rate_ratio 100.000% ≥ 95.000% |
| 31.3 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 14 ms < 50 ms; ✓ latency 91 ms < 300 ms; ✓ achieved_rate_ratio 99.982% ≥ 95.000% |
| 39.1 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 18 ms < 50 ms; ✓ latency 221 ms < 300 ms; ✓ achieved_rate_ratio 100.017% ≥ 95.000% |
| 48.8 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 15 ms < 50 ms; ✓ latency 140 ms < 300 ms; ✓ achieved_rate_ratio 99.984% ≥ 95.000% |
| 61.0 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 10 ms < 50 ms; ✓ latency 82 ms < 300 ms; ✓ achieved_rate_ratio 99.971% ≥ 95.000% |
| 76.3 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 13 ms < 50 ms; ✓ latency 198 ms < 300 ms; ✓ achieved_rate_ratio 99.940% ≥ 95.000% |
| 95.4 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 19 ms < 50 ms; ✓ latency 107 ms < 300 ms; ✓ achieved_rate_ratio 99.985% ≥ 95.000% |
| 119.2 | **no** | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 39 ms < 50 ms; ✗ latency 352 ms < 300 ms; ✓ achieved_rate_ratio 100.010% ≥ 95.000% |

Audit, run 0: passed

- ✓ albums_readable: 13243 created albums read back
- ✓ completed_uploads_stored: 8232 uploads that got 201
- ✓ accepted_uploads_final: 0 uploads that got 202
- ✓ nothing_in_flight: no PENDING or EXPIRING rows
- ✓ final_keys_match_completed: 8232 objects under photos/, 8232 COMPLETED rows
- ✓ no_duplicates: 8232 upload requests this invocation, 8232 rows created, 0 unclaimed ≤ 0 uploads without a photo id
- ✓ rows_reference_albums: photo rows without album: 0

Health, run 0: before ready in 243 ms {lb=200, api-2=200, api-1=200}, after ready in 310 ms {lb=200, api-2=200, api-1=200}

Quiesce, run 0: quiesced in 0.6 s (1 polls)

Note, run 0: stack reset before this run (down -v, up), reseeded 1000 albums

Latency, step_0_25.0rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1125 | 0 | 5 | 42 | 136 | 242 |
| album_get | 644 | 0 | 4 | 12 | 18 | 63 |
| album_list | 174 | 0 | 5 | 14 | 16 | 24 |
| album_create | 188 | 0 | 6 | 17 | 63 | 103 |
| small_upload | 94 | 0 | 35 | 60 | 87 | 87 |
| large_upload | 25 | 0 | 131 | 194 | 242 | 242 |

Latency, step_1_31.25rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1406 | 0 | 4 | 41 | 152 | 276 |
| album_get | 804 | 0 | 3 | 10 | 16 | 117 |
| album_list | 210 | 0 | 4 | 11 | 29 | 115 |
| album_create | 240 | 0 | 4 | 12 | 19 | 164 |
| small_upload | 121 | 0 | 34 | 53 | 70 | 85 |
| large_upload | 31 | 0 | 148 | 247 | 276 | 276 |

Latency, step_2_39.06rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1758 | 0 | 3 | 35 | 145 | 296 |
| album_get | 1030 | 0 | 2 | 8 | 13 | 27 |
| album_list | 258 | 0 | 3 | 9 | 12 | 16 |
| album_create | 279 | 0 | 3 | 10 | 25 | 64 |
| small_upload | 154 | 0 | 29 | 56 | 228 | 256 |
| large_upload | 37 | 0 | 122 | 244 | 296 | 296 |

Latency, step_3_48.83rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 2197 | 0 | 2 | 33 | 129 | 279 |
| album_get | 1319 | 0 | 2 | 7 | 11 | 117 |
| album_list | 323 | 0 | 2 | 7 | 12 | 33 |
| album_create | 333 | 0 | 3 | 11 | 66 | 136 |
| small_upload | 175 | 0 | 28 | 55 | 114 | 192 |
| large_upload | 47 | 0 | 114 | 227 | 279 | 279 |

Latency, step_4_61.04rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 2746 | 0 | 2 | 29 | 121 | 331 |
| album_get | 1654 | 0 | 2 | 6 | 13 | 51 |
| album_list | 403 | 0 | 2 | 5 | 11 | 39 |
| album_create | 414 | 0 | 2 | 9 | 29 | 134 |
| small_upload | 217 | 0 | 24 | 52 | 94 | 244 |
| large_upload | 58 | 0 | 97 | 234 | 331 | 331 |

Latency, step_5_76.29rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 3432 | 0 | 2 | 28 | 120 | 377 |
| album_get | 2060 | 0 | 1 | 5 | 10 | 44 |
| album_list | 509 | 0 | 2 | 6 | 14 | 73 |
| album_create | 525 | 0 | 2 | 9 | 24 | 190 |
| small_upload | 272 | 0 | 25 | 52 | 133 | 377 |
| large_upload | 66 | 0 | 107 | 272 | 326 | 326 |

Latency, step_6_95.37rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 4291 | 0 | 1 | 29 | 147 | 469 |
| album_get | 2597 | 0 | 1 | 5 | 15 | 201 |
| album_list | 627 | 0 | 1 | 6 | 41 | 177 |
| album_create | 659 | 0 | 2 | 7 | 142 | 216 |
| small_upload | 327 | 0 | 23 | 47 | 190 | 322 |
| large_upload | 81 | 0 | 114 | 280 | 469 | 469 |

Latency, step_7_119.21rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 5364 | 0 | 1 | 27 | 137 | 570 |
| album_get | 3266 | 0 | 1 | 3 | 19 | 86 |
| album_list | 782 | 0 | 1 | 4 | 21 | 204 |
| album_create | 790 | 0 | 2 | 8 | 161 | 347 |
| small_upload | 421 | 0 | 21 | 50 | 115 | 241 |
| large_upload | 105 | 0 | 118 | 252 | 467 | 570 |

Latency, step_8_149.01rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 6705 | 0 | 1 | 28 | 179 | 517 |
| album_get | 4073 | 0 | 1 | 3 | 16 | 316 |
| album_list | 981 | 0 | 1 | 4 | 17 | 239 |
| album_create | 984 | 0 | 1 | 5 | 140 | 415 |
| small_upload | 530 | 0 | 22 | 54 | 263 | 459 |
| large_upload | 137 | 0 | 132 | 369 | 477 | 517 |

Latency, step_9_186.26rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 8382 | 0 | 1 | 28 | 159 | 906 |
| album_get | 5029 | 0 | 1 | 3 | 17 | 213 |
| album_list | 1255 | 0 | 1 | 4 | 21 | 81 |
| album_create | 1244 | 0 | 1 | 9 | 177 | 319 |
| small_upload | 680 | 0 | 21 | 58 | 259 | 473 |
| large_upload | 174 | 0 | 118 | 525 | 745 | 906 |

Latency, step_10_232.83rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 10478 | 0 | 1 | 35 | 177 | 695 |
| album_get | 6271 | 0 | 1 | 5 | 40 | 209 |
| album_list | 1549 | 0 | 1 | 7 | 49 | 200 |
| album_create | 1562 | 0 | 1 | 24 | 218 | 390 |
| small_upload | 876 | 0 | 20 | 84 | 226 | 416 |
| large_upload | 220 | 0 | 125 | 425 | 599 | 695 |

Latency, step_11_291.04rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 13096 | 0 | 1 | 70 | 444 | 1245 |
| album_get | 7858 | 0 | 1 | 13 | 325 | 891 |
| album_list | 1954 | 0 | 1 | 14 | 328 | 837 |
| album_create | 1945 | 0 | 1 | 69 | 643 | 959 |
| small_upload | 1063 | 0 | 21 | 190 | 548 | 1026 |
| large_upload | 276 | 0 | 120 | 521 | 756 | 1245 |

Audit, run 1: passed

- ✓ albums_readable: 8542 created albums read back
- ✓ completed_uploads_stored: 5012 uploads that got 201
- ✓ accepted_uploads_final: 0 uploads that got 202
- ✓ nothing_in_flight: no PENDING or EXPIRING rows
- ✓ final_keys_match_completed: 5012 objects under photos/, 5012 COMPLETED rows
- ✓ no_duplicates: 5012 upload requests this invocation, 5012 rows created, 0 unclaimed ≤ 0 uploads without a photo id
- ✓ rows_reference_albums: photo rows without album: 0

Health, run 1: before ready in 326 ms {lb=200, api-2=200, api-1=200}, after ready in 344 ms {lb=200, api-2=200, api-1=200}

Quiesce, run 1: quiesced in 0.7 s (1 polls)

Note, run 1: stack reset before this run (down -v, up), reseeded 1000 albums

Latency, step_0_25.0rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1125 | 0 | 4 | 37 | 164 | 282 |
| album_get | 643 | 0 | 3 | 9 | 13 | 59 |
| album_list | 174 | 0 | 4 | 11 | 14 | 18 |
| album_create | 189 | 0 | 4 | 12 | 15 | 20 |
| small_upload | 94 | 0 | 30 | 54 | 147 | 147 |
| large_upload | 25 | 0 | 143 | 239 | 282 | 282 |

Latency, step_1_31.25rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1406 | 0 | 4 | 36 | 118 | 217 |
| album_get | 803 | 0 | 3 | 8 | 13 | 24 |
| album_list | 210 | 0 | 3 | 10 | 19 | 29 |
| album_create | 240 | 0 | 4 | 12 | 17 | 54 |
| small_upload | 121 | 0 | 28 | 51 | 61 | 121 |
| large_upload | 32 | 0 | 109 | 195 | 217 | 217 |

Latency, step_2_39.06rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1758 | 0 | 3 | 33 | 137 | 245 |
| album_get | 1030 | 0 | 2 | 8 | 14 | 40 |
| album_list | 258 | 0 | 3 | 8 | 11 | 16 |
| album_create | 279 | 0 | 3 | 10 | 14 | 70 |
| small_upload | 154 | 0 | 29 | 56 | 138 | 173 |
| large_upload | 37 | 0 | 129 | 228 | 245 | 245 |

Latency, step_3_48.83rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 2197 | 0 | 2 | 31 | 123 | 299 |
| album_get | 1319 | 0 | 2 | 7 | 15 | 111 |
| album_list | 323 | 0 | 2 | 7 | 12 | 14 |
| album_create | 333 | 0 | 3 | 10 | 70 | 207 |
| small_upload | 175 | 0 | 25 | 50 | 161 | 192 |
| large_upload | 47 | 0 | 104 | 186 | 299 | 299 |

Latency, step_4_61.04rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 2746 | 0 | 2 | 34 | 125 | 380 |
| album_get | 1654 | 0 | 2 | 7 | 28 | 188 |
| album_list | 403 | 0 | 2 | 7 | 25 | 77 |
| album_create | 414 | 0 | 3 | 10 | 78 | 135 |
| small_upload | 217 | 0 | 26 | 65 | 284 | 380 |
| large_upload | 58 | 0 | 96 | 228 | 307 | 307 |

Latency, step_5_76.29rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 3432 | 0 | 1 | 26 | 104 | 258 |
| album_get | 2060 | 0 | 1 | 4 | 7 | 15 |
| album_list | 508 | 0 | 1 | 5 | 7 | 13 |
| album_create | 525 | 0 | 2 | 8 | 63 | 166 |
| small_upload | 273 | 0 | 22 | 45 | 120 | 211 |
| large_upload | 66 | 0 | 92 | 176 | 258 | 258 |

Latency, step_6_95.37rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 4291 | 0 | 1 | 24 | 110 | 345 |
| album_get | 2597 | 0 | 1 | 3 | 6 | 35 |
| album_list | 628 | 0 | 1 | 4 | 8 | 14 |
| album_create | 658 | 0 | 2 | 6 | 27 | 176 |
| small_upload | 327 | 0 | 22 | 40 | 55 | 200 |
| large_upload | 81 | 0 | 101 | 273 | 345 | 345 |

Latency, step_7_119.21rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 5364 | 0 | 1 | 24 | 117 | 372 |
| album_get | 3266 | 0 | 1 | 3 | 6 | 47 |
| album_list | 782 | 0 | 1 | 3 | 11 | 64 |
| album_create | 790 | 0 | 1 | 5 | 64 | 215 |
| small_upload | 421 | 0 | 21 | 42 | 78 | 252 |
| large_upload | 105 | 0 | 108 | 327 | 370 | 372 |

Latency, step_8_149.01rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 6705 | 0 | 1 | 27 | 194 | 632 |
| album_get | 4075 | 0 | 1 | 3 | 16 | 367 |
| album_list | 980 | 0 | 1 | 3 | 15 | 375 |
| album_create | 984 | 0 | 1 | 5 | 209 | 390 |
| small_upload | 529 | 0 | 20 | 53 | 223 | 469 |
| large_upload | 137 | 0 | 125 | 314 | 631 | 632 |

Latency, step_9_186.26rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 8382 | 0 | 1 | 28 | 187 | 560 |
| album_get | 5029 | 0 | 1 | 3 | 17 | 107 |
| album_list | 1255 | 0 | 1 | 3 | 16 | 86 |
| album_create | 1244 | 0 | 1 | 9 | 249 | 407 |
| small_upload | 680 | 0 | 20 | 77 | 344 | 466 |
| large_upload | 174 | 0 | 119 | 388 | 522 | 560 |

Audit, run 2: passed

- ✓ albums_readable: 5543 created albums read back
- ✓ completed_uploads_stored: 2974 uploads that got 201
- ✓ accepted_uploads_final: 0 uploads that got 202
- ✓ nothing_in_flight: no PENDING or EXPIRING rows
- ✓ final_keys_match_completed: 2974 objects under photos/, 2974 COMPLETED rows
- ✓ no_duplicates: 2974 upload requests this invocation, 2974 rows created, 0 unclaimed ≤ 0 uploads without a photo id
- ✓ rows_reference_albums: photo rows without album: 0

Health, run 2: before ready in 231 ms {lb=200, api-2=200, api-1=200}, after ready in 328 ms {lb=200, api-2=200, api-1=200}

Quiesce, run 2: quiesced in 0.6 s (1 polls)

Note, run 2: stack reset before this run (down -v, up), reseeded 1000 albums

Latency, step_0_25.0rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1125 | 0 | 4 | 34 | 137 | 185 |
| album_get | 644 | 0 | 3 | 9 | 11 | 20 |
| album_list | 173 | 0 | 4 | 12 | 18 | 60 |
| album_create | 189 | 0 | 4 | 12 | 26 | 35 |
| small_upload | 94 | 0 | 31 | 50 | 137 | 137 |
| large_upload | 25 | 0 | 123 | 182 | 185 | 185 |

Latency, step_1_31.25rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1406 | 0 | 3 | 34 | 124 | 233 |
| album_get | 804 | 0 | 2 | 8 | 12 | 28 |
| album_list | 210 | 0 | 3 | 10 | 17 | 26 |
| album_create | 240 | 0 | 3 | 11 | 17 | 124 |
| small_upload | 121 | 0 | 29 | 51 | 91 | 233 |
| large_upload | 31 | 0 | 108 | 194 | 208 | 208 |

Latency, step_2_39.06rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1758 | 0 | 3 | 33 | 138 | 421 |
| album_get | 1030 | 0 | 2 | 7 | 16 | 316 |
| album_list | 258 | 0 | 3 | 8 | 18 | 125 |
| album_create | 279 | 0 | 3 | 10 | 84 | 266 |
| small_upload | 154 | 0 | 27 | 54 | 221 | 421 |
| large_upload | 37 | 0 | 107 | 213 | 221 | 221 |

Latency, step_3_48.83rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 2197 | 0 | 2 | 32 | 147 | 371 |
| album_get | 1319 | 0 | 2 | 6 | 14 | 273 |
| album_list | 323 | 0 | 3 | 8 | 15 | 229 |
| album_create | 333 | 0 | 3 | 9 | 42 | 167 |
| small_upload | 175 | 0 | 27 | 51 | 140 | 371 |
| large_upload | 47 | 0 | 104 | 213 | 239 | 239 |

Latency, step_4_61.04rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 2746 | 0 | 2 | 29 | 105 | 241 |
| album_get | 1655 | 0 | 2 | 5 | 10 | 40 |
| album_list | 402 | 0 | 2 | 7 | 10 | 15 |
| album_create | 414 | 0 | 2 | 7 | 15 | 172 |
| small_upload | 217 | 0 | 25 | 46 | 82 | 158 |
| large_upload | 58 | 0 | 80 | 169 | 241 | 241 |

Latency, step_5_76.29rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 3431 | 0 | 2 | 28 | 119 | 377 |
| album_get | 2060 | 0 | 1 | 4 | 14 | 104 |
| album_list | 508 | 0 | 2 | 5 | 12 | 36 |
| album_create | 525 | 0 | 2 | 8 | 40 | 192 |
| small_upload | 272 | 0 | 24 | 48 | 198 | 336 |
| large_upload | 66 | 0 | 101 | 249 | 377 | 377 |

Latency, step_6_95.37rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 4291 | 0 | 1 | 28 | 111 | 414 |
| album_get | 2597 | 0 | 1 | 4 | 15 | 123 |
| album_list | 628 | 0 | 1 | 6 | 24 | 78 |
| album_create | 658 | 0 | 2 | 7 | 37 | 157 |
| small_upload | 327 | 0 | 23 | 49 | 107 | 226 |
| large_upload | 81 | 0 | 102 | 264 | 414 | 414 |

Latency, step_7_119.21rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 5365 | 0 | 1 | 33 | 211 | 653 |
| album_get | 3268 | 0 | 1 | 5 | 39 | 424 |
| album_list | 781 | 0 | 1 | 5 | 39 | 341 |
| album_create | 790 | 0 | 2 | 15 | 261 | 433 |
| small_upload | 421 | 0 | 22 | 99 | 352 | 600 |
| large_upload | 105 | 0 | 119 | 350 | 599 | 653 |

