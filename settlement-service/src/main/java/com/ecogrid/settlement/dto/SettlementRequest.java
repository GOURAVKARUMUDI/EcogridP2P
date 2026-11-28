package com.ecogrid.settlement.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

import java.util.UUID;

public class SettlementRequest {

    @NotNull(message = "tradeId is required")
    private UUID tradeId;

    /** Optional. If sent, it must equal the server-calculated amount due. */
    @DecimalMin(value = "0.01", message = "transferAmount must be greater than zero")
    private BigDecimal transferAmount;

    public UUID getTradeId() {
        return tradeId;
    }

    public void setTradeId(UUID tradeId) {
        this.tradeId = tradeId;
    }

    public BigDecimal getTransferAmount() {
        return transferAmount;
    }

    public void setTransferAmount(BigDecimal transferAmount) {
        this.transferAmount = transferAmount;
    }
}
