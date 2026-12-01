package com.example.album.web;

import com.example.album.common.domain.Album;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** JSON representation of an album. */
public record AlbumResponse(
    long albumId,
    String title,
    String artist,
    int year,
    @Nullable String description,
    Instant createdAt) {

  static AlbumResponse from(Album album) {
    return new AlbumResponse(
        album.id(),
        album.title(),
        album.artist(),
        album.year(),
        album.description(),
        album.createdAt());
  }
}
