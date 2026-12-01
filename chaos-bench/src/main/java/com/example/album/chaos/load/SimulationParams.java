package com.example.album.chaos.load;

import com.example.album.chaos.log.NdjsonLog;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import org.jspecify.annotations.Nullable;

/**
 * Parameters for the next embedded Gatling run. Gatling instantiates the simulation class itself,
 * so the harness hands it this object through a static slot (one run at a time).
 */
public record SimulationParams(
    String baseUrl,
    LoadPlan plan,
    Iterator<Map<String, Object>> ops,
    List<Long> albums,
    NdjsonLog log,
    int requestTimeoutMs,
    int pollIntervalMs,
    long pollDeadlineMs,
    CountDownLatch started,
    java.util.concurrent.atomic.AtomicLong startedAtMs) {

  private static volatile @Nullable SimulationParams current;

  public static void set(@Nullable SimulationParams params) {
    current = params;
  }

  public static SimulationParams get() {
    SimulationParams p = current;
    if (p == null) {
      throw new IllegalStateException("No SimulationParams set");
    }
    return p;
  }
}
