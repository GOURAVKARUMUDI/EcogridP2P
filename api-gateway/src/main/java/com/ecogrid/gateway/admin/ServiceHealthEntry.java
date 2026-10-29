package com.ecogrid.gateway.admin;

import java.time.Instant;

/** One registered service instance's live health, as observed by the Gateway. */
public record ServiceHealthEntry(
        String serviceName,
        String instanceId,
        String uri,
        String status,
        long responseTimeMs,
        Instant checkedAt) {
}
