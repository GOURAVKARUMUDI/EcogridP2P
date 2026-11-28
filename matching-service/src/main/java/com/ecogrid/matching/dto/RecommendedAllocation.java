package com.ecogrid.matching.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public class RecommendedAllocation {

    private UUID listingId;
    private UUID sellerId;
    private BigDecimal allocatedEnergy;
    private BigDecimal availableEnergyAtQuote;
    private BigDecimal pricePerUnit;
    private BigDecimal estimatedCost;
    private Instant listingCreatedAt;
    private BigDecimal selectionScore;
    private String reason;

    public RecommendedAllocation() {
    }

    public RecommendedAllocation(UUID listingId, UUID sellerId, BigDecimal allocatedEnergy,
                                 BigDecimal availableEnergyAtQuote, BigDecimal pricePerUnit,
                                 BigDecimal estimatedCost, Instant listingCreatedAt,
                                 BigDecimal selectionScore, String reason) {
        this.listingId = listingId;
        this.sellerId = sellerId;
        this.allocatedEnergy = allocatedEnergy;
        this.availableEnergyAtQuote = availableEnergyAtQuote;
        this.pricePerUnit = pricePerUnit;
        this.estimatedCost = estimatedCost;
        this.listingCreatedAt = listingCreatedAt;
        this.selectionScore = selectionScore;
        this.reason = reason;
    }

    public UUID getListingId() {
        return listingId;
    }

    public UUID getSellerId() {
        return sellerId;
    }

    public BigDecimal getAllocatedEnergy() {
        return allocatedEnergy;
    }

    public BigDecimal getAvailableEnergyAtQuote() {
        return availableEnergyAtQuote;
    }

    public BigDecimal getPricePerUnit() {
        return pricePerUnit;
    }

    public BigDecimal getEstimatedCost() {
        return estimatedCost;
    }

    public Instant getListingCreatedAt() {
        return listingCreatedAt;
    }

    public BigDecimal getSelectionScore() {
        return selectionScore;
    }

    public String getReason() {
        return reason;
    }
}
