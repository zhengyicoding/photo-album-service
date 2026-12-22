package com.example.album.web;

import static com.example.album.TestHttp.png;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.album.TestHttp.Response;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

/**
 * Every {@link PhotoApiHiloIntegrationTest} case again with batched INSERTs, plus concurrent
 * uploads that share batches. The delay is raised from 5 ms so that concurrent requests reliably
 * land in one batch.
 */
@TestPropertySource(
    properties = {"album.ids.mode=hilo", "album.insert.batching=on", "album.insert.max-delay=50ms"})
class PhotoApiBatchingIntegrationTest extends PhotoApiHiloIntegrationTest {

  @Test
  void anUnknownAlbumInASharedBatchFailsOnlyItsOwnUpload() throws Exception {
    int uploads = 12;
    ExecutorService pool = Executors.newFixedThreadPool(uploads);
    CountDownLatch go = new CountDownLatch(1);
    List<Future<Response>> results = new ArrayList<>();
    for (int i = 0; i < uploads; i++) {
      long album = i % 4 == 0 ? 987654321 : albumId; // 3 of 12 go to an album that doesn't exist
      long seed = 100L + i;
      results.add(
          pool.submit(
              () -> {
                go.await();
                return upload(album, png(100, seed), "image/png");
              }));
    }
    go.countDown();
    for (int i = 0; i < uploads; i++) {
      Response r = results.get(i).get(60, TimeUnit.SECONDS);
      assertThat(r.status()).as(r.body()).isEqualTo(i % 4 == 0 ? 404 : 201);
    }
    pool.shutdown();
    assertThat(photoRows()).isEqualTo(9);
    Long completed =
        jdbc.queryForObject("SELECT count(*) FROM photo WHERE status = 'COMPLETED'", Long.class);
    assertThat(completed).isEqualTo(9);

    // The batches were recorded, and some photo batch carried more than one row.
    List<Number> max =
        http.get("/actuator/metrics/album.insert.batch.size?tag=table:photo")
            .json("$.measurements[?(@.statistic=='MAX')].value");
    assertThat(max).singleElement().satisfies(m -> assertThat(m.doubleValue()).isGreaterThan(1));
    assertThat(http.get("/actuator/metrics/album.db.statements?tag=batch:true").status())
        .isEqualTo(200);
  }
}
