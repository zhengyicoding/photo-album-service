package com.example.album.chaos.audit;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.album.chaos.log.RequestRecord;
import com.sun.net.httpserver.HttpServer;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.localstack.LocalStackContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.MountableFile;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.http.apache5.Apache5HttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.S3Object;

/**
 * Each audit check against real Postgres (schema from the api's Flyway migrations) and LocalStack
 * (the compose init script). Album read-backs go to a stub API that serves what the test stored.
 */
class AuditorIntegrationTest {

  static final PostgreSQLContainer PG =
      new PostgreSQLContainer(DockerImageName.parse("postgres:16.16"));
  static final LocalStackContainer LS =
      new LocalStackContainer(DockerImageName.parse("localstack/localstack:4.14"))
          .withServices("s3", "sqs")
          .withEnv("PHOTOS_BUCKET", "album-photos")
          .withEnv("UPLOAD_QUEUE_NAME", "photo-uploads")
          .withCopyFileToContainer(
              MountableFile.forHostPath("../docker/localstack/init-aws.sh", 0755),
              "/etc/localstack/init/ready.d/init-aws.sh")
          .waitingFor(Wait.forLogMessage(".*album-store init:.*\\n", 1));
  static HttpServer api;
  static final Map<Long, String> served = new ConcurrentHashMap<>();
  static S3Client s3;

  @BeforeAll
  static void start() throws Exception {
    PG.start();
    LS.start();
    Flyway.configure()
        .dataSource(PG.getJdbcUrl(), PG.getUsername(), PG.getPassword())
        .locations("filesystem:../api/src/main/resources/db/migration")
        .load()
        .migrate();
    api = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    api.createContext(
        "/albums/",
        ex -> {
          long id = Long.parseLong(ex.getRequestURI().getPath().substring("/albums/".length()));
          String body = served.get(id);
          byte[] b = (body == null ? "{}" : body).getBytes(StandardCharsets.UTF_8);
          ex.sendResponseHeaders(body == null ? 404 : 200, b.length);
          ex.getResponseBody().write(b);
          ex.close();
        });
    api.start();
    s3 =
        S3Client.builder()
            .endpointOverride(LS.getEndpoint())
            .region(Region.of(LS.getRegion()))
            .forcePathStyle(true)
            .credentialsProvider(
                StaticCredentialsProvider.create(AwsBasicCredentials.create("test", "test")))
            .httpClient(Apache5HttpClient.create())
            .build();
  }

  @AfterAll
  static void stop() {
    api.stop(0);
    s3.close();
    LS.stop();
    PG.stop();
  }

  @BeforeEach
  void clean() throws Exception {
    sql("TRUNCATE photo, album");
    served.clear();
    for (S3Object o : s3.listObjectsV2(b -> b.bucket("album-photos")).contents()) {
      s3.deleteObject(b -> b.bucket("album-photos").key(o.key()));
    }
  }

  static void sql(String statement) throws Exception {
    try (Connection c =
        DriverManager.getConnection(PG.getJdbcUrl(), PG.getUsername(), PG.getPassword())) {
      c.createStatement().execute(statement);
    }
  }

  AuditResult audit(List<RequestRecord> rows) {
    try (Auditor a =
        new Auditor(
            new Auditor.Target(
                "http://" + api.getAddress().getHostString() + ":" + api.getAddress().getPort(),
                PG.getJdbcUrl(),
                PG.getUsername(),
                PG.getPassword(),
                LS.getEndpoint().toString(),
                "album-photos"))) {
      return a.audit(rows, ledger(rows));
    }
  }

  /** A ledger holding this run's uploads (and optionally earlier ones). */
  static UploadLedger ledger(List<RequestRecord> rows) {
    UploadLedger l = new UploadLedger(0);
    l.add(rows, 0);
    return l;
  }

  static AuditResult.Check check(AuditResult r, String id) {
    return r.checks().stream().filter(c -> c.id().equals(id)).findFirst().orElseThrow();
  }

  static final String SENT =
      "{\"title\":\"T\",\"artist\":\"A\",\"year\":2000,\"description\":\"d\"}";

  RequestRecord created(long albumId) {
    return new RequestRecord(
        RequestRecord.Kind.STANDARD_MIX,
        "album_create",
        "c" + albumId,
        0,
        1,
        201,
        RequestRecord.RESPONSE,
        null,
        false,
        null,
        albumId,
        null,
        null,
        SENT,
        null);
  }

  RequestRecord uploaded(long albumId, long photoId) {
    return new RequestRecord(
        RequestRecord.Kind.STANDARD_MIX,
        "small_upload",
        "u" + photoId,
        0,
        1,
        201,
        RequestRecord.RESPONSE,
        null,
        false,
        null,
        albumId,
        photoId,
        10L,
        null,
        null);
  }

  /** One album with one COMPLETED photo whose object exists, plus a leftover staging object. */
  List<RequestRecord> consistentState() throws Exception {
    sql(
        "INSERT INTO album (id, title, artist, year, description) VALUES (1001, 'T', 'A', 2000, 'd')");
    sql(
        "INSERT INTO photo (id, album_id, s3_key, size_bytes, content_type, status) VALUES (2001, 1001, 'photos/1001/2001', 10, 'image/png', 'COMPLETED')");
    s3.putObject(
        b -> b.bucket("album-photos").key("photos/1001/2001"), RequestBody.fromString("x"));
    s3.putObject(
        b -> b.bucket("album-photos").key("staging/3001"), RequestBody.fromString("leftover"));
    served.put(
        1001L,
        "{\"albumId\":1001,\"title\":\"T\",\"artist\":\"A\",\"year\":2000,\"description\":\"d\"}");
    return new ArrayList<>(List.of(created(1001), uploaded(1001, 2001)));
  }

  @Test
  void consistentStatePassesAndStagingIsIgnored() throws Exception {
    AuditResult r = audit(consistentState());
    assertThat(r.checks()).allMatch(AuditResult.Check::passed);
    assertThat(r.passed()).isTrue();
  }

  @Test
  void orphanObjectFails() throws Exception {
    List<RequestRecord> rows = consistentState();
    s3.putObject(
        b -> b.bucket("album-photos").key("photos/1001/9001"), RequestBody.fromString("orphan"));
    AuditResult r = audit(rows);
    assertThat(check(r, "final_keys_match_completed").passed()).isFalse();
    assertThat(check(r, "final_keys_match_completed").detail())
        .contains("orphan object photos/1001/9001");
  }

  @Test
  void completedRowWithoutObjectFails() throws Exception {
    List<RequestRecord> rows = consistentState();
    s3.deleteObject(b -> b.bucket("album-photos").key("photos/1001/2001"));
    AuditResult r = audit(rows);
    assertThat(check(r, "final_keys_match_completed").passed()).isFalse();
    assertThat(check(r, "completed_uploads_stored").passed()).isFalse();
  }

  @Test
  void pendingRowFails() throws Exception {
    List<RequestRecord> rows = consistentState();
    sql(
        "INSERT INTO photo (id, album_id, s3_key, size_bytes, content_type, status) VALUES (4001, 1001, 'photos/1001/4001', 10, 'image/png', 'PENDING')");
    assertThat(check(audit(rows), "nothing_in_flight").passed()).isFalse();
  }

  @Test
  void albumChangedAfterItsCreateFails() throws Exception {
    List<RequestRecord> rows = consistentState();
    served.put(
        1001L,
        "{\"albumId\":1001,\"title\":\"CHANGED\",\"artist\":\"A\",\"year\":2000,\"description\":\"d\"}");
    AuditResult r = audit(rows);
    assertThat(check(r, "albums_readable").passed()).isFalse();
    assertThat(check(r, "albums_readable").detail()).contains("title");
  }

  @Test
  void photoIdReturnedTwiceFails() throws Exception {
    List<RequestRecord> rows = consistentState();
    rows.add(uploaded(1001, 2001));
    assertThat(check(audit(rows), "no_duplicates").passed()).isFalse();
  }

  RequestRecord timedOutUpload(long albumId) {
    return new RequestRecord(
        RequestRecord.Kind.STANDARD_MIX,
        "large_upload",
        "late",
        0,
        10_000,
        null,
        RequestRecord.NO_RESPONSE,
        RequestRecord.TIMEOUT,
        false,
        null,
        albumId,
        null,
        6_484_128L,
        null,
        null);
  }

  void insertCompletedPhoto(long photoId) throws Exception {
    sql(
        "INSERT INTO photo (id, album_id, s3_key, size_bytes, content_type, status) VALUES ("
            + photoId
            + ", 1001, 'photos/1001/"
            + photoId
            + "', 10, 'image/png', 'COMPLETED')");
    s3.putObject(
        b -> b.bucket("album-photos").key("photos/1001/" + photoId), RequestBody.fromString("x"));
  }

  /**
   * The calibration case (report 20261201T220550Z): an upload timed out at the client in one run
   * and the server created its row ~110 s later, during the next run. That row is claimed by no
   * response, but an earlier upload without a photo id accounts for it: not a duplicate.
   */
  @Test
  void lateRowFromAnEarlierTimedOutUploadIsNotADuplicate() throws Exception {
    List<RequestRecord> thisRun = consistentState();
    insertCompletedPhoto(16643001); // created after the next run started
    UploadLedger ledger = new UploadLedger(0);
    ledger.add(List.of(timedOutUpload(1001)), 0); // earlier run
    ledger.add(thisRun, 0);
    try (Auditor a = auditor()) {
      AuditResult r = a.audit(thisRun, ledger);
      assertThat(check(r, "no_duplicates").passed())
          .as(check(r, "no_duplicates").detail())
          .isTrue();
      assertThat(r.passed()).isTrue();
    }
  }

  @Test
  void unclaimedRowWithoutAnyUnansweredUploadIsADuplicate() throws Exception {
    List<RequestRecord> thisRun = consistentState();
    insertCompletedPhoto(16643001);
    try (Auditor a = auditor()) {
      AuditResult r = a.audit(thisRun, ledger(thisRun));
      assertThat(check(r, "no_duplicates").passed()).isFalse();
      assertThat(check(r, "no_duplicates").detail()).contains("16643001");
    }
  }

  Auditor auditor() {
    return new Auditor(
        new Auditor.Target(
            "http://" + api.getAddress().getHostString() + ":" + api.getAddress().getPort(),
            PG.getJdbcUrl(),
            PG.getUsername(),
            PG.getPassword(),
            LS.getEndpoint().toString(),
            "album-photos"));
  }

  @Test
  void unreachableDatabaseMakesTheAuditInvalidNotPassed() {
    try (Auditor a =
        new Auditor(
            new Auditor.Target(
                "http://127.0.0.1:1",
                "jdbc:postgresql://127.0.0.1:1/none?connectTimeout=1",
                "x",
                "x",
                LS.getEndpoint().toString(),
                "album-photos"))) {
      AuditResult r = a.audit(List.of(), new UploadLedger(0));
      assertThat(r.invalid()).isTrue();
      assertThat(r.passed()).isFalse();
    }
  }
}
