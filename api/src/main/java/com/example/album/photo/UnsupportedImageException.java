package com.example.album.photo;

/** The upload is not a JPEG, PNG, GIF, or WebP image. Mapped to 415. */
public class UnsupportedImageException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public UnsupportedImageException() {
    super("Unsupported image format; expected JPEG, PNG, GIF, or WebP");
  }
}
