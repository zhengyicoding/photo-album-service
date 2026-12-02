package com.example.album.load;

import static io.gatling.javaapi.core.CoreDsl.StringBody;
import static io.gatling.javaapi.core.CoreDsl.constantUsersPerSec;
import static io.gatling.javaapi.core.CoreDsl.doSwitch;
import static io.gatling.javaapi.core.CoreDsl.exec;
import static io.gatling.javaapi.core.CoreDsl.onCase;
import static io.gatling.javaapi.core.CoreDsl.responseTimeInMillis;
import static io.gatling.javaapi.core.CoreDsl.scenario;
import static io.gatling.javaapi.http.HttpDsl.ByteArrayBodyPart;
import static io.gatling.javaapi.http.HttpDsl.http;
import static io.gatling.javaapi.http.HttpDsl.status;

import io.gatling.javaapi.core.ChainBuilder;
import io.gatling.javaapi.core.ScenarioBuilder;
import io.gatling.javaapi.core.Session;
import io.gatling.javaapi.core.Simulation;
import io.gatling.javaapi.http.HttpProtocolBuilder;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * M4 before/after: an insert-heavy open-model load at a constant rate. Half the arrivals create an
 * album, half upload a 20 KiB PNG into one of the seeded albums. The op sequence, album choice and
 * image bytes come from a fixed seed, so every run sends the same requests. One attempt per request
 * (Gatling never retries), 10 s request timeout (gatling.conf).
 *
 * <p>System properties: {@code baseUrl} (http://localhost:8080), {@code rate} (arrivals/s), {@code
 * durationSeconds}, {@code seedAlbums} (100).
 */
public final class InsertHeavy extends Simulation {

  static final long SEED = 20261202L;
  static final int IMAGE_BYTES = 20 * 1024;

  final String baseUrl = System.getProperty("baseUrl", "http://localhost:8080");
  final double rate = Double.parseDouble(System.getProperty("rate", "50"));
  final int durationSeconds = Integer.getInteger("durationSeconds", 120);
  final int seedAlbums = Integer.getInteger("seedAlbums", 100);

  final String rowsFile = System.getProperty("rowsFile", "");

  final List<Long> albums = new ArrayList<>();
  final ConcurrentLinkedQueue<String> rows = new ConcurrentLinkedQueue<>();
  final List<byte[]> images = new ArrayList<>();

  {
    Random r = new Random(SEED);
    for (int i = 0; i < 16; i++) {
      byte[] png = new byte[IMAGE_BYTES];
      r.nextBytes(png);
      byte[] magic = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
      System.arraycopy(magic, 0, png, 0, magic.length);
      images.add(png);
    }
  }

  @Override
  public void before() {
    // Seed albums through the API, before any measured request (also in the stats reset window's
    // past: the measuring script resets pg_stat_statements after this run's warm-up).
    HttpClient client = HttpClient.newHttpClient();
    Pattern id = Pattern.compile("\"albumId\"\\s*:\\s*(\\d+)");
    for (int i = 0; i < seedAlbums; i++) {
      try {
        HttpResponse<String> resp =
            client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/albums"))
                    .header("Content-Type", "application/json")
                    .POST(
                        HttpRequest.BodyPublishers.ofString(
                            "{\"title\":\"seed " + i + "\",\"artist\":\"A\",\"year\":2000}"))
                    .timeout(Duration.ofSeconds(10))
                    .build(),
                HttpResponse.BodyHandlers.ofString());
        Matcher m = id.matcher(resp.body());
        if (resp.statusCode() != 201 || !m.find()) {
          throw new IllegalStateException(
              "seeding failed: " + resp.statusCode() + " " + resp.body());
        }
        albums.add(Long.parseLong(m.group(1)));
      } catch (Exception e) {
        throw new IllegalStateException("seeding failed", e);
      }
    }
  }

  /** Deterministic op stream: op 0 = album create, op 1 = upload; album and image index. */
  Iterator<Map<String, Object>> feeder() {
    Random r = new Random(SEED + 1);
    return Stream.generate(
            () ->
                Map.<String, Object>of(
                    "op", (long) r.nextInt(2),
                    "albumIndex", r.nextInt(seedAlbums),
                    "imageIndex", r.nextInt(16),
                    "n", r.nextInt(1_000_000)))
        .iterator();
  }

  /** One row per request; runs after the request whether it succeeded or not. */
  ChainBuilder record(String op) {
    return exec(
        (Session s) -> {
          long rt = s.contains("rt") ? s.getLong("rt") : -1;
          int status = s.contains("status") ? s.getInt("status") : 0;
          long start = s.contains("start") ? s.getLong("start") : 0;
          rows.add(op + "\t" + start + "\t" + rt + "\t" + status);
          return s;
        });
  }

  @Override
  public void after() {
    if (rowsFile.isEmpty()) {
      return;
    }
    try {
      Files.write(Path.of(rowsFile), rows);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  final HttpProtocolBuilder protocol =
      http.baseUrl(baseUrl).shareConnections().disableFollowRedirect().disableCaching();

  final ScenarioBuilder scn =
      scenario("insert_heavy")
          .feed(feeder())
          .exec((Session s) -> s.set("start", System.currentTimeMillis()))
          .exec(
              doSwitch(s -> s.getLong("op"))
                  .on(
                      onCase(0L)
                          .then(
                              exec(http("album_create")
                                      .post("/albums")
                                      .header("Content-Type", "application/json")
                                      .body(
                                          StringBody(
                                              "{\"title\":\"t#{n}\",\"artist\":\"a\",\"year\":1999}"))
                                      .check(
                                          responseTimeInMillis().saveAs("rt"),
                                          status().saveAs("status"),
                                          status().is(201)))
                                  .exec(record("album_create"))),
                      onCase(1L)
                          .then(
                              exec(http("photo_upload")
                                      .post(
                                          s ->
                                              "/albums/"
                                                  + albums.get(s.getInt("albumIndex"))
                                                  + "/photos")
                                      .bodyPart(
                                          ByteArrayBodyPart(
                                                  "image", s -> images.get(s.getInt("imageIndex")))
                                              .fileName("p.png")
                                              .contentType("image/png"))
                                      .asMultipartForm()
                                      .check(
                                          responseTimeInMillis().saveAs("rt"),
                                          status().saveAs("status"),
                                          status().is(201)))
                                  .exec(record("photo_upload")))));

  {
    setUp(scn.injectOpen(constantUsersPerSec(rate).during(Duration.ofSeconds(durationSeconds))))
        .protocols(protocol);
  }
}
