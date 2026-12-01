package com.example.album.common.persistence;

import org.postgresql.util.PSQLException;
import org.postgresql.util.ServerErrorMessage;
import org.springframework.dao.DataIntegrityViolationException;

/** Builds the exceptions Spring + pgjdbc produce for constraint violations. */
final class PgErrors {

  private PgErrors() {}

  /** A DataIntegrityViolationException wrapping a PSQLException as the server reports it. */
  static DataIntegrityViolationException violation(String sqlState, String constraint) {
    // Server error fields: S=severity, C=SQLSTATE, M=message, n=constraint name.
    ServerErrorMessage msg =
        new ServerErrorMessage(
            "SERROR\0C" + sqlState + "\0Mviolates constraint\0n" + constraint + "\0");
    return new DataIntegrityViolationException("integrity violation", new PSQLException(msg));
  }

  static DataIntegrityViolationException albumFkViolation() {
    return violation("23503", ConstraintViolations.PHOTO_ALBUM_FK);
  }

  static DataIntegrityViolationException duplicatePhotoId() {
    return violation("23505", "photo_pkey");
  }
}
