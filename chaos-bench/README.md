# chaos-bench

This is the in-house chaos benchmark (SPEC §6). It drives load, injects faults on a schedule, audits the data, and scores the run against the frozen [`rubric.yaml`](rubric.yaml). Rubric changes are recorded in [`RUBRIC_CHANGELOG.md`](RUBRIC_CHANGELOG.md).

## Running it

```bash
# 1. A clean chaos stack. LocalStack keeps no data across restarts while Postgres keeps its volume,
#    so start from scratch. A pre-flight audit refuses to run on an inconsistent stack.
docker compose -f compose.yaml -f docker/docker-compose.chaos.yml --profile app down -v --remove-orphans
#    down -v skips a volume without compose's labels; remove it by name too (a no-op if it's gone).
docker volume rm -f album-store_postgres-data
docker compose -f compose.yaml -f docker/docker-compose.chaos.yml --profile app up -d --build --wait

# 2a. Verify the harness end to end (about 20 min; every report is stamped NOT SCORED)
./gradlew :chaos-bench:run --args="--target=local --all --quick"

# 2b. Before the fill-once commit: calibrate T1 (NOT SCORED); it prints the values to commit
./gradlew :chaos-bench:run --args="--target=local --scenario=T1 --calibrate"

# 2c. Scored runs (refused while any fill-once value in the rubric is null)
./gradlew :chaos-bench:run --args="--target=local --all"
./gradlew :chaos-bench:run --args="--target=local --scenario=F2,F3"
```

`--target=aws` is rejected until the AWS injectors exist (M8/M10).

| Mode | Load rate | Timeline | Runs | Report |
|---|---|---|---|---|
| scored | fractions of `reference_rps` | as in the rubric | per `definitions.noise` (T1, F1 ×3) | **SCORED** |
| `--calibrate` | T1 steps from 25 rps | as in the rubric | T1 ×3 | **NOT SCORED**, prints the T1 median |
| `--quick` | fixed 40 rps | warm-up 10 s, pre-fault 10 s, post 30 s, T1 3 × 15 s steps, L1 60 s; fault durations and the 55 s audit wait unchanged | ×1 | **NOT SCORED** |

## What a run does
Each scenario run goes through these steps:
1. Probe readiness through nginx and on each replica.
2. Start the load. `ScenarioRunner` waits for Gatling's `before()` hook and schedules the fault against that start time.
3. Run out the post-fault window, then stop and drain the load.
4. Wait until `max(t_fault_stop + 55 s, t_last_response + 15 s)`, then audit.
5. Probe readiness again.
6. **Quiesce** before the next run starts. Wait (up to 3 min) until every replica reports at most 1 busy Tomcat thread (the probe's own request) and 0 active Hikari connections, and no photo row is PENDING or EXPIRING. The time to quiesce is recorded per run in `report.md`, `report.json` (`isolation`) and `quiesce.json`. If the timeout is hit, the report records a **FINDING** and the next run starts anyway.

   Quiesce comes after the audit on purpose: waiting for in-flight rows to clear before auditing would hide exactly what `nothing_in_flight` checks for. It exists because under overload the server can keep processing requests whose clients already timed out, about 110 s later in calibration `20261201T220550Z`, and that work would otherwise leak into the next run.

   The quiesce probe reads `tomcat.threads.busy`, which Boot only publishes with `SERVER_TOMCAT_MBEANREGISTRY_ENABLED=true`. The chaos compose override sets it; that's configuration, not a code change.

**Calibration isolation:** `--calibrate` resets the stack (`down -v --remove-orphans`, then `docker volume rm -f album-store_postgres-data` and a check that it's gone, `up`, reseed) before **each** of its three T1 runs, so no run inherits another's backlog or data. Each run's report records a note saying so.

| Package | Role |
|---|---|
| `load` | Embedded Gatling: open-model constant-rate injection of the §6.1 mix (seeded op feeder), the F7 spike, the F8 flood, and 202 completion polling every 100 ms |
| `faults` | `ToxiproxyFault` (F2–F4), `ComposeKillFault` (F1), `SlowClients` (F9, raw sockets at 1 KiB/s), `ContainerWatch` (F7 `no_crash`) |
| `audit` | The 7 rubric checks against Postgres, S3 and the request log. Never retries; an auditor that can't finish makes the run INVALID. `no_duplicates` attributes rows across the whole invocation (`UploadLedger`). |
| `quiesce` | Run isolation between runs (see "What a run does") |
| `score` | `Metrics` and `Scorer`: every number comes from the rubric's `threshold:` blocks |
| `report` | `reports/<id>/report.md` and `report.json`, plus per-run `requests.ndjson`, `slow_clients.ndjson`, `events.json`, `audit.json`, `health.json` |

## Measurement rules
- **One attempt per request; no retries anywhere.** Gatling has no `tryMax`, and the auditor and health probe use the JDK HttpClient. Gatling's request timeout is set explicitly to 10 s, both in `gatling.conf` and from the rubric on every run. `GatlingRunnerTest` shows that a request answered with 503 + `Retry-After` reaches the server exactly once.
- **A request that gets no response is still a row**, with `status: null`, `outcome: "no_response"` and an `errorType`. Gatling doesn't expose why a request failed, so the type comes from the elapsed time:
  - `timeout`: elapsed time reached the request timeout (minus 100 ms)
  - `connection_error`: anything earlier, such as a refused, reset or early-closed connection

  `GatlingRunnerTest` forces both a timeout and a TCP reset.
- **Populations.** Rows are tagged `kind`: `standard_mix`, `flood`, `poll`, `completion` or `seed`. Every error-rate and latency criterion uses **only `standard_mix`**. `flood` rows count only for F8's `always_4xx`. Slow clients are a separate file, scored only by F9's `threads_reclaimed`. `poll`, `completion` and `seed` rows never enter a metric.
- **Large uploads are scored end to end, using only the client's clock.** For a 201 that's the response time. For a 202 it's when polling first sees `COMPLETED`.

## Prose-only parameters
The rubric states some scenario parameters only in prose: load fractions, toxic latencies, the F1 restart delay, and the slow-client shape. They live in `ScenarioCatalog`. `ScenarioCatalogTest` fails if any of them isn't stated verbatim in the frozen rubric.

## Tests
`./gradlew :chaos-bench:test` runs:
- the rubric consistency checks and catalog checks
- scorer boundaries for every operator (`lt` fails at the threshold, `le` passes), population exclusion, gates, medians and totals
- Gatling single-attempt and no-response logging against stub servers
- the auditor against Testcontainers Postgres and LocalStack, one test per violation
- the Toxiproxy faults against a real Toxiproxy
- slow-client outcomes
- op-feeder determinism

Docker is required for the container-based tests.
