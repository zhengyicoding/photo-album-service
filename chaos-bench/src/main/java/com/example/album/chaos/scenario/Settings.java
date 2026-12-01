package com.example.album.chaos.scenario;

import java.nio.file.Path;

/**
 * How this invocation runs.
 *
 * @param quick verification mode: fixed {@link #QUICK_RPS}, shortened timeline, one run each; the
 *     report is stamped NOT SCORED
 * @param calibrate T1 only, before the fill-once commit; the report is stamped NOT SCORED
 */
public record Settings(
    String target,
    String baseUrl,
    Path repoRoot,
    Path reportDir,
    boolean quick,
    boolean calibrate) {

  public static final double QUICK_RPS = 40;

  public boolean scored() {
    return !quick && !calibrate;
  }
}
