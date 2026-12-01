package com.example.album.chaos.load;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.album.chaos.log.NdjsonLog;
import com.example.album.chaos.log.RequestRecord;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The embedded Gatling driver against stub servers: one attempt per request (no retries), and
 * requests that get no response are logged as rows with their error type.
 */
class GatlingRunnerTest {

  @TempDir Path dir;

  /** Exactly one album_get arrival (1 user/s for 1 s). */
  List<RequestRecord> runOne(String baseUrl, int timeoutMs) {
    Path file = dir.resolve("requests.ndjson");
    NdjsonLog log = new NdjsonLog(file);
    OpFeeder ops = new OpFeeder(1, Map.of("album_get", 1), List.of(1001L), "t");
    SimulationParams params =
        new SimulationParams(
            baseUrl,
            LoadPlan.of(List.of(new LoadPlan.Segment(1, Duration.ofSeconds(1)))),
            ops,
            List.of(1001L),
            log,
            timeoutMs,
            100,
            System.currentTimeMillis() + 60_000,
            new CountDownLatch(1),
            new AtomicLong());
    assertThat(GatlingRunner.run(params, dir.resolve("gatling"))).isZero();
    log.close();
    return NdjsonLog.read(file, RequestRecord.class);
  }

  @Test
  void a503IsSentExactlyOnceAndLoggedAsReceived() throws IOException {
    AtomicInteger hits = new AtomicInteger();
    HttpServer server =
        HttpServer.create(new InetSocketAddress(java.net.InetAddress.getLoopbackAddress(), 0), 0);
    server.createContext(
        "/",
        ex -> {
          hits.incrementAndGet();
          byte[] body =
              "{\"status\":503,\"code\":\"DATABASE_UNAVAILABLE\"}".getBytes(StandardCharsets.UTF_8);
          ex.getResponseHeaders().add("Retry-After", "1");
          ex.getResponseHeaders().add("Content-Type", "application/problem+json");
          ex.sendResponseHeaders(503, body.length);
          ex.getResponseBody().write(body);
          ex.close();
        });
    server.start();
    try {
      List<RequestRecord> rows =
          runOne("http://127.0.0.1:" + server.getAddress().getPort(), 10_000);
      assertThat(hits.get()).as("requests received by the server").isEqualTo(1);
      assertThat(rows).hasSize(1);
      RequestRecord r = rows.get(0);
      assertThat(r.status()).isEqualTo(503);
      assertThat(r.retryAfter()).isTrue();
      assertThat(r.code()).isEqualTo("DATABASE_UNAVAILABLE");
      assertThat(r.kind()).isEqualTo(RequestRecord.Kind.STANDARD_MIX);
      assertThat(r.op()).isEqualTo("album_get");
    } finally {
      server.stop(0);
    }
  }

  @Test
  void timeoutIsLoggedAsNoResponseWithErrorType() throws IOException {
    HttpServer server =
        HttpServer.create(new InetSocketAddress(java.net.InetAddress.getLoopbackAddress(), 0), 0);
    server.createContext(
        "/",
        ex -> {
          try {
            Thread.sleep(5_000); // longer than the 1.5 s timeout used here
          } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
          }
          ex.close();
        });
    server.start();
    try {
      List<RequestRecord> rows = runOne("http://127.0.0.1:" + server.getAddress().getPort(), 1_500);
      assertThat(rows).hasSize(1);
      RequestRecord r = rows.get(0);
      assertThat(r.status()).isNull();
      assertThat(r.outcome()).isEqualTo(RequestRecord.NO_RESPONSE);
      assertThat(r.errorType()).isEqualTo(RequestRecord.TIMEOUT);
      assertThat(r.latencyMs()).isGreaterThanOrEqualTo(1_400);
    } finally {
      server.stop(0);
    }
  }

  @Test
  void connectionResetIsLoggedAsNoResponseWithErrorType() throws Exception {
    ServerSocket ss = new ServerSocket(0);
    {
      Thread acceptor =
          Thread.ofVirtual()
              .start(
                  () -> {
                    while (!ss.isClosed()) {
                      try {
                        Socket s = ss.accept();
                        s.setSoLinger(true, 0); // close with RST
                        s.close();
                      } catch (IOException e) {
                        return;
                      }
                    }
                  });
      List<RequestRecord> rows = runOne("http://127.0.0.1:" + ss.getLocalPort(), 10_000);
      assertThat(rows).hasSize(1);
      RequestRecord r = rows.get(0);
      assertThat(r.status()).isNull();
      assertThat(r.outcome()).isEqualTo(RequestRecord.NO_RESPONSE);
      assertThat(r.errorType()).isEqualTo(RequestRecord.CONNECTION_ERROR);
      assertThat(r.latencyMs()).isLessThan(5_000);
      ss.close();
      acceptor.join(1_000);
    }
  }

  @Test
  void requestTimeoutIsSetExplicitlyTo10Seconds() throws IOException {
    String conf =
        Files.readString(Path.of("src/main/resources/gatling.conf"), StandardCharsets.UTF_8);
    assertThat(conf).contains("requestTimeout = 10000");
    assertThat(com.example.album.chaos.rubric.Rubric.load(Path.of("rubric.yaml")).clientTimeoutMs())
        .isEqualTo(10_000);
  }
}
