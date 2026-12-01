package com.example.album.common.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

class ConstraintViolationsTest {

  @Test
  void matchesOnlyTheNamedForeignKey() {
    assertThat(
            ConstraintViolations.isForeignKeyViolation(
                PgErrors.albumFkViolation(), ConstraintViolations.PHOTO_ALBUM_FK))
        .isTrue();
    assertThat(
            ConstraintViolations.isForeignKeyViolation(
                PgErrors.violation("23503", "some_other_fkey"),
                ConstraintViolations.PHOTO_ALBUM_FK))
        .isFalse();
  }

  @Test
  void otherIntegrityErrorsDoNotMatch() {
    assertThat(
            ConstraintViolations.isForeignKeyViolation(
                PgErrors.duplicatePhotoId(), ConstraintViolations.PHOTO_ALBUM_FK))
        .isFalse();
    assertThat(
            ConstraintViolations.isForeignKeyViolation(
                PgErrors.violation("23514", ConstraintViolations.PHOTO_ALBUM_FK), // CHECK
                ConstraintViolations.PHOTO_ALBUM_FK))
        .isFalse();
    assertThat(
            ConstraintViolations.isForeignKeyViolation(
                new DataIntegrityViolationException("no driver cause"),
                ConstraintViolations.PHOTO_ALBUM_FK))
        .isFalse();
  }
}
