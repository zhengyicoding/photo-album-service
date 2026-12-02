# Chaos benchmark report 20261202T043239Z

| | |
|---|---|
| Mode | **SCORED** |
| Target | local |
| Commit | `3b4a52870dc653c01d7dfbe0804c81672bbe4dec` |
| Rubric | v1.1 |
| Flags | {insert.batching=off (flag not implemented yet), ids.mode=hilo, photos.routing=sync-only (routing flag not implemented yet)} |
| Environment | local docker compose: 2 api replicas (768 MB, 1 CPU) behind nginx, Postgres 16, LocalStack 4.14, Toxiproxy 2.13 |
| Started / finished | 2026-12-02T04:32:39.274266Z / 2026-12-02T05:16:57.825761Z |

## Score

- **Core score:** 16.8 / 110 (15.3%)
- **Full score:** 16.8 / 110 (15.3%)

| Scenario | Status | Points | Runs | Gate |
|---|---|---|---|---|
| T1 | SCORED | 6.8 / 20 | 3 |  |
| L1 | SCORED | 0 / 20 | 1 |  |
| F3 | SCORED | 10 / 10 | 1 |  |

## T1

**Run 0:** 6.8 points, T1 = 95.4 rps

| Step rps | Passed | Measured vs threshold |
|---|---|---|
| 25 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 15 ms < 50 ms; ✓ latency 69 ms < 300 ms; ✓ achieved_rate_ratio 100.000% ≥ 95.000% |
| 31.3 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 14 ms < 50 ms; ✓ latency 153 ms < 300 ms; ✓ achieved_rate_ratio 99.982% ≥ 95.000% |
| 39.1 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 18 ms < 50 ms; ✓ latency 66 ms < 300 ms; ✓ achieved_rate_ratio 100.017% ≥ 95.000% |
| 48.8 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 20 ms < 50 ms; ✓ latency 206 ms < 300 ms; ✓ achieved_rate_ratio 99.984% ≥ 95.000% |
| 61.0 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 9 ms < 50 ms; ✓ latency 58 ms < 300 ms; ✓ achieved_rate_ratio 99.971% ≥ 95.000% |
| 76.3 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 7 ms < 50 ms; ✓ latency 147 ms < 300 ms; ✓ achieved_rate_ratio 99.969% ≥ 95.000% |
| 95.4 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 8 ms < 50 ms; ✓ latency 172 ms < 300 ms; ✓ achieved_rate_ratio 99.985% ≥ 95.000% |
| 119.2 | **no** | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 23 ms < 50 ms; ✗ latency 301 ms < 300 ms; ✓ achieved_rate_ratio 99.992% ≥ 95.000% |

**Run 1:** 10.6 points, T1 = 149.0 rps

| Step rps | Passed | Measured vs threshold |
|---|---|---|
| 25 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 11 ms < 50 ms; ✓ latency 70 ms < 300 ms; ✓ achieved_rate_ratio 100.000% ≥ 95.000% |
| 31.3 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 14 ms < 50 ms; ✓ latency 262 ms < 300 ms; ✓ achieved_rate_ratio 99.911% ≥ 95.000% |
| 39.1 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 15 ms < 50 ms; ✓ latency 60 ms < 300 ms; ✓ achieved_rate_ratio 100.017% ≥ 95.000% |
| 48.8 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 10 ms < 50 ms; ✓ latency 165 ms < 300 ms; ✓ achieved_rate_ratio 100.030% ≥ 95.000% |
| 61.0 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 12 ms < 50 ms; ✓ latency 163 ms < 300 ms; ✓ achieved_rate_ratio 99.934% ≥ 95.000% |
| 76.3 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 11 ms < 50 ms; ✓ latency 221 ms < 300 ms; ✓ achieved_rate_ratio 99.999% ≥ 95.000% |
| 95.4 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 13 ms < 50 ms; ✓ latency 114 ms < 300 ms; ✓ achieved_rate_ratio 99.985% ≥ 95.000% |
| 119.2 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 8 ms < 50 ms; ✓ latency 87 ms < 300 ms; ✓ achieved_rate_ratio 99.992% ≥ 95.000% |
| 149.0 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 9 ms < 50 ms; ✓ latency 207 ms < 300 ms; ✓ achieved_rate_ratio 99.993% ≥ 95.000% |
| 186.3 | **no** | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 34 ms < 50 ms; ✗ latency 322 ms < 300 ms; ✓ achieved_rate_ratio 100.004% ≥ 95.000% |

**Run 2 (median):** 6.8 points, T1 = 95.4 rps

| Step rps | Passed | Measured vs threshold |
|---|---|---|
| 25 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 10 ms < 50 ms; ✓ latency 98 ms < 300 ms; ✓ achieved_rate_ratio 100.000% ≥ 95.000% |
| 31.3 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 12 ms < 50 ms; ✓ latency 64 ms < 300 ms; ✓ achieved_rate_ratio 99.982% ≥ 95.000% |
| 39.1 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 11 ms < 50 ms; ✓ latency 51 ms < 300 ms; ✓ achieved_rate_ratio 100.017% ≥ 95.000% |
| 48.8 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 12 ms < 50 ms; ✓ latency 107 ms < 300 ms; ✓ achieved_rate_ratio 99.984% ≥ 95.000% |
| 61.0 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 10 ms < 50 ms; ✓ latency 119 ms < 300 ms; ✓ achieved_rate_ratio 99.971% ≥ 95.000% |
| 76.3 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 8 ms < 50 ms; ✓ latency 54 ms < 300 ms; ✓ achieved_rate_ratio 99.969% ≥ 95.000% |
| 95.4 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 8 ms < 50 ms; ✓ latency 139 ms < 300 ms; ✓ achieved_rate_ratio 99.962% ≥ 95.000% |
| 119.2 | **no** | ✓ error_rate 0.019% ≤ 0.100%; ✗ latency 796 ms < 50 ms; ✗ latency 1757 ms < 300 ms; ✓ achieved_rate_ratio 99.973% ≥ 95.000% |

Audit, run 0: passed

- ✓ albums_readable: 5543 created albums read back
- ✓ completed_uploads_stored: 2974 uploads that got 201
- ✓ accepted_uploads_final: 0 uploads that got 202
- ✓ nothing_in_flight: no PENDING or EXPIRING rows
- ✓ final_keys_match_completed: 2974 objects under photos/, 2974 COMPLETED rows
- ✓ no_duplicates: 2974 upload requests this invocation, 2974 rows created, 0 unclaimed ≤ 0 uploads without a photo id
- ✓ rows_reference_albums: photo rows without album: 0

Health, run 0: before ready in 208 ms {api-1=200, lb=200, api-2=200}, after ready in 477 ms {api-1=200, lb=200, api-2=200}

Quiesce, run 0: quiesced in 0.5 s (1 polls)

Latency, step_0_25.0rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1125 | 0 | 6 | 36 | 136 | 205 |
| album_get | 644 | 0 | 4 | 11 | 14 | 18 |
| album_list | 174 | 0 | 6 | 13 | 15 | 15 |
| album_create | 188 | 0 | 6 | 14 | 99 | 140 |
| small_upload | 94 | 0 | 30 | 50 | 69 | 69 |
| large_upload | 25 | 0 | 105 | 172 | 205 | 205 |

Latency, step_1_31.25rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1406 | 0 | 4 | 34 | 127 | 180 |
| album_get | 804 | 0 | 3 | 10 | 13 | 43 |
| album_list | 210 | 0 | 4 | 10 | 14 | 19 |
| album_create | 240 | 0 | 4 | 12 | 20 | 75 |
| small_upload | 121 | 0 | 28 | 56 | 153 | 172 |
| large_upload | 31 | 0 | 108 | 177 | 180 | 180 |

Latency, step_2_39.06rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1758 | 0 | 3 | 35 | 107 | 306 |
| album_get | 1030 | 0 | 2 | 8 | 18 | 69 |
| album_list | 258 | 0 | 3 | 9 | 12 | 24 |
| album_create | 279 | 0 | 3 | 12 | 96 | 105 |
| small_upload | 154 | 0 | 26 | 52 | 66 | 86 |
| large_upload | 37 | 0 | 98 | 198 | 306 | 306 |

Latency, step_3_48.83rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 2197 | 0 | 3 | 34 | 131 | 280 |
| album_get | 1319 | 0 | 2 | 7 | 17 | 142 |
| album_list | 323 | 0 | 3 | 9 | 28 | 50 |
| album_create | 333 | 0 | 3 | 9 | 58 | 162 |
| small_upload | 175 | 0 | 28 | 64 | 206 | 227 |
| large_upload | 47 | 0 | 109 | 249 | 280 | 280 |

Latency, step_4_61.04rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 2746 | 0 | 2 | 28 | 107 | 245 |
| album_get | 1654 | 0 | 1 | 5 | 8 | 19 |
| album_list | 403 | 0 | 2 | 6 | 10 | 28 |
| album_create | 414 | 0 | 2 | 7 | 32 | 158 |
| small_upload | 217 | 0 | 24 | 49 | 58 | 135 |
| large_upload | 58 | 0 | 86 | 178 | 245 | 245 |

Latency, step_5_76.29rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 3432 | 0 | 1 | 27 | 102 | 211 |
| album_get | 2061 | 0 | 1 | 4 | 7 | 26 |
| album_list | 508 | 0 | 2 | 5 | 7 | 21 |
| album_create | 525 | 0 | 2 | 7 | 87 | 189 |
| small_upload | 272 | 0 | 23 | 43 | 147 | 211 |
| large_upload | 66 | 0 | 91 | 166 | 195 | 195 |

Latency, step_6_95.37rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 4291 | 0 | 1 | 24 | 112 | 352 |
| album_get | 2597 | 0 | 1 | 3 | 7 | 166 |
| album_list | 628 | 0 | 1 | 4 | 9 | 148 |
| album_create | 657 | 0 | 2 | 6 | 53 | 200 |
| small_upload | 327 | 0 | 21 | 41 | 172 | 232 |
| large_upload | 82 | 0 | 86 | 181 | 352 | 352 |

Latency, step_7_119.21rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 5364 | 0 | 1 | 26 | 163 | 591 |
| album_get | 3267 | 0 | 1 | 4 | 33 | 277 |
| album_list | 781 | 0 | 1 | 4 | 14 | 240 |
| album_create | 790 | 0 | 2 | 15 | 283 | 514 |
| small_upload | 421 | 0 | 20 | 61 | 301 | 591 |
| large_upload | 105 | 0 | 103 | 216 | 269 | 406 |

Audit, run 1: passed

- ✓ albums_readable: 8542 created albums read back
- ✓ completed_uploads_stored: 5012 uploads that got 201
- ✓ accepted_uploads_final: 0 uploads that got 202
- ✓ nothing_in_flight: no PENDING or EXPIRING rows
- ✓ final_keys_match_completed: 7986 objects under photos/, 7986 COMPLETED rows
- ✓ no_duplicates: 7986 upload requests this invocation, 7986 rows created, 0 unclaimed ≤ 0 uploads without a photo id
- ✓ rows_reference_albums: photo rows without album: 0

Health, run 1: before ready in 213 ms {api-1=200, lb=200, api-2=200}, after ready in 414 ms {api-1=200, lb=200, api-2=200}

Quiesce, run 1: quiesced in 0.4 s (1 polls)

Latency, step_0_25.0rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1125 | 0 | 4 | 37 | 119 | 202 |
| album_get | 643 | 0 | 3 | 8 | 10 | 25 |
| album_list | 174 | 0 | 4 | 10 | 12 | 14 |
| album_create | 189 | 0 | 5 | 11 | 15 | 202 |
| small_upload | 94 | 0 | 30 | 53 | 70 | 70 |
| large_upload | 25 | 0 | 111 | 171 | 184 | 184 |

Latency, step_1_31.25rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1405 | 0 | 3 | 36 | 115 | 311 |
| album_get | 803 | 0 | 3 | 9 | 14 | 23 |
| album_list | 210 | 0 | 3 | 9 | 12 | 59 |
| album_create | 240 | 0 | 4 | 12 | 17 | 36 |
| small_upload | 121 | 0 | 31 | 53 | 262 | 311 |
| large_upload | 31 | 0 | 110 | 217 | 264 | 264 |

Latency, step_2_39.06rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1758 | 0 | 3 | 34 | 133 | 343 |
| album_get | 1030 | 0 | 2 | 8 | 15 | 52 |
| album_list | 258 | 0 | 3 | 9 | 13 | 16 |
| album_create | 279 | 0 | 3 | 11 | 26 | 72 |
| small_upload | 154 | 0 | 29 | 53 | 60 | 61 |
| large_upload | 37 | 0 | 129 | 258 | 343 | 343 |

Latency, step_3_48.83rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 2198 | 0 | 2 | 33 | 117 | 322 |
| album_get | 1317 | 0 | 2 | 7 | 10 | 17 |
| album_list | 323 | 0 | 2 | 7 | 10 | 14 |
| album_create | 335 | 0 | 3 | 9 | 16 | 99 |
| small_upload | 175 | 0 | 27 | 49 | 165 | 184 |
| large_upload | 48 | 0 | 105 | 261 | 322 | 322 |

Latency, step_4_61.04rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 2745 | 0 | 2 | 29 | 109 | 364 |
| album_get | 1654 | 0 | 1 | 6 | 11 | 80 |
| album_list | 402 | 0 | 2 | 7 | 22 | 64 |
| album_create | 414 | 0 | 2 | 8 | 26 | 124 |
| small_upload | 217 | 0 | 24 | 56 | 163 | 271 |
| large_upload | 58 | 0 | 95 | 249 | 364 | 364 |

Latency, step_5_76.29rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 3433 | 0 | 2 | 28 | 117 | 331 |
| album_get | 2060 | 0 | 1 | 5 | 10 | 25 |
| album_list | 509 | 0 | 2 | 6 | 12 | 40 |
| album_create | 525 | 0 | 2 | 8 | 34 | 197 |
| small_upload | 273 | 0 | 24 | 50 | 221 | 253 |
| large_upload | 66 | 0 | 97 | 245 | 331 | 331 |

Latency, step_6_95.37rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 4291 | 0 | 1 | 26 | 118 | 523 |
| album_get | 2597 | 0 | 1 | 4 | 12 | 120 |
| album_list | 628 | 0 | 1 | 5 | 16 | 66 |
| album_create | 657 | 0 | 2 | 7 | 72 | 297 |
| small_upload | 327 | 0 | 22 | 41 | 114 | 326 |
| large_upload | 82 | 0 | 106 | 222 | 523 | 523 |

Latency, step_7_119.21rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 5364 | 0 | 1 | 23 | 116 | 478 |
| album_get | 3266 | 0 | 1 | 2 | 7 | 136 |
| album_list | 782 | 0 | 1 | 3 | 18 | 102 |
| album_create | 790 | 0 | 1 | 5 | 133 | 269 |
| small_upload | 421 | 0 | 19 | 36 | 87 | 248 |
| large_upload | 105 | 0 | 94 | 235 | 452 | 478 |

Latency, step_8_149.01rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 6705 | 0 | 1 | 23 | 124 | 400 |
| album_get | 4074 | 0 | 1 | 3 | 9 | 54 |
| album_list | 979 | 0 | 1 | 3 | 10 | 43 |
| album_create | 984 | 0 | 1 | 4 | 81 | 162 |
| small_upload | 531 | 0 | 19 | 42 | 207 | 271 |
| large_upload | 137 | 0 | 98 | 232 | 348 | 400 |

Latency, step_9_186.26rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 8382 | 0 | 1 | 27 | 163 | 625 |
| album_get | 5023 | 0 | 1 | 3 | 30 | 188 |
| album_list | 1255 | 0 | 1 | 4 | 39 | 200 |
| album_create | 1248 | 0 | 1 | 7 | 302 | 481 |
| small_upload | 681 | 0 | 19 | 61 | 322 | 413 |
| large_upload | 175 | 0 | 102 | 349 | 618 | 625 |

Audit, run 2: passed

- ✓ albums_readable: 5543 created albums read back
- ✓ completed_uploads_stored: 2973 uploads that got 201
- ✓ accepted_uploads_final: 0 uploads that got 202
- ✓ nothing_in_flight: no PENDING or EXPIRING rows
- ✓ final_keys_match_completed: 10960 objects under photos/, 10960 COMPLETED rows
- ✓ no_duplicates: 10960 upload requests this invocation, 10960 rows created, 1 unclaimed ≤ 1 uploads without a photo id
- ✓ rows_reference_albums: photo rows without album: 0

Health, run 2: before ready in 212 ms {api-1=200, lb=200, api-2=200}, after ready in 483 ms {api-1=200, lb=200, api-2=200}

Quiesce, run 2: quiesced in 0.4 s (1 polls)

Latency, step_0_25.0rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1125 | 0 | 3 | 37 | 139 | 283 |
| album_get | 643 | 0 | 3 | 8 | 10 | 60 |
| album_list | 174 | 0 | 3 | 8 | 11 | 13 |
| album_create | 189 | 0 | 4 | 11 | 203 | 283 |
| small_upload | 94 | 0 | 29 | 49 | 98 | 98 |
| large_upload | 25 | 0 | 105 | 160 | 177 | 177 |

Latency, step_1_31.25rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1406 | 0 | 4 | 35 | 122 | 241 |
| album_get | 803 | 0 | 3 | 8 | 12 | 32 |
| album_list | 210 | 0 | 3 | 8 | 10 | 12 |
| album_create | 240 | 0 | 4 | 10 | 11 | 64 |
| small_upload | 121 | 0 | 30 | 47 | 64 | 88 |
| large_upload | 32 | 0 | 112 | 222 | 241 | 241 |

Latency, step_2_39.06rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1758 | 0 | 3 | 34 | 104 | 223 |
| album_get | 1030 | 0 | 2 | 7 | 10 | 29 |
| album_list | 258 | 0 | 3 | 8 | 11 | 13 |
| album_create | 279 | 0 | 3 | 12 | 49 | 100 |
| small_upload | 154 | 0 | 26 | 48 | 51 | 53 |
| large_upload | 37 | 0 | 103 | 186 | 223 | 223 |

Latency, step_3_48.83rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 2197 | 0 | 2 | 30 | 112 | 278 |
| album_get | 1319 | 0 | 2 | 7 | 11 | 40 |
| album_list | 323 | 0 | 2 | 8 | 26 | 140 |
| album_create | 333 | 0 | 2 | 10 | 96 | 123 |
| small_upload | 175 | 0 | 24 | 46 | 107 | 172 |
| large_upload | 47 | 0 | 99 | 170 | 278 | 278 |

Latency, step_4_61.04rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 2746 | 0 | 2 | 23 | 101 | 276 |
| album_get | 1656 | 0 | 1 | 5 | 9 | 31 |
| album_list | 402 | 0 | 2 | 6 | 10 | 25 |
| album_create | 413 | 0 | 2 | 8 | 13 | 48 |
| small_upload | 217 | 0 | 21 | 44 | 119 | 218 |
| large_upload | 58 | 0 | 79 | 163 | 276 | 276 |

Latency, step_5_76.29rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 3432 | 0 | 1 | 23 | 106 | 301 |
| album_get | 2060 | 0 | 1 | 4 | 8 | 39 |
| album_list | 509 | 0 | 1 | 5 | 8 | 17 |
| album_create | 524 | 0 | 2 | 6 | 68 | 223 |
| small_upload | 273 | 0 | 21 | 35 | 54 | 216 |
| large_upload | 66 | 0 | 100 | 200 | 301 | 301 |

Latency, step_6_95.37rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 4290 | 0 | 1 | 22 | 116 | 536 |
| album_get | 2597 | 0 | 1 | 4 | 8 | 26 |
| album_list | 627 | 0 | 1 | 4 | 11 | 22 |
| album_create | 658 | 0 | 2 | 6 | 117 | 436 |
| small_upload | 327 | 0 | 20 | 36 | 139 | 343 |
| large_upload | 81 | 0 | 99 | 181 | 536 | 536 |

Latency, step_7_119.21rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 5364 | 1 | 1 | 134 | 909 | 2102 |
| album_get | 3266 | 0 | 1 | 79 | 796 | 1392 |
| album_list | 782 | 0 | 1 | 41 | 908 | 1259 |
| album_create | 790 | 0 | 2 | 85 | 1049 | 1634 |
| small_upload | 421 | 1 | 20 | 220 | 1680 | 2102 |
| large_upload | 105 | 0 | 101 | 456 | 1771 | 1991 |


## L1

**Run 0 (median):** 0 points

| Criterion | Points | Measured vs threshold |
|---|---|---|
| L1.album_get | 0 / 5 | ✗ latency 185 ms < 50 ms |
| L1.album_list | 0 / 4 | ✗ latency 216 ms < 50 ms |
| L1.album_create | 0 / 3 | ✗ latency 421 ms < 100 ms |
| L1.small_upload | 0 / 5 | ✗ latency 985 ms < 300 ms |
| L1.large_upload | 0 / 3 | ✗ end_to_end_latency 3346 ms < 2000 ms |

Audit, run 0: passed

- ✓ albums_readable: 10665 created albums read back
- ✓ completed_uploads_stored: 6453 uploads that got 201
- ✓ accepted_uploads_final: 0 uploads that got 202
- ✓ nothing_in_flight: no PENDING or EXPIRING rows
- ✓ final_keys_match_completed: 17413 objects under photos/, 17413 COMPLETED rows
- ✓ no_duplicates: 17413 upload requests this invocation, 17413 rows created, 1 unclaimed ≤ 1 uploads without a photo id
- ✓ rows_reference_albums: photo rows without album: 0

Health, run 0: before ready in 207 ms {api-1=200, lb=200, api-2=200}, after ready in 440 ms {api-1=200, lb=200, api-2=200}

Quiesce, run 0: quiesced in 0.4 s (1 polls)

Latency, scored (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 58799 | 0 | 1 | 31 | 318 | 5032 |
| album_get | 35472 | 0 | 1 | 4 | 185 | 2833 |
| album_list | 8674 | 0 | 1 | 5 | 216 | 2286 |
| album_create | 8771 | 0 | 2 | 8 | 421 | 3012 |
| small_upload | 4710 | 0 | 20 | 53 | 985 | 3399 |
| large_upload | 1172 | 0 | 104 | 308 | 3346 | 5032 |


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
- ✓ final_keys_match_completed: 19545 objects under photos/, 19545 COMPLETED rows
- ✓ no_duplicates: 19545 upload requests this invocation, 19545 rows created, 1 unclaimed ≤ 1 uploads without a photo id
- ✓ rows_reference_albums: photo rows without album: 0

Health, run 0: before ready in 208 ms {api-1=200, lb=200, api-2=200}, after ready in 434 ms {api-1=200, lb=200, api-2=200}

Quiesce, run 0: quiesced in 0.5 s (1 polls)

Latency, pre_fault (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 8394 | 0 | 1 | 25 | 112 | 434 |
| album_get | 5048 | 0 | 1 | 5 | 10 | 104 |
| album_list | 1255 | 0 | 1 | 6 | 10 | 31 |
| album_create | 1257 | 0 | 2 | 7 | 72 | 289 |
| small_upload | 669 | 0 | 21 | 41 | 63 | 282 |
| large_upload | 165 | 0 | 96 | 173 | 230 | 434 |

Latency, fault (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 4201 | 0 | 202 | 431 | 532 | 742 |
| album_get | 2510 | 0 | 202 | 215 | 246 | 405 |
| album_list | 592 | 0 | 202 | 211 | 249 | 406 |
| album_create | 636 | 0 | 203 | 219 | 384 | 511 |
| small_upload | 364 | 0 | 425 | 465 | 616 | 742 |
| large_upload | 99 | 0 | 512 | 576 | 690 | 690 |

Latency, post_fault (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 8405 | 0 | 1 | 26 | 113 | 397 |
| album_get | 5048 | 0 | 1 | 5 | 9 | 89 |
| album_list | 1281 | 0 | 1 | 6 | 12 | 109 |
| album_create | 1241 | 0 | 2 | 7 | 55 | 163 |
| small_upload | 657 | 0 | 22 | 45 | 104 | 313 |
| large_upload | 178 | 0 | 103 | 175 | 364 | 397 |

