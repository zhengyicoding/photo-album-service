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

## M4 InsertHeavy: `insert.batching` off vs. on, both `ids.mode=hilo` (local), 2026-12-22

| | 120 req/s, off | 120 req/s, on | 240 req/s, off | 240 req/s, on |
|---|---|---|---|---|
| Report | [`20261222T175612Z`](../load-tests/reports/20261222T175612Z/summary.md) | [`20261222T180026Z`](../load-tests/reports/20261222T180026Z/summary.md) | [`20261222T180501Z`](../load-tests/reports/20261222T180501Z/summary.md) | [`20261222T180913Z`](../load-tests/reports/20261222T180913Z/summary.md) |
| `IDS_MODE` / `INSERT_BATCHING` on both replicas | hilo / off | hilo / on | hilo / off | hilo / on |

- **Commit:** `76f0517f73f90a78a29998cec9556bdc223aa5e7`, clean tree, for all four runs. The report id is the run's start time (UTC). Each measured window is 180 s and starts after a 30 s warm-up.
- **Command:** `load-tests/insert-heavy.sh <rate> 180`, the same script, simulation and seed as the identity vs. hilo pair above. The script now also records client executions from `album.db.statements` (a JDBC batch counts once) and batch sizes from `album.insert.batch.size`, both summed over the two replicas.
- **Batching settings:** the defaults (50 rows / 5 ms, 2 batches in flight per table, queue of 1000).
- **Environment:** the same laptop and plain compose stack as the pair above (2 api replicas at 768 MB and 1 CPU each, nginx, Postgres 16.16, LocalStack 4.14, Gatling 3.16.1 on the same host).
- **Preparation, and how it differs from the pair above:**
  - Per run: `down -v --remove-orphans`, `docker volume rm album-store_postgres-data`, `up --build --wait`, then the run immediately, with **no 300 s idle wait**.
  - Each pair (off, then on) ran under `caffeinate -i -s`.
  - The machine was **on battery** (90% and discharging after the runs). `pmset -g therm` recorded no thermal or performance warning.
  - No `top` snapshot was taken.
  - In every run the largest gap between consecutive request starts was under 70 ms, so the load generator never stalled.
- **Discarded run:** the first attempt at the 120 req/s off run (`20261222T173931Z`) **is not used.**
  - The machine was on battery without `caffeinate`, and it slept: the power log shows sleep at 09:48:27 and wake at 09:50:33 PST.
  - The load generator itself sent no requests for 73 s and then 154 s, so the 180 s window took 494 s, with 2,708 nginx 502s.
  - Its "on" partner (`20261222T175122Z`) was clean but is superseded by the rerun above.
  - Neither report is force-added.

**Rows per batch and round trips per insert** (measured window):

| | 120 off | 120 on | 240 off | 240 on |
|---|---|---|---|---|
| Rows per batch, album / photo (`album.insert.batch.size`) | n/a | **1.005 / 1.010** | n/a | **1.061 / 1.108** |
| Client INSERT executions ÷ rows inserted (`album.db.statements`) | 21,700 / 21,700 = **1.000** | 21,538 / 21,700 = **0.993** | 43,300 / 43,300 = **1.000** | 39,937 / 43,298 = **0.922** |
| Server round trips per album create (pg_stat_statements, as in the pair above) | 1.0010 | 0.9967 | 1.0010 | 0.9500 |
| Server round trips per photo upload (pg_stat_statements) | 2.0009 | 1.9922 | 2.0010 | 1.9140 |

- **Batches stay at about 1 row at these rates.** Each replica gets about 30 (at 120 req/s) or 60 (at 240) INSERTs per second per table, so a 5 ms window holds about 0.15 or 0.3 rows on average. The measured sizes fit that.
- At 240 req/s batching removed 7.8% of client INSERT executions (3,361 of 43,298). That works out to 0.08 round trips per upload or album create.
- **The two counters differ by design.** pg_stat_statements counts server statements. pgjdbc rewrites a batch into multi-row INSERTs of power-of-two sizes, so one client execution of 3 rows becomes a 2-row and a 1-row statement. The client counter is the one that counts network round trips.
- The hi-lo `nextval` calls (20 to 46 per run) and the sweeper's scans are counted as in the pair above.

**HTTP**, latency over 201 responses only (ms, nearest rank):

| Request | Run | n | non-201 | p50 | p95 | p99 | max |
|---|---|---|---|---|---|---|---|
| album_create | 120 off | 10,811 | 0 | 2 | 5 | 9 | 159 |
| album_create | 120 on | 10,811 | 0 | 7 | 10 | 22 | 164 |
| photo_upload | 120 off | 10,789 | 0 | 10 | 18 | 45 | 290 |
| photo_upload | 120 on | 10,789 | 0 | 15 | 22 | 78 | 303 |
| album_create | 240 off | 21,549 | 0 | 2 | 6 | 60 | 281 |
| album_create | 240 on | 21,549 | 2 (nginx 502) | 7 | 15 | 133 | 465 |
| photo_upload | 240 off | 21,651 | 0 | 8 | 74 | 404 | 1050 |
| photo_upload | 240 on | 21,651 | 0 | 14 | 119 | 441 | 785 |

- **Batching added about 5 ms at p50 in every case.** That is the `max-delay` a lone row waits before it flushes. At these rates it is almost always a lone row.
- p99 was higher with batching in both pairs. These are single runs without an idle wait, so the p99 differences aren't attributed. The p50 shift is the design.
- **Throughput:** both modes sustained the offered rate (120.0 and 240.0 req/s of 201s). As above, a constant offered rate can't show a throughput difference, so none is claimed.
- **240 off deviation:** that run's warm-up (cold stack, not measured) got 420 `503`s, while the warm-up of 240 on got none. The `PendingUploadSweeper` then expired the warm-up's abandoned uploads during the measured window: 380 claim and fail UPDATEs, 264 rows, not attributed to any operation.

**Conclusion:**
- On this stack, `insert.batching=on` doesn't pay. It saves at most 8% of INSERT round trips at 240 req/s and costs about 5 ms on every INSERT.
- Micro-batching needs many INSERTs per replica inside one window. With the defaults that means hundreds of INSERTs per second per replica and table, and more for batches near 50 rows.
- The flag stays **off** by default.
- The SPEC M4 claim "fewer DB round trips per insert" is met by hi-lo: photo upload 3 → 2 round trips (pair above), and the album create's id costs about 0.001 of a round trip. Batching's contribution on this hardware is the 0–8% above.
- Whether batching helps at AWS-scale per-task rates is for M10 to measure.

## M4 chaos: T1, L1, F3 with `ids.mode=hilo` and `insert.batching=on` (local), 2026-12-22

- **Report:** [`chaos-bench/reports/20261222T181944Z/report.md`](../chaos-bench/reports/20261222T181944Z/report.md), **SCORED**, rubric v1.1. Run 2026-12-22 18:19:44Z to 19:02:06Z.
- **Commit:** `3eb6c3e8817306cf89bfaf454bcbe625a2965267`, clean tree. Its runtime code is identical to `76f0517`, the InsertHeavy batching pair above; later commits change only RESULTS.md and add report files.
- **Flags:** the report header, read from each replica's environment: `ids.mode=hilo`, `insert.batching=on`, `photos.routing=sync-only`.
- **Command:** `./gradlew --no-daemon :chaos-bench:run --args="--target=local --scenario=T1,L1,F3"`, the same scenarios as the M4 rerun below.
- **Preparation:**
  - A fresh chaos stack: `down -v --remove-orphans`, then `docker volume rm -f album-store_postgres-data`, then `up --build --wait`.
  - A 300 s idle wait, then the run under `caffeinate -i -s`.
  - The machine was on battery, and `pmset -g therm` recorded no thermal or performance warning.
  - No `top` snapshot was taken.
- **Run health:** all 5 audits passed, and every health probe was ready.

| Scenario | M7b baseline (identity) | hilo, 2026-12-02 | identity control, 2026-12-02 | **hilo + batching, this run** |
|---|---|---|---|---|
| T1 | 13.3 | 6.8 | 6.8 | 8.5: median 119.2 rps (119.2 / 48.8 / 149.0) |
| L1 | 20 | 0 | 20 | 20: p99 album_get 8 ms, album_list 9 ms, album_create 70 ms, small_upload 167 ms, large_upload e2e 412 ms |
| F3 | 10 | 10 | 10 | 10 |
| **T1 + L1 + F3** | **43.3** | **16.8** | **36.8** | **38.5** |

- **T1:** this run's 3 T1 runs span 48.8–149.0 rps, five ramp steps apart. T1 is noise at this resolution (see the rerun below), so no T1 difference is claimed.
- **No stack-wide stalls.** I used the same definition as the rerun below: 3 or more requests over 1 s with starts less than 5 s apart. Counted from each run's `requests.ndjson` / `step-*.ndjson`, there were 3 small episodes:

| Start (UTC) | Run | Slow requests | Max latency | Operations |
|---|---|---|---|---|
| 18:43:59 | T1 run 2, step 9 (about 186 rps) | 8 | 1842 ms | small_upload, large_upload |
| 18:45:28 | L1 | 3 | 1128 ms | small_upload, large_upload |
| 18:59:14 | F3 | 3 | 1267 ms | small_upload, large_upload |

- Unlike the 2026-12-02 hilo episodes (up to 143 requests and 5 s, half of them reads), these episodes held uploads only and no reads, and none of them failed L1's thresholds.
- **L1 isn't attributed to batching.** This run and the 2026-12-02 hilo run share the hilo allocator, and L1 scored 20 here against 0 there. Without the cause of the earlier stalls, one run can't say whether anything changed.
- **A lead for the open hilo question:** the first attempt at the InsertHeavy pair above was ruined when the laptop slept and the load generator stopped for minutes. Host power state wasn't checked for the 2026-12-02 runs, and the power log no longer covers them (it starts at 2026-12-15). The repeated hilo/identity pair (docs/PLAN.md) should check `pmset -g log` for its window as well as sampling Hikari and Tomcat.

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
