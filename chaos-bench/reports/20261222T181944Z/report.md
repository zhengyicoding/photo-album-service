# Chaos benchmark report 20261222T181944Z

| | |
|---|---|
| Mode | **SCORED** |
| Target | local |
| Commit | `3eb6c3e8817306cf89bfaf454bcbe625a2965267` |
| Rubric | v1.1 |
| Flags | {ids.mode=hilo, insert.batching=on, photos.routing=sync-only (routing flag not implemented yet)} |
| Environment | local docker compose: 2 api replicas (768 MB, 1 CPU) behind nginx, Postgres 16, LocalStack 4.14, Toxiproxy 2.13 |
| Started / finished | 2026-12-22T18:19:44.968858Z / 2026-12-22T19:02:06.473942Z |

## Score

- **Core score:** 38.5 / 110 (35.0%)
- **Full score:** 38.5 / 110 (35.0%)

| Scenario | Status | Points | Runs | Gate |
|---|---|---|---|---|
| T1 | SCORED | 8.5 / 20 | 3 |  |
| L1 | SCORED | 20 / 20 | 1 |  |
| F3 | SCORED | 10 / 10 | 1 |  |

## T1

**Run 0 (median):** 8.5 points, T1 = 119.2 rps

| Step rps | Passed | Measured vs threshold |
|---|---|---|
| 25 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 16 ms < 50 ms; ✓ latency 107 ms < 300 ms; ✓ achieved_rate_ratio 100.000% ≥ 95.000% |
| 31.3 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 15 ms < 50 ms; ✓ latency 93 ms < 300 ms; ✓ achieved_rate_ratio 99.982% ≥ 95.000% |
| 39.1 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 13 ms < 50 ms; ✓ latency 76 ms < 300 ms; ✓ achieved_rate_ratio 99.960% ≥ 95.000% |
| 48.8 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 12 ms < 50 ms; ✓ latency 221 ms < 300 ms; ✓ achieved_rate_ratio 99.984% ≥ 95.000% |
| 61.0 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 9 ms < 50 ms; ✓ latency 119 ms < 300 ms; ✓ achieved_rate_ratio 99.971% ≥ 95.000% |
| 76.3 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 18 ms < 50 ms; ✓ latency 216 ms < 300 ms; ✓ achieved_rate_ratio 99.969% ≥ 95.000% |
| 95.4 | yes | ✓ error_rate 0.023% ≤ 0.100%; ✓ latency 12 ms < 50 ms; ✓ latency 169 ms < 300 ms; ✓ achieved_rate_ratio 99.962% ≥ 95.000% |
| 119.2 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 7 ms < 50 ms; ✓ latency 84 ms < 300 ms; ✓ achieved_rate_ratio 100.048% ≥ 95.000% |
| 149.0 | **no** | ✓ error_rate 0.000% ≤ 0.100%; ✗ latency 58 ms < 50 ms; ✓ latency 276 ms < 300 ms; ✓ achieved_rate_ratio 99.993% ≥ 95.000% |

**Run 1:** 3.5 points, T1 = 48.8 rps

| Step rps | Passed | Measured vs threshold |
|---|---|---|
| 25 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 12 ms < 50 ms; ✓ latency 179 ms < 300 ms; ✓ achieved_rate_ratio 99.911% ≥ 95.000% |
| 31.3 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 8 ms < 50 ms; ✓ latency 70 ms < 300 ms; ✓ achieved_rate_ratio 99.982% ≥ 95.000% |
| 39.1 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 9 ms < 50 ms; ✓ latency 81 ms < 300 ms; ✓ achieved_rate_ratio 100.017% ≥ 95.000% |
| 48.8 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 9 ms < 50 ms; ✓ latency 77 ms < 300 ms; ✓ achieved_rate_ratio 99.984% ≥ 95.000% |
| 61.0 | **no** | ✓ error_rate 0.000% ≤ 0.100%; ✗ latency 196 ms < 50 ms; ✓ latency 266 ms < 300 ms; ✓ achieved_rate_ratio 100.007% ≥ 95.000% |

**Run 2:** 10.6 points, T1 = 149.0 rps

| Step rps | Passed | Measured vs threshold |
|---|---|---|
| 25 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 16 ms < 50 ms; ✓ latency 129 ms < 300 ms; ✓ achieved_rate_ratio 100.000% ≥ 95.000% |
| 31.3 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 13 ms < 50 ms; ✓ latency 73 ms < 300 ms; ✓ achieved_rate_ratio 99.982% ≥ 95.000% |
| 39.1 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 10 ms < 50 ms; ✓ latency 90 ms < 300 ms; ✓ achieved_rate_ratio 100.017% ≥ 95.000% |
| 48.8 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 13 ms < 50 ms; ✓ latency 104 ms < 300 ms; ✓ achieved_rate_ratio 99.984% ≥ 95.000% |
| 61.0 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 10 ms < 50 ms; ✓ latency 59 ms < 300 ms; ✓ achieved_rate_ratio 99.971% ≥ 95.000% |
| 76.3 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 8 ms < 50 ms; ✓ latency 194 ms < 300 ms; ✓ achieved_rate_ratio 99.969% ≥ 95.000% |
| 95.4 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 8 ms < 50 ms; ✓ latency 79 ms < 300 ms; ✓ achieved_rate_ratio 99.985% ≥ 95.000% |
| 119.2 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 9 ms < 50 ms; ✓ latency 265 ms < 300 ms; ✓ achieved_rate_ratio 99.992% ≥ 95.000% |
| 149.0 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 5 ms < 50 ms; ✓ latency 88 ms < 300 ms; ✓ achieved_rate_ratio 100.008% ≥ 95.000% |
| 186.3 | **no** | ✓ error_rate 0.000% ≤ 0.100%; ✗ latency 288 ms < 50 ms; ✗ latency 934 ms < 300 ms; ✓ achieved_rate_ratio 100.004% ≥ 95.000% |

Audit, run 0: passed

- ✓ albums_readable: 6872 created albums read back
- ✓ completed_uploads_stored: 3871 uploads that got 201
- ✓ accepted_uploads_final: 0 uploads that got 202
- ✓ nothing_in_flight: no PENDING or EXPIRING rows
- ✓ final_keys_match_completed: 3872 objects under photos/, 3872 COMPLETED rows
- ✓ no_duplicates: 3872 upload requests this invocation, 3872 rows created, 1 unclaimed ≤ 1 uploads without a photo id
- ✓ rows_reference_albums: photo rows without album: 0

Health, run 0: before ready in 242 ms {lb=200, api-1=200, api-2=200}, after ready in 331 ms {lb=200, api-1=200, api-2=200}

Quiesce, run 0: quiesced in 0.6 s (1 polls)

Latency, step_0_25.0rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1125 | 0 | 7 | 44 | 133 | 217 |
| album_get | 644 | 0 | 4 | 11 | 14 | 24 |
| album_list | 174 | 0 | 5 | 15 | 19 | 21 |
| album_create | 188 | 0 | 12 | 22 | 74 | 113 |
| small_upload | 94 | 0 | 39 | 60 | 107 | 107 |
| large_upload | 25 | 0 | 127 | 188 | 217 | 217 |

Latency, step_1_31.25rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1406 | 0 | 5 | 43 | 129 | 210 |
| album_get | 803 | 0 | 3 | 9 | 12 | 29 |
| album_list | 210 | 0 | 4 | 13 | 20 | 38 |
| album_create | 240 | 0 | 11 | 20 | 24 | 46 |
| small_upload | 121 | 0 | 36 | 60 | 93 | 148 |
| large_upload | 32 | 0 | 113 | 198 | 210 | 210 |

Latency, step_2_39.06rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1757 | 0 | 5 | 41 | 131 | 363 |
| album_get | 1029 | 0 | 3 | 9 | 12 | 29 |
| album_list | 258 | 0 | 3 | 11 | 16 | 49 |
| album_create | 279 | 0 | 11 | 23 | 108 | 178 |
| small_upload | 154 | 0 | 37 | 59 | 76 | 103 |
| large_upload | 37 | 0 | 119 | 321 | 363 | 363 |

Latency, step_3_48.83rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 2197 | 0 | 3 | 39 | 130 | 228 |
| album_get | 1319 | 0 | 2 | 7 | 11 | 40 |
| album_list | 323 | 0 | 3 | 7 | 15 | 67 |
| album_create | 333 | 0 | 10 | 18 | 93 | 188 |
| small_upload | 175 | 0 | 35 | 64 | 221 | 228 |
| large_upload | 47 | 0 | 113 | 185 | 204 | 204 |

Latency, step_4_61.04rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 2746 | 0 | 2 | 34 | 117 | 287 |
| album_get | 1654 | 0 | 1 | 5 | 9 | 28 |
| album_list | 403 | 0 | 2 | 5 | 11 | 29 |
| album_create | 414 | 0 | 9 | 15 | 65 | 179 |
| small_upload | 217 | 0 | 30 | 60 | 119 | 256 |
| large_upload | 58 | 0 | 91 | 213 | 287 | 287 |

Latency, step_5_76.29rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 3432 | 0 | 2 | 37 | 152 | 412 |
| album_get | 2060 | 0 | 1 | 6 | 14 | 87 |
| album_list | 508 | 0 | 2 | 8 | 24 | 41 |
| album_create | 525 | 0 | 8 | 15 | 40 | 116 |
| small_upload | 273 | 0 | 32 | 80 | 216 | 294 |
| large_upload | 66 | 0 | 136 | 297 | 412 | 412 |

Latency, step_6_95.37rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 4291 | 1 | 1 | 32 | 141 | 461 |
| album_get | 2596 | 0 | 1 | 4 | 12 | 213 |
| album_list | 628 | 0 | 1 | 4 | 8 | 36 |
| album_create | 657 | 0 | 8 | 13 | 24 | 342 |
| small_upload | 328 | 0 | 29 | 50 | 169 | 244 |
| large_upload | 82 | 1 | 115 | 294 | 461 | 461 |

Latency, step_7_119.21rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 5367 | 0 | 1 | 31 | 147 | 314 |
| album_get | 3269 | 0 | 1 | 3 | 6 | 263 |
| album_list | 782 | 0 | 1 | 4 | 8 | 291 |
| album_create | 790 | 0 | 8 | 11 | 118 | 314 |
| small_upload | 421 | 0 | 26 | 49 | 84 | 240 |
| large_upload | 105 | 0 | 114 | 222 | 271 | 312 |

Latency, step_8_149.01rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 6705 | 0 | 1 | 35 | 163 | 726 |
| album_get | 4074 | 0 | 1 | 3 | 48 | 283 |
| album_list | 979 | 0 | 1 | 4 | 72 | 263 |
| album_create | 984 | 0 | 7 | 21 | 170 | 306 |
| small_upload | 531 | 0 | 25 | 57 | 276 | 561 |
| large_upload | 137 | 0 | 113 | 378 | 713 | 726 |

Audit, run 1: passed

- ✓ albums_readable: 2887 created albums read back
- ✓ completed_uploads_stored: 1253 uploads that got 201
- ✓ accepted_uploads_final: 0 uploads that got 202
- ✓ nothing_in_flight: no PENDING or EXPIRING rows
- ✓ final_keys_match_completed: 5125 objects under photos/, 5125 COMPLETED rows
- ✓ no_duplicates: 5125 upload requests this invocation, 5125 rows created, 1 unclaimed ≤ 1 uploads without a photo id
- ✓ rows_reference_albums: photo rows without album: 0

Health, run 1: before ready in 214 ms {lb=200, api-1=200, api-2=200}, after ready in 297 ms {lb=200, api-1=200, api-2=200}

Quiesce, run 1: quiesced in 0.5 s (1 polls)

Latency, step_0_25.0rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1124 | 0 | 5 | 45 | 159 | 282 |
| album_get | 643 | 0 | 2 | 7 | 12 | 71 |
| album_list | 173 | 0 | 4 | 9 | 22 | 24 |
| album_create | 189 | 0 | 10 | 18 | 131 | 172 |
| small_upload | 94 | 0 | 35 | 58 | 179 | 179 |
| large_upload | 25 | 0 | 147 | 278 | 282 | 282 |

Latency, step_1_31.25rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1406 | 0 | 3 | 41 | 140 | 216 |
| album_get | 802 | 0 | 2 | 6 | 8 | 16 |
| album_list | 210 | 0 | 2 | 7 | 9 | 11 |
| album_create | 240 | 0 | 10 | 17 | 28 | 72 |
| small_upload | 122 | 0 | 35 | 58 | 70 | 72 |
| large_upload | 32 | 0 | 132 | 205 | 216 | 216 |

Latency, step_2_39.06rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1758 | 0 | 2 | 39 | 137 | 296 |
| album_get | 1030 | 0 | 2 | 6 | 10 | 23 |
| album_list | 258 | 0 | 2 | 6 | 8 | 11 |
| album_create | 279 | 0 | 9 | 16 | 20 | 88 |
| small_upload | 154 | 0 | 32 | 56 | 81 | 93 |
| large_upload | 37 | 0 | 137 | 276 | 296 | 296 |

Latency, step_3_48.83rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 2197 | 0 | 2 | 36 | 124 | 331 |
| album_get | 1319 | 0 | 1 | 6 | 8 | 140 |
| album_list | 323 | 0 | 2 | 6 | 13 | 16 |
| album_create | 333 | 0 | 9 | 16 | 27 | 106 |
| small_upload | 175 | 0 | 32 | 52 | 77 | 204 |
| large_upload | 47 | 0 | 109 | 230 | 331 | 331 |

Latency, step_4_61.04rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 2747 | 0 | 2 | 44 | 316 | 1039 |
| album_get | 1655 | 0 | 1 | 6 | 196 | 690 |
| album_list | 403 | 0 | 2 | 6 | 175 | 612 |
| album_create | 414 | 0 | 9 | 28 | 496 | 803 |
| small_upload | 217 | 0 | 30 | 54 | 266 | 1039 |
| large_upload | 58 | 0 | 91 | 252 | 1001 | 1001 |

Audit, run 2: passed

- ✓ albums_readable: 8542 created albums read back
- ✓ completed_uploads_stored: 5012 uploads that got 201
- ✓ accepted_uploads_final: 0 uploads that got 202
- ✓ nothing_in_flight: no PENDING or EXPIRING rows
- ✓ final_keys_match_completed: 10137 objects under photos/, 10137 COMPLETED rows
- ✓ no_duplicates: 10137 upload requests this invocation, 10137 rows created, 1 unclaimed ≤ 1 uploads without a photo id
- ✓ rows_reference_albums: photo rows without album: 0

Health, run 2: before ready in 224 ms {lb=200, api-1=200, api-2=200}, after ready in 321 ms {lb=200, api-1=200, api-2=200}

Quiesce, run 2: quiesced in 0.5 s (1 polls)

Latency, step_0_25.0rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1125 | 0 | 5 | 43 | 149 | 382 |
| album_get | 643 | 0 | 3 | 9 | 16 | 71 |
| album_list | 174 | 0 | 3 | 10 | 12 | 26 |
| album_create | 189 | 0 | 10 | 22 | 33 | 35 |
| small_upload | 94 | 0 | 38 | 66 | 129 | 129 |
| large_upload | 25 | 0 | 133 | 337 | 382 | 382 |

Latency, step_1_31.25rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1406 | 0 | 5 | 37 | 119 | 309 |
| album_get | 804 | 0 | 2 | 8 | 13 | 53 |
| album_list | 210 | 0 | 3 | 8 | 12 | 20 |
| album_create | 240 | 0 | 9 | 18 | 24 | 106 |
| small_upload | 121 | 0 | 33 | 57 | 73 | 82 |
| large_upload | 31 | 0 | 117 | 230 | 309 | 309 |

Latency, step_2_39.06rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1758 | 0 | 4 | 38 | 113 | 229 |
| album_get | 1030 | 0 | 2 | 7 | 10 | 16 |
| album_list | 258 | 0 | 3 | 8 | 11 | 13 |
| album_create | 279 | 0 | 9 | 18 | 25 | 102 |
| small_upload | 154 | 0 | 34 | 57 | 90 | 132 |
| large_upload | 37 | 0 | 105 | 209 | 229 | 229 |

Latency, step_3_48.83rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 2197 | 0 | 3 | 37 | 111 | 243 |
| album_get | 1319 | 0 | 2 | 7 | 12 | 54 |
| album_list | 323 | 0 | 2 | 7 | 16 | 27 |
| album_create | 333 | 0 | 9 | 17 | 55 | 99 |
| small_upload | 175 | 0 | 33 | 55 | 104 | 113 |
| large_upload | 47 | 0 | 109 | 201 | 243 | 243 |

Latency, step_4_61.04rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 2746 | 0 | 2 | 34 | 118 | 420 |
| album_get | 1655 | 0 | 1 | 6 | 11 | 24 |
| album_list | 402 | 0 | 2 | 6 | 9 | 13 |
| album_create | 414 | 0 | 9 | 16 | 80 | 146 |
| small_upload | 217 | 0 | 30 | 53 | 59 | 121 |
| large_upload | 58 | 0 | 92 | 264 | 420 | 420 |

Latency, step_5_76.29rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 3432 | 0 | 2 | 32 | 123 | 232 |
| album_get | 2061 | 0 | 1 | 4 | 8 | 24 |
| album_list | 508 | 0 | 1 | 5 | 7 | 9 |
| album_create | 525 | 0 | 8 | 14 | 22 | 149 |
| small_upload | 272 | 0 | 29 | 53 | 194 | 232 |
| large_upload | 66 | 0 | 101 | 188 | 229 | 229 |

Latency, step_6_95.37rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 4291 | 0 | 1 | 29 | 109 | 528 |
| album_get | 2596 | 0 | 1 | 4 | 7 | 43 |
| album_list | 628 | 0 | 1 | 4 | 9 | 27 |
| album_create | 657 | 0 | 8 | 15 | 69 | 424 |
| small_upload | 328 | 0 | 27 | 50 | 79 | 440 |
| large_upload | 82 | 0 | 101 | 186 | 528 | 528 |

Latency, step_7_119.21rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 5364 | 0 | 1 | 30 | 122 | 505 |
| album_get | 3268 | 0 | 1 | 3 | 8 | 87 |
| album_list | 781 | 0 | 1 | 4 | 12 | 33 |
| album_create | 790 | 0 | 8 | 13 | 150 | 302 |
| small_upload | 421 | 0 | 26 | 49 | 265 | 378 |
| large_upload | 104 | 0 | 98 | 273 | 463 | 505 |

Latency, step_8_149.01rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 6706 | 0 | 1 | 27 | 107 | 454 |
| album_get | 4062 | 0 | 1 | 2 | 5 | 65 |
| album_list | 987 | 0 | 1 | 2 | 6 | 33 |
| album_create | 987 | 0 | 7 | 9 | 101 | 180 |
| small_upload | 534 | 0 | 24 | 37 | 88 | 345 |
| large_upload | 136 | 0 | 91 | 223 | 400 | 454 |

Latency, step_9_186.26rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 8382 | 0 | 1 | 67 | 377 | 1842 |
| album_get | 5037 | 0 | 1 | 6 | 296 | 716 |
| album_list | 1258 | 0 | 1 | 5 | 265 | 700 |
| album_create | 1244 | 0 | 7 | 100 | 423 | 654 |
| small_upload | 673 | 0 | 24 | 166 | 934 | 1351 |
| large_upload | 170 | 0 | 120 | 545 | 1655 | 1842 |


## L1

**Run 0 (median):** 20 points

| Criterion | Points | Measured vs threshold |
|---|---|---|
| L1.album_get | 5 / 5 | ✓ latency 8 ms < 50 ms |
| L1.album_list | 4 / 4 | ✓ latency 9 ms < 50 ms |
| L1.album_create | 3 / 3 | ✓ latency 70 ms < 100 ms |
| L1.small_upload | 5 / 5 | ✓ latency 167 ms < 300 ms |
| L1.large_upload | 3 / 3 | ✓ end_to_end_latency 412 ms < 2000 ms |

Audit, run 0: passed

- ✓ albums_readable: 10665 created albums read back
- ✓ completed_uploads_stored: 6453 uploads that got 201
- ✓ accepted_uploads_final: 0 uploads that got 202
- ✓ nothing_in_flight: no PENDING or EXPIRING rows
- ✓ final_keys_match_completed: 16590 objects under photos/, 16590 COMPLETED rows
- ✓ no_duplicates: 16590 upload requests this invocation, 16590 rows created, 1 unclaimed ≤ 1 uploads without a photo id
- ✓ rows_reference_albums: photo rows without album: 0

Health, run 0: before ready in 216 ms {lb=200, api-1=200, api-2=200}, after ready in 350 ms {lb=200, api-1=200, api-2=200}

Quiesce, run 0: quiesced in 0.5 s (1 polls)

Latency, scored (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 58800 | 0 | 1 | 30 | 125 | 598 |
| album_get | 35487 | 0 | 1 | 4 | 8 | 272 |
| album_list | 8667 | 0 | 1 | 4 | 9 | 116 |
| album_create | 8762 | 0 | 8 | 13 | 70 | 309 |
| small_upload | 4712 | 0 | 26 | 48 | 167 | 456 |
| large_upload | 1172 | 0 | 110 | 252 | 412 | 598 |


## F3

**Run 0 (median):** 10 points

| Criterion | Points | Measured vs threshold |
|---|---|---|
| F3.reads_do_not_fail | 4 / 4 | ✓ error_rate 0.000% ≤ 0.100% |
| F3.no_cascade | 2 / 2 | ✓ error_rate 0.000% ≤ 1.000% |
| F3.no_hung_requests | 2 / 2 | ✓ timeout_count 0 count = 0 count |
| F3.recovery | 2 / 2 | ✓ recovery_time 0 s ≤ 10 s |

Audit, run 0: passed

- ✓ albums_readable: 4134 created albums read back
- ✓ completed_uploads_stored: 2132 uploads that got 201
- ✓ accepted_uploads_final: 0 uploads that got 202
- ✓ nothing_in_flight: no PENDING or EXPIRING rows
- ✓ final_keys_match_completed: 18722 objects under photos/, 18722 COMPLETED rows
- ✓ no_duplicates: 18722 upload requests this invocation, 18722 rows created, 1 unclaimed ≤ 1 uploads without a photo id
- ✓ rows_reference_albums: photo rows without album: 0

Health, run 0: before ready in 207 ms {lb=200, api-1=200, api-2=200}, after ready in 309 ms {lb=200, api-1=200, api-2=200}

Quiesce, run 0: quiesced in 0.5 s (1 polls)

Latency, pre_fault (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 8377 | 0 | 2 | 31 | 122 | 642 |
| album_get | 5036 | 0 | 1 | 5 | 9 | 162 |
| album_list | 1254 | 0 | 1 | 5 | 10 | 113 |
| album_create | 1256 | 0 | 8 | 14 | 35 | 226 |
| small_upload | 668 | 0 | 28 | 50 | 123 | 425 |
| large_upload | 163 | 0 | 109 | 238 | 485 | 642 |

Latency, fault (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 4203 | 0 | 202 | 452 | 598 | 1267 |
| album_get | 2514 | 0 | 202 | 230 | 403 | 663 |
| album_list | 590 | 0 | 202 | 236 | 404 | 462 |
| album_create | 636 | 0 | 210 | 333 | 497 | 840 |
| small_upload | 363 | 0 | 434 | 597 | 786 | 1267 |
| large_upload | 100 | 0 | 530 | 745 | 841 | 1106 |

Latency, post_fault (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 8420 | 0 | 2 | 31 | 112 | 335 |
| album_get | 5056 | 0 | 1 | 4 | 7 | 51 |
| album_list | 1284 | 0 | 1 | 5 | 8 | 44 |
| album_create | 1242 | 0 | 8 | 14 | 29 | 153 |
| small_upload | 659 | 0 | 27 | 47 | 60 | 202 |
| large_upload | 179 | 0 | 104 | 190 | 304 | 335 |

