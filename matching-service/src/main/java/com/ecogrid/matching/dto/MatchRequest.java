package com.ecogrid.matching.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;
import java.math.BigDecimal;

public class MatchRequest {

    @NotNull(message = "buyerId is required")
    private UUID buyerId;

    @NotNull(message = "energyAmount is required")
    @DecimalMin(value = "0.01", message = "energyAmount must be greater than zero")
    private BigDecimal energyAmount;

    @NotNull(message = "maxPrice is required")
    @DecimalMin(value = "0.01", message = "maxPrice must be greater than zero")
    private BigDecimal maxPrice;

    public UUID getBuyerId() {
        return buyerId;
    }

    public void setBuyerId(UUID buyerId) {
        this.buyerId = buyerId;
    }

    public BigDecimal getEnergyAmount() {
        return energyAmount;
    }

    public void setEnergyAmount(BigDecimal energyAmount) {
        this.energyAmount = energyAmount;
    }

    public BigDecimal getMaxPrice() {
        return maxPrice;
    }

    public void setMaxPrice(BigDecimal maxPrice) {
        this.maxPrice = maxPrice;
    }
}
