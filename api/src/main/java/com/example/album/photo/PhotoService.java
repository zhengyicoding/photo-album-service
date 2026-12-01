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
 * Synchronous photo upload (M3): S3 first, then the metadata row, so a row never points at a
 * missing object. If the insert fails, the object is deleted (best effort).
 *
 * <p>Round trips per upload: 1 DB (reserve id + album check) + 1 S3 put + 1 DB insert.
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
    String key = PhotoKeys.photo(albumId, photoId);

    try (InputStream in = image.getInputStream()) {
      store.put(key, in, image.getSize(), type.mimeType());
    } catch (IOException e) {
      throw new UncheckedIOException("Could not read uploaded image", e);
    }

    Photo photo;
    try {
      photo =
          photos.insert(
              photoId, albumId, key, image.getSize(), type.mimeType(), PhotoStatus.COMPLETED);
    } catch (RuntimeException e) {
      store.deleteQuietly(key);
      if (e instanceof DataIntegrityViolationException) {
        throw new AlbumNotFoundException(albumId); // album deleted mid-upload
      }
      throw e;
    }
    return new PhotoView(photo, store.presignGet(key));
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
