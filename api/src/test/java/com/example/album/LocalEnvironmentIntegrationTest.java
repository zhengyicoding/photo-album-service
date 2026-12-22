package com.example.album;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.web.client.RestClient;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.QueueAttributeName;

/** M1 acceptance: the app connects to Postgres, S3 and SQS and reports ready. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestInfrastructure.class)
class LocalEnvironmentIntegrationTest {

  @LocalServerPort int port;

  @Autowired SqsClient sqs;

  private String get(String path) {
    return RestClient.create("http://localhost:" + port)
        .get()
        .uri(path)
        .retrieve()
        .body(String.class);
  }

  @Test
  void livenessIsUp() {
    assertThat(get("/actuator/health/liveness")).contains("\"status\":\"UP\"");
  }

  @Test
  void readinessIsUpWhenDatabaseIsReachable() {
    assertThat(get("/actuator/health/readiness")).contains("\"status\":\"UP\"");
  }

  @Test
  void databaseIsReachable() {
    assertThat(get("/actuator/health/db")).contains("\"status\":\"UP\"");
  }

  @Test
  void s3BucketIsReachable() {
    assertThat(get("/actuator/health/s3")).contains("\"status\":\"UP\"");
  }

  @Test
  void uploadQueueIsReachable() {
    assertThat(get("/actuator/health/sqs")).contains("\"status\":\"UP\"");
  }

  @Test
  void uploadQueueRedrivesToDeadLetterQueueAfterFiveReceives() {
    String url = sqs.getQueueUrl(b -> b.queueName(TestInfrastructure.UPLOAD_QUEUE)).queueUrl();
    String redrive =
        sqs.getQueueAttributes(
                b -> b.queueUrl(url).attributeNames(QueueAttributeName.REDRIVE_POLICY))
            .attributes()
            .get(QueueAttributeName.REDRIVE_POLICY);
    assertThat(redrive).contains("photo-uploads-dlq").contains("\"maxReceiveCount\":\"5\"");
  }

  @Test
  void hikariPoolMetricsAreExposed() {
    assertThat(get("/actuator/metrics/hikaricp.connections.pending"))
        .contains("\"name\":\"hikaricp.connections.pending\"");
    assertThat(get("/actuator/metrics/hikaricp.connections.timeout"))
        .contains("\"name\":\"hikaricp.connections.timeout\"");
  }

  @Test
  void statementExecutionsAreCounted() {
    get("/albums"); // at least one SELECT through the pool (the db health check uses isValid())
    assertThat(get("/actuator/metrics/album.db.statements"))
        .contains("\"name\":\"album.db.statements\"")
        .contains("\"tag\":\"type\"");
  }
}
