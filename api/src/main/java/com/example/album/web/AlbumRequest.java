package com.example.album.web;

import com.example.album.common.domain.AlbumFields;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/**
 * Body of {@code POST /albums} and {@code PUT /albums/{id}}. Limits match the DB columns. Fields
 * are nullable until Bean Validation has run.
 */
public record AlbumRequest(
    @NotBlank @Size(max = 200) String title,
    @NotBlank @Size(max = 200) String artist,
    @NotNull @Min(1800) @Max(2100) Integer year,
    @Nullable @Size(max = 2000) String description) {

  /** Converts a validated request; only call after Bean Validation has passed. */
  AlbumFields toFields() {
    if (title == null || artist == null || year == null) {
      throw new IllegalStateException("toFields() called on an unvalidated request");
    }
    return new AlbumFields(title, artist, year, description);
  }
}
