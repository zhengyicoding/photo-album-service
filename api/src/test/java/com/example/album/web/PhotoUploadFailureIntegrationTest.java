package com.example.album.web;

import static com.example.album.TestHttp.assertProblem;
import static com.example.album.TestHttp.png;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;

import com.example.album.TestHttp;
import com.example.album.TestHttp.Response;
import com.example.album.TestInfrastructure;
import com.example.album.common.domain.PhotoStatus;
import com.example.album.common.persistence.PhotoRepository;
import com.example.album.photo.PendingUploadSweeper;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CopyObjectRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Object;

/**
 * Sync upload failure at every step (see docs/ARCHITECTURE.md "Sync upload ordering"). Each test
 * injects a failure, then runs the sweeper (as it would run after the request died) and checks the
 * invariant: objects under {@code photos/} are exactly the COMPLETED rows' keys, and no row is
 * PENDING or EXPIRING.
 *
 * <p>An exception stands in for a SIGKILL at that point: the request does no compensation, so both
 * leave the same state behind. "Succeeds, then throws" models a call whose effect happened but
 * whose response was lost (timeout, crash).
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "album.photos.sweeper.enabled=false")
@Import(TestInfrastructure.class)
class PhotoUploadFailureIntegrationTest {

  @LocalServerPort int port;

  @Autowired JdbcTemplate jdbc;

  @Autowired PendingUploadSweeper sweeper;

  @MockitoSpyBean S3Client s3;

  @MockitoSpyBean PhotoRepository photoRepository;

  TestHttp http;
  long albumId;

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
  }

  // ---- helpers -------------------------------------------------------------------------------

  Response upload() {
    return http.upload(albumId, png(2_000, 42), "image/png");
  }

  static SdkClientException s3Down() {
    return SdkClientException.create("injected S3 failure");
  }

  static DataAccessResourceFailureException dbDown() {
    return new DataAccessResourceFailureException("injected DB failure");
  }

  Set<String> keys(String prefix) {
    Set<String> keys = new HashSet<>();
    for (S3Object o :
        s3.listObjectsV2(b -> b.bucket(TestInfrastructure.BUCKET).prefix(prefix)).contents()) {
      keys.add(o.key());
    }
    return keys;
  }

  List<String> statuses() {
    return jdbc.queryForList("SELECT status FROM photo ORDER BY id", String.class);
  }

  /** Makes every in-flight row old enough for the sweeper (instead of waiting 30 s). */
  void backdate() {
    jdbc.update(
        "UPDATE photo SET updated_at = now() - interval '1 hour'"
            + " WHERE status IN ('PENDING', 'EXPIRING')");
  }

  void sweepAsIfLater() {
    backdate();
    sweeper.sweepOnce();
  }

  /** The audit invariant: final-key objects == COMPLETED rows' keys; nothing in flight. */
  void assertConsistent() {
    Set<String> completedKeys =
        new HashSet<>(
            jdbc.queryForList("SELECT s3_key FROM photo WHERE status = 'COMPLETED'", String.class));
    assertThat(keys("photos/")).as("final-key objects vs COMPLETED rows").isEqualTo(completedKeys);
    assertThat(statuses()).doesNotContain("PENDING", "EXPIRING");
  }

  // ---- one test per failure point ------------------------------------------------------------

  @Test
  void stagingPutFails() {
    doThrow(s3Down())
        .when(s3)
        .putObject(
            argThat((PutObjectRequest r) -> r.key().startsWith("staging/")),
            any(RequestBody.class));

    assertProblem(upload(), 503, "STORAGE_UNAVAILABLE");
    assertThat(statuses()).isEmpty();
    assertThat(keys("photos/")).isEmpty();
    sweepAsIfLater();
    assertConsistent();
  }

  @Test
  void insertFailsWithoutCommitting() {
    doThrow(dbDown())
        .when(photoRepository)
        .insert(anyLong(), anyLong(), anyString(), anyLong(), anyString(), any());

    assertProblem(upload(), 503, "DATABASE_UNAVAILABLE");
    assertThat(statuses()).isEmpty();
    assertThat(keys("staging/")).hasSize(1); // left for the lifecycle rule; never served
    sweepAsIfLater();
    assertConsistent();
  }

  @Test
  void insertCommitsButResponseIsLost() {
    doAnswer(
            inv -> {
              inv.callRealMethod();
              throw dbDown();
            })
        .when(photoRepository)
        .insert(anyLong(), anyLong(), anyString(), anyLong(), anyString(), any());

    assertProblem(upload(), 503, "DATABASE_UNAVAILABLE");
    assertThat(statuses()).containsExactly("PENDING");
    sweepAsIfLater();
    assertThat(statuses()).containsExactly("FAILED");
    assertThat(keys("staging/")).isEmpty(); // fenced
    assertConsistent();
  }

  @Test
  void copyFailsWithoutCopying() {
    doThrow(s3Down()).when(s3).copyObject(any(CopyObjectRequest.class));

    assertProblem(upload(), 503, "STORAGE_UNAVAILABLE");
    assertThat(statuses()).containsExactly("PENDING");
    assertThat(keys("photos/")).isEmpty();
    sweepAsIfLater();
    assertThat(statuses()).containsExactly("FAILED");
    assertConsistent();
  }

  @Test
  void copySucceedsButResponseIsLost() {
    doAnswer(
            inv -> {
              inv.callRealMethod();
              throw s3Down();
            })
        .when(s3)
        .copyObject(any(CopyObjectRequest.class));

    assertProblem(upload(), 503, "STORAGE_UNAVAILABLE");
    // The SIGKILL-after-copy state: a final object whose row is only PENDING.
    assertThat(statuses()).containsExactly("PENDING");
    assertThat(keys("photos/")).hasSize(1);
    sweepAsIfLater();
    assertThat(statuses()).containsExactly("FAILED");
    assertThat(keys("photos/")).isEmpty();
    assertConsistent();
  }

  @Test
  void completedUpdateFailsWithoutCommitting() {
    doThrow(dbDown()).when(photoRepository).markCompleted(anyLong());

    assertProblem(upload(), 503, "DATABASE_UNAVAILABLE");
    assertThat(statuses()).containsExactly("PENDING");
    assertThat(keys("photos/")).hasSize(1);
    sweepAsIfLater();
    assertThat(statuses()).containsExactly("FAILED");
    assertConsistent();
  }

  @Test
  void completedUpdateCommitsButResponseIsLost() {
    doAnswer(
            inv -> {
              inv.callRealMethod();
              throw dbDown();
            })
        .when(photoRepository)
        .markCompleted(anyLong());

    assertProblem(upload(), 503, "DATABASE_UNAVAILABLE");
    // The photo exists although the client saw an error; that is allowed (it was never promised),
    // and the sweeper must leave COMPLETED rows alone.
    sweepAsIfLater();
    assertThat(statuses()).containsExactly("COMPLETED");
    assertThat(keys("photos/")).hasSize(1);
    assertConsistent();
  }

  @Test
  void stagingDeleteFailsAfterCompletion() {
    doThrow(s3Down())
        .when(s3)
        .deleteObject(argThat((DeleteObjectRequest r) -> r.key().startsWith("staging/")));

    Response r = upload();
    assertThat(r.status()).as(r.body()).isEqualTo(201);
    assertThat(statuses()).containsExactly("COMPLETED");
    assertThat(keys("staging/")).hasSize(1); // harmless leftover; lifecycle rule removes it
    String url =
        http.get("/albums/" + albumId + "/photos/" + r.jsonLong("$.photoId")).json("$.url");
    assertThat(url).isNotBlank();
    reset(s3);
    sweepAsIfLater();
    assertConsistent();
  }

  // ---- sweeper failures and races ------------------------------------------------------------

  @Test
  void sweeperLeavesRowPendingWhileS3IsDownThenResolvesIt() {
    doThrow(s3Down()).when(s3).copyObject(any(CopyObjectRequest.class));
    assertProblem(upload(), 503, "STORAGE_UNAVAILABLE");

    doThrow(s3Down()).when(s3).deleteObject(any(DeleteObjectRequest.class));
    sweepAsIfLater();
    assertThat(statuses()).containsExactly("PENDING"); // could not fence, so not claimed

    reset(s3);
    sweepAsIfLater();
    assertConsistent();
  }

  @Test
  void finalDeleteFailsLeavesExpiringThenNextSweepFinishes() {
    doAnswer(
            inv -> {
              inv.callRealMethod();
              throw s3Down();
            })
        .when(s3)
        .copyObject(any(CopyObjectRequest.class));
    assertProblem(upload(), 503, "STORAGE_UNAVAILABLE");

    doThrow(s3Down())
        .when(s3)
        .deleteObject(argThat((DeleteObjectRequest r) -> r.key().startsWith("photos/")));
    sweepAsIfLater();
    assertThat(statuses()).containsExactly("EXPIRING"); // claimed, cleanup pending

    reset(s3);
    sweeper.sweepOnce(); // EXPIRING rows are retried regardless of age
    assertConsistent();
  }

  /**
   * The sweeper claims a stalled upload and deletes its final object, but marking it FAILED fails.
   * The row must stay EXPIRING (never fall back to PENDING), so the stalled request's late
   * COMPLETED update cannot succeed with the object gone.
   */
  @Test
  void failedUpdateThrowsAfterFinalDeleteThenLateRequestUpdateGets503() {
    doThrow(dbDown()).when(photoRepository).markFailed(anyLong());
    doAnswer(
            inv -> {
              Object result = inv.callRealMethod(); // the copy lands at the final key
              // The request stalls here; meanwhile the sweeper runs.
              sweepAsIfLater();
              assertThat(statuses()).containsExactly("EXPIRING");
              assertThat(keys("photos/")).isEmpty();
              return result;
            })
        .when(s3)
        .copyObject(any(CopyObjectRequest.class));

    // The request resumes: its UPDATE ... WHERE status = 'PENDING' matches nothing.
    assertProblem(upload(), 503, "UPLOAD_EXPIRED");
    assertThat(statuses()).containsExactly("EXPIRING");
    assertThat(keys("photos/")).isEmpty();

    reset(photoRepository);
    sweeper.sweepOnce();
    assertThat(statuses()).containsExactly("FAILED");
    assertConsistent();
  }

  @Test
  void sweeperWinsRaceAgainstStalledRequest() {
    doAnswer(
            inv -> {
              Object result = inv.callRealMethod();
              sweepAsIfLater(); // fences, claims, deletes the final object, marks FAILED
              return result;
            })
        .when(s3)
        .copyObject(any(CopyObjectRequest.class));

    assertProblem(upload(), 503, "UPLOAD_EXPIRED");
    assertThat(statuses()).containsExactly("FAILED");
    assertConsistent();
  }

  @Test
  void pendingPhotoIsServedWithoutUrl() {
    doThrow(s3Down()).when(s3).copyObject(any(CopyObjectRequest.class));
    assertProblem(upload(), 503, "STORAGE_UNAVAILABLE");
    Long photoId = jdbc.queryForObject("SELECT id FROM photo", Long.class);

    Response r = http.get("/albums/" + albumId + "/photos/" + photoId);
    assertThat(r.status()).isEqualTo(200);
    assertThat(r.<String>json("$.status")).isEqualTo(PhotoStatus.PENDING.name());
    assertThat(r.<Object>json("$.url")).isNull();
  }
}
