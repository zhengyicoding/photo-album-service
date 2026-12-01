package com.example.album.photo;

/**
 * The upload took so long that the pending-upload sweeper failed it before it could complete.
 * Mapped to 503 with Retry-After; nothing from the upload is kept.
 */
public class UploadExpiredException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public UploadExpiredException(long photoId) {
    super("Upload of photo " + photoId + " did not finish in time and was abandoned");
  }
}
