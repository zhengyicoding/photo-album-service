package com.example.album.chaos.audit;

import com.example.album.chaos.log.RequestRecord;
import java.util.ArrayList;
import java.util.List;

/**
 * Every upload request of one harness invocation, across all scenario runs, for the duplicate
 * check. A request whose client gave up (timeout, 5xx, or a slow client) can still be processed
 * later by the server and create its row after the next run has started; attributing rows per run
 * would then report a false duplicate. The ledger attributes rows to the whole invocation instead.
 */
public final class UploadLedger {

  private final long sinceMs;
  private final List<RequestRecord> uploads = new ArrayList<>();
  private long otherUploadRequests;

  public UploadLedger(long sinceMs) {
    this.sinceMs = sinceMs;
  }

  /** Records a run's upload rows and its slow-client uploads (which are not request-log rows). */
  public synchronized void add(List<RequestRecord> rows, long slowClientUploads) {
    for (RequestRecord r : rows) {
      if (r.kind().equals(RequestRecord.Kind.STANDARD_MIX)
          && (r.op().equals("small_upload") || r.op().equals("large_upload"))) {
        uploads.add(r);
      }
    }
    otherUploadRequests += slowClientUploads;
  }

  public long sinceMs() {
    return sinceMs;
  }

  public synchronized List<RequestRecord> uploads() {
    return List.copyOf(uploads);
  }

  /**
   * Upload requests that may have created a row the client never learned about: no photo id in the
   * response (no response, 5xx, …) plus slow-client uploads.
   */
  public synchronized long unclaimedCapacity() {
    return uploads.stream().filter(r -> r.photoId() == null && !is4xx(r)).count()
        + otherUploadRequests;
  }

  private static boolean is4xx(RequestRecord r) {
    return r.status() != null && r.status() >= 400 && r.status() < 500;
  }

  public synchronized long requests() {
    return uploads.size() + otherUploadRequests;
  }
}
