package com.ecogrid.settlement.service;

import com.ecogrid.settlement.client.MatchingServiceClient;
import com.ecogrid.settlement.entity.Settlement;
import com.ecogrid.settlement.entity.SettlementOutbox;
import com.ecogrid.settlement.entity.SettlementOutboxStatus;
import com.ecogrid.settlement.exception.MatchingServiceUnavailableException;
import com.ecogrid.settlement.repository.SettlementOutboxRepository;
import com.ecogrid.settlement.repository.SettlementRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Relays committed {@link SettlementOutbox} events to Matching Service outside
 * the local settlement transaction. Runs both immediately after local commit
 * and on a scheduled polling interval so crashes or temporary Matching Service
 * outages are automatically healed.
 */
@Component
public class SettlementOutboxProcessor {

    private static final Logger log = LoggerFactory.getLogger(SettlementOutboxProcessor.class);

    private final SettlementOutboxRepository outboxRepository;
    private final SettlementRepository settlementRepository;
    private final MatchingServiceClient matchingServiceClient;
    private final SettlementTransactionHelper txHelper;

    public SettlementOutboxProcessor(SettlementOutboxRepository outboxRepository,
                                     SettlementRepository settlementRepository,
                                     MatchingServiceClient matchingServiceClient,
                                     SettlementTransactionHelper txHelper) {
        this.outboxRepository = outboxRepository;
        this.settlementRepository = settlementRepository;
        this.matchingServiceClient = matchingServiceClient;
        this.txHelper = txHelper;
    }

    /**
     * Attempts immediate post-commit delivery for a single settlement's outbox event.
     * Never rolls back the already-committed local settlement/wallet transaction.
     * Returns the latest persisted {@link Settlement} (SETTLED on success, or
     * PROCESSING if remote delivery failed and is queued for exponential-backoff retry).
     */
    public Settlement deliverBySettlementId(UUID settlementId) {
        Optional<SettlementOutbox> maybeOutbox = outboxRepository.findBySettlementId(settlementId);
        if (maybeOutbox.isEmpty()) {
            return settlementRepository.findById(settlementId).orElseThrow();
        }
        SettlementOutbox outbox = maybeOutbox.get();
        if (outbox.getStatus() == SettlementOutboxStatus.DELIVERED) {
            return settlementRepository.findById(settlementId).orElseThrow();
        }
        return processOutboxEvent(outbox);
    }

    @Scheduled(fixedDelayString = "${ecogrid.outbox.poll-interval-ms:5000}")
    public void pollAndDeliverPending() {
        List<SettlementOutbox> due = outboxRepository
                .findTop20ByStatusAndNextRetryAtLessThanEqualOrderByNextRetryAtAsc(
                        SettlementOutboxStatus.PENDING, Instant.now());
        for (SettlementOutbox outbox : due) {
            try {
                processOutboxEvent(outbox);
            } catch (Exception ex) {
                log.warn("Outbox delivery error for outboxId={} tradeId={}: {}",
                        outbox.getOutboxId(), outbox.getTradeId(), ex.getMessage());
            }
        }
    }

    public Settlement processOutboxEvent(SettlementOutbox outbox) {
        try {
            // Idempotent remote PATCH: if Matching already marked SETTLED (e.g. crash before ACK),
            // Matching Service returns 200 OK and we complete the local outbox ACK cleanly.
            matchingServiceClient.markTradeSettled(outbox.getTradeId());
            return txHelper.markOutboxDelivered(outbox.getOutboxId());
        } catch (MatchingServiceUnavailableException ex) {
            log.warn("Matching Service unavailable during outbox delivery for tradeId={}, scheduling retry: {}",
                    outbox.getTradeId(), ex.getMessage());
            txHelper.recordOutboxFailure(outbox.getOutboxId(), ex.getMessage(), false);
            return settlementRepository.findById(outbox.getSettlementId()).orElseThrow();
        } catch (RuntimeException ex) {
            log.error("Unexpected failure during outbox delivery for tradeId={}: {}",
                    outbox.getTradeId(), ex.getMessage());
            txHelper.recordOutboxFailure(outbox.getOutboxId(), ex.getMessage(), false);
            return settlementRepository.findById(outbox.getSettlementId()).orElseThrow();
        }
    }
}
