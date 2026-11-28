package com.ecogrid.settlement.dto;

import com.ecogrid.settlement.entity.WalletTransactionType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record WalletTransactionResponse(UUID transactionId, WalletTransactionType type, BigDecimal amount,
                                        BigDecimal balanceAfter, UUID tradeId, UUID settlementId,
                                        String description, Instant createdAt) {
}
