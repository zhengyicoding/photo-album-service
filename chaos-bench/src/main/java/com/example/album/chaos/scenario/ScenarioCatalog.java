package com.example.album.chaos.scenario;

import java.util.List;
import java.util.Map;

/**
 * Scenario parameters that rubric.yaml states only in prose (load fractions, toxic latencies,
 * restart delay, slow-client shape, upload sizes). Each constant carries the exact prose it comes
 * from and the rubric path that prose lives at; {@code ScenarioCatalogTest} fails if any of them is
 * missing from the frozen rubric, so they cannot drift. Numbers the rubric already states as YAML
 * numbers (durations, timeline, weights, seed, T1 procedure) are read from the rubric instead.
 */
public final class ScenarioCatalog {

  private ScenarioCatalog() {}

  /** A parameter and its provenance in the rubric. */
  public record Param(double value, String rubricPath, String prose) {}

  public static final Param L1_LOAD = new Param(0.70, "scenarios.L1.load", "0.70 × reference_rps");
  public static final Param F_LOAD = new Param(0.50, "scenarios.F2.load", "0.50 × reference_rps");
  public static final Param F7_SPIKE =
      new Param(2.50, "scenarios.F7.load", "during the fault 2.50 × reference_rps");
  public static final Param F8_FLOOD =
      new Param(0.25, "scenarios.F8.fault.flood_rps", "0.25 × reference_rps");
  public static final Param F8_OVERSIZED_RPS =
      new Param(1, "scenarios.F8.fault.flood_rps", "oversized_file is capped at 1 rps");
  public static final Param F1_RESTART_AFTER_S =
      new Param(30, "scenarios.F1.fault.local", "restart it 30 s later");
  public static final Param F3_LATENCY_MS =
      new Param(200, "scenarios.F3.fault.local", "downstream (DB -> app), 200 ms");
  public static final Param F4_PHASE_A_LATENCY_MS =
      new Param(500, "scenarios.F4.fault.local", "LocalStack proxy, downstream, 500 ms");
  public static final Param F4_PHASE_A_S =
      new Param(30, "scenarios.F4.fault.local", "phase A, 30 s");
  public static final Param F9_CLIENTS =
      new Param(50, "scenarios.F9.fault.slow_clients", "50 concurrent");
  public static final Param F9_BODY_KIB =
      new Param(100, "scenarios.F9.fault.slow_clients", "100 KiB");
  public static final Param F9_RATE_KIB_S =
      new Param(1, "scenarios.F9.fault.slow_clients", "1 KiB/s");
  public static final Param SMALL_MIN_KIB =
      new Param(20, "definitions.standard_mix.weights", "uniform 20 KiB .. 1 MiB");
  public static final Param LARGE_MAX_MIB =
      new Param(10, "definitions.standard_mix.weights", "uniform 1 MiB + 1 B .. 10 MiB");

  public static final List<Param> ALL =
      List.of(
          L1_LOAD,
          F_LOAD,
          F7_SPIKE,
          F8_FLOOD,
          F8_OVERSIZED_RPS,
          F1_RESTART_AFTER_S,
          F3_LATENCY_MS,
          F4_PHASE_A_LATENCY_MS,
          F4_PHASE_A_S,
          F9_CLIENTS,
          F9_BODY_KIB,
          F9_RATE_KIB_S,
          SMALL_MIN_KIB,
          LARGE_MAX_MIB);

  public static final long SMALL_MIN_BYTES = 20L * 1024;
  public static final long SMALL_MAX_BYTES = 1024L * 1024;
  public static final long LARGE_MIN_BYTES = 1024L * 1024 + 1;
  public static final long LARGE_MAX_BYTES = 10L * 1024 * 1024;

  /** Load fraction of reference_rps for each loaded scenario. */
  public static final Map<String, Param> LOAD =
      Map.of(
          "L1", L1_LOAD, "F1", F_LOAD, "F2", F_LOAD, "F3", F_LOAD, "F4", F_LOAD, "F5", F_LOAD, "F6",
          F_LOAD, "F7", F_LOAD, "F8", F_LOAD, "F9", F_LOAD);
}
