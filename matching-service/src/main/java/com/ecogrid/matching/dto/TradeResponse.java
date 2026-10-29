package com.ecogrid.matching.dto;

import com.ecogrid.matching.entity.TradeStatus;

import java.util.UUID;
import java.math.BigDecimal;
import java.time.Instant;

public class TradeResponse {

    private UUID tradeId;
    private UUID listingId;
    private UUID sellerId;
    private UUID buyerId;
    private BigDecimal energyAmount;
    private BigDecimal clearingPrice;
    private TradeStatus tradeStatus;
    private Instant createdAt;
    private Instant updatedAt;

    public TradeResponse() {
    }

    public TradeResponse(UUID tradeId, UUID listingId, UUID sellerId, UUID buyerId, BigDecimal energyAmount,
                          BigDecimal clearingPrice, TradeStatus tradeStatus, Instant createdAt, Instant updatedAt) {
        this.tradeId = tradeId;
        this.listingId = listingId;
        this.sellerId = sellerId;
        this.buyerId = buyerId;
        this.energyAmount = energyAmount;
        this.clearingPrice = clearingPrice;
        this.tradeStatus = tradeStatus;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public UUID getTradeId() {
        return tradeId;
    }

    public UUID getListingId() {
        return listingId;
    }

    public UUID getSellerId() {
        return sellerId;
    }

    public UUID getBuyerId() {
        return buyerId;
    }

    public BigDecimal getEnergyAmount() {
        return energyAmount;
    }

    public BigDecimal getClearingPrice() {
        return clearingPrice;
    }

    public TradeStatus getTradeStatus() {
        return tradeStatus;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
