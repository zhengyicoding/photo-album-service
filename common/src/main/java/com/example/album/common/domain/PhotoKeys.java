package com.example.album.common.domain;

/** S3 key layout shared by the api and the worker. */
public final class PhotoKeys {

  private PhotoKeys() {}

  /**
   * Upload landing zone. Objects here are never served and have no row requirement: the auditor
   * ignores this prefix and an S3 lifecycle rule deletes leftovers after a day.
   */
  public static String staging(long photoId) {
    return "staging/" + photoId;
  }

  /**
   * Final location of a photo. Objects get here only by CopyObject from {@link #staging}, and only
   * after the photo's row exists; see docs/ARCHITECTURE.md "Sync upload ordering".
   */
  public static String photo(long albumId, long photoId) {
    return "photos/" + albumId + "/" + photoId;
  }
}
