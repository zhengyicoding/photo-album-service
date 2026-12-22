package com.example.album.photo;

import com.example.album.common.domain.AlbumNotFoundException;
import com.example.album.common.domain.Photo;
import com.example.album.common.domain.PhotoKeys;
import com.example.album.common.domain.PhotoNotFoundException;
import com.example.album.common.domain.PhotoStatus;
import com.example.album.common.persistence.PhotoRepository;
import com.example.album.common.persistence.PhotoRepository.NewPhoto;
import com.example.album.ids.Ids;
import com.example.album.insert.Inserts;
import com.example.album.storage.S3PhotoStore;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * Synchronous photo upload. A final-key object can only exist alongside a row, and every final-key
 * object ends up with a COMPLETED row:
 *
 * <ol>
 *   <li>reserve the id and check the album (DB)
 *   <li>PUT {@code staging/<photoId>} (S3)
 *   <li>INSERT the row as PENDING (DB)
 *   <li>CopyObject staging → {@code photos/<albumId>/<photoId>} (S3)
 *   <li>PENDING → COMPLETED, conditional (DB); 201 only after this commits
 *   <li>delete the staging object, best effort (S3)
 * </ol>
 *
 * <p>Under {@code ids.mode=hilo} step 1 is an in-memory id from {@link Ids} with no album check;
 * the INSERT's foreign key is the check (2 DB round trips instead of 3). An upload to an unknown
 * album then pays the staging PUT before its 404, and its staging object is deleted best effort.
 * With {@code insert.batching=on} the INSERT of step 3 shares a batch with concurrent uploads
 * ({@link Inserts}); it still returns only after the row has committed.
 *
 * <p>The request never compensates: once the row exists, a failed call has an unknown outcome (a
 * timed-out copy may still land; a timed-out UPDATE may have committed). PENDING rows are resolved
 * only by {@link PendingUploadSweeper}. See docs/ARCHITECTURE.md "Sync upload ordering".
 */
@Service
public class PhotoService {

  /** A photo plus its presigned URL (null until the photo is COMPLETED). */
  public record PhotoView(Photo photo, @Nullable URI url) {}

  private final PhotoRepository photos;
  private final S3PhotoStore store;
  private final Ids ids;
  private final Inserts inserts;

  public PhotoService(PhotoRepository photos, S3PhotoStore store, Ids ids, Inserts inserts) {
    this.photos = photos;
    this.store = store;
    this.ids = ids;
    this.inserts = inserts;
  }

  public PhotoView upload(long albumId, MultipartFile image) {
    if (image.isEmpty()) {
      throw new EmptyImageException();
    }
    ImageType type =
        ImageType.detect(readHeader(image)).orElseThrow(UnsupportedImageException::new);

    boolean hilo = ids.hilo();
    long photoId =
        hilo
            ? ids.nextPhotoId()
            : photos
                .reserveIdForAlbum(albumId)
                .orElseThrow(() -> new AlbumNotFoundException(albumId));
    String stagingKey = PhotoKeys.staging(photoId);
    String finalKey = PhotoKeys.photo(albumId, photoId);

    try (InputStream in = image.getInputStream()) {
      store.put(stagingKey, in, image.getSize(), type.mimeType());
    } catch (IOException e) {
      throw new UncheckedIOException("Could not read uploaded image", e);
    }

    // Throws AlbumNotFoundException (404) if there is no such album: under identity, one deleted
    // since the check above (the staging object is then left for the lifecycle rule); under hilo,
    // this is the album check, and the staging object is deleted best effort.
    try {
      inserts.photo(
          new NewPhoto(
              photoId, albumId, finalKey, image.getSize(), type.mimeType(), PhotoStatus.PENDING));
    } catch (AlbumNotFoundException e) {
      if (hilo) {
        store.deleteQuietly(stagingKey);
      }
      throw e;
    }

    store.copy(stagingKey, finalKey);
    Photo photo =
        photos.markCompleted(photoId).orElseThrow(() -> new UploadExpiredException(photoId));
    store.deleteQuietly(stagingKey);
    return new PhotoView(photo, store.presignGet(finalKey));
  }

  public PhotoView get(long albumId, long photoId) {
    Photo photo =
        photos
            .find(albumId, photoId)
            .orElseThrow(() -> new PhotoNotFoundException(albumId, photoId));
    URI url = photo.status() == PhotoStatus.COMPLETED ? store.presignGet(photo.s3Key()) : null;
    return new PhotoView(photo, url);
  }

  private static byte[] readHeader(MultipartFile image) {
    try (InputStream in = image.getInputStream()) {
      return in.readNBytes(ImageType.HEADER_LENGTH);
    } catch (IOException e) {
      throw new UncheckedIOException("Could not read uploaded image", e);
    }
  }
}
