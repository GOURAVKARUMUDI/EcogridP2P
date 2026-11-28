package com.ecogrid.matching.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public class ExecuteRecommendationRequest {

    @NotNull(message = "buyerId is required")
    private UUID buyerId;

    @DecimalMin(value = "0.01", message = "maxTotalBudget must be at least 0.01 INR")
    private BigDecimal maxTotalBudget;

    @NotEmpty(message = "items must contain at least one recommended allocation")
    @Size(max = 50, message = "At most 50 allocations may be executed in one batch")
    @Valid
    private List<ExecuteRecommendationItem> items;

    public ExecuteRecommendationRequest() {
    }

    public UUID getBuyerId() {
        return buyerId;
    }

    public void setBuyerId(UUID buyerId) {
        this.buyerId = buyerId;
    }

    public BigDecimal getMaxTotalBudget() {
        return maxTotalBudget;
    }

    public void setMaxTotalBudget(BigDecimal maxTotalBudget) {
        this.maxTotalBudget = maxTotalBudget;
    }

    public List<ExecuteRecommendationItem> getItems() {
        return items;
    }

    public void setItems(List<ExecuteRecommendationItem> items) {
        this.items = items;
    }
}
