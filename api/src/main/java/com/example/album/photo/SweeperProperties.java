package com.example.album.photo;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Settings for {@link PendingUploadSweeper}. A stuck PENDING row is resolved at most {@code
 * pendingTimeout + interval + fenceGrace} (45 s by default) after its last update, once S3 and the
 * DB are reachable.
 *
 * @param enabled run the scheduled sweep on the sweeper's own thread (tests turn it off and call
 *     {@code sweepOnce})
 * @param pendingTimeout how long a row may stay PENDING before it is treated as abandoned; only
 *     trades false failures of very slow live requests against cleanup delay
 * @param interval pause between sweeps
 * @param fenceGrace delay between fencing (deleting staging objects) and resolving (claiming rows
 *     and deleting final objects), so a copy S3 had already accepted finishes first; the resolve
 *     step is scheduled, not slept
 * @param batchSize max rows per sweep
 */
@Validated
@ConfigurationProperties("album.photos.sweeper")
public record SweeperProperties(
    @DefaultValue("true") boolean enabled,
    @NotNull @DefaultValue("30s") Duration pendingTimeout,
    @NotNull @DefaultValue("10s") Duration interval,
    @NotNull @DefaultValue("5s") Duration fenceGrace,
    @Positive @DefaultValue("100") int batchSize) {}
