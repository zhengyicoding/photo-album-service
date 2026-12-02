# Rubric changelog

`chaos-bench/rubric.yaml` is frozen. Every change gets a dated entry here: what changed and why. A threshold is never loosened to make a score look better (SPEC §0). Entries are appended, never edited.

Two kinds of value may be written later without counting as a change of rules. Each is written exactly once, under these provenance rules:
- **FILL-ONCE:** `definitions.reference_rates.local.reference_rps` and `targets.throughput.local.target_rps`, from the first local baseline run (all performance flags off, `photos.routing=sync-only`).
- **AWS-PLACEHOLDER:** `definitions.reference_rates.aws.reference_rps` and `slos.aws.*`, from the first AWS run.

Provenance rules for both:
- The entry **must cite the run's report ID** (`chaos-bench/reports/<timestamp>`) **and the commit hash the run used**.
- It **must land in its own commit**, containing only the values and this entry, **before any tuning commit**: before M4/M5 for the local values, before any AWS tuning for the AWS values.
- A later run never re-derives them.

---

## v1, 2026-12-01: initial rubric

Written before any harness code or tuning, and before the baseline run.

**Scope and totals.** T1 (20), L1 (20), and F1–F9 (10 each) give **130** points in all. F5 and F6 need SQS and the worker, which don't exist under `photos.routing=sync-only`. They are N/A and left out of the applicable total.

Every report shows two scores:
- the **core score**, out of **110**: everything except F5 and F6, whatever the routing mode;
- the **full score**, out of the applicable total: 110 under sync-only, 130 with the async path.

The core score is the like-for-like number for before/after comparisons, so adding the async path in M5 can't move it for reasons unrelated to the async path.

**Thresholds come from SPEC §6.2, not from measurements.**
- Local L1 SLOs: reads p99 < 50 ms and small uploads p99 < 300 ms, both from the spec.
- SLOs the spec doesn't give: album create < 100 ms (a single-row INSERT, twice the read SLO), and large upload < 2000 ms measured **end to end**, from POST until COMPLETED.
- The PR #7 timing probe (sequential, unloaded) deliberately set no limit.
- AWS SLOs are the only open thresholds: set after the first AWS run, before any AWS tuning, as SPEC §6.2 says.

**Fixed reference load instead of the run's own T1.** Every scenario's load is a fraction of a frozen `reference_rps`: L1 at 0.70, F1–F9 at 0.50, and the F7 spike at 2.50 (5× the base). That makes a tuned system face the same offered load as the baseline. SPEC's "e.g. 70% of T1 max" is kept as the L1 fraction. Load is open-model (constant arrival rate), so a slow server can't lower its own offered load.

**Local throughput target = 2× the baseline T1**, written once as a number (FILL-ONCE), never recomputed. A target equal to the baseline would give the untuned system full T1 points. AWS keeps SPEC's 10,000 rps.

**Errors are 5xx, timeouts, and connection failures only.**
- 4xx is never an error.
- A connection refused or reset before any status line counts with timeouts, because the client got no response.
- Fault-injector traffic (F8 bad inputs, F9 slow clients) is never in an error-rate denominator.
- F7: a 503 *with* `Retry-After` during the spike counts as "shed", not as an error. Every other error there is "non-shed" and is bounded at 1%.
- F8: any 5xx or timeout on a bad input fails the criterion.
- F9 scores two populations separately. The error-rate and latency criteria cover only the non-slow (standard-mix) traffic. The slow clients are scored only on whether the server ends them within 60 s.

**Windows and recovery.**
- Every scenario has a 60 s warm-up that is excluded from every metric.
- Windows are defined by request start time.
- Recovery time runs from the moment the injector's `stop()` returns to the start of the first 10 consecutive 1-s buckets with error rate ≤ 0.1% (observed for up to 120 s).

**F1** has both of SPEC's bounds, each scored separately:
- Error rate **< 1%**, strictly less as in the spec, over the 60 s after the kill, under the standard mix at 0.50 × reference. It isn't measured under an upload-only load, where a few in-flight long uploads would dominate a small sample.
- Spike duration **≤ 5 s**, measured from the kill to the last error.

**F2** fast-503 bound: **p99 ≤ 1000 ms**.

**Large uploads** are scored end to end, using only the load driver's clock:
- For a 201, end-to-end time is the response time, because a 201 means COMPLETED.
- For a 202, it ends when the load driver **first observes `status: COMPLETED`** by polling `GET statusUrl` **every 100 ms** (`completion_poll_interval_ms`).
- A large upload that never completes counts as infinite.
- Poll requests are measurement traffic and never enter error rates or percentiles.
- F6's redelivery time uses the same polling.
- Accept latency (time to the 201/202) is reported, not scored, so M5's 202 can't earn points just by changing semantics.

**Percentiles.** p50, p95, p99 and max are reported for every endpoint class and window. Every latency threshold uses p99; none uses p95.

**Audit.**
- The audit runs at `max(t_fault_stop + 55 s, t_last_response + 15 s)`, with load stopped and drained. 55 s is the upload-sweeper bound (45 s) plus one 10 s interval.
- PENDING and EXPIRING are allowed while things settle, never at audit time.
- The checks are SPEC §6.1 plus "objects under `photos/` equal the COMPLETED rows' keys" and "no photo row without its album".
- Any audit failure scores the scenario 0, including T1 and L1: data loss under load disqualifies a latency or throughput number.
- An auditor that can't complete makes the run invalid; it never counts as a pass.

**Health probe.** Readiness is checked through the load balancer and on every replica, before and after each scenario, and recorded in the report:
- Not ready within 60 s before a scenario: the scenario isn't run and scores 0.
- Not ready within 60 s after it: the scenario scores 0, because it left the service broken.

**Measurement integrity.** There are no automatic retries in the load driver, the chaos clients or the auditor; every response is counted as received. The chaos clients use the JDK HttpClient, because Apache HttpClient 5 silently re-sends POSTs after a 503 with `Retry-After` (found in PR #7). Retries inside the system under test, such as nginx/ALB next-upstream and AWS SDK retries, are part of what's measured.

**Noise.**
- T1, F1 and F6 run 3 times and score the median run; they depend on step boundaries or on what is in flight at the kill.
- L1 runs once, because 10 minutes gives a stable p99.
- The other F scenarios run once.
- An audit or health failure in any run makes the scenario 0.

**AWS: SPEC's F1 and F2 numbers are kept, and expected to need system tuning, not looser thresholds.**
- **F1 (spike ≤ 5 s):** a stopped Fargate task keeps receiving traffic until the ALB marks it unhealthy. Meeting the bound is expected to need tighter ALB health-check settings (interval, unhealthy threshold) and a short deregistration delay, aligned with ECS `stopTimeout` and Spring's graceful-shutdown timeout (PLAN M9).
- **F2 (fast 503 ≤ 1000 ms):** cutting the network path on AWS (an SG rule swap) blackholes packets instead of resetting connections, so in-flight queries hang until pgjdbc's 30 s `socketTimeout`. Meeting the bound is expected to need a short JDBC `socketTimeout` and/or a Postgres `statement_timeout`, alongside the fail-fast mechanism.
- If either bound fails on AWS, that is a finding about the system, recorded in RESULTS.md. It is not grounds for changing the rubric.

### Changes from review, before the first merge
These changed between the first draft of v1 and the version merged. They are recorded here because the draft was public in PR #9.
- **F2 fast-503 bound: 2500 ms → 1000 ms (p99).** The draft's 2500 ms sat just above current behavior (Hikari's 2000 ms `connectionTimeout`), so the untuned baseline would pass by construction. 1000 ms is met by a real fail-fast mechanism (for example a circuit breaker or a short pool timeout) but not by waiting out the pool timeout.
- **Large-upload SLO now measured end to end (POST → COMPLETED)**, not as response time. Otherwise M5's 202 would earn the points just by answering before the work is done. Accept latency is still reported, unscored.
- **End-to-end end time is client-observed.** An earlier review draft took a 202's end time from the row's `updated_at`, which mixes the client's and the DB's clocks and skews on AWS. The end time is now when the load driver first sees `COMPLETED` via `GET`, polling every 100 ms (`completion_poll_interval_ms: 100`); for a 201 it is still the response time. F6's redelivery time uses the same polling, because it had the same mixed-clock problem.
- **Core score added.** Every report includes the score on the 110-point core (F5/F6 excluded) in addition to the full score, for like-for-like comparisons across routing modes.
- **F1 error rate: ≤ 1% → < 1%,** to match SPEC's strict "< 1%". The spike-duration bound (≤ 5 s) was already present and is now named `F1.spike_duration`.
- **F9:** it is now explicit that the error-rate and latency criteria cover only non-slow traffic, and the slow clients are scored only by `F9.threads_reclaimed`.
- **Fill-once provenance:** the entry must cite the report ID and commit hash, and land in its own commit before any tuning commit.
- **AWS notes** for F1/F2 added (above).

---

## v1.1, 2026-12-01: machine-readable thresholds (format only; no value changed)

**What changed.**
- **Thresholds:** every criterion, every T1 step rule and the L1 gate gained a `threshold:` block, `{ metric, population, endpoints, window, statistic, filter, op, value | value_ref, unit }`. The vocabulary is documented in `definitions.threshold_format`.
  - The frozen prose `rule:` text is kept exactly as in v1.
  - The L1 criteria and T1 step rules moved from inline strings to `rule:` fields, with the same text.
- **Units:** every threshold has an explicit `unit` (`ms`, `s`, `ratio`, `count`, `rps`). Ratios are fractions, so 1% is stored as `0.01`. Operators are `lt`, `le`, `eq` and `ge`; a value exactly at the threshold fails `lt` and passes `le`.
- **Typed values:** SLOs, reference rates and throughput targets became typed blocks, `{ value, unit }`. Fill-once and AWS-placeholder values use the same structure, `{ value: null, unit, kind: fill_once | aws_placeholder }`.
- **Scoring formula:** `T1.scoring_formula` states T1's linear formula in machine-readable form.
- **Scored-run preconditions:** `definitions.scored_run_preconditions` says the scorer refuses a scored run while any value it needs is null. Before the fill-once commit, the only permitted run is `--scenario=T1 --calibrate`, whose report is stamped NOT SCORED and provides the T1 result the fill-once entry cites.

**Why.** The scorer must read every number from this file. If it hard-coded thresholds, they could drift from the frozen rubric.

**Proof that no value changed.** `chaos-bench/src/test/java/com/example/album/chaos/RubricConsistencyTest` checks the following:
- Every prose rule and its `threshold` state the same number, unit and operator: `"< 1%"` ↔ `op: lt, value: 0.01, unit: ratio`; `"≤ 1000 ms"` ↔ `op: le, value: 1000, unit: ms`; `"zero …"` ↔ `eq 0 count`; `"every …"` ↔ `eq 1 ratio`; SLO references ↔ `value_ref`. That's 42 prose/threshold pairs.
- The check fails on a changed number, a changed operator, or 1 stored instead of 0.01 (mutation test).
- Every metric, window, endpoint and statistic used is one defined in `definitions.threshold_format`, and every `value_ref` resolves in both `slos.local` and `slos.aws` with the same unit.
- The only `null`s are the fill-once and AWS-placeholder values, each a typed block.
- Points still sum to 130 (full) and 110 (core).

---

## Fill-once, 2026-12-02: local reference_rps = 140, target_rps = 280

This entry writes values; it changes no rule, threshold or point.

- **Source:** T1 calibration report **`chaos-bench/reports/20261201T235040Z`**, run on commit **`2fe5253e433f249d0cdbf12ee5eebd161e0df1b9`** with a clean tree. The run was `--scenario=T1 --calibrate`, with all performance flags off and `photos.routing=sync-only`, and its report is stamped NOT SCORED.
- **Runs:** three T1 runs, each on a freshly reset stack (`down -v`, `up`, reseed). All three audits passed, and each run quiesced in under 1 s.

  | Run | T1 | Stopped at | Reason |
  |---|---|---|---|
  | 0 | 232.83 rps | 291.04 rps | reads p99 325 ms and small-upload p99 548 ms |
  | 1 (median) | 149.01 rps | 186.26 rps | small-upload p99 344 ms |
  | 2 | 95.37 rps | 119.21 rps | small-upload p99 352 ms |

  Error rate was 0% and achieved rate ≥ 99.99% at every failing step: each run stopped on an SLO, not on errors or a load driver that couldn't keep up.
- **Values:**
  - `definitions.reference_rates.local.reference_rps` = **140** (median 149.01, rounded down to a multiple of 10)
  - `targets.throughput.local.target_rps` = **280** (2 × 140)
- **Code between calibration and this commit:** only PR #16 (tests and the test task's inputs). `git diff 2fe5253 <this commit> -- chaos-bench/src/main api common worker docker` is empty, so the harness, the service and the containers are identical to the calibrated ones.
- **Discarded calibrations, never cited:** `20261201T204734Z` and `20261201T220550Z`, invalid because of harness bugs fixed in PR #13 (median label of unscored runs) and PR #14 (duplicate attribution across runs). Calibration also became isolated per run in PR #15.
- **Noise, recorded as a known limit of this environment** (single laptop, Docker Desktop; load generator, two api replicas, Postgres, LocalStack, Toxiproxy and nginx all on one machine): across the nine T1 runs observed, including the discarded calibrations, T1 ranged from 95 to 291 rps. Each run stops at the first step whose small-upload p99 crosses 300 ms, and on this machine that p99 sits near the limit across a wide range of rates. The median of 3 is what the rubric uses to absorb this. The values were frozen from the valid calibration as-is; no re-run was made to obtain a different number.
