package com.example.album;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

/** Minimal HTTP client for integration tests: never throws on 4xx/5xx, exposes raw responses. */
public final class TestHttp {

  /** Status, headers, and raw body of a response. */
  @SuppressWarnings("ArrayRecordComponent") // test-only value holder; never compared or hashed
  public record Response(int status, HttpHeaders headers, byte[] bytes) {

    public String body() {
      return new String(bytes, StandardCharsets.UTF_8);
    }

    @SuppressWarnings("TypeParameterUnusedInFormals") // same contract as JsonPath.read
    public <T> T json(String path) {
      return JsonPath.read(body(), path);
    }

    public long jsonLong(String path) {
      return ((Number) JsonPath.read(body(), path)).longValue();
    }

    public @Nullable String contentType() {
      MediaType type = headers.getContentType();
      return type == null ? null : type.toString();
    }
  }

  private final RestClient client;

  public TestHttp(int port) {
    this.client = RestClient.create("http://localhost:" + port);
  }

  public Response send(
      HttpMethod method, String path, @Nullable Object body, @Nullable MediaType type) {
    var spec = client.method(method).uri(path);
    if (type != null) {
      spec.contentType(type);
    }
    if (body != null) {
      spec.body(body);
    }
    return spec.exchange(
        (req, res) ->
            new Response(
                res.getStatusCode().value(), res.getHeaders(), res.getBody().readAllBytes()));
  }

  public Response get(String path) {
    return send(HttpMethod.GET, path, null, null);
  }

  public Response postJson(String path, String json) {
    return send(HttpMethod.POST, path, json, MediaType.APPLICATION_JSON);
  }

  /** Asserts an RFC 7807 problem response with the given status and {@code code}. */
  public static void assertProblem(Response r, int status, String code) {
    assertThat(r.status()).as(r.body()).isEqualTo(status);
    assertThat(r.contentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    assertThat(r.<Integer>json("$.status")).isEqualTo(status);
    assertThat(r.<String>json("$.code")).isEqualTo(code);
    assertThat(r.<String>json("$.title")).isNotBlank();
    assertThat(r.body()).doesNotContain("Exception").doesNotContain("at com.");
  }
}
