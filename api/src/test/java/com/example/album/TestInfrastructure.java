package com.example.album;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.localstack.LocalStackContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.MountableFile;

/**
 * Postgres + LocalStack containers matching docker/docker-compose.yml. LocalStack runs the same
 * init script as compose, so tests exercise the real bucket/queue/DLQ setup. Spring caches the
 * context, so the containers start once per test JVM and are shared by every test that imports this
 * class.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestInfrastructure {

  public static final String BUCKET = "album-photos";
  public static final String UPLOAD_QUEUE = "photo-uploads";

  @Bean
  @ServiceConnection
  PostgreSQLContainer postgres() {
    return new PostgreSQLContainer(DockerImageName.parse("postgres:16.16"));
  }

  @Bean
  @SuppressWarnings("resource") // lifecycle is managed by the Spring context
  LocalStackContainer localStack() {
    return new LocalStackContainer(DockerImageName.parse("localstack/localstack:4.14"))
        .withServices("s3", "sqs")
        // Enforce SigV4 on presigned URLs (LocalStack skips it by default), as AWS does.
        .withEnv("S3_SKIP_SIGNATURE_VALIDATION", "0")
        .withEnv("PHOTOS_BUCKET", BUCKET)
        .withEnv("UPLOAD_QUEUE_NAME", UPLOAD_QUEUE)
        .withCopyFileToContainer(
            MountableFile.forHostPath("../docker/localstack/init-aws.sh", 0755),
            "/etc/localstack/init/ready.d/init-aws.sh")
        .waitingFor(Wait.forLogMessage(".*album-store init:.*\\n", 1));
  }

  @Bean
  DynamicPropertyRegistrar localStackProperties(LocalStackContainer localStack) {
    return registry -> {
      registry.add("album.aws.endpoint", localStack::getEndpoint);
      registry.add("album.aws.region", localStack::getRegion);
      registry.add("album.aws.access-key-id", localStack::getAccessKey);
      registry.add("album.aws.secret-access-key", localStack::getSecretKey);
      registry.add("album.aws.s3.bucket", () -> BUCKET);
      registry.add("album.aws.sqs.upload-queue-name", () -> UPLOAD_QUEUE);
    };
  }
}
