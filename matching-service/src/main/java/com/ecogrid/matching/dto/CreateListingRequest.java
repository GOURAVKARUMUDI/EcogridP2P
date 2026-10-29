package com.ecogrid.matching.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;
import java.math.BigDecimal;

public class CreateListingRequest {

    @NotNull(message = "sellerId is required")
    private UUID sellerId;

    @NotNull(message = "energyAmount is required")
    @DecimalMin(value = "0.01", message = "energyAmount must be greater than zero")
    private BigDecimal energyAmount;

    @NotNull(message = "pricePerUnit is required")
    @DecimalMin(value = "0.01", message = "pricePerUnit must be greater than zero")
    private BigDecimal pricePerUnit;

    public UUID getSellerId() {
        return sellerId;
    }

    public void setSellerId(UUID sellerId) {
        this.sellerId = sellerId;
    }

    public BigDecimal getEnergyAmount() {
        return energyAmount;
    }

    public void setEnergyAmount(BigDecimal energyAmount) {
        this.energyAmount = energyAmount;
    }

    public BigDecimal getPricePerUnit() {
        return pricePerUnit;
    }

    public void setPricePerUnit(BigDecimal pricePerUnit) {
        this.pricePerUnit = pricePerUnit;
    }
}
