package com.example.album.chaos.load;

import java.nio.file.Path;

/**
 * Runs {@link ChaosSimulation} in this JVM (so the harness can time faults against it) and blocks
 * until it finishes. One run at a time.
 */
public final class GatlingRunner {

  private GatlingRunner() {}

  /** Exit code 0 is success; Gatling reports assertion failures etc. as non-zero (we set none). */
  public static synchronized int run(SimulationParams params, Path resultsDir) {
    System.setProperty("gatling.http.requestTimeout", String.valueOf(params.requestTimeoutMs()));
    SimulationParams.set(params);
    try {
      return io.gatling.app.Gatling$.MODULE$.fromArgs(
          new String[] {
            "--simulation", ChaosSimulation.class.getName(),
            "--results-folder", resultsDir.toString(),
            "--no-reports"
          });
    } finally {
      SimulationParams.set(null);
    }
  }
}
