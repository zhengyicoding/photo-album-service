package com.example.album.storage;

import com.example.album.config.AwsProperties;
import java.io.InputStream;
import java.net.URI;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/**
 * Thin wrapper over S3 for photo bytes. SDK failures (after the client's own timeouts and retries)
 * surface as {@link StorageUnavailableException}, so callers fail fast with a 503.
 */
@Component
public class S3PhotoStore {

  private static final Logger log = LoggerFactory.getLogger(S3PhotoStore.class);

  private final S3Client s3;
  private final S3Presigner presigner;
  private final String bucket;
  private final Duration presignTtl;

  public S3PhotoStore(S3Client s3, S3Presigner presigner, AwsProperties props) {
    this.s3 = s3;
    this.presigner = presigner;
    this.bucket = props.s3().bucket();
    this.presignTtl = props.s3().presignTtl();
  }

  /** Streams {@code sizeBytes} bytes to {@code key}; the stream is not buffered in memory. */
  public void put(String key, InputStream content, long sizeBytes, String contentType) {
    try {
      s3.putObject(
          b -> b.bucket(bucket).key(key).contentType(contentType).contentLength(sizeBytes),
          RequestBody.fromInputStream(content, sizeBytes));
    } catch (SdkException e) {
      throw new StorageUnavailableException("S3 put failed for " + key, e);
    }
  }

  /** Server-side copy within the bucket (CopyObject); the bytes never pass through the api. */
  public void copy(String sourceKey, String destinationKey) {
    try {
      s3.copyObject(
          b ->
              b.sourceBucket(bucket)
                  .sourceKey(sourceKey)
                  .destinationBucket(bucket)
                  .destinationKey(destinationKey));
    } catch (SdkException e) {
      throw new StorageUnavailableException(
          "S3 copy failed " + sourceKey + " -> " + destinationKey, e);
    }
  }

  /** Deletes {@code key}; deleting a missing key succeeds. */
  public void delete(String key) {
    try {
      s3.deleteObject(b -> b.bucket(bucket).key(key));
    } catch (SdkException e) {
      throw new StorageUnavailableException("S3 delete failed for " + key, e);
    }
  }

  /**
   * Delete that logs instead of throwing, for cleanup that is allowed to fail (a leftover staging
   * object is removed by the bucket lifecycle rule).
   */
  public void deleteQuietly(String key) {
    try {
      s3.deleteObject(b -> b.bucket(bucket).key(key));
    } catch (SdkException e) {
      log.warn("Could not delete {}; leaving it to the lifecycle rule", key, e);
    }
  }

  /** A time-limited GET URL for the object. Pure computation; no call to S3. */
  public URI presignGet(String key) {
    try {
      return presigner
          .presignGetObject(
              b -> b.signatureDuration(presignTtl).getObjectRequest(g -> g.bucket(bucket).key(key)))
          .url()
          .toURI();
    } catch (java.net.URISyntaxException e) {
      throw new IllegalStateException("Presigner produced an invalid URL", e);
    }
  }
}
