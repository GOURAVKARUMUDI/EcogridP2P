package com.ecogrid.matching.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.util.UUID;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "trades", indexes = {
        @Index(name = "idx_trades_status", columnList = "trade_status"),
        @Index(name = "idx_trades_seller", columnList = "seller_id"),
        @Index(name = "idx_trades_buyer", columnList = "buyer_id")
})
public class Trade {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    @Column(name = "trade_id")
    private UUID tradeId;

    @Column(name = "listing_id")
    private UUID listingId;

    @Column(name = "seller_id", nullable = false)
    private UUID sellerId;

    @Column(name = "buyer_id", nullable = false)
    private UUID buyerId;

    @Column(name = "energy_amount", nullable = false, precision = 12, scale = 3)
    private BigDecimal energyAmount;

    @Column(name = "clearing_price", nullable = false, precision = 12, scale = 4)
    private BigDecimal clearingPrice;

    @Enumerated(EnumType.STRING)
    @Column(name = "trade_status", nullable = false, length = 30)
    private TradeStatus tradeStatus = TradeStatus.MATCHED;

    /** Client-supplied key; the same buyer resending the same key gets the original trade back. */
    @Column(name = "idempotency_key", length = 80)
    private String idempotencyKey;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Trade() {
    }

    public UUID getTradeId() {
        return tradeId;
    }

    public void setTradeId(UUID tradeId) {
        this.tradeId = tradeId;
    }

    public UUID getListingId() {
        return listingId;
    }

    public void setListingId(UUID listingId) {
        this.listingId = listingId;
    }

    public UUID getSellerId() {
        return sellerId;
    }

    public void setSellerId(UUID sellerId) {
        this.sellerId = sellerId;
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

    public BigDecimal getClearingPrice() {
        return clearingPrice;
    }

    public void setClearingPrice(BigDecimal clearingPrice) {
        this.clearingPrice = clearingPrice;
    }

    public TradeStatus getTradeStatus() {
        return tradeStatus;
    }

    public void setTradeStatus(TradeStatus tradeStatus) {
        this.tradeStatus = tradeStatus;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public void setIdempotencyKey(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
