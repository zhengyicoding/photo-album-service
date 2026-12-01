package com.example.album.web;

import static com.example.album.TestHttp.assertProblem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.example.album.TestHttp;
import com.example.album.TestHttp.Response;
import com.example.album.TestInfrastructure;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

/** S3 failing (chaos F4 preview): uploads fail fast with 503 + Retry-After and write no row. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestInfrastructure.class)
class PhotoStorageFailureTest {

  @LocalServerPort int port;

  @Autowired JdbcTemplate jdbc;

  @MockitoBean S3Client s3;

  @Test
  void s3FailureIs503WithRetryAfterAndNoRow() {
    // S3PhotoStore uses the Consumer<Builder> overload, a default method that a mock does not
    // route.
    when(s3.putObject(
            ArgumentMatchers.<Consumer<PutObjectRequest.Builder>>any(), any(RequestBody.class)))
        .thenThrow(SdkClientException.create("connection refused"));
    TestHttp http = new TestHttp(port);
    long albumId =
        http.postJson("/albums", "{\"title\":\"T\",\"artist\":\"A\",\"year\":2000}")
            .jsonLong("$.albumId");

    MultipartBodyBuilder body = new MultipartBodyBuilder();
    byte[] jpeg = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0, 1, 2};
    body.part(
            "image",
            new ByteArrayResource(jpeg) {
              @Override
              public String getFilename() {
                return "a.jpg";
              }
            })
        .contentType(MediaType.IMAGE_JPEG);
    Response r =
        http.send(
            HttpMethod.POST,
            "/albums/" + albumId + "/photos",
            body.build(),
            MediaType.MULTIPART_FORM_DATA);

    assertProblem(r, 503, "STORAGE_UNAVAILABLE");
    assertThat(r.headers().getFirst("Retry-After")).isEqualTo("1");
    assertThat(jdbc.queryForObject("SELECT count(*) FROM photo", Long.class)).isZero();
  }
}
