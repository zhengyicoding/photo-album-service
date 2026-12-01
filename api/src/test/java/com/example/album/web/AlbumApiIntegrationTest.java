package com.example.album.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.album.TestInfrastructure;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.client.RestClient;

/** M2 acceptance: every album endpoint and its error cases against a real Postgres. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestInfrastructure.class)
class AlbumApiIntegrationTest {

  private static final String VALID =
      """
      {"title":"Kind of Blue","artist":"Miles Davis","year":1959,"description":"Modal jazz"}
      """;

  @LocalServerPort int port;

  @Autowired JdbcTemplate jdbc;

  /** Status, headers, and raw body of a response; never throws on 4xx/5xx. */
  record Response(int status, HttpHeaders headers, String body) {
    @SuppressWarnings("TypeParameterUnusedInFormals") // same contract as JsonPath.read
    <T> T json(String path) {
      return JsonPath.read(body, path);
    }

    @Nullable String contentType() {
      MediaType type = headers.getContentType();
      return type == null ? null : type.toString();
    }
  }

  @BeforeEach
  void cleanDatabase() {
    jdbc.execute("TRUNCATE photo, album");
  }

  Response send(HttpMethod method, String path, @Nullable String body, @Nullable String type) {
    var spec = RestClient.create("http://localhost:" + port).method(method).uri(path);
    if (body != null) {
      spec.body(body);
    }
    if (type != null) {
      spec.header(HttpHeaders.CONTENT_TYPE, type);
    }
    return spec.exchange(
        (req, res) -> {
          byte[] bytes = res.getBody().readAllBytes();
          return new Response(
              res.getStatusCode().value(),
              res.getHeaders(),
              new String(bytes, StandardCharsets.UTF_8));
        });
  }

  Response get(String path) {
    return send(HttpMethod.GET, path, null, null);
  }

  Response postJson(String path, String body) {
    return send(HttpMethod.POST, path, body, MediaType.APPLICATION_JSON_VALUE);
  }

  Response putJson(String path, String body) {
    return send(HttpMethod.PUT, path, body, MediaType.APPLICATION_JSON_VALUE);
  }

  long createAlbum(String title) {
    Response r =
        postJson("/albums", "{\"title\":\"" + title + "\",\"artist\":\"A\",\"year\":2000}");
    assertThat(r.status()).isEqualTo(201);
    return ((Number) r.json("$.albumId")).longValue();
  }

  static void assertProblem(Response r, int status, String code) {
    assertThat(r.status()).isEqualTo(status);
    assertThat(r.contentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    assertThat(r.<Integer>json("$.status")).isEqualTo(status);
    assertThat(r.<String>json("$.code")).isEqualTo(code);
    assertThat(r.<String>json("$.title")).isNotBlank();
    assertThat(r.body()).doesNotContain("Exception").doesNotContain("at com.");
  }

  @Nested
  class Create {

    @Test
    void returns201WithIdAndLocation() {
      Response r = postJson("/albums", VALID);
      assertThat(r.status()).isEqualTo(201);
      long id = ((Number) r.json("$.albumId")).longValue();
      assertThat(r.headers().getLocation()).hasToString("/albums/" + id);
    }

    @Test
    void descriptionIsOptional() {
      Response r = postJson("/albums", "{\"title\":\"T\",\"artist\":\"A\",\"year\":2001}");
      assertThat(r.status()).isEqualTo(201);
    }

    @Test
    void missingAndBlankFieldsAreReportedPerField() {
      Response r = postJson("/albums", "{\"title\":\"  \",\"description\":\"x\"}");
      assertProblem(r, 400, "VALIDATION_FAILED");
      List<String> fields = r.json("$.errors[*].field");
      assertThat(fields).containsExactlyInAnyOrder("title", "artist", "year");
    }

    @Test
    void yearOutOfRangeIsRejected() {
      Response r = postJson("/albums", "{\"title\":\"T\",\"artist\":\"A\",\"year\":1700}");
      assertProblem(r, 400, "VALIDATION_FAILED");
      assertThat(r.<List<String>>json("$.errors[*].field")).containsExactly("year");
    }

    @Test
    void overlongFieldsAreRejected() {
      String longTitle = "x".repeat(201);
      String longDescription = "y".repeat(2001);
      Response r =
          postJson(
              "/albums",
              "{\"title\":\""
                  + longTitle
                  + "\",\"artist\":\"A\",\"year\":2000,\"description\":\""
                  + longDescription
                  + "\"}");
      assertProblem(r, 400, "VALIDATION_FAILED");
      assertThat(r.<List<String>>json("$.errors[*].field"))
          .containsExactlyInAnyOrder("title", "description");
    }

    @Test
    void malformedJsonIs400() {
      assertProblem(postJson("/albums", "{\"title\": "), 400, "MALFORMED_BODY");
    }

    @Test
    void wrongJsonTypeIs400() {
      Response r = postJson("/albums", "{\"title\":\"T\",\"artist\":\"A\",\"year\":\"soon\"}");
      assertProblem(r, 400, "MALFORMED_BODY");
    }

    @Test
    void emptyBodyIs400() {
      assertProblem(postJson("/albums", ""), 400, "MALFORMED_BODY");
    }

    @Test
    void wrongContentTypeIs415() {
      Response r = send(HttpMethod.POST, "/albums", VALID, MediaType.TEXT_PLAIN_VALUE);
      assertProblem(r, 415, "UNSUPPORTED_MEDIA_TYPE");
    }
  }

  @Nested
  class Read {

    @Test
    void returnsStoredFields() {
      long id = ((Number) postJson("/albums", VALID).json("$.albumId")).longValue();
      Response r = get("/albums/" + id);
      assertThat(r.status()).isEqualTo(200);
      Map<String, Object> album = r.json("$");
      assertThat(album)
          .containsEntry("title", "Kind of Blue")
          .containsEntry("artist", "Miles Davis")
          .containsEntry("year", 1959)
          .containsEntry("description", "Modal jazz")
          .containsKey("createdAt");
      assertThat(((Number) album.get("albumId")).longValue()).isEqualTo(id);
    }

    @Test
    void unknownIdIs404() {
      Response r = get("/albums/987654321");
      assertProblem(r, 404, "ALBUM_NOT_FOUND");
      assertThat(r.<String>json("$.instance")).isEqualTo("/albums/987654321");
    }

    @Test
    void nonNumericIdIs400() {
      assertProblem(get("/albums/abc"), 400, "BAD_REQUEST");
    }

    @Test
    void unknownPathIs404() {
      assertProblem(get("/nope"), 404, "NOT_FOUND");
    }

    @Test
    void unsupportedMethodIs405() {
      assertProblem(
          send(HttpMethod.PATCH, "/albums/1", VALID, "application/json"),
          405,
          "METHOD_NOT_ALLOWED");
    }
  }

  @Nested
  class ListAlbums {

    @Test
    void pagesInIdOrderWithHasNext() {
      long a = createAlbum("a");
      long b = createAlbum("b");
      long c = createAlbum("c");

      Response first = get("/albums?page=0&size=2");
      assertThat(first.status()).isEqualTo(200);
      assertThat(first.<List<Number>>json("$.items[*].albumId"))
          .extracting(Number::longValue)
          .containsExactly(a, b);
      assertThat(first.<Boolean>json("$.hasNext")).isTrue();
      assertThat(first.<Integer>json("$.page")).isZero();
      assertThat(first.<Integer>json("$.size")).isEqualTo(2);

      Response second = get("/albums?page=1&size=2");
      assertThat(second.<List<Number>>json("$.items[*].albumId"))
          .extracting(Number::longValue)
          .containsExactly(c);
      assertThat(second.<Boolean>json("$.hasNext")).isFalse();
    }

    @Test
    void exactlyFullPageHasNoNext() {
      createAlbum("a");
      createAlbum("b");
      assertThat(get("/albums?size=2").<Boolean>json("$.hasNext")).isFalse();
    }

    @Test
    void defaultsToFirstPageOfTwenty() {
      Response r = get("/albums");
      assertThat(r.status()).isEqualTo(200);
      assertThat(r.<Integer>json("$.page")).isZero();
      assertThat(r.<Integer>json("$.size")).isEqualTo(20);
      assertThat(r.<List<Object>>json("$.items")).isEmpty();
    }

    @Test
    void pageBeyondEndIsEmpty() {
      createAlbum("a");
      Response r = get("/albums?page=50&size=10");
      assertThat(r.status()).isEqualTo(200);
      assertThat(r.<List<Object>>json("$.items")).isEmpty();
      assertThat(r.<Boolean>json("$.hasNext")).isFalse();
    }

    @Test
    void invalidPagingParamsAre400() {
      for (String query : List.of("page=-1", "size=0", "size=101")) {
        Response r = get("/albums?" + query);
        assertProblem(r, 400, "VALIDATION_FAILED");
        assertThat(r.<List<String>>json("$.errors[*].field")).hasSize(1);
      }
      assertProblem(get("/albums?size=lots"), 400, "BAD_REQUEST");
    }
  }

  @Nested
  class Update {

    @Test
    void replacesAllFields() {
      long id = ((Number) postJson("/albums", VALID).json("$.albumId")).longValue();
      Response r =
          putJson("/albums/" + id, "{\"title\":\"New\",\"artist\":\"Other\",\"year\":2020}");
      assertThat(r.status()).isEqualTo(200);
      assertThat(r.<String>json("$.title")).isEqualTo("New");
      assertThat(r.<Object>json("$.description")).isNull();

      Response reread = get("/albums/" + id);
      assertThat(reread.<String>json("$.artist")).isEqualTo("Other");
      assertThat(reread.<Integer>json("$.year")).isEqualTo(2020);
    }

    @Test
    void unknownIdIs404() {
      assertProblem(putJson("/albums/987654321", VALID), 404, "ALBUM_NOT_FOUND");
    }

    @Test
    void invalidBodyIs400AndLeavesAlbumUnchanged() {
      long id = ((Number) postJson("/albums", VALID).json("$.albumId")).longValue();
      assertProblem(putJson("/albums/" + id, "{\"title\":\"\"}"), 400, "VALIDATION_FAILED");
      assertThat(get("/albums/" + id).<String>json("$.title")).isEqualTo("Kind of Blue");
    }
  }

  @Nested
  class Delete {

    @Test
    void returns204ThenAlbumIsGone() {
      long id = createAlbum("gone");
      assertThat(send(HttpMethod.DELETE, "/albums/" + id, null, null).status()).isEqualTo(204);
      assertProblem(get("/albums/" + id), 404, "ALBUM_NOT_FOUND");
    }

    @Test
    void unknownIdIs404() {
      assertProblem(
          send(HttpMethod.DELETE, "/albums/987654321", null, null), 404, "ALBUM_NOT_FOUND");
    }

    @Test
    void albumWithPhotosIs409() {
      long id = createAlbum("has photos");
      jdbc.update(
          "INSERT INTO photo (album_id, s3_key, size_bytes, content_type, status)"
              + " VALUES (?, 'photos/x', 1, 'image/jpeg', 'COMPLETED')",
          id);
      assertProblem(send(HttpMethod.DELETE, "/albums/" + id, null, null), 409, "ALBUM_HAS_PHOTOS");
      assertThat(get("/albums/" + id).status()).isEqualTo(200);
    }
  }

  @Nested
  class RequestIds {

    @Test
    void generatesIdWhenAbsent() {
      assertThat(get("/albums").headers().getFirst("X-Request-Id")).isNotBlank();
    }

    @Test
    void echoesWellFormedIncomingId() {
      Response r =
          RestClient.create("http://localhost:" + port)
              .get()
              .uri("/albums")
              .header("X-Request-Id", "load-test-42")
              .exchange(
                  (req, res) -> new Response(res.getStatusCode().value(), res.getHeaders(), ""));
      assertThat(r.headers().getFirst("X-Request-Id")).isEqualTo("load-test-42");
    }

    @Test
    void replacesUnsafeIncomingId() {
      Response r =
          RestClient.create("http://localhost:" + port)
              .get()
              .uri("/albums")
              .header("X-Request-Id", "bad id\twith spaces")
              .exchange(
                  (req, res) -> new Response(res.getStatusCode().value(), res.getHeaders(), ""));
      assertThat(r.headers().getFirst("X-Request-Id")).isNotEqualTo("bad id\twith spaces");
    }
  }

  @Test
  void schemaUsesBlockSizedSequencesForHiLo() {
    List<Long> increments =
        jdbc.queryForList(
            "SELECT increment_by FROM pg_sequences"
                + " WHERE sequencename IN ('album_id_seq', 'photo_id_seq')",
            Long.class);
    assertThat(increments).containsExactly(1000L, 1000L);
  }
}
