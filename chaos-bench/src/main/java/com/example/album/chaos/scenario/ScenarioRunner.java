package com.example.album.chaos.scenario;

import com.example.album.chaos.audit.AuditResult;
import com.example.album.chaos.audit.Auditor;
import com.example.album.chaos.faults.ComposeKillFault;
import com.example.album.chaos.faults.ContainerWatch;
import com.example.album.chaos.faults.Fault;
import com.example.album.chaos.faults.SlowClients;
import com.example.album.chaos.faults.ToxiproxyFault;
import com.example.album.chaos.health.HealthProbe;
import com.example.album.chaos.infra.Compose;
import com.example.album.chaos.infra.Out;
import com.example.album.chaos.load.GatlingRunner;
import com.example.album.chaos.load.LoadPlan;
import com.example.album.chaos.load.OpFeeder;
import com.example.album.chaos.load.SimulationParams;
import com.example.album.chaos.log.Event;
import com.example.album.chaos.log.NdjsonLog;
import com.example.album.chaos.log.RequestRecord;
import com.example.album.chaos.log.SlowClientRecord;
import com.example.album.chaos.quiesce.ApiProbe;
import com.example.album.chaos.quiesce.Quiescer;
import com.example.album.chaos.rubric.Rubric;
import com.example.album.chaos.score.RunData;
import eu.rekawek.toxiproxy.ToxiproxyClient;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Predicate;
import org.jspecify.annotations.Nullable;

/**
 * Runs one scenario run end to end (definitions.scenario_timeline): health probe, load with the
 * fault scheduled against the load's start, drain, audit at the rubric's audit start, health probe.
 */
public final class ScenarioRunner {

  private static final List<String> REPLICAS = List.of("api-1", "api-2");
  private static final String PG_PROXY = "postgres";
  private static final String S3_PROXY = "s3";

  private final Rubric rubric;
  private final Settings settings;
  private final Compose compose;
  private final HealthProbe health;
  private final ToxiproxyClient toxiproxy;
  private volatile List<Long> albums;
  private volatile List<RequestRecord> seedRows;
  private volatile com.example.album.chaos.audit.UploadLedger ledger =
      new com.example.album.chaos.audit.UploadLedger(System.currentTimeMillis());
  private final Quiescer quiescer;

  public ScenarioRunner(
      Rubric rubric,
      Settings settings,
      Compose compose,
      HealthProbe health,
      ToxiproxyClient toxiproxy,
      List<Long> albums,
      List<RequestRecord> seedRows) {
    this.rubric = rubric;
    this.settings = settings;
    this.compose = compose;
    this.health = health;
    this.toxiproxy = toxiproxy;
    this.albums = albums;
    this.seedRows = seedRows;
    this.quiescer =
        new Quiescer(
            new ApiProbe(
                compose, REPLICAS, "jdbc:postgresql://localhost:5433/album", "album", "album"),
            QUIESCE_TIMEOUT,
            Duration.ofSeconds(1));
  }

  /** Quiesce budget between runs; hitting it is recorded as a finding, then the next run starts. */
  public static final Duration QUIESCE_TIMEOUT = Duration.ofMinutes(3);

  /** After a stack reset: new seed data, and a ledger that starts now (the old DB is gone). */
  public void resetData(List<Long> albums, List<RequestRecord> seedRows) {
    this.albums = List.copyOf(albums);
    this.seedRows = List.copyOf(seedRows);
    this.ledger = new com.example.album.chaos.audit.UploadLedger(System.currentTimeMillis());
  }

  /** The reference rate a run uses: the rubric's, or the fixed quick rate. */
  public double referenceRps() {
    if (settings.quick()) {
      return Settings.QUICK_RPS;
    }
    Double ref = rubric.referenceRps(settings.target());
    if (ref == null) {
      throw new IllegalStateException(
          "reference_rps is still null (fill-once): only T1 --calibrate can run");
    }
    return ref;
  }

  private int sec(String key) {
    return ((Number) rubric.timeline().get(key)).intValue();
  }

  // ---- T1
  // -----------------------------------------------------------------------------------------

  /** Steps until one fails ({@code stepPasses}) or max_rps; one Gatling run per step. */
  public RunData runT1(int runIndex, Predicate<RunData> stepPasses) throws Exception {
    Map<String, Object> proc = map(rubric.scenario("T1").raw().get("procedure"));
    double rps = ((Number) proc.get("first_step_rps")).doubleValue();
    double mult = ((Number) proc.get("step_multiplier")).doubleValue();
    int stepSeconds = settings.quick() ? 15 : ((Number) proc.get("step_seconds")).intValue();
    int warm = settings.quick() ? 5 : ((Number) proc.get("step_warm_up_seconds")).intValue();
    double max = ((Number) proc.get("max_rps")).doubleValue();
    int maxSteps = settings.quick() ? 3 : Integer.MAX_VALUE;

    Path dir = runDir("T1", runIndex);
    HealthProbe.Result before = health.awaitReady(Duration.ofSeconds(60));
    if (!before.ready()) {
      return notRun("T1", before);
    }
    List<RequestRecord> rows = new ArrayList<>();
    List<RunData.Step> steps = new ArrayList<>();
    Map<String, Long> events = new LinkedHashMap<>();
    for (int i = 0; i < maxSteps && rps <= max; i++) {
      double stepRps = Math.round(rps * 100) / 100.0;
      Out.info("T1 run %s step %s: %s rps for %s s", runIndex, i, stepRps, stepSeconds);
      Path file = dir.resolve("step-" + i + ".ndjson");
      Load load =
          startLoad(
              LoadPlan.of(List.of(new LoadPlan.Segment(stepRps, Duration.ofSeconds(stepSeconds)))),
              file,
              dir.resolve("gatling-" + i),
              "T1-" + runIndex + "-" + i);
      long t0 = load.awaitStart();
      load.join();
      rows.addAll(NdjsonLog.read(file, RequestRecord.class));
      steps.add(new RunData.Step(stepRps, t0 + warm * 1000L, t0 + stepSeconds * 1000L));
      events.put("step_" + i + "_start", t0);
      RunData sofar =
          new RunData(
              "T1",
              rows,
              List.of(),
              events,
              List.copyOf(steps),
              null,
              0,
              null,
              before,
              null,
              false,
              null,
              List.of());
      if (!stepPasses.test(sofar)) {
        break;
      }
      rps *= mult;
    }
    return finish("T1", dir, rows, List.of(), events, steps, null, 0, Long.MIN_VALUE, before);
  }

  // ---- L1 and F scenarios
  // -------------------------------------------------------------------------

  public RunData run(String id, int runIndex) throws Exception {
    Path dir = runDir(id, runIndex);
    ToxiproxyFault.reset(toxiproxy);
    HealthProbe.Result before = health.awaitReady(Duration.ofSeconds(60));
    if (!before.ready()) {
      return notRun(id, before);
    }
    double ref = referenceRps();
    double rate = ScenarioCatalog.LOAD.get(id).value() * ref;
    int warm = settings.quick() ? 10 : sec("warm_up_seconds");
    Path file = dir.resolve("requests.ndjson");

    if (id.equals("L1")) {
      int duration = settings.quick() ? 60 : rubric.scenario("L1").durationSeconds();
      int l1Warm =
          settings.quick()
              ? 10
              : ((Number) rubric.scenario("L1").raw().get("warm_up_seconds")).intValue();
      Load load =
          startLoad(
              LoadPlan.of(
                  List.of(
                      new LoadPlan.Segment(rate, Duration.ofSeconds(l1Warm)),
                      new LoadPlan.Segment(rate, Duration.ofSeconds(duration)))),
              file,
              dir.resolve("gatling"),
              "L1-" + runIndex);
      long t0 = load.awaitStart();
      load.join();
      List<RequestRecord> rows = NdjsonLog.read(file, RequestRecord.class);
      Map<String, Long> events = Map.of(Event.LOAD_START, t0);
      RunData.Window w = new RunData.Window(t0 + l1Warm * 1000L, t0 + (l1Warm + duration) * 1000L);
      return finish(id, dir, rows, List.of(), events, List.of(), w, 0, w.toMs(), before);
    }

    int pre = settings.quick() ? 10 : sec("pre_fault_seconds");
    int post = settings.quick() ? 30 : sec("post_fault_seconds");
    int faultSeconds = faultSeconds(id);
    double faultRate = id.equals("F7") ? ScenarioCatalog.F7_SPIKE.value() * ref : rate;
    List<LoadPlan.Segment> segments =
        List.of(
            new LoadPlan.Segment(rate, Duration.ofSeconds(warm + pre)),
            new LoadPlan.Segment(faultRate, Duration.ofSeconds(faultSeconds)),
            new LoadPlan.Segment(rate, Duration.ofSeconds(post)));
    LoadPlan plan =
        id.equals("F8")
            ? new LoadPlan(
                segments,
                ScenarioCatalog.F8_FLOOD.value() * ref,
                ScenarioCatalog.F8_OVERSIZED_RPS.value(),
                Duration.ofSeconds(warm + pre),
                Duration.ofSeconds(faultSeconds))
            : LoadPlan.of(segments);

    Path slowFile = dir.resolve("slow_clients.ndjson");
    NdjsonLog slowLog = new NdjsonLog(slowFile);
    List<Phase> phases = phases(id, slowLog);
    ContainerWatch watch = new ContainerWatch(compose, REPLICAS);
    Map<String, String> containersBefore = watch.snapshot();

    Load load = startLoad(plan, file, dir.resolve("gatling"), id + "-" + runIndex);
    long t0 = load.awaitStart();
    Map<String, Long> events = new LinkedHashMap<>();
    events.put(Event.LOAD_START, t0);
    sleepUntil(t0 + (warm + pre) * 1000L);
    events.put(Event.FAULT_START, System.currentTimeMillis());
    Out.info("%s: fault start (%s)", id, phases.get(0).fault().describe());
    long phaseStart = System.currentTimeMillis();
    for (int i = 0; i < phases.size(); i++) {
      Phase p = phases.get(i);
      if (i == 1) {
        events.put(Event.PHASE_B_START, System.currentTimeMillis());
      }
      p.fault().start();
      sleepUntil(phaseStart + p.seconds() * 1000L);
      p.fault().stop();
      phaseStart = System.currentTimeMillis();
    }
    events.put(Event.FAULT_STOP, System.currentTimeMillis());
    events.put(Event.POST_END, t0 + (warm + pre + faultSeconds + post) * 1000L);
    Out.info("%s: fault stop", id);
    load.join();
    slowLog.close();
    Map<String, String> containersAfter = watch.snapshot();
    int exits = ContainerWatch.exits(containersBefore, containersAfter);

    List<RequestRecord> rows = NdjsonLog.read(file, RequestRecord.class);
    List<SlowClientRecord> slow = NdjsonLog.read(slowFile, SlowClientRecord.class);
    return finish(
        id, dir, rows, slow, events, List.of(), null, exits, events.get(Event.FAULT_STOP), before);
  }

  /** A fault and how long it is held (F4 has two phases). */
  record Phase(Fault fault, int seconds) {}

  private List<Phase> phases(String id, NdjsonLog slowLog) {
    int d = faultSeconds(id);
    return switch (id) {
      case "F1" ->
          List.of(
              new Phase(
                  new ComposeKillFault(compose, health, "api-1"),
                  (int) ScenarioCatalog.F1_RESTART_AFTER_S.value()));
      case "F2" -> List.of(new Phase(ToxiproxyFault.disable(toxiproxy, PG_PROXY), d));
      case "F3" ->
          List.of(
              new Phase(
                  ToxiproxyFault.latency(
                      toxiproxy, PG_PROXY, (long) ScenarioCatalog.F3_LATENCY_MS.value()),
                  d));
      case "F4" -> {
        int a = (int) ScenarioCatalog.F4_PHASE_A_S.value();
        yield List.of(
            new Phase(
                ToxiproxyFault.latency(
                    toxiproxy, S3_PROXY, (long) ScenarioCatalog.F4_PHASE_A_LATENCY_MS.value()),
                a),
            new Phase(ToxiproxyFault.disable(toxiproxy, S3_PROXY), d - a));
      }
      case "F7" -> List.of(new Phase(Fault.none("5x arrival rate (load plan)"), d));
      case "F8" -> List.of(new Phase(Fault.none("bad-input flood (load plan)"), d));
      case "F9" -> {
        URIParts u = URIParts.of(settings.baseUrl());
        yield List.of(
            new Phase(
                new SlowClients(
                    u.host(),
                    u.port(),
                    "/albums/" + albums.get(0) + "/photos",
                    (int) ScenarioCatalog.F9_CLIENTS.value(),
                    (int) (ScenarioCatalog.F9_BODY_KIB.value() * 1024),
                    (int) (ScenarioCatalog.F9_RATE_KIB_S.value() * 1024),
                    slowLog),
                d));
      }
      default -> throw new IllegalArgumentException("No fault for " + id);
    };
  }

  private int faultSeconds(String id) {
    if (id.equals("F1")) {
      return (int) ScenarioCatalog.F1_RESTART_AFTER_S.value();
    }
    Integer d = rubric.scenario(id).durationSeconds();
    if (d == null) {
      throw new IllegalStateException(id + " has no duration_seconds");
    }
    return d;
  }

  // ---- shared tail: audit and health
  // ---------------------------------------------------------------

  private RunData finish(
      String id,
      Path dir,
      List<RequestRecord> rows,
      List<SlowClientRecord> slow,
      Map<String, Long> events,
      List<RunData.Step> steps,
      RunData.@Nullable Window window,
      int exits,
      long faultStopMs,
      HealthProbe.Result before) {
    long lastResponse =
        rows.stream().mapToLong(RequestRecord::endMs).max().orElse(System.currentTimeMillis());
    long auditAt =
        Math.max(faultStopMs == Long.MIN_VALUE ? 0 : faultStopMs + 55_000, lastResponse + 15_000);
    Out.info("%s: audit in %s s", id, Math.max(0, (auditAt - System.currentTimeMillis()) / 1000));
    sleepUntil(auditAt);
    List<RequestRecord> audited = new ArrayList<>(seedRows);
    audited.addAll(rows);
    ledger.add(rows, slow.size());
    AuditResult audit;
    try (Auditor auditor = new Auditor(Auditor.Target.localCompose())) {
      // The ledger spans every run of this invocation: a request whose client timed out can still
      // create its row after the next run has started (seen in calibration 20261201T220550Z).
      // Slow-client uploads that complete also create rows; the ledger counts them.
      audit = auditor.audit(audited, ledger);
    }
    Out.info(
        "%s: audit %s", id, audit.invalid() ? "INVALID" : audit.passed() ? "passed" : "FAILED");
    HealthProbe.Result after = health.awaitReady(Duration.ofSeconds(60));
    if (!after.ready()) {
      Out.info("%s: not ready after the scenario; restoring the stack", id);
      ToxiproxyFault.reset(toxiproxy);
      compose.run(Duration.ofMinutes(5), "up", "-d", "--wait");
    }
    writeJson(dir.resolve("audit.json"), audit);
    writeJson(dir.resolve("events.json"), events);
    writeJson(dir.resolve("health.json"), Map.of("before", before, "after", after));
    // Run isolation: the next run starts only once this one's work has drained from the server.
    // After the audit, so waiting can never mask an unresolved row the audit should see.
    Quiescer.Result quiesce = quiescer.await();
    if (quiesce.quiesced()) {
      Out.info("%s: quiesced in %.1f s", id, quiesce.millis() / 1000.0);
    } else {
      Out.info("%s: FINDING: %s", id, quiesce.finding());
    }
    writeJson(dir.resolve("quiesce.json"), quiesce);
    return new RunData(
        id, rows, slow, events, steps, window, exits, audit, before, after, false, quiesce,
        List.of());
  }

  private static void writeJson(Path file, Object value) {
    try {
      java.nio.file.Files.createDirectories(file.getParent());
      NdjsonLog.json().writerWithDefaultPrettyPrinter().writeValue(file.toFile(), value);
    } catch (java.io.IOException e) {
      throw new java.io.UncheckedIOException(e);
    }
  }

  private RunData notRun(String id, HealthProbe.Result before) {
    return new RunData(
        id, List.of(), List.of(), Map.of(), List.of(), null, 0, null, before, null, true, null,
        List.of());
  }

  // ---- load plumbing
  // -------------------------------------------------------------------------------

  /** A Gatling run in the background. */
  private record Load(
      Future<Integer> result, CountDownLatch started, AtomicLong t0, NdjsonLog log) {

    long awaitStart() throws InterruptedException {
      if (!started.await(60, TimeUnit.SECONDS)) {
        throw new IllegalStateException("Gatling did not start");
      }
      return t0.get();
    }

    void join() throws Exception {
      int code = result.get();
      log.close();
      if (code != 0) {
        throw new IllegalStateException("Gatling exited with " + code);
      }
    }
  }

  private final ExecutorService gatlingThread = Executors.newSingleThreadExecutor();

  private Load startLoad(LoadPlan plan, Path file, Path gatlingDir, String runTag) {
    NdjsonLog requestLog = new NdjsonLog(file);
    CountDownLatch started = new CountDownLatch(1);
    AtomicLong t0 = new AtomicLong();
    Map<String, Integer> weights = new LinkedHashMap<>();
    for (Map.Entry<String, Object> e :
        map(map(map(rubric.raw().get("definitions")).get("standard_mix")).get("weights"))
            .entrySet()) {
      weights.put(e.getKey(), ((Number) e.getValue()).intValue());
    }
    long seed =
        ((Number) map(map(rubric.raw().get("definitions")).get("standard_mix")).get("seed"))
            .longValue();
    OpFeeder ops = new OpFeeder(seed, weights, albums, runTag);
    SimulationParams params =
        new SimulationParams(
            settings.baseUrl(),
            plan,
            ops,
            albums,
            requestLog,
            rubric.clientTimeoutMs(),
            rubric.completionPollIntervalMs(),
            System.currentTimeMillis() + plan.total().toMillis() + 120_000,
            started,
            t0);
    Future<Integer> result = gatlingThread.submit(() -> GatlingRunner.run(params, gatlingDir));
    return new Load(result, started, t0, requestLog);
  }

  private Path runDir(String id, int runIndex) {
    return settings.reportDir().resolve(id + "-run" + runIndex);
  }

  private static void sleepUntil(long epochMs) {
    long wait = epochMs - System.currentTimeMillis();
    if (wait > 0) {
      try {
        Thread.sleep(wait);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
      }
    }
  }

  @SuppressWarnings("unchecked")
  private static Map<String, Object> map(@Nullable Object o) {
    return o == null ? Map.of() : (Map<String, Object>) o;
  }

  /** Host and port of a base URL. */
  record URIParts(String host, int port) {
    static URIParts of(String url) {
      java.net.URI u = java.net.URI.create(url);
      return new URIParts(u.getHost(), u.getPort() == -1 ? 80 : u.getPort());
    }
  }

  public void shutdown() {
    gatlingThread.shutdownNow();
  }
}
