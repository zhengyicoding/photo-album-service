package com.example.album.common.domain;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** A stored album. */
public record Album(
    long id,
    String title,
    String artist,
    int year,
    @Nullable String description,
    Instant createdAt) {}
