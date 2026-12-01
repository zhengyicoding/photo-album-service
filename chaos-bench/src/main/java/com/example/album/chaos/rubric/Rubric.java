package com.example.album.chaos.rubric;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.yaml.snakeyaml.Yaml;

/**
 * Typed view of chaos-bench/rubric.yaml (v1.1). The scorer takes every number from here; nothing
 * scoring-related is hard-coded. Scenario load parameters that the rubric states only in prose live
 * in {@code ScenarioCatalog}, which a test checks against this file's prose.
 */
public final class Rubric {

  /** A scored criterion. */
  public record Criterion(String id, int points, String rule, List<Threshold> thresholds) {}

  /** One scenario's scoring-relevant fields. */
  public record Scenario(
      String id,
      String category,
      int points,
      boolean requiresAsyncPath,
      @Nullable Integer durationSeconds,
      List<Criterion> criteria,
      Map<String, Object> raw) {}

  private static final Set<String> KNOWN_KEYS =
      Set.of(
          "metric",
          "population",
          "endpoints",
          "window",
          "statistic",
          "filter",
          "op",
          "value",
          "value_ref",
          "unit");

  private final Map<String, Object> root;
  private final Map<String, Scenario> scenarios = new LinkedHashMap<>();

  private Rubric(Map<String, Object> root) {
    this.root = root;
    for (Map.Entry<String, Object> e : map(root.get("scenarios")).entrySet()) {
      scenarios.put(e.getKey(), scenario(e.getKey(), map(e.getValue())));
    }
  }

  public static Rubric load(Path file) {
    try (InputStream in = Files.newInputStream(file)) {
      Map<String, Object> root = new Yaml().load(in);
      return new Rubric(root);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  public String version() {
    return String.valueOf(root.get("version"));
  }

  public Map<String, Scenario> scenarios() {
    return scenarios;
  }

  public Scenario scenario(String id) {
    Scenario s = scenarios.get(id);
    if (s == null) {
      throw new IllegalArgumentException("No scenario " + id + " in rubric");
    }
    return s;
  }

  /** {@code reference_rps} for a target; null while it is an unfilled fill-once/placeholder. */
  public @Nullable Double referenceRps(String target) {
    return value(at("definitions", "reference_rates", target, "reference_rps"));
  }

  public @Nullable Double targetRps(String target) {
    return value(at("targets", "throughput", target, "target_rps"));
  }

  /** An SLO value, e.g. {@code album_get_p99_ms}; null while an unfilled AWS placeholder. */
  public @Nullable Double slo(String target, String key) {
    return value(at("slos", target, key));
  }

  /**
   * Every value a scored run on {@code target} needs that is still null: the target's reference
   * rate, its throughput target, and its SLOs (definitions.scored_run_preconditions). Empty means
   * scored runs are allowed.
   */
  public List<String> missingForScoredRun(String target) {
    List<String> missing = new ArrayList<>();
    if (referenceRps(target) == null) {
      missing.add("definitions.reference_rates." + target + ".reference_rps");
    }
    if (targetRps(target) == null) {
      missing.add("targets.throughput." + target + ".target_rps");
    }
    for (String key : map(at("slos", target)).keySet()) {
      if (slo(target, key) == null) {
        missing.add("slos." + target + "." + key);
      }
    }
    return missing;
  }

  public int stableRunSeconds() {
    return ((Number) at("definitions", "recovery_time", "stable_run_seconds")).intValue();
  }

  public int maxRecoveryObservationSeconds() {
    return ((Number) at("definitions", "recovery_time", "max_observation_seconds")).intValue();
  }

  public Map<String, Object> timeline() {
    return map(at("definitions", "scenario_timeline"));
  }

  public int runs(String scenarioId) {
    return ((Number) at("definitions", "noise", scenarioId)).intValue();
  }

  public int clientTimeoutMs() {
    return ((Number) at("definitions", "load_model", "client_timeout_ms")).intValue();
  }

  public int completionPollIntervalMs() {
    return ((Number) at("definitions", "measurement", "completion_poll_interval_ms")).intValue();
  }

  public int coreTotal() {
    return ((Number) at("totals", "core")).intValue();
  }

  public int fullTotal() {
    return ((Number) at("totals", "full")).intValue();
  }

  public Map<String, Object> raw() {
    return root;
  }

  /** Walks a path of map keys. */
  public @Nullable Object at(String... path) {
    Object cur = root;
    for (String p : path) {
      if (!(cur instanceof Map<?, ?> m)) {
        return null;
      }
      cur = m.get(p);
    }
    return cur;
  }

  private static @Nullable Double value(@Nullable Object block) {
    if (block instanceof Map<?, ?> m && m.get("value") instanceof Number n) {
      return n.doubleValue();
    }
    return null;
  }

  private static Scenario scenario(String id, Map<String, Object> m) {
    List<Criterion> criteria = new ArrayList<>();
    Object list = m.get("criteria");
    if (list instanceof List<?> l) {
      for (Object o : l) {
        Map<String, Object> c = map(o);
        criteria.add(
            new Criterion(
                (String) c.get("id"),
                ((Number) c.get("points")).intValue(),
                (String) c.get("rule"),
                thresholds(c.get("threshold"))));
      }
    }
    int points =
        m.get("points") instanceof Number n
            ? n.intValue()
            : criteria.stream().mapToInt(Criterion::points).sum();
    Object fault = m.get("fault");
    Integer duration =
        fault instanceof Map<?, ?> f && f.get("duration_seconds") instanceof Number n
            ? n.intValue()
            : m.get("duration_seconds") instanceof Number n2 ? n2.intValue() : null;
    return new Scenario(
        id,
        (String) m.get("category"),
        points,
        Boolean.TRUE.equals(m.get("requires_async_path")),
        duration,
        criteria,
        m);
  }

  /** A threshold field: one block, or a list that must all pass. */
  public static List<Threshold> thresholds(@Nullable Object node) {
    List<Threshold> out = new ArrayList<>();
    if (node instanceof List<?> l) {
      l.forEach(b -> out.add(threshold(map(b))));
    } else if (node != null) {
      out.add(threshold(map(node)));
    }
    return out;
  }

  static Threshold threshold(Map<String, Object> b) {
    Object eps = b.getOrDefault("endpoints", "all");
    List<String> endpoints = new ArrayList<>();
    if (eps instanceof List<?> l) {
      l.forEach(e -> endpoints.add(String.valueOf(e)));
    } else {
      endpoints.add(String.valueOf(eps));
    }
    Map<String, Object> flags = new LinkedHashMap<>();
    b.forEach(
        (k, v) -> {
          if (!KNOWN_KEYS.contains(k)) {
            flags.put(k, v);
          }
        });
    return new Threshold(
        (String) b.get("metric"),
        (String) b.getOrDefault("population", "standard_mix"),
        endpoints,
        (String) b.get("window"),
        (String) b.get("statistic"),
        (String) b.get("filter"),
        Threshold.Op.parse((String) b.get("op")),
        b.get("value") instanceof Number n ? n.doubleValue() : null,
        (String) b.get("value_ref"),
        (String) b.get("unit"),
        flags);
  }

  @SuppressWarnings("unchecked")
  static Map<String, Object> map(@Nullable Object o) {
    return o == null ? Map.of() : (Map<String, Object>) o;
  }
}
