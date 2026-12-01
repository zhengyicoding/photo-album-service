package com.example.album.chaos.report;

import com.example.album.chaos.log.Event;
import com.example.album.chaos.log.RequestRecord;
import com.example.album.chaos.score.Metrics;
import com.example.album.chaos.score.RunData;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * definitions.measurement.percentiles_reported: p50/p95/p99/max per endpoint class per window, for
 * standard-mix rows only. Large-upload latency here is accept latency (time to 201/202).
 */
public final class LatencySummary {

  /** One endpoint class in one window. */
  public record Stats(long count, long errors, double p50, double p95, double p99, double max) {}

  private static final List<String> CLASSES =
      List.of("all", "album_get", "album_list", "album_create", "small_upload", "large_upload");

  private LatencySummary() {}

  public static Map<String, Map<String, Stats>> of(RunData run) {
    Map<String, long[]> windows = new LinkedHashMap<>();
    if (run.events().containsKey(Event.FAULT_START)) {
      windows.put(
          "pre_fault", new long[] {run.event(Event.LOAD_START), run.event(Event.FAULT_START)});
      windows.put("fault", new long[] {run.event(Event.FAULT_START), run.event(Event.FAULT_STOP)});
      windows.put("post_fault", new long[] {run.event(Event.FAULT_STOP), Long.MAX_VALUE});
    } else if (run.scoredWindow() != null) {
      windows.put("scored", new long[] {run.scoredWindow().fromMs(), run.scoredWindow().toMs()});
    }
    for (int i = 0; i < run.steps().size(); i++) {
      RunData.Step s = run.steps().get(i);
      windows.put(
          "step_" + i + "_" + s.rps() + "rps", new long[] {s.scoredFromMs(), s.scoredToMs()});
    }
    Map<String, Map<String, Stats>> out = new LinkedHashMap<>();
    for (Map.Entry<String, long[]> w : windows.entrySet()) {
      Map<String, Stats> byClass = new LinkedHashMap<>();
      for (String c : CLASSES) {
        List<RequestRecord> sel =
            run.rows().stream()
                .filter(r -> r.kind().equals(RequestRecord.Kind.STANDARD_MIX))
                .filter(r -> c.equals("all") || r.op().equals(c))
                .filter(r -> r.startMs() >= w.getValue()[0] && r.startMs() < w.getValue()[1])
                .toList();
        double[] lat =
            sel.stream()
                .filter(RequestRecord::hasResponse)
                .mapToDouble(RequestRecord::latencyMs)
                .toArray();
        byClass.put(
            c,
            new Stats(
                sel.size(),
                sel.stream().filter(Metrics::isError).count(),
                Metrics.percentile(lat, "p50"),
                Metrics.percentile(lat, "p95"),
                Metrics.percentile(lat, "p99"),
                Metrics.percentile(lat, "max")));
      }
      out.put(w.getKey(), byClass);
    }
    return out;
  }
}
