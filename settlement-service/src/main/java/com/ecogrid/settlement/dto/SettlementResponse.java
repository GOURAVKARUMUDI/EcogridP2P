package com.ecogrid.settlement.dto;

import com.ecogrid.settlement.entity.SettlementStatus;

import java.math.BigDecimal;
import java.time.Instant;

import java.util.UUID;

public class SettlementResponse {

    private UUID settlementId;
    private UUID tradeId;
    private BigDecimal transferAmount;
    private SettlementStatus settlementStatus;
    private String transactionHash;
    private Instant completedAt;

    public SettlementResponse() {
    }

    public SettlementResponse(UUID settlementId, UUID tradeId, BigDecimal transferAmount,
                               SettlementStatus settlementStatus, String transactionHash, Instant completedAt) {
        this.settlementId = settlementId;
        this.tradeId = tradeId;
        this.transferAmount = transferAmount;
        this.settlementStatus = settlementStatus;
        this.transactionHash = transactionHash;
        this.completedAt = completedAt;
    }

    public UUID getSettlementId() {
        return settlementId;
    }

    public UUID getTradeId() {
        return tradeId;
    }

    public BigDecimal getTransferAmount() {
        return transferAmount;
    }

    public SettlementStatus getSettlementStatus() {
        return settlementStatus;
    }

    public String getTransactionHash() {
        return transactionHash;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }
}
