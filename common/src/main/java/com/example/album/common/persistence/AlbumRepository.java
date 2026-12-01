package com.example.album.common.persistence;

import com.example.album.common.domain.Album;
import com.example.album.common.domain.AlbumFields;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/**
 * Album persistence on plain JdbcTemplate. Every operation is a single statement (one DB round
 * trip); inserts and updates use {@code RETURNING} instead of a follow-up SELECT.
 *
 * <p>IDs come from {@code album_id_seq} via the column default. The sequence increments by 1000 so
 * the hi-lo allocator (M4) can reserve blocks from the same sequence without overlapping.
 */
@Repository
public class AlbumRepository {

  private static final String COLUMNS = "id, title, artist, year, description, created_at";

  private static final RowMapper<Album> ROW_MAPPER = AlbumRepository::mapRow;

  private final JdbcTemplate jdbc;

  public AlbumRepository(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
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
   * Deletes an album.
   *
   * @return false if no album has this id
   * @throws AlbumInUseException if the album still has photos
   */
  public boolean delete(long id) {
    try {
      return jdbc.update("DELETE FROM album WHERE id = ?", id) > 0;
    } catch (DataIntegrityViolationException e) {
      throw new AlbumInUseException(id, e);
    }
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
