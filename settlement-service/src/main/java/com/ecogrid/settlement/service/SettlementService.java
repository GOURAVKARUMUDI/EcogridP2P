package com.ecogrid.settlement.service;

import com.ecogrid.settlement.client.MatchingServiceClient;
import com.ecogrid.settlement.client.TradeDetails;
import com.ecogrid.settlement.dto.SettlementRequest;
import com.ecogrid.settlement.dto.SettlementResponse;
import com.ecogrid.settlement.dto.VerifyResponse;
import com.ecogrid.settlement.entity.Settlement;
import com.ecogrid.settlement.entity.SettlementStatus;
import com.ecogrid.settlement.exception.SettlementConflictException;
import com.ecogrid.settlement.exception.SettlementNotFoundException;
import com.ecogrid.settlement.repository.SettlementOutboxRepository;
import com.ecogrid.settlement.repository.SettlementRepository;
import com.ecogrid.settlement.security.AccessGuard;
import com.ecogrid.settlement.util.TransactionHashGenerator;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/**
 * Settles a matched trade (FR-08) using a transactional outbox pattern:
 * 1. Fetches trade details from Matching Service and transitions trade to SETTLING
 *    (preventing concurrent cancellation).
 * 2. Commits settlement (PROCESSING), buyer debit, seller credit, wallet ledger
 *    entries, and a PENDING outbox event in ONE atomic local PostgreSQL transaction.
 * 3. After commit, relays SETTLED to Matching Service via {@link SettlementOutboxProcessor},
 *    transitioning settlement to SETTLED only once remote confirmation succeeds.
 */
@Service
public class SettlementService {

    private final SettlementRepository settlementRepository;
    private final SettlementOutboxRepository outboxRepository;
    private final MatchingServiceClient matchingServiceClient;
    private final TransactionHashGenerator hashGenerator;
    private final SettlementTransactionHelper txHelper;
    private final SettlementOutboxProcessor outboxProcessor;

    public SettlementService(SettlementRepository settlementRepository,
                             SettlementOutboxRepository outboxRepository,
                             MatchingServiceClient matchingServiceClient,
                             TransactionHashGenerator hashGenerator,
                             SettlementTransactionHelper txHelper,
                             SettlementOutboxProcessor outboxProcessor) {
        this.settlementRepository = settlementRepository;
        this.outboxRepository = outboxRepository;
        this.matchingServiceClient = matchingServiceClient;
        this.hashGenerator = hashGenerator;
        this.txHelper = txHelper;
        this.outboxProcessor = outboxProcessor;
    }

    public SettlementResponse settle(SettlementRequest request, String callerRole, UUID callerProsumerId) {
        TradeDetails trade = matchingServiceClient.getTrade(request.getTradeId());
        AccessGuard.requireTradePartyOrPlatformRole(callerRole, callerProsumerId, trade.sellerId(), trade.buyerId());

        if (settlementRepository.findByTradeId(trade.tradeId()).isPresent()
                || "SETTLED".equalsIgnoreCase(trade.tradeStatus())) {
            throw new SettlementConflictException("Trade " + trade.tradeId() + " has already been settled");
        }

        requireNotCancelled(trade);

        BigDecimal transferAmount = amountDue(trade);
        if (request.getTransferAmount() != null && request.getTransferAmount().compareTo(transferAmount) != 0) {
            throw new IllegalArgumentException(
                    "transferAmount does not match the amount due for this trade (" + transferAmount.toPlainString() + ")");
        }

        // Acquire settlement lock on the trade in Matching Service so concurrent
        // cancellation is rejected while local wallet + settlement commit runs.
        matchingServiceClient.markTradeSettling(trade.tradeId());

        Instant completedAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
        String transactionHash = hashGenerator.generate(
                trade.tradeId(), trade.sellerId(), trade.buyerId(),
                trade.energyAmount(), trade.clearingPrice(),
                transferAmount, completedAt);

        // Single local PostgreSQL transaction: settlement (PROCESSING) + wallet transfer + outbox (PENDING).
        // If local commit fails:
        //  - If another concurrent request already won and persisted a settlement for this trade,
        //    DO NOT revert the SETTLING lock in Matching Service; return 409 SettlementConflictException.
        //  - Otherwise (e.g. insufficient wallet balance), release the SETTLING lock cleanly.
        Settlement committed;
        try {
            committed = txHelper.commitSettlementWithOutbox(trade, transferAmount, transactionHash, completedAt);
        } catch (RuntimeException ex) {
            if (settlementRepository.findByTradeId(trade.tradeId()).isPresent()) {
                throw new SettlementConflictException(
                        "Trade " + trade.tradeId() + " has already been settled by a concurrent request");
            }
            try {
                matchingServiceClient.revertTradeSettling(trade.tradeId(), trade.tradeStatus());
            } catch (RuntimeException ignored) {
                // Best-effort lock release; original exception takes precedence
            }
            throw ex;
        }

        // Post-commit delivery: sends SETTLED to Matching Service; on success marks SETTLED,
        // otherwise remains PROCESSING with a PENDING outbox event for exponential-backoff retry.
        Settlement latest = outboxProcessor.deliverBySettlementId(committed.getSettlementId());
        return toResponse(latest);
    }

    @Transactional(readOnly = true)
    public SettlementResponse findById(UUID id, String callerRole, UUID callerProsumerId) {
        Settlement settlement = settlementRepository.findById(id)
                .orElseThrow(() -> new SettlementNotFoundException("No settlement found with id " + id));
        requireCanView(settlement.getTradeId(), callerRole, callerProsumerId);
        return toResponse(settlement);
    }

    @Transactional(readOnly = true)
    public SettlementResponse findByTradeId(UUID tradeId, String callerRole, UUID callerProsumerId) {
        Settlement settlement = settlementRepository.findByTradeId(tradeId)
                .orElseThrow(() -> new SettlementNotFoundException("No settlement found for trade " + tradeId));
        requireCanView(tradeId, callerRole, callerProsumerId);
        return toResponse(settlement);
    }

    /**
     * Internal read-only lookup used by Matching Service's stale SETTLING
     * lease sweep (protected strictly by {@code X-Internal-Token} in controller).
     * Never calls back to Matching Service to avoid circular HTTP calls.
     */
    @Transactional(readOnly = true)
    public SettlementResponse findInternalByTradeId(UUID tradeId) {
        Settlement settlement = settlementRepository.findByTradeId(tradeId)
                .orElseThrow(() -> new SettlementNotFoundException("No settlement found for trade " + tradeId));
        return toResponse(settlement);
    }

    private TradeDetails requireCanView(UUID tradeId, String callerRole, UUID callerProsumerId) {
        TradeDetails trade = matchingServiceClient.getTrade(tradeId);
        AccessGuard.requireTradePartyOrPlatformRole(callerRole, callerProsumerId, trade.sellerId(), trade.buyerId(),
                "Only a party to this trade, or ADMIN/OPERATOR, may view its settlement");
        return trade;
    }

    @Transactional(readOnly = true)
    public Page<SettlementResponse> findAll(Pageable pageable, SettlementStatus statusFilter) {
        Page<Settlement> page = statusFilter != null
                ? settlementRepository.findBySettlementStatus(statusFilter, pageable)
                : settlementRepository.findAll(pageable);
        return page.map(this::toResponse);
    }

    /**
     * Reconciles a non-SETTLED settlement (ADMIN/OPERATOR only):
     * - If an outbox row already exists (wallet transfer already committed), re-arms
     *   and delivers the outbox event without double-debiting wallets.
     * - If a legacy PENDING/FAILED settlement has no outbox row yet, completes the
     *   local wallet + outbox commit and delivers it.
     */
    public SettlementResponse retry(UUID settlementId) {
        Settlement settlement = settlementRepository.findById(settlementId)
                .orElseThrow(() -> new SettlementNotFoundException("No settlement found with id " + settlementId));
        if (settlement.getSettlementStatus() == SettlementStatus.SETTLED) {
            throw new SettlementConflictException("Settlement " + settlementId + " is already SETTLED");
        }

        if (outboxRepository.findBySettlementId(settlementId).isPresent()) {
            txHelper.resetOutboxForImmediateRetry(settlementId);
            Settlement reconciled = outboxProcessor.deliverBySettlementId(settlementId);
            return toResponse(reconciled);
        }

        TradeDetails trade = matchingServiceClient.getTrade(settlement.getTradeId());
        requireNotCancelled(trade);
        matchingServiceClient.markTradeSettling(trade.tradeId());

        BigDecimal transferAmount = amountDue(trade);
        Instant completedAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
        String transactionHash = hashGenerator.generate(
                trade.tradeId(), trade.sellerId(), trade.buyerId(),
                trade.energyAmount(), trade.clearingPrice(),
                transferAmount, completedAt);

        Settlement committed = txHelper.commitRetryWithOutbox(
                settlementId, trade, transferAmount, transactionHash, completedAt);
        Settlement latest = outboxProcessor.deliverBySettlementId(committed.getSettlementId());
        return toResponse(latest);
    }

    @Transactional(readOnly = true)
    public VerifyResponse verify(UUID settlementId, String callerRole, UUID callerProsumerId) {
        Settlement settlement = settlementRepository.findById(settlementId)
                .orElseThrow(() -> new SettlementNotFoundException("No settlement found with id " + settlementId));

        TradeDetails trade = requireCanView(settlement.getTradeId(), callerRole, callerProsumerId);
        String recomputed = hashGenerator.generate(
                trade.tradeId(), trade.sellerId(), trade.buyerId(),
                trade.energyAmount(), trade.clearingPrice(),
                settlement.getTransferAmount(), settlement.getCompletedAt());

        boolean verified = recomputed.equals(settlement.getTransactionHash());
        return new VerifyResponse(settlementId, verified, settlement.getTransactionHash(), recomputed);
    }

    private BigDecimal amountDue(TradeDetails trade) {
        return trade.energyAmount().multiply(trade.clearingPrice()).setScale(2, RoundingMode.HALF_UP);
    }

    private void requireNotCancelled(TradeDetails trade) {
        if ("CANCELLED".equalsIgnoreCase(trade.tradeStatus())) {
            throw new SettlementConflictException("Trade " + trade.tradeId() + " is cancelled and cannot be settled");
        }
    }

    private SettlementResponse toResponse(Settlement settlement) {
        return new SettlementResponse(
                settlement.getSettlementId(), settlement.getTradeId(), settlement.getTransferAmount(),
                settlement.getSettlementStatus(), settlement.getTransactionHash(), settlement.getCompletedAt());
    }
}
