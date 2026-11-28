package com.ecogrid.matching.service;

import com.ecogrid.matching.dto.MatchRequest;
import com.ecogrid.matching.dto.TradeResponse;
import com.ecogrid.matching.entity.Listing;
import com.ecogrid.matching.entity.ListingStatus;
import com.ecogrid.matching.entity.Trade;
import com.ecogrid.matching.exception.NoMatchFoundException;
import com.ecogrid.matching.repository.ListingRepository;
import com.ecogrid.matching.repository.TradeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The order-clearing algorithm (FR-06).
 *
 * Given a buy order (amount + max acceptable price), candidates are every
 * ACTIVE or PARTIALLY_FILLED listing priced at or below the buyer's ceiling,
 * excluding the buyer's own listings, in price-time priority (cheapest first,
 * oldest first among equal prices). The best candidate is locked
 * ({@code SELECT ... FOR UPDATE}) and re-checked under the lock, so two
 * concurrent orders can never sell the same kWh twice; if another order
 * drained it first, the next candidate is tried.
 *
 *  matchedAmount  = min(buyer.energyAmount, bestListing.availableAmount)
 *  clearingPrice  = bestListing.pricePerUnit   (uniform-price-at-the-ask model)
 *
 * An order fills from one listing per call; the response reports what was
 * actually matched. If nothing qualifies, {@link NoMatchFoundException}
 * (HTTP 404 NO_MATCH_FOUND) is thrown.
 *
 * Idempotency: if the buyer sends an {@code Idempotency-Key} that already
 * produced a trade, that trade is returned and no new energy is reserved.
 */
@Service
public class MatchingEngine {

    static final EnumSet<ListingStatus> OPEN_STATUSES = EnumSet.of(ListingStatus.ACTIVE, ListingStatus.PARTIALLY_FILLED);

    private final ListingRepository listingRepository;
    private final TradeRepository tradeRepository;

    public MatchingEngine(ListingRepository listingRepository, TradeRepository tradeRepository) {
        this.listingRepository = listingRepository;
        this.tradeRepository = tradeRepository;
    }

    @Transactional
    public TradeResponse match(MatchRequest request) {
        return match(request, null);
    }

    @Transactional
    public TradeResponse match(MatchRequest request, String idempotencyKey) {
        String key = StringUtils.hasText(idempotencyKey) ? idempotencyKey.trim() : null;
        if (key != null) {
            Optional<Trade> previous = tradeRepository.findByBuyerIdAndIdempotencyKey(request.getBuyerId(), key);
            if (previous.isPresent()) {
                return toResponse(previous.get());
            }
        }

        List<UUID> candidates = listingRepository.findCandidateIds(OPEN_STATUSES, request.getMaxPrice(), request.getBuyerId());
        for (UUID candidateId : candidates) {
            Optional<Listing> locked = listingRepository.findByIdWithLock(candidateId);
            if (locked.isEmpty()) {
                continue;
            }
            Listing listing = locked.get();
            if (!OPEN_STATUSES.contains(listing.getStatus())
                    || listing.getAvailableAmount().compareTo(BigDecimal.ZERO) <= 0
                    || listing.getSellerId().equals(request.getBuyerId())) {
                continue; // drained or closed by a concurrent order while we waited for the lock
            }
            return fill(listing, request, key);
        }
        throw new NoMatchFoundException();
    }

    private TradeResponse fill(Listing listing, MatchRequest request, String idempotencyKey) {
        BigDecimal matchedAmount = request.getEnergyAmount().min(listing.getAvailableAmount());
        BigDecimal remaining = listing.getAvailableAmount().subtract(matchedAmount);
        listing.setAvailableAmount(remaining);
        listing.setStatus(remaining.compareTo(BigDecimal.ZERO) == 0 ? ListingStatus.FILLED : ListingStatus.PARTIALLY_FILLED);
        listingRepository.save(listing);

        Trade trade = new Trade();
        trade.setListingId(listing.getListingId());
        trade.setSellerId(listing.getSellerId());
        trade.setBuyerId(request.getBuyerId());
        trade.setEnergyAmount(matchedAmount);
        trade.setClearingPrice(listing.getPricePerUnit());
        trade.setIdempotencyKey(idempotencyKey);
        return toResponse(tradeRepository.save(trade));
    }

    private TradeResponse toResponse(Trade saved) {
        return new TradeResponse(
                saved.getTradeId(), saved.getListingId(), saved.getSellerId(), saved.getBuyerId(),
                saved.getEnergyAmount(), saved.getClearingPrice(), saved.getTradeStatus(),
                saved.getCreatedAt(), saved.getUpdatedAt());
    }
}
