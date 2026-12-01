package com.example.album.storage;

import com.example.album.config.AwsProperties;
import org.springframework.boot.health.contributor.AbstractHealthIndicator;
import org.springframework.boot.health.contributor.Health;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.s3.S3Client;

/**
 * Reports whether the photo bucket is reachable. Exposed as {@code /actuator/health/s3}; it is
 * deliberately not part of the readiness group, so an S3 outage degrades uploads (fast 503s)
 * instead of pulling every task out of the load balancer.
 */
@Component
public class S3HealthIndicator extends AbstractHealthIndicator {

  private final S3Client s3;
  private final String bucket;

  public S3HealthIndicator(S3Client s3, AwsProperties props) {
    super("S3 health check failed");
    this.s3 = s3;
    this.bucket = props.s3().bucket();
  }

  @Override
  protected void doHealthCheck(Health.Builder builder) {
    s3.headBucket(b -> b.bucket(bucket));
    builder.up().withDetail("bucket", bucket);
  }
}
