package com.ecogrid.settlement.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** {@code simulated} is always true: balances are demo money, not a real payment account. */
public record WalletResponse(UUID walletId, UUID ownerId, BigDecimal balance, String currency,
                             boolean simulated, Instant updatedAt) {
}
