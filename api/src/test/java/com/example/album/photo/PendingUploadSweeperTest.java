package com.example.album.photo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.album.common.domain.Photo;
import com.example.album.common.domain.PhotoStatus;
import com.example.album.common.persistence.PhotoRepository;
import com.example.album.storage.S3PhotoStore;
import com.example.album.storage.StorageUnavailableException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

class PendingUploadSweeperTest {

  static final Photo STALE =
      new Photo(
          5001,
          9,
          "photos/9/5001",
          10,
          "image/png",
          PhotoStatus.PENDING,
          Instant.EPOCH,
          Instant.EPOCH);

  PhotoRepository photos;
  S3PhotoStore store;
  PendingUploadSweeper sweeper;

  @BeforeEach
  void setUp() {
    photos = mock(PhotoRepository.class);
    store = mock(S3PhotoStore.class);
    when(photos.findExpiring(anyInt())).thenReturn(List.of());
  }

  @AfterEach
  void tearDown() {
    if (sweeper != null) {
      sweeper.destroy();
    }
  }

  PendingUploadSweeper sweeper(Duration interval, Duration grace) {
    sweeper =
        new PendingUploadSweeper(
            photos,
            store,
            new SweeperProperties(true, Duration.ofSeconds(30), interval, grace, 100));
    return sweeper;
  }

  @Test
  void scheduledResolveRunsOnItsOwnThreadAfterTheGraceNotBySleeping() {
    when(photos.findStalePending(any(), anyInt())).thenReturn(List.of(STALE)).thenReturn(List.of());
    AtomicLong fencedAt = new AtomicLong();
    AtomicLong claimedAt = new AtomicLong();
    AtomicReference<String> claimThread = new AtomicReference<>();
    doAnswer(
            inv -> {
              fencedAt.set(System.nanoTime());
              return null;
            })
        .when(store)
        .delete("staging/5001");
    when(photos.claimForExpiry(5001))
        .thenAnswer(
            inv -> {
              claimedAt.set(System.nanoTime());
              claimThread.set(Thread.currentThread().getName());
              return true;
            });
    when(photos.markFailed(5001)).thenReturn(true);

    sweeper(Duration.ofMillis(50), Duration.ofMillis(400)).start();

    verify(photos, timeout(5_000)).markFailed(5001);
    assertThat(Duration.ofNanos(claimedAt.get() - fencedAt.get()))
        .isGreaterThanOrEqualTo(Duration.ofMillis(400));
    assertThat(claimThread.get()).startsWith("upload-sweeper-");
    InOrder order = inOrder(store, photos);
    order.verify(store).delete("staging/5001");
    order.verify(photos).claimForExpiry(5001);
    order.verify(store).delete("photos/9/5001");
    order.verify(photos).markFailed(5001);
  }

  @Test
  void unfenceableRowIsNeverClaimed() {
    when(photos.findStalePending(any(), anyInt())).thenReturn(List.of(STALE));
    doThrow(new StorageUnavailableException("down", new RuntimeException()))
        .when(store)
        .delete("staging/5001");
    var r = sweeper(Duration.ofSeconds(10), Duration.ZERO).sweepOnce();
    assertThat(r.fenced()).isZero();
    verify(photos, never()).claimForExpiry(5001);
  }

  @Test
  void rowCompletedBeforeClaimIsLeftAlone() {
    when(photos.findStalePending(any(), anyInt())).thenReturn(List.of(STALE));
    when(photos.claimForExpiry(5001)).thenReturn(false); // the request's COMPLETED update won
    sweeper(Duration.ofSeconds(10), Duration.ZERO).sweepOnce();
    verify(store, never()).delete("photos/9/5001");
    verify(photos, never()).markFailed(5001);
  }

  @Test
  void finalDeleteFailureLeavesRowExpiringForRetry() {
    when(photos.findStalePending(any(), anyInt())).thenReturn(List.of(STALE));
    when(photos.claimForExpiry(5001)).thenReturn(true);
    doThrow(new StorageUnavailableException("down", new RuntimeException()))
        .when(store)
        .delete("photos/9/5001");
    var r = sweeper(Duration.ofSeconds(10), Duration.ZERO).sweepOnce();
    assertThat(r.failed()).isZero();
    verify(photos, never()).markFailed(5001);
  }
}
