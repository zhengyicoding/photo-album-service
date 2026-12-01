package com.example.album.common.domain;

/** No photo with the requested id in the requested album. Mapped to 404. */
public class PhotoNotFoundException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public PhotoNotFoundException(long albumId, long photoId) {
    super("Photo " + photoId + " not found in album " + albumId);
  }
}
