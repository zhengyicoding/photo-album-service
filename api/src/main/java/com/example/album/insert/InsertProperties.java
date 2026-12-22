package com.example.album.insert;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * {@code album.insert.*}: micro-batching of album and photo INSERTs (SPEC §4.3).
 *
 * @param batching {@code off} (default): one INSERT per request; {@code on}: INSERTs from
 *     concurrent requests share one {@code batchUpdate} (requires {@code ids.mode=hilo})
 * @param maxBatch flush at this many rows
 * @param maxDelay or this long after a batch's first row, whichever comes first
 * @param queueCapacity rows that may wait for a batch slot before requests get 503
 * @param maxInFlight batches in flight at once per table, each holding one pooled connection
 * @param waitTimeout how long a request waits for its batch to commit; the default is Hikari's
 *     connection timeout (2 s) plus pgjdbc's socket timeout (30 s), the worst case of a direct
 *     INSERT
 */
@Validated
@ConfigurationProperties("album.insert")
public record InsertProperties(
    @NotNull @DefaultValue("off") Batching batching,
    @Min(1) @DefaultValue("50") int maxBatch,
    @NotNull @DefaultValue("5ms") Duration maxDelay,
    @Min(1) @DefaultValue("1000") int queueCapacity,
    @Min(1) @DefaultValue("2") int maxInFlight,
    @NotNull @DefaultValue("32s") Duration waitTimeout) {

  public enum Batching {
    ON,
    OFF
  }
}
