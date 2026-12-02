package com.example.album.chaos;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

/**
 * Guards rubric.yaml v1.1: every criterion's machine-readable {@code threshold:} is well formed and
 * says exactly what its frozen prose {@code rule:} says (same number, unit and operator), the
 * fill-once and AWS-placeholder values are typed blocks, and the points add up.
 */
class RubricConsistencyTest {

  static final Path RUBRIC = Path.of("rubric.yaml");
  static final Set<String> OPS = Set.of("lt", "le", "eq", "ge");
  static final Set<String> UNITS = Set.of("ms", "s", "ratio", "count", "rps");
  static final Set<String> STATISTICS = Set.of("p50", "p95", "p99", "max");
  static final Set<String> ENDPOINTS =
      Set.of(
          "all",
          "reads",
          "album_get",
          "album_list",
          "album_create",
          "small_upload",
          "large_upload");
  static final Set<String> POPULATIONS =
      Set.of("standard_mix", "flood", "slow_clients", "accepted_202_kill_pm_30s");
  static final Set<String> FILTERS = Set.of("status_503", "shed");
  static final Map<String, String> SYMBOL = Map.of("lt", "<", "le", "≤", "ge", "≥");

  /** A threshold block together with the prose rule it must agree with. */
  record Check(String id, String prose, Map<String, Object> threshold) {}

  Map<String, Object> rubric;

  @BeforeEach
  void load() throws IOException {
    try (InputStream in = Files.newInputStream(RUBRIC)) {
      rubric = new Yaml().load(in);
    }
  }

  @SuppressWarnings("unchecked")
  static Map<String, Object> map(Object o) {
    return (Map<String, Object>) o;
  }

  @SuppressWarnings("unchecked")
  static List<Object> list(Object o) {
    return (List<Object>) o;
  }

  static Object at(Map<String, Object> root, String... path) {
    Object cur = root;
    for (String p : path) {
      cur = map(cur).get(p);
    }
    return cur;
  }

  static String normalize(String prose) {
    return prose.replaceAll("\\s+", " ").trim();
  }

  static List<Map<String, Object>> blocks(Object threshold) {
    List<Map<String, Object>> out = new ArrayList<>();
    if (threshold instanceof List<?> l) {
      l.forEach(b -> out.add(map(b)));
    } else {
      out.add(map(threshold));
    }
    return out;
  }

  /** Every (prose, threshold) pair in the rubric. */
  static List<Check> checks(Map<String, Object> rubric) {
    List<Check> checks = new ArrayList<>();
    Map<String, Object> scenarios = map(rubric.get("scenarios"));
    for (Map.Entry<String, Object> e : scenarios.entrySet()) {
      Map<String, Object> sc = map(e.getValue());
      if (sc.get("criteria") != null) {
        for (Object c : list(sc.get("criteria"))) {
          Map<String, Object> crit = map(c);
          checks.add(
              new Check(
                  (String) crit.get("id"),
                  (String) crit.get("rule"),
                  map(crit).containsKey("threshold") ? asMap(crit.get("threshold")) : null));
        }
      }
      if (sc.get("step_passes_when") != null) {
        int i = 0;
        for (Object c : list(sc.get("step_passes_when"))) {
          Map<String, Object> step = map(c);
          checks.add(
              new Check(
                  e.getKey() + ".step[" + i++ + "]",
                  (String) step.get("rule"),
                  asMap(step.get("threshold"))));
        }
      }
      if (sc.get("gate") != null) {
        Map<String, Object> gate = map(sc.get("gate"));
        checks.add(
            new Check(
                e.getKey() + ".gate", (String) gate.get("rule"), asMap(gate.get("threshold"))));
      }
    }
    return checks;
  }

  /** Wraps a list threshold in a map so Check has one type; blocks() unwraps it. */
  static Map<String, Object> asMap(Object threshold) {
    if (threshold == null) {
      return null;
    }
    if (threshold instanceof List<?>) {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("all_of", threshold);
      return m;
    }
    return map(threshold);
  }

  static List<Map<String, Object>> blocksOf(Check c) {
    return c.threshold().containsKey("all_of")
        ? blocks(c.threshold().get("all_of"))
        : blocks(c.threshold());
  }

  static String number(Object v) {
    return new BigDecimal(String.valueOf(v)).stripTrailingZeros().toPlainString();
  }

  /** The text a threshold block must appear as in its prose rule. Returns null if it matches. */
  static String disagreement(String prose, Map<String, Object> b) {
    String text = normalize(prose);
    String op = (String) b.get("op");
    String unit = (String) b.get("unit");
    if (b.containsKey("value_ref")) {
      String want = SYMBOL.get(op) + " slos.<target>." + b.get("value_ref");
      return text.contains(want) ? null : "prose lacks '" + want + "'";
    }
    Object value = b.get("value");
    if (op.equals("eq")) {
      String word = unit.equals("count") && number(value).equals("0") ? "zero" : "every";
      if (unit.equals("ratio") && !number(value).equals("1")) {
        return "eq ratio must be 1";
      }
      return text.toLowerCase(java.util.Locale.ROOT).contains(word)
          ? null
          : "prose lacks '" + word + "'";
    }
    String token =
        unit.equals("ratio")
            ? number(new BigDecimal(String.valueOf(value)).multiply(BigDecimal.valueOf(100))) + "%"
            : number(value) + " " + unit;
    String want = SYMBOL.get(op) + " " + token;
    if (text.contains(want) || (op.equals("le") && text.contains("within " + token))) {
      return null;
    }
    return "prose lacks '" + want + "'";
  }

  /** Structural problems with a threshold block, or an empty list. */
  List<String> problems(String id, Map<String, Object> b) {
    List<String> p = new ArrayList<>();
    Map<String, Object> metrics = map(at(rubric, "definitions", "threshold_format", "metrics"));
    Map<String, Object> windows = map(at(rubric, "definitions", "threshold_format", "windows"));
    if (!metrics.containsKey(b.get("metric"))) {
      p.add(id + ": unknown metric " + b.get("metric"));
    }
    if (!OPS.contains(b.get("op"))) {
      p.add(id + ": bad op " + b.get("op"));
    }
    if (!UNITS.contains(b.get("unit"))) {
      p.add(id + ": bad or missing unit " + b.get("unit"));
    }
    if (b.containsKey("value") == b.containsKey("value_ref")) {
      p.add(id + ": needs exactly one of value / value_ref");
    }
    if (b.containsKey("value")) {
      if (!(b.get("value") instanceof Number n)) {
        p.add(id + ": value is not a number");
      } else if ("ratio".equals(b.get("unit")) && (n.doubleValue() < 0 || n.doubleValue() > 1)) {
        p.add(id + ": ratio outside [0, 1] (store 1% as 0.01)");
      }
    }
    if (b.containsKey("value_ref")) {
      for (String target : List.of("local", "aws")) {
        Object slo = at(rubric, "slos", target, (String) b.get("value_ref"));
        if (!(slo instanceof Map<?, ?> m) || !b.get("unit").equals(m.get("unit"))) {
          p.add(
              id
                  + ": value_ref "
                  + b.get("value_ref")
                  + " missing or unit differs in slos."
                  + target);
        }
      }
    }
    if (b.containsKey("window") && !windows.containsKey(b.get("window"))) {
      p.add(id + ": unknown window " + b.get("window"));
    }
    if (b.containsKey("statistic") && !STATISTICS.contains(b.get("statistic"))) {
      p.add(id + ": bad statistic " + b.get("statistic"));
    }
    if (b.containsKey("filter") && !FILTERS.contains(b.get("filter"))) {
      p.add(id + ": bad filter " + b.get("filter"));
    }
    if (b.containsKey("population") && !POPULATIONS.contains(b.get("population"))) {
      p.add(id + ": bad population " + b.get("population"));
    }
    Object endpoints = b.get("endpoints");
    if (endpoints != null) {
      List<Object> eps = endpoints instanceof List<?> l ? new ArrayList<>(l) : List.of(endpoints);
      for (Object ep : eps) {
        if (!ENDPOINTS.contains(ep)) {
          p.add(id + ": bad endpoint " + ep);
        }
      }
    }
    return p;
  }

  @Test
  void isVersion11() {
    assertThat(rubric.get("version")).isEqualTo("1.1");
    assertThat(rubric.get("frozen")).isEqualTo(true);
  }

  @Test
  void everyCriterionHasAWellFormedThreshold() {
    List<String> problems = new ArrayList<>();
    for (Check c : checks(rubric)) {
      if (c.threshold() == null) {
        problems.add(c.id() + ": no threshold");
        continue;
      }
      for (Map<String, Object> b : blocksOf(c)) {
        problems.addAll(problems(c.id(), b));
      }
    }
    assertThat(problems).isEmpty();
    assertThat(checks(rubric)).hasSize(4 + 1 + 5 + 2 + 4 + 4 + 5 + 4 + 3 + 4 + 3 + 3);
  }

  @Test
  void everyThresholdAgreesWithItsProse() {
    List<String> disagreements = new ArrayList<>();
    for (Check c : checks(rubric)) {
      for (Map<String, Object> b : blocksOf(c)) {
        String d = disagreement(c.prose(), b);
        if (d != null) {
          disagreements.add(c.id() + ": " + d);
        }
      }
    }
    assertThat(disagreements).isEmpty();
  }

  /** The agreement check must bite: changing a number or an operator is detected. */
  @Test
  void disagreementIsDetected() {
    Check f2 =
        checks(rubric).stream().filter(c -> c.id().equals("F2.fast_503")).findFirst().orElseThrow();
    Map<String, Object> looser = new LinkedHashMap<>(f2.threshold());
    looser.put("value", 2500);
    assertThat(disagreement(f2.prose(), looser)).isNotNull();

    Check f1 =
        checks(rubric).stream()
            .filter(c -> c.id().equals("F1.error_rate"))
            .findFirst()
            .orElseThrow();
    Map<String, Object> lenientOp = new LinkedHashMap<>(f1.threshold());
    lenientOp.put("op", "le"); // prose says "< 1%"
    assertThat(disagreement(f1.prose(), lenientOp)).isNotNull();

    Map<String, Object> percentNotFraction = new LinkedHashMap<>(f1.threshold());
    percentNotFraction.put("value", 1); // 1 instead of 0.01
    assertThat(problems("F1.error_rate", percentNotFraction)).isEmpty(); // 1 is a valid ratio...
    assertThat(disagreement(f1.prose(), percentNotFraction)).isNotNull(); // ...but not "< 1%"
  }

  @Test
  void fillOnceAndAwsPlaceholderValuesAreTypedBlocks() {
    Map<String, String> expectedKind =
        Map.of(
            "definitions.reference_rates.local.reference_rps", "fill_once",
            "targets.throughput.local.target_rps", "fill_once",
            "definitions.reference_rates.aws.reference_rps", "aws_placeholder");
    for (Map.Entry<String, String> e : expectedKind.entrySet()) {
      Map<String, Object> block = map(at(rubric, e.getKey().split("\\.")));
      assertThat(block)
          .as(e.getKey())
          .containsEntry("kind", e.getValue())
          .containsEntry("unit", "rps");
      assertThat(block).as(e.getKey()).containsKey("value");
      // Null until written once (fill-once / first AWS run), then a positive number.
      Object v = block.get("value");
      if (v != null) {
        assertThat(v).as(e.getKey()).isInstanceOf(Number.class);
        assertThat(((Number) v).doubleValue()).as(e.getKey()).isPositive();
      }
    }
    // The fill-once rule: target_rps = 2 x reference_rps, both written together.
    Object ref =
        map(at(rubric, "definitions", "reference_rates", "local", "reference_rps")).get("value");
    Object target = map(at(rubric, "targets", "throughput", "local", "target_rps")).get("value");
    assertThat(ref == null)
        .as("local reference_rps and target_rps are filled together")
        .isEqualTo(target == null);
    if (ref != null) {
      assertThat(((Number) target).doubleValue()).isEqualTo(2 * ((Number) ref).doubleValue());
    }
    assertThat(map(at(rubric, "targets", "throughput", "aws")).get("target_rps"))
        .isEqualTo(Map.of("value", 10000, "unit", "rps"));
    for (Map.Entry<String, Object> e : map(at(rubric, "slos", "aws")).entrySet()) {
      assertThat(map(e.getValue()))
          .as("slos.aws." + e.getKey())
          .containsEntry("kind", "aws_placeholder")
          .containsEntry("unit", "ms");
      Object v = map(e.getValue()).get("value");
      if (v != null) {
        assertThat(v).as("slos.aws." + e.getKey()).isInstanceOf(Number.class);
      }
    }
    for (Map.Entry<String, Object> e : map(at(rubric, "slos", "local")).entrySet()) {
      Map<String, Object> slo = map(e.getValue());
      assertThat(slo.get("value")).as("slos.local." + e.getKey()).isInstanceOf(Number.class);
      assertThat(slo).doesNotContainKey("kind");
    }
  }

  @Test
  void onlyFillOnceAndAwsPlaceholderValuesAreNull() {
    List<String> nulls = new ArrayList<>();
    collectUntypedNulls(rubric, "", nulls);
    assertThat(nulls).isEmpty();
  }

  void collectUntypedNulls(Object node, String path, List<String> out) {
    if (node instanceof Map<?, ?> m) {
      if (m.containsKey("value") && m.get("value") == null) {
        Object kind = m.get("kind");
        if (!"fill_once".equals(kind) && !"aws_placeholder".equals(kind)) {
          out.add(path + " (null value without fill_once/aws_placeholder kind)");
        }
        return;
      }
      for (Map.Entry<?, ?> e : m.entrySet()) {
        if (e.getValue() == null) {
          out.add(path + "." + e.getKey());
        } else {
          collectUntypedNulls(e.getValue(), path + "." + e.getKey(), out);
        }
      }
    } else if (node instanceof List<?> l) {
      for (int i = 0; i < l.size(); i++) {
        collectUntypedNulls(l.get(i), path + "[" + i + "]", out);
      }
    }
  }

  @Test
  void pointsAddUpTo130Full110Core() {
    int full = 0;
    int core = 0;
    for (Map.Entry<String, Object> e : map(rubric.get("scenarios")).entrySet()) {
      Map<String, Object> sc = map(e.getValue());
      int pts =
          sc.get("criteria") == null
              ? (Integer) sc.get("points")
              : list(sc.get("criteria")).stream()
                  .mapToInt(c -> (Integer) map(c).get("points"))
                  .sum();
      full += pts;
      if (!Boolean.TRUE.equals(sc.get("requires_async_path"))) {
        core += pts;
      }
    }
    assertThat(full).isEqualTo(130).isEqualTo(at(rubric, "totals", "full"));
    assertThat(core).isEqualTo(110).isEqualTo(at(rubric, "totals", "core"));
  }
}
