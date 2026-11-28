package com.ecogrid.matching.service;

import com.ecogrid.matching.client.SettlementVerificationClient;
import com.ecogrid.matching.dto.TradeResponse;
import com.ecogrid.matching.entity.Trade;
import com.ecogrid.matching.entity.TradeStatus;
import com.ecogrid.matching.exception.InvalidTradeStateTransitionException;
import com.ecogrid.matching.exception.TradeNotFoundException;
import com.ecogrid.matching.entity.ListingStatus;
import com.ecogrid.matching.repository.ListingRepository;
import com.ecogrid.matching.repository.TradeRepository;
import java.math.BigDecimal;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

import java.util.UUID;

@Service
public class TradeService {

    private static final Logger log = LoggerFactory.getLogger(TradeService.class);

    private final TradeRepository tradeRepository;
    private final ListingRepository listingRepository;
    private final SettlementVerificationClient settlementVerificationClient;
    private final long settlingTimeoutSeconds;

    public TradeService(TradeRepository tradeRepository, ListingRepository listingRepository) {
        this(tradeRepository, listingRepository, null, 60L);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public TradeService(TradeRepository tradeRepository,
                        ListingRepository listingRepository,
                        @org.springframework.lang.Nullable
                        SettlementVerificationClient settlementVerificationClient,
                        @Value("${ecogrid.trade.settling-timeout-seconds:60}") long settlingTimeoutSeconds) {
        this.tradeRepository = tradeRepository;
        this.listingRepository = listingRepository;
        this.settlementVerificationClient = settlementVerificationClient;
        this.settlingTimeoutSeconds = settlingTimeoutSeconds;
    }

    /**
     * Crash-recovery lease sweep: if Settlement Service crashed after acquiring
     * the remote SETTLING lock, consults Settlement Service before deciding:
     * - NOT_FOUND: safe to revert stale SETTLING trade back to TRANSFER.
     * - COMMITTED: wallet transfer already happened — NEVER reopen to TRANSFER;
     *   advance to SETTLED to preserve financial consistency.
     * - UNAVAILABLE: hold SETTLING safely until Settlement Service responds.
     */
    @Scheduled(fixedDelayString = "${ecogrid.trade.settling-sweep-ms:15000}")
    @Transactional
    public int releaseStaleSettlingTrades() {
        Instant cutoff = Instant.now().minusSeconds(settlingTimeoutSeconds);
        List<Trade> stale = tradeRepository.findByTradeStatusAndUpdatedAtBefore(TradeStatus.SETTLING, cutoff);
        int released = 0;
        for (Trade t : stale) {
            Optional<Trade> locked = tradeRepository.findByIdWithLock(t.getTradeId());
            if (locked.isPresent() && locked.get().getTradeStatus() == TradeStatus.SETTLING) {
                if (settlementVerificationClient != null) {
                    SettlementVerificationClient.LookupStatus status =
                            settlementVerificationClient.checkSettlementExists(t.getTradeId());
                    if (status == SettlementVerificationClient.LookupStatus.COMMITTED) {
                        locked.get().setTradeStatus(TradeStatus.SETTLED);
                        tradeRepository.save(locked.get());
                        log.warn("Stale SETTLING trade {} already financially settled; healed directly to SETTLED",
                                t.getTradeId());
                        continue;
                    }
                    if (status == SettlementVerificationClient.LookupStatus.UNAVAILABLE) {
                        log.warn("Skipping stale SETTLING release for trade {} because Settlement Service is unreachable",
                                t.getTradeId());
                        continue;
                    }
                }
                locked.get().setTradeStatus(TradeStatus.TRANSFER);
                tradeRepository.save(locked.get());
                released++;
                log.warn("Released stale SETTLING trade {} back to TRANSFER after {}s lease timeout",
                        t.getTradeId(), settlingTimeoutSeconds);
            }
        }
        return released;
    }

    @Transactional(readOnly = true)
    public List<TradeResponse> findAll(TradeStatus statusFilter, UUID ownerProsumerId) {
        List<Trade> trades = statusFilter == null
                ? tradeRepository.findAll()
                : tradeRepository.findByTradeStatus(statusFilter);
        return trades.stream()
                .filter(t -> ownerProsumerId == null
                        || ownerProsumerId.equals(t.getSellerId())
                        || ownerProsumerId.equals(t.getBuyerId()))
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public TradeResponse findById(UUID id) {
        return toResponse(getOrThrow(id));
    }

    @Transactional
    public TradeResponse updateStatus(UUID id, TradeStatus newStatus) {
        Trade trade = tradeRepository.findByIdWithLock(id)
                .orElseThrow(() -> new TradeNotFoundException(id));
        validateStateTransition(trade, newStatus);
        if (newStatus == TradeStatus.CANCELLED && trade.getTradeStatus() != TradeStatus.CANCELLED) {
            releaseReservedEnergy(trade);
        }
        trade.setTradeStatus(newStatus);
        return toResponse(tradeRepository.save(trade));
    }

    private void validateStateTransition(Trade trade, TradeStatus newStatus) {
        TradeStatus current = trade.getTradeStatus();
        if (current == newStatus) {
            return;
        }
        if (current == TradeStatus.SETTLED || current == TradeStatus.CANCELLED) {
            throw new InvalidTradeStateTransitionException(trade.getTradeId(), current, newStatus);
        }
        if (current == TradeStatus.SETTLING) {
            // Once settlement has started, only SETTLED (or internal rollback to MATCHED/TRANSFER)
            // is allowed — CANCELLED is blocked to prevent concurrent cancellation.
            if (newStatus == TradeStatus.SETTLED || newStatus == TradeStatus.MATCHED || newStatus == TradeStatus.TRANSFER) {
                return;
            }
            throw new InvalidTradeStateTransitionException(trade.getTradeId(), current, newStatus);
        }
        if (current == TradeStatus.MATCHED) {
            if (newStatus == TradeStatus.TRANSFER || newStatus == TradeStatus.SETTLING
                    || newStatus == TradeStatus.SETTLED || newStatus == TradeStatus.CANCELLED) {
                return;
            }
        } else if (current == TradeStatus.TRANSFER) {
            if (newStatus == TradeStatus.SETTLING || newStatus == TradeStatus.SETTLED
                    || newStatus == TradeStatus.CANCELLED) {
                return;
            }
        }
        throw new InvalidTradeStateTransitionException(trade.getTradeId(), current, newStatus);
    }

    /**
     * Compensation for a cancelled trade: the kWh it reserved go back to the
     * listing (unless the seller has since withdrawn the listing).
     */
    private void releaseReservedEnergy(Trade trade) {
        if (trade.getListingId() == null) {
            return;
        }
        listingRepository.findByIdWithLock(trade.getListingId()).ifPresent(listing -> {
            if (listing.getStatus() == ListingStatus.CANCELLED) {
                return;
            }
            BigDecimal restored = listing.getAvailableAmount().add(trade.getEnergyAmount()).min(listing.getEnergyAmount());
            listing.setAvailableAmount(restored);
            listing.setStatus(restored.compareTo(listing.getEnergyAmount()) == 0
                    ? ListingStatus.ACTIVE : ListingStatus.PARTIALLY_FILLED);
            listingRepository.save(listing);
        });
    }

    private Trade getOrThrow(UUID id) {
        Optional<Trade> trade = tradeRepository.findById(id);
        return trade.orElseThrow(() -> new TradeNotFoundException(id));
    }

    private TradeResponse toResponse(Trade trade) {
        return new TradeResponse(
                trade.getTradeId(), trade.getListingId(), trade.getSellerId(), trade.getBuyerId(),
                trade.getEnergyAmount(), trade.getClearingPrice(), trade.getTradeStatus(),
                trade.getCreatedAt(), trade.getUpdatedAt());
    }
}
