package com.example.album.common.persistence;

import com.example.album.common.domain.Photo;
import com.example.album.common.domain.PhotoStatus;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** Photo metadata persistence on plain JdbcTemplate. */
@Repository
public class PhotoRepository {

  private static final String COLUMNS =
      "id, album_id, s3_key, size_bytes, content_type, status, created_at, updated_at";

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
   * Inserts a photo row with an id from {@link #reserveIdForAlbum}.
   *
   * @throws org.springframework.dao.DataIntegrityViolationException if the album was deleted after
   *     the id was reserved
   */
  public Photo insert(
      long id, long albumId, String s3Key, long sizeBytes, String contentType, PhotoStatus status) {
    Photo photo =
        jdbc.queryForObject(
            "INSERT INTO photo (id, album_id, s3_key, size_bytes, content_type, status)"
                + " VALUES (?, ?, ?, ?, ?, ?) RETURNING "
                + COLUMNS,
            ROW_MAPPER,
            id,
            albumId,
            s3Key,
            sizeBytes,
            contentType,
            status.name());
    if (photo == null) {
      throw new IllegalStateException("INSERT ... RETURNING produced no row");
    }
    return photo;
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
