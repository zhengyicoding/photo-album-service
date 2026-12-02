# Chaos benchmark report 20261202T052953Z

| | |
|---|---|
| Mode | **SCORED** |
| Target | local |
| Commit | `3b4a52870dc653c01d7dfbe0804c81672bbe4dec` |
| Rubric | v1.1 |
| Flags | {insert.batching=off (flag not implemented yet), photos.routing=sync-only (routing flag not implemented yet), ids.mode=identity} |
| Environment | local docker compose: 2 api replicas (768 MB, 1 CPU) behind nginx, Postgres 16, LocalStack 4.14, Toxiproxy 2.13 |
| Started / finished | 2026-12-02T05:29:54.112992Z / 2026-12-02T06:12:11.784403Z |

## Score

- **Core score:** 36.8 / 110 (33.5%)
- **Full score:** 36.8 / 110 (33.5%)

| Scenario | Status | Points | Runs | Gate |
|---|---|---|---|---|
| T1 | SCORED | 6.8 / 20 | 3 |  |
| L1 | SCORED | 20 / 20 | 1 |  |
| F3 | SCORED | 10 / 10 | 1 |  |

## T1

**Run 0:** 2.8 points, T1 = 39.1 rps

| Step rps | Passed | Measured vs threshold |
|---|---|---|
| 25 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 14 ms < 50 ms; ✓ latency 76 ms < 300 ms; ✓ achieved_rate_ratio 100.000% ≥ 95.000% |
| 31.3 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 8 ms < 50 ms; ✓ latency 46 ms < 300 ms; ✓ achieved_rate_ratio 99.982% ≥ 95.000% |
| 39.1 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 9 ms < 50 ms; ✓ latency 100 ms < 300 ms; ✓ achieved_rate_ratio 100.017% ≥ 95.000% |
| 48.8 | **no** | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 37 ms < 50 ms; ✗ latency 350 ms < 300 ms; ✓ achieved_rate_ratio 99.984% ≥ 95.000% |

**Run 1:** 16.6 points, T1 = 232.8 rps

| Step rps | Passed | Measured vs threshold |
|---|---|---|
| 25 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 11 ms < 50 ms; ✓ latency 57 ms < 300 ms; ✓ achieved_rate_ratio 100.000% ≥ 95.000% |
| 31.3 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 9 ms < 50 ms; ✓ latency 52 ms < 300 ms; ✓ achieved_rate_ratio 99.982% ≥ 95.000% |
| 39.1 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 9 ms < 50 ms; ✓ latency 79 ms < 300 ms; ✓ achieved_rate_ratio 100.017% ≥ 95.000% |
| 48.8 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 9 ms < 50 ms; ✓ latency 61 ms < 300 ms; ✓ achieved_rate_ratio 99.984% ≥ 95.000% |
| 61.0 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 8 ms < 50 ms; ✓ latency 165 ms < 300 ms; ✓ achieved_rate_ratio 99.971% ≥ 95.000% |
| 76.3 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 6 ms < 50 ms; ✓ latency 75 ms < 300 ms; ✓ achieved_rate_ratio 99.969% ≥ 95.000% |
| 95.4 | yes | ✓ error_rate 0.023% ≤ 0.100%; ✓ latency 10 ms < 50 ms; ✓ latency 91 ms < 300 ms; ✓ achieved_rate_ratio 99.962% ≥ 95.000% |
| 119.2 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 5 ms < 50 ms; ✓ latency 99 ms < 300 ms; ✓ achieved_rate_ratio 99.992% ≥ 95.000% |
| 149.0 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 6 ms < 50 ms; ✓ latency 229 ms < 300 ms; ✓ achieved_rate_ratio 99.993% ≥ 95.000% |
| 186.3 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 14 ms < 50 ms; ✓ latency 238 ms < 300 ms; ✓ achieved_rate_ratio 100.004% ≥ 95.000% |
| 232.8 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 36 ms < 50 ms; ✓ latency 272 ms < 300 ms; ✓ achieved_rate_ratio 100.006% ≥ 95.000% |
| 291.0 | **no** | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 35 ms < 50 ms; ✗ latency 331 ms < 300 ms; ✓ achieved_rate_ratio 100.002% ≥ 95.000% |

**Run 2 (median):** 6.8 points, T1 = 95.4 rps

| Step rps | Passed | Measured vs threshold |
|---|---|---|
| 25 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 7 ms < 50 ms; ✓ latency 47 ms < 300 ms; ✓ achieved_rate_ratio 100.000% ≥ 95.000% |
| 31.3 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 6 ms < 50 ms; ✓ latency 43 ms < 300 ms; ✓ achieved_rate_ratio 99.982% ≥ 95.000% |
| 39.1 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 8 ms < 50 ms; ✓ latency 108 ms < 300 ms; ✓ achieved_rate_ratio 100.017% ≥ 95.000% |
| 48.8 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 8 ms < 50 ms; ✓ latency 67 ms < 300 ms; ✓ achieved_rate_ratio 99.984% ≥ 95.000% |
| 61.0 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 7 ms < 50 ms; ✓ latency 193 ms < 300 ms; ✓ achieved_rate_ratio 99.971% ≥ 95.000% |
| 76.3 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 6 ms < 50 ms; ✓ latency 123 ms < 300 ms; ✓ achieved_rate_ratio 99.969% ≥ 95.000% |
| 95.4 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 6 ms < 50 ms; ✓ latency 251 ms < 300 ms; ✓ achieved_rate_ratio 99.985% ≥ 95.000% |
| 119.2 | **no** | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 6 ms < 50 ms; ✗ latency 479 ms < 300 ms; ✓ achieved_rate_ratio 99.992% ≥ 95.000% |

Audit, run 0: passed

- ✓ albums_readable: 2332 created albums read back
- ✓ completed_uploads_stored: 882 uploads that got 201
- ✓ accepted_uploads_final: 0 uploads that got 202
- ✓ nothing_in_flight: no PENDING or EXPIRING rows
- ✓ final_keys_match_completed: 882 objects under photos/, 882 COMPLETED rows
- ✓ no_duplicates: 882 upload requests this invocation, 882 rows created, 0 unclaimed ≤ 0 uploads without a photo id
- ✓ rows_reference_albums: photo rows without album: 0

Health, run 0: before ready in 258 ms {api-1=200, api-2=200, lb=200}, after ready in 421 ms {api-1=200, api-2=200, lb=200}

Quiesce, run 0: quiesced in 0.5 s (1 polls)

Latency, step_0_25.0rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1125 | 0 | 5 | 39 | 151 | 291 |
| album_get | 644 | 0 | 4 | 11 | 13 | 15 |
| album_list | 174 | 0 | 5 | 14 | 15 | 16 |
| album_create | 188 | 0 | 6 | 13 | 107 | 149 |
| small_upload | 94 | 0 | 31 | 56 | 76 | 76 |
| large_upload | 25 | 0 | 128 | 254 | 291 | 291 |

Latency, step_1_31.25rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1406 | 0 | 3 | 28 | 128 | 255 |
| album_get | 803 | 0 | 3 | 6 | 8 | 23 |
| album_list | 210 | 0 | 3 | 8 | 13 | 21 |
| album_create | 240 | 0 | 4 | 7 | 11 | 122 |
| small_upload | 121 | 0 | 26 | 37 | 46 | 49 |
| large_upload | 32 | 0 | 115 | 247 | 255 | 255 |

Latency, step_2_39.06rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1758 | 0 | 2 | 28 | 146 | 329 |
| album_get | 1030 | 0 | 2 | 6 | 9 | 43 |
| album_list | 258 | 0 | 3 | 6 | 9 | 32 |
| album_create | 279 | 0 | 3 | 10 | 142 | 184 |
| small_upload | 154 | 0 | 24 | 38 | 100 | 121 |
| large_upload | 37 | 0 | 135 | 265 | 329 | 329 |

Latency, step_3_48.83rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 2197 | 0 | 2 | 35 | 172 | 770 |
| album_get | 1319 | 0 | 2 | 8 | 43 | 125 |
| album_list | 323 | 0 | 2 | 8 | 26 | 75 |
| album_create | 333 | 0 | 3 | 11 | 60 | 184 |
| small_upload | 175 | 0 | 28 | 118 | 350 | 770 |
| large_upload | 47 | 0 | 125 | 358 | 431 | 431 |

Audit, run 1: passed

- ✓ albums_readable: 13243 created albums read back
- ✓ completed_uploads_stored: 8231 uploads that got 201
- ✓ accepted_uploads_final: 0 uploads that got 202
- ✓ nothing_in_flight: no PENDING or EXPIRING rows
- ✓ final_keys_match_completed: 9114 objects under photos/, 9114 COMPLETED rows
- ✓ no_duplicates: 9114 upload requests this invocation, 9114 rows created, 1 unclaimed ≤ 1 uploads without a photo id
- ✓ rows_reference_albums: photo rows without album: 0

Health, run 1: before ready in 227 ms {api-1=200, api-2=200, lb=200}, after ready in 372 ms {api-1=200, api-2=200, lb=200}

Quiesce, run 1: quiesced in 0.5 s (1 polls)

Latency, step_0_25.0rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1125 | 0 | 3 | 37 | 163 | 250 |
| album_get | 644 | 0 | 2 | 7 | 11 | 37 |
| album_list | 173 | 0 | 3 | 7 | 9 | 16 |
| album_create | 189 | 0 | 4 | 11 | 52 | 89 |
| small_upload | 94 | 0 | 31 | 51 | 57 | 57 |
| large_upload | 25 | 0 | 128 | 230 | 250 | 250 |

Latency, step_1_31.25rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1406 | 0 | 3 | 35 | 131 | 233 |
| album_get | 803 | 0 | 2 | 6 | 8 | 14 |
| album_list | 210 | 0 | 3 | 7 | 9 | 10 |
| album_create | 240 | 0 | 3 | 10 | 13 | 139 |
| small_upload | 121 | 0 | 31 | 49 | 52 | 52 |
| large_upload | 32 | 0 | 123 | 209 | 233 | 233 |

Latency, step_2_39.06rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1758 | 0 | 2 | 34 | 121 | 239 |
| album_get | 1031 | 0 | 2 | 6 | 8 | 20 |
| album_list | 258 | 0 | 2 | 7 | 10 | 20 |
| album_create | 279 | 0 | 3 | 8 | 11 | 85 |
| small_upload | 153 | 0 | 29 | 55 | 79 | 184 |
| large_upload | 37 | 0 | 119 | 209 | 239 | 239 |

Latency, step_3_48.83rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 2197 | 0 | 2 | 32 | 114 | 364 |
| album_get | 1319 | 0 | 1 | 6 | 9 | 25 |
| album_list | 323 | 0 | 2 | 7 | 9 | 13 |
| album_create | 333 | 0 | 3 | 9 | 45 | 154 |
| small_upload | 175 | 0 | 27 | 49 | 61 | 196 |
| large_upload | 47 | 0 | 101 | 185 | 364 | 364 |

Latency, step_4_61.04rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 2746 | 0 | 2 | 28 | 113 | 280 |
| album_get | 1654 | 0 | 1 | 5 | 8 | 39 |
| album_list | 403 | 0 | 2 | 5 | 7 | 12 |
| album_create | 414 | 0 | 2 | 7 | 70 | 117 |
| small_upload | 217 | 0 | 24 | 52 | 165 | 186 |
| large_upload | 58 | 0 | 99 | 239 | 280 | 280 |

Latency, step_5_76.29rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 3432 | 0 | 1 | 25 | 99 | 367 |
| album_get | 2060 | 0 | 1 | 3 | 6 | 17 |
| album_list | 508 | 0 | 1 | 4 | 7 | 14 |
| album_create | 525 | 0 | 2 | 5 | 16 | 131 |
| small_upload | 273 | 0 | 21 | 43 | 75 | 179 |
| large_upload | 66 | 0 | 97 | 278 | 367 | 367 |

Latency, step_6_95.37rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 4291 | 1 | 1 | 26 | 112 | 427 |
| album_get | 2597 | 0 | 1 | 3 | 10 | 106 |
| album_list | 628 | 0 | 1 | 4 | 10 | 211 |
| album_create | 658 | 0 | 2 | 6 | 74 | 147 |
| small_upload | 327 | 0 | 22 | 43 | 91 | 139 |
| large_upload | 81 | 1 | 101 | 245 | 427 | 427 |

Latency, step_7_119.21rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 5364 | 0 | 1 | 24 | 111 | 304 |
| album_get | 3266 | 0 | 1 | 2 | 5 | 57 |
| album_list | 782 | 0 | 1 | 3 | 9 | 50 |
| album_create | 790 | 0 | 1 | 5 | 69 | 187 |
| small_upload | 421 | 0 | 21 | 46 | 99 | 211 |
| large_upload | 105 | 0 | 98 | 245 | 294 | 304 |

Latency, step_8_149.01rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 6705 | 0 | 1 | 24 | 131 | 709 |
| album_get | 4074 | 0 | 1 | 2 | 6 | 112 |
| album_list | 979 | 0 | 1 | 3 | 11 | 73 |
| album_create | 984 | 0 | 1 | 3 | 118 | 371 |
| small_upload | 531 | 0 | 20 | 45 | 229 | 414 |
| large_upload | 137 | 0 | 107 | 245 | 668 | 709 |

Latency, step_9_186.26rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 8382 | 0 | 1 | 23 | 144 | 537 |
| album_get | 5029 | 0 | 1 | 2 | 13 | 179 |
| album_list | 1255 | 0 | 1 | 3 | 19 | 169 |
| album_create | 1244 | 0 | 1 | 5 | 170 | 256 |
| small_upload | 680 | 0 | 18 | 55 | 238 | 404 |
| large_upload | 174 | 0 | 106 | 410 | 510 | 537 |

Latency, step_10_232.83rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 10478 | 0 | 1 | 29 | 155 | 513 |
| album_get | 6271 | 0 | 1 | 3 | 39 | 153 |
| album_list | 1549 | 0 | 1 | 3 | 30 | 95 |
| album_create | 1561 | 0 | 1 | 7 | 161 | 286 |
| small_upload | 877 | 0 | 19 | 87 | 272 | 365 |
| large_upload | 220 | 0 | 110 | 302 | 480 | 513 |

Latency, step_11_291.04rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 13097 | 0 | 1 | 30 | 178 | 823 |
| album_get | 7858 | 0 | 1 | 3 | 33 | 297 |
| album_list | 1954 | 0 | 1 | 4 | 51 | 238 |
| album_create | 1946 | 0 | 1 | 6 | 202 | 505 |
| small_upload | 1063 | 0 | 19 | 101 | 331 | 605 |
| large_upload | 276 | 0 | 116 | 390 | 603 | 823 |

Audit, run 2: passed

- ✓ albums_readable: 5543 created albums read back
- ✓ completed_uploads_stored: 2974 uploads that got 201
- ✓ accepted_uploads_final: 0 uploads that got 202
- ✓ nothing_in_flight: no PENDING or EXPIRING rows
- ✓ final_keys_match_completed: 12088 objects under photos/, 12088 COMPLETED rows
- ✓ no_duplicates: 12088 upload requests this invocation, 12088 rows created, 1 unclaimed ≤ 1 uploads without a photo id
- ✓ rows_reference_albums: photo rows without album: 0

Health, run 2: before ready in 213 ms {api-1=200, api-2=200, lb=200}, after ready in 461 ms {api-1=200, api-2=200, lb=200}

Quiesce, run 2: quiesced in 0.5 s (1 polls)

Latency, step_0_25.0rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1125 | 0 | 3 | 24 | 116 | 183 |
| album_get | 643 | 0 | 2 | 5 | 7 | 11 |
| album_list | 174 | 0 | 3 | 6 | 7 | 7 |
| album_create | 189 | 0 | 4 | 6 | 52 | 116 |
| small_upload | 94 | 0 | 20 | 29 | 47 | 47 |
| large_upload | 25 | 0 | 102 | 150 | 183 | 183 |

Latency, step_1_31.25rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1406 | 0 | 3 | 23 | 108 | 236 |
| album_get | 804 | 0 | 2 | 4 | 6 | 24 |
| album_list | 210 | 0 | 2 | 5 | 6 | 7 |
| album_create | 240 | 0 | 3 | 6 | 20 | 236 |
| small_upload | 121 | 0 | 20 | 29 | 43 | 76 |
| large_upload | 31 | 0 | 104 | 159 | 166 | 166 |

Latency, step_2_39.06rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1758 | 0 | 2 | 32 | 114 | 189 |
| album_get | 1030 | 0 | 1 | 5 | 8 | 46 |
| album_list | 258 | 0 | 2 | 6 | 12 | 16 |
| album_create | 279 | 0 | 2 | 7 | 31 | 118 |
| small_upload | 154 | 0 | 26 | 46 | 108 | 111 |
| large_upload | 37 | 0 | 103 | 188 | 189 | 189 |

Latency, step_3_48.83rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 2197 | 0 | 2 | 29 | 107 | 236 |
| album_get | 1318 | 0 | 1 | 5 | 8 | 110 |
| album_list | 323 | 0 | 2 | 6 | 7 | 67 |
| album_create | 334 | 0 | 2 | 7 | 39 | 124 |
| small_upload | 175 | 0 | 24 | 47 | 67 | 138 |
| large_upload | 47 | 0 | 97 | 204 | 236 | 236 |

Latency, step_4_61.04rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 2746 | 0 | 1 | 28 | 110 | 356 |
| album_get | 1656 | 0 | 1 | 5 | 7 | 41 |
| album_list | 402 | 0 | 1 | 5 | 7 | 16 |
| album_create | 413 | 0 | 2 | 7 | 53 | 162 |
| small_upload | 217 | 0 | 24 | 46 | 193 | 211 |
| large_upload | 58 | 0 | 88 | 161 | 356 | 356 |

Latency, step_5_76.29rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 3432 | 0 | 1 | 26 | 112 | 443 |
| album_get | 2061 | 0 | 1 | 4 | 6 | 40 |
| album_list | 508 | 0 | 1 | 5 | 6 | 41 |
| album_create | 525 | 0 | 2 | 6 | 116 | 443 |
| small_upload | 272 | 0 | 21 | 42 | 123 | 192 |
| large_upload | 66 | 0 | 90 | 165 | 191 | 191 |

Latency, step_6_95.37rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 4291 | 0 | 1 | 24 | 118 | 677 |
| album_get | 2597 | 0 | 1 | 3 | 6 | 27 |
| album_list | 628 | 0 | 1 | 4 | 8 | 30 |
| album_create | 657 | 0 | 1 | 6 | 191 | 448 |
| small_upload | 327 | 0 | 21 | 46 | 251 | 458 |
| large_upload | 82 | 0 | 91 | 175 | 677 | 677 |

Latency, step_7_119.21rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 5364 | 0 | 1 | 24 | 138 | 582 |
| album_get | 3266 | 0 | 1 | 3 | 5 | 101 |
| album_list | 782 | 0 | 1 | 4 | 12 | 85 |
| album_create | 790 | 0 | 1 | 5 | 320 | 559 |
| small_upload | 421 | 0 | 20 | 44 | 479 | 582 |
| large_upload | 105 | 0 | 95 | 197 | 331 | 347 |


## L1

**Run 0 (median):** 20 points

| Criterion | Points | Measured vs threshold |
|---|---|---|
| L1.album_get | 5 / 5 | ✓ latency 5 ms < 50 ms |
| L1.album_list | 4 / 4 | ✓ latency 6 ms < 50 ms |
| L1.album_create | 3 / 3 | ✓ latency 47 ms < 100 ms |
| L1.small_upload | 5 / 5 | ✓ latency 127 ms < 300 ms |
| L1.large_upload | 3 / 3 | ✓ end_to_end_latency 391 ms < 2000 ms |

Audit, run 0: passed

- ✓ albums_readable: 10665 created albums read back
- ✓ completed_uploads_stored: 6453 uploads that got 201
- ✓ accepted_uploads_final: 0 uploads that got 202
- ✓ nothing_in_flight: no PENDING or EXPIRING rows
- ✓ final_keys_match_completed: 18541 objects under photos/, 18541 COMPLETED rows
- ✓ no_duplicates: 18541 upload requests this invocation, 18541 rows created, 1 unclaimed ≤ 1 uploads without a photo id
- ✓ rows_reference_albums: photo rows without album: 0

Health, run 0: before ready in 216 ms {api-1=200, api-2=200, lb=200}, after ready in 348 ms {api-1=200, api-2=200, lb=200}

Quiesce, run 0: quiesced in 0.5 s (1 polls)

Latency, scored (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 58800 | 0 | 1 | 23 | 114 | 622 |
| album_get | 35472 | 0 | 1 | 3 | 5 | 148 |
| album_list | 8675 | 0 | 1 | 4 | 6 | 170 |
| album_create | 8770 | 0 | 1 | 5 | 47 | 432 |
| small_upload | 4711 | 0 | 20 | 41 | 127 | 444 |
| large_upload | 1172 | 0 | 100 | 198 | 391 | 622 |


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
- ✓ final_keys_match_completed: 20673 objects under photos/, 20673 COMPLETED rows
- ✓ no_duplicates: 20673 upload requests this invocation, 20673 rows created, 1 unclaimed ≤ 1 uploads without a photo id
- ✓ rows_reference_albums: photo rows without album: 0

Health, run 0: before ready in 214 ms {api-1=200, api-2=200, lb=200}, after ready in 426 ms {api-1=200, api-2=200, lb=200}

Quiesce, run 0: quiesced in 0.4 s (1 polls)

Latency, pre_fault (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 8393 | 0 | 1 | 25 | 111 | 337 |
| album_get | 5048 | 0 | 1 | 4 | 7 | 87 |
| album_list | 1255 | 0 | 1 | 5 | 8 | 32 |
| album_create | 1257 | 0 | 2 | 6 | 49 | 270 |
| small_upload | 668 | 0 | 22 | 43 | 143 | 337 |
| large_upload | 165 | 0 | 92 | 168 | 203 | 261 |

Latency, fault (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 4201 | 0 | 203 | 660 | 776 | 1011 |
| album_get | 2510 | 0 | 202 | 263 | 309 | 406 |
| album_list | 592 | 0 | 202 | 261 | 311 | 405 |
| album_create | 636 | 0 | 203 | 275 | 403 | 447 |
| small_upload | 364 | 0 | 636 | 789 | 884 | 960 |
| large_upload | 99 | 0 | 724 | 868 | 1011 | 1011 |

Latency, post_fault (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 8406 | 0 | 1 | 24 | 106 | 407 |
| album_get | 5048 | 0 | 1 | 4 | 6 | 68 |
| album_list | 1281 | 0 | 1 | 4 | 6 | 55 |
| album_create | 1241 | 0 | 2 | 6 | 19 | 211 |
| small_upload | 658 | 0 | 21 | 42 | 51 | 247 |
| large_upload | 178 | 0 | 93 | 157 | 304 | 407 |

