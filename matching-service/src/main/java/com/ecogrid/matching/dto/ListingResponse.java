package com.ecogrid.matching.dto;

import com.ecogrid.matching.entity.ListingStatus;

import java.util.UUID;
import java.math.BigDecimal;
import java.time.Instant;

public class ListingResponse {

    private UUID listingId;
    private UUID sellerId;
    private BigDecimal energyAmount;
    private BigDecimal availableAmount;
    private BigDecimal pricePerUnit;
    private ListingStatus status;
    private Instant createdAt;

    public ListingResponse() {
    }

    public ListingResponse(UUID listingId, UUID sellerId, BigDecimal energyAmount, BigDecimal availableAmount,
                            BigDecimal pricePerUnit, ListingStatus status, Instant createdAt) {
        this.listingId = listingId;
        this.sellerId = sellerId;
        this.energyAmount = energyAmount;
        this.availableAmount = availableAmount;
        this.pricePerUnit = pricePerUnit;
        this.status = status;
        this.createdAt = createdAt;
    }

    public UUID getListingId() {
        return listingId;
    }

    public UUID getSellerId() {
        return sellerId;
    }

    public BigDecimal getEnergyAmount() {
        return energyAmount;
    }

    public BigDecimal getAvailableAmount() {
        return availableAmount;
    }

    public BigDecimal getPricePerUnit() {
        return pricePerUnit;
    }

    public ListingStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
