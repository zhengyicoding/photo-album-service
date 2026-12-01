package com.example.album.common.domain;

import org.jspecify.annotations.Nullable;

/** The client-supplied fields of an album, used for both create and full update. */
public record AlbumFields(String title, String artist, int year, @Nullable String description) {}
