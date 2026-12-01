package com.example.album.chaos.health;

import com.example.album.chaos.infra.Compose;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * definitions.health_probe: readiness through the load balancer and on every api replica, polled
 * every 1 s (each probe a single attempt with a 2 s timeout) until all are ready or 60 s pass.
 */
public final class HealthProbe {

  /** Outcome of one probe session, recorded in the report. */
  public record Result(boolean ready, long millisToReady, Map<String, Integer> lastStatus) {}

  private static final Duration PROBE_TIMEOUT = Duration.ofSeconds(2);
  private static final String PATH = "/actuator/health/readiness";

  private final String baseUrl;
  private final Compose compose;
  private final List<String> replicas;
  private final HttpClient http = HttpClient.newBuilder().connectTimeout(PROBE_TIMEOUT).build();

  public HealthProbe(String baseUrl, Compose compose, List<String> replicas) {
    this.baseUrl = baseUrl;
    this.compose = compose;
    this.replicas = List.copyOf(replicas);
  }

  public Result awaitReady(Duration budget) {
    long start = System.currentTimeMillis();
    Map<String, Integer> last = new LinkedHashMap<>();
    while (true) {
      last.clear();
      last.put("lb", probeLoadBalancer());
      for (String replica : replicas) {
        last.put(replica, probeReplica(replica));
      }
      boolean ready = last.values().stream().allMatch(s -> s == 200);
      long elapsed = System.currentTimeMillis() - start;
      if (ready || elapsed >= budget.toMillis()) {
        return new Result(ready, elapsed, Map.copyOf(last));
      }
      try {
        Thread.sleep(1_000);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        return new Result(false, elapsed, Map.copyOf(last));
      }
    }
  }

  /** Readiness of one replica (inside its container), e.g. after restarting it. */
  public boolean awaitReplicaReady(String replica, Duration budget) {
    long deadline = System.currentTimeMillis() + budget.toMillis();
    while (System.currentTimeMillis() < deadline) {
      if (probeReplica(replica) == 200) {
        return true;
      }
      try {
        Thread.sleep(500);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        return false;
      }
    }
    return false;
  }

  private int probeLoadBalancer() {
    try {
      HttpRequest req =
          HttpRequest.newBuilder(URI.create(baseUrl + PATH)).timeout(PROBE_TIMEOUT).GET().build();
      return http.send(req, HttpResponse.BodyHandlers.discarding()).statusCode();
    } catch (java.io.IOException e) {
      return -1;
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      return -1;
    }
  }

  private int probeReplica(String replica) {
    Compose.Result r =
        compose.run(
            Duration.ofSeconds(10),
            "exec",
            "-T",
            replica,
            "curl",
            "-s",
            "-o",
            "/dev/null",
            "-w",
            "%{http_code}",
            "-m",
            "2",
            "http://localhost:8080" + PATH);
    try {
      return Integer.parseInt(r.output().trim());
    } catch (NumberFormatException e) {
      return -1;
    }
  }
}
