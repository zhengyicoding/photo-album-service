# Results

Every load-test and chaos result in this repo goes here, each with its report path, commit, environment and date (CLAUDE.md). Numbers come only from the cited reports. Reports live under `chaos-bench/reports/<id>/`. That directory is gitignored, but the `report.md` and `report.json` of every report cited here are force-added. Per-request NDJSON and Gatling output stay local.

## M7b baseline (local), 2026-12-02

| | |
|---|---|
| Report | [`chaos-bench/reports/20261202T012537Z/report.md`](../chaos-bench/reports/20261202T012537Z/report.md) (`report.json` beside it) |
| Mode | **SCORED**, `./gradlew :chaos-bench:run --args="--target=local --all"` |
| Commit | `a381f3cf55d632f9fcff0e608d9f89f7f37e3585` (fill-once commit, clean tree) |
| Rubric | v1.1, `reference_rps` = 140, `target_rps` = 280 (fill-once, see below) |
| Date | 2026-12-02, 01:25:37Z to 02:59:14Z (UTC) |
| Flags | `photos.routing` = sync-only, `ids.mode` = identity, `insert.batching` = off (M4/M5 flags don't exist yet) |
| Environment | A single laptop: Apple M1 Pro (10 cores, 16 GB) running Docker Engine 29.9.3 under Docker Desktop (10 CPUs, 7.7 GiB for the VM). Docker compose runs 2 api replicas (768 MB, 1 CPU each) behind nginx 1.30.8, plus Postgres 16.16, LocalStack 4.14 and Toxiproxy 2.13.0. The api reaches Postgres and S3 through Toxiproxy. Gatling 3.16.1 runs embedded in the harness **on the same host**, so it competes with the stack for CPU. |
| Stack state | Fresh (`down -v`, `up -d --build --wait`) before the invocation. The pre-flight audit passed, then 1,000 albums were seeded. |

### Score

- **Core score: 97.3 / 110 (88.5%)**
- **Full score: 97.3 / 110**. It equals the core score because F5 and F6 are N/A: there's no async path under `photos.routing=sync-only`.

| Scenario | Points | Runs | Lost points |
|---|---|---|---|
| T1 throughput | 13.3 / 20 | 3 | T1 = 186.3 rps (median run), and 20 × 186.26 / 280 = 13.3 |
| L1 fixed-rate latency | 20 / 20 | 1 | |
| F1 kill one replica | 10 / 10 | 3 | |
| F2 Postgres down | 7 / 10 | 1 | `F2.fast_503` (3): p99 2102 ms against a limit of ≤ 1000 ms |
| F3 Postgres +200 ms | 10 / 10 | 1 | |
| F4 S3 +500 ms, then S3 down | 10 / 10 | 1 | |
| F5, F6 | N/A | 0 | Async path only; excluded from both totals |
| F7 5× spike | 10 / 10 | 1 | (see finding 4) |
| F8 bad-input flood | 10 / 10 | 1 | |
| F9 slow clients | 7 / 10 | 1 | `F9.threads_reclaimed` (3): every slow upload ran to completion (∞, limit ≤ 60 s) |

**T1 runs** (11 steps of 60 s from 25 rps, each 1.25× the last; a step passes on its scored 45 s):

| Run | T1 | Points | First failing step | Why it failed |
|---|---|---|---|---|
| 0 | 186.3 rps | 13.3 | 232.8 rps | reads p99 154 ms (limit < 50 ms), small_upload p99 542 ms (limit < 300 ms) |
| 1 (median) | 186.3 rps | 13.3 | 232.8 rps | small_upload p99 302 ms (limit < 300 ms) |
| 2 | 232.8 rps | 16.6 | 291.0 rps | reads p99 62 ms, small_upload p99 331 ms |

In all three runs, every step had 0.000% errors and an achieved rate of at least 99.9%. T1 is bounded by latency, not by errors or throughput.

**Measured values for the criteria that passed:**

| Scenario | Measured |
|---|---|
| L1 (0.70 × 140 = 98 rps, 600 s) | <ul><li>p99: album_get 5 ms, album_list 6 ms, album_create 56 ms, small_upload 82 ms</li><li>large_upload end-to-end p99: 396 ms</li><li>error gate passed</li></ul> |
| F1 (SIGKILL api-1, 3 runs) | <ul><li>error rate: 0.000%, 0.000% and 0.071%</li><li>last error 0 s, 0 s and 0.6 s after the kill</li></ul> |
| F2 | <ul><li>0 timeouts</li><li>100% of 5xx are 503 with `Retry-After`</li><li>recovery 0 s</li></ul> |
| F3 | <ul><li>reads 0.000% errors</li><li>no cascade (0.000%)</li><li>0 timeouts</li><li>recovery 0 s</li></ul> |
| F4 | <ul><li>reads 0.000% errors, p99 9 ms</li><li>0 timeouts</li><li>failing uploads p99 144 ms</li><li>recovery 0 s</li></ul> |
| F7 (spike to 2.50 × 140 = 350 rps for 30 s) | <ul><li>non-shed errors 0.000%</li><li>no shed responses</li><li>0 container exits</li><li>recovery 0 s</li></ul> |
| F8 | <ul><li>0 non-4xx flood responses</li><li>mix 0.000% errors</li><li>reads p99 7 ms</li></ul> |
| F9 | <ul><li>mix 0.000% errors</li><li>reads p99 7 ms</li><li>small_upload p99 98 ms</li></ul> |

### Audit, health and isolation

- **Audit: all 13 runs passed all 7 checks.** There were no audit failures to record.
  - At the last audit (F9), 46,540 objects under `photos/` matched 46,540 COMPLETED rows exactly.
  - No row was PENDING or EXPIRING at any audit.
  - No photo row lacked an album.
  - The invocation-wide `no_duplicates` check, at the last audit: 47,047 upload requests (slow uploads included) created 46,550 rows. 61 rows were unclaimed, within the allowance of 558 uploads that never returned a photo id to their client (uploads that failed in F2 and F4, and F9's slow uploads).
- **Health:** every run was ready before and after, on nginx and on both replicas. The slowest probe took 547 ms.
- **Quiesce:** every run quiesced within 0.42–0.64 s, on the first poll, with no quiesce findings.
- **INVALID re-runs:** none.

### Against the expectation

The expected baseline was about **50–70 / 110**. The measured **97.3** is well above it.

The two failures we predicted happened exactly as expected:
- F2 `fast_503`: about 2 s, which is Hikari's connection timeout.
- F9 `threads_reclaimed`: no server deadline.

The estimate's other assumed losses didn't happen:
- **T1 came in higher than assumed.** The fill-once `target_rps` comes from a calibration median (149 rps) that's below what the scored runs reached (186 to 233 rps). See finding 5.
- **F1, F3, F4 and F7 passed every criterion.** At this load the faults stayed contained:
  - nginx retries connection failures on the other replica.
  - The 200 ms Postgres latency stayed within the request budget.
  - The S3 failures came back as fast 503s.
  - The spike went above T1's latency knee for 30 s but caused no errors, and F7 has no latency criterion apart from shed responses.

The estimate was too pessimistic. The fault-tolerance score doesn't show the stack is robust in general (see findings 4 and 5).

### Findings (recorded, not fixed in the baseline PR)

1. **No request deadline: a timed-out request still gets processed.** In calibration `20261201T220550Z` (later discarded as a calibration because of harness bugs; its report isn't committed), upload `T1-1-11-153971` hit the client's 10 s timeout at 22:29:59Z. The server still processed it, about 110 s later, into photo `16643001` at 22:31:49Z.
   - Nothing bounds a request's total time on the server:
     - Tomcat's 10 s connection timeout only limits each read.
     - nginx streams the request body (`proxy_request_buffering off`).
     - The service never checks whether its client has gone away.
   - Under overload, the server keeps doing work nobody will read, and that work can land long after the client has given up.
   - The harness now quiesces between runs so this can't leak into the next run, but the service behavior is unchanged.
2. **F9 `threads_reclaimed` = ∞ (−3).** This finding has the same root cause as finding 1.
   - All 50 slow uploads (100 KiB at 1 KiB/s through nginx) ran to completion, about 100 s each. Then the remaining 50 replacement connections were stopped by the client at the end of the fault (`ran_to_completion` 50, `client_stopped` 50).
   - The server never closed a slow connection. Each one held a Tomcat thread for its whole duration.
   - The mix itself was unaffected (0.000% errors), because 50 threads fit in Tomcat's default pool (200 per replica; not overridden).
3. **F2 `fast_503` p99 = 2102 ms (−3).**
   - With Postgres unreachable, every DB-backed request waits out Hikari's 2 s `connectionTimeout` before answering 503 `DATABASE_UNAVAILABLE`. The fault-window p50 was 2003 ms.
   - The 503s are correct, and recovery is immediate, but they aren't fast. A shorter connection timeout or a circuit breaker would fix it. That's an M4 (Hikari) topic.
4. **F7 `shedding_is_fast` passed with no samples.**
   - The service has no load shedding. At 350 rps for 30 s it answered everything with 0 errors (fault-window p99 153 ms), so the "no shed responses at all also passes" clause applied.
   - These 10 points measure headroom at 2.5 × `reference_rps`, not a shedding mechanism.
   - The spike (350 rps) was above the T1 knee measured here (186–233 rps), but only for 30 s, and requests waited instead of failing. Nothing in the service would shed load under a longer or larger spike.
5. **T1 varies a lot on this laptop, and `reference_rps` is conservative.**
   - Across the 9 observed calibration runs, T1 ranged from 95 to 291 rps.
   - The committed calibration `20261201T235040Z` (commit `2fe5253`) measured 232.83, 149.01 and 95.37 rps, for a median of 149.01. That gives `reference_rps` 140 and `target_rps` 280 ([RUBRIC_CHANGELOG](../chaos-bench/RUBRIC_CHANGELOG.md)).
   - The scored runs here reached 186.3, 186.3 and 232.8.
   - Every T1 run in calibration and baseline stopped on latency (small_upload p99, and sometimes reads p99), never on errors. That's consistent with the load generator and the stack sharing one host's CPUs.
   - Consequences:
     - Run-to-run differences of about 1.25× (one T1 step) are noise here. Don't read them as regressions or improvements.
     - Every L1 and F scenario runs at fractions of a `reference_rps` that sits below this run's measured capacity.
   - The fill-once values stay as committed. They're never re-tuned.

### Calibration (fill-once input)

| | |
|---|---|
| Report | [`chaos-bench/reports/20261201T235040Z/report.md`](../chaos-bench/reports/20261201T235040Z/report.md), **NOT SCORED** (calibrate) |
| Commit | `2fe5253e433f249d0cdbf12ee5eebd161e0df1b9`, clean tree (the runtime code is identical to the baseline commit) |
| Date | 2026-12-01, 23:50:40Z to 2026-12-02 00:23:18Z (UTC) |
| Environment | Same as the baseline. The stack was reset (`down -v`, `up`, reseed) before each run. |
| T1 runs | 232.83, 149.01 and 95.37 rps. Median 149.01, so `reference_rps` = 140 and `target_rps` = 280. All 3 audits passed. |
