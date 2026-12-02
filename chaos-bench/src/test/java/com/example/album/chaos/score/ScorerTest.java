package com.example.album.chaos.score;

import static com.example.album.chaos.score.TestRuns.FAULT_START;
import static com.example.album.chaos.score.TestRuns.FAULT_STOP;
import static com.example.album.chaos.score.TestRuns.faultRun;
import static com.example.album.chaos.score.TestRuns.ofKind;
import static com.example.album.chaos.score.TestRuns.row;
import static com.example.album.chaos.score.TestRuns.rows;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.album.chaos.audit.AuditResult;
import com.example.album.chaos.health.HealthProbe;
import com.example.album.chaos.log.RequestRecord;
import com.example.album.chaos.log.SlowClientRecord;
import com.example.album.chaos.rubric.Rubric;
import com.example.album.chaos.rubric.Threshold;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ScorerTest {

  @TempDir Path dir;

  Rubric rubric;
  Scorer scorer;

  @BeforeEach
  void setUp() throws Exception {
    rubric = TestRuns.filledRubric(dir);
    scorer = new Scorer(rubric, "local", true);
  }

  Scorer.CriterionResult criterion(Scorer.RunScore score, String id) {
    return score.criteria().stream().filter(c -> c.id().equals(id)).findFirst().orElseThrow();
  }

  // ---- operators at the boundary
  // ------------------------------------------------------------------

  @Test
  void valueExactlyAtThresholdFailsLtAndPassesLe() {
    assertThat(Threshold.Op.LT.test(0.01, 0.01)).isFalse();
    assertThat(Threshold.Op.LE.test(0.01, 0.01)).isTrue();
    assertThat(Threshold.Op.EQ.test(0, 0)).isTrue();
    assertThat(Threshold.Op.GE.test(0.95, 0.95)).isTrue();
    assertThat(Threshold.Op.LT.test(0.0099, 0.01)).isTrue();
    assertThat(Threshold.Op.LE.test(0.0101, 0.01)).isFalse();
    assertThat(Threshold.Op.EQ.test(1, 0)).isFalse();
    assertThat(Threshold.Op.GE.test(0.9499, 0.95)).isFalse();
  }

  /** lt: F1.error_rate is "< 1%"; exactly 1% fails, just under passes. */
  @Test
  void ltAtTheBoundaryThroughTheScorer() {
    List<RequestRecord> exactly1pct = rows("album_get", FAULT_START, 1000, 10, 5);
    assertThat(criterion(scorer.scoreRun(faultRun("F1", exactly1pct)), "F1.error_rate").passed())
        .isFalse();
    List<RequestRecord> under = rows("album_get", FAULT_START, 1001, 10, 5);
    assertThat(criterion(scorer.scoreRun(faultRun("F1", under)), "F1.error_rate").passed())
        .isTrue();
  }

  /** le: F3.no_cascade is "≤ 1%"; exactly 1% passes, just over fails. */
  @Test
  void leAtTheBoundaryThroughTheScorer() {
    List<RequestRecord> exactly1pct = rows("album_create", FAULT_START, 1000, 10, 5);
    assertThat(criterion(scorer.scoreRun(faultRun("F3", exactly1pct)), "F3.no_cascade").passed())
        .isTrue();
    List<RequestRecord> over = rows("album_create", FAULT_START, 1000, 11, 5);
    assertThat(criterion(scorer.scoreRun(faultRun("F3", over)), "F3.no_cascade").passed())
        .isFalse();
  }

  /** le on latency: F2.fast_503 is "≤ 1000 ms" over the 503s. */
  @Test
  void leOnLatencyAtTheBoundary() {
    List<RequestRecord> at = new ArrayList<>();
    for (int i = 0; i < 100; i++) {
      at.add(TestRuns.shed("album_get", FAULT_START + i * 100L, 1000));
    }
    assertThat(criterion(scorer.scoreRun(faultRun("F2", at)), "F2.fast_503").passed()).isTrue();
    // Nearest-rank p99 of 100 samples is the 99th value: two values above 1000 ms move it.
    at.set(0, TestRuns.shed("album_get", FAULT_START, 1001));
    at.set(1, TestRuns.shed("album_get", FAULT_START + 50, 1001));
    assertThat(criterion(scorer.scoreRun(faultRun("F2", at)), "F2.fast_503").passed()).isFalse();
  }

  /** eq: F2.no_hung_requests is "zero timeouts". */
  @Test
  void eqZeroCount() {
    List<RequestRecord> ok = rows("album_get", FAULT_START, 100, 0, 5);
    assertThat(criterion(scorer.scoreRun(faultRun("F2", ok)), "F2.no_hung_requests").passed())
        .isTrue();
    List<RequestRecord> one = new ArrayList<>(ok);
    one.add(TestRuns.timeout("album_get", FAULT_START + 5_000));
    assertThat(criterion(scorer.scoreRun(faultRun("F2", one)), "F2.no_hung_requests").passed())
        .isFalse();
  }

  /** ge: T1's achieved-rate rule is "≥ 95%". */
  @Test
  void geAtTheBoundaryForT1Steps() {
    long from = TestRuns.T0;
    RunData.Step step = new RunData.Step(100, from, from + 45_000); // 4500 offered
    // 4275 answered requests in the 45 s window = exactly 95% of 100 rps × 45 s; some are small
    // uploads so the small-upload p99 rule has data.
    List<RequestRecord> exactly95 = new ArrayList<>(rows("album_get", from, 4175, 0, 5));
    exactly95.addAll(rows("small_upload", from + 5, 100, 0, 50));
    RunData run =
        new RunData(
            "T1",
            exactly95,
            List.of(),
            Map.of(),
            List.of(step),
            null,
            0,
            TestRuns.passedAudit(),
            TestRuns.ready(),
            TestRuns.ready(),
            false,
            null,
            List.of());
    assertThat(scorer.lastStepPasses(run)).isTrue();
    List<RequestRecord> under = new ArrayList<>(rows("album_get", from, 4174, 0, 5));
    under.addAll(rows("small_upload", from + 5, 100, 0, 50));
    RunData run2 =
        new RunData(
            "T1",
            under,
            List.of(),
            Map.of(),
            List.of(step),
            null,
            0,
            TestRuns.passedAudit(),
            TestRuns.ready(),
            TestRuns.ready(),
            false,
            null,
            List.of());
    assertThat(scorer.lastStepPasses(run2)).isFalse();
  }

  // ---- refusal, populations, gates
  // ----------------------------------------------------------------

  @Test
  void refusesScoredRunsWhileFillOnceValuesAreNull() throws Exception {
    Rubric frozen = TestRuns.unfilledRubric(dir); // independent of whether the file is filled yet
    assertThatThrownBy(() -> new Scorer(frozen, "local", true))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("reference_rps")
        .hasMessageContaining("target_rps");
    new Scorer(frozen, "local", false); // calibration / quick: allowed
  }

  @Test
  void pollFloodSeedAndCompletionRowsNeverEnterStandardMixCriteria() {
    List<RequestRecord> rows = new ArrayList<>(rows("album_get", FAULT_START, 1000, 0, 5));
    for (int i = 0; i < 500; i++) {
      long t = FAULT_START + i * 20L;
      rows.add(ofKind(RequestRecord.Kind.POLL, "poll", t, 500));
      rows.add(ofKind(RequestRecord.Kind.FLOOD, "malformed_json", t, 500));
      rows.add(ofKind(RequestRecord.Kind.SEED, "album_create", t, null));
      rows.add(ofKind(RequestRecord.Kind.COMPLETION, "large_upload", t, null));
    }
    Scorer.RunScore f3 = scorer.scoreRun(faultRun("F3", rows));
    assertThat(criterion(f3, "F3.no_cascade").thresholds().get(0).measured()).isZero();
    assertThat(criterion(f3, "F3.no_hung_requests").passed()).isTrue();
    // ...but the flood population is what F8.always_4xx looks at:
    Scorer.RunScore f8 = scorer.scoreRun(faultRun("F8", rows));
    assertThat(criterion(f8, "F8.always_4xx").passed()).isFalse();
  }

  @Test
  void failedAuditScoresZeroRegardlessOfCriteria() {
    List<RequestRecord> perfect = rows("album_get", FAULT_START, 1000, 0, 5);
    AuditResult failed =
        new AuditResult(
            false,
            null,
            List.of(new AuditResult.Check("final_keys_match_completed", false, "orphan")));
    Scorer.RunScore s =
        scorer.scoreRun(faultRun("F3", perfect, List.of(), failed, TestRuns.ready()));
    assertThat(s.points()).isZero();
    assertThat(s.gate()).isEqualTo("audit failed");
  }

  @Test
  void invalidAuditMakesTheRunInvalid() {
    Scorer.RunScore s =
        scorer.scoreRun(
            faultRun("F3", List.of(), List.of(), AuditResult.invalid("db down"), TestRuns.ready()));
    assertThat(s.invalid()).isTrue();
    assertThat(scorer.scoreScenario("F3", List.of(s)).status())
        .isEqualTo(Scorer.ScenarioScore.INVALID);
  }

  @Test
  void notReadyAfterTheScenarioScoresZero() {
    HealthProbe.Result broken = new HealthProbe.Result(false, 60_000, Map.of("lb", 503));
    Scorer.RunScore s =
        scorer.scoreRun(
            faultRun(
                "F3",
                rows("album_get", FAULT_START, 1000, 0, 5),
                List.of(),
                TestRuns.passedAudit(),
                broken));
    assertThat(s.points()).isZero();
  }

  // ---- specific metrics
  // --------------------------------------------------------------------------

  @Test
  void recoveryTimeIsStartOfFirstStableRun() {
    List<RequestRecord> rows = new ArrayList<>();
    for (int s = 0; s < 30; s++) {
      boolean bad = s < 4; // errors in the first 4 s after the fault stops
      rows.addAll(rows("album_get", FAULT_STOP + s * 1000L, 50, bad ? 25 : 0, 5));
    }
    Scorer.RunScore r = scorer.scoreRun(faultRun("F2", rows));
    assertThat(criterion(r, "F2.recovery").thresholds().get(0).measured()).isEqualTo(4);
    assertThat(criterion(r, "F2.recovery").passed()).isTrue();
  }

  @Test
  void neverRecoveringIsInfinite() {
    List<RequestRecord> rows = new ArrayList<>();
    for (int s = 0; s < 140; s++) {
      rows.addAll(rows("album_get", FAULT_STOP + s * 1000L, 10, s % 5 == 0 ? 1 : 0, 5));
    }
    Scorer.RunScore r = scorer.scoreRun(faultRun("F2", rows));
    assertThat(criterion(r, "F2.recovery").thresholds().get(0).measured()).isInfinite();
    assertThat(criterion(r, "F2.recovery").passed()).isFalse();
  }

  @Test
  void f7ShedResponsesAreNotErrorsAndNoShedAtAllPasses() {
    List<RequestRecord> rows = new ArrayList<>(rows("album_get", FAULT_START, 1000, 0, 5));
    Scorer.RunScore none = scorer.scoreRun(faultRun("F7", rows));
    assertThat(criterion(none, "F7.shedding_is_fast").passed()).isTrue();
    for (int i = 0; i < 200; i++) {
      rows.add(TestRuns.shed("album_get", FAULT_START + i * 10L, 300)); // shed, but slow
    }
    Scorer.RunScore slowShed = scorer.scoreRun(faultRun("F7", rows));
    assertThat(criterion(slowShed, "F7.no_unshed_errors").passed()).isTrue();
    assertThat(criterion(slowShed, "F7.shedding_is_fast").passed()).isFalse();
  }

  @Test
  void largeUploadThatNeverCompletesIsInfiniteEndToEnd() {
    RunData.Window w = new RunData.Window(TestRuns.T0, TestRuns.T0 + 600_000);
    List<RequestRecord> rows = new ArrayList<>(rows("large_upload", TestRuns.T0, 99, 0, 100));
    rows.add(
        new RequestRecord(
            RequestRecord.Kind.STANDARD_MIX,
            "large_upload",
            "x",
            TestRuns.T0 + 5_000,
            TestRuns.T0 + 5_050,
            202,
            RequestRecord.RESPONSE,
            null,
            false,
            null,
            1L,
            2L,
            5L,
            null,
            null));
    RunData run =
        new RunData(
            "L1",
            rows,
            List.of(),
            Map.of(),
            List.of(),
            w,
            0,
            TestRuns.passedAudit(),
            TestRuns.ready(),
            TestRuns.ready(),
            false,
            null,
            List.of());
    Scorer.RunScore s = scorer.scoreRun(run);
    assertThat(criterion(s, "L1.large_upload").thresholds().get(0).measured()).isInfinite();
  }

  @Test
  void f9SlowClientsAreScoredOnlyByReclaim() {
    List<RequestRecord> mix = rows("album_get", FAULT_START, 1000, 0, 5);
    List<SlowClientRecord> reclaimed =
        List.of(
            new SlowClientRecord(
                FAULT_START + 1_000, FAULT_START + 11_000, SlowClientRecord.SERVER_CLOSED));
    Scorer.RunScore ok =
        scorer.scoreRun(faultRun("F9", mix, reclaimed, TestRuns.passedAudit(), TestRuns.ready()));
    assertThat(criterion(ok, "F9.threads_reclaimed").passed()).isTrue();
    assertThat(criterion(ok, "F9.mix_unaffected").passed()).isTrue();
    List<SlowClientRecord> ranToCompletion =
        List.of(
            new SlowClientRecord(
                FAULT_START + 1_000, FAULT_START + 101_000, SlowClientRecord.RAN_TO_COMPLETION));
    Scorer.RunScore bad =
        scorer.scoreRun(
            faultRun("F9", mix, ranToCompletion, TestRuns.passedAudit(), TestRuns.ready()));
    assertThat(criterion(bad, "F9.threads_reclaimed").passed()).isFalse();
    assertThat(criterion(bad, "F9.mix_unaffected").passed()).isTrue();
  }

  // ---- runs and totals
  // ---------------------------------------------------------------------------

  @Test
  void scenarioScoreIsTheMedianRun() {
    List<Scorer.RunScore> runs =
        List.of(
            new Scorer.RunScore("F1", 10.0, false, null, List.of(), List.of(), null),
            new Scorer.RunScore("F1", 0.0, false, null, List.of(), List.of(), null),
            new Scorer.RunScore("F1", 5.0, false, null, List.of(), List.of(), null));
    Scorer.ScenarioScore s = scorer.scoreScenario("F1", runs);
    assertThat(s.points()).isEqualTo(5.0);
    assertThat(s.medianRun()).isEqualTo(2);
  }

  /** Calibration runs are unscored (points null): the median run is the one with the median T1. */
  @Test
  void unscoredT1MedianRunIsTheMedianT1() {
    Scorer unscored = new Scorer(rubric, "local", false);
    List<Scorer.RunScore> runs =
        List.of(
            new Scorer.RunScore("T1", null, false, null, List.of(), List.of(), 291.04),
            new Scorer.RunScore("T1", null, false, null, List.of(), List.of(), 149.01),
            new Scorer.RunScore("T1", null, false, null, List.of(), List.of(), 232.83));
    Scorer.ScenarioScore s = unscored.scoreScenario("T1", runs);
    assertThat(s.status()).isEqualTo(Scorer.ScenarioScore.NOT_SCORED);
    assertThat(s.medianRun()).isEqualTo(2);
    assertThat(s.runs().get(s.medianRun()).t1Rps()).isEqualTo(232.83);
  }

  @Test
  void totalsReportCoreAndFullAndExcludeNotApplicable() {
    Map<String, Scorer.ScenarioScore> scores = new LinkedHashMap<>();
    scores.put(
        "F2", new Scorer.ScenarioScore("F2", Scorer.ScenarioScore.SCORED, 7, 10, List.of(), 0));
    scores.put("F5", scorer.notApplicable("F5"));
    scores.put("F6", scorer.notApplicable("F6"));
    Scorer.Totals syncOnly = scorer.totals(scores, false);
    assertThat(syncOnly.core()).isEqualTo(7);
    assertThat(syncOnly.coreTotal()).isEqualTo(110);
    assertThat(syncOnly.full()).isEqualTo(7);
    assertThat(syncOnly.fullTotal()).isEqualTo(110);

    scores.put(
        "F5", new Scorer.ScenarioScore("F5", Scorer.ScenarioScore.SCORED, 4, 10, List.of(), 0));
    Scorer.Totals async = scorer.totals(scores, true);
    assertThat(async.core()).isEqualTo(7);
    assertThat(async.full()).isEqualTo(11);
    assertThat(async.fullTotal()).isEqualTo(130);
  }

  @Test
  void percentileIsNearestRank() {
    double[] v = new double[100];
    for (int i = 0; i < 100; i++) {
      v[i] = i + 1;
    }
    assertThat(Metrics.percentile(v, "p99")).isEqualTo(99);
    assertThat(Metrics.percentile(v, "p50")).isEqualTo(50);
    assertThat(Metrics.percentile(v, "max")).isEqualTo(100);
    assertThat(Metrics.percentile(new double[0], "p99")).isNaN();
  }

  @SuppressWarnings("unused")
  private static RequestRecord unused() {
    return row("album_get", 0, 0, 200);
  }
}
