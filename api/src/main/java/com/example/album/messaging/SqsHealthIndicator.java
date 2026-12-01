package com.example.album.messaging;

import com.example.album.config.AwsProperties;
import org.springframework.boot.health.contributor.AbstractHealthIndicator;
import org.springframework.boot.health.contributor.Health;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.sqs.SqsClient;

/**
 * Reports whether the upload queue is reachable. Exposed as {@code /actuator/health/sqs}; not part
 * of readiness, for the same reason as the S3 indicator.
 */
@Component
public class SqsHealthIndicator extends AbstractHealthIndicator {

  private final SqsClient sqs;
  private final String queueName;

  public SqsHealthIndicator(SqsClient sqs, AwsProperties props) {
    super("SQS health check failed");
    this.sqs = sqs;
    this.queueName = props.sqs().uploadQueueName();
  }

  @Override
  protected void doHealthCheck(Health.Builder builder) {
    String url = sqs.getQueueUrl(b -> b.queueName(queueName)).queueUrl();
    builder.up().withDetail("queueUrl", url);
  }
}
