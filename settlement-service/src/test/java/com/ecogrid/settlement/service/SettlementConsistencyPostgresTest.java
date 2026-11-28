package com.ecogrid.settlement.service;

import com.ecogrid.settlement.client.MatchingServiceClient;
import com.ecogrid.settlement.client.TradeDetails;
import com.ecogrid.settlement.config.LoadBalancerConfig;
import com.ecogrid.settlement.dto.SettlementRequest;
import com.ecogrid.settlement.dto.SettlementResponse;
import com.ecogrid.settlement.dto.VerifyResponse;
import com.ecogrid.settlement.entity.SettlementOutbox;
import com.ecogrid.settlement.entity.SettlementOutboxStatus;
import com.ecogrid.settlement.entity.SettlementStatus;
import com.ecogrid.settlement.exception.MatchingServiceUnavailableException;
import com.ecogrid.settlement.repository.SettlementOutboxRepository;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

/**
 * Repeatable real-PostgreSQL integration tests verifying fixes for:
 * - CRIT-01: Real HTTP PATCH via LoadBalancerConfig (JdkClientHttpRequestFactory) with X-Internal-Token.
 * - HIGH-01: Transactional outbox atomic commit, exponential-backoff retry, and idempotent crash recovery.
 * - MED-02: SHA-256 integrity verification and tamper detection.
 */
@SpringBootTest
@TestPropertySource(properties = {
        "eureka.client.enabled=false",
        "ecogrid.internal.token=test-internal-token-value",
        "ecogrid.outbox.poll-interval-ms=600000"
})
class SettlementConsistencyPostgresTest {

    private static final UUID TRADE_ID = UUID.fromString("88888888-8888-4888-8888-888888888881");
    private static final UUID LISTING_ID = UUID.fromString("88888888-8888-4888-8888-888888888882");
    private static final UUID DB_SELLER_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID DB_BUYER_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");
    private static final UUID SELLER_ID = UUID.fromString("7e570000-0000-4000-8000-00000000c001");
    private static final UUID BUYER_ID = UUID.fromString("7e570000-0000-4000-8000-00000000c002");

    @Autowired
    private SettlementService settlementService;

    @Autowired
    private SettlementOutboxRepository outboxRepository;

    @Autowired
    private WalletService walletService;

    @Autowired
    private SettlementOutboxProcessor outboxProcessor;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockBean
    private MatchingServiceClient matchingServiceClient;

    @BeforeEach
    void setUp() {
        cleanUp();
        jdbcTemplate.update(
                "INSERT INTO trades (trade_id, seller_id, buyer_id, energy_amount, clearing_price, trade_status) VALUES (?, ?, ?, ?, ?, ?)",
                TRADE_ID, DB_SELLER_ID, DB_BUYER_ID, new BigDecimal("5.000"), new BigDecimal("4.00"), "TRANSFER");
        when(matchingServiceClient.getTrade(TRADE_ID)).thenReturn(new TradeDetails(
                TRADE_ID, LISTING_ID, SELLER_ID, BUYER_ID,
                new BigDecimal("5.000"), new BigDecimal("4.00"), "TRANSFER", Instant.now(), Instant.now()));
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

    @Test
    @DisplayName("CRIT-01 Regression: LoadBalancerConfig supports live HTTP PATCH with X-Internal-Token")
    void loadBalancerRestClient_supportsHttpPatch_withInternalToken() throws Exception {
        AtomicReference<String> receivedMethod = new AtomicReference<>();
        AtomicReference<String> receivedToken = new AtomicReference<>();

        HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/api/matching/trades/test/status", exchange -> {
            receivedMethod.set(exchange.getRequestMethod());
            receivedToken.set(exchange.getRequestHeaders().getFirst("X-Internal-Token"));
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
        });
        server.start();
        try {
            LoadBalancerConfig cfg = new LoadBalancerConfig();
            RestClient client = cfg.loadBalancedRestClientBuilder(2000, 5000)
                    .baseUrl("http://localhost:" + server.getAddress().getPort())
                    .defaultHeader("X-Internal-Token", "test-internal-token-value")
                    .build();

            client.patch()
                    .uri("/api/matching/trades/test/status")
                    .body(Map.of("tradeStatus", "SETTLED"))
                    .retrieve()
                    .toBodilessEntity();

            assertThat(receivedMethod.get()).isEqualTo("PATCH");
            assertThat(receivedToken.get()).isEqualTo("test-internal-token-value");
        } finally {
            server.stop(0);
        }
    }

    @Test
    @DisplayName("HIGH-01: Outbox holds PROCESSING on transient Matching outage and recovers to SETTLED without double-debit")
    void transactionalOutbox_recoversAfterTransientMatchingFailure() {
        walletService.deposit(BUYER_ID, new BigDecimal("50.00"));

        // First markTradeSettled fails (e.g. Matching crashed right after local commit),
        // second call succeeds when Matching recovers.
        doThrow(new MatchingServiceUnavailableException(new RuntimeException("temporary outage")))
                .doNothing()
                .when(matchingServiceClient).markTradeSettled(TRADE_ID);

        SettlementRequest req = new SettlementRequest();
        req.setTradeId(TRADE_ID);

        SettlementResponse initial = settlementService.settle(req, "BUYER", BUYER_ID);

        // Pending sync MUST NOT be reported as SETTLED yet!
        assertThat(initial.getSettlementStatus()).isEqualTo(SettlementStatus.PROCESSING);
        assertThat(walletService.getOrCreate(BUYER_ID).balance()).isEqualByComparingTo("30.00");
        assertThat(walletService.getOrCreate(SELLER_ID).balance()).isEqualByComparingTo("20.00");

        SettlementOutbox pending = outboxRepository.findByTradeId(TRADE_ID).orElseThrow();
        assertThat(pending.getStatus()).isEqualTo(SettlementOutboxStatus.PENDING);
        assertThat(pending.getAttempts()).isEqualTo(1);
        assertThat(pending.getNextRetryAt()).isAfter(pending.getCreatedAt());

        // Simulate outbox retry / reconciliation once Matching recovers
        SettlementResponse reconciled = settlementService.retry(initial.getSettlementId());
        assertThat(reconciled.getSettlementStatus()).isEqualTo(SettlementStatus.SETTLED);

        SettlementOutbox delivered = outboxRepository.findByTradeId(TRADE_ID).orElseThrow();
        assertThat(delivered.getStatus()).isEqualTo(SettlementOutboxStatus.DELIVERED);
        assertThat(delivered.getDeliveredAt()).isNotNull();

        // Zero double-debit or duplicate wallet transactions
        assertThat(walletService.getOrCreate(BUYER_ID).balance()).isEqualByComparingTo("30.00");
        assertThat(walletService.getOrCreate(SELLER_ID).balance()).isEqualByComparingTo("20.00");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM wallet_transactions WHERE trade_id = ?", Integer.class, TRADE_ID)).isEqualTo(2);
    }

    @Test
    @DisplayName("MED-02: API-generated settlement passes SHA-256 verify and tampered record fails")
    void settlementHash_verifiesCleanRecord_andDetectsTampering() {
        walletService.deposit(BUYER_ID, new BigDecimal("50.00"));
        SettlementRequest req = new SettlementRequest();
        req.setTradeId(TRADE_ID);

        SettlementResponse settled = settlementService.settle(req, "BUYER", BUYER_ID);
        assertThat(settled.getSettlementStatus()).isEqualTo(SettlementStatus.SETTLED);

        VerifyResponse clean = settlementService.verify(settled.getSettlementId(), "BUYER", BUYER_ID);
        assertThat(clean.isVerified()).isTrue();

        // Intentionally tamper with the isolated test-only settlement amount in PostgreSQL
        jdbcTemplate.update("UPDATE settlements SET transfer_amount = 999.99 WHERE settlement_id = ?",
                settled.getSettlementId());

        VerifyResponse tampered = settlementService.verify(settled.getSettlementId(), "BUYER", BUYER_ID);
        assertThat(tampered.isVerified()).isFalse();
        assertThat(tampered.getStoredHash()).isNotEqualTo(tampered.getRecomputedHash());
    }

    @Test
    @DisplayName("Concurrency: 4 simultaneous settlement attempts debit buyer ONCE and never revert SETTLING lock")
    void concurrentSettlementAttempts_preventDoubleSpend_andDoNotRevertLock() throws Exception {
        walletService.deposit(BUYER_ID, new BigDecimal("100.00"));

        int threads = 4;
        var latch = new java.util.concurrent.CountDownLatch(1);
        var executor = java.util.concurrent.Executors.newFixedThreadPool(threads);
        var successes = new java.util.concurrent.atomic.AtomicInteger(0);
        var conflicts = new java.util.concurrent.atomic.AtomicInteger(0);
        var unexpected = new java.util.concurrent.CopyOnWriteArrayList<Throwable>();

        java.util.List<java.util.concurrent.Future<?>> futures = new java.util.ArrayList<>();
        for (int i = 0; i < threads; i++) {
            futures.add(executor.submit(() -> {
                try {
                    latch.await();
                    SettlementRequest req = new SettlementRequest();
                    req.setTradeId(TRADE_ID);
                    SettlementResponse res = settlementService.settle(req, "BUYER", BUYER_ID);
                    if (res.getSettlementStatus() == SettlementStatus.SETTLED) {
                        successes.incrementAndGet();
                    }
                } catch (com.ecogrid.settlement.exception.SettlementConflictException ex) {
                    conflicts.incrementAndGet();
                } catch (Throwable t) {
                    unexpected.add(t);
                }
            }));
        }
        latch.countDown();
        for (var f : futures) {
            f.get(15, java.util.concurrent.TimeUnit.SECONDS);
        }
        executor.shutdownNow();

        assertThat(unexpected).isEmpty();
        assertThat(successes.get()).isEqualTo(1);
        assertThat(conflicts.get()).isEqualTo(threads - 1);
        // Wallet debited ONCE (20.00) and seller credited ONCE (20.00)
        assertThat(walletService.getOrCreate(BUYER_ID).balance()).isEqualByComparingTo("80.00");
        assertThat(walletService.getOrCreate(SELLER_ID).balance()).isEqualByComparingTo("20.00");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM wallet_transactions WHERE trade_id = ?", Integer.class, TRADE_ID)).isEqualTo(2);
        // Losing threads must NEVER revert the SETTLING lock!
        verify(matchingServiceClient, never()).revertTradeSettling(any(), any());
    }

    @Test
    @DisplayName("Concurrency: 5 simultaneous wallet debits across distinct trades never allow negative balance")
    void concurrentWalletDebits_acrossDistinctTrades_enforceBalanceAndLedgerConsistency() throws Exception {
        // Buyer has 50.00 INR; each of 5 concurrent trades costs 20.00 INR -> at most 2 can succeed!
        walletService.deposit(BUYER_ID, new BigDecimal("50.00"));

        java.util.List<UUID> tradeIds = new java.util.ArrayList<>();
        for (int i = 0; i < 5; i++) {
            UUID tid = UUID.fromString("88888888-8888-4888-8888-88888888889" + i);
            tradeIds.add(tid);
            jdbcTemplate.update(
                    "INSERT INTO trades (trade_id, seller_id, buyer_id, energy_amount, clearing_price, trade_status) VALUES (?, ?, ?, ?, ?, ?)",
                    tid, DB_SELLER_ID, DB_BUYER_ID, new BigDecimal("5.000"), new BigDecimal("4.00"), "TRANSFER");
            when(matchingServiceClient.getTrade(tid)).thenReturn(new TradeDetails(
                    tid, LISTING_ID, SELLER_ID, BUYER_ID,
                    new BigDecimal("5.000"), new BigDecimal("4.00"), "TRANSFER", Instant.now(), Instant.now()));
        }

        try {
            var latch = new java.util.concurrent.CountDownLatch(1);
            var executor = java.util.concurrent.Executors.newFixedThreadPool(5);
            var settledCount = new java.util.concurrent.atomic.AtomicInteger(0);
            var insufficientCount = new java.util.concurrent.atomic.AtomicInteger(0);
            var unexpected = new java.util.concurrent.CopyOnWriteArrayList<Throwable>();

            java.util.List<java.util.concurrent.Future<?>> futures = new java.util.ArrayList<>();
            for (UUID tid : tradeIds) {
                futures.add(executor.submit(() -> {
                    try {
                        latch.await();
                        SettlementRequest req = new SettlementRequest();
                        req.setTradeId(tid);
                        SettlementResponse res = settlementService.settle(req, "BUYER", BUYER_ID);
                        if (res.getSettlementStatus() == SettlementStatus.SETTLED) {
                            settledCount.incrementAndGet();
                        }
                    } catch (com.ecogrid.settlement.exception.InsufficientBalanceException ex) {
                        insufficientCount.incrementAndGet();
                    } catch (Throwable t) {
                        unexpected.add(t);
                    }
                }));
            }
            latch.countDown();
            for (var f : futures) {
                f.get(15, java.util.concurrent.TimeUnit.SECONDS);
            }
            executor.shutdownNow();

            assertThat(unexpected).isEmpty();
            assertThat(settledCount.get()).isEqualTo(2);
            assertThat(insufficientCount.get()).isEqualTo(3);
            assertThat(walletService.getOrCreate(BUYER_ID).balance()).isEqualByComparingTo("10.00");
            assertThat(walletService.getOrCreate(SELLER_ID).balance()).isEqualByComparingTo("40.00");
        } finally {
            for (UUID tid : tradeIds) {
                jdbcTemplate.update("DELETE FROM settlement_outbox WHERE trade_id = ?", tid);
                jdbcTemplate.update("DELETE FROM wallet_transactions WHERE trade_id = ?", tid);
                jdbcTemplate.update("DELETE FROM settlements WHERE trade_id = ?", tid);
                jdbcTemplate.update("DELETE FROM trades WHERE trade_id = ?", tid);
            }
        }
    }

    @Test
    @DisplayName("Rollback: Insufficient balance leaves zero settlement, outbox, or debit rows and releases lock")
    void insufficientBalance_rollsBackEntireTransactionAndReleasesLock() {
        walletService.deposit(BUYER_ID, new BigDecimal("19.99")); // 0.01 short of 20.00

        SettlementRequest req = new SettlementRequest();
        req.setTradeId(TRADE_ID);

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> settlementService.settle(req, "BUYER", BUYER_ID))
                .isInstanceOf(com.ecogrid.settlement.exception.InsufficientBalanceException.class);

        assertThat(walletService.getOrCreate(BUYER_ID).balance()).isEqualByComparingTo("19.99");
        assertThat(walletService.getOrCreate(SELLER_ID).balance()).isEqualByComparingTo("0.00");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM settlements WHERE trade_id = ?", Integer.class, TRADE_ID)).isEqualTo(0);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM settlement_outbox WHERE trade_id = ?", Integer.class, TRADE_ID)).isEqualTo(0);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM wallet_transactions WHERE trade_id = ?", Integer.class, TRADE_ID)).isEqualTo(0);
        verify(matchingServiceClient).revertTradeSettling(TRADE_ID, "TRANSFER");
    }

    @Test
    @DisplayName("Restart recovery & duplicate outbox delivery: poller heals PENDING row once and duplicate delivery is a no-op")
    void restartRecoveryAndDuplicateOutboxDelivery_areIdempotent() {
        walletService.deposit(BUYER_ID, new BigDecimal("50.00"));

        // Simulate network timeout immediately after local financial commit
        doThrow(new MatchingServiceUnavailableException(new RuntimeException("read timed out")))
                .doNothing()
                .when(matchingServiceClient).markTradeSettled(TRADE_ID);

        SettlementRequest req = new SettlementRequest();
        req.setTradeId(TRADE_ID);
        SettlementResponse pendingRes = settlementService.settle(req, "BUYER", BUYER_ID);
        assertThat(pendingRes.getSettlementStatus()).isEqualTo(SettlementStatus.PROCESSING);

        // Simulate time advancing past backoff (or service restart reading due outbox rows from PostgreSQL)
        jdbcTemplate.update(
                "UPDATE settlement_outbox SET next_retry_at = now() - interval '5 seconds' WHERE trade_id = ?",
                TRADE_ID);

        outboxProcessor.pollAndDeliverPending();

        SettlementResponse afterPoll = settlementService.findInternalByTradeId(TRADE_ID);
        assertThat(afterPoll.getSettlementStatus()).isEqualTo(SettlementStatus.SETTLED);
        assertThat(outboxRepository.findByTradeId(TRADE_ID).orElseThrow().getStatus())
                .isEqualTo(SettlementOutboxStatus.DELIVERED);

        // Duplicate delivery attempt on already-DELIVERED outbox row MUST be an idempotent no-op
        reset(matchingServiceClient);
        outboxProcessor.deliverBySettlementId(pendingRes.getSettlementId());
        verify(matchingServiceClient, never()).markTradeSettled(any());
        assertThat(walletService.getOrCreate(BUYER_ID).balance()).isEqualByComparingTo("30.00");
        assertThat(walletService.getOrCreate(SELLER_ID).balance()).isEqualByComparingTo("20.00");
    }

    @Test
    @DisplayName("Precision & rounding: HALF_UP financial rounding and reversed lock ordering (buyerId < sellerId)")
    void numericPrecisionAndReversedLockOrder_computeExactHalfUpAmounts() {
        // Use BUYER_ID < SELLER_ID ordering by swapping roles in TradeDetails
        when(matchingServiceClient.getTrade(TRADE_ID)).thenReturn(new TradeDetails(
                TRADE_ID, LISTING_ID, BUYER_ID, SELLER_ID,
                new BigDecimal("0.333"), new BigDecimal("1.005"), "TRANSFER", Instant.now(), Instant.now()));
        // 0.333 * 1.005 = 0.334665 -> 0.33 HALF_UP; deposit 10.005 -> 10.01 HALF_UP
        walletService.deposit(SELLER_ID, new BigDecimal("10.005"));
        assertThat(walletService.getOrCreate(SELLER_ID).balance()).isEqualByComparingTo("10.01");

        SettlementRequest req = new SettlementRequest();
        req.setTradeId(TRADE_ID);
        SettlementResponse settled = settlementService.settle(req, "BUYER", SELLER_ID);

        assertThat(settled.getTransferAmount()).isEqualByComparingTo("0.33");
        assertThat(walletService.getOrCreate(SELLER_ID).balance()).isEqualByComparingTo("9.68");
        assertThat(walletService.getOrCreate(BUYER_ID).balance()).isEqualByComparingTo("0.33");
        assertThat(walletService.transactions(SELLER_ID, org.springframework.data.domain.PageRequest.of(0, 10))
                .getTotalElements()).isEqualTo(2);

        org.assertj.core.api.Assertions.assertThatThrownBy(
                () -> walletService.deposit(BUYER_ID, BigDecimal.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
        org.assertj.core.api.Assertions.assertThatThrownBy(
                () -> walletService.deposit(BUYER_ID, new BigDecimal("-5.00")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
