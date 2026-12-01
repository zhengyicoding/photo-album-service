package com.example.album.common.domain;

import java.time.Instant;

/** A stored photo's metadata. The bytes live in S3 at {@code s3Key}. */
public record Photo(
    long id,
    long albumId,
    String s3Key,
    long sizeBytes,
    String contentType,
    PhotoStatus status,
    Instant createdAt,
    Instant updatedAt) {}
