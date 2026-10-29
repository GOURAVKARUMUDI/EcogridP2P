package com.ecogrid.settlement.client;

import java.math.BigDecimal;
import java.time.Instant;

import java.util.UUID;

/**
 * Client-side view of a Matching Service trade. Deliberately a separate,
 * minimal type owned by Settlement Service (not a shared library) — each
 * microservice defines its own contract for what it needs from a peer,
 * so the two services can evolve independently (loose coupling).
 */
public record TradeDetails(
        UUID tradeId,
        UUID listingId,
        UUID sellerId,
        UUID buyerId,
        BigDecimal energyAmount,
        BigDecimal clearingPrice,
        String tradeStatus,
        Instant createdAt,
        Instant updatedAt
) {
}
