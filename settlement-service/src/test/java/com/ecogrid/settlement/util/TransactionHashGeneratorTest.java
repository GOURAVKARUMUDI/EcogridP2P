package com.ecogrid.settlement.util;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

class TransactionHashGeneratorTest {

    private static final UUID TRADE_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID SELLER_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID BUYER_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");

    private final TransactionHashGenerator generator = new TransactionHashGenerator();

    @Test
    void generate_isDeterministic_forIdenticalInputs() {
        Instant timestamp = Instant.parse("2026-09-22T10:05:00Z");

        String hash1 = generator.generate(TRADE_ID, SELLER_ID, BUYER_ID, new BigDecimal("5.000"),
                new BigDecimal("6.00"), new BigDecimal("30.00"), timestamp);
        String hash2 = generator.generate(TRADE_ID, SELLER_ID, BUYER_ID, new BigDecimal("5.000"),
                new BigDecimal("6.00"), new BigDecimal("30.00"), timestamp);

        assertThat(hash1).isEqualTo(hash2);
    }

    @Test
    void generate_producesValidSha256Hex() {
        String hash = generator.generate(TRADE_ID, SELLER_ID, BUYER_ID, new BigDecimal("5.000"),
                new BigDecimal("6.00"), new BigDecimal("30.00"), Instant.now());

        assertThat(hash).hasSize(64);
        assertThat(hash).matches("[0-9a-f]{64}");
    }

    @Test
    void generate_changesHash_whenAnyFieldChanges() {
        Instant timestamp = Instant.parse("2026-09-22T10:05:00Z");

        String original = generator.generate(TRADE_ID, SELLER_ID, BUYER_ID, new BigDecimal("5.000"),
                new BigDecimal("6.00"), new BigDecimal("30.00"), timestamp);
        String tamperedAmount = generator.generate(TRADE_ID, SELLER_ID, BUYER_ID, new BigDecimal("5.000"),
                new BigDecimal("6.00"), new BigDecimal("99.00"), timestamp);

        assertThat(original).isNotEqualTo(tamperedAmount);
    }
}
