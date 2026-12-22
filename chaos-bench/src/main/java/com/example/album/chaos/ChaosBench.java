package com.example.album.chaos;

import com.example.album.chaos.health.HealthProbe;
import com.example.album.chaos.infra.Compose;
import com.example.album.chaos.infra.Out;
import com.example.album.chaos.load.Seeder;
import com.example.album.chaos.report.ReportWriter;
import com.example.album.chaos.rubric.Rubric;
import com.example.album.chaos.scenario.ScenarioRunner;
import com.example.album.chaos.scenario.Settings;
import com.example.album.chaos.score.RunData;
import com.example.album.chaos.score.Scorer;
import eu.rekawek.toxiproxy.ToxiproxyClient;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * {@code ./gradlew :chaos-bench:run --args="--target=local --all|--scenario=F2[,F3] [--quick]
 * [--calibrate]"}.
 *
 * <ul>
 *   <li>{@code --quick}: verification only: fixed 40 rps, shortened timeline, one run each; every
 *       report is stamped NOT SCORED.
 *   <li>{@code --calibrate}: T1 only, before the fill-once commit; stamped NOT SCORED; prints the
 *       median T1 to write into the rubric.
 *   <li>Otherwise a scored run, refused while any fill-once value is null.
 * </ul>
 */
public final class ChaosBench {

  private static final List<String> ORDER =
      List.of("T1", "L1", "F1", "F2", "F3", "F4", "F5", "F6", "F7", "F8", "F9");
  private static final int MAX_INVALID_RERUNS = 2;

  /** No async path exists yet (photos.routing is effectively sync-only until M5). */
  private static final boolean ASYNC_PATH_PRESENT = false;

  private ChaosBench() {}

  public static void main(String[] args) throws Exception {
    String target = "local";
    String baseUrl = "http://localhost:8080";
    List<String> scenarios = new ArrayList<>();
    boolean quick = false;
    boolean calibrate = false;
    for (String a : args) {
      if (a.startsWith("--target=")) {
        target = a.substring("--target=".length());
      } else if (a.equals("--all")) {
        scenarios = new ArrayList<>(ORDER);
      } else if (a.startsWith("--scenario=")) {
        scenarios.addAll(List.of(a.substring("--scenario=".length()).split(",")));
      } else if (a.equals("--quick")) {
        quick = true;
      } else if (a.equals("--calibrate")) {
        calibrate = true;
      } else if (a.startsWith("--base-url=")) {
        baseUrl = a.substring("--base-url=".length());
      } else {
        usage("unknown argument " + a);
      }
    }
    if (!target.equals("local")) {
      usage("--target=" + target + " is not implemented yet (AWS injectors arrive in M8/M10)");
    }
    if (scenarios.isEmpty()) {
      usage("give --all or --scenario=...");
    }
    if (calibrate && (quick || !scenarios.equals(List.of("T1")))) {
      usage("--calibrate runs T1 only: --scenario=T1 --calibrate");
    }

    Path repoRoot = Path.of("").toAbsolutePath();
    Rubric rubric = Rubric.load(repoRoot.resolve("chaos-bench/rubric.yaml"));
    String id =
        DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'")
            .withZone(ZoneOffset.UTC)
            .format(Instant.now());
    Path reportDir = repoRoot.resolve("chaos-bench/reports").resolve(id);
    Settings settings = new Settings(target, baseUrl, repoRoot, reportDir, quick, calibrate);
    Scorer scorer = new Scorer(rubric, target, settings.scored()); // refuses scored runs with nulls

    Compose compose = Compose.chaosStack(repoRoot);
    HealthProbe health = new HealthProbe(baseUrl, compose, List.of("api-1", "api-2"));
    ToxiproxyClient toxiproxy = new ToxiproxyClient("localhost", 8474);
    toxiproxy.getProxies(); // fails fast if the chaos stack isn't running

    String started = Instant.now().toString();
    if (!health.awaitReady(Duration.ofSeconds(60)).ready()) {
      throw new IllegalStateException(
          "Stack not ready; start it with docker compose -f compose.yaml -f docker/docker-compose.chaos.yml --profile app up -d --build --wait");
    }
    try (com.example.album.chaos.audit.Auditor preflight =
        new com.example.album.chaos.audit.Auditor(
            com.example.album.chaos.audit.Auditor.Target.localCompose())) {
      com.example.album.chaos.audit.AuditResult state =
          preflight.audit(
              List.of(),
              new com.example.album.chaos.audit.UploadLedger(System.currentTimeMillis()));
      if (!state.passed()) {
        throw new IllegalStateException(
            "Stack state is inconsistent before any load ("
                + state.checks().stream()
                    .filter(c -> !c.passed())
                    .map(c -> c.id() + ": " + c.detail())
                    .toList()
                + "). LocalStack keeps no data across restarts while Postgres keeps its volume, so start from a clean stack: "
                + "docker compose -f compose.yaml -f docker/docker-compose.chaos.yml --profile app down -v --remove-orphans && "
                + "docker volume rm -f "
                + POSTGRES_VOLUME
                + " && "
                + "docker compose -f compose.yaml -f docker/docker-compose.chaos.yml --profile app up -d --build --wait");
      }
    }
    int seedCount =
        quick
            ? 100
            : ((Number)
                    ((Map<?, ?>)
                            ((Map<?, ?>)
                                    ((Map<?, ?>) rubric.raw().get("definitions"))
                                        .get("standard_mix"))
                                .get("seed_data"))
                        .get("albums"))
                .intValue();
    Out.info("Seeding %s albums", seedCount);
    Seeder.Seeded seeded = Seeder.seed(baseUrl, seedCount);

    ScenarioRunner runner =
        new ScenarioRunner(
            rubric, settings, compose, health, toxiproxy, seeded.albumIds(), seeded.rows());
    Map<String, Scorer.ScenarioScore> scores = new LinkedHashMap<>();
    Map<String, List<RunData>> data = new LinkedHashMap<>();
    try {
      for (String s : ORDER) {
        if (!scenarios.contains(s)) {
          continue;
        }
        if (rubric.scenario(s).requiresAsyncPath() && !ASYNC_PATH_PRESENT) {
          Out.info("%s: N/A (no async path under photos.routing=sync-only)", s);
          scores.put(s, scorer.notApplicable(s));
          continue;
        }
        int runs = quick ? 1 : rubric.runs(s);
        List<Scorer.RunScore> runScores = new ArrayList<>();
        List<RunData> runData = new ArrayList<>();
        for (int i = 0; i < runs; i++) {
          for (int attempt = 0; ; attempt++) {
            int runIndex = i;
            String resetNote = null;
            if (calibrate) {
              // Calibration runs start from a fresh stack each, so no run inherits another's
              // backlog.
              Seeder.Seeded fresh = resetStack(compose, health, baseUrl, seedCount);
              runner.resetData(fresh.albumIds(), fresh.rows());
              resetNote =
                  "stack reset before this run (down -v, Postgres volume removed by name, up), reseeded "
                      + fresh.albumIds().size()
                      + " albums";
              Out.info("T1 run %d: %s", i, resetNote);
            }
            RunData d =
                s.equals("T1")
                    ? runner.runT1(runIndex, scorer::lastStepPasses)
                    : runner.run(s, runIndex);
            if (resetNote != null) {
              d = d.withNote(resetNote);
            }
            Scorer.RunScore rs = scorer.scoreRun(d);
            if (rs.invalid() && attempt < MAX_INVALID_RERUNS) {
              Out.info("%s run %s INVALID (%s); re-running", s, i, rs.gate());
              continue;
            }
            runScores.add(rs);
            runData.add(d);
            Out.info(
                "%s run %s: %s",
                s,
                i,
                rs.points() == null
                    ? (rs.t1Rps() == null ? "not scored" : "T1 = " + rs.t1Rps() + " rps")
                    : rs.points() + " points");
            break;
          }
        }
        scores.put(s, scorer.scoreScenario(s, runScores));
        data.put(s, runData);
      }
    } finally {
      runner.shutdown();
    }

    Scorer.Totals totals = scorer.totals(scores, ASYNC_PATH_PRESENT);
    String mode = quick ? "NOT SCORED: quick" : calibrate ? "NOT SCORED: calibrate" : "SCORED";
    ReportWriter.Header header =
        new ReportWriter.Header(
            id,
            mode,
            target,
            git(repoRoot, "rev-parse", "HEAD"),
            !git(repoRoot, "status", "--porcelain").isBlank(),
            rubric.version(),
            Map.of(
                "photos.routing",
                "sync-only (routing flag not implemented yet)",
                "ids.mode",
                replicaEnv(compose, "IDS_MODE", "identity"),
                "insert.batching",
                replicaEnv(compose, "INSERT_BATCHING", "off")),
            "local docker compose: 2 api replicas (768 MB, 1 CPU) behind nginx, Postgres 16, LocalStack 4.14, Toxiproxy 2.13",
            started,
            Instant.now().toString());
    ReportWriter.write(reportDir, header, scores, totals, data);
    Out.info("Report: %s", reportDir.resolve("report.md"));
    if (calibrate) {
      List<Double> t1 =
          scores.get("T1").runs().stream()
              .map(Scorer.RunScore::t1Rps)
              .filter(java.util.Objects::nonNull)
              .sorted()
              .toList();
      double median = t1.get(t1.size() / 2);
      long ref = (long) (Math.floor(median / 10) * 10);
      Out.info(
          "Calibration: T1 runs %s rps, median %s -> reference_rps %s and target_rps %s (fill-once, cite report %s)",
          t1, median, ref, 2 * ref, id);
    }
    System.exit(0);
  }

  /**
   * down -v, remove the Postgres volume by name, up, wait for readiness, reseed. Throws if the
   * fresh stack doesn't come up.
   */
  private static Seeder.Seeded resetStack(
      Compose compose, HealthProbe health, String baseUrl, int seedCount) throws Exception {
    Compose.Result down = compose.run(Duration.ofMinutes(5), "down", "-v", "--remove-orphans");
    if (down.exitCode() != 0) {
      throw new IllegalStateException("down -v failed: " + down.output());
    }
    removePostgresVolume(compose);
    Compose.Result up = compose.run(Duration.ofMinutes(10), "up", "-d", "--wait");
    if (up.exitCode() != 0) {
      throw new IllegalStateException("up failed: " + up.output());
    }
    if (!health.awaitReady(Duration.ofMinutes(2)).ready()) {
      throw new IllegalStateException("Fresh stack not ready within 2 min");
    }
    return Seeder.seed(baseUrl, seedCount);
  }

  /**
   * The compose project's Postgres data volume (docker/docker-compose.yml, project album-store).
   */
  static final String POSTGRES_VOLUME = "album-store_postgres-data";

  /**
   * Removes the Postgres volume by name after {@code down -v}. {@code down -v} skips a volume that
   * lacks compose's labels (one was recreated that way after a crashed Docker Desktop restart on
   * 2026-12-02), and such a copy would survive a reset with stale data. Throws if it still exists.
   */
  static void removePostgresVolume(Compose compose) {
    Path dir = compose.repoRoot();
    Compose.exec(
        dir, Duration.ofMinutes(1), List.of("docker", "volume", "rm", "-f", POSTGRES_VOLUME));
    Compose.Result inspect =
        Compose.exec(
            dir, Duration.ofSeconds(10), List.of("docker", "volume", "inspect", POSTGRES_VOLUME));
    if (inspect.exitCode() == 0) {
      throw new IllegalStateException(
          "Postgres volume " + POSTGRES_VOLUME + " survived the reset: " + inspect.output());
    }
  }

  /**
   * The value of a flag's environment variable on each replica ({@code IDS_MODE}, {@code
   * INSERT_BATCHING}), as it actually runs; unset means the app's default.
   */
  private static String replicaEnv(Compose compose, String variable, String defaultValue) {
    List<String> modes = new ArrayList<>();
    for (String replica : List.of("api-1", "api-2")) {
      Compose.Result r =
          compose.run(Duration.ofSeconds(10), "exec", "-T", replica, "printenv", variable);
      // stderr is merged into the output; the value is the last line.
      List<String> lines = r.output().trim().lines().toList();
      String mode = r.exitCode() == 0 && !lines.isEmpty() ? lines.getLast().trim() : "";
      modes.add(replica + "=" + (mode.isEmpty() ? defaultValue + " (unset)" : mode));
    }
    return modes.stream().map(m -> m.substring(m.indexOf('=') + 1)).distinct().count() == 1
        ? modes.get(0).substring(modes.get(0).indexOf('=') + 1)
        : String.join(", ", modes);
  }

  private static String git(Path dir, String... args) {
    List<String> cmd = new ArrayList<>(List.of("git"));
    cmd.addAll(List.of(args));
    return Compose.exec(dir, Duration.ofSeconds(10), cmd).output().trim();
  }

  private static void usage(String problem) {
    System.err.println("chaos-bench: " + problem);
    System.err.println(
        "usage: --target=local (--all | --scenario=T1,L1,F1..F9) [--quick] [--calibrate] [--base-url=http://localhost:8080]");
    System.exit(2);
  }
}
