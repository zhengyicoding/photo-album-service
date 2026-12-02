package com.example.album.ids;

import com.example.album.common.persistence.HiLoIdAllocator;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Id assignment per {@link IdsProperties}. Under {@code hilo}, one allocator per sequence; each is
 * created on first use (so the app starts, and reports not-ready, without a database) and fetches
 * its first block lazily.
 */
@Component
@EnableConfigurationProperties(IdsProperties.class)
public class Ids implements DisposableBean {

  private final IdsProperties.Mode mode;
  private final JdbcTemplate jdbc;
  private volatile HiLoIdAllocator albums;
  private volatile HiLoIdAllocator photos;

  public Ids(IdsProperties properties, JdbcTemplate jdbc) {
    this.mode = properties.mode();
    this.jdbc = jdbc;
  }

  /**
   * True if ids are allocated in the app ({@code hilo}); false if the column default assigns them.
   */
  public boolean hilo() {
    return mode == IdsProperties.Mode.HILO;
  }

  public long nextAlbumId() {
    HiLoIdAllocator a = albums;
    if (a == null) {
      a = albumAllocator();
    }
    return a.next();
  }

  public long nextPhotoId() {
    HiLoIdAllocator a = photos;
    if (a == null) {
      a = photoAllocator();
    }
    return a.next();
  }

  private synchronized HiLoIdAllocator albumAllocator() {
    requireHilo();
    if (albums == null) {
      albums = HiLoIdAllocator.forSequence(jdbc, "album_id_seq");
    }
    return albums;
  }

  private synchronized HiLoIdAllocator photoAllocator() {
    requireHilo();
    if (photos == null) {
      photos = HiLoIdAllocator.forSequence(jdbc, "photo_id_seq");
    }
    return photos;
  }

  private void requireHilo() {
    if (!hilo()) {
      throw new IllegalStateException("ids.mode=" + mode + ": ids come from the column default");
    }
  }

  @Override
  public synchronized void destroy() {
    if (albums != null) {
      albums.close();
    }
    if (photos != null) {
      photos.close();
    }
  }
}
