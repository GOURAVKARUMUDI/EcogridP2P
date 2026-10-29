package com.ecogrid.settlement.util;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;

/**
 * Computes a SHA-256 transaction hash over a settlement's immutable fields.
 *
 * This is the cryptographic core of EcoGrid's "micro-ledger": anyone holding
 * the same field values (tradeId, sellerId, buyerId, energyAmount,
 * clearingPrice, transferAmount, completedAt) can recompute this exact
 * digest and confirm the settlement record has not been altered.
 *
 * IMPORTANT (academic-integrity requirement — see docs/security.md §8): this
 * is a single-writer cryptographic integrity check inside a relational
 * database. It is explicitly NOT a blockchain — there is no peer-to-peer
 * network, no distributed consensus, and no chain of linked blocks across
 * records. Every reference to it in code and documentation uses the term
 * "micro-ledger" for exactly this reason.
 */
import java.util.UUID;

@Component
public class TransactionHashGenerator {

    private static final String ALGORITHM = "SHA-256";

    public String generate(UUID tradeId, UUID sellerId, UUID buyerId, BigDecimal energyAmount,
                            BigDecimal clearingPrice, BigDecimal transferAmount, Instant completedAt) {
        String payload = String.join("|",
                String.valueOf(tradeId),
                String.valueOf(sellerId),
                String.valueOf(buyerId),
                energyAmount.stripTrailingZeros().toPlainString(),
                clearingPrice.stripTrailingZeros().toPlainString(),
                transferAmount.stripTrailingZeros().toPlainString(),
                completedAt.truncatedTo(java.time.temporal.ChronoUnit.SECONDS).toString());

        try {
            MessageDigest digest = MessageDigest.getInstance(ALGORITHM);
            byte[] hashBytes = digest.digest(payload.getBytes(StandardCharsets.UTF_8));
            return toHex(hashBytes);
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 is a JDK-guaranteed algorithm; this branch is unreachable in practice.
            throw new IllegalStateException("SHA-256 algorithm is not available on this JVM", e);
        }
    }

    private String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }
}
