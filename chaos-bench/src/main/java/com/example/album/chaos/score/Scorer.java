package com.example.album.chaos.score;

import com.example.album.chaos.rubric.Rubric;
import com.example.album.chaos.rubric.Threshold;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * Scores runs against rubric.yaml. Every number comes from the rubric's {@code threshold:} blocks;
 * the scorer hard-codes none. Criteria are all-or-nothing; T1 uses its linear formula.
 */
public final class Scorer {

  /** One threshold block's verdict. */
  public record ThresholdResult(
      String metric,
      String op,
      double measured,
      double limit,
      String unit,
      boolean passed,
      String note) {}

  /** One criterion's verdict. */
  public record CriterionResult(
      String id, int points, int awarded, boolean passed, List<ThresholdResult> thresholds) {}

  /** One T1 step's verdict. */
  public record StepResult(double rps, boolean passed, List<ThresholdResult> thresholds) {}

  /**
   * One run's score. {@code points} is null for an unscored run (calibration). {@code gate} names
   * the reason a run scored 0 regardless of criteria (audit, health, L1 gate), or is null.
   */
  public record RunScore(
      String scenario,
      @Nullable Double points,
      boolean invalid,
      @Nullable String gate,
      List<CriterionResult> criteria,
      List<StepResult> steps,
      @Nullable Double t1Rps) {}

  /** A scenario's final score over its runs (median run). */
  public record ScenarioScore(
      String scenario,
      String status,
      double points,
      int maxPoints,
      List<RunScore> runs,
      int medianRun) {

    public static final String SCORED = "SCORED";
    public static final String NOT_APPLICABLE = "N/A";
    public static final String INVALID = "INVALID";
    public static final String NOT_SCORED = "NOT SCORED";
  }

  /** core: everything except the async-path scenarios, out of totals.core. */
  public record Totals(double core, int coreTotal, double full, int fullTotal) {}

  private final Rubric rubric;
  private final String target;
  private final boolean scored;

  public Scorer(Rubric rubric, String target, boolean scored) {
    this.rubric = rubric;
    this.target = target;
    this.scored = scored;
    if (scored && !rubric.missingForScoredRun(target).isEmpty()) {
      throw new IllegalStateException(
          "Refusing a scored run: rubric values still null: "
              + rubric.missingForScoredRun(target)
              + ". Run --scenario=T1 --calibrate and commit the fill-once values first.");
    }
  }

  public RunScore scoreRun(RunData run) {
    Rubric.Scenario scenario = rubric.scenario(run.scenario());
    if (run.notRun()) {
      return new RunScore(
          run.scenario(),
          0.0,
          false,
          "NOT RUN: not ready before the scenario",
          List.of(),
          List.of(),
          null);
    }
    if (run.audit() != null && run.audit().invalid()) {
      return new RunScore(
          run.scenario(),
          0.0,
          true,
          "INVALID: " + run.audit().invalidReason(),
          List.of(),
          List.of(),
          null);
    }
    Metrics metrics =
        new Metrics(run, rubric.stableRunSeconds(), rubric.maxRecoveryObservationSeconds());

    List<StepResult> steps = new ArrayList<>();
    List<CriterionResult> criteria = new ArrayList<>();
    @Nullable Double t1Rps = null;
    @Nullable Double points;
    @Nullable String gate = null;

    if (run.scenario().equals("T1")) {
      List<Threshold> stepRules = stepThresholds(scenario);
      double best = 0;
      for (RunData.Step step : run.steps()) {
        List<ThresholdResult> rs = evaluateAll(stepRules, metrics, step);
        boolean pass = rs.stream().allMatch(ThresholdResult::passed);
        steps.add(new StepResult(step.rps(), pass, rs));
        if (!pass) {
          break;
        }
        best = step.rps();
      }
      t1Rps = best;
      Double targetRps = rubric.targetRps(target);
      points =
          scored && targetRps != null
              ? round1(scenario.points() * Math.min(1, best / targetRps))
              : null;
    } else {
      boolean gateOk = true;
      if (run.scenario().equals("L1")) {
        List<ThresholdResult> g = evaluateAll(gateThresholds(scenario), metrics, null);
        gateOk = g.stream().allMatch(ThresholdResult::passed);
        if (!gateOk) {
          gate = "L1 gate: error rate above the bound";
        }
      }
      int sum = 0;
      for (Rubric.Criterion c : scenario.criteria()) {
        List<ThresholdResult> rs = evaluateAll(c.thresholds(), metrics, null);
        boolean pass = gateOk && rs.stream().allMatch(ThresholdResult::passed);
        int awarded = pass ? c.points() : 0;
        sum += awarded;
        criteria.add(new CriterionResult(c.id(), c.points(), awarded, pass, rs));
      }
      points = scored ? (double) sum : null;
    }

    if (run.audit() != null && !run.audit().passed()) {
      gate = "audit failed";
      points = scored ? 0.0 : null;
    }
    if (run.healthAfter() != null && !run.healthAfter().ready()) {
      gate = "not ready within 60 s after the scenario";
      points = scored ? 0.0 : null;
    }
    return new RunScore(run.scenario(), points, false, gate, criteria, steps, t1Rps);
  }

  /** True if the last step of a (partial) T1 run passes every step rule. */
  public boolean lastStepPasses(RunData run) {
    if (run.steps().isEmpty()) {
      return false;
    }
    Metrics metrics =
        new Metrics(run, rubric.stableRunSeconds(), rubric.maxRecoveryObservationSeconds());
    RunData.Step last = run.steps().get(run.steps().size() - 1);
    return evaluateAll(stepThresholds(rubric.scenario("T1")), metrics, last).stream()
        .allMatch(ThresholdResult::passed);
  }

  /** Median run by points (odd counts); any invalid run makes the scenario INVALID. */
  public ScenarioScore scoreScenario(String id, List<RunScore> runs) {
    Rubric.Scenario s = rubric.scenario(id);
    if (runs.stream().anyMatch(RunScore::invalid)) {
      return new ScenarioScore(id, ScenarioScore.INVALID, 0, s.points(), runs, -1);
    }
    if (!scored) {
      return new ScenarioScore(
          id, ScenarioScore.NOT_SCORED, 0, s.points(), runs, medianIndex(runs));
    }
    int median = medianIndex(runs);
    Double p = runs.get(median).points();
    return new ScenarioScore(id, ScenarioScore.SCORED, p == null ? 0 : p, s.points(), runs, median);
  }

  public ScenarioScore notApplicable(String id) {
    return new ScenarioScore(
        id, ScenarioScore.NOT_APPLICABLE, 0, rubric.scenario(id).points(), List.of(), -1);
  }

  static int medianIndex(List<RunScore> runs) {
    List<Integer> idx = new ArrayList<>();
    for (int i = 0; i < runs.size(); i++) {
      idx.add(i);
    }
    idx.sort(Comparator.comparingDouble(i -> medianKey(runs.get(i))));
    return idx.get(idx.size() / 2);
  }

  /**
   * What "median run" orders by: the run's points when scored; for unscored runs (calibration,
   * quick) the T1 result, so the run labelled median is the one whose T1 is the median.
   */
  private static double medianKey(RunScore r) {
    if (r.points() != null) {
      return r.points();
    }
    return r.t1Rps() != null ? r.t1Rps() : -1;
  }

  /**
   * Both totals (totals in rubric.yaml). The core score sums every scenario except the async-path
   * ones, out of totals.core. The full score adds the async-path scenarios when they apply, out of
   * the applicable total (core total under sync-only, full total with the async path). Scenarios
   * not run in this invocation contribute 0 points but still count toward the totals.
   */
  public Totals totals(Map<String, ScenarioScore> scores, boolean asyncPathPresent) {
    double core = 0;
    double async = 0;
    for (ScenarioScore s : scores.values()) {
      if (s.status().equals(ScenarioScore.NOT_APPLICABLE)) {
        continue;
      }
      if (rubric.scenario(s.scenario()).requiresAsyncPath()) {
        async += s.points();
      } else {
        core += s.points();
      }
    }
    int fullTotal = asyncPathPresent ? rubric.fullTotal() : rubric.coreTotal();
    return new Totals(core, rubric.coreTotal(), asyncPathPresent ? core + async : core, fullTotal);
  }

  // ---- thresholds
  // ----------------------------------------------------------------------------------

  List<ThresholdResult> evaluateAll(
      List<Threshold> ts, Metrics metrics, RunData.@Nullable Step step) {
    List<ThresholdResult> out = new ArrayList<>();
    for (Threshold t : ts) {
      out.add(evaluate(t, metrics, step));
    }
    return out;
  }

  ThresholdResult evaluate(Threshold t, Metrics metrics, RunData.@Nullable Step step) {
    Double limit = t.value() != null ? t.value() : rubric.slo(target, t.valueRef());
    if (limit == null) {
      throw new IllegalStateException("No value for " + t.valueRef() + " on target " + target);
    }
    double measured = metrics.compute(t, step);
    if (Double.isNaN(measured)) {
      // Only F7's shed-latency criterion says "no shed responses at all also passes".
      boolean vacuous = "shed".equals(t.filter());
      return new ThresholdResult(
          t.metric(),
          t.op().symbol(),
          measured,
          limit,
          t.unit(),
          vacuous,
          vacuous ? "no samples (passes)" : "no data (fails)");
    }
    return new ThresholdResult(
        t.metric(), t.op().symbol(), measured, limit, t.unit(), t.op().test(measured, limit), "");
  }

  private static List<Threshold> stepThresholds(Rubric.Scenario t1) {
    List<Threshold> out = new ArrayList<>();
    Object steps = t1.raw().get("step_passes_when");
    if (steps instanceof List<?> l) {
      for (Object o : l) {
        if (o instanceof Map<?, ?> m) {
          out.addAll(Rubric.thresholds(m.get("threshold")));
        }
      }
    }
    return out;
  }

  private static List<Threshold> gateThresholds(Rubric.Scenario l1) {
    Object gate = l1.raw().get("gate");
    return gate instanceof Map<?, ?> m ? Rubric.thresholds(m.get("threshold")) : List.of();
  }

  static double round1(double v) {
    return Math.round(v * 10) / 10.0;
  }
}
