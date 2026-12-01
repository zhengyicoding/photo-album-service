package com.example.album.chaos.score;

import com.example.album.chaos.log.Event;
import com.example.album.chaos.log.RequestRecord;
import com.example.album.chaos.log.SlowClientRecord;
import com.example.album.chaos.rubric.Threshold;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Computes one threshold's metric over a run (definitions.threshold_format.metrics). Returns {@code
 * NaN} when there is no data (which fails the criterion), and +∞ where the rubric says a value is
 * infinite (e.g. a large upload that never completes).
 *
 * <p>Only {@code standard_mix} rows enter error-rate and latency metrics unless the threshold names
 * another population; {@code poll}, {@code completion} and {@code seed} rows never do.
 */
public final class Metrics {

  private static final Set<String> READS = Set.of("album_get", "album_list");
  private static final long SLOW_CLIENT_CENSOR_MS = 60_000;

  private final RunData run;
  private final int stableRunSeconds;
  private final int maxObservationSeconds;

  public Metrics(RunData run, int stableRunSeconds, int maxObservationSeconds) {
    this.run = run;
    this.stableRunSeconds = stableRunSeconds;
    this.maxObservationSeconds = maxObservationSeconds;
  }

  /** definitions.error: 5xx, or no response at all. 4xx is never an error. */
  public static boolean isError(RequestRecord r) {
    return r.status() == null || r.status() >= 500;
  }

  /** F7: a 503 carrying Retry-After is load shedding. */
  public static boolean isShed(RequestRecord r) {
    return Objects.equals(r.status(), 503) && r.retryAfter();
  }

  public double compute(Threshold t, RunData.@org.jspecify.annotations.Nullable Step step) {
    long[] w = window(t.window(), step);
    List<RequestRecord> sel = select(t, w);
    return switch (t.metric()) {
      case "error_rate" -> ratio(sel, Metrics::isError);
      case "non_shed_error_rate" -> ratio(sel, r -> isError(r) && !isShed(r));
      case "timeout_count" ->
          sel.stream().filter(r -> RequestRecord.TIMEOUT.equals(r.errorType())).count();
      case "latency" -> percentile(latencies(sel, t.filter()), t.statistic());
      case "end_to_end_latency" -> percentile(endToEnd(sel), t.statistic());
      case "completion_latency" -> percentile(completionLatencies(), t.statistic());
      case "completed_fraction" -> completedFraction();
      case "last_error_offset" -> lastErrorOffset(sel);
      case "recovery_time" -> recoveryTimeSeconds();
      case "fraction_5xx_503_with_retry_after" -> fraction5xxShed(sel);
      case "fraction_202_or_503_with_retry_after" ->
          ratio(sel, r -> Objects.equals(r.status(), 202) || isShed(r));
      case "achieved_rate_ratio" -> achievedRate(sel, step);
      case "container_exit_count" -> run.containerExits();
      case "non_4xx_count" ->
          sel.stream()
              .filter(r -> r.status() == null || r.status() < 400 || r.status() > 499)
              .count();
      case "slow_client_server_end" -> slowClientEnd(t.statistic(), w);
      default -> throw new IllegalArgumentException("Unknown metric " + t.metric());
    };
  }

  // ---- windows and selection --------------------------------------------------------------------

  long[] window(
      @org.jspecify.annotations.Nullable String name,
      RunData.@org.jspecify.annotations.Nullable Step step) {
    if (name == null) {
      return new long[] {Long.MIN_VALUE, Long.MAX_VALUE};
    }
    return switch (name) {
      case "fault" -> new long[] {run.event(Event.FAULT_START), run.event(Event.FAULT_STOP)};
      case "phase_b" -> new long[] {run.event(Event.PHASE_B_START), run.event(Event.FAULT_STOP)};
      case "fault_plus_60s" ->
          new long[] {run.event(Event.FAULT_START), run.event(Event.FAULT_STOP) + 60_001};
      case "kill_plus_60s" ->
          new long[] {run.event(Event.FAULT_START), run.event(Event.FAULT_START) + 60_001};
      case "kill_minus_1s_plus_60s" ->
          new long[] {run.event(Event.FAULT_START) - 1_000, run.event(Event.FAULT_START) + 60_001};
      case "fault_through_post" ->
          new long[] {run.event(Event.FAULT_START), run.event(Event.POST_END)};
      case "after_fault" -> new long[] {run.event(Event.FAULT_STOP), Long.MAX_VALUE};
      case "step_scored" -> {
        if (step == null) {
          throw new IllegalArgumentException("step_scored needs a step");
        }
        yield new long[] {step.scoredFromMs(), step.scoredToMs()};
      }
      case "l1_scored" -> {
        RunData.Window l1 =
            Objects.requireNonNull(run.scoredWindow(), "L1 run has no scored window");
        yield new long[] {l1.fromMs(), l1.toMs()};
      }
      default -> throw new IllegalArgumentException("Unknown window " + name);
    };
  }

  List<RequestRecord> select(Threshold t, long[] w) {
    String kind =
        switch (t.population()) {
          case "flood" -> RequestRecord.Kind.FLOOD;
          default -> RequestRecord.Kind.STANDARD_MIX;
        };
    Predicate<RequestRecord> endpoint = endpointFilter(t.endpoints());
    return run.rows().stream()
        .filter(r -> r.kind().equals(kind))
        .filter(r -> r.startMs() >= w[0] && r.startMs() < w[1])
        .filter(kind.equals(RequestRecord.Kind.FLOOD) ? r -> true : endpoint)
        .toList();
  }

  static Predicate<RequestRecord> endpointFilter(List<String> endpoints) {
    if (endpoints.contains("all")) {
      return r -> true;
    }
    return r -> {
      for (String e : endpoints) {
        if (e.equals(r.op()) || (e.equals("reads") && READS.contains(r.op()))) {
          return true;
        }
      }
      return false;
    };
  }

  // ---- metric implementations -------------------------------------------------------------------

  static double ratio(List<RequestRecord> sel, Predicate<RequestRecord> p) {
    if (sel.isEmpty()) {
      return Double.NaN;
    }
    return (double) sel.stream().filter(p).count() / sel.size();
  }

  static double[] latencies(
      List<RequestRecord> sel, @org.jspecify.annotations.Nullable String filter) {
    return sel.stream()
        .filter(
            r ->
                filter == null
                    ? r.hasResponse() || RequestRecord.TIMEOUT.equals(r.errorType())
                    : switch (filter) {
                      case "status_503" -> Objects.equals(r.status(), 503);
                      case "shed" -> isShed(r);
                      default -> throw new IllegalArgumentException("Unknown filter " + filter);
                    })
        .mapToDouble(RequestRecord::latencyMs)
        .toArray();
  }

  /** Nearest-rank percentile; {@code max} is the largest value. NaN if there are no values. */
  public static double percentile(
      double[] values, @org.jspecify.annotations.Nullable String statistic) {
    if (values.length == 0) {
      return Double.NaN;
    }
    double[] v = values.clone();
    Arrays.sort(v);
    String stat = statistic == null ? "p99" : statistic;
    if (stat.equals("max")) {
      return v[v.length - 1];
    }
    double p = Double.parseDouble(stat.substring(1)) / 100.0;
    int rank = (int) Math.ceil(p * v.length);
    return v[Math.max(0, rank - 1)];
  }

  double[] endToEnd(List<RequestRecord> sel) {
    Map<String, RequestRecord> completions = completions();
    return sel.stream()
        .mapToDouble(
            r -> {
              if (Objects.equals(r.status(), 201)) {
                return r.latencyMs();
              }
              if (Objects.equals(r.status(), 202)) {
                RequestRecord c = completions.get(r.rid());
                return c != null && c.completedMs() != null
                    ? c.completedMs() - r.startMs()
                    : Double.POSITIVE_INFINITY;
              }
              return Double.POSITIVE_INFINITY;
            })
        .toArray();
  }

  private Map<String, RequestRecord> completions() {
    Map<String, RequestRecord> m = new HashMap<>();
    for (RequestRecord r : run.rows()) {
      if (r.kind().equals(RequestRecord.Kind.COMPLETION)) {
        m.put(r.rid(), r);
      }
    }
    return m;
  }

  /** F6 population: uploads that got 202 within ±30 s of the kill. */
  private List<RequestRecord> accepted202AroundKill() {
    long kill = run.event(Event.FAULT_START);
    return run.rows().stream()
        .filter(r -> r.kind().equals(RequestRecord.Kind.STANDARD_MIX))
        .filter(r -> Objects.equals(r.status(), 202))
        .filter(r -> r.endMs() >= kill - 30_000 && r.endMs() <= kill + 30_000)
        .toList();
  }

  double[] completionLatencies() {
    Map<String, RequestRecord> completions = completions();
    return accepted202AroundKill().stream()
        .mapToDouble(
            r -> {
              RequestRecord c = completions.get(r.rid());
              return c != null && c.completedMs() != null
                  ? (c.completedMs() - r.endMs()) / 1000.0
                  : Double.POSITIVE_INFINITY;
            })
        .toArray();
  }

  double completedFraction() {
    List<RequestRecord> accepted = accepted202AroundKill();
    if (accepted.isEmpty()) {
      return Double.NaN;
    }
    Map<String, RequestRecord> completions = completions();
    long done =
        accepted.stream()
            .filter(
                r ->
                    completions.containsKey(r.rid())
                        && completions.get(r.rid()).completedMs() != null)
            .count();
    return (double) done / accepted.size();
  }

  double lastErrorOffset(List<RequestRecord> sel) {
    long start = run.event(Event.FAULT_START);
    return sel.stream().filter(Metrics::isError).mapToLong(RequestRecord::endMs).max().stream()
        .mapToDouble(end -> Math.max(0, (end - start) / 1000.0))
        .findFirst()
        .orElse(0);
  }

  /**
   * definitions.recovery_time: seconds from t_fault_stop to the start of the first run of {@code
   * stableRunSeconds} consecutive good 1-s buckets (error rate ≤ 0.1%; an empty bucket is good),
   * looked for within {@code maxObservationSeconds}. +∞ if there is none.
   */
  double recoveryTimeSeconds() {
    long stop = run.event(Event.FAULT_STOP);
    int horizon = maxObservationSeconds + stableRunSeconds;
    long[] total = new long[horizon];
    long[] errors = new long[horizon];
    for (RequestRecord r : run.rows()) {
      if (!r.kind().equals(RequestRecord.Kind.STANDARD_MIX) || r.startMs() < stop) {
        continue;
      }
      int b = (int) ((r.startMs() - stop) / 1000);
      if (b < horizon) {
        total[b]++;
        if (isError(r)) {
          errors[b]++;
        }
      }
    }
    for (int i = 0; i <= maxObservationSeconds; i++) {
      boolean stable = true;
      for (int j = i; j < i + stableRunSeconds; j++) {
        if (total[j] > 0 && (double) errors[j] / total[j] > 0.001) {
          stable = false;
          break;
        }
      }
      if (stable) {
        return i;
      }
    }
    return Double.POSITIVE_INFINITY;
  }

  static double fraction5xxShed(List<RequestRecord> sel) {
    List<RequestRecord> fivexx =
        sel.stream().filter(r -> r.status() != null && r.status() >= 500).toList();
    if (fivexx.isEmpty()) {
      return 1;
    }
    return (double) fivexx.stream().filter(Metrics::isShed).count() / fivexx.size();
  }

  static double achievedRate(
      List<RequestRecord> sel, RunData.@org.jspecify.annotations.Nullable Step step) {
    if (step == null) {
      throw new IllegalArgumentException("achieved_rate_ratio needs a step");
    }
    double seconds = (step.scoredToMs() - step.scoredFromMs()) / 1000.0;
    long answered = sel.stream().filter(RequestRecord::hasResponse).count();
    return answered / (step.rps() * seconds);
  }

  double slowClientEnd(@org.jspecify.annotations.Nullable String statistic, long[] w) {
    List<Double> ends = new ArrayList<>();
    for (SlowClientRecord c : run.slowClients()) {
      if (c.firstByteMs() < w[0] || c.firstByteMs() >= w[1]) {
        continue;
      }
      long lived = c.endMs() - c.firstByteMs();
      if (c.endedByServer()) {
        ends.add(lived / 1000.0);
      } else if (c.endReason().equals(SlowClientRecord.RAN_TO_COMPLETION)) {
        ends.add(Double.POSITIVE_INFINITY);
      } else if (lived >= SLOW_CLIENT_CENSOR_MS) {
        ends.add(Double.POSITIVE_INFINITY); // still open after 60 s when we stopped it
      }
      // else: stopped by the harness before 60 s had passed: no verdict either way
    }
    return percentile(ends.stream().mapToDouble(Double::doubleValue).toArray(), statistic);
  }
}
