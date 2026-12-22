package com.example.album.insert;

import com.example.album.common.domain.AlbumFields;
import com.example.album.common.persistence.AlbumRepository;
import com.example.album.common.persistence.AlbumRepository.NewAlbum;
import com.example.album.common.persistence.BatchingInserter;
import com.example.album.common.persistence.PhotoRepository;
import com.example.album.common.persistence.PhotoRepository.NewPhoto;
import com.example.album.ids.Ids;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.MeterRegistry;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Where new album and photo rows go, per {@code ids.mode} and {@code insert.batching}:
 *
 * <ul>
 *   <li>identity: one INSERT, the column default assigns the id
 *   <li>hilo: one INSERT with an id from {@link Ids}
 *   <li>hilo + batching: the INSERT joins a {@link BatchingInserter} batch; returns once that batch
 *       has committed
 * </ul>
 *
 * <p>Batching requires hilo: a batch returns no rows, so each row's id must be known before it is
 * written. The app refuses to start with {@code batching=on} under {@code identity}.
 */
@Component
@EnableConfigurationProperties(InsertProperties.class)
public class Inserts implements DisposableBean {

  private final Ids ids;
  private final AlbumRepository albums;
  private final PhotoRepository photos;
  private final @Nullable BatchingInserter<NewAlbum> albumBatches;
  private final @Nullable BatchingInserter<NewPhoto> photoBatches;

  public Inserts(
      InsertProperties properties,
      Ids ids,
      AlbumRepository albums,
      PhotoRepository photos,
      JdbcTemplate jdbc,
      MeterRegistry meters) {
    this.ids = ids;
    this.albums = albums;
    this.photos = photos;
    if (properties.batching() == InsertProperties.Batching.ON) {
      if (!ids.hilo()) {
        throw new IllegalStateException(
            "album.insert.batching=on requires album.ids.mode=hilo: a batch returns no rows, so"
                + " ids must be allocated before the INSERT");
      }
      BatchingInserter.Settings settings =
          new BatchingInserter.Settings(
              properties.maxBatch(),
              properties.maxDelay(),
              properties.queueCapacity(),
              properties.maxInFlight(),
              properties.waitTimeout());
      this.albumBatches =
          new BatchingInserter<>(
              "album",
              jdbc,
              AlbumRepository.INSERT_WITH_ID_SQL,
              AlbumRepository.INSERT_BINDER,
              settings,
              listener("album", meters));
      this.photoBatches =
          new BatchingInserter<>(
              "photo",
              jdbc,
              PhotoRepository.INSERT_SQL,
              PhotoRepository.INSERT_BINDER,
              settings,
              listener("photo", meters));
    } else {
      this.albumBatches = null;
      this.photoBatches = null;
    }
  }

  /** True if INSERTs are micro-batched. */
  public boolean batching() {
    return photoBatches != null;
  }

  /**
   * Inserts an album and returns its id once the row has committed.
   *
   * @throws org.springframework.dao.DataAccessException if it could not be written
   */
  public long album(AlbumFields fields) {
    if (!ids.hilo()) {
      return albums.insert(fields).id();
    }
    long id = ids.nextAlbumId();
    if (albumBatches != null) {
      albumBatches.insert(new NewAlbum(id, fields));
      return id;
    }
    return albums.insert(id, fields).id();
  }

  /**
   * Inserts a photo row and returns once it has committed.
   *
   * @throws com.example.album.common.domain.AlbumNotFoundException if there is no such album
   */
  public void photo(NewPhoto row) {
    if (photoBatches == null) {
      photos.insert(
          row.id(), row.albumId(), row.s3Key(), row.sizeBytes(), row.contentType(), row.status());
      return;
    }
    try {
      photoBatches.insert(row);
    } catch (DataIntegrityViolationException e) {
      throw PhotoRepository.albumNotFound(e, row.albumId());
    }
  }

  private static BatchingInserter.Listener listener(String table, MeterRegistry meters) {
    DistributionSummary size =
        DistributionSummary.builder("album.insert.batch.size")
            .description("Rows per INSERT batch (insert.batching=on)")
            .baseUnit("rows")
            .tag("table", table)
            .register(meters);
    Counter fallback =
        Counter.builder("album.insert.batch.fallback")
            .description("Rows retried one by one after their batch hit an integrity error")
            .tag("table", table)
            .register(meters);
    Counter rejected =
        Counter.builder("album.insert.batch.rejected")
            .description("Rows rejected with 503 because the batch queue was full")
            .tag("table", table)
            .register(meters);
    return new BatchingInserter.Listener() {
      @Override
      public void batch(int rows) {
        size.record(rows);
      }

      @Override
      public void fallback(int rows) {
        fallback.increment(rows);
      }

      @Override
      public void rejected() {
        rejected.increment();
      }
    };
  }

  /** Writes every queued row; runs after the web server has drained in-flight requests. */
  @Override
  public void destroy() {
    if (albumBatches != null) {
      albumBatches.close();
    }
    if (photoBatches != null) {
      photoBatches.close();
    }
  }
}
