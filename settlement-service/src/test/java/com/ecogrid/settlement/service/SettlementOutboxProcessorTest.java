package com.ecogrid.settlement.service;

import com.ecogrid.settlement.client.MatchingServiceClient;
import com.ecogrid.settlement.entity.Settlement;
import com.ecogrid.settlement.entity.SettlementOutbox;
import com.ecogrid.settlement.entity.SettlementOutboxStatus;
import com.ecogrid.settlement.entity.SettlementStatus;
import com.ecogrid.settlement.exception.MatchingServiceUnavailableException;
import com.ecogrid.settlement.repository.SettlementOutboxRepository;
import com.ecogrid.settlement.repository.SettlementRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SettlementOutboxProcessorTest {

    @Mock
    private SettlementOutboxRepository outboxRepository;
    @Mock
    private SettlementRepository settlementRepository;
    @Mock
    private MatchingServiceClient matchingServiceClient;
    @Mock
    private SettlementTransactionHelper txHelper;

    private SettlementOutboxProcessor processor;
    private UUID settlementId;
    private UUID tradeId;
    private UUID outboxId;

    @BeforeEach
    void setUp() {
        processor = new SettlementOutboxProcessor(outboxRepository, settlementRepository, matchingServiceClient, txHelper);
        settlementId = UUID.randomUUID();
        tradeId = UUID.randomUUID();
        outboxId = UUID.randomUUID();
    }

    private SettlementOutbox pendingOutbox() {
        SettlementOutbox ob = new SettlementOutbox();
        ob.setOutboxId(outboxId);
        ob.setSettlementId(settlementId);
        ob.setTradeId(tradeId);
        ob.setStatus(SettlementOutboxStatus.PENDING);
        ob.setAttempts(0);
        ob.setMaxAttempts(8);
        return ob;
    }

    @Test
    @DisplayName("deliverBySettlementId returns immediately when outbox entry is already DELIVERED")
    void deliverBySettlementId_skipsWhenAlreadyDelivered() {
        SettlementOutbox delivered = pendingOutbox();
        delivered.setStatus(SettlementOutboxStatus.DELIVERED);
        Settlement settled = new Settlement();
        settled.setSettlementId(settlementId);
        settled.setSettlementStatus(SettlementStatus.SETTLED);

        when(outboxRepository.findBySettlementId(settlementId)).thenReturn(Optional.of(delivered));
        when(settlementRepository.findById(settlementId)).thenReturn(Optional.of(settled));

        Settlement result = processor.deliverBySettlementId(settlementId);

        assertThat(result.getSettlementStatus()).isEqualTo(SettlementStatus.SETTLED);
        verify(matchingServiceClient, never()).markTradeSettled(any());
    }

    @Test
    @DisplayName("pollAndDeliverPending relays all due PENDING outbox events to Matching Service")
    void pollAndDeliverPending_processesDueEvents() {
        SettlementOutbox due = pendingOutbox();
        Settlement settled = new Settlement();
        settled.setSettlementId(settlementId);
        settled.setSettlementStatus(SettlementStatus.SETTLED);

        when(outboxRepository.findTop20ByStatusAndNextRetryAtLessThanEqualOrderByNextRetryAtAsc(
                eq(SettlementOutboxStatus.PENDING), any(Instant.class)))
                .thenReturn(List.of(due));
        when(txHelper.markOutboxDelivered(outboxId)).thenReturn(settled);

        processor.pollAndDeliverPending();

        verify(matchingServiceClient).markTradeSettled(tradeId);
        verify(txHelper).markOutboxDelivered(outboxId);
    }

    @Test
    @DisplayName("processOutboxEvent schedules retry on MatchingServiceUnavailableException without throwing")
    void processOutboxEvent_recordsFailureOnOutage() {
        SettlementOutbox due = pendingOutbox();
        Settlement processing = new Settlement();
        processing.setSettlementId(settlementId);
        processing.setSettlementStatus(SettlementStatus.PROCESSING);

        doThrow(new MatchingServiceUnavailableException(new RuntimeException("down")))
                .when(matchingServiceClient).markTradeSettled(tradeId);
        when(settlementRepository.findById(settlementId)).thenReturn(Optional.of(processing));

        Settlement result = processor.processOutboxEvent(due);

        assertThat(result.getSettlementStatus()).isEqualTo(SettlementStatus.PROCESSING);
        verify(txHelper).recordOutboxFailure(eq(outboxId), any(), eq(false));
    }

    @Test
    @DisplayName("processOutboxEvent records unexpected runtime errors gracefully")
    void processOutboxEvent_handlesUnexpectedError() {
        SettlementOutbox due = pendingOutbox();
        Settlement processing = new Settlement();
        processing.setSettlementId(settlementId);
        processing.setSettlementStatus(SettlementStatus.PROCESSING);

        doThrow(new IllegalStateException("unexpected"))
                .when(matchingServiceClient).markTradeSettled(tradeId);
        when(settlementRepository.findById(settlementId)).thenReturn(Optional.of(processing));

        Settlement result = processor.processOutboxEvent(due);

        assertThat(result.getSettlementStatus()).isEqualTo(SettlementStatus.PROCESSING);
        verify(txHelper).recordOutboxFailure(eq(outboxId), eq("unexpected"), eq(false));
    }
}
