package com.example.album.chaos.report;

import com.example.album.chaos.log.NdjsonLog;
import com.example.album.chaos.score.RunData;
import com.example.album.chaos.score.Scorer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Writes chaos-bench/reports/<id>/report.json and report.md. */
public final class ReportWriter {

  /** Run-level metadata shown in the report header. */
  public record Header(
      String id,
      String mode,
      String target,
      String commit,
      boolean dirtyTree,
      String rubricVersion,
      Map<String, String> flags,
      String environment,
      String startedAt,
      String finishedAt) {}

  private ReportWriter() {}

  public static void write(
      Path dir,
      Header header,
      Map<String, Scorer.ScenarioScore> scores,
      Scorer.Totals totals,
      Map<String, List<RunData>> runs) {
    Map<String, Object> json = new LinkedHashMap<>();
    json.put("header", header);
    json.put(
        "score",
        Map.of(
            "core", Map.of("points", totals.core(), "total", totals.coreTotal()),
            "full", Map.of("points", totals.full(), "total", totals.fullTotal())));
    json.put("scenarios", scores);
    Map<String, Object> latency = new LinkedHashMap<>();
    runs.forEach(
        (id, rs) -> {
          for (int i = 0; i < rs.size(); i++) {
            latency.put(id + "-run" + i, LatencySummary.of(rs.get(i)));
          }
        });
    json.put("latency", latency);
    Map<String, Object> isolation = new LinkedHashMap<>();
    runs.forEach(
        (id, rs) -> {
          for (int i = 0; i < rs.size(); i++) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("quiesce", rs.get(i).quiesce());
            entry.put("notes", rs.get(i).notes());
            isolation.put(id + "-run" + i, entry);
          }
        });
    json.put("isolation", isolation);
    try {
      Files.createDirectories(dir);
      NdjsonLog.json()
          .writerWithDefaultPrettyPrinter()
          .writeValue(dir.resolve("report.json").toFile(), json);
      Files.writeString(
          dir.resolve("report.md"), markdown(header, scores, totals, runs), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  static String markdown(
      Header h,
      Map<String, Scorer.ScenarioScore> scores,
      Scorer.Totals totals,
      Map<String, List<RunData>> runs) {
    StringBuilder md = new StringBuilder();
    boolean scored = h.mode().equals("SCORED");
    md.append("# Chaos benchmark report ").append(h.id()).append("\n\n");
    if (!scored) {
      md.append("> **NOT SCORED** (")
          .append(h.mode())
          .append("). These numbers verify the harness; they are not a benchmark result.\n\n");
    }
    md.append("| | |\n|---|---|\n");
    md.append("| Mode | ")
        .append(scored ? "**SCORED**" : "**NOT SCORED** (" + h.mode() + ")")
        .append(" |\n");
    md.append("| Target | ").append(h.target()).append(" |\n");
    md.append("| Commit | `")
        .append(h.commit())
        .append("`")
        .append(h.dirtyTree() ? " (uncommitted changes)" : "")
        .append(" |\n");
    md.append("| Rubric | v").append(h.rubricVersion()).append(" |\n");
    md.append("| Flags | ").append(h.flags()).append(" |\n");
    md.append("| Environment | ").append(h.environment()).append(" |\n");
    md.append("| Started / finished | ")
        .append(h.startedAt())
        .append(" / ")
        .append(h.finishedAt())
        .append(" |\n\n");

    md.append("## Score\n\n");
    String suffix = scored ? "" : " (not scored)";
    md.append("- **Core score:** ")
        .append(fmt(totals.core()))
        .append(" / ")
        .append(totals.coreTotal())
        .append(pct(totals.core(), totals.coreTotal()))
        .append(suffix)
        .append("\n");
    md.append("- **Full score:** ")
        .append(fmt(totals.full()))
        .append(" / ")
        .append(totals.fullTotal())
        .append(pct(totals.full(), totals.fullTotal()))
        .append(suffix)
        .append("\n\n");

    md.append("| Scenario | Status | Points | Runs | Gate |\n|---|---|---|---|---|\n");
    for (Scorer.ScenarioScore s : scores.values()) {
      String gate =
          s.medianRun() >= 0 && s.runs().get(s.medianRun()).gate() != null
              ? s.runs().get(s.medianRun()).gate()
              : "";
      md.append("| ")
          .append(s.scenario())
          .append(" | ")
          .append(s.status())
          .append(" | ")
          .append(
              s.status().equals(Scorer.ScenarioScore.NOT_APPLICABLE)
                  ? "N/A"
                  : fmt(s.points()) + " / " + s.maxPoints())
          .append(" | ")
          .append(s.runs().size())
          .append(" | ")
          .append(gate)
          .append(" |\n");
    }

    for (Scorer.ScenarioScore s : scores.values()) {
      if (s.runs().isEmpty()) {
        continue;
      }
      md.append("\n## ").append(s.scenario()).append("\n\n");
      for (int i = 0; i < s.runs().size(); i++) {
        Scorer.RunScore r = s.runs().get(i);
        md.append("**Run ")
            .append(i)
            .append(i == s.medianRun() ? " (median)" : "")
            .append(":** ")
            .append(r.points() == null ? "not scored" : fmt(r.points()) + " points")
            .append(r.gate() == null ? "" : ", gate: " + r.gate())
            .append(r.t1Rps() == null ? "" : ", T1 = " + fmt(r.t1Rps()) + " rps")
            .append("\n\n");
        if (!r.steps().isEmpty()) {
          md.append("| Step rps | Passed | Measured vs threshold |\n|---|---|---|\n");
          for (Scorer.StepResult st : r.steps()) {
            md.append("| ")
                .append(fmt(st.rps()))
                .append(" | ")
                .append(st.passed() ? "yes" : "**no**")
                .append(" | ")
                .append(thresholds(st.thresholds()))
                .append(" |\n");
          }
          md.append("\n");
        }
        if (!r.criteria().isEmpty()) {
          md.append("| Criterion | Points | Measured vs threshold |\n|---|---|---|\n");
          for (Scorer.CriterionResult c : r.criteria()) {
            md.append("| ")
                .append(c.id())
                .append(" | ")
                .append(c.awarded())
                .append(" / ")
                .append(c.points())
                .append(" | ")
                .append(thresholds(c.thresholds()))
                .append(" |\n");
          }
          md.append("\n");
        }
      }
      List<RunData> rs = runs.getOrDefault(s.scenario(), List.of());
      for (int i = 0; i < rs.size(); i++) {
        RunData d = rs.get(i);
        if (d.audit() != null) {
          md.append("Audit, run ")
              .append(i)
              .append(": ")
              .append(
                  d.audit().invalid()
                      ? "**INVALID** " + d.audit().invalidReason()
                      : d.audit().passed() ? "passed" : "**FAILED**")
              .append("\n\n");
          d.audit()
              .checks()
              .forEach(
                  c ->
                      md.append("- ")
                          .append(c.passed() ? "✓ " : "✗ ")
                          .append(c.id())
                          .append(": ")
                          .append(c.detail())
                          .append("\n"));
          md.append("\n");
        }
        md.append("Health, run ")
            .append(i)
            .append(": before ")
            .append(health(d.healthBefore()))
            .append(", after ")
            .append(health(d.healthAfter()))
            .append("\n\n");
        md.append("Quiesce, run ")
            .append(i)
            .append(": ")
            .append(quiesce(d.quiesce()))
            .append("\n\n");
        for (String note : d.notes()) {
          md.append("Note, run ").append(i).append(": ").append(note).append("\n\n");
        }
        md.append(latencyTable(LatencySummary.of(d)));
      }
    }
    return md.toString();
  }

  private static String thresholds(List<Scorer.ThresholdResult> ts) {
    StringBuilder sb = new StringBuilder();
    for (Scorer.ThresholdResult t : ts) {
      if (!sb.isEmpty()) {
        sb.append("; ");
      }
      sb.append(t.passed() ? "✓ " : "✗ ")
          .append(t.metric())
          .append(" ")
          .append(measured(t.measured(), t.unit()))
          .append(" ")
          .append(t.op())
          .append(" ")
          .append(measured(t.limit(), t.unit()));
      if (!t.note().isEmpty()) {
        sb.append(" (").append(t.note()).append(")");
      }
    }
    return sb.toString();
  }

  private static String measured(double v, String unit) {
    if (Double.isNaN(v)) {
      return "n/a";
    }
    if (Double.isInfinite(v)) {
      return "∞";
    }
    return unit.equals("ratio")
        ? String.format(Locale.ROOT, "%.3f%%", v * 100)
        : fmt(v) + " " + unit;
  }

  private static String quiesce(
      com.example.album.chaos.quiesce.Quiescer.@org.jspecify.annotations.Nullable Result q) {
    if (q == null) {
      return "n/a";
    }
    return q.quiesced()
        ? String.format(
            Locale.ROOT, "quiesced in %.1f s (%d polls)", q.millis() / 1000.0, q.polls())
        : "**FINDING:** " + q.finding();
  }

  private static String health(
      com.example.album.chaos.health.HealthProbe.@org.jspecify.annotations.Nullable Result r) {
    if (r == null) {
      return "n/a";
    }
    return (r.ready() ? "ready" : "**NOT READY**")
        + " in "
        + r.millisToReady()
        + " ms "
        + r.lastStatus();
  }

  private static String latencyTable(Map<String, Map<String, LatencySummary.Stats>> summary) {
    StringBuilder sb = new StringBuilder();
    for (Map.Entry<String, Map<String, LatencySummary.Stats>> w : summary.entrySet()) {
      sb.append("Latency, ").append(w.getKey()).append(" (ms; large_upload = accept latency):\n\n");
      sb.append("| Class | n | errors | p50 | p95 | p99 | max |\n|---|---|---|---|---|---|---|\n");
      w.getValue()
          .forEach(
              (c, s) ->
                  sb.append("| ")
                      .append(c)
                      .append(" | ")
                      .append(s.count())
                      .append(" | ")
                      .append(s.errors())
                      .append(" | ")
                      .append(fmt(s.p50()))
                      .append(" | ")
                      .append(fmt(s.p95()))
                      .append(" | ")
                      .append(fmt(s.p99()))
                      .append(" | ")
                      .append(fmt(s.max()))
                      .append(" |\n"));
      sb.append("\n");
    }
    return sb.toString();
  }

  private static String pct(double v, int total) {
    return total == 0 ? "" : String.format(Locale.ROOT, " (%.1f%%)", 100.0 * v / total);
  }

  static String fmt(double v) {
    if (Double.isNaN(v)) {
      return "n/a";
    }
    if (Double.isInfinite(v)) {
      return "∞";
    }
    return v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.ROOT, "%.1f", v);
  }
}
