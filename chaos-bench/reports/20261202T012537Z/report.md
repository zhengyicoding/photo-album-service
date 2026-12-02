# Chaos benchmark report 20261202T012537Z

| | |
|---|---|
| Mode | **SCORED** |
| Target | local |
| Commit | `a381f3cf55d632f9fcff0e608d9f89f7f37e3585` |
| Rubric | v1.1 |
| Flags | {insert.batching=off (M4 flag not implemented yet), ids.mode=identity (M4 flag not implemented yet), photos.routing=sync-only (routing flag not implemented yet)} |
| Environment | local docker compose: 2 api replicas (768 MB, 1 CPU) behind nginx, Postgres 16, LocalStack 4.14, Toxiproxy 2.13 |
| Started / finished | 2026-12-02T01:25:37.220661Z / 2026-12-02T02:59:14.512152Z |

## Score

- **Core score:** 97.3 / 110 (88.5%)
- **Full score:** 97.3 / 110 (88.5%)

| Scenario | Status | Points | Runs | Gate |
|---|---|---|---|---|
| T1 | SCORED | 13.3 / 20 | 3 |  |
| L1 | SCORED | 20 / 20 | 1 |  |
| F1 | SCORED | 10 / 10 | 3 |  |
| F2 | SCORED | 7 / 10 | 1 |  |
| F3 | SCORED | 10 / 10 | 1 |  |
| F4 | SCORED | 10 / 10 | 1 |  |
| F5 | N/A | N/A | 0 |  |
| F6 | N/A | N/A | 0 |  |
| F7 | SCORED | 10 / 10 | 1 |  |
| F8 | SCORED | 10 / 10 | 1 |  |
| F9 | SCORED | 7 / 10 | 1 |  |

## T1

**Run 0:** 13.3 points, T1 = 186.3 rps

| Step rps | Passed | Measured vs threshold |
|---|---|---|
| 25 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 16 ms < 50 ms; ✓ latency 67 ms < 300 ms; ✓ achieved_rate_ratio 100.000% ≥ 95.000% |
| 31.3 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 11 ms < 50 ms; ✓ latency 88 ms < 300 ms; ✓ achieved_rate_ratio 99.982% ≥ 95.000% |
| 39.1 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 10 ms < 50 ms; ✓ latency 153 ms < 300 ms; ✓ achieved_rate_ratio 100.017% ≥ 95.000% |
| 48.8 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 12 ms < 50 ms; ✓ latency 137 ms < 300 ms; ✓ achieved_rate_ratio 99.984% ≥ 95.000% |
| 61.0 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 7 ms < 50 ms; ✓ latency 57 ms < 300 ms; ✓ achieved_rate_ratio 99.971% ≥ 95.000% |
| 76.3 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 7 ms < 50 ms; ✓ latency 188 ms < 300 ms; ✓ achieved_rate_ratio 99.969% ≥ 95.000% |
| 95.4 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 7 ms < 50 ms; ✓ latency 59 ms < 300 ms; ✓ achieved_rate_ratio 99.985% ≥ 95.000% |
| 119.2 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 5 ms < 50 ms; ✓ latency 93 ms < 300 ms; ✓ achieved_rate_ratio 99.992% ≥ 95.000% |
| 149.0 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 8 ms < 50 ms; ✓ latency 134 ms < 300 ms; ✓ achieved_rate_ratio 99.993% ≥ 95.000% |
| 186.3 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 39 ms < 50 ms; ✓ latency 260 ms < 300 ms; ✓ achieved_rate_ratio 100.004% ≥ 95.000% |
| 232.8 | **no** | ✓ error_rate 0.000% ≤ 0.100%; ✗ latency 154 ms < 50 ms; ✗ latency 542 ms < 300 ms; ✓ achieved_rate_ratio 99.920% ≥ 95.000% |

**Run 1 (median):** 13.3 points, T1 = 186.3 rps

| Step rps | Passed | Measured vs threshold |
|---|---|---|
| 25 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 9 ms < 50 ms; ✓ latency 69 ms < 300 ms; ✓ achieved_rate_ratio 100.000% ≥ 95.000% |
| 31.3 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 11 ms < 50 ms; ✓ latency 58 ms < 300 ms; ✓ achieved_rate_ratio 99.982% ≥ 95.000% |
| 39.1 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 8 ms < 50 ms; ✓ latency 65 ms < 300 ms; ✓ achieved_rate_ratio 100.017% ≥ 95.000% |
| 48.8 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 9 ms < 50 ms; ✓ latency 128 ms < 300 ms; ✓ achieved_rate_ratio 99.984% ≥ 95.000% |
| 61.0 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 10 ms < 50 ms; ✓ latency 50 ms < 300 ms; ✓ achieved_rate_ratio 99.971% ≥ 95.000% |
| 76.3 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 8 ms < 50 ms; ✓ latency 80 ms < 300 ms; ✓ achieved_rate_ratio 99.969% ≥ 95.000% |
| 95.4 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 9 ms < 50 ms; ✓ latency 200 ms < 300 ms; ✓ achieved_rate_ratio 99.985% ≥ 95.000% |
| 119.2 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 7 ms < 50 ms; ✓ latency 212 ms < 300 ms; ✓ achieved_rate_ratio 99.992% ≥ 95.000% |
| 149.0 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 21 ms < 50 ms; ✓ latency 277 ms < 300 ms; ✓ achieved_rate_ratio 99.993% ≥ 95.000% |
| 186.3 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 20 ms < 50 ms; ✓ latency 262 ms < 300 ms; ✓ achieved_rate_ratio 100.004% ≥ 95.000% |
| 232.8 | **no** | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 32 ms < 50 ms; ✗ latency 302 ms < 300 ms; ✓ achieved_rate_ratio 99.997% ≥ 95.000% |

**Run 2:** 16.6 points, T1 = 232.8 rps

| Step rps | Passed | Measured vs threshold |
|---|---|---|
| 25 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 10 ms < 50 ms; ✓ latency 207 ms < 300 ms; ✓ achieved_rate_ratio 100.000% ≥ 95.000% |
| 31.3 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 9 ms < 50 ms; ✓ latency 48 ms < 300 ms; ✓ achieved_rate_ratio 99.982% ≥ 95.000% |
| 39.1 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 9 ms < 50 ms; ✓ latency 54 ms < 300 ms; ✓ achieved_rate_ratio 100.017% ≥ 95.000% |
| 48.8 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 9 ms < 50 ms; ✓ latency 91 ms < 300 ms; ✓ achieved_rate_ratio 99.984% ≥ 95.000% |
| 61.0 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 7 ms < 50 ms; ✓ latency 45 ms < 300 ms; ✓ achieved_rate_ratio 99.971% ≥ 95.000% |
| 76.3 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 8 ms < 50 ms; ✓ latency 49 ms < 300 ms; ✓ achieved_rate_ratio 99.969% ≥ 95.000% |
| 95.4 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 7 ms < 50 ms; ✓ latency 53 ms < 300 ms; ✓ achieved_rate_ratio 99.985% ≥ 95.000% |
| 119.2 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 6 ms < 50 ms; ✓ latency 281 ms < 300 ms; ✓ achieved_rate_ratio 99.992% ≥ 95.000% |
| 149.0 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 7 ms < 50 ms; ✓ latency 210 ms < 300 ms; ✓ achieved_rate_ratio 99.993% ≥ 95.000% |
| 186.3 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 12 ms < 50 ms; ✓ latency 236 ms < 300 ms; ✓ achieved_rate_ratio 100.004% ≥ 95.000% |
| 232.8 | yes | ✓ error_rate 0.000% ≤ 0.100%; ✓ latency 17 ms < 50 ms; ✓ latency 221 ms < 300 ms; ✓ achieved_rate_ratio 99.987% ≥ 95.000% |
| 291.0 | **no** | ✓ error_rate 0.000% ≤ 0.100%; ✗ latency 62 ms < 50 ms; ✗ latency 331 ms < 300 ms; ✓ achieved_rate_ratio 100.002% ≥ 95.000% |

Audit, run 0: passed

- ✓ albums_readable: 10641 created albums read back
- ✓ completed_uploads_stored: 6456 uploads that got 201
- ✓ accepted_uploads_final: 0 uploads that got 202
- ✓ nothing_in_flight: no PENDING or EXPIRING rows
- ✓ final_keys_match_completed: 6456 objects under photos/, 6456 COMPLETED rows
- ✓ no_duplicates: 6456 upload requests this invocation, 6456 rows created, 0 unclaimed ≤ 0 uploads without a photo id
- ✓ rows_reference_albums: photo rows without album: 0

Health, run 0: before ready in 229 ms {lb=200, api-2=200, api-1=200}, after ready in 438 ms {lb=200, api-2=200, api-1=200}

Quiesce, run 0: quiesced in 0.6 s (1 polls)

Latency, step_0_25.0rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1125 | 0 | 5 | 40 | 174 | 370 |
| album_get | 644 | 0 | 4 | 11 | 14 | 126 |
| album_list | 174 | 0 | 5 | 13 | 23 | 71 |
| album_create | 188 | 0 | 5 | 14 | 55 | 83 |
| small_upload | 94 | 0 | 32 | 56 | 67 | 67 |
| large_upload | 25 | 0 | 150 | 285 | 370 | 370 |

Latency, step_1_31.25rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1406 | 0 | 3 | 38 | 162 | 360 |
| album_get | 803 | 0 | 3 | 8 | 10 | 23 |
| album_list | 210 | 0 | 3 | 10 | 13 | 54 |
| album_create | 240 | 0 | 4 | 12 | 18 | 135 |
| small_upload | 121 | 0 | 33 | 54 | 88 | 130 |
| large_upload | 32 | 0 | 148 | 262 | 360 | 360 |

Latency, step_2_39.06rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1758 | 0 | 3 | 35 | 151 | 298 |
| album_get | 1030 | 0 | 2 | 7 | 9 | 81 |
| album_list | 258 | 0 | 3 | 7 | 12 | 30 |
| album_create | 279 | 0 | 3 | 9 | 12 | 160 |
| small_upload | 154 | 0 | 29 | 49 | 153 | 163 |
| large_upload | 37 | 0 | 136 | 271 | 298 | 298 |

Latency, step_3_48.83rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 2197 | 0 | 2 | 32 | 146 | 322 |
| album_get | 1319 | 0 | 2 | 6 | 12 | 113 |
| album_list | 323 | 0 | 2 | 7 | 10 | 42 |
| album_create | 333 | 0 | 3 | 9 | 31 | 180 |
| small_upload | 175 | 0 | 28 | 49 | 137 | 182 |
| large_upload | 47 | 0 | 121 | 276 | 322 | 322 |

Latency, step_4_61.04rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 2746 | 0 | 2 | 29 | 106 | 235 |
| album_get | 1654 | 0 | 1 | 5 | 7 | 25 |
| album_list | 403 | 0 | 2 | 5 | 7 | 29 |
| album_create | 414 | 0 | 2 | 7 | 60 | 121 |
| small_upload | 217 | 0 | 25 | 45 | 57 | 160 |
| large_upload | 58 | 0 | 87 | 220 | 235 | 235 |

Latency, step_5_76.29rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 3432 | 0 | 1 | 26 | 113 | 338 |
| album_get | 2060 | 0 | 1 | 4 | 6 | 26 |
| album_list | 509 | 0 | 1 | 5 | 9 | 50 |
| album_create | 524 | 0 | 2 | 6 | 45 | 185 |
| small_upload | 273 | 0 | 23 | 42 | 188 | 285 |
| large_upload | 66 | 0 | 104 | 241 | 338 | 338 |

Latency, step_6_95.37rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 4291 | 0 | 1 | 24 | 113 | 302 |
| album_get | 2597 | 0 | 1 | 3 | 7 | 26 |
| album_list | 627 | 0 | 1 | 4 | 9 | 20 |
| album_create | 659 | 0 | 2 | 6 | 76 | 171 |
| small_upload | 327 | 0 | 22 | 42 | 59 | 156 |
| large_upload | 81 | 0 | 107 | 234 | 302 | 302 |

Latency, step_7_119.21rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 5364 | 0 | 1 | 23 | 112 | 384 |
| album_get | 3268 | 0 | 1 | 2 | 6 | 177 |
| album_list | 781 | 0 | 1 | 3 | 5 | 39 |
| album_create | 789 | 0 | 1 | 4 | 20 | 120 |
| small_upload | 421 | 0 | 21 | 38 | 93 | 180 |
| large_upload | 105 | 0 | 95 | 292 | 356 | 384 |

Latency, step_8_149.01rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 6705 | 0 | 1 | 24 | 121 | 490 |
| album_get | 4063 | 0 | 1 | 2 | 8 | 34 |
| album_list | 987 | 0 | 1 | 3 | 9 | 86 |
| album_create | 985 | 0 | 1 | 5 | 90 | 225 |
| small_upload | 536 | 0 | 20 | 41 | 134 | 238 |
| large_upload | 134 | 0 | 97 | 312 | 457 | 490 |

Latency, step_9_186.26rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 8382 | 0 | 1 | 28 | 165 | 821 |
| album_get | 5027 | 0 | 1 | 3 | 41 | 433 |
| album_list | 1255 | 0 | 1 | 4 | 36 | 379 |
| album_create | 1245 | 0 | 1 | 7 | 157 | 441 |
| small_upload | 680 | 0 | 20 | 60 | 260 | 592 |
| large_upload | 175 | 0 | 114 | 424 | 690 | 821 |

Latency, step_10_232.83rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 10469 | 0 | 1 | 45 | 300 | 900 |
| album_get | 6267 | 0 | 1 | 6 | 154 | 474 |
| album_list | 1547 | 0 | 1 | 8 | 186 | 440 |
| album_create | 1560 | 0 | 1 | 26 | 437 | 711 |
| small_upload | 875 | 0 | 21 | 132 | 542 | 684 |
| large_upload | 220 | 0 | 119 | 509 | 742 | 900 |

Audit, run 1: passed

- ✓ albums_readable: 10641 created albums read back
- ✓ completed_uploads_stored: 6456 uploads that got 201
- ✓ accepted_uploads_final: 0 uploads that got 202
- ✓ nothing_in_flight: no PENDING or EXPIRING rows
- ✓ final_keys_match_completed: 12912 objects under photos/, 12912 COMPLETED rows
- ✓ no_duplicates: 12912 upload requests this invocation, 12912 rows created, 0 unclaimed ≤ 0 uploads without a photo id
- ✓ rows_reference_albums: photo rows without album: 0

Health, run 1: before ready in 223 ms {lb=200, api-2=200, api-1=200}, after ready in 413 ms {lb=200, api-2=200, api-1=200}

Quiesce, run 1: quiesced in 0.5 s (1 polls)

Latency, step_0_25.0rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1125 | 0 | 3 | 34 | 103 | 230 |
| album_get | 643 | 0 | 2 | 7 | 9 | 29 |
| album_list | 174 | 0 | 3 | 8 | 14 | 15 |
| album_create | 189 | 0 | 4 | 10 | 18 | 68 |
| small_upload | 94 | 0 | 28 | 48 | 69 | 69 |
| large_upload | 25 | 0 | 103 | 178 | 230 | 230 |

Latency, step_1_31.25rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1406 | 0 | 3 | 28 | 109 | 255 |
| album_get | 803 | 0 | 2 | 7 | 9 | 19 |
| album_list | 210 | 0 | 2 | 8 | 11 | 11 |
| album_create | 240 | 0 | 3 | 9 | 26 | 35 |
| small_upload | 121 | 0 | 23 | 46 | 58 | 99 |
| large_upload | 32 | 0 | 99 | 191 | 255 | 255 |

Latency, step_2_39.06rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1758 | 0 | 2 | 29 | 109 | 224 |
| album_get | 1030 | 0 | 2 | 6 | 8 | 19 |
| album_list | 258 | 0 | 2 | 7 | 9 | 13 |
| album_create | 279 | 0 | 2 | 9 | 17 | 44 |
| small_upload | 154 | 0 | 24 | 49 | 65 | 75 |
| large_upload | 37 | 0 | 109 | 222 | 224 | 224 |

Latency, step_3_48.83rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 2197 | 0 | 2 | 28 | 110 | 304 |
| album_get | 1318 | 0 | 1 | 6 | 9 | 115 |
| album_list | 323 | 0 | 2 | 6 | 9 | 12 |
| album_create | 334 | 0 | 2 | 8 | 12 | 23 |
| small_upload | 175 | 0 | 23 | 50 | 128 | 177 |
| large_upload | 47 | 0 | 92 | 183 | 304 | 304 |

Latency, step_4_61.04rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 2746 | 0 | 2 | 27 | 99 | 256 |
| album_get | 1654 | 0 | 1 | 5 | 9 | 23 |
| album_list | 403 | 0 | 2 | 6 | 12 | 37 |
| album_create | 414 | 0 | 2 | 7 | 35 | 113 |
| small_upload | 217 | 0 | 24 | 42 | 50 | 66 |
| large_upload | 58 | 0 | 90 | 180 | 256 | 256 |

Latency, step_5_76.29rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 3432 | 0 | 1 | 24 | 96 | 235 |
| album_get | 2060 | 0 | 1 | 4 | 8 | 31 |
| album_list | 508 | 0 | 1 | 5 | 9 | 97 |
| album_create | 525 | 0 | 2 | 6 | 32 | 90 |
| small_upload | 273 | 0 | 21 | 43 | 80 | 100 |
| large_upload | 66 | 0 | 96 | 172 | 235 | 235 |

Latency, step_6_95.37rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 4291 | 0 | 1 | 23 | 113 | 557 |
| album_get | 2597 | 0 | 1 | 3 | 9 | 120 |
| album_list | 627 | 0 | 1 | 4 | 14 | 56 |
| album_create | 659 | 0 | 1 | 5 | 150 | 308 |
| small_upload | 327 | 0 | 19 | 45 | 200 | 367 |
| large_upload | 81 | 0 | 83 | 231 | 557 | 557 |

Latency, step_7_119.21rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 5364 | 0 | 1 | 22 | 111 | 448 |
| album_get | 3267 | 0 | 1 | 3 | 7 | 62 |
| album_list | 781 | 0 | 1 | 3 | 6 | 80 |
| album_create | 790 | 0 | 1 | 5 | 101 | 420 |
| small_upload | 421 | 0 | 19 | 39 | 212 | 448 |
| large_upload | 105 | 0 | 91 | 221 | 301 | 368 |

Latency, step_8_149.01rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 6705 | 0 | 1 | 26 | 144 | 708 |
| album_get | 4073 | 0 | 1 | 3 | 21 | 110 |
| album_list | 980 | 0 | 1 | 4 | 23 | 97 |
| album_create | 984 | 0 | 1 | 17 | 255 | 444 |
| small_upload | 531 | 0 | 19 | 60 | 277 | 507 |
| large_upload | 137 | 0 | 106 | 296 | 543 | 708 |

Latency, step_9_186.26rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 8382 | 0 | 1 | 24 | 149 | 654 |
| album_get | 5029 | 0 | 1 | 3 | 21 | 186 |
| album_list | 1255 | 0 | 1 | 3 | 17 | 170 |
| album_create | 1244 | 0 | 1 | 7 | 239 | 497 |
| small_upload | 680 | 0 | 19 | 47 | 262 | 570 |
| large_upload | 174 | 0 | 111 | 277 | 525 | 654 |

Latency, step_10_232.83rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 10477 | 0 | 1 | 28 | 169 | 605 |
| album_get | 6273 | 0 | 1 | 3 | 36 | 223 |
| album_list | 1547 | 0 | 1 | 3 | 28 | 211 |
| album_create | 1561 | 0 | 1 | 9 | 220 | 436 |
| small_upload | 876 | 0 | 19 | 94 | 302 | 536 |
| large_upload | 220 | 0 | 113 | 313 | 560 | 605 |

Audit, run 2: passed

- ✓ albums_readable: 13243 created albums read back
- ✓ completed_uploads_stored: 8232 uploads that got 201
- ✓ accepted_uploads_final: 0 uploads that got 202
- ✓ nothing_in_flight: no PENDING or EXPIRING rows
- ✓ final_keys_match_completed: 21144 objects under photos/, 21144 COMPLETED rows
- ✓ no_duplicates: 21144 upload requests this invocation, 21144 rows created, 0 unclaimed ≤ 0 uploads without a photo id
- ✓ rows_reference_albums: photo rows without album: 0

Health, run 2: before ready in 239 ms {lb=200, api-2=200, api-1=200}, after ready in 422 ms {lb=200, api-2=200, api-1=200}

Quiesce, run 2: quiesced in 0.5 s (1 polls)

Latency, step_0_25.0rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1125 | 0 | 3 | 31 | 130 | 207 |
| album_get | 643 | 0 | 2 | 7 | 10 | 17 |
| album_list | 174 | 0 | 3 | 7 | 10 | 11 |
| album_create | 189 | 0 | 3 | 9 | 18 | 33 |
| small_upload | 94 | 0 | 27 | 47 | 207 | 207 |
| large_upload | 25 | 0 | 121 | 161 | 196 | 196 |

Latency, step_1_31.25rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1406 | 0 | 2 | 29 | 108 | 193 |
| album_get | 803 | 0 | 2 | 7 | 9 | 33 |
| album_list | 210 | 0 | 2 | 7 | 9 | 10 |
| album_create | 240 | 0 | 3 | 8 | 12 | 45 |
| small_upload | 121 | 0 | 25 | 45 | 48 | 107 |
| large_upload | 32 | 0 | 97 | 171 | 193 | 193 |

Latency, step_2_39.06rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 1758 | 0 | 2 | 28 | 113 | 216 |
| album_get | 1030 | 0 | 1 | 6 | 9 | 26 |
| album_list | 258 | 0 | 2 | 6 | 9 | 13 |
| album_create | 279 | 0 | 2 | 9 | 39 | 77 |
| small_upload | 154 | 0 | 24 | 45 | 54 | 75 |
| large_upload | 37 | 0 | 111 | 180 | 216 | 216 |

Latency, step_3_48.83rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 2197 | 0 | 2 | 29 | 103 | 201 |
| album_get | 1318 | 0 | 1 | 6 | 9 | 28 |
| album_list | 323 | 0 | 2 | 6 | 8 | 11 |
| album_create | 334 | 0 | 2 | 7 | 18 | 87 |
| small_upload | 175 | 0 | 23 | 47 | 91 | 92 |
| large_upload | 47 | 0 | 93 | 198 | 201 | 201 |

Latency, step_4_61.04rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 2746 | 0 | 1 | 26 | 98 | 253 |
| album_get | 1654 | 0 | 1 | 5 | 7 | 54 |
| album_list | 403 | 0 | 1 | 5 | 7 | 37 |
| album_create | 414 | 0 | 2 | 7 | 56 | 253 |
| small_upload | 217 | 0 | 21 | 40 | 45 | 47 |
| large_upload | 58 | 0 | 78 | 177 | 184 | 184 |

Latency, step_5_76.29rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 3432 | 0 | 1 | 24 | 102 | 311 |
| album_get | 2060 | 0 | 1 | 4 | 8 | 116 |
| album_list | 508 | 0 | 1 | 5 | 7 | 39 |
| album_create | 525 | 0 | 2 | 6 | 77 | 311 |
| small_upload | 273 | 0 | 21 | 38 | 49 | 53 |
| large_upload | 66 | 0 | 96 | 188 | 293 | 293 |

Latency, step_6_95.37rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 4291 | 0 | 1 | 23 | 97 | 353 |
| album_get | 2597 | 0 | 1 | 4 | 7 | 115 |
| album_list | 628 | 0 | 1 | 4 | 8 | 20 |
| album_create | 657 | 0 | 1 | 7 | 64 | 164 |
| small_upload | 327 | 0 | 20 | 40 | 53 | 155 |
| large_upload | 82 | 0 | 90 | 243 | 353 | 353 |

Latency, step_7_119.21rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 5364 | 0 | 1 | 22 | 125 | 717 |
| album_get | 3266 | 0 | 1 | 3 | 6 | 59 |
| album_list | 782 | 0 | 1 | 3 | 7 | 39 |
| album_create | 790 | 0 | 1 | 5 | 295 | 570 |
| small_upload | 421 | 0 | 19 | 43 | 281 | 594 |
| large_upload | 105 | 0 | 87 | 308 | 644 | 717 |

Latency, step_8_149.01rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 6705 | 0 | 1 | 22 | 126 | 573 |
| album_get | 4074 | 0 | 1 | 2 | 7 | 144 |
| album_list | 978 | 0 | 1 | 3 | 7 | 90 |
| album_create | 984 | 0 | 1 | 4 | 125 | 353 |
| small_upload | 532 | 0 | 18 | 44 | 210 | 269 |
| large_upload | 137 | 0 | 97 | 210 | 372 | 573 |

Latency, step_9_186.26rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 8382 | 0 | 1 | 23 | 142 | 560 |
| album_get | 5028 | 0 | 1 | 2 | 12 | 98 |
| album_list | 1255 | 0 | 1 | 3 | 10 | 120 |
| album_create | 1245 | 0 | 1 | 7 | 256 | 384 |
| small_upload | 680 | 0 | 18 | 43 | 236 | 468 |
| large_upload | 174 | 0 | 104 | 268 | 498 | 560 |

Latency, step_10_232.83rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 10476 | 0 | 1 | 25 | 144 | 607 |
| album_get | 6272 | 0 | 1 | 2 | 18 | 204 |
| album_list | 1547 | 0 | 1 | 3 | 16 | 58 |
| album_create | 1561 | 0 | 1 | 7 | 185 | 368 |
| small_upload | 876 | 0 | 18 | 51 | 221 | 324 |
| large_upload | 220 | 0 | 112 | 298 | 465 | 607 |

Latency, step_11_291.04rps (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 13097 | 0 | 1 | 41 | 189 | 863 |
| album_get | 7859 | 0 | 1 | 11 | 65 | 318 |
| album_list | 1954 | 0 | 1 | 9 | 50 | 321 |
| album_create | 1946 | 0 | 1 | 26 | 186 | 418 |
| small_upload | 1062 | 0 | 20 | 134 | 331 | 575 |
| large_upload | 276 | 0 | 121 | 532 | 775 | 863 |


## L1

**Run 0 (median):** 20 points

| Criterion | Points | Measured vs threshold |
|---|---|---|
| L1.album_get | 5 / 5 | ✓ latency 5 ms < 50 ms |
| L1.album_list | 4 / 4 | ✓ latency 6 ms < 50 ms |
| L1.album_create | 3 / 3 | ✓ latency 56 ms < 100 ms |
| L1.small_upload | 5 / 5 | ✓ latency 82 ms < 300 ms |
| L1.large_upload | 3 / 3 | ✓ end_to_end_latency 396 ms < 2000 ms |

Audit, run 0: passed

- ✓ albums_readable: 10665 created albums read back
- ✓ completed_uploads_stored: 6453 uploads that got 201
- ✓ accepted_uploads_final: 0 uploads that got 202
- ✓ nothing_in_flight: no PENDING or EXPIRING rows
- ✓ final_keys_match_completed: 27597 objects under photos/, 27597 COMPLETED rows
- ✓ no_duplicates: 27597 upload requests this invocation, 27597 rows created, 0 unclaimed ≤ 0 uploads without a photo id
- ✓ rows_reference_albums: photo rows without album: 0

Health, run 0: before ready in 219 ms {lb=200, api-2=200, api-1=200}, after ready in 408 ms {lb=200, api-2=200, api-1=200}

Quiesce, run 0: quiesced in 0.5 s (1 polls)

Latency, scored (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 58799 | 0 | 1 | 22 | 111 | 580 |
| album_get | 35471 | 0 | 1 | 3 | 5 | 108 |
| album_list | 8674 | 0 | 1 | 4 | 6 | 127 |
| album_create | 8771 | 0 | 1 | 5 | 56 | 252 |
| small_upload | 4711 | 0 | 19 | 37 | 82 | 433 |
| large_upload | 1172 | 0 | 99 | 207 | 396 | 580 |


## F1

**Run 0:** 10 points

| Criterion | Points | Measured vs threshold |
|---|---|---|
| F1.error_rate | 5 / 5 | ✓ error_rate 0.000% < 1.000% |
| F1.spike_duration | 5 / 5 | ✓ last_error_offset 0 s ≤ 5 s |

**Run 1 (median):** 10 points

| Criterion | Points | Measured vs threshold |
|---|---|---|
| F1.error_rate | 5 / 5 | ✓ error_rate 0.000% < 1.000% |
| F1.spike_duration | 5 / 5 | ✓ last_error_offset 0 s ≤ 5 s |

**Run 2:** 10 points

| Criterion | Points | Measured vs threshold |
|---|---|---|
| F1.error_rate | 5 / 5 | ✓ error_rate 0.071% < 1.000% |
| F1.spike_duration | 5 / 5 | ✓ last_error_offset 0.6 s ≤ 5 s |

Audit, run 0: passed

- ✓ albums_readable: 3813 created albums read back
- ✓ completed_uploads_stored: 1911 uploads that got 201
- ✓ accepted_uploads_final: 0 uploads that got 202
- ✓ nothing_in_flight: no PENDING or EXPIRING rows
- ✓ final_keys_match_completed: 29508 objects under photos/, 29508 COMPLETED rows
- ✓ no_duplicates: 29508 upload requests this invocation, 29508 rows created, 0 unclaimed ≤ 0 uploads without a photo id
- ✓ rows_reference_albums: photo rows without album: 0

Health, run 0: before ready in 281 ms {lb=200, api-2=200, api-1=200}, after ready in 330 ms {lb=200, api-2=200, api-1=200}

Quiesce, run 0: quiesced in 0.5 s (1 polls)

Latency, pre_fault (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 8394 | 0 | 1 | 25 | 105 | 390 |
| album_get | 5048 | 0 | 1 | 4 | 7 | 80 |
| album_list | 1255 | 0 | 1 | 5 | 8 | 29 |
| album_create | 1257 | 0 | 2 | 6 | 11 | 198 |
| small_upload | 669 | 0 | 21 | 42 | 80 | 272 |
| large_upload | 165 | 0 | 99 | 199 | 382 | 390 |

Latency, fault (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 2632 | 0 | 1 | 23 | 116 | 482 |
| album_get | 1560 | 0 | 1 | 4 | 6 | 25 |
| album_list | 395 | 0 | 1 | 5 | 7 | 13 |
| album_create | 392 | 0 | 1 | 6 | 68 | 170 |
| small_upload | 224 | 0 | 19 | 38 | 109 | 293 |
| large_upload | 61 | 0 | 102 | 164 | 482 | 482 |

Latency, post_fault (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 7874 | 0 | 1 | 27 | 119 | 844 |
| album_get | 4741 | 0 | 1 | 4 | 8 | 121 |
| album_list | 1177 | 0 | 2 | 5 | 13 | 71 |
| album_create | 1164 | 0 | 2 | 7 | 47 | 300 |
| small_upload | 628 | 0 | 22 | 46 | 169 | 844 |
| large_upload | 164 | 0 | 101 | 220 | 448 | 758 |

Audit, run 1: passed

- ✓ albums_readable: 3813 created albums read back
- ✓ completed_uploads_stored: 1911 uploads that got 201
- ✓ accepted_uploads_final: 0 uploads that got 202
- ✓ nothing_in_flight: no PENDING or EXPIRING rows
- ✓ final_keys_match_completed: 31419 objects under photos/, 31419 COMPLETED rows
- ✓ no_duplicates: 31419 upload requests this invocation, 31419 rows created, 0 unclaimed ≤ 0 uploads without a photo id
- ✓ rows_reference_albums: photo rows without album: 0

Health, run 1: before ready in 204 ms {lb=200, api-2=200, api-1=200}, after ready in 384 ms {lb=200, api-2=200, api-1=200}

Quiesce, run 1: quiesced in 0.5 s (1 polls)

Latency, pre_fault (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 8394 | 0 | 1 | 25 | 118 | 490 |
| album_get | 5048 | 0 | 1 | 4 | 6 | 121 |
| album_list | 1255 | 0 | 1 | 4 | 6 | 152 |
| album_create | 1257 | 0 | 2 | 7 | 67 | 266 |
| small_upload | 669 | 0 | 22 | 41 | 104 | 288 |
| large_upload | 165 | 0 | 99 | 198 | 440 | 490 |

Latency, fault (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 2633 | 0 | 1 | 23 | 113 | 387 |
| album_get | 1561 | 0 | 1 | 4 | 10 | 48 |
| album_list | 395 | 0 | 1 | 5 | 10 | 19 |
| album_create | 392 | 0 | 1 | 6 | 21 | 109 |
| small_upload | 224 | 0 | 19 | 43 | 74 | 102 |
| large_upload | 61 | 0 | 105 | 184 | 387 | 387 |

Latency, post_fault (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 7873 | 0 | 2 | 26 | 116 | 520 |
| album_get | 4740 | 0 | 1 | 4 | 9 | 99 |
| album_list | 1177 | 0 | 2 | 5 | 8 | 36 |
| album_create | 1164 | 0 | 2 | 7 | 57 | 218 |
| small_upload | 628 | 0 | 22 | 40 | 70 | 520 |
| large_upload | 164 | 0 | 102 | 195 | 365 | 405 |

Audit, run 2: passed

- ✓ albums_readable: 3813 created albums read back
- ✓ completed_uploads_stored: 1905 uploads that got 201
- ✓ accepted_uploads_final: 0 uploads that got 202
- ✓ nothing_in_flight: no PENDING or EXPIRING rows
- ✓ final_keys_match_completed: 33325 objects under photos/, 33325 COMPLETED rows
- ✓ no_duplicates: 33330 upload requests this invocation, 33330 rows created, 6 unclaimed ≤ 6 uploads without a photo id
- ✓ rows_reference_albums: photo rows without album: 0

Health, run 2: before ready in 210 ms {lb=200, api-2=200, api-1=200}, after ready in 332 ms {lb=200, api-2=200, api-1=200}

Quiesce, run 2: quiesced in 0.5 s (1 polls)

Latency, pre_fault (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 8394 | 3 | 1 | 25 | 112 | 723 |
| album_get | 5048 | 0 | 1 | 4 | 7 | 77 |
| album_list | 1255 | 0 | 1 | 5 | 8 | 42 |
| album_create | 1257 | 0 | 2 | 6 | 11 | 503 |
| small_upload | 669 | 1 | 22 | 43 | 93 | 583 |
| large_upload | 165 | 2 | 104 | 204 | 624 | 723 |

Latency, fault (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 2603 | 3 | 1 | 23 | 135 | 553 |
| album_get | 1546 | 0 | 1 | 4 | 7 | 34 |
| album_list | 390 | 0 | 1 | 5 | 13 | 18 |
| album_create | 388 | 0 | 2 | 7 | 149 | 335 |
| small_upload | 218 | 2 | 20 | 42 | 322 | 553 |
| large_upload | 61 | 1 | 102 | 232 | 521 | 521 |

Latency, post_fault (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 7903 | 0 | 2 | 25 | 114 | 535 |
| album_get | 4755 | 0 | 1 | 4 | 7 | 120 |
| album_list | 1182 | 0 | 2 | 5 | 10 | 92 |
| album_create | 1168 | 0 | 2 | 7 | 25 | 249 |
| small_upload | 634 | 0 | 22 | 43 | 65 | 535 |
| large_upload | 164 | 0 | 99 | 232 | 410 | 472 |


## F2

**Run 0 (median):** 7 points

| Criterion | Points | Measured vs threshold |
|---|---|---|
| F2.no_hung_requests | 2 / 2 | ✓ timeout_count 0 count = 0 count |
| F2.fast_503 | 0 / 3 | ✗ latency 2102 ms ≤ 1000 ms |
| F2.errors_are_503 | 1 / 1 | ✓ fraction_5xx_503_with_retry_after 100.000% = 100.000% |
| F2.recovery | 4 / 4 | ✓ recovery_time 0 s ≤ 10 s |

Audit, run 0: passed

- ✓ albums_readable: 3514 created albums read back
- ✓ completed_uploads_stored: 1696 uploads that got 201
- ✓ accepted_uploads_final: 0 uploads that got 202
- ✓ nothing_in_flight: no PENDING or EXPIRING rows
- ✓ final_keys_match_completed: 35021 objects under photos/, 35021 COMPLETED rows
- ✓ no_duplicates: 35241 upload requests this invocation, 35026 rows created, 6 unclaimed ≤ 221 uploads without a photo id
- ✓ rows_reference_albums: photo rows without album: 0

Health, run 0: before ready in 213 ms {lb=200, api-2=200, api-1=200}, after ready in 369 ms {lb=200, api-2=200, api-1=200}

Quiesce, run 0: quiesced in 0.4 s (1 polls)

Latency, pre_fault (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 8394 | 0 | 1 | 25 | 106 | 381 |
| album_get | 5048 | 0 | 1 | 4 | 7 | 78 |
| album_list | 1255 | 0 | 1 | 5 | 7 | 45 |
| album_create | 1257 | 0 | 2 | 7 | 53 | 166 |
| small_upload | 669 | 0 | 22 | 42 | 71 | 225 |
| large_upload | 165 | 0 | 94 | 207 | 288 | 381 |

Latency, fault (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 2102 | 1980 | 2003 | 2019 | 2100 | 2263 |
| album_get | 1253 | 1177 | 2003 | 2010 | 2092 | 2244 |
| album_list | 307 | 289 | 2003 | 2008 | 2016 | 2158 |
| album_create | 311 | 299 | 2003 | 2011 | 2086 | 2165 |
| small_upload | 177 | 162 | 2010 | 2021 | 2137 | 2263 |
| large_upload | 54 | 53 | 2059 | 2118 | 2247 | 2247 |

Latency, post_fault (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 8404 | 0 | 1 | 25 | 118 | 316 |
| album_get | 5048 | 0 | 1 | 4 | 7 | 235 |
| album_list | 1265 | 0 | 1 | 5 | 8 | 239 |
| album_create | 1245 | 0 | 2 | 7 | 30 | 295 |
| small_upload | 675 | 0 | 22 | 43 | 77 | 173 |
| large_upload | 171 | 0 | 100 | 176 | 293 | 316 |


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
- ✓ final_keys_match_completed: 37153 objects under photos/, 37153 COMPLETED rows
- ✓ no_duplicates: 37373 upload requests this invocation, 37158 rows created, 6 unclaimed ≤ 221 uploads without a photo id
- ✓ rows_reference_albums: photo rows without album: 0

Health, run 0: before ready in 222 ms {lb=200, api-2=200, api-1=200}, after ready in 317 ms {lb=200, api-2=200, api-1=200}

Quiesce, run 0: quiesced in 0.4 s (1 polls)

Latency, pre_fault (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 8392 | 0 | 1 | 25 | 98 | 300 |
| album_get | 5048 | 0 | 1 | 4 | 6 | 42 |
| album_list | 1254 | 0 | 1 | 5 | 8 | 29 |
| album_create | 1257 | 0 | 2 | 6 | 14 | 70 |
| small_upload | 668 | 0 | 22 | 41 | 51 | 131 |
| large_upload | 165 | 0 | 98 | 196 | 291 | 300 |

Latency, fault (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 4202 | 0 | 202 | 651 | 768 | 1220 |
| album_get | 2510 | 0 | 202 | 247 | 283 | 447 |
| album_list | 593 | 0 | 202 | 258 | 309 | 410 |
| album_create | 636 | 0 | 203 | 253 | 278 | 403 |
| small_upload | 364 | 0 | 636 | 765 | 820 | 1203 |
| large_upload | 99 | 0 | 723 | 852 | 1220 | 1220 |

Latency, post_fault (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 8406 | 0 | 1 | 25 | 111 | 298 |
| album_get | 5048 | 0 | 1 | 5 | 7 | 65 |
| album_list | 1281 | 0 | 1 | 5 | 9 | 47 |
| album_create | 1241 | 0 | 2 | 7 | 12 | 111 |
| small_upload | 658 | 0 | 22 | 44 | 98 | 152 |
| large_upload | 178 | 0 | 98 | 219 | 250 | 298 |


## F4

**Run 0 (median):** 10 points

| Criterion | Points | Measured vs threshold |
|---|---|---|
| F4.reads_unaffected_errors | 3 / 3 | ✓ error_rate 0.000% ≤ 0.100% |
| F4.reads_unaffected_latency | 2 / 2 | ✓ latency 9 ms < 50 ms |
| F4.no_hung_requests | 2 / 2 | ✓ timeout_count 0 count = 0 count |
| F4.uploads_fail_fast | 2 / 2 | ✓ latency 144 ms ≤ 1000 ms |
| F4.recovery | 1 / 1 | ✓ recovery_time 0 s ≤ 10 s |

Audit, run 0: passed

- ✓ albums_readable: 4134 created albums read back
- ✓ completed_uploads_stored: 1895 uploads that got 201
- ✓ accepted_uploads_final: 0 uploads that got 202
- ✓ nothing_in_flight: no PENDING or EXPIRING rows
- ✓ final_keys_match_completed: 39048 objects under photos/, 39048 COMPLETED rows
- ✓ no_duplicates: 39505 upload requests this invocation, 39058 rows created, 11 unclaimed ≤ 458 uploads without a photo id
- ✓ rows_reference_albums: photo rows without album: 0

Health, run 0: before ready in 206 ms {lb=200, api-2=200, api-1=200}, after ready in 547 ms {lb=200, api-2=200, api-1=200}

Quiesce, run 0: quiesced in 0.5 s (1 polls)

Latency, pre_fault (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 8391 | 0 | 1 | 24 | 92 | 2090 |
| album_get | 5048 | 0 | 1 | 4 | 9 | 90 |
| album_list | 1254 | 0 | 1 | 5 | 8 | 119 |
| album_create | 1256 | 0 | 2 | 6 | 18 | 79 |
| small_upload | 668 | 0 | 21 | 41 | 51 | 68 |
| large_upload | 165 | 0 | 92 | 214 | 625 | 2090 |

Latency, fault (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 4202 | 237 | 1 | 1515 | 2076 | 2187 |
| album_get | 2509 | 0 | 1 | 4 | 10 | 153 |
| album_list | 593 | 0 | 1 | 5 | 8 | 77 |
| album_create | 637 | 0 | 2 | 6 | 17 | 126 |
| small_upload | 364 | 192 | 112 | 1539 | 1637 | 1696 |
| large_upload | 99 | 45 | 2041 | 2174 | 2187 | 2187 |

Latency, post_fault (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 8407 | 0 | 1 | 25 | 111 | 300 |
| album_get | 5049 | 0 | 1 | 4 | 6 | 80 |
| album_list | 1281 | 0 | 1 | 5 | 7 | 41 |
| album_create | 1241 | 0 | 2 | 6 | 10 | 154 |
| small_upload | 658 | 0 | 22 | 42 | 67 | 140 |
| large_upload | 178 | 0 | 102 | 207 | 267 | 300 |


## F7

**Run 0 (median):** 10 points

| Criterion | Points | Measured vs threshold |
|---|---|---|
| F7.no_unshed_errors | 4 / 4 | ✓ non_shed_error_rate 0.000% ≤ 1.000% |
| F7.shedding_is_fast | 2 / 2 | ✓ latency n/a ≤ 250 ms (no samples (passes)) |
| F7.no_crash | 2 / 2 | ✓ container_exit_count 0 count = 0 count |
| F7.recovery | 2 / 2 | ✓ recovery_time 0 s ≤ 10 s |

Audit, run 0: passed

- ✓ albums_readable: 5076 created albums read back
- ✓ completed_uploads_stored: 2749 uploads that got 201
- ✓ accepted_uploads_final: 0 uploads that got 202
- ✓ nothing_in_flight: no PENDING or EXPIRING rows
- ✓ final_keys_match_completed: 41797 objects under photos/, 41797 COMPLETED rows
- ✓ no_duplicates: 42254 upload requests this invocation, 41807 rows created, 11 unclaimed ≤ 458 uploads without a photo id
- ✓ rows_reference_albums: photo rows without album: 0

Health, run 0: before ready in 239 ms {lb=200, api-2=200, api-1=200}, after ready in 321 ms {lb=200, api-2=200, api-1=200}

Quiesce, run 0: quiesced in 0.5 s (1 polls)

Latency, pre_fault (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 8393 | 0 | 1 | 24 | 103 | 328 |
| album_get | 5048 | 0 | 1 | 4 | 6 | 30 |
| album_list | 1255 | 0 | 1 | 5 | 7 | 24 |
| album_create | 1257 | 0 | 2 | 6 | 14 | 208 |
| small_upload | 668 | 0 | 21 | 41 | 95 | 263 |
| large_upload | 165 | 0 | 95 | 192 | 273 | 328 |

Latency, fault (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 10471 | 0 | 1 | 35 | 153 | 421 |
| album_get | 6279 | 0 | 1 | 4 | 38 | 232 |
| album_list | 1568 | 0 | 1 | 4 | 38 | 120 |
| album_create | 1550 | 0 | 1 | 34 | 81 | 206 |
| small_upload | 849 | 0 | 20 | 81 | 231 | 402 |
| large_upload | 225 | 0 | 126 | 308 | 394 | 421 |

Latency, post_fault (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 8436 | 0 | 1 | 25 | 102 | 276 |
| album_get | 5110 | 0 | 1 | 4 | 6 | 72 |
| album_list | 1215 | 0 | 1 | 5 | 7 | 38 |
| album_create | 1269 | 0 | 2 | 6 | 37 | 102 |
| small_upload | 672 | 0 | 21 | 40 | 52 | 104 |
| large_upload | 170 | 0 | 98 | 218 | 274 | 276 |


## F8

**Run 0 (median):** 10 points

| Criterion | Points | Measured vs threshold |
|---|---|---|
| F8.always_4xx | 5 / 5 | ✓ non_4xx_count 0 count = 0 count |
| F8.mix_unaffected | 3 / 3 | ✓ error_rate 0.000% ≤ 0.100% |
| F8.reads_unaffected | 2 / 2 | ✓ latency 7 ms < 50 ms |

Audit, run 0: passed

- ✓ albums_readable: 4134 created albums read back
- ✓ completed_uploads_stored: 2132 uploads that got 201
- ✓ accepted_uploads_final: 0 uploads that got 202
- ✓ nothing_in_flight: no PENDING or EXPIRING rows
- ✓ final_keys_match_completed: 43929 objects under photos/, 43929 COMPLETED rows
- ✓ no_duplicates: 44386 upload requests this invocation, 43939 rows created, 11 unclaimed ≤ 458 uploads without a photo id
- ✓ rows_reference_albums: photo rows without album: 0

Health, run 0: before ready in 222 ms {lb=200, api-2=200, api-1=200}, after ready in 359 ms {lb=200, api-2=200, api-1=200}

Quiesce, run 0: quiesced in 0.6 s (1 polls)

Latency, pre_fault (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 8393 | 0 | 1 | 24 | 97 | 281 |
| album_get | 5048 | 0 | 1 | 4 | 8 | 43 |
| album_list | 1255 | 0 | 1 | 5 | 7 | 32 |
| album_create | 1257 | 0 | 2 | 6 | 12 | 69 |
| small_upload | 668 | 0 | 21 | 42 | 56 | 125 |
| large_upload | 165 | 0 | 97 | 189 | 244 | 281 |

Latency, fault (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 4201 | 0 | 1 | 24 | 114 | 526 |
| album_get | 2510 | 0 | 1 | 3 | 6 | 38 |
| album_list | 592 | 0 | 1 | 4 | 7 | 18 |
| album_create | 636 | 0 | 2 | 6 | 31 | 97 |
| small_upload | 364 | 0 | 20 | 41 | 83 | 510 |
| large_upload | 99 | 0 | 102 | 229 | 526 | 526 |

Latency, post_fault (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 8406 | 0 | 1 | 23 | 109 | 335 |
| album_get | 5048 | 0 | 1 | 4 | 6 | 112 |
| album_list | 1281 | 0 | 1 | 5 | 7 | 13 |
| album_create | 1241 | 0 | 2 | 6 | 12 | 100 |
| small_upload | 658 | 0 | 21 | 41 | 63 | 162 |
| large_upload | 178 | 0 | 101 | 218 | 282 | 335 |


## F9

**Run 0 (median):** 7 points

| Criterion | Points | Measured vs threshold |
|---|---|---|
| F9.mix_unaffected | 4 / 4 | ✓ error_rate 0.000% ≤ 0.100% |
| F9.latency_unaffected | 3 / 3 | ✓ latency 7 ms < 50 ms; ✓ latency 98 ms < 300 ms |
| F9.threads_reclaimed | 0 / 3 | ✗ slow_client_server_end ∞ ≤ 60 s |

Audit, run 0: passed

- ✓ albums_readable: 4734 created albums read back
- ✓ completed_uploads_stored: 2561 uploads that got 201
- ✓ accepted_uploads_final: 0 uploads that got 202
- ✓ nothing_in_flight: no PENDING or EXPIRING rows
- ✓ final_keys_match_completed: 46540 objects under photos/, 46540 COMPLETED rows
- ✓ no_duplicates: 47047 upload requests this invocation, 46550 rows created, 61 unclaimed ≤ 558 uploads without a photo id
- ✓ rows_reference_albums: photo rows without album: 0

Health, run 0: before ready in 253 ms {lb=200, api-2=200, api-1=200}, after ready in 414 ms {lb=200, api-2=200, api-1=200}

Quiesce, run 0: quiesced in 0.4 s (1 polls)

Latency, pre_fault (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 8392 | 0 | 1 | 25 | 110 | 379 |
| album_get | 5048 | 0 | 1 | 4 | 6 | 141 |
| album_list | 1254 | 0 | 1 | 5 | 9 | 170 |
| album_create | 1257 | 0 | 2 | 7 | 25 | 94 |
| small_upload | 668 | 0 | 22 | 44 | 83 | 218 |
| large_upload | 165 | 0 | 88 | 211 | 369 | 379 |

Latency, fault (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 8403 | 0 | 1 | 25 | 117 | 457 |
| album_get | 5029 | 0 | 1 | 4 | 7 | 41 |
| album_list | 1250 | 0 | 1 | 5 | 8 | 67 |
| album_create | 1243 | 0 | 2 | 6 | 21 | 81 |
| small_upload | 694 | 0 | 20 | 42 | 98 | 246 |
| large_upload | 187 | 0 | 107 | 223 | 304 | 457 |

Latency, post_fault (ms; large_upload = accept latency):

| Class | n | errors | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|
| all | 8405 | 0 | 1 | 25 | 108 | 363 |
| album_get | 5083 | 0 | 1 | 4 | 8 | 93 |
| album_list | 1241 | 0 | 1 | 6 | 15 | 117 |
| album_create | 1234 | 0 | 2 | 7 | 20 | 93 |
| small_upload | 678 | 0 | 22 | 46 | 82 | 185 |
| large_upload | 169 | 0 | 105 | 219 | 277 | 363 |

