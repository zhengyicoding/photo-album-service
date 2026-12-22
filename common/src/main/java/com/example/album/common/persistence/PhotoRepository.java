package com.example.album.common.persistence;

import com.example.album.common.domain.AlbumNotFoundException;
import com.example.album.common.domain.Photo;
import com.example.album.common.domain.PhotoStatus;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.ArgumentPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ParameterizedPreparedStatementSetter;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** Photo metadata persistence on plain JdbcTemplate. */
@Repository
public class PhotoRepository {

  private static final String COLUMNS =
      "id, album_id, s3_key, size_bytes, content_type, status, created_at, updated_at";

  /**
   * Single-row INSERT of a {@link NewPhoto} (no {@code RETURNING}), shared by {@link #insert} and
   * the batching path ({@link BatchingInserter}).
   */
  public static final String INSERT_SQL =
      "INSERT INTO photo (id, album_id, s3_key, size_bytes, content_type, status)"
          + " VALUES (?, ?, ?, ?, ?, ?)";

  /** Binds a {@link NewPhoto} to {@link #INSERT_SQL}. */
  public static final ParameterizedPreparedStatementSetter<NewPhoto> INSERT_BINDER =
      (ps, p) -> new ArgumentPreparedStatementSetter(p.insertArgs()).setValues(ps);

  /** A photo row to insert; its id is already allocated. */
  public record NewPhoto(
      long id, long albumId, String s3Key, long sizeBytes, String contentType, PhotoStatus status) {

    Object[] insertArgs() {
      return new Object[] {id, albumId, s3Key, sizeBytes, contentType, status.name()};
    }
  }

  private static final RowMapper<Photo> ROW_MAPPER = PhotoRepository::mapRow;

  private final JdbcTemplate jdbc;

  public PhotoRepository(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  /**
   * Reserves a photo id, but only if the album exists, in one round trip. The id is needed before
   * the S3 upload because it is part of the object key.
   *
   * @return empty if there is no such album (no id is consumed)
   */
  public Optional<Long> reserveIdForAlbum(long albumId) {
    return jdbc
        .queryForList("SELECT nextval('photo_id_seq') FROM album WHERE id = ?", Long.class, albumId)
        .stream()
        .findFirst();
  }

  /**
   * Inserts a photo row with an id from {@link #reserveIdForAlbum} or the hi-lo allocator.
   *
   * @throws AlbumNotFoundException if there is no such album (the {@code photo_album_id_fkey}
   *     violation, and only that one; see {@link #albumNotFound})
   */
  public Photo insert(
      long id, long albumId, String s3Key, long sizeBytes, String contentType, PhotoStatus status) {
    NewPhoto row = new NewPhoto(id, albumId, s3Key, sizeBytes, contentType, status);
    Photo photo;
    try {
      photo =
          jdbc.queryForObject(INSERT_SQL + " RETURNING " + COLUMNS, ROW_MAPPER, row.insertArgs());
    } catch (DataIntegrityViolationException e) {
      throw albumNotFound(e, albumId);
    }
    if (photo == null) {
      throw new IllegalStateException("INSERT ... RETURNING produced no row");
    }
    return photo;
  }

  /**
   * Maps a failed photo INSERT: the {@code photo_album_id_fkey} violation means the album does not
   * exist, either deleted after the id was reserved (committed before the INSERT, or in flight, in
   * which case the FK check waited for the delete to commit) or never there (hi-lo has no separate
   * check). No row was written. Any other integrity error is a bug and is returned unchanged, to
   * surface.
   */
  public static RuntimeException albumNotFound(DataIntegrityViolationException e, long albumId) {
    if (ConstraintViolations.isForeignKeyViolation(e, ConstraintViolations.PHOTO_ALBUM_FK)) {
      return new AlbumNotFoundException(albumId);
    }
    return e;
  }

  /**
   * PENDING → COMPLETED, only if the row is still PENDING (the sweeper may have failed it).
   *
   * @return the updated photo, or empty if the row was no longer PENDING
   */
  public Optional<Photo> markCompleted(long id) {
    return jdbc
        .query(
            "UPDATE photo SET status = 'COMPLETED', updated_at = now()"
                + " WHERE id = ? AND status = 'PENDING' RETURNING "
                + COLUMNS,
            ROW_MAPPER,
            id)
        .stream()
        .findFirst();
  }

  /** PENDING rows not updated for at least {@code olderThan}, oldest first. Takes no locks. */
  public List<Photo> findStalePending(Duration olderThan, int limit) {
    return jdbc.query(
        "SELECT "
            + COLUMNS
            + " FROM photo WHERE status = 'PENDING'"
            + " AND updated_at < now() - make_interval(secs => ?)"
            + " ORDER BY updated_at LIMIT ?",
        ROW_MAPPER,
        olderThan.toMillis() / 1000.0,
        limit);
  }

  /** EXPIRING rows (any age): claimed by a sweep whose cleanup has not finished yet. */
  public List<Photo> findExpiring(int limit) {
    return jdbc.query(
        "SELECT " + COLUMNS + " FROM photo WHERE status = 'EXPIRING' ORDER BY updated_at LIMIT ?",
        ROW_MAPPER,
        limit);
  }

  /**
   * PENDING → EXPIRING, only if still PENDING. Atomic against {@link #markCompleted}: Postgres
   * serializes the two conditional UPDATEs on the row lock, so exactly one of them wins.
   *
   * @return true if this call claimed the row
   */
  public boolean claimForExpiry(long id) {
    return jdbc.update(
            "UPDATE photo SET status = 'EXPIRING', updated_at = now()"
                + " WHERE id = ? AND status = 'PENDING'",
            id)
        == 1;
  }

  /**
   * EXPIRING → FAILED. Call only after the final object has been deleted.
   *
   * @return true if this call moved the row
   */
  public boolean markFailed(long id) {
    return jdbc.update(
            "UPDATE photo SET status = 'FAILED', updated_at = now()"
                + " WHERE id = ? AND status = 'EXPIRING'",
            id)
        == 1;
  }

  /** Finds a photo by id, scoped to its album so ids from other albums are not visible. */
  public Optional<Photo> find(long albumId, long photoId) {
    return jdbc
        .query(
            "SELECT " + COLUMNS + " FROM photo WHERE id = ? AND album_id = ?",
            ROW_MAPPER,
            photoId,
            albumId)
        .stream()
        .findFirst();
  }

  private static Photo mapRow(ResultSet rs, int rowNum) throws SQLException {
    return new Photo(
        rs.getLong("id"),
        rs.getLong("album_id"),
        rs.getString("s3_key"),
        rs.getLong("size_bytes"),
        rs.getString("content_type"),
        PhotoStatus.valueOf(rs.getString("status")),
        rs.getTimestamp("created_at").toInstant(),
        rs.getTimestamp("updated_at").toInstant());
  }
}
