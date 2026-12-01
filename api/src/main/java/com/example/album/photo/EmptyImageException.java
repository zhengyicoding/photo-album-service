package com.example.album.photo;

/** The uploaded {@code image} part has no bytes. Mapped to 400. */
public class EmptyImageException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public EmptyImageException() {
    super("The image part is empty");
  }
}
