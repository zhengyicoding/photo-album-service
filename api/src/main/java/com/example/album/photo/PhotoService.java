package com.example.album.photo;

import com.example.album.common.domain.AlbumNotFoundException;
import com.example.album.common.domain.Photo;
import com.example.album.common.domain.PhotoKeys;
import com.example.album.common.domain.PhotoNotFoundException;
import com.example.album.common.domain.PhotoStatus;
import com.example.album.common.persistence.PhotoRepository;
import com.example.album.storage.S3PhotoStore;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataIntegrityViolationException;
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

  public PhotoService(PhotoRepository photos, S3PhotoStore store) {
    this.photos = photos;
    this.store = store;
  }

  public PhotoView upload(long albumId, MultipartFile image) {
    if (image.isEmpty()) {
      throw new EmptyImageException();
    }
    ImageType type =
        ImageType.detect(readHeader(image)).orElseThrow(UnsupportedImageException::new);

    long photoId =
        photos.reserveIdForAlbum(albumId).orElseThrow(() -> new AlbumNotFoundException(albumId));
    String stagingKey = PhotoKeys.staging(photoId);
    String finalKey = PhotoKeys.photo(albumId, photoId);

    try (InputStream in = image.getInputStream()) {
      store.put(stagingKey, in, image.getSize(), type.mimeType());
    } catch (IOException e) {
      throw new UncheckedIOException("Could not read uploaded image", e);
    }

    try {
      photos.insert(
          photoId, albumId, finalKey, image.getSize(), type.mimeType(), PhotoStatus.PENDING);
    } catch (DataIntegrityViolationException e) {
      throw new AlbumNotFoundException(albumId); // album deleted mid-upload; no row was written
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
