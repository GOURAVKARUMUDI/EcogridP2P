package com.ecogrid.settlement.service;

import com.ecogrid.settlement.client.TradeDetails;
import com.ecogrid.settlement.entity.Settlement;
import com.ecogrid.settlement.entity.SettlementOutbox;
import com.ecogrid.settlement.entity.SettlementOutboxStatus;
import com.ecogrid.settlement.entity.SettlementStatus;
import com.ecogrid.settlement.exception.SettlementNotFoundException;
import com.ecogrid.settlement.repository.SettlementOutboxRepository;
import com.ecogrid.settlement.repository.SettlementRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class SettlementTransactionHelperTest {

    private SettlementRepository settlementRepository;
    private SettlementOutboxRepository outboxRepository;
    private WalletService walletService;
    private SettlementTransactionHelper helper;

    @BeforeEach
    void setUp() {
        settlementRepository = mock(SettlementRepository.class);
        outboxRepository = mock(SettlementOutboxRepository.class);
        walletService = mock(WalletService.class);
        helper = new SettlementTransactionHelper(settlementRepository, outboxRepository, walletService);
    }

    @Test
    void commitRetryWithOutbox_createsOrUpdatesOutboxAndTransfersFunds() {
        UUID sid = UUID.randomUUID();
        UUID tid = UUID.randomUUID();
        UUID sellerId = UUID.randomUUID();
        UUID buyerId = UUID.randomUUID();
        Settlement existing = new Settlement();
        existing.setSettlementId(sid);
        existing.setTradeId(tid);
        existing.setSettlementStatus(SettlementStatus.FAILED);

        when(settlementRepository.findById(sid)).thenReturn(Optional.of(existing));
        when(settlementRepository.save(any(Settlement.class))).thenAnswer(inv -> inv.getArgument(0));
        when(outboxRepository.findBySettlementId(sid)).thenReturn(Optional.empty());
        when(outboxRepository.save(any(SettlementOutbox.class))).thenAnswer(inv -> inv.getArgument(0));

        TradeDetails trade = new TradeDetails(tid, UUID.randomUUID(), sellerId, buyerId,
                new BigDecimal("5.000"), new BigDecimal("4.00"), "TRANSFER", Instant.now(), Instant.now());

        Settlement saved = helper.commitRetryWithOutbox(sid, trade, new BigDecimal("20.00"), "h1", Instant.now());
        assertThat(saved.getSettlementStatus()).isEqualTo(SettlementStatus.PROCESSING);
        verify(walletService).transferForTrade(buyerId, sellerId, new BigDecimal("20.00"), tid, sid);
        verify(outboxRepository).save(any(SettlementOutbox.class));

        UUID missing = UUID.randomUUID();
        when(settlementRepository.findById(missing)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> helper.commitRetryWithOutbox(missing, trade, BigDecimal.TEN, "h", Instant.now()))
                .isInstanceOf(SettlementNotFoundException.class);
    }

    @Test
    void recordOutboxFailure_handlesBackoffTruncationNullAndTerminalStates() {
        UUID oid = UUID.randomUUID();
        UUID sid = UUID.randomUUID();
        SettlementOutbox outbox = new SettlementOutbox();
        outbox.setOutboxId(oid);
        outbox.setSettlementId(sid);
        outbox.setAttempts(0);
        outbox.setMaxAttempts(2);

        when(outboxRepository.findById(oid)).thenReturn(Optional.of(outbox));
        when(outboxRepository.save(any(SettlementOutbox.class))).thenAnswer(inv -> inv.getArgument(0));

        // 1st failure with long message -> PENDING with backoff and truncated error
        helper.recordOutboxFailure(oid, "x".repeat(600), false);
        assertThat(outbox.getStatus()).isEqualTo(SettlementOutboxStatus.PENDING);
        assertThat(outbox.getAttempts()).isEqualTo(1);
        assertThat(outbox.getLastError()).hasSize(480);

        // 2nd failure hits maxAttempts with null error -> FAILED + marks settlement FAILED if not SETTLED
        Settlement s = new Settlement();
        s.setSettlementId(sid);
        s.setSettlementStatus(SettlementStatus.PROCESSING);
        when(settlementRepository.findById(sid)).thenReturn(Optional.of(s));
        helper.recordOutboxFailure(oid, null, false);
        assertThat(outbox.getStatus()).isEqualTo(SettlementOutboxStatus.FAILED);
        assertThat(outbox.getLastError()).isEqualTo("Unknown error");
        assertThat(s.getSettlementStatus()).isEqualTo(SettlementStatus.FAILED);

        // Terminal failure on already-SETTLED settlement must NOT downgrade SETTLED to FAILED
        s.setSettlementStatus(SettlementStatus.SETTLED);
        helper.recordOutboxFailure(oid, "err", true);
        assertThat(s.getSettlementStatus()).isEqualTo(SettlementStatus.SETTLED);
    }

    @Test
    void resetOutboxForImmediateRetry_rearmsFailedAndSkipsDelivered() {
        UUID sid = UUID.randomUUID();
        SettlementOutbox failed = new SettlementOutbox();
        failed.setSettlementId(sid);
        failed.setStatus(SettlementOutboxStatus.FAILED);
        failed.setAttempts(5);
        when(outboxRepository.findBySettlementId(sid)).thenReturn(Optional.of(failed));

        helper.resetOutboxForImmediateRetry(sid);
        assertThat(failed.getStatus()).isEqualTo(SettlementOutboxStatus.PENDING);
        assertThat(failed.getAttempts()).isEqualTo(0);
        verify(outboxRepository).save(failed);

        reset(outboxRepository);
        SettlementOutbox delivered = new SettlementOutbox();
        delivered.setSettlementId(sid);
        delivered.setStatus(SettlementOutboxStatus.DELIVERED);
        when(outboxRepository.findBySettlementId(sid)).thenReturn(Optional.of(delivered));

        helper.resetOutboxForImmediateRetry(sid);
        verify(outboxRepository, never()).save(any());
    }
}
