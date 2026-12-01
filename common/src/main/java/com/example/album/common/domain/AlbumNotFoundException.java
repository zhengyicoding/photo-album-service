package com.example.album.common.domain;

/** No album with the requested id. Mapped to 404. */
public class AlbumNotFoundException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public AlbumNotFoundException(long albumId) {
    super("Album " + albumId + " not found");
  }
}
