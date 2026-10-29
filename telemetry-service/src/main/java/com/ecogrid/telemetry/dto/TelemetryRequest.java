package com.ecogrid.telemetry.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;
import java.math.BigDecimal;

public class TelemetryRequest {

    @NotNull(message = "prosumerId is required")
    private UUID prosumerId;

    @NotNull(message = "energyGenerated is required")
    @DecimalMin(value = "0.0", message = "energyGenerated cannot be negative")
    private BigDecimal energyGenerated;

    @NotNull(message = "energyConsumed is required")
    @DecimalMin(value = "0.0", message = "energyConsumed cannot be negative")
    private BigDecimal energyConsumed;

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
}
