package com.ecogrid.matching.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public class EnergyRecommendationResponse {

    private UUID recommendationId;
    private Instant generatedAt;
    private RecommendationStrategy strategy;
    private BigDecimal requestedEnergy;
    private BigDecimal recommendedEnergy;
    private BigDecimal unfulfilledEnergy;
    private BigDecimal fulfillmentPercentage;
    private BigDecimal estimatedTotalCost;
    private BigDecimal weightedAveragePrice;
    private String currency;
    private boolean fullyFulfilled;
    private List<RecommendedAllocation> allocations;
    private List<String> explanations;
    private List<String> warnings;

    public EnergyRecommendationResponse() {
    }

    public EnergyRecommendationResponse(UUID recommendationId, Instant generatedAt,
                                        RecommendationStrategy strategy, BigDecimal requestedEnergy,
                                        BigDecimal recommendedEnergy, BigDecimal unfulfilledEnergy,
                                        BigDecimal fulfillmentPercentage, BigDecimal estimatedTotalCost,
                                        BigDecimal weightedAveragePrice, String currency,
                                        boolean fullyFulfilled, List<RecommendedAllocation> allocations,
                                        List<String> explanations, List<String> warnings) {
        this.recommendationId = recommendationId;
        this.generatedAt = generatedAt;
        this.strategy = strategy;
        this.requestedEnergy = requestedEnergy;
        this.recommendedEnergy = recommendedEnergy;
        this.unfulfilledEnergy = unfulfilledEnergy;
        this.fulfillmentPercentage = fulfillmentPercentage;
        this.estimatedTotalCost = estimatedTotalCost;
        this.weightedAveragePrice = weightedAveragePrice;
        this.currency = currency;
        this.fullyFulfilled = fullyFulfilled;
        this.allocations = allocations;
        this.explanations = explanations;
        this.warnings = warnings;
    }

    public UUID getRecommendationId() {
        return recommendationId;
    }

    public Instant getGeneratedAt() {
        return generatedAt;
    }

    public RecommendationStrategy getStrategy() {
        return strategy;
    }

    public BigDecimal getRequestedEnergy() {
        return requestedEnergy;
    }

    public BigDecimal getRecommendedEnergy() {
        return recommendedEnergy;
    }

    public BigDecimal getUnfulfilledEnergy() {
        return unfulfilledEnergy;
    }

    public BigDecimal getFulfillmentPercentage() {
        return fulfillmentPercentage;
    }

    public BigDecimal getEstimatedTotalCost() {
        return estimatedTotalCost;
    }

    public BigDecimal getWeightedAveragePrice() {
        return weightedAveragePrice;
    }

    public String getCurrency() {
        return currency;
    }

    public boolean isFullyFulfilled() {
        return fullyFulfilled;
    }

    public List<RecommendedAllocation> getAllocations() {
        return allocations;
    }

    public List<String> getExplanations() {
        return explanations;
    }

    public List<String> getWarnings() {
        return warnings;
    }
}
