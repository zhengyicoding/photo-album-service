package com.example.album.common.domain;

/** S3 key layout shared by the api and the worker. */
public final class PhotoKeys {

  private PhotoKeys() {}

  /** Final location of a processed photo. */
  public static String photo(long albumId, long photoId) {
    return "photos/" + albumId + "/" + photoId;
  }
}
