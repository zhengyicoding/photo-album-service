package com.example.album.photo;

import com.example.album.common.domain.Photo;
import com.example.album.common.domain.PhotoKeys;
import com.example.album.common.persistence.PhotoRepository;
import com.example.album.storage.S3PhotoStore;
import com.example.album.storage.StorageUnavailableException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataAccessException;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.stereotype.Component;

/**
 * Sole owner of abandoned sync uploads: PENDING rows whose request died or failed after the INSERT.
 * Runs in every api task on its own single thread; concurrent sweepers are safe.
 *
 * <p>Each cycle:
 *
 * <ol>
 *   <li><b>Retry</b> EXPIRING rows left by an earlier cycle: delete the final object, then mark
 *       FAILED.
 *   <li><b>Fence</b> stale PENDING rows: delete {@code staging/<id>}. Final objects are only ever
 *       created by copying from staging, so no copy issued after this can create one.
 *   <li>After {@code fenceGrace} (scheduled, not slept), so a copy S3 had already accepted has
 *       finished, <b>resolve</b> each fenced row:
 *       <ol>
 *         <li>PENDING → EXPIRING (conditional UPDATE; loses cleanly to a request's COMPLETED)
 *         <li>delete the final object (no lock or connection held)
 *         <li>EXPIRING → FAILED
 *       </ol>
 * </ol>
 *
 * <p>A row never returns to PENDING once its final object may have been deleted, so a stalled
 * request's {@code UPDATE ... WHERE status = 'PENDING'} can never mark it COMPLETED without an
 * object. Any S3 or DB failure leaves the row PENDING or EXPIRING for the next cycle.
 */
@Component
@EnableConfigurationProperties(SweeperProperties.class)
public class PendingUploadSweeper implements DisposableBean {

  private static final Logger log = LoggerFactory.getLogger(PendingUploadSweeper.class);

  /** Outcome of a sweep step. */
  public record Result(int retried, int fenced, int failed) {}

  private final PhotoRepository photos;
  private final S3PhotoStore store;
  private final SweeperProperties props;
  private final ThreadPoolTaskScheduler scheduler;

  public PendingUploadSweeper(PhotoRepository photos, S3PhotoStore store, SweeperProperties props) {
    this.photos = photos;
    this.store = store;
    this.props = props;
    this.scheduler = new ThreadPoolTaskScheduler();
    scheduler.setPoolSize(1);
    scheduler.setThreadNamePrefix("upload-sweeper-");
    scheduler.setWaitForTasksToCompleteOnShutdown(false);
    scheduler.initialize();
  }

  @EventListener(ApplicationReadyEvent.class)
  void start() {
    if (props.enabled()) {
      // Errors are caught inside cycle(), so the future carries nothing worth checking.
      var unused =
          scheduler.scheduleWithFixedDelay(
              this::cycle, Instant.now().plus(props.interval()), props.interval());
    }
  }

  @Override
  public void destroy() {
    scheduler.shutdown();
  }

  /** One scheduled cycle: retry EXPIRING now, fence stale PENDING now, resolve after the grace. */
  void cycle() {
    try {
      int retried = retryExpiring();
      List<Photo> fenced = fenceStalePending();
      if (!fenced.isEmpty()) {
        var unused =
            scheduler.schedule(() -> resolveAndLog(fenced), Instant.now().plus(props.fenceGrace()));
      }
      if (retried > 0 || !fenced.isEmpty()) {
        log.info("Upload sweep: retried {} expiring, fenced {} pending", retried, fenced.size());
      }
    } catch (DataAccessException e) {
      log.warn("Upload sweep skipped, database unavailable: {}", e.getMessage());
    } catch (RuntimeException e) {
      log.error("Upload sweep failed; will retry next cycle", e);
    }
  }

  /**
   * Runs every step synchronously, with no grace between fence and resolve. For tests, which
   * control timing themselves; production uses {@link #cycle}.
   */
  public Result sweepOnce() {
    int retried = retryExpiring();
    List<Photo> fenced = fenceStalePending();
    int failed = resolve(fenced);
    return new Result(retried, fenced.size(), failed);
  }

  /** Finishes rows a previous cycle claimed but could not clean up. */
  int retryExpiring() {
    int done = 0;
    for (Photo p : photos.findExpiring(props.batchSize())) {
      if (deleteFinalAndFail(p)) {
        done++;
      }
    }
    return done;
  }

  /** Deletes the staging object of each stale PENDING row; returns the rows fenced. */
  List<Photo> fenceStalePending() {
    List<Photo> fenced = new ArrayList<>();
    for (Photo p : photos.findStalePending(props.pendingTimeout(), props.batchSize())) {
      try {
        store.delete(PhotoKeys.staging(p.id()));
        fenced.add(p);
      } catch (StorageUnavailableException e) {
        log.warn("Could not fence photo {}; will retry: {}", p.id(), e.getMessage());
      }
    }
    return fenced;
  }

  /** Claims each fenced row (if still PENDING) and cleans it up; returns the rows now FAILED. */
  int resolve(List<Photo> fenced) {
    int failed = 0;
    for (Photo p : fenced) {
      try {
        if (photos.claimForExpiry(p.id()) && deleteFinalAndFail(p)) {
          failed++;
        }
      } catch (DataAccessException e) {
        log.warn("Could not claim photo {}; will retry: {}", p.id(), e.getMessage());
      }
    }
    return failed;
  }

  private void resolveAndLog(List<Photo> fenced) {
    try {
      int failed = resolve(fenced);
      if (failed > 0) {
        log.info("Upload sweep: marked {} abandoned uploads FAILED", failed);
      }
    } catch (RuntimeException e) {
      log.error("Upload sweep resolve failed; rows stay PENDING for the next cycle", e);
    }
  }

  /** For an EXPIRING row: delete the final object, then mark FAILED. False if either fails. */
  private boolean deleteFinalAndFail(Photo p) {
    try {
      store.delete(p.s3Key());
      return photos.markFailed(p.id());
    } catch (StorageUnavailableException | DataAccessException e) {
      log.warn("Could not finish expiring photo {}; will retry: {}", p.id(), e.getMessage());
      return false;
    }
  }
}
