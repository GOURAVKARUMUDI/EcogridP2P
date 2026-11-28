package com.ecogrid.settlement.service;

import com.ecogrid.settlement.client.TradeDetails;
import com.ecogrid.settlement.entity.Settlement;
import com.ecogrid.settlement.entity.SettlementOutbox;
import com.ecogrid.settlement.entity.SettlementOutboxStatus;
import com.ecogrid.settlement.entity.SettlementStatus;
import com.ecogrid.settlement.exception.SettlementNotFoundException;
import com.ecogrid.settlement.repository.SettlementOutboxRepository;
import com.ecogrid.settlement.repository.SettlementRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Owns atomic local PostgreSQL transactions for the settlement outbox pattern.
 * Kept in a dedicated Spring bean so callers (such as {@link SettlementService})
 * always trigger a real transaction commit before making post-commit remote calls.
 */
@Component
public class SettlementTransactionHelper {

    private static final long MAX_BACKOFF_SECONDS = 60L;

    private final SettlementRepository settlementRepository;
    private final SettlementOutboxRepository outboxRepository;
    private final WalletService walletService;

    public SettlementTransactionHelper(SettlementRepository settlementRepository,
                                       SettlementOutboxRepository outboxRepository,
                                       WalletService walletService) {
        this.settlementRepository = settlementRepository;
        this.outboxRepository = outboxRepository;
        this.walletService = walletService;
    }

    /**
     * Atomically writes:
     * 1) settlements row in PROCESSING status (pending remote sync),
     * 2) buyer DEBIT + seller CREDIT + 2 wallet_transactions rows,
     * 3) settlement_outbox row in PENDING status.
     * No remote HTTP calls occur inside this transaction.
     */
    @Transactional
    public Settlement commitSettlementWithOutbox(TradeDetails trade,
                                                 BigDecimal transferAmount,
                                                 String transactionHash,
                                                 Instant completedAt) {
        Settlement settlement = new Settlement();
        settlement.setTradeId(trade.tradeId());
        settlement.setTransferAmount(transferAmount);
        settlement.setSettlementStatus(SettlementStatus.PROCESSING);
        settlement.setTransactionHash(transactionHash);
        settlement.setCompletedAt(completedAt);
        Settlement saved = settlementRepository.save(settlement);

        walletService.transferForTrade(
                trade.buyerId(), trade.sellerId(), transferAmount, trade.tradeId(), saved.getSettlementId());

        SettlementOutbox outbox = new SettlementOutbox();
        outbox.setSettlementId(saved.getSettlementId());
        outbox.setTradeId(trade.tradeId());
        outbox.setEventType("MARK_TRADE_SETTLED");
        outbox.setStatus(SettlementOutboxStatus.PENDING);
        outbox.setAttempts(0);
        outbox.setNextRetryAt(Instant.now());
        outboxRepository.save(outbox);

        return saved;
    }

    /**
     * Used by ADMIN/OPERATOR retry for a legacy PENDING/FAILED settlement that
     * has no outbox row yet: transitions to PROCESSING, transfers wallet funds,
     * and enqueues the outbox event atomically.
     */
    @Transactional
    public Settlement commitRetryWithOutbox(UUID settlementId,
                                            TradeDetails trade,
                                            BigDecimal transferAmount,
                                            String transactionHash,
                                            Instant completedAt) {
        Settlement settlement = settlementRepository.findById(settlementId)
                .orElseThrow(() -> new SettlementNotFoundException("No settlement found with id " + settlementId));

        settlement.setTransferAmount(transferAmount);
        settlement.setSettlementStatus(SettlementStatus.PROCESSING);
        settlement.setTransactionHash(transactionHash);
        settlement.setCompletedAt(completedAt);
        Settlement saved = settlementRepository.save(settlement);

        walletService.transferForTrade(
                trade.buyerId(), trade.sellerId(), transferAmount, trade.tradeId(), saved.getSettlementId());

        SettlementOutbox outbox = outboxRepository.findBySettlementId(settlementId).orElseGet(() -> {
            SettlementOutbox created = new SettlementOutbox();
            created.setSettlementId(saved.getSettlementId());
            created.setTradeId(trade.tradeId());
            created.setEventType("MARK_TRADE_SETTLED");
            return created;
        });
        outbox.setStatus(SettlementOutboxStatus.PENDING);
        outbox.setNextRetryAt(Instant.now());
        outbox.setLastError(null);
        outbox.setUpdatedAt(Instant.now());
        outboxRepository.save(outbox);

        return saved;
    }

    /**
     * Marks both the outbox entry DELIVERED and the settlement SETTLED in a
     * single short local transaction after Matching Service confirms SETTLED.
     */
    @Transactional
    public Settlement markOutboxDelivered(UUID outboxId) {
        SettlementOutbox outbox = outboxRepository.findById(outboxId).orElseThrow();
        Instant now = Instant.now();
        outbox.setStatus(SettlementOutboxStatus.DELIVERED);
        outbox.setDeliveredAt(now);
        outbox.setUpdatedAt(now);
        outbox.setLastError(null);
        outboxRepository.save(outbox);

        Settlement settlement = settlementRepository.findById(outbox.getSettlementId())
                .orElseThrow(() -> new SettlementNotFoundException("No settlement found with id " + outbox.getSettlementId()));
        settlement.setSettlementStatus(SettlementStatus.SETTLED);
        return settlementRepository.save(settlement);
    }

    /**
     * Records a failed delivery attempt with bounded exponential backoff:
     * delay = min(2^attempts, 60) seconds. Marks FAILED once maxAttempts is reached.
     */
    @Transactional
    public void recordOutboxFailure(UUID outboxId, String errorMessage, boolean terminal) {
        outboxRepository.findById(outboxId).ifPresent(outbox -> {
            int nextAttempts = outbox.getAttempts() + 1;
            outbox.setAttempts(nextAttempts);
            outbox.setUpdatedAt(Instant.now());
            String truncated = errorMessage == null ? "Unknown error"
                    : (errorMessage.length() > 480 ? errorMessage.substring(0, 480) : errorMessage);
            outbox.setLastError(truncated);

            if (terminal || nextAttempts >= outbox.getMaxAttempts()) {
                outbox.setStatus(SettlementOutboxStatus.FAILED);
                settlementRepository.findById(outbox.getSettlementId()).ifPresent(s -> {
                    if (s.getSettlementStatus() != SettlementStatus.SETTLED) {
                        s.setSettlementStatus(SettlementStatus.FAILED);
                        settlementRepository.save(s);
                    }
                });
            } else {
                long backoffSeconds = Math.min(1L << Math.min(nextAttempts, 6), MAX_BACKOFF_SECONDS);
                outbox.setStatus(SettlementOutboxStatus.PENDING);
                outbox.setNextRetryAt(Instant.now().plusSeconds(backoffSeconds));
            }
            outboxRepository.save(outbox);
        });
    }

    /** Re-arms a FAILED or PENDING outbox row for immediate retry (reconciliation). */
    @Transactional
    public void resetOutboxForImmediateRetry(UUID settlementId) {
        outboxRepository.findBySettlementId(settlementId).ifPresent(outbox -> {
            if (outbox.getStatus() != SettlementOutboxStatus.DELIVERED) {
                outbox.setStatus(SettlementOutboxStatus.PENDING);
                outbox.setAttempts(0);
                outbox.setNextRetryAt(Instant.now());
                outbox.setLastError(null);
                outbox.setUpdatedAt(Instant.now());
                outboxRepository.save(outbox);
            }
        });
    }
}
