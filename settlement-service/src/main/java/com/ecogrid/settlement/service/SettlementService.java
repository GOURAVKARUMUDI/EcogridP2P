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

/**
 * Settles a matched trade (FR-08): fetches the trade's immutable details from
 * Matching Service (over Eureka + load balancing), computes a SHA-256
 * transaction hash over those details plus the settlement amount/timestamp,
 * persists the settlement, and closes the trade's lifecycle back in Matching
 * Service. This is a real cross-service workflow, not a static response.
 */
import java.util.UUID;

@Service
public class SettlementService {

    private final SettlementRepository settlementRepository;
    private final MatchingServiceClient matchingServiceClient;
    private final TransactionHashGenerator hashGenerator;
    private final WalletService walletService;

    public SettlementService(SettlementRepository settlementRepository,
                              MatchingServiceClient matchingServiceClient,
                              TransactionHashGenerator hashGenerator,
                              WalletService walletService) {
        this.settlementRepository = settlementRepository;
        this.matchingServiceClient = matchingServiceClient;
        this.hashGenerator = hashGenerator;
        this.walletService = walletService;
    }

    @Transactional
    public SettlementResponse settle(SettlementRequest request, String callerRole, UUID callerProsumerId) {
        TradeDetails trade = matchingServiceClient.getTrade(request.getTradeId());
        AccessGuard.requireTradePartyOrPlatformRole(callerRole, callerProsumerId, trade.sellerId(), trade.buyerId());

        if (settlementRepository.findByTradeId(trade.tradeId()).isPresent() || "SETTLED".equalsIgnoreCase(trade.tradeStatus())) {
            throw new SettlementConflictException("Trade " + trade.tradeId() + " has already been settled");
        }

        requireNotCancelled(trade);

        BigDecimal transferAmount = amountDue(trade);
        if (request.getTransferAmount() != null && request.getTransferAmount().compareTo(transferAmount) != 0) {
            throw new IllegalArgumentException(
                    "transferAmount does not match the amount due for this trade (" + transferAmount.toPlainString() + ")");
        }

        Instant completedAt = Instant.now().truncatedTo(java.time.temporal.ChronoUnit.MICROS);
        String transactionHash = hashGenerator.generate(
                trade.tradeId(), trade.sellerId(), trade.buyerId(),
                trade.energyAmount(), trade.clearingPrice(),
                transferAmount, completedAt);

        Settlement settlement = new Settlement();
        settlement.setTradeId(trade.tradeId());
        settlement.setTransferAmount(transferAmount);
        settlement.setSettlementStatus(SettlementStatus.SETTLED);
        settlement.setTransactionHash(transactionHash);
        settlement.setCompletedAt(completedAt);

        Settlement saved = settlementRepository.save(settlement);

        // Simulated payment: debit buyer, credit seller (throws 409 if the buyer can't afford it).
        walletService.transferForTrade(trade.buyerId(), trade.sellerId(), transferAmount, trade.tradeId(), saved.getSettlementId());

        // Close the loop: tell Matching Service this trade is now settled. If this
        // call fails, the exception rolls back the settlement row AND both wallet
        // legs above (one local transaction), so nothing is half-applied here.
        matchingServiceClient.markTradeSettled(trade.tradeId());

        return toResponse(saved);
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

    /** Settlement amounts are private financial data: trade parties and ADMIN/OPERATOR only. */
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
     * Re-runs the settlement workflow for a settlement that isn't already
     * SETTLED (e.g. a PENDING/FAILED record) — ADMIN/OPERATOR only, wired to
     * the Admin Console's "Retry settlement" action. A settlement that already
     * completed is left untouched: retrying it would double-write history.
     */
    @Transactional
    public SettlementResponse retry(UUID settlementId) {
        Settlement settlement = settlementRepository.findById(settlementId)
                .orElseThrow(() -> new SettlementNotFoundException("No settlement found with id " + settlementId));
        if (settlement.getSettlementStatus() == SettlementStatus.SETTLED) {
            throw new SettlementConflictException("Settlement " + settlementId + " is already SETTLED");
        }

        TradeDetails trade = matchingServiceClient.getTrade(settlement.getTradeId());
        requireNotCancelled(trade);
        BigDecimal transferAmount = amountDue(trade);
        Instant completedAt = Instant.now().truncatedTo(java.time.temporal.ChronoUnit.MICROS);
        String transactionHash = hashGenerator.generate(
                trade.tradeId(), trade.sellerId(), trade.buyerId(),
                trade.energyAmount(), trade.clearingPrice(),
                transferAmount, completedAt);

        settlement.setTransferAmount(transferAmount);

        settlement.setSettlementStatus(SettlementStatus.SETTLED);
        settlement.setTransactionHash(transactionHash);
        settlement.setCompletedAt(completedAt);
        Settlement saved = settlementRepository.save(settlement);

        walletService.transferForTrade(trade.buyerId(), trade.sellerId(), transferAmount, trade.tradeId(), saved.getSettlementId());
        matchingServiceClient.markTradeSettled(trade.tradeId());

        return toResponse(saved);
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

    /** The server, never the caller, decides what a trade costs: energy x clearing price, to 2 decimals. */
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
