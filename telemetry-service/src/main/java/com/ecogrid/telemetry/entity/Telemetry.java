package com.ecogrid.telemetry.entity;

import jakarta.persistence.*;
import java.util.UUID;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "telemetry", indexes = {
        @Index(name = "idx_telemetry_prosumer_recorded", columnList = "prosumer_id, recorded_at")
})
public class Telemetry {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    @Column(name = "reading_id")
    private UUID readingId;

    @Column(name = "prosumer_id", nullable = false)
    private UUID prosumerId;

    @Column(name = "energy_generated", nullable = false, precision = 12, scale = 3)
    private BigDecimal energyGenerated;

    @Column(name = "energy_consumed", nullable = false, precision = 12, scale = 3)
    private BigDecimal energyConsumed;

    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt;

    public Telemetry() {
    }

    public UUID getReadingId() {
        return readingId;
    }

    public void setReadingId(UUID readingId) {
        this.readingId = readingId;
    }

    public UUID getProsumerId() {
        return prosumerId;
    }

    public void setProsumerId(UUID prosumerId) {
        this.prosumerId = prosumerId;
    }

    public BigDecimal getEnergyGenerated() {
        return energyGenerated;
    }

    public void setEnergyGenerated(BigDecimal energyGenerated) {
        this.energyGenerated = energyGenerated;
    }

    public BigDecimal getEnergyConsumed() {
        return energyConsumed;
    }

    public void setEnergyConsumed(BigDecimal energyConsumed) {
        this.energyConsumed = energyConsumed;
    }

    public Instant getRecordedAt() {
        return recordedAt;
    }

    public void setRecordedAt(Instant recordedAt) {
        this.recordedAt = recordedAt;
    }
}
