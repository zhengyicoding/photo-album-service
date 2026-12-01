package com.example.album.chaos.quiesce;

import java.time.Duration;
import java.util.Map;
import java.util.function.LongSupplier;
import org.jspecify.annotations.Nullable;

/**
 * Run isolation: after a run (and its audit), wait until the api has no in-flight work before the
 * next run starts. Under overload the server can still be processing requests whose clients timed
 * out long ago (seen in calibration 20261201T220550Z: a run-1 upload completed ~110 s into run 2),
 * and that work would otherwise leak into the next run's measurements and audit.
 *
 * <p>Quiet means, for every replica, Tomcat busy threads ≤ {@link #SELF} (the metrics request
 * itself occupies one thread) and Hikari active connections = 0, and no PENDING or EXPIRING photo
 * rows. Timing out is recorded as a finding, never a silent failure.
 */
public final class Quiescer {

  /** The probe's own request occupies one Tomcat thread on the replica it reads. */
  public static final int SELF = 1;

  /** One observation. {@code error} is set if any part could not be read (counts as not quiet). */
  public record Reading(
      Map<String, Integer> busyThreads,
      Map<String, Integer> hikariActive,
      long inFlightRows,
      @Nullable String error) {

    public boolean quiet() {
      return error == null
          && busyThreads.values().stream().allMatch(b -> b <= SELF)
          && hikariActive.values().stream().allMatch(a -> a == 0)
          && inFlightRows == 0;
    }

    @Override
    public String toString() {
      return "busyThreads="
          + busyThreads
          + " hikariActive="
          + hikariActive
          + " inFlightRows="
          + inFlightRows
          + (error == null ? "" : " error=" + error);
    }
  }

  /** Reads the current in-flight state. */
  public interface Probe {
    Reading read();
  }

  /** Outcome, recorded in the report. {@code finding} is set when the timeout was hit. */
  public record Result(
      boolean quiesced, long millis, int polls, Reading last, @Nullable String finding) {}

  private final Probe probe;
  private final Duration timeout;
  private final Duration poll;
  private final LongSupplier clock;

  public Quiescer(Probe probe, Duration timeout, Duration poll) {
    this(probe, timeout, poll, System::currentTimeMillis);
  }

  Quiescer(Probe probe, Duration timeout, Duration poll, LongSupplier clock) {
    this.probe = probe;
    this.timeout = timeout;
    this.poll = poll;
    this.clock = clock;
  }

  /** Polls until quiet or the timeout; never throws for a timeout. */
  public Result await() {
    long start = clock.getAsLong();
    int polls = 0;
    while (true) {
      Reading r = probe.read();
      polls++;
      long elapsed = clock.getAsLong() - start;
      if (r.quiet()) {
        return new Result(true, elapsed, polls, r, null);
      }
      if (elapsed >= timeout.toMillis()) {
        return new Result(
            false,
            elapsed,
            polls,
            r,
            String.format(
                java.util.Locale.ROOT,
                "did not quiesce within %.1f s; still in flight: %s",
                timeout.toMillis() / 1000.0,
                r));
      }
      try {
        Thread.sleep(poll.toMillis());
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        return new Result(
            false, clock.getAsLong() - start, polls, r, "interrupted while quiescing: " + r);
      }
    }
  }
}
