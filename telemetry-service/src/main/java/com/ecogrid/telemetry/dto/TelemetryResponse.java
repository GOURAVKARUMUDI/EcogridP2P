package com.ecogrid.telemetry.dto;

import java.util.UUID;
import java.math.BigDecimal;
import java.time.Instant;

public class TelemetryResponse {

    private UUID readingId;
    private UUID prosumerId;
    private BigDecimal energyGenerated;
    private BigDecimal energyConsumed;
    private BigDecimal netSurplus;
    private Instant recordedAt;

    public TelemetryResponse() {
    }

    public TelemetryResponse(UUID readingId, UUID prosumerId, BigDecimal energyGenerated,
                              BigDecimal energyConsumed, Instant recordedAt) {
        this.readingId = readingId;
        this.prosumerId = prosumerId;
        this.energyGenerated = energyGenerated;
        this.energyConsumed = energyConsumed;
        this.netSurplus = energyGenerated.subtract(energyConsumed);
        this.recordedAt = recordedAt;
    }

    public UUID getReadingId() {
        return readingId;
    }

    public UUID getProsumerId() {
        return prosumerId;
    }

    public BigDecimal getEnergyGenerated() {
        return energyGenerated;
    }

    public BigDecimal getEnergyConsumed() {
        return energyConsumed;
    }

    public BigDecimal getNetSurplus() {
        return netSurplus;
    }

    public Instant getRecordedAt() {
        return recordedAt;
    }
}
