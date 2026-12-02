# Results

Every load-test and chaos result in this repo goes here, each with its report path, commit, environment and date (CLAUDE.md). Numbers come only from the cited reports. Chaos reports live under `chaos-bench/reports/<id>/` and load-test reports under `load-tests/reports/<id>/`. Both directories are gitignored, but the summary files of every report cited here are force-added: `report.md` and `report.json` for chaos; `summary.md`, `summary.json`, `pg_stat_statements.tsv` and `top-cpu-before.txt` for load tests. Per-request rows and Gatling output stay local.

## M4 InsertHeavy: `ids.mode` identity vs. hilo (local), 2026-12-02

| | identity | hilo |
|---|---|---|
| Report | [`load-tests/reports/20261202T040457Z/summary.md`](../load-tests/reports/20261202T040457Z/summary.md) | [`load-tests/reports/20261202T041358Z/summary.md`](../load-tests/reports/20261202T041358Z/summary.md) |
| Measured window (UTC) | 2026-12-02, ends 04:08 | 2026-12-02, ends 04:17 |
| `IDS_MODE` on both replicas | identity | hilo |

- **Commit:** `f98b7187a9f96a2ed9bc443edbb8a94bf7423295`, with a clean tree for both runs. Its runtime code is identical to `3f6ff4a`, which adds the flag; `f98b718` changes docs only.
- **Command:** `load-tests/insert-heavy.sh 120 180`. It runs a 30 s warm-up at 120 req/s (not measured), then `pg_stat_statements_reset()`, then the measured run of 120 req/s for 180 s.
- **Load:** an open model of 50% album creates and 50% uploads of a 20 KiB PNG into 100 seeded albums. The op sequence and bytes come from a fixed seed, so both runs sent the same requests. Each request gets one attempt, with a 10 s timeout.
- **Environment:**
  - Same laptop as the M7b baseline (Apple M1 Pro, 16 GB, Docker Engine 29.9.3, Docker Desktop with 10 CPUs and 7.7 GiB).
  - Plain compose stack (no Toxiproxy): 2 api replicas (768 MB, 1 CPU each) behind nginx, plus Postgres 16.16 and LocalStack 4.14.
  - pg_stat_statements has been enabled in the compose Postgres since M1 (`shared_preload_libraries`, `track=all`), so the baseline ran with the same Postgres configuration.
  - Gatling 3.16.1 ran on the same host.
- **Preparation:**
  - The user restarted Docker Desktop once, manually, before the pair. The local MySQL server, which was using about 90% of a CPU, was stopped before it.
  - Per run: `down -v --remove-orphans`, `up --build --wait`, a 300 s idle wait, then the run under `caffeinate -i`. The machine was on AC power (100%, charged) and `pmset -g therm` recorded no thermal or performance warning.

**Deviations, recorded, not fixed (the runs were kept as they are):**
1. **Postgres wasn't fresh.** `down -v` printed "Volume album-store_postgres-data Skipped: Volume was not created by Docker Compose". The volume had probably been recreated without compose's labels during an earlier crashed Docker restart, so both runs started on existing data, and the hilo run also had the identity run's roughly 22,000 rows. All counts below are deltas over the measured window, so the round trips aren't affected. The latency comparison isn't between identical stacks.
   - **Which results ran on that volume.** Docker reports it was created at 2026-12-02T03:40:21Z.
     - The M7b calibration (`20261201T235040Z`, 2026-12-01 23:50:40Z to 2026-12-02 00:23:18Z) and the baseline (`20261202T012537Z`, 01:25:37Z to 02:59:14Z) both finished before it existed, so they're unaffected.
     - Of the results in this file, only this M4 InsertHeavy pair ran on it. Unreported trial runs also used it.
     - It was deleted before the M4 chaos rerun.
   - **Reset fix.** The chaos harness's stack reset and the run instructions in `chaos-bench/README.md` now also remove `album-store_postgres-data` by name (`docker volume rm -f`) after `down -v --remove-orphans`, and fail if it still exists. An unlabeled copy can't survive a reset again. This was checked by creating an unlabeled copy: `down -v` skipped it and `rm -f` removed it.
2. **Other processes were busy** in the snapshot taken just before each run (`top-cpu-before.txt`):
   - before identity: three Spotlight `mdworker_shared` (about 13% each) and Notion (15%)
   - before hilo: Chrome (25%, 12% and 9% across its processes)

**DB round trips per operation** (pg_stat_statements calls in the measured window ÷ rows inserted in it):

| Operation | identity | hilo |
|---|---|---|
| Album create | **1.0000**: 10,911 album INSERTs for 10,911 albums | **1.0010**: 10,911 INSERTs + 11 hi-lo `nextval` (11 blocks) for 10,911 albums |
| Photo upload | **3.0000**: 10,789 reserve+check + 10,789 INSERTs + 10,789 UPDATEs for 10,789 photos | **2.0009**: 10,789 INSERTs + 10,789 UPDATEs + 10 hi-lo `nextval` (10 blocks) for 10,789 photos |

- **Album rows:** 10,811 Gatling creates plus the run's 100 seed albums.
- **Hi-lo blocks:** each block is one `nextval`, counted from the sequences' advance (1000 per block). The counts include prefetched blocks. The script checks that they equal the `nextval` calls.
- **Not round trips:** pg_stat_statements (`track=all`) also counts `SELECT 1 FROM ONLY album … FOR KEY SHARE` (10,789 in each run). That's the foreign-key check Postgres runs inside each photo INSERT, not a client round trip.
- **Background:** the sweeper's `PENDING` and `EXPIRING` scans (36 of each under identity, 38 under hilo) aren't attributed to any operation.

**HTTP**, latency over 201 responses only (ms, nearest rank, from the simulation's per-request rows):

| Request | Mode | n | non-201 | No response | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|---|---|
| album_create | identity | 10,811 | 0 | 0 | 1 | 3 | 4 | 90 |
| album_create | hilo | 10,811 | 0 | 0 | 1 | 3 | 6 | 114 |
| photo_upload | identity | 10,789 | 0 | 0 | 7 | 11 | 18 | 194 |
| photo_upload | hilo | 10,789 | 0 | 0 | 7 | 11 | 39 | 214 |
| all | identity | 21,600 | 0 | 0 | 5 | 10 | 14 | 194 |
| all | hilo | 21,600 | 0 | 0 | 6 | 10 | 18 | 214 |

- **Throughput:** sustained 120 req/s in both, with every request getting a 201 (21,600 of 21,600 in each run). The rate was picked from a 20 s identity trial (not reported) as one both modes should hold. A constant rate can't show a throughput difference, so none is claimed.
- **p99 isn't attributed to hi-lo.** Hilo's photo-upload p99 was higher (39 vs. 18 ms), even though it removes a round trip. With deviations 1 and 2 above, these two runs can't separate hi-lo from the different starting data and background load. p50 and p95 were equal.

## M4 chaos rerun: T1, L1, F3 with `ids.mode=hilo`, plus an identity control (local), 2026-12-02

| | hilo | identity control |
|---|---|---|
| Report | [`chaos-bench/reports/20261202T043239Z/report.md`](../chaos-bench/reports/20261202T043239Z/report.md) | [`chaos-bench/reports/20261202T052953Z/report.md`](../chaos-bench/reports/20261202T052953Z/report.md) |
| Started / finished (UTC) | 04:32:39 / 05:16:57 | 05:29:54 / 06:12:11 |
| `ids.mode` (read from both replicas by the harness) | hilo | identity |

- **Mode:** both reports are **SCORED**, with `./gradlew :chaos-bench:run --args="--target=local --scenario=T1,L1,F3"`.
- **Commit:** `3b4a52870dc653c01d7dfbe0804c81672bbe4dec` for both, with a clean tree. Its runtime code is identical to `3f6ff4a`; the later commits change only docs and the harness's stack reset.
- **Rubric:** v1.1, `reference_rps` 140 and `target_rps` 280, both unchanged.
- **Environment:** the same laptop and chaos stack as the M7b baseline. Postgres configuration is unchanged from the baseline, including pg_stat_statements, which has been on since M1.
- **Preparation, identical for both runs:**
  - Docker Desktop restarted once, manually, before the InsertHeavy pair, not between these runs.
  - `down -v --remove-orphans`, then `docker volume rm -f album-store_postgres-data` (0 album-store volumes left), then `up --build --wait`.
  - A 300 s idle wait, then the run under `caffeinate -i`.
  - AC power, and no thermal or performance warning.
- **Background load:** the snapshot taken just before each run is in `top-cpu-before.txt` in each report.
  - The Docker VM was the top process (37% before hilo, 72% before identity).
  - A Homebrew `mongod` ran during all the M4 runs, using 4.8% before hilo and 0.2% before identity.
- **Run health:** all 10 audits passed, every health probe was ready, and every run quiesced in 0.4–0.5 s. There were no INVALID runs.

| Scenario | M7b baseline (identity, `20261202T012537Z`) | hilo | identity control |
|---|---|---|---|
| T1 | 13.3: median 186.3 rps (186.3 / 186.3 / 232.8) | 6.8: median 95.4 rps (95.4 / 149.0 / 95.4) | 6.8: median 95.4 rps (39.1 / 232.8 / 95.4) |
| L1 | 20 | **0**: p99 album_get 185 ms, album_list 216 ms, album_create 421 ms, small_upload 985 ms, large_upload e2e 3346 ms | 20: p99 5 / 6 / 47 / 127 ms, e2e 391 ms |
| F3 | 10 | 10 | 10 |
| **T1 + L1 + F3** | **43.3** | **16.8** | **36.8** |

**T1 is noise at this resolution.**
- The identity control and the hilo run have the **same** T1 median (95.4 rps).
- The control's own runs range from 39.1 to 232.8 rps, 7 ramp steps apart.
- The control's median is 3 steps below the baseline's, with the same code and the same mode.
- So no T1 difference between modes is claimed. Even the "one or two ramp steps" allowance is exceeded by identity against itself across sessions.

**L1 differs: hilo 0 vs. 20 for the control, the only scenario where the modes differ.**
- The hilo run had **stack-wide stall episodes**, and the identity control had none in any scenario.
  - An episode is 3 or more requests over 1 s, with starts less than 5 s apart.
  - The baseline had none in T1 or L1, and one 3-request episode in F3 during the injected latency.
  - Counts from the per-request NDJSON in the report directories:

| Hilo stall start (UTC) | Scenario | Slow requests | Max latency | Of which album_get/album_list |
|---|---|---|---|---|
| 04:57:31 | T1 run 2 | 83 | 3827 ms | 49 |
| 04:59:18 | T1 run 2 | 38 | 2102 ms | 16 |
| 05:00:56 | L1 | 89 | 5032 ms | 44 |
| 05:02:46 | L1 | 9 | 3369 ms | 0 |
| 05:04:45 | L1 | 143 | 4382 ms | 83 |

- **Outside the episodes, L1 matched the baseline:** album_get p99 per minute was 5–10 ms.
- **No errors:** there were no 503s in any hilo run, one no-response row in T1 run 2, and no WARN or ERROR lines in the api logs.
- **Spacing:** episodes were about 95–120 s apart.

**Allocator hypothesis checked, read-only, and not supported:**
1. **No request thread holds a DB connection when it calls `HiLoIdAllocator.next()`.**
   - There is no `@Transactional` in the request paths.
   - `AlbumController` evaluates `ids.nextAlbumId()` before `albums.insert(...)` borrows a connection.
   - `PhotoService` takes the id before the S3 PUT and before any DB call.
   - Refill and prefetch do borrow from the same Hikari pool. But only allocating threads wait on the allocator lock, and they hold no connection, so there's no circular wait.
   - Reads never call the allocator.
2. **Hikari timeouts didn't reach clients.**
   - A wait past the 2 s `connectionTimeout` returns 503 `DATABASE_UNAVAILABLE`, and there were none, while stalled requests took up to 5 s and still succeeded.
   - Hikari pending-thread counts were **not recorded** during the runs; the harness reads Hikari only between runs, where active was 0 each time.
3. **The stalls don't line up with block refills or prefetches.** I reconstructed the ids each stalled interval handed out from the 201 responses:
   - 4 of the 5 episodes handed out only mid-block ids (offsets 128–978), so no block switch happened during them.
   - Only 05:04:45 spans block edges (album 22000→23001, photo 14000→14001).
   - Only 04:57:31 spans a prefetch trigger (offset 899).
   - Several refill clusters had no stall, for example 05:06:42–05:09:14.
   - The episodes don't follow the per-replica block cadence, which is about 134 s for albums and about 200 s for photos at L1's rate.

**Conclusion: the stalls appeared only in the hilo run, but the allocator mechanism checked here doesn't explain them, and the cause is not determined.**
- This is one hilo run against one identity run.
- The background load differed: the Docker VM was the top process in both snapshots, and `mongod` used more CPU before hilo.
- So it doesn't establish that hilo causes the stalls, and it doesn't rule hilo out either.
- `ids.mode` stays **identity** by default. Enabling hilo needs a repeated hilo/identity pair with Hikari pending and Tomcat busy-thread metrics sampled during the run (see docs/PLAN.md).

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
