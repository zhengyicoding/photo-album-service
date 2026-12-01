package com.example.album.chaos.load;

import java.time.Duration;
import java.util.List;

/**
 * What one Gatling run injects: the standard mix as constant-rate segments (open model), plus an
 * optional bad-input flood during [floodOffset, floodOffset + floodDuration).
 */
public record LoadPlan(
    List<Segment> segments,
    double floodRps,
    double oversizedRps,
    Duration floodOffset,
    Duration floodDuration) {

  /** {@code rps} arrivals per second for {@code duration}. */
  public record Segment(double rps, Duration duration) {}

  public static LoadPlan of(List<Segment> segments) {
    return new LoadPlan(segments, 0, 0, Duration.ZERO, Duration.ZERO);
  }

  public Duration total() {
    return segments.stream().map(Segment::duration).reduce(Duration.ZERO, Duration::plus);
  }
}
