package com.example.album.photo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.example.album.common.domain.AlbumNotFoundException;
import com.example.album.common.domain.Photo;
import com.example.album.common.domain.PhotoStatus;
import com.example.album.common.persistence.PhotoRepository;
import com.example.album.ids.Ids;
import com.example.album.storage.S3PhotoStore;
import com.example.album.storage.StorageUnavailableException;
import java.io.InputStream;
import java.net.URI;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.mock.web.MockMultipartFile;

/** Ordering of the sync upload and the "request never compensates" rule. */
class PhotoServiceTest {

  static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 1, 2, 3, 4};
  static final MockMultipartFile IMAGE = new MockMultipartFile("image", "a.png", "image/png", PNG);
  static final Photo COMPLETED =
      new Photo(
          1001,
          7,
          "photos/7/1001",
          PNG.length,
          "image/png",
          PhotoStatus.COMPLETED,
          Instant.EPOCH,
          Instant.EPOCH);

  PhotoRepository photos;
  S3PhotoStore store;
  Ids ids;
  PhotoService service;

  @BeforeEach
  void setUp() {
    photos = mock(PhotoRepository.class);
    store = mock(S3PhotoStore.class);
    ids = mock(Ids.class); // identity unless a test says otherwise
    service = new PhotoService(photos, store, ids);
    when(photos.reserveIdForAlbum(7)).thenReturn(Optional.of(1001L));
    when(photos.markCompleted(1001)).thenReturn(Optional.of(COMPLETED));
    when(store.presignGet("photos/7/1001")).thenReturn(URI.create("http://s3/photos/7/1001"));
  }

  @Test
  void stagesThenInsertsPendingThenCopiesThenCompletesThenCleansStaging() {
    var view = service.upload(7, IMAGE);
    assertThat(view.photo()).isEqualTo(COMPLETED);

    InOrder order = inOrder(photos, store);
    order.verify(photos).reserveIdForAlbum(7);
    order
        .verify(store)
        .put(eq("staging/1001"), any(InputStream.class), eq((long) PNG.length), eq("image/png"));
    order
        .verify(photos)
        .insert(1001, 7, "photos/7/1001", PNG.length, "image/png", PhotoStatus.PENDING);
    order.verify(store).copy("staging/1001", "photos/7/1001");
    order.verify(photos).markCompleted(1001);
    order.verify(store).deleteQuietly("staging/1001");
  }

  @Test
  void copyFailureDoesNotCompensate() {
    doThrow(new StorageUnavailableException("down", new RuntimeException()))
        .when(store)
        .copy(anyString(), anyString());
    assertThatThrownBy(() -> service.upload(7, IMAGE))
        .isInstanceOf(StorageUnavailableException.class);
    verify(photos, never()).markCompleted(anyLong());
    verify(store, never()).delete(anyString());
    verify(store, never()).deleteQuietly(anyString());
  }

  @Test
  void completedUpdateFailureDoesNotCompensate() {
    when(photos.markCompleted(1001)).thenThrow(new QueryTimeoutException("slow"));
    assertThatThrownBy(() -> service.upload(7, IMAGE)).isInstanceOf(QueryTimeoutException.class);
    verify(store, never()).delete(anyString());
    verify(store, never()).deleteQuietly(anyString());
  }

  @Test
  void losingTheRaceToTheSweeperIsUploadExpired() {
    when(photos.markCompleted(1001)).thenReturn(Optional.empty());
    assertThatThrownBy(() -> service.upload(7, IMAGE)).isInstanceOf(UploadExpiredException.class);
    verify(store, never()).deleteQuietly(anyString());
  }

  @Test
  void albumDeletedMidUploadIs404AndNothingIsCopied() {
    // The repository maps the photo_album_id_fkey violation to AlbumNotFoundException.
    when(photos.insert(anyLong(), anyLong(), anyString(), anyLong(), anyString(), any()))
        .thenThrow(new AlbumNotFoundException(7));
    assertThatThrownBy(() -> service.upload(7, IMAGE)).isInstanceOf(AlbumNotFoundException.class);
    verify(store, never()).copy(anyString(), anyString());
  }

  @Test
  void unrelatedIntegrityErrorOnInsertSurfaces() {
    DataIntegrityViolationException duplicate = new DataIntegrityViolationException("photo_pkey");
    when(photos.insert(anyLong(), anyLong(), anyString(), anyLong(), anyString(), any()))
        .thenThrow(duplicate);
    assertThatThrownBy(() -> service.upload(7, IMAGE)).isSameAs(duplicate);
    verify(store, never()).copy(anyString(), anyString());
  }

  @Test
  void unknownAlbumNeverTouchesS3() {
    when(photos.reserveIdForAlbum(8)).thenReturn(Optional.empty());
    assertThatThrownBy(() -> service.upload(8, IMAGE)).isInstanceOf(AlbumNotFoundException.class);
    verifyNoMoreInteractions(store);
  }

  @Test
  void identityUnknownAlbumLeavesStagingForTheLifecycleRuleWhenDeletedMidUpload() {
    when(photos.insert(anyLong(), anyLong(), anyString(), anyLong(), anyString(), any()))
        .thenThrow(new AlbumNotFoundException(7));
    assertThatThrownBy(() -> service.upload(7, IMAGE)).isInstanceOf(AlbumNotFoundException.class);
    verify(store, never()).deleteQuietly(anyString()); // baseline behavior, unchanged
  }

  // ---- ids.mode=hilo: no reserve round trip; the INSERT's foreign key is the album check

  void hilo() {
    when(ids.hilo()).thenReturn(true);
    when(ids.nextPhotoId()).thenReturn(1001L);
  }

  @Test
  void hiloSkipsTheReserveRoundTrip() {
    hilo();
    var view = service.upload(7, IMAGE);
    assertThat(view.photo()).isEqualTo(COMPLETED);
    verify(photos, never()).reserveIdForAlbum(anyLong());
    InOrder order = inOrder(photos, store);
    order
        .verify(store)
        .put(eq("staging/1001"), any(InputStream.class), eq((long) PNG.length), eq("image/png"));
    order
        .verify(photos)
        .insert(1001, 7, "photos/7/1001", PNG.length, "image/png", PhotoStatus.PENDING);
    order.verify(store).copy("staging/1001", "photos/7/1001");
    order.verify(photos).markCompleted(1001);
    order.verify(store).deleteQuietly("staging/1001");
  }

  @Test
  void hiloUnknownAlbumIs404AfterStagingAndDeletesTheStagingObject() {
    hilo();
    when(photos.insert(anyLong(), eq(8L), anyString(), anyLong(), anyString(), any()))
        .thenThrow(new AlbumNotFoundException(8));
    assertThatThrownBy(() -> service.upload(8, IMAGE)).isInstanceOf(AlbumNotFoundException.class);
    verify(store).put(eq("staging/1001"), any(InputStream.class), anyLong(), anyString());
    verify(store).deleteQuietly("staging/1001");
    verify(store, never()).copy(anyString(), anyString());
    verify(photos, never()).markCompleted(anyLong());
  }
}
