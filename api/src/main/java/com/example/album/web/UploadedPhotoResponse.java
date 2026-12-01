package com.example.album.web;

import java.net.URI;

/** Body of a 201 from {@code POST /albums/{id}/photos}. */
public record UploadedPhotoResponse(long photoId, URI url) {}
