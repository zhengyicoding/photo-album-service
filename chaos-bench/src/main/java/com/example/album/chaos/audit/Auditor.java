package com.example.album.chaos.audit;

import com.example.album.chaos.log.RequestRecord;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.Array;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.http.apache5.Apache5HttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Response;
import software.amazon.awssdk.services.s3.model.S3Object;

/**
 * definitions.auditor: checks the DB, S3 and the request log after a scenario. Read-only, single
 * attempt per query or request, no retries. If any of its own queries fails, the result is INVALID
 * (the run must be repeated), never a pass.
 */
public final class Auditor implements AutoCloseable {

  /** Where to look. */
  public record Target(
      String baseUrl,
      String jdbcUrl,
      String dbUser,
      String dbPassword,
      String s3Endpoint,
      String bucket) {

    public static Target localCompose() {
      return new Target(
          "http://localhost:8080",
          "jdbc:postgresql://localhost:5433/album",
          "album",
          "album",
          "http://localhost:4566",
          "album-photos");
    }
  }

  private static final ObjectMapper JSON = new ObjectMapper();
  private static final int MAX_EXAMPLES = 5;

  private final Target target;
  private final S3Client s3;
  private final HttpClient http =
      HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

  public Auditor(Target target) {
    this.target = target;
    this.s3 =
        S3Client.builder()
            .endpointOverride(URI.create(target.s3Endpoint()))
            .region(Region.US_EAST_1)
            .forcePathStyle(true)
            .credentialsProvider(
                StaticCredentialsProvider.create(AwsBasicCredentials.create("test", "test")))
            .httpClient(Apache5HttpClient.create())
            .build();
  }

  /**
   * Runs every check once.
   *
   * @param rows every request row of the scenario run (all kinds); seed and standard-mix creates
   *     and uploads are audited
   * @param ledger every upload of this invocation so far, including this run's (no_duplicates)
   */
  public AuditResult audit(List<RequestRecord> rows, UploadLedger ledger) {
    try (Connection db =
        DriverManager.getConnection(target.jdbcUrl(), target.dbUser(), target.dbPassword())) {
      db.setReadOnly(true);
      List<AuditResult.Check> checks = new ArrayList<>();
      Set<String> finalKeys = listKeys("photos/");
      Set<String> completedKeys = completedKeys(db);

      checks.add(albumsReadable(rows));
      checks.add(completedUploadsStored(db, rows, finalKeys));
      checks.add(acceptedUploadsFinal(db, rows));
      checks.add(nothingInFlight(db));
      checks.add(finalKeysMatchCompleted(finalKeys, completedKeys));
      checks.add(noDuplicates(db, ledger));
      checks.add(rowsReferenceAlbums(db));
      return new AuditResult(false, null, checks);
    } catch (SQLException | RuntimeException e) {
      return AuditResult.invalid("auditor could not complete: " + e);
    }
  }

  // ---- checks
  // -------------------------------------------------------------------------------------

  AuditResult.Check albumsReadable(List<RequestRecord> rows) {
    List<RequestRecord> created =
        rows.stream()
            .filter(r -> r.op().equals("album_create") && Objects.equals(r.status(), 201))
            .filter(r -> r.albumId() != null && r.sent() != null)
            .toList();
    List<String> bad = new ArrayList<>();
    try (ExecutorService pool = Executors.newFixedThreadPool(16)) {
      List<Future<String>> results = new ArrayList<>();
      for (RequestRecord r : created) {
        results.add(pool.submit(() -> readMismatch(r)));
      }
      for (Future<String> f : results) {
        String problem = f.get();
        if (problem != null && bad.size() < MAX_EXAMPLES) {
          bad.add(problem);
        } else if (problem != null) {
          bad.add("…");
          break;
        }
      }
    } catch (Exception e) {
      throw new IllegalStateException("album read-back failed", e);
    }
    return check(
        "albums_readable", bad.isEmpty(), created.size() + " created albums read back", bad);
  }

  private @org.jspecify.annotations.Nullable String readMismatch(RequestRecord r) throws Exception {
    HttpRequest req =
        HttpRequest.newBuilder(URI.create(target.baseUrl() + "/albums/" + r.albumId()))
            .timeout(Duration.ofSeconds(10))
            .GET()
            .build();
    HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
    if (res.statusCode() != 200) {
      return "album " + r.albumId() + ": GET " + res.statusCode();
    }
    JsonNode sent = JSON.readTree(r.sent());
    JsonNode got = JSON.readTree(res.body());
    for (String field : List.of("title", "artist", "year", "description")) {
      if (!sent.path(field).equals(got.path(field))) {
        return "album "
            + r.albumId()
            + ": "
            + field
            + " sent "
            + sent.path(field)
            + " got "
            + got.path(field);
      }
    }
    return null;
  }

  AuditResult.Check completedUploadsStored(
      Connection db, List<RequestRecord> rows, Set<String> finalKeys) throws SQLException {
    Map<Long, Long> photoToAlbum = new HashMap<>();
    for (RequestRecord r : uploads(rows)) {
      if (Objects.equals(r.status(), 201) && r.photoId() != null && r.albumId() != null) {
        photoToAlbum.put(r.photoId(), r.albumId());
      }
    }
    Map<Long, String[]> stored = photoRows(db, photoToAlbum.keySet());
    List<String> bad = new ArrayList<>();
    for (Map.Entry<Long, Long> e : photoToAlbum.entrySet()) {
      String[] row = stored.get(e.getKey());
      if (row == null || !"COMPLETED".equals(row[0])) {
        bad.add("photo " + e.getKey() + ": row " + (row == null ? "missing" : row[0]));
      } else if (!finalKeys.contains(row[1])) {
        bad.add("photo " + e.getKey() + ": no object at " + row[1]);
      }
    }
    return check(
        "completed_uploads_stored",
        bad.isEmpty(),
        photoToAlbum.size() + " uploads that got 201",
        bad);
  }

  AuditResult.Check acceptedUploadsFinal(Connection db, List<RequestRecord> rows)
      throws SQLException {
    Set<Long> accepted = new HashSet<>();
    for (RequestRecord r : uploads(rows)) {
      if (Objects.equals(r.status(), 202) && r.photoId() != null) {
        accepted.add(r.photoId());
      }
    }
    Map<Long, String[]> stored = photoRows(db, accepted);
    List<String> bad = new ArrayList<>();
    for (Long id : accepted) {
      String[] row = stored.get(id);
      if (row == null || !(row[0].equals("COMPLETED") || row[0].equals("FAILED"))) {
        bad.add("photo " + id + ": " + (row == null ? "missing" : row[0]));
      }
    }
    return check(
        "accepted_uploads_final", bad.isEmpty(), accepted.size() + " uploads that got 202", bad);
  }

  AuditResult.Check nothingInFlight(Connection db) throws SQLException {
    List<String> bad = new ArrayList<>();
    try (PreparedStatement ps =
            db.prepareStatement(
                "SELECT id, status FROM photo WHERE status IN ('PENDING', 'EXPIRING') ORDER BY id LIMIT 6");
        ResultSet rs = ps.executeQuery()) {
      while (rs.next()) {
        bad.add("photo " + rs.getLong(1) + " is " + rs.getString(2));
      }
    }
    return check("nothing_in_flight", bad.isEmpty(), "no PENDING or EXPIRING rows", bad);
  }

  static AuditResult.Check finalKeysMatchCompleted(
      Set<String> finalKeys, Set<String> completedKeys) {
    List<String> bad = new ArrayList<>();
    for (String k : finalKeys) {
      if (!completedKeys.contains(k) && bad.size() < MAX_EXAMPLES) {
        bad.add("orphan object " + k);
      }
    }
    for (String k : completedKeys) {
      if (!finalKeys.contains(k) && bad.size() < MAX_EXAMPLES * 2) {
        bad.add("COMPLETED row without object " + k);
      }
    }
    return check(
        "final_keys_match_completed",
        bad.isEmpty(),
        finalKeys.size() + " objects under photos/, " + completedKeys.size() + " COMPLETED rows",
        bad);
  }

  /**
   * No two rows for one upload request. Without request ids in the DB, rows are attributed to the
   * whole invocation (UploadLedger): (1) no photo id may be returned to two requests; (2) rows
   * created since the invocation started that no response claimed may number at most the uploads
   * that never got a photo id back (timeouts, 5xx, slow clients), since each of those can have
   * created at most one row, possibly long after its client gave up.
   */
  AuditResult.Check noDuplicates(Connection db, UploadLedger ledger) throws SQLException {
    List<String> bad = new ArrayList<>();
    Set<Long> claimed = new HashSet<>();
    for (RequestRecord r : ledger.uploads()) {
      if (r.photoId() != null && !claimed.add(r.photoId()) && bad.size() < MAX_EXAMPLES) {
        bad.add("photo id " + r.photoId() + " returned to two requests");
      }
    }
    long created = 0;
    long unclaimed = 0;
    List<Long> unclaimedExamples = new ArrayList<>();
    try (PreparedStatement ps = db.prepareStatement("SELECT id FROM photo WHERE created_at >= ?")) {
      ps.setTimestamp(1, new Timestamp(ledger.sinceMs()));
      try (ResultSet rs = ps.executeQuery()) {
        while (rs.next()) {
          created++;
          long id = rs.getLong(1);
          if (!claimed.contains(id)) {
            unclaimed++;
            if (unclaimedExamples.size() < MAX_EXAMPLES) {
              unclaimedExamples.add(id);
            }
          }
        }
      }
    }
    long capacity = ledger.unclaimedCapacity();
    if (unclaimed > capacity) {
      bad.add(
          unclaimed
              + " rows no response claimed (e.g. "
              + unclaimedExamples
              + ") but only "
              + capacity
              + " uploads without a photo id");
    }
    return check(
        "no_duplicates",
        bad.isEmpty(),
        ledger.requests()
            + " upload requests this invocation, "
            + created
            + " rows created, "
            + unclaimed
            + " unclaimed ≤ "
            + capacity
            + " uploads without a photo id",
        bad);
  }

  AuditResult.Check rowsReferenceAlbums(Connection db) throws SQLException {
    long missing;
    try (PreparedStatement ps =
            db.prepareStatement(
                "SELECT count(*) FROM photo p LEFT JOIN album a ON a.id = p.album_id WHERE a.id IS NULL");
        ResultSet rs = ps.executeQuery()) {
      rs.next();
      missing = rs.getLong(1);
    }
    return check(
        "rows_reference_albums", missing == 0, "photo rows without album: " + missing, List.of());
  }

  // ---- helpers
  // ------------------------------------------------------------------------------------

  private static List<RequestRecord> uploads(List<RequestRecord> rows) {
    return rows.stream()
        .filter(r -> r.kind().equals(RequestRecord.Kind.STANDARD_MIX))
        .filter(r -> r.op().equals("small_upload") || r.op().equals("large_upload"))
        .toList();
  }

  private static Map<Long, String[]> photoRows(Connection db, Set<Long> ids) throws SQLException {
    Map<Long, String[]> out = new HashMap<>();
    if (ids.isEmpty()) {
      return out;
    }
    try (PreparedStatement ps =
        db.prepareStatement("SELECT id, status, s3_key FROM photo WHERE id = ANY (?)")) {
      Array arr = db.createArrayOf("bigint", ids.toArray());
      ps.setArray(1, arr);
      try (ResultSet rs = ps.executeQuery()) {
        while (rs.next()) {
          out.put(rs.getLong(1), new String[] {rs.getString(2), rs.getString(3)});
        }
      }
    }
    return out;
  }

  private static Set<String> completedKeys(Connection db) throws SQLException {
    Set<String> keys = new HashSet<>();
    try (PreparedStatement ps =
            db.prepareStatement("SELECT s3_key FROM photo WHERE status = 'COMPLETED'");
        ResultSet rs = ps.executeQuery()) {
      while (rs.next()) {
        keys.add(rs.getString(1));
      }
    }
    return keys;
  }

  private Set<String> listKeys(String prefix) {
    Set<String> keys = new HashSet<>();
    String token = null;
    do {
      ListObjectsV2Request.Builder req =
          ListObjectsV2Request.builder().bucket(target.bucket()).prefix(prefix);
      if (token != null) {
        req.continuationToken(token);
      }
      ListObjectsV2Response res = s3.listObjectsV2(req.build());
      for (S3Object o : res.contents()) {
        keys.add(o.key());
      }
      token = Boolean.TRUE.equals(res.isTruncated()) ? res.nextContinuationToken() : null;
    } while (token != null);
    return keys;
  }

  private static AuditResult.Check check(
      String id, boolean passed, String summary, List<String> bad) {
    return new AuditResult.Check(
        id, passed, bad.isEmpty() ? summary : summary + "; " + String.join("; ", bad));
  }

  @Override
  public void close() {
    s3.close();
  }
}
