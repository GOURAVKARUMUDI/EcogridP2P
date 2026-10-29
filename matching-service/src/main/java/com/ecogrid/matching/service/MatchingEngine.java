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

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

/**
 * The real order-clearing algorithm (FR-06) — not a mocked/hardcoded response.
 *
 * Given a buy order (amount + max acceptable price), this scans every
 * currently ACTIVE or PARTIALLY_FILLED listing whose price is at or below
 * the buyer's ceiling, applies price-time priority (cheapest listing first,
 * oldest among equal prices), and fills the order from the single best
 * listing:
 *
 *  matchedAmount  = min(buyer.energyAmount, bestListing.availableAmount)
 *  clearingPrice  = bestListing.pricePerUnit   (uniform-price-at-the-ask model)
 *
 * If the best listing cannot fully satisfy the requested amount, the trade
 * is created for the matched (partial) quantity — the response reflects what
 * was actually matched, not what was requested. If no listing qualifies at
 * all, {@link NoMatchFoundException} is thrown (HTTP 404 NO_MATCH_FOUND).
 */
@Service
public class MatchingEngine {

    private final ListingRepository listingRepository;
    private final TradeRepository tradeRepository;

    public MatchingEngine(ListingRepository listingRepository, TradeRepository tradeRepository) {
        this.listingRepository = listingRepository;
        this.tradeRepository = tradeRepository;
    }

    @Transactional
    public TradeResponse match(MatchRequest request) {
        List<Listing> eligible = listingRepository
                .findByStatusAndPricePerUnitLessThanEqualOrderByPricePerUnitAsc(ListingStatus.ACTIVE, request.getMaxPrice());

        List<Listing> partiallyFilled = listingRepository
                .findByStatusAndPricePerUnitLessThanEqualOrderByPricePerUnitAsc(ListingStatus.PARTIALLY_FILLED, request.getMaxPrice());

        Listing candidate = concatSortedByPriceThenAge(eligible, partiallyFilled)
                .stream()
                .filter(l -> l.getAvailableAmount().compareTo(BigDecimal.ZERO) > 0)
                .findFirst()
                .orElseThrow(NoMatchFoundException::new);

        // Pessimistic write lock ensures no concurrent trade can oversell this listing
        Listing bestListing = listingRepository.findByIdWithLock(candidate.getListingId())
                .orElseThrow(NoMatchFoundException::new);

        if (bestListing.getAvailableAmount().compareTo(BigDecimal.ZERO) <= 0
                || bestListing.getStatus() == ListingStatus.FILLED
                || bestListing.getStatus() == ListingStatus.CANCELLED) {
            throw new NoMatchFoundException();
        }

        BigDecimal matchedAmount = request.getEnergyAmount().min(bestListing.getAvailableAmount());
        BigDecimal clearingPrice = bestListing.getPricePerUnit();

        BigDecimal remaining = bestListing.getAvailableAmount().subtract(matchedAmount);
        bestListing.setAvailableAmount(remaining);
        bestListing.setStatus(remaining.compareTo(BigDecimal.ZERO) == 0
                ? ListingStatus.FILLED
                : ListingStatus.PARTIALLY_FILLED);
        listingRepository.save(bestListing);

        Trade trade = new Trade();
        trade.setListingId(bestListing.getListingId());
        trade.setSellerId(bestListing.getSellerId());
        trade.setBuyerId(request.getBuyerId());
        trade.setEnergyAmount(matchedAmount);
        trade.setClearingPrice(clearingPrice);

        Trade saved = tradeRepository.save(trade);

        return new TradeResponse(
                saved.getTradeId(), saved.getListingId(), saved.getSellerId(), saved.getBuyerId(),
                saved.getEnergyAmount(), saved.getClearingPrice(), saved.getTradeStatus(),
                saved.getCreatedAt(), saved.getUpdatedAt());
    }

    private List<Listing> concatSortedByPriceThenAge(List<Listing> a, List<Listing> b) {
        return java.util.stream.Stream.concat(a.stream(), b.stream())
                .sorted(Comparator.comparing(Listing::getPricePerUnit).thenComparing(Listing::getCreatedAt))
                .toList();
    }
}
