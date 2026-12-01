package com.example.album.chaos.quiesce;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class QuiescerTest {

  static Quiescer.Reading reading(int busy, int active, long rows) {
    return new Quiescer.Reading(
        Map.of("api-1", busy, "api-2", 1), Map.of("api-1", active, "api-2", 0), rows, null);
  }

  /** A slow backlog: busy threads drain one per poll, then a PENDING row clears. */
  @Test
  void waitsForASlowBacklogToDrain() {
    AtomicInteger polls = new AtomicInteger();
    Quiescer.Probe backlog =
        () -> {
          int n = polls.getAndIncrement();
          int busy = Math.max(1, 6 - n); // 6, 5, 4, 3, 2, 1 (the probe itself)
          int active = n < 4 ? 2 : 0;
          long rows = n < 7 ? 1 : 0; // a PENDING row resolves last
          return reading(busy, active, rows);
        };
    Quiescer.Result r = new Quiescer(backlog, Duration.ofSeconds(5), Duration.ofMillis(20)).await();
    assertThat(r.quiesced()).isTrue();
    assertThat(r.finding()).isNull();
    assertThat(r.polls()).isEqualTo(8);
    assertThat(r.millis()).isGreaterThanOrEqualTo(7 * 20);
    assertThat(r.last().quiet()).isTrue();
  }

  @Test
  void oneBusyThreadIsTheProbeItself() {
    assertThat(reading(1, 0, 0).quiet()).isTrue();
    assertThat(reading(2, 0, 0).quiet()).isFalse();
    assertThat(reading(1, 1, 0).quiet()).isFalse();
    assertThat(reading(1, 0, 1).quiet()).isFalse();
  }

  /** The timeout path: never quiet, so the result is a recorded finding, not an exception. */
  @Test
  void timeoutIsRecordedAsAFinding() {
    Quiescer.Probe stuck = () -> reading(3, 1, 2);
    Quiescer.Result r = new Quiescer(stuck, Duration.ofMillis(200), Duration.ofMillis(20)).await();
    assertThat(r.quiesced()).isFalse();
    assertThat(r.millis()).isGreaterThanOrEqualTo(200);
    assertThat(r.finding())
        .contains("did not quiesce within 0.2 s")
        .contains("api-1=3")
        .contains("inFlightRows=2");
  }

  @Test
  void unreadableStateIsNeverQuiet() {
    Quiescer.Probe broken =
        () -> new Quiescer.Reading(Map.of(), Map.of(), -1, "api-1: metrics unavailable");
    Quiescer.Result r = new Quiescer(broken, Duration.ofMillis(100), Duration.ofMillis(20)).await();
    assertThat(r.quiesced()).isFalse();
    assertThat(r.finding()).contains("metrics unavailable");
  }
}
