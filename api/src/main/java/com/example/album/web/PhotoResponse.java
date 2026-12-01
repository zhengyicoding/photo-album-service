package com.example.album.web;

import com.example.album.common.domain.Photo;
import com.example.album.common.domain.PhotoStatus;
import com.example.album.photo.PhotoService.PhotoView;
import java.net.URI;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** Photo metadata; {@code url} is a presigned GET URL, present only once the photo is COMPLETED. */
public record PhotoResponse(
    long photoId,
    long albumId,
    PhotoStatus status,
    String contentType,
    long sizeBytes,
    Instant createdAt,
    Instant updatedAt,
    @Nullable URI url) {

  static PhotoResponse from(PhotoView view) {
    Photo p = view.photo();
    return new PhotoResponse(
        p.id(),
        p.albumId(),
        p.status(),
        p.contentType(),
        p.sizeBytes(),
        p.createdAt(),
        p.updatedAt(),
        view.url());
  }
}
