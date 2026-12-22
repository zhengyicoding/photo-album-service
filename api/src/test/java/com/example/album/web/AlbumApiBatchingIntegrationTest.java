package com.example.album.web;

import org.springframework.test.context.TestPropertySource;

/** Every {@link AlbumApiIntegrationTest} case again with hilo ids and batched INSERTs. */
@TestPropertySource(properties = {"album.ids.mode=hilo", "album.insert.batching=on"})
class AlbumApiBatchingIntegrationTest extends AlbumApiIntegrationTest {}
