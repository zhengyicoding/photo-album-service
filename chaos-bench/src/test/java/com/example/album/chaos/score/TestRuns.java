package com.example.album.chaos.score;

import com.example.album.chaos.audit.AuditResult;
import com.example.album.chaos.health.HealthProbe;
import com.example.album.chaos.log.Event;
import com.example.album.chaos.log.RequestRecord;
import com.example.album.chaos.log.SlowClientRecord;
import com.example.album.chaos.rubric.Rubric;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Builders for synthetic runs. Times are ms relative to an arbitrary epoch (T0). */
final class TestRuns {

  static final long T0 = 1_000_000;
  static final long FAULT_START = T0 + 120_000;
  static final long FAULT_STOP = FAULT_START + 30_000;

  private TestRuns() {}

  /** The real rubric with the fill-once values filled, so scored runs are allowed. */
  static Rubric filledRubric(Path dir) throws IOException {
    String yaml = Files.readString(Path.of("rubric.yaml"));
    yaml = withFillOnce(yaml, "100", "200");
    Path f = dir.resolve("rubric-filled.yaml");
    Files.writeString(f, yaml);
    return Rubric.load(f);
  }

  /** The real rubric with the fill-once values set to null, whatever the file holds. */
  static Rubric unfilledRubric(Path dir) throws IOException {
    Path f = dir.resolve("rubric-unfilled.yaml");
    Files.writeString(f, withFillOnce(Files.readString(Path.of("rubric.yaml")), "null", "null"));
    return Rubric.load(f);
  }

  /** Sets the local fill-once values (filled or not) to the given YAML scalars. */
  static String withFillOnce(String yaml, String reference, String target) {
    String out =
        yaml.replaceFirst(
                "reference_rps: \\{ value: [^,]+, unit: rps, kind: fill_once \\}",
                "reference_rps: { value: " + reference + ", unit: rps, kind: fill_once }")
            .replaceFirst(
                "target_rps: \\{ value: [^,]+, unit: rps, kind: fill_once \\}",
                "target_rps: { value: " + target + ", unit: rps, kind: fill_once }");
    if (out.equals(yaml) && !reference.equals("null")) {
      throw new IllegalStateException("fill-once fields not found in rubric.yaml");
    }
    return out;
  }

  static RequestRecord row(String op, long start, long latency, Integer status) {
    return new RequestRecord(
        RequestRecord.Kind.STANDARD_MIX,
        op,
        "r" + start + op,
        start,
        start + latency,
        status,
        status == null ? RequestRecord.NO_RESPONSE : RequestRecord.RESPONSE,
        status == null ? RequestRecord.CONNECTION_ERROR : null,
        false,
        null,
        null,
        null,
        null,
        null,
        null);
  }

  static RequestRecord shed(String op, long start, long latency) {
    return new RequestRecord(
        RequestRecord.Kind.STANDARD_MIX,
        op,
        "s" + start,
        start,
        start + latency,
        503,
        RequestRecord.RESPONSE,
        null,
        true,
        "DATABASE_UNAVAILABLE",
        null,
        null,
        null,
        null,
        null);
  }

  static RequestRecord timeout(String op, long start) {
    return new RequestRecord(
        RequestRecord.Kind.STANDARD_MIX,
        op,
        "t" + start,
        start,
        start + 10_000,
        null,
        RequestRecord.NO_RESPONSE,
        RequestRecord.TIMEOUT,
        false,
        null,
        null,
        null,
        null,
        null,
        null);
  }

  static RequestRecord ofKind(String kind, String op, long start, Integer status) {
    return new RequestRecord(
        kind,
        op,
        kind + start,
        start,
        start + 5,
        status,
        status == null ? RequestRecord.NO_RESPONSE : RequestRecord.RESPONSE,
        null,
        false,
        null,
        null,
        null,
        null,
        null,
        null);
  }

  /**
   * {@code n} requests of {@code op}, one per 10 ms from {@code from}, of which {@code errors}
   * fail.
   */
  static List<RequestRecord> rows(String op, long from, int n, int errors, long latency) {
    List<RequestRecord> out = new ArrayList<>();
    for (int i = 0; i < n; i++) {
      out.add(row(op, from + i * 10L, latency, i < errors ? 500 : 200));
    }
    return out;
  }

  static AuditResult passedAudit() {
    return new AuditResult(false, null, List.of(new AuditResult.Check("all", true, "")));
  }

  static HealthProbe.Result ready() {
    return new HealthProbe.Result(true, 10, Map.of("lb", 200));
  }

  static RunData faultRun(String scenario, List<RequestRecord> rows) {
    return faultRun(scenario, rows, List.of(), passedAudit(), ready());
  }

  static RunData faultRun(
      String scenario,
      List<RequestRecord> rows,
      List<SlowClientRecord> slow,
      AuditResult audit,
      HealthProbe.Result after) {
    return new RunData(
        scenario,
        rows,
        slow,
        Map.of(
            Event.LOAD_START, T0,
            Event.FAULT_START, FAULT_START,
            Event.PHASE_B_START, FAULT_START + 30_000,
            Event.FAULT_STOP, FAULT_STOP,
            Event.POST_END, FAULT_STOP + 120_000),
        List.of(),
        null,
        0,
        audit,
        ready(),
        after,
        false,
        null,
        List.of());
  }
}
