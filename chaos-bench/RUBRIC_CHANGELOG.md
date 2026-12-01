# Rubric changelog

`chaos-bench/rubric.yaml` is frozen. Every change gets a dated entry here: what changed and why. A threshold is never loosened to make a score look better (SPEC §0). Entries are appended, never edited.

Two kinds of value may be written later without counting as a change of rules, and each is written exactly once in its own entry:
- **FILL-ONCE:** `definitions.reference_rates.local.reference_rps` and `targets.throughput.local.target_rps`, written from the first baseline run before any M4/M5 tuning.
- **AWS-PLACEHOLDER:** `definitions.reference_rates.aws.reference_rps` and `slos.aws.*`, written from the first AWS run before any AWS tuning.

---

## v1, 2026-12-01: initial rubric

Written before any harness code or tuning, and before the baseline run.

**Scope and totals.** T1 (20), L1 (20), and F1–F9 (10 each) give 130 points in all. F5 and F6 need SQS and the worker, which don't exist under `photos.routing=sync-only`. They are N/A and left out of the total (110), so turning on the async path in M5 can't lower the score for reasons unrelated to it. Scores are reported as `score / applicable total` and as a percentage.

**Thresholds come from SPEC §6.2, not from measurements.**
- Local L1 SLOs: reads p99 < 50 ms and small uploads p99 < 300 ms, both from the spec.
- SLOs the spec doesn't give: album create < 100 ms (a single-row INSERT, twice the read SLO) and large upload < 2000 ms (time to the response for 1–10 MiB).
- The PR #7 timing probe (sequential, unloaded) deliberately set no limit.
- AWS SLOs are the only open thresholds: set after the first AWS run, before any AWS tuning, as SPEC §6.2 says.

**Fixed reference load instead of the run's own T1.** Every scenario's load is a fraction of a frozen `reference_rps`: L1 at 0.70, F1–F9 at 0.50, and the F7 spike at 2.50 (5× the base). That makes a tuned system face the same offered load as the baseline, so before/after numbers compare like with like. SPEC's "e.g. 70% of T1 max" is kept as the L1 fraction. Load is open-model (constant arrival rate), so a slow server can't lower its own offered load.

**Local throughput target = 2× the baseline T1**, written once as a number (FILL-ONCE), never recomputed. A target equal to the baseline would give the untuned system full T1 points. AWS keeps SPEC's 10,000 rps.

**Errors are 5xx, timeouts, and connection failures only.**
- 4xx is never an error.
- A connection refused or reset before any status line counts with timeouts, because the client got no response.
- Fault-injector traffic (F8 bad inputs, F9 slow clients) is never in an error-rate denominator.
- F7: a 503 *with* `Retry-After` during the spike counts as "shed", not as an error. Every other error there is "non-shed" and is bounded at 1%.
- F8: any 5xx or timeout on a bad input fails the criterion.

**Windows and recovery.**
- Every scenario has a 60 s warm-up that is excluded from every metric.
- Windows are defined by request start time.
- Recovery time runs from the moment the injector's `stop()` returns to the start of the first 10 consecutive 1-s buckets with error rate ≤ 0.1% (observed for up to 120 s).
- F1 is bounded as an error rate under the standard mix at 0.50 × reference, over the 60 s after the kill, not under an upload-only load (where a few in-flight long uploads would dominate a small sample).
- F2's fast-503 bound is 2500 ms at p99: the current behavior is Hikari's 2000 ms `connectionTimeout`, plus 500 ms for the rest of the path.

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
