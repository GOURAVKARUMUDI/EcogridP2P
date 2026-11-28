package com.ecogrid.matching.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

public class EnergyRecommendationRequest {

    @NotNull(message = "buyerId is required")
    private UUID buyerId;

    @NotNull(message = "energyAmount is required")
    @DecimalMin(value = "0.001", message = "energyAmount must be at least 0.001 kWh")
    @DecimalMax(value = "1000000.000", message = "energyAmount must not exceed 1,000,000 kWh")
    private BigDecimal energyAmount;

    @DecimalMin(value = "0.0001", message = "maxPricePerUnit must be positive")
    @DecimalMax(value = "100000.0000", message = "maxPricePerUnit must not exceed 100,000 INR/kWh")
    private BigDecimal maxPricePerUnit;

    @DecimalMin(value = "0.01", message = "maxTotalBudget must be at least 0.01 INR")
    @DecimalMax(value = "100000000.00", message = "maxTotalBudget must not exceed 100,000,000 INR")
    private BigDecimal maxTotalBudget;

    private RecommendationStrategy strategy = RecommendationStrategy.LOWEST_COST;

    public EnergyRecommendationRequest() {
    }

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

    public BigDecimal getMaxPricePerUnit() {
        return maxPricePerUnit;
    }

    public void setMaxPricePerUnit(BigDecimal maxPricePerUnit) {
        this.maxPricePerUnit = maxPricePerUnit;
    }

    public BigDecimal getMaxTotalBudget() {
        return maxTotalBudget;
    }

    public void setMaxTotalBudget(BigDecimal maxTotalBudget) {
        this.maxTotalBudget = maxTotalBudget;
    }

    public RecommendationStrategy getStrategy() {
        return strategy;
    }

    public void setStrategy(RecommendationStrategy strategy) {
        this.strategy = strategy;
    }
}
