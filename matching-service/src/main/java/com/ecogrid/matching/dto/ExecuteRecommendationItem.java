package com.ecogrid.matching.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

public class ExecuteRecommendationItem {

    @NotNull(message = "listingId is required")
    private UUID listingId;

    @NotNull(message = "energyAmount is required")
    @DecimalMin(value = "0.001", message = "energyAmount must be at least 0.001 kWh")
    @DecimalMax(value = "1000000.000", message = "energyAmount must not exceed 1,000,000 kWh")
    private BigDecimal energyAmount;

    @NotNull(message = "expectedPricePerUnit is required")
    @DecimalMin(value = "0.0001", message = "expectedPricePerUnit must be positive")
    private BigDecimal expectedPricePerUnit;

    public ExecuteRecommendationItem() {
    }

    public ExecuteRecommendationItem(UUID listingId, BigDecimal energyAmount, BigDecimal expectedPricePerUnit) {
        this.listingId = listingId;
        this.energyAmount = energyAmount;
        this.expectedPricePerUnit = expectedPricePerUnit;
    }

    public UUID getListingId() {
        return listingId;
    }

    public void setListingId(UUID listingId) {
        this.listingId = listingId;
    }

    public BigDecimal getEnergyAmount() {
        return energyAmount;
    }

    public void setEnergyAmount(BigDecimal energyAmount) {
        this.energyAmount = energyAmount;
    }

    public BigDecimal getExpectedPricePerUnit() {
        return expectedPricePerUnit;
    }

    public void setExpectedPricePerUnit(BigDecimal expectedPricePerUnit) {
        this.expectedPricePerUnit = expectedPricePerUnit;
    }
}
