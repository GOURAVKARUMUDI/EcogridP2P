package com.ecogrid.settlement.entity;

import jakarta.persistence.*;
import java.util.UUID;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * A settled trade's ledger record. {@code transactionHash} is a SHA-256 digest
 * over the trade's immutable fields plus the transfer amount and completion
 * timestamp — see {@link com.ecogrid.settlement.util.TransactionHashGenerator}.
 * This is a single-writer, cryptographically-verifiable micro-ledger entry,
 * not a blockchain (no peer consensus, no chained blocks).
 */
@Entity
@Table(name = "settlements", indexes = {
        @Index(name = "idx_settlements_status", columnList = "settlement_status")
})
public class Settlement {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    @Column(name = "settlement_id")
    private UUID settlementId;

    @Column(name = "trade_id", nullable = false, unique = true)
    private UUID tradeId;

    @Column(name = "transfer_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal transferAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "settlement_status", nullable = false, length = 30)
    private SettlementStatus settlementStatus = SettlementStatus.PENDING;

    @Column(name = "transaction_hash", length = 128)
    private String transactionHash;

    @Column(name = "completed_at")
    private Instant completedAt;

    public Settlement() {
    }

    public UUID getSettlementId() {
        return settlementId;
    }

    public void setSettlementId(UUID settlementId) {
        this.settlementId = settlementId;
    }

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

    public SettlementStatus getSettlementStatus() {
        return settlementStatus;
    }

    public void setSettlementStatus(SettlementStatus settlementStatus) {
        this.settlementStatus = settlementStatus;
    }

    public String getTransactionHash() {
        return transactionHash;
    }

    public void setTransactionHash(String transactionHash) {
        this.transactionHash = transactionHash;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(Instant completedAt) {
        this.completedAt = completedAt;
    }
}
