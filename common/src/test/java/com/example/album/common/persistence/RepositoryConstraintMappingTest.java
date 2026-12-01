package com.example.album.common.persistence;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.example.album.common.domain.AlbumNotFoundException;
import com.example.album.common.domain.PhotoStatus;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;

/**
 * Only the {@code photo_album_id_fkey} violation is mapped to a domain error; every other integrity
 * violation is rethrown untouched (and becomes a 500).
 */
class RepositoryConstraintMappingTest {

  JdbcTemplate jdbc = mock(JdbcTemplate.class);

  @SuppressWarnings("unchecked")
  void photoInsertThrows(DataIntegrityViolationException e) {
    when(jdbc.queryForObject(anyString(), any(RowMapper.class), any(Object[].class))).thenThrow(e);
  }

  @Test
  void photoInsertMapsAlbumForeignKeyViolationTo404() {
    photoInsertThrows(PgErrors.albumFkViolation());
    PhotoRepository photos = new PhotoRepository(jdbc);
    assertThatThrownBy(
            () -> photos.insert(1001, 7, "photos/7/1001", 10, "image/png", PhotoStatus.PENDING))
        .isInstanceOf(AlbumNotFoundException.class);
  }

  @Test
  void photoInsertRethrowsUnrelatedIntegrityErrors() {
    DataIntegrityViolationException duplicate = PgErrors.duplicatePhotoId();
    photoInsertThrows(duplicate);
    PhotoRepository photos = new PhotoRepository(jdbc);
    assertThatThrownBy(
            () -> photos.insert(1001, 7, "photos/7/1001", 10, "image/png", PhotoStatus.PENDING))
        .isSameAs(duplicate);
  }

  AlbumRepository albumRepositoryWhoseFinalDeleteThrows(DataIntegrityViolationException e) {
    PlatformTransactionManager txManager = mock(PlatformTransactionManager.class);
    when(txManager.getTransaction(any())).thenReturn(mock(TransactionStatus.class));
    when(jdbc.queryForList(anyString(), eq(Long.class), anyLong())).thenReturn(List.of(7L));
    when(jdbc.queryForObject(anyString(), eq(Boolean.class), anyLong())).thenReturn(false);
    when(jdbc.update(eq("DELETE FROM photo WHERE album_id = ? AND status = 'FAILED'"), anyLong()))
        .thenReturn(0);
    when(jdbc.update(eq("DELETE FROM album WHERE id = ?"), anyLong())).thenThrow(e);
    return new AlbumRepository(jdbc, txManager);
  }

  @Test
  void albumDeleteMapsAlbumForeignKeyViolationTo409() {
    AlbumRepository albums = albumRepositoryWhoseFinalDeleteThrows(PgErrors.albumFkViolation());
    assertThatThrownBy(() -> albums.delete(7)).isInstanceOf(AlbumInUseException.class);
  }

  @Test
  void albumDeleteRethrowsUnrelatedIntegrityErrors() {
    DataIntegrityViolationException other = PgErrors.violation("23503", "some_other_fkey");
    AlbumRepository albums = albumRepositoryWhoseFinalDeleteThrows(other);
    assertThatThrownBy(() -> albums.delete(7)).isSameAs(other);
  }
}
