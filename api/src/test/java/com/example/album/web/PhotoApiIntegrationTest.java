package com.example.album.web;

import static com.example.album.TestHttp.assertProblem;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.album.TestHttp;
import com.example.album.TestHttp.Response;
import com.example.album.TestInfrastructure;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Random;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.jdbc.core.JdbcTemplate;
import software.amazon.awssdk.services.s3.S3Client;

/** M3 acceptance: sync upload to S3 (LocalStack), metadata row, presigned GET URL. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestInfrastructure.class)
class PhotoApiIntegrationTest {

  @LocalServerPort int port;

  @Autowired JdbcTemplate jdbc;

  @Autowired S3Client s3;

  TestHttp http;
  long albumId;

  @BeforeEach
  void setUp() {
    http = new TestHttp(port);
    jdbc.execute("TRUNCATE photo, album");
    albumId =
        http.postJson("/albums", "{\"title\":\"T\",\"artist\":\"A\",\"year\":2000}")
            .jsonLong("$.albumId");
  }

  /** A PNG signature followed by random bytes: enough for format detection. */
  static byte[] png(int size, long seed) {
    byte[] data = new byte[size];
    new Random(seed).nextBytes(data);
    byte[] magic = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
    System.arraycopy(magic, 0, data, 0, magic.length);
    return data;
  }

  Response upload(long album, byte[] content, String declaredType) {
    MultipartBodyBuilder body = new MultipartBodyBuilder();
    body.part(
            "image",
            new ByteArrayResource(content) {
              @Override
              public String getFilename() {
                return "photo.bin";
              }
            })
        .contentType(MediaType.parseMediaType(declaredType));
    return http.send(
        HttpMethod.POST,
        "/albums/" + album + "/photos",
        body.build(),
        MediaType.MULTIPART_FORM_DATA);
  }

  byte[] s3Object(String key) {
    return s3.getObjectAsBytes(b -> b.bucket(TestInfrastructure.BUCKET).key(key)).asByteArray();
  }

  long photoRows() {
    Long n = jdbc.queryForObject("SELECT count(*) FROM photo", Long.class);
    return n == null ? 0 : n;
  }

  @Test
  void uploadStoresObjectAndMetadataAndReturnsWorkingPresignedUrl() throws Exception {
    byte[] content = png(200_000, 1);

    Response created = upload(albumId, content, "image/png");
    assertThat(created.status()).as(created.body()).isEqualTo(201);
    long photoId = created.jsonLong("$.photoId");
    assertThat(created.headers().getLocation())
        .hasToString("/albums/" + albumId + "/photos/" + photoId);

    // The object is at the final key with exactly the uploaded bytes.
    assertThat(s3Object("photos/" + albumId + "/" + photoId)).isEqualTo(content);
    // The staging copy was cleaned up.
    assertThat(
            s3.listObjectsV2(b -> b.bucket(TestInfrastructure.BUCKET).prefix("staging/"))
                .keyCount())
        .isZero();

    // Metadata reflects the upload.
    Response meta = http.get("/albums/" + albumId + "/photos/" + photoId);
    assertThat(meta.status()).isEqualTo(200);
    assertThat(meta.<String>json("$.status")).isEqualTo("COMPLETED");
    assertThat(meta.<String>json("$.contentType")).isEqualTo("image/png");
    assertThat(meta.jsonLong("$.sizeBytes")).isEqualTo(content.length);
    assertThat(meta.jsonLong("$.albumId")).isEqualTo(albumId);

    // The presigned URL serves the same bytes without credentials.
    String url = meta.json("$.url");
    HttpResponse<byte[]> fetched =
        HttpClient.newHttpClient()
            .send(
                HttpRequest.newBuilder(URI.create(url)).build(),
                HttpResponse.BodyHandlers.ofByteArray());
    assertThat(fetched.statusCode()).isEqualTo(200);
    assertThat(fetched.body()).isEqualTo(content);
  }

  @Test
  void formatComesFromBytesNotDeclaredType() {
    Response created = upload(albumId, png(1_000, 2), "application/octet-stream");
    assertThat(created.status()).isEqualTo(201);
    long photoId = created.jsonLong("$.photoId");
    assertThat(http.get("/albums/" + albumId + "/photos/" + photoId).<String>json("$.contentType"))
        .isEqualTo("image/png");
  }

  @Test
  void nonImageIs415AndStoresNothing() {
    byte[] text = "definitely not a picture".getBytes(StandardCharsets.UTF_8);
    assertProblem(upload(albumId, text, "image/png"), 415, "UNSUPPORTED_IMAGE_TYPE");
    assertThat(photoRows()).isZero();
    assertThat(
            s3.listObjectsV2(b -> b.bucket(TestInfrastructure.BUCKET).prefix("photos/" + albumId))
                .keyCount())
        .isZero();
  }

  @Test
  void emptyFileIs400() {
    assertProblem(upload(albumId, new byte[0], "image/png"), 400, "EMPTY_IMAGE");
  }

  @Test
  void missingImagePartIs400() {
    MultipartBodyBuilder body = new MultipartBodyBuilder();
    body.part("other", "x");
    Response r =
        http.send(
            HttpMethod.POST,
            "/albums/" + albumId + "/photos",
            body.build(),
            MediaType.MULTIPART_FORM_DATA);
    assertProblem(r, 400, "BAD_REQUEST");
  }

  @Test
  void nonMultipartRequestIs415() {
    assertProblem(
        http.postJson("/albums/" + albumId + "/photos", "{}"), 415, "UNSUPPORTED_MEDIA_TYPE");
  }

  @Test
  void oversizedFileIs413() {
    // max-file-size is 25 MB.
    assertProblem(
        upload(albumId, png(25 * 1024 * 1024 + 1, 3), "image/png"), 413, "PAYLOAD_TOO_LARGE");
    assertThat(photoRows()).isZero();
  }

  @Test
  void unknownAlbumIs404() {
    assertProblem(upload(987654321, png(100, 4), "image/png"), 404, "ALBUM_NOT_FOUND");
    assertThat(photoRows()).isZero();
  }

  @Test
  void unknownPhotoIs404() {
    assertProblem(http.get("/albums/" + albumId + "/photos/987654321"), 404, "PHOTO_NOT_FOUND");
  }

  @Test
  void photoIsNotVisibleThroughAnotherAlbum() {
    long photoId = upload(albumId, png(100, 5), "image/png").jsonLong("$.photoId");
    long otherAlbum =
        http.postJson("/albums", "{\"title\":\"O\",\"artist\":\"A\",\"year\":2000}")
            .jsonLong("$.albumId");
    assertProblem(http.get("/albums/" + otherAlbum + "/photos/" + photoId), 404, "PHOTO_NOT_FOUND");
  }
}
