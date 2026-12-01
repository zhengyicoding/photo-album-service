package com.example.album.chaos.load;

import static io.gatling.javaapi.core.CoreDsl.StringBody;
import static io.gatling.javaapi.core.CoreDsl.asLongAs;
import static io.gatling.javaapi.core.CoreDsl.constantUsersPerSec;
import static io.gatling.javaapi.core.CoreDsl.doSwitch;
import static io.gatling.javaapi.core.CoreDsl.exec;
import static io.gatling.javaapi.core.CoreDsl.jsonPath;
import static io.gatling.javaapi.core.CoreDsl.nothingFor;
import static io.gatling.javaapi.core.CoreDsl.onCase;
import static io.gatling.javaapi.core.CoreDsl.pause;
import static io.gatling.javaapi.core.CoreDsl.scenario;
import static io.gatling.javaapi.http.HttpDsl.ByteArrayBodyPart;
import static io.gatling.javaapi.http.HttpDsl.StringBodyPart;
import static io.gatling.javaapi.http.HttpDsl.header;
import static io.gatling.javaapi.http.HttpDsl.http;
import static io.gatling.javaapi.http.HttpDsl.status;

import com.example.album.chaos.log.RequestRecord;
import io.gatling.javaapi.core.ChainBuilder;
import io.gatling.javaapi.core.CheckBuilder;
import io.gatling.javaapi.core.OpenInjectionStep;
import io.gatling.javaapi.core.PopulationBuilder;
import io.gatling.javaapi.core.ScenarioBuilder;
import io.gatling.javaapi.core.Session;
import io.gatling.javaapi.core.Simulation;
import io.gatling.javaapi.http.HttpProtocolBuilder;
import io.gatling.javaapi.http.HttpRequestActionBuilder;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import org.jspecify.annotations.Nullable;

/**
 * The embedded Gatling simulation: the standard mix as an open-model constant-rate injection, plus
 * the optional F8 flood. One Gatling request per scheduled arrival, never retried. Every request,
 * including one that got no response, becomes a {@link RequestRecord} written from a session hook,
 * because Gatling's own stats don't carry what the auditor and scorer need.
 *
 * <p>Gatling doesn't expose why a request failed to the session, so a request with no response is
 * classified by elapsed time: at or beyond the request timeout (minus 100 ms) it's a {@code
 * timeout}, otherwise a {@code connection_error} (refused, reset, or closed early).
 */
public final class ChaosSimulation extends Simulation {

  private static final List<CheckBuilder> CHECKS =
      List.of(
          status().saveAs("st"),
          header("Retry-After").optional().saveAs("ra"),
          jsonPath("$.code").optional().saveAs("code"),
          jsonPath("$.albumId").ofLong().optional().saveAs("newAlbumId"),
          jsonPath("$.photoId").ofLong().optional().saveAs("newPhotoId"),
          jsonPath("$.statusUrl").optional().saveAs("statusUrl"));

  private final SimulationParams params = SimulationParams.get();

  public ChaosSimulation() {
    HttpProtocolBuilder protocol =
        http.baseUrl(params.baseUrl()).shareConnections().disableFollowRedirect().disableCaching();

    List<PopulationBuilder> populations = new ArrayList<>();
    populations.add(mixScenario().injectOpen(mixInjection()).protocols(protocol));

    LoadPlan plan = params.plan();
    if (plan.floodRps() > 0) {
      populations.add(
          floodScenario("flood", cycledFloodCases())
              .injectOpen(window(plan.floodOffset(), plan.floodRps(), plan.floodDuration()))
              .protocols(protocol));
    }
    if (plan.oversizedRps() > 0) {
      populations.add(
          floodScenario("flood_oversized", constantCase(FloodCase.OVERSIZED_FILE))
              .injectOpen(window(plan.floodOffset(), plan.oversizedRps(), plan.floodDuration()))
              .protocols(protocol));
    }
    setUp(populations)
        .maxDuration(plan.total().plus(Duration.ofMillis(params.requestTimeoutMs() * 3L)));
  }

  @Override
  public void before() {
    params.startedAtMs().set(System.currentTimeMillis());
    params.started().countDown();
  }

  private OpenInjectionStep[] mixInjection() {
    return params.plan().segments().stream()
        .map(
            s ->
                s.rps() <= 0
                    ? nothingFor(s.duration())
                    : constantUsersPerSec(s.rps()).during(s.duration()))
        .toArray(OpenInjectionStep[]::new);
  }

  private static OpenInjectionStep[] window(Duration offset, double rps, Duration duration) {
    return new OpenInjectionStep[] {nothingFor(offset), constantUsersPerSec(rps).during(duration)};
  }

  // ---- standard mix ---------------------------------------------------------------------------

  private ScenarioBuilder mixScenario() {
    Iterator<Map<String, Object>> ops = params.ops();
    return scenario("standard_mix")
        .feed(ops)
        .exec(ChaosSimulation::markStart)
        .exec(
            doSwitch("#{op}")
                .on(
                    onCase("album_get")
                        .then(exec(req(http("album_get").get("/albums/#{albumId}")))),
                    onCase("album_list")
                        .then(exec(req(http("album_list").get("/albums?page=#{page}&size=20")))),
                    onCase("album_create")
                        .then(
                            exec(
                                req(
                                    http("album_create")
                                        .post("/albums")
                                        .header("Content-Type", "application/json")
                                        .body(StringBody("#{body}"))))),
                    onCase("small_upload").then(exec(upload("small_upload"))),
                    onCase("large_upload").then(exec(upload("large_upload")))))
        .exec(s -> record(s, RequestRecord.Kind.STANDARD_MIX))
        .doIf(s -> s.contains("st") && s.getInt("st") == 202 && s.contains("statusUrl"))
        .then(pollUntilFinal());
  }

  private static HttpRequestActionBuilder upload(String name) {
    return req(
        http(name)
            .post("/albums/#{albumId}/photos")
            .bodyPart(
                ByteArrayBodyPart("image", s -> Images.png(s.getLong("size")))
                    .fileName("photo.png")
                    .contentType("image/png"))
            .asMultipartForm());
  }

  private static HttpRequestActionBuilder req(HttpRequestActionBuilder b) {
    return b.check(CHECKS);
  }

  /** 202 → poll GET statusUrl every pollIntervalMs until COMPLETED/FAILED or the deadline. */
  private ChainBuilder pollUntilFinal() {
    return exec(s -> s.set("final", "").set("uploadRid", s.getString("rid")))
        .exec(
            asLongAs(
                    s ->
                        s.getString("final").isEmpty()
                            && System.currentTimeMillis() < params.pollDeadlineMs())
                .on(
                    pause(Duration.ofMillis(params.pollIntervalMs()))
                        .exec(ChaosSimulation::markStart)
                        .exec(
                            http("poll")
                                .get("#{statusUrl}")
                                .check(
                                    status().saveAs("st"),
                                    jsonPath("$.status").optional().saveAs("photoStatus")))
                        .exec(
                            s -> {
                              Session after = record(s, RequestRecord.Kind.POLL);
                              String ps =
                                  after.contains("photoStatus")
                                      ? after.getString("photoStatus")
                                      : "";
                              if ("COMPLETED".equals(ps) || "FAILED".equals(ps)) {
                                params
                                    .log()
                                    .write(
                                        new RequestRecord(
                                            RequestRecord.Kind.COMPLETION,
                                            "large_upload",
                                            after.getString("uploadRid"),
                                            after.getLong("t0"),
                                            System.currentTimeMillis(),
                                            null,
                                            ps,
                                            null,
                                            false,
                                            null,
                                            null,
                                            null,
                                            null,
                                            null,
                                            "COMPLETED".equals(ps)
                                                ? System.currentTimeMillis()
                                                : null));
                                return after.set("final", ps);
                              }
                              return after;
                            })));
  }

  // ---- F8 flood ---------------------------------------------------------------------------------

  private static Iterator<Map<String, Object>> cycledFloodCases() {
    AtomicLong n = new AtomicLong();
    return new Iterator<>() {
      @Override
      public boolean hasNext() {
        return true;
      }

      @Override
      public Map<String, Object> next() {
        long i = n.getAndIncrement();
        FloodCase c = FloodCase.CYCLED.get((int) (i % FloodCase.CYCLED.size()));
        return floodEntry(c, i);
      }
    };
  }

  private static Iterator<Map<String, Object>> constantCase(FloodCase c) {
    AtomicLong n = new AtomicLong();
    return new Iterator<>() {
      @Override
      public boolean hasNext() {
        return true;
      }

      @Override
      public Map<String, Object> next() {
        return floodEntry(c, n.getAndIncrement());
      }
    };
  }

  private static Map<String, Object> floodEntry(FloodCase c, long i) {
    Map<String, Object> m = new HashMap<>();
    m.put("op", c.key());
    m.put("rid", "flood-" + c.key() + "-" + i);
    m.put("variant", i / FloodCase.CYCLED.size() % 2);
    return m;
  }

  private ScenarioBuilder floodScenario(String name, Iterator<Map<String, Object>> cases) {
    List<Long> albums = params.albums();
    long album = albums.get(0);
    long unknown = FloodCase.UNKNOWN_ID;
    String json = "application/json";
    return scenario(name)
        .feed(cases)
        .exec(ChaosSimulation::markStart)
        .exec(
            doSwitch("#{op}")
                .on(
                    onCase("malformed_json")
                        .then(
                            exec(
                                req(
                                    http("flood")
                                        .post("/albums")
                                        .header("Content-Type", json)
                                        .body(StringBody("{\"title\":"))))),
                    onCase("missing_fields")
                        .then(
                            exec(
                                req(
                                    http("flood")
                                        .post("/albums")
                                        .header("Content-Type", json)
                                        .body(StringBody("{}"))))),
                    onCase("wrong_json_types")
                        .then(
                            exec(
                                req(
                                    http("flood")
                                        .post("/albums")
                                        .header("Content-Type", json)
                                        .body(
                                            StringBody(
                                                "{\"title\":123,\"artist\":\"A\",\"year\":\"1999\"}"))))),
                    onCase("wrong_content_type")
                        .then(
                            exec(
                                req(
                                    http("flood")
                                        .post(
                                            s ->
                                                s.getLong("variant") == 0
                                                    ? "/albums"
                                                    : "/albums/" + album + "/photos")
                                        .header(
                                            "Content-Type",
                                            s -> s.getLong("variant") == 0 ? "text/plain" : json)
                                        .body(StringBody("{}"))))),
                    onCase("empty_image")
                        .then(
                            exec(
                                req(
                                    http("flood")
                                        .post("/albums/" + album + "/photos")
                                        .bodyPart(
                                            ByteArrayBodyPart("image", new byte[0])
                                                .fileName("e.png")
                                                .contentType("image/png"))
                                        .asMultipartForm()))),
                    onCase("not_an_image")
                        .then(
                            exec(
                                req(
                                    http("flood")
                                        .post("/albums/" + album + "/photos")
                                        .bodyPart(
                                            ByteArrayBodyPart(
                                                    "image",
                                                    "definitely not a picture"
                                                        .getBytes(
                                                            java.nio.charset.StandardCharsets
                                                                .UTF_8))
                                                .fileName("x.png")
                                                .contentType("image/png"))
                                        .asMultipartForm()))),
                    onCase("missing_image_part")
                        .then(
                            exec(
                                req(
                                    http("flood")
                                        .post("/albums/" + album + "/photos")
                                        .bodyPart(StringBodyPart("other", "x"))
                                        .asMultipartForm()))),
                    onCase("oversized_file")
                        .then(
                            exec(
                                req(
                                    http("flood")
                                        .post("/albums/" + album + "/photos")
                                        .bodyPart(
                                            ByteArrayBodyPart(
                                                    "image", s -> Images.png(26L * 1024 * 1024 + 1))
                                                .fileName("big.png")
                                                .contentType("image/png"))
                                        .asMultipartForm()))),
                    onCase("unknown_album_ids")
                        .then(
                            doSwitch(s -> s.getLong("variant"))
                                .on(
                                    onCase(0L)
                                        .then(exec(req(http("flood").get("/albums/" + unknown)))),
                                    onCase(1L)
                                        .then(
                                            exec(
                                                req(
                                                    http("flood")
                                                        .put("/albums/" + unknown)
                                                        .header("Content-Type", json)
                                                        .body(
                                                            StringBody(
                                                                "{\"title\":\"T\",\"artist\":\"A\",\"year\":2000}"))))))),
                    onCase("unknown_photo_ids")
                        .then(
                            exec(
                                req(http("flood").get("/albums/" + album + "/photos/" + unknown)))),
                    onCase("non_numeric_ids")
                        .then(
                            exec(
                                req(
                                    http("flood")
                                        .get(
                                            s ->
                                                s.getLong("variant") == 0
                                                    ? "/albums/abc"
                                                    : "/albums?size=lots")))),
                    onCase("unsupported_method")
                        .then(
                            exec(
                                req(
                                    http("flood")
                                        .httpRequest("PATCH", "/albums/" + album)
                                        .header("Content-Type", json)
                                        .body(StringBody("{}")))))))
        .exec(s -> record(s, RequestRecord.Kind.FLOOD));
  }

  // ---- recording -------------------------------------------------------------------------------

  private static Session markStart(Session s) {
    return s.remove("st")
        .remove("ra")
        .remove("code")
        .remove("newAlbumId")
        .remove("newPhotoId")
        .remove("photoStatus")
        .set("t0", System.currentTimeMillis())
        .set("t0n", System.nanoTime());
  }

  private Session record(Session s, String kind) {
    long elapsedMs = (System.nanoTime() - s.getLong("t0n")) / 1_000_000;
    long start = s.getLong("t0");
    long end = start + elapsedMs;
    @Nullable Integer status = s.contains("st") ? s.getInt("st") : null;
    String errorType =
        status != null
            ? null
            : elapsedMs >= params.requestTimeoutMs() - 100
                ? RequestRecord.TIMEOUT
                : RequestRecord.CONNECTION_ERROR;
    String op = s.getString("op");
    Long size = s.contains("size") ? s.getLong("size") : null;
    Long albumId =
        s.contains("newAlbumId")
            ? Long.valueOf(s.getLong("newAlbumId"))
            : s.contains("albumId") ? Long.valueOf(s.getLong("albumId")) : null;
    params
        .log()
        .write(
            new RequestRecord(
                kind,
                kind.equals(RequestRecord.Kind.POLL) ? "poll" : op,
                s.getString("rid"),
                start,
                end,
                status,
                status != null ? RequestRecord.RESPONSE : RequestRecord.NO_RESPONSE,
                errorType,
                s.contains("ra"),
                s.contains("code") ? s.getString("code") : null,
                albumId,
                s.contains("newPhotoId") ? Long.valueOf(s.getLong("newPhotoId")) : null,
                size,
                "album_create".equals(op) && kind.equals(RequestRecord.Kind.STANDARD_MIX)
                    ? s.getString("body")
                    : null,
                null));
    return s;
  }
}
