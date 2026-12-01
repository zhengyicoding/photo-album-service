package com.example.album.web;

import static com.example.album.TestHttp.assertProblem;
import static com.example.album.TestHttp.png;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doAnswer;

import com.example.album.TestHttp;
import com.example.album.TestHttp.Response;
import com.example.album.TestInfrastructure;
import com.example.album.common.persistence.AlbumRepository;
import com.example.album.common.persistence.PhotoRepository;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Object;

/**
 * Album delete vs. photo upload races, forced at the database level. Spies hold a transaction open
 * on a latch, and the test waits until Postgres reports the other request blocked on a lock ({@code
 * pg_stat_activity.wait_event_type = 'Lock'}). Nothing depends on timing luck.
 *
 * <p>The mechanism under test: the upload's photo INSERT checks its foreign key with {@code SELECT
 * ... FROM album ... FOR KEY SHARE} and holds that lock until it commits; the delete starts with
 * {@code SELECT ... FROM album ... FOR UPDATE}. The two conflict, so whichever locks the album row
 * first makes the other wait. Neither ordering may produce a 500.
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "album.photos.sweeper.enabled=false")
@Import(TestInfrastructure.class)
class AlbumDeleteUploadRaceIntegrationTest {

  private static final Duration LOCK_WAIT_TIMEOUT = Duration.ofSeconds(15);

  @LocalServerPort int port;

  @Autowired JdbcTemplate jdbc;

  @Autowired PlatformTransactionManager txManager;

  @MockitoSpyBean PhotoRepository photoRepository;

  @MockitoSpyBean AlbumRepository albumRepository;

  @MockitoSpyBean S3Client s3;

  TestHttp http;
  long albumId;
  ExecutorService pool;

  @BeforeEach
  void setUp() {
    http = new TestHttp(port);
    jdbc.execute("TRUNCATE photo, album");
    for (S3Object o : s3.listObjectsV2(b -> b.bucket(TestInfrastructure.BUCKET)).contents()) {
      s3.deleteObject(b -> b.bucket(TestInfrastructure.BUCKET).key(o.key()));
    }
    albumId =
        http.postJson("/albums", "{\"title\":\"T\",\"artist\":\"A\",\"year\":2000}")
            .jsonLong("$.albumId");
    pool = Executors.newFixedThreadPool(2);
  }

  @AfterEach
  void tearDown() {
    pool.shutdownNow();
  }

  /**
   * The usual invariant, checked after every race: objects at final keys are exactly the COMPLETED
   * rows' keys, nothing is left in flight, and no photo row points at a missing album.
   */
  @AfterEach
  void assertConsistent() {
    java.util.Set<String> objects = new java.util.HashSet<>();
    for (S3Object o :
        s3.listObjectsV2(b -> b.bucket(TestInfrastructure.BUCKET).prefix("photos/")).contents()) {
      objects.add(o.key());
    }
    assertThat(objects)
        .as("final-key objects vs COMPLETED rows")
        .isEqualTo(
            new java.util.HashSet<>(
                jdbc.queryForList(
                    "SELECT s3_key FROM photo WHERE status = 'COMPLETED'", String.class)));
    assertThat(jdbc.queryForList("SELECT status FROM photo", String.class))
        .doesNotContain("PENDING", "EXPIRING");
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM photo p LEFT JOIN album a ON a.id = p.album_id"
                    + " WHERE a.id IS NULL",
                Long.class))
        .as("photo rows pointing at a missing album")
        .isZero();
  }

  Future<Response> uploadAsync() {
    return pool.submit(() -> http.upload(albumId, png(2_000, 7), "image/png"));
  }

  Future<Response> deleteAlbumAsync() {
    return pool.submit(() -> http.send(HttpMethod.DELETE, "/albums/" + albumId, null, null));
  }

  /** Blocks until some backend is waiting on a lock while running SQL that starts with prefix. */
  void awaitLockWait(String sqlPrefix) throws InterruptedException {
    long deadline = System.nanoTime() + LOCK_WAIT_TIMEOUT.toNanos();
    while (System.nanoTime() < deadline) {
      Integer waiting =
          jdbc.queryForObject(
              "SELECT count(*) FROM pg_stat_activity WHERE wait_event_type = 'Lock'"
                  + " AND datname = current_database() AND query LIKE ?",
              Integer.class,
              sqlPrefix + "%");
      if (waiting != null && waiting > 0) {
        return;
      }
      Thread.sleep(20);
    }
    throw new AssertionError("No backend blocked on a lock running: " + sqlPrefix);
  }

  static void await(CountDownLatch latch) throws InterruptedException {
    assertThat(latch.await(LOCK_WAIT_TIMEOUT.toSeconds(), TimeUnit.SECONDS))
        .as("latch reached")
        .isTrue();
  }

  List<String> photoStatuses() {
    return jdbc.queryForList(
        "SELECT status FROM photo WHERE album_id = ? ORDER BY id", String.class, albumId);
  }

  boolean albumExists() {
    return Boolean.TRUE.equals(
        jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM album WHERE id = ?)", Boolean.class, albumId));
  }

  int objectsUnder(String prefix) {
    return s3.listObjectsV2(b -> b.bucket(TestInfrastructure.BUCKET).prefix(prefix)).keyCount();
  }

  /**
   * (a) The upload's PENDING INSERT has run (holding FOR KEY SHARE on the album row) but has not
   * committed. The delete blocks at its FOR UPDATE, then, once the insert commits, sees the PENDING
   * row and returns 409. The upload completes normally.
   */
  @Test
  void deleteWhileUploadInsertIsUncommittedReturns409() throws Exception {
    CountDownLatch inserted = new CountDownLatch(1);
    CountDownLatch commit = new CountDownLatch(1);
    TransactionTemplate tx = new TransactionTemplate(txManager);
    doAnswer(
            inv ->
                tx.execute(
                    status -> {
                      try {
                        Object row = inv.callRealMethod(); // FK check takes FOR KEY SHARE
                        inserted.countDown();
                        await(commit); // hold the insert uncommitted
                        return row;
                      } catch (Throwable t) {
                        throw new IllegalStateException(t);
                      }
                    }))
        .when(photoRepository)
        .insert(anyLong(), anyLong(), anyString(), anyLong(), anyString(), any());

    Future<Response> upload = uploadAsync();
    await(inserted);

    Future<Response> delete = deleteAlbumAsync();
    awaitLockWait("SELECT id FROM album WHERE id = $1 FOR UPDATE");
    assertThat(delete.isDone()).as("delete is blocked behind the uncommitted insert").isFalse();

    commit.countDown();

    Response deleted = delete.get(LOCK_WAIT_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
    assertProblem(deleted, 409, "ALBUM_HAS_PHOTOS");
    Response uploaded = upload.get(LOCK_WAIT_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
    assertThat(uploaded.status()).as(uploaded.body()).isEqualTo(201);

    assertThat(albumExists()).isTrue();
    assertThat(photoStatuses()).containsExactly("COMPLETED");
    assertThat(objectsUnder("photos/")).isEqualTo(1);
  }

  /** (a, rollback variant) If the blocking insert rolls back instead, the delete proceeds: 204. */
  @Test
  void deleteWhileUploadInsertRollsBackReturns204() throws Exception {
    CountDownLatch inserted = new CountDownLatch(1);
    CountDownLatch abort = new CountDownLatch(1);
    TransactionTemplate tx = new TransactionTemplate(txManager);
    doAnswer(
            inv ->
                tx.execute(
                    status -> {
                      try {
                        inv.callRealMethod();
                        inserted.countDown();
                        await(abort);
                      } catch (Throwable t) {
                        throw new IllegalStateException(t);
                      }
                      status.setRollbackOnly(); // the upload "crashes" before committing
                      throw new org.springframework.dao.DataAccessResourceFailureException(
                          "injected: connection lost before commit");
                    }))
        .when(photoRepository)
        .insert(anyLong(), anyLong(), anyString(), anyLong(), anyString(), any());

    Future<Response> upload = uploadAsync();
    await(inserted);
    Future<Response> delete = deleteAlbumAsync();
    awaitLockWait("SELECT id FROM album WHERE id = $1 FOR UPDATE");
    abort.countDown();

    assertThat(delete.get(LOCK_WAIT_TIMEOUT.toSeconds(), TimeUnit.SECONDS).status()).isEqualTo(204);
    assertProblem(
        upload.get(LOCK_WAIT_TIMEOUT.toSeconds(), TimeUnit.SECONDS), 503, "DATABASE_UNAVAILABLE");
    assertThat(albumExists()).isFalse();
    assertThat(photoStatuses()).isEmpty();
    assertThat(objectsUnder("photos/")).isZero();
  }

  /**
   * (b) The album is deleted (and committed) after the upload's album check but before its INSERT.
   * The INSERT's FK check fails; the upload returns 404 and writes no row.
   */
  @Test
  void albumDeletedBetweenUploadCheckAndInsertReturns404() throws Exception {
    doAnswer(
            inv -> {
              // Runs after reserveIdForAlbum (album check passed), before the INSERT.
              Response d = http.send(HttpMethod.DELETE, "/albums/" + albumId, null, null);
              assertThat(d.status()).isEqualTo(204);
              return inv.callRealMethod();
            })
        .when(s3)
        .putObject(
            argThat((PutObjectRequest r) -> r.key().startsWith("staging/")),
            any(RequestBody.class));

    Response r = http.upload(albumId, png(2_000, 8), "image/png");

    assertProblem(r, 404, "ALBUM_NOT_FOUND");
    assertThat(albumExists()).isFalse();
    assertThat(photoStatuses()).isEmpty();
    assertThat(objectsUnder("photos/")).isZero();
    assertThat(objectsUnder("staging/")).isEqualTo(1); // never served; lifecycle rule removes it
  }

  /**
   * (b, in-flight variant) The delete has locked and deleted the album but not committed when the
   * upload's INSERT runs. The INSERT blocks on its FK lock, then fails once the delete commits; the
   * upload returns 404 and the delete 204.
   */
  @Test
  void uploadInsertBlockedBehindUncommittedDeleteReturns404() throws Exception {
    CountDownLatch deletedUncommitted = new CountDownLatch(1);
    CountDownLatch commit = new CountDownLatch(1);
    TransactionTemplate tx = new TransactionTemplate(txManager);
    doAnswer(
            inv ->
                tx.execute(
                    status -> {
                      try {
                        // The repository's own transaction joins this one, so its work stays
                        // uncommitted until we return.
                        Object result = inv.callRealMethod();
                        deletedUncommitted.countDown();
                        await(commit);
                        return result;
                      } catch (Throwable t) {
                        throw new IllegalStateException(t);
                      }
                    }))
        .when(albumRepository)
        .delete(anyLong());

    Future<Response> delete = deleteAlbumAsync();
    await(deletedUncommitted);

    Future<Response> upload = uploadAsync();
    awaitLockWait("INSERT INTO photo");
    assertThat(upload.isDone()).as("insert is blocked behind the uncommitted delete").isFalse();

    commit.countDown();

    assertThat(delete.get(LOCK_WAIT_TIMEOUT.toSeconds(), TimeUnit.SECONDS).status()).isEqualTo(204);
    assertProblem(
        upload.get(LOCK_WAIT_TIMEOUT.toSeconds(), TimeUnit.SECONDS), 404, "ALBUM_NOT_FOUND");
    assertThat(albumExists()).isFalse();
    assertThat(photoStatuses()).isEmpty();
    assertThat(objectsUnder("photos/")).isZero();
  }
}
