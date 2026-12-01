package com.example.album.photo;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.album.common.domain.AlbumNotFoundException;
import com.example.album.common.domain.PhotoStatus;
import com.example.album.common.persistence.PhotoRepository;
import com.example.album.storage.S3PhotoStore;
import com.example.album.storage.StorageUnavailableException;
import java.io.InputStream;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.mock.web.MockMultipartFile;

/** Failure ordering of the sync upload: S3 first, row second, undo S3 if the row fails. */
class PhotoServiceTest {

  static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 1, 2, 3, 4};
  static final MockMultipartFile IMAGE = new MockMultipartFile("image", "a.png", "image/png", PNG);

  PhotoRepository photos;
  S3PhotoStore store;
  PhotoService service;

  @BeforeEach
  void setUp() {
    photos = mock(PhotoRepository.class);
    store = mock(S3PhotoStore.class);
    service = new PhotoService(photos, store);
    when(photos.reserveIdForAlbum(7)).thenReturn(Optional.of(1001L));
  }

  @Test
  void deletesObjectWhenInsertFails() {
    when(photos.insert(anyLong(), anyLong(), anyString(), anyLong(), anyString(), any()))
        .thenThrow(new QueryTimeoutException("slow"));
    assertThatThrownBy(() -> service.upload(7, IMAGE)).isInstanceOf(QueryTimeoutException.class);
    verify(store).deleteQuietly("photos/7/1001");
  }

  @Test
  void albumDeletedMidUploadIs404AndObjectIsDeleted() {
    when(photos.insert(anyLong(), anyLong(), anyString(), anyLong(), anyString(), any()))
        .thenThrow(new DataIntegrityViolationException("fk"));
    assertThatThrownBy(() -> service.upload(7, IMAGE)).isInstanceOf(AlbumNotFoundException.class);
    verify(store).deleteQuietly("photos/7/1001");
  }

  @Test
  void noRowIsWrittenWhenS3Fails() {
    org.mockito.Mockito.doThrow(new StorageUnavailableException("down", new RuntimeException()))
        .when(store)
        .put(anyString(), any(InputStream.class), anyLong(), anyString());
    assertThatThrownBy(() -> service.upload(7, IMAGE))
        .isInstanceOf(StorageUnavailableException.class);
    verify(photos, never())
        .insert(anyLong(), anyLong(), anyString(), anyLong(), anyString(), any(PhotoStatus.class));
  }

  @Test
  void unknownAlbumNeverTouchesS3() {
    when(photos.reserveIdForAlbum(8)).thenReturn(Optional.empty());
    assertThatThrownBy(() -> service.upload(8, IMAGE)).isInstanceOf(AlbumNotFoundException.class);
    verify(store, never()).put(anyString(), any(InputStream.class), anyLong(), anyString());
  }
}
