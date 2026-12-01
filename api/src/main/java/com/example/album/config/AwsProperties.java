package com.example.album.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.net.URI;
import java.time.Duration;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * AWS client settings. {@code endpoint} and the static keys are only set for LocalStack; on AWS
 * they stay empty and the SDK uses the default region and credentials chain (ECS task role).
 */
@Validated
@ConfigurationProperties("album.aws")
public record AwsProperties(
    @NotBlank String region,
    @Nullable URI endpoint,
    @Nullable String accessKeyId,
    @Nullable String secretAccessKey,
    @NotNull @DefaultValue("2s") Duration connectionTimeout,
    @NotNull @DefaultValue("10s") Duration socketTimeout,
    @NotNull @DefaultValue("5s") Duration apiCallAttemptTimeout,
    @NotNull @DefaultValue("15s") Duration apiCallTimeout,
    @Positive @DefaultValue("3") int maxAttempts,
    @NotNull S3 s3,
    @NotNull Sqs sqs) {

  /**
   * S3 settings.
   *
   * @param publicEndpoint endpoint used in presigned URLs when clients reach S3 by a different
   *     address than the api does (e.g. LocalStack inside docker compose); defaults to {@code
   *     endpoint}
   * @param presignTtl lifetime of presigned GET URLs
   */
  public record S3(
      @NotBlank String bucket,
      @Nullable URI publicEndpoint,
      @NotNull @DefaultValue("15m") Duration presignTtl) {}

  /** SQS settings. */
  public record Sqs(@NotBlank String uploadQueueName) {}

  /** True when pointing at an emulator such as LocalStack instead of real AWS. */
  public boolean usesEndpointOverride() {
    return endpoint != null;
  }
}
