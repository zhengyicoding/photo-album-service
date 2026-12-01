package com.example.album.chaos.load;

import com.example.album.chaos.log.RequestRecord;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Creates the seed albums (definitions.standard_mix.seed_data) before any scenario, through the
 * API, single attempt each. Their rows are kept so every audit also checks they are still readable.
 */
public final class Seeder {

  private static final ObjectMapper JSON = new ObjectMapper();

  /** Seeded album ids and their creation rows. */
  public record Seeded(List<Long> albumIds, List<RequestRecord> rows) {}

  private Seeder() {}

  public static Seeded seed(String baseUrl, int count) throws Exception {
    HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    List<RequestRecord> rows = Collections.synchronizedList(new ArrayList<>());
    try (ExecutorService pool = Executors.newFixedThreadPool(16)) {
      List<Future<?>> futures = new ArrayList<>();
      for (int i = 0; i < count; i++) {
        int n = i;
        futures.add(
            pool.submit(
                () -> {
                  String body =
                      "{\"title\":\"seed "
                          + n
                          + "\",\"artist\":\"chaos\",\"year\":"
                          + (1950 + n % 70)
                          + ",\"description\":\"seed album "
                          + n
                          + "\"}";
                  long start = System.currentTimeMillis();
                  HttpRequest req =
                      HttpRequest.newBuilder(URI.create(baseUrl + "/albums"))
                          .timeout(Duration.ofSeconds(10))
                          .header("Content-Type", "application/json")
                          .POST(HttpRequest.BodyPublishers.ofString(body))
                          .build();
                  HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
                  if (res.statusCode() != 201) {
                    throw new IllegalStateException(
                        "Seeding failed: " + res.statusCode() + " " + res.body());
                  }
                  long id = JSON.readTree(res.body()).path("albumId").asLong();
                  rows.add(
                      new RequestRecord(
                          RequestRecord.Kind.SEED,
                          "album_create",
                          "seed-" + n,
                          start,
                          System.currentTimeMillis(),
                          201,
                          RequestRecord.RESPONSE,
                          null,
                          false,
                          null,
                          id,
                          null,
                          null,
                          body,
                          null));
                  return null;
                }));
      }
      for (Future<?> f : futures) {
        f.get();
      }
    }
    List<Long> ids = rows.stream().map(RequestRecord::albumId).sorted().toList();
    return new Seeded(ids, List.copyOf(rows));
  }
}
