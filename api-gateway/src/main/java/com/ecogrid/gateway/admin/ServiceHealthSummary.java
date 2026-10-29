package com.ecogrid.gateway.admin;

import java.time.Instant;
import java.util.List;

public record ServiceHealthSummary(Instant checkedAt, int upCount, int downCount, List<ServiceHealthEntry> services) {

    public static ServiceHealthSummary of(List<ServiceHealthEntry> entries) {
        long up = entries.stream().filter(e -> "UP".equals(e.status())).count();
        return new ServiceHealthSummary(Instant.now(), (int) up, entries.size() - (int) up, entries);
    }
}
