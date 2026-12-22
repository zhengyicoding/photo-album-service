package com.example.album.common.persistence;

import java.sql.SQLException;
import org.postgresql.util.PSQLException;
import org.postgresql.util.ServerErrorMessage;

/**
 * Identifies specific constraint violations, so callers can map exactly the case they expect and
 * let every other integrity error surface unchanged (as a 500), instead of catching {@code
 * DataIntegrityViolationException} broadly.
 */
public final class ConstraintViolations {

  /** {@code photo.album_id REFERENCES album (id)}, named by Postgres' default (V1 migration). */
  public static final String PHOTO_ALBUM_FK = "photo_album_id_fkey";

  private static final String FOREIGN_KEY_VIOLATION = "23503";

  private ConstraintViolations() {}

  /**
   * True if {@code e} (or a cause) is a Postgres foreign-key violation of {@code constraint}. A
   * {@code BatchUpdateException} may carry the server error only as its {@link
   * SQLException#getNextException() next exception}, so that is followed too.
   */
  public static boolean isForeignKeyViolation(Throwable e, String constraint) {
    for (Throwable c = e; c != null; c = next(c)) {
      if (c instanceof PSQLException p) {
        ServerErrorMessage m = p.getServerErrorMessage();
        return FOREIGN_KEY_VIOLATION.equals(p.getSQLState())
            && m != null
            && constraint.equals(m.getConstraint());
      }
    }
    return false;
  }

  private static Throwable next(Throwable c) {
    if (c.getCause() == null && c instanceof SQLException s) {
      return s.getNextException();
    }
    return c.getCause();
  }
}
