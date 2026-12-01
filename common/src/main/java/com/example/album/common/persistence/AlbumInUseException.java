package com.example.album.common.persistence;

/** Thrown when deleting an album that still has photos (the FK forbids orphaning them). */
public class AlbumInUseException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public AlbumInUseException(long albumId, Throwable cause) {
    super("Album " + albumId + " still has photos; delete them first", cause);
  }
}
