package com.example.album.chaos.log;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.jspecify.annotations.Nullable;

/**
 * One NDJSON row of the request log. Every request the harness sends is a row, including the ones
 * that got no response ({@code status == null}, {@code outcome == "no_response"}, with an {@code
 * errorType}). Times are epoch milliseconds on the harness's own clock.
 *
 * @param kind {@link Kind}: which population the row belongs to. Only {@code standard_mix} rows
 *     enter error-rate and latency criteria; {@code poll}, {@code flood}, {@code seed} and {@code
 *     completion} rows never do.
 * @param op endpoint class ({@code album_get}, …) or, for {@code flood}, the bad-input case
 * @param sent for album creates: the JSON body sent (the auditor compares it with what's stored)
 * @param completedMs for {@code completion} rows: when status COMPLETED was first observed
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record RequestRecord(
    String kind,
    String op,
    String rid,
    long startMs,
    long endMs,
    @Nullable Integer status,
    String outcome,
    @Nullable String errorType,
    boolean retryAfter,
    @Nullable String code,
    @Nullable Long albumId,
    @Nullable Long photoId,
    @Nullable Long sizeBytes,
    @Nullable String sent,
    @Nullable Long completedMs) {

  /** Row populations. */
  public static final class Kind {
    public static final String STANDARD_MIX = "standard_mix";
    public static final String FLOOD = "flood";
    public static final String POLL = "poll";
    public static final String SEED = "seed";
    public static final String COMPLETION = "completion";

    private Kind() {}
  }

  public static final String RESPONSE = "response";
  public static final String NO_RESPONSE = "no_response";
  public static final String TIMEOUT = "timeout";
  public static final String CONNECTION_ERROR = "connection_error";

  public long latencyMs() {
    return endMs - startMs;
  }

  public boolean hasResponse() {
    return status != null;
  }
}
