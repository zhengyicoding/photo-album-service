package com.example.album.common.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;

/** Allocator behavior without a database: block switching, prefetch, failure handling. */
class HiLoIdAllocatorTest {

  /** A fake sequence: nextval returns 1, 1 + increment, 1 + 2 × increment, ... */
  static final class FakeSequence {
    final long increment;
    final AtomicLong value;

    /** Counts finished calls (successful or failed), so a test can wait for one to complete. */
    final AtomicInteger calls = new AtomicInteger();

    final AtomicBoolean down = new AtomicBoolean();

    FakeSequence(long increment) {
      this.increment = increment;
      this.value = new AtomicLong(1 - increment);
    }

    long nextval() {
      try {
        if (down.get()) {
          throw new DataAccessResourceFailureException("db down");
        }
        return value.addAndGet(increment);
      } finally {
        calls.incrementAndGet();
      }
    }
  }

  @Test
  void handsOutEachBlockInOrderThenTheNext() {
    FakeSequence seq = new FakeSequence(10);
    try (HiLoIdAllocator a = new HiLoIdAllocator("t", seq::nextval, 10)) {
      List<Long> ids = new ArrayList<>();
      for (int i = 0; i < 25; i++) {
        ids.add(a.next());
      }
      List<Long> expected = new ArrayList<>();
      for (long v = 1; v <= 25; v++) {
        expected.add(v);
      }
      assertThat(ids).isEqualTo(expected);
      assertThat(seq.calls.get()).isEqualTo(3); // blocks 1, 11, 21
    }
  }

  @Test
  void firstIdIsFetchedLazily() {
    FakeSequence seq = new FakeSequence(1000);
    try (HiLoIdAllocator a = new HiLoIdAllocator("t", seq::nextval, 1000)) {
      assertThat(seq.calls.get()).isZero();
      assertThat(a.next()).isEqualTo(1);
    }
  }

  @Test
  void prefetchStartsWhenTenPercentRemainAndTheSwitchUsesIt() throws Exception {
    FakeSequence seq = new FakeSequence(100);
    try (HiLoIdAllocator a = new HiLoIdAllocator("t", seq::nextval, 100)) {
      for (int i = 0; i < 89; i++) {
        a.next(); // ids 1..89: 11 remain in the block
      }
      assertThat(seq.calls.get()).isEqualTo(1);
      a.next(); // id 90: exactly 10 (10%) remain, prefetch starts
      awaitCalls(seq, 2);
      for (int i = 0; i < 10; i++) {
        a.next(); // 91..100
      }
      assertThat(a.next()).isEqualTo(101); // from the prefetched block, no extra nextval
      assertThat(seq.calls.get()).isEqualTo(2);
    }
  }

  @Test
  void failedPrefetchFallsBackToASynchronousFetch() throws Exception {
    FakeSequence seq = new FakeSequence(10);
    try (HiLoIdAllocator a = new HiLoIdAllocator("t", seq::nextval, 10)) {
      for (int i = 0; i < 8; i++) {
        a.next(); // 1..8
      }
      seq.down.set(true);
      a.next(); // 9: one remains, the prefetch starts and fails
      awaitCalls(seq, 2);
      seq.down.set(false);
      assertThat(a.next()).isEqualTo(10);
      // The failed prefetch consumed no block (it threw), so the sync fetch gets 11.
      assertThat(a.next()).isEqualTo(11);
    }
  }

  @Test
  void databaseDownWhenABlockIsNeededThrowsAndTheAllocatorRecovers() {
    FakeSequence seq = new FakeSequence(10);
    try (HiLoIdAllocator a = new HiLoIdAllocator("t", seq::nextval, 10)) {
      seq.down.set(true);
      assertThatThrownBy(a::next).isInstanceOf(DataAccessResourceFailureException.class);
      assertThatThrownBy(a::next).isInstanceOf(DataAccessResourceFailureException.class);
      seq.down.set(false);
      assertThat(a.next()).isEqualTo(1);
      assertThat(a.next()).isEqualTo(2);
    }
  }

  @Test
  void rejectsANonPositiveBlockSize() {
    assertThatThrownBy(() -> new HiLoIdAllocator("t", () -> 1, 0))
        .isInstanceOf(IllegalArgumentException.class);
  }

  static void awaitCalls(FakeSequence seq, int n) throws InterruptedException {
    long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
    while (seq.calls.get() < n && System.nanoTime() < deadline) {
      Thread.onSpinWait();
    }
    assertThat(seq.calls.get()).isGreaterThanOrEqualTo(n);
  }
}
