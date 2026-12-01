package com.example.album.config;

import java.net.URI;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.awscore.client.builder.AwsClientBuilder;
import software.amazon.awssdk.awscore.retry.AwsRetryStrategy;
import software.amazon.awssdk.core.client.config.ClientOverrideConfiguration;
import software.amazon.awssdk.http.SdkHttpClient;
import software.amazon.awssdk.http.apache5.Apache5HttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.sqs.SqsClient;

/**
 * Builds the S3 and SQS clients with explicit timeouts and SDK retries (SPEC §4.6), so a slow or
 * unreachable dependency fails fast instead of tying up request threads.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AwsProperties.class)
public class AwsClientConfig {

  @Bean(destroyMethod = "close")
  SdkHttpClient awsHttpClient(AwsProperties props) {
    return Apache5HttpClient.builder()
        .connectionTimeout(props.connectionTimeout())
        .socketTimeout(props.socketTimeout())
        .build();
  }

  @Bean(destroyMethod = "close")
  S3Client s3Client(AwsProperties props, SdkHttpClient awsHttpClient) {
    var builder = S3Client.builder().httpClient(awsHttpClient);
    applyCommon(builder, props);
    // LocalStack serves buckets on a path (http://host:4566/bucket), not as virtual hosts.
    builder.forcePathStyle(props.usesEndpointOverride());
    return builder.build();
  }

  /** Presigning is local computation (no network call), so it needs no timeouts or retries. */
  @Bean(destroyMethod = "close")
  S3Presigner s3Presigner(AwsProperties props) {
    var builder =
        S3Presigner.builder()
            .region(Region.of(props.region()))
            .credentialsProvider(credentials(props))
            .serviceConfiguration(
                S3Configuration.builder()
                    .pathStyleAccessEnabled(props.usesEndpointOverride())
                    .build());
    URI endpoint =
        props.s3().publicEndpoint() != null ? props.s3().publicEndpoint() : props.endpoint();
    if (endpoint != null) {
      builder.endpointOverride(endpoint);
    }
    return builder.build();
  }

  @Bean(destroyMethod = "close")
  SqsClient sqsClient(AwsProperties props, SdkHttpClient awsHttpClient) {
    var builder = SqsClient.builder().httpClient(awsHttpClient);
    applyCommon(builder, props);
    return builder.build();
  }

  private static void applyCommon(AwsClientBuilder<?, ?> builder, AwsProperties props) {
    builder
        .region(Region.of(props.region()))
        .credentialsProvider(credentials(props))
        .overrideConfiguration(
            ClientOverrideConfiguration.builder()
                .apiCallAttemptTimeout(props.apiCallAttemptTimeout())
                .apiCallTimeout(props.apiCallTimeout())
                .retryStrategy(
                    AwsRetryStrategy.standardRetryStrategy().toBuilder()
                        .maxAttempts(props.maxAttempts())
                        .build())
                .build());
    if (props.endpoint() != null) {
      builder.endpointOverride(props.endpoint());
    }
  }

  private static AwsCredentialsProvider credentials(AwsProperties props) {
    if (props.accessKeyId() != null && props.secretAccessKey() != null) {
      return StaticCredentialsProvider.create(
          AwsBasicCredentials.create(props.accessKeyId(), props.secretAccessKey()));
    }
    return DefaultCredentialsProvider.builder().build();
  }
}
