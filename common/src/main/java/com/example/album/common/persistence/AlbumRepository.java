package com.example.album.common.persistence;

import com.example.album.common.domain.Album;
import com.example.album.common.domain.AlbumFields;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.ArgumentPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ParameterizedPreparedStatementSetter;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Album persistence on plain JdbcTemplate. Every operation is a single statement (one DB round
 * trip); inserts and updates use {@code RETURNING} instead of a follow-up SELECT.
 *
 * <p>IDs come from {@code album_id_seq}: via the column default ({@code ids.mode=identity}) or from
 * a {@link HiLoIdAllocator} block ({@code ids.mode=hilo}). The sequence increments by 1000, so both
 * modes can share it without overlapping.
 */
@Repository
public class AlbumRepository {

  private static final String COLUMNS = "id, title, artist, year, description, created_at";

  /**
   * Single-row INSERT of a {@link NewAlbum} (no {@code RETURNING}), shared by {@link #insert(long,
   * AlbumFields)} and the batching path ({@link BatchingInserter}).
   */
  public static final String INSERT_WITH_ID_SQL =
      "INSERT INTO album (id, title, artist, year, description) VALUES (?, ?, ?, ?, ?)";

  /** Binds a {@link NewAlbum} to {@link #INSERT_WITH_ID_SQL}. */
  public static final ParameterizedPreparedStatementSetter<NewAlbum> INSERT_BINDER =
      (ps, a) -> new ArgumentPreparedStatementSetter(a.insertArgs()).setValues(ps);

  /** An album row to insert with an already-allocated id ({@code ids.mode=hilo}). */
  public record NewAlbum(long id, AlbumFields fields) {

    Object[] insertArgs() {
      return new Object[] {
        id, fields.title(), fields.artist(), fields.year(), fields.description()
      };
    }
  }

  private static final RowMapper<Album> ROW_MAPPER = AlbumRepository::mapRow;

  private final JdbcTemplate jdbc;
  private final TransactionTemplate tx;

  public AlbumRepository(JdbcTemplate jdbc, PlatformTransactionManager txManager) {
    this.jdbc = jdbc;
    this.tx = new TransactionTemplate(txManager);
  }

  public Album insert(AlbumFields fields) {
    Album album =
        jdbc.queryForObject(
            "INSERT INTO album (title, artist, year, description) VALUES (?, ?, ?, ?) RETURNING "
                + COLUMNS,
            ROW_MAPPER,
            fields.title(),
            fields.artist(),
            fields.year(),
            fields.description());
    if (album == null) {
      throw new IllegalStateException("INSERT ... RETURNING produced no row");
    }
    return album;
  }

  /** Inserts with an id from the hi-lo allocator ({@code ids.mode=hilo}); still one round trip. */
  public Album insert(long id, AlbumFields fields) {
    Album album =
        jdbc.queryForObject(
            INSERT_WITH_ID_SQL + " RETURNING " + COLUMNS,
            ROW_MAPPER,
            new NewAlbum(id, fields).insertArgs());
    if (album == null) {
      throw new IllegalStateException("INSERT ... RETURNING produced no row");
    }
    return album;
  }

  public Optional<Album> findById(long id) {
    return jdbc.query("SELECT " + COLUMNS + " FROM album WHERE id = ?", ROW_MAPPER, id).stream()
        .findFirst();
  }

  /** Albums ordered by id. Callers pass {@code limit = size + 1} to detect a next page cheaply. */
  public List<Album> findPage(long offset, int limit) {
    return jdbc.query(
        "SELECT " + COLUMNS + " FROM album ORDER BY id LIMIT ? OFFSET ?",
        ROW_MAPPER,
        limit,
        offset);
  }

  public Optional<Album> update(long id, AlbumFields fields) {
    return jdbc
        .query(
            "UPDATE album SET title = ?, artist = ?, year = ?, description = ? WHERE id = ?"
                + " RETURNING "
                + COLUMNS,
            ROW_MAPPER,
            fields.title(),
            fields.artist(),
            fields.year(),
            fields.description(),
            id)
        .stream()
        .findFirst();
  }

  /**
   * Deletes an album and its FAILED photo rows (which have no S3 object), in one transaction.
   *
   * <p>The album row is locked first ({@code FOR UPDATE}). A concurrent upload's photo INSERT needs
   * a key-share lock on the album row for its foreign key, so it either committed before the lock
   * (and is seen by the check below, giving 409) or waits and then fails its FK check (the upload
   * gets 404).
   *
   * @return false if no album has this id
   * @throws AlbumInUseException if any photo is PENDING, EXPIRING, or COMPLETED
   */
  public boolean delete(long id) {
    Boolean deleted =
        tx.execute(
            status -> {
              if (jdbc.queryForList("SELECT id FROM album WHERE id = ? FOR UPDATE", Long.class, id)
                  .isEmpty()) {
                return false;
              }
              Boolean blocked =
                  jdbc.queryForObject(
                      "SELECT EXISTS (SELECT 1 FROM photo WHERE album_id = ? AND status <> 'FAILED')",
                      Boolean.class,
                      id);
              if (Boolean.TRUE.equals(blocked)) {
                throw new AlbumInUseException(id);
              }
              jdbc.update("DELETE FROM photo WHERE album_id = ? AND status = 'FAILED'", id);
              try {
                jdbc.update("DELETE FROM album WHERE id = ?", id);
              } catch (DataIntegrityViolationException e) {
                // Unreachable while we hold FOR UPDATE (a new photo INSERT's FK check would wait
                // on it), but if a photo row ever slips in, it is a 409, not a 500. Only this FK.
                if (ConstraintViolations.isForeignKeyViolation(
                    e, ConstraintViolations.PHOTO_ALBUM_FK)) {
                  throw new AlbumInUseException(id, e);
                }
                throw e;
              }
              return true;
            });
    return Boolean.TRUE.equals(deleted);
  }

  private static Album mapRow(ResultSet rs, int rowNum) throws SQLException {
    return new Album(
        rs.getLong("id"),
        rs.getString("title"),
        rs.getString("artist"),
        rs.getInt("year"),
        rs.getString("description"),
        rs.getTimestamp("created_at").toInstant());
  }
}
