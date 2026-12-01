package com.example.album.common.domain;

/**
 * Lifecycle of a photo.
 *
 * <pre>
 *   PENDING ──(upload finished: copy done, conditional UPDATE)──► COMPLETED
 *      │
 *      └─(abandoned: sweeper fenced staging, conditional UPDATE)──► EXPIRING ──(final object
 *                                                                  deleted)──► FAILED
 * </pre>
 *
 * <p>PENDING and EXPIRING are transient; a consistent, quiescent store has only COMPLETED and
 * FAILED rows. Only COMPLETED rows have an object at the final key.
 */
public enum PhotoStatus {
  PENDING,
  /** Claimed by the sweeper; its final object is being (or has been) deleted. Never served. */
  EXPIRING,
  COMPLETED,
  FAILED
}
