package com.example.album.common.persistence;

/**
 * Thrown when deleting an album that still has photos which are stored (COMPLETED) or in flight
 * (PENDING, EXPIRING). FAILED photos never block deletion.
 */
public class AlbumInUseException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public AlbumInUseException(long albumId) {
    super("Album " + albumId + " has stored or in-progress photos and cannot be deleted");
  }

  public AlbumInUseException(long albumId, Throwable cause) {
    super("Album " + albumId + " has stored or in-progress photos and cannot be deleted", cause);
  }
}
