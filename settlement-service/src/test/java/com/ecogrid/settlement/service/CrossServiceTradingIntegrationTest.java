package com.ecogrid.settlement.service;

import com.ecogrid.settlement.client.MatchingServiceClient;
import com.ecogrid.settlement.client.TradeDetails;
import com.ecogrid.settlement.dto.SettlementRequest;
import com.ecogrid.settlement.dto.SettlementResponse;
import com.ecogrid.settlement.dto.VerifyResponse;
import com.ecogrid.settlement.entity.SettlementStatus;
import com.ecogrid.settlement.exception.InsufficientBalanceException;
import com.ecogrid.settlement.exception.MatchingServiceUnavailableException;
import com.ecogrid.settlement.exception.SettlementConflictException;
import com.ecogrid.settlement.security.ForbiddenException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

/**
 * Real database, real transactions (no test-level rollback), so it proves the
 * production commit/rollback behaviour: a failed settlement leaves no
 * settlement row and no wallet movement behind.
 *
 * The trade row uses seeded prosumer ids (the trades table has foreign keys to
 * prosumers), but the wallets touched belong to test-only owner ids taken from
 * the mocked Matching response, so real demo wallets are never modified.
 * Everything created here is deleted in {@link #tearDown()}.
 */
@SpringBootTest
@TestPropertySource(properties = {
        "eureka.client.enabled=false",
        "ecogrid.internal.token=test-internal-token-value"
})
class CrossServiceTradingIntegrationTest {

    private static final UUID TRADE_ID = UUID.fromString("77777777-7777-7777-7777-777777777777");
    private static final UUID LISTING_ID = UUID.fromString("66666666-6666-6666-6666-666666666666");
    private static final UUID DB_SELLER_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID DB_BUYER_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");
    private static final UUID SELLER_ID = UUID.fromString("7e570000-0000-4000-8000-00000000a001");
    private static final UUID BUYER_ID = UUID.fromString("7e570000-0000-4000-8000-00000000b002");
    private static final UUID UNAUTHORIZED_USER_ID = UUID.fromString("99999999-9999-9999-9999-999999999999");

    @Autowired
    private SettlementService settlementService;

    @Autowired
    private WalletService walletService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockBean
    private MatchingServiceClient matchingServiceClient;

    @BeforeEach
    void setUp() {
        cleanUp();
        jdbcTemplate.update(
                "INSERT INTO trades (trade_id, seller_id, buyer_id, energy_amount, clearing_price, trade_status) VALUES (?, ?, ?, ?, ?, ?)",
                TRADE_ID, DB_SELLER_ID, DB_BUYER_ID, new BigDecimal("10.000"), new BigDecimal("6.50"), "MATCHED");
        when(matchingServiceClient.getTrade(TRADE_ID)).thenReturn(new TradeDetails(
                TRADE_ID, LISTING_ID, SELLER_ID, BUYER_ID,
                new BigDecimal("10.000"), new BigDecimal("6.50"), "MATCHED", Instant.now(), Instant.now()));
    }

    @AfterEach
    void tearDown() {
        cleanUp();
    }

    private void cleanUp() {
        jdbcTemplate.update("DELETE FROM settlement_outbox WHERE trade_id = ?", TRADE_ID);
        jdbcTemplate.update("DELETE FROM wallet_transactions WHERE wallet_id IN (SELECT wallet_id FROM wallets WHERE owner_id IN (?, ?))",
                SELLER_ID, BUYER_ID);
        jdbcTemplate.update("DELETE FROM wallets WHERE owner_id IN (?, ?)", SELLER_ID, BUYER_ID);
        jdbcTemplate.update("DELETE FROM settlements WHERE trade_id = ?", TRADE_ID);
        jdbcTemplate.update("DELETE FROM trades WHERE trade_id = ?", TRADE_ID);
    }

    private SettlementRequest request() {
        SettlementRequest request = new SettlementRequest();
        request.setTradeId(TRADE_ID);
        return request;
    }

    private int settlementRows() {
        return jdbcTemplate.queryForObject("SELECT count(*) FROM settlements WHERE trade_id = ?", Integer.class, TRADE_ID);
    }

    @Test
    @DisplayName("E2E: forbidden party -> insufficient funds rolls back -> top-up -> settle -> balances -> verify -> duplicate guard")
    void testFullSettlementWorkflow() {
        // 1. Someone who is not a party to the trade cannot settle it.
        assertThatThrownBy(() -> settlementService.settle(request(), "BUYER", UNAUTHORIZED_USER_ID))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("Only a party to this trade, or ADMIN/OPERATOR, may settle it");

        // 2. Buyer with an empty simulated wallet: rejected, and nothing is left behind.
        assertThatThrownBy(() -> settlementService.settle(request(), "BUYER", BUYER_ID))
                .isInstanceOf(InsufficientBalanceException.class);
        assertThat(settlementRows()).isZero();
        verify(matchingServiceClient, never()).markTradeSettled(TRADE_ID);

        // 3. Buyer tops up (simulated) and settles.
        walletService.deposit(BUYER_ID, new BigDecimal("100.00"));
        SettlementResponse settled = settlementService.settle(request(), "BUYER", BUYER_ID);

        assertThat(settled.getTradeId()).isEqualTo(TRADE_ID);
        assertThat(settled.getSettlementStatus()).isEqualTo(SettlementStatus.SETTLED);
        assertThat(settled.getTransactionHash()).hasSize(64);
        assertThat(settled.getTransferAmount()).isEqualByComparingTo("65.00"); // 10 kWh x 6.50, server-computed
        verify(matchingServiceClient, times(1)).markTradeSettled(TRADE_ID);

        // 4. Simulated money moved: buyer 100 - 65 = 35, seller 0 + 65 = 65, one ledger line each.
        assertThat(walletService.getOrCreate(BUYER_ID).balance()).isEqualByComparingTo("35.00");
        assertThat(walletService.getOrCreate(SELLER_ID).balance()).isEqualByComparingTo("65.00");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM wallet_transactions WHERE trade_id = ?", Integer.class, TRADE_ID)).isEqualTo(2);

        // 5. Micro-ledger hash recomputes to the stored value.
        VerifyResponse verifyResult = settlementService.verify(settled.getSettlementId(), "BUYER", BUYER_ID);
        assertThat(verifyResult.isVerified()).isTrue();

        // 6. Retrying the same settlement cannot charge the buyer twice.
        assertThatThrownBy(() -> settlementService.settle(request(), "BUYER", BUYER_ID))
                .isInstanceOf(SettlementConflictException.class)
                .hasMessageContaining("has already been settled");
        assertThat(walletService.getOrCreate(BUYER_ID).balance()).isEqualByComparingTo("35.00");
    }

    @Test
    @DisplayName("Compensation: Matching Service down before commit -> no settlement and no wallet movement")
    void settlementRollsBack_whenMatchingServiceUnavailable() {
        walletService.deposit(BUYER_ID, new BigDecimal("100.00"));
        doThrow(new MatchingServiceUnavailableException(new RuntimeException("connection refused")))
                .when(matchingServiceClient).markTradeSettling(TRADE_ID);

        assertThatThrownBy(() -> settlementService.settle(request(), "BUYER", BUYER_ID))
                .isInstanceOf(MatchingServiceUnavailableException.class);

        assertThat(settlementRows()).isZero();
        assertThat(walletService.getOrCreate(BUYER_ID).balance()).isEqualByComparingTo("100.00");
        assertThat(walletService.getOrCreate(SELLER_ID).balance()).isEqualByComparingTo("0.00");
    }
}
