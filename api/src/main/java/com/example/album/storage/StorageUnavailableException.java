package com.example.album.storage;

/** S3 failed or timed out (after SDK retries). Mapped to 503 with Retry-After. */
public class StorageUnavailableException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public StorageUnavailableException(String message, Throwable cause) {
    super(message, cause);
  }
}
