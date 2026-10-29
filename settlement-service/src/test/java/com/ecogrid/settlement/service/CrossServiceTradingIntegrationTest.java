package com.ecogrid.settlement.service;

import com.ecogrid.settlement.client.MatchingServiceClient;
import com.ecogrid.settlement.client.TradeDetails;
import com.ecogrid.settlement.dto.SettlementRequest;
import com.ecogrid.settlement.dto.SettlementResponse;
import com.ecogrid.settlement.dto.VerifyResponse;
import com.ecogrid.settlement.entity.SettlementStatus;
import com.ecogrid.settlement.exception.SettlementConflictException;
import com.ecogrid.settlement.repository.SettlementRepository;
import com.ecogrid.settlement.security.ForbiddenException;
import com.ecogrid.settlement.util.TransactionHashGenerator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@SpringBootTest
@Transactional
@TestPropertySource(properties = {
        "eureka.client.enabled=false",
        "ecogrid.internal.token=test-internal-token-value"
})
class CrossServiceTradingIntegrationTest {

    private static final UUID TRADE_ID = UUID.fromString("77777777-7777-7777-7777-777777777777");
    private static final UUID LISTING_ID = UUID.fromString("66666666-6666-6666-6666-666666666666");
    private static final UUID SELLER_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID BUYER_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");
    private static final UUID UNAUTHORIZED_USER_ID = UUID.fromString("99999999-9999-9999-9999-999999999999");

    @Autowired
    private SettlementService settlementService;

    @Autowired
    private SettlementRepository settlementRepository;

    @Autowired
    private TransactionHashGenerator hashGenerator;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockBean
    private MatchingServiceClient matchingServiceClient;

    @BeforeEach
    void setUp() {
        jdbcTemplate.update("DELETE FROM settlements WHERE trade_id = ?", TRADE_ID);
        jdbcTemplate.update("DELETE FROM trades WHERE trade_id = ?", TRADE_ID);
        jdbcTemplate.update(
                "INSERT INTO trades (trade_id, seller_id, buyer_id, energy_amount, clearing_price, trade_status) VALUES (?, ?, ?, ?, ?, ?)",
                TRADE_ID, SELLER_ID, BUYER_ID, new BigDecimal("10.000"), new BigDecimal("6.50"), "MATCHED");
    }

    @AfterEach
    void tearDown() {
        jdbcTemplate.update("DELETE FROM settlements WHERE trade_id = ?", TRADE_ID);
        jdbcTemplate.update("DELETE FROM trades WHERE trade_id = ?", TRADE_ID);
    }

    @Test
    @DisplayName("E2E Integration: Match -> Settle -> Cryptographic Verification -> Duplicate Guard")
    void testFullSettlementWorkflow() {
        TradeDetails trade = new TradeDetails(
                TRADE_ID, LISTING_ID, SELLER_ID, BUYER_ID,
                new BigDecimal("10.000"), new BigDecimal("6.50"), "MATCHED",
                Instant.now(), Instant.now()
        );
        when(matchingServiceClient.getTrade(TRADE_ID)).thenReturn(trade);
        doNothing().when(matchingServiceClient).markTradeSettled(TRADE_ID);

        // Step 1: Unauthorized party attempts to settle trade -> Forbidden
        SettlementRequest unauthorizedReq = new SettlementRequest();
        unauthorizedReq.setTradeId(TRADE_ID);
        unauthorizedReq.setTransferAmount(new BigDecimal("65.00"));

        assertThatThrownBy(() -> settlementService.settle(unauthorizedReq, "BUYER", UNAUTHORIZED_USER_ID))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("Only a party to this trade, or ADMIN/OPERATOR, may settle it");

        // Step 2: Legitimate buyer settles the matched trade
        SettlementRequest legitimateReq = new SettlementRequest();
        legitimateReq.setTradeId(TRADE_ID);
        legitimateReq.setTransferAmount(new BigDecimal("65.00"));

        SettlementResponse settled = settlementService.settle(legitimateReq, "BUYER", BUYER_ID);

        assertThat(settled).isNotNull();
        assertThat(settled.getTradeId()).isEqualTo(TRADE_ID);
        assertThat(settled.getSettlementStatus()).isEqualTo(SettlementStatus.SETTLED);
        assertThat(settled.getTransactionHash()).isNotBlank();
        assertThat(settled.getTransactionHash()).hasSize(64); // SHA-256 hex digest length

        // Verify Matching Service was notified to close trade lifecycle
        verify(matchingServiceClient, times(1)).markTradeSettled(TRADE_ID);

        // Step 3: Cryptographic micro-ledger hash verification
        VerifyResponse verifyResult = settlementService.verify(settled.getSettlementId());
        assertThat(verifyResult.isVerified()).isTrue();
        assertThat(verifyResult.getStoredHash()).isEqualTo(settled.getTransactionHash());
        assertThat(verifyResult.getRecomputedHash()).isEqualTo(settled.getTransactionHash());

        // Step 4: Duplicate settlement prevention (idempotency / double-spend defense)
        assertThatThrownBy(() -> settlementService.settle(legitimateReq, "BUYER", BUYER_ID))
                .isInstanceOf(SettlementConflictException.class)
                .hasMessageContaining("has already been settled");
    }
}
