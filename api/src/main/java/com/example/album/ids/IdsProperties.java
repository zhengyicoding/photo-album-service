package com.example.album.ids;

import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * {@code album.ids.mode} ({@code IDS_MODE}): how new album and photo ids are assigned (SPEC §4.3).
 *
 * @param mode {@code identity} (default, the baseline): the column default calls {@code nextval}
 *     per row; {@code hilo}: ids come from per-replica blocks of {@link
 *     com.example.album.common.persistence.HiLoIdAllocator}
 */
@Validated
@ConfigurationProperties("album.ids")
public record IdsProperties(@NotNull @DefaultValue("identity") Mode mode) {

  public enum Mode {
    IDENTITY,
    HILO
  }
}
