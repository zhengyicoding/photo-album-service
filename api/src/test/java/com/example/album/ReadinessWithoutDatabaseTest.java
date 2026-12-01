package com.example.album;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.web.client.RestClient;

/**
 * With the database unreachable the app still starts and stays live, but readiness is DOWN so a
 * load balancer stops routing to it. Hikari's 2 s connection timeout keeps the probe fast.
 *
 * <p>Flyway is disabled here because it needs the DB at startup; this test is about a running task
 * losing its database (chaos scenario F2), not about cold starts.
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      "spring.datasource.url=jdbc:postgresql://127.0.0.1:1/album",
      "spring.datasource.username=album",
      "spring.datasource.password=album",
      "spring.flyway.enabled=false",
      "album.aws.endpoint=http://127.0.0.1:1",
      "album.aws.access-key-id=test",
      "album.aws.secret-access-key=test",
      "album.aws.s3.bucket=unused",
      "album.aws.sqs.upload-queue-name=unused"
    })
class ReadinessWithoutDatabaseTest {

  @LocalServerPort int port;

  private int status(String path) {
    return RestClient.create("http://localhost:" + port)
        .get()
        .uri(path)
        .exchange((req, res) -> res.getStatusCode().value());
  }

  @Test
  void livenessStaysUp() {
    assertThat(status("/actuator/health/liveness")).isEqualTo(200);
  }

  @Test
  void requestsNeedingTheDatabaseFailFastWith503() {
    long start = System.nanoTime();
    assertThat(status("/albums/1")).isEqualTo(503);
    assertThat(System.nanoTime() - start).isLessThan(5_000_000_000L);
  }

  @Test
  void readinessIsDown() {
    long start = System.nanoTime();
    assertThat(status("/actuator/health/readiness")).isEqualTo(503);
    assertThat(System.nanoTime() - start).isLessThan(5_000_000_000L);
  }
}
