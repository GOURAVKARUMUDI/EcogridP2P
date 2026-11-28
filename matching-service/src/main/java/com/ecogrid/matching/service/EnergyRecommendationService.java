package com.ecogrid.matching.service;

import com.ecogrid.matching.dto.*;
import com.ecogrid.matching.entity.Listing;
import com.ecogrid.matching.entity.ListingStatus;
import com.ecogrid.matching.entity.Trade;
import com.ecogrid.matching.exception.StaleRecommendationException;
import com.ecogrid.matching.repository.ListingRepository;
import com.ecogrid.matching.repository.TradeRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;

/**
 * EcoGrid Smart Energy Optimizer (Phase 3 Innovation).
 *
 * Evaluates all open marketplace listings and computes deterministic, explainable,
 * multi-seller energy purchasing recommendations under optional unit-price and
 * total-budget constraints. Supports three verified strategies:
 * <ul>
 *   <li>{@link RecommendationStrategy#LOWEST_COST}: greedy lowest-unit-price allocation (O(N log N)).</li>
 *   <li>{@link RecommendationStrategy#BEST_AVAILABILITY}: minimizes seller fragmentation via single-fill priority or largest-available-first.</li>
 *   <li>{@link RecommendationStrategy#BALANCED}: deterministic weighted score (60% price competitiveness, 40% supply adequacy).</li>
 * </ul>
 *
 * Execution of a recommendation is atomic and revalidates every listing under
 * pessimistic write locks ({@code SELECT ... FOR UPDATE}) ordered by listing ID
 * to prevent deadlocks and overselling.
 */
@Service
public class EnergyRecommendationService {

    private static final Logger log = LoggerFactory.getLogger(EnergyRecommendationService.class);

    static final String CURRENCY = "INR";
    static final BigDecimal PRICE_WEIGHT = new BigDecimal("0.60");
    static final BigDecimal AVAILABILITY_WEIGHT = new BigDecimal("0.40");
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal MIN_UNIT_STEP = new BigDecimal("0.001");

    private final ListingRepository listingRepository;
    private final TradeRepository tradeRepository;

    public EnergyRecommendationService(ListingRepository listingRepository, TradeRepository tradeRepository) {
        this.listingRepository = listingRepository;
        this.tradeRepository = tradeRepository;
    }

    @Transactional(readOnly = true)
    public EnergyRecommendationResponse recommend(EnergyRecommendationRequest request) {
        Instant now = Instant.now();
        RecommendationStrategy strategy = request.getStrategy() == null
                ? RecommendationStrategy.LOWEST_COST
                : request.getStrategy();
        BigDecimal requestedEnergy = request.getEnergyAmount().setScale(3, RoundingMode.HALF_UP);
        BigDecimal maxPricePerUnit = request.getMaxPricePerUnit();
        BigDecimal maxTotalBudget = request.getMaxTotalBudget();

        List<Listing> openListings = listingRepository.findByStatusIn(MatchingEngine.OPEN_STATUSES);

        int excludedSelf = 0;
        int excludedExpired = 0;
        int excludedOverMaxPrice = 0;
        List<Listing> eligible = new ArrayList<>();

        for (Listing listing : openListings) {
            if (listing.getAvailableAmount() == null || listing.getAvailableAmount().compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            if (listing.getSellerId().equals(request.getBuyerId())) {
                excludedSelf++;
                continue;
            }
            if (listing.getExpiresAt() != null && listing.getExpiresAt().isBefore(now)) {
                excludedExpired++;
                continue;
            }
            if (maxPricePerUnit != null && listing.getPricePerUnit().compareTo(maxPricePerUnit) > 0) {
                excludedOverMaxPrice++;
                continue;
            }
            eligible.add(listing);
        }

        List<ScoredListing> ranked = rankCandidates(eligible, strategy, requestedEnergy, maxTotalBudget);

        List<RecommendedAllocation> allocations = new ArrayList<>();
        BigDecimal remainingNeeded = requestedEnergy;
        BigDecimal remainingBudget = maxTotalBudget == null ? null : maxTotalBudget.setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalAllocated = BigDecimal.ZERO.setScale(3, RoundingMode.HALF_UP);
        BigDecimal totalCost = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        int skippedDueToBudget = 0;

        for (ScoredListing candidate : ranked) {
            if (remainingNeeded.compareTo(BigDecimal.ZERO) <= 0) {
                break;
            }
            Listing listing = candidate.listing();
            BigDecimal available = listing.getAvailableAmount().setScale(3, RoundingMode.DOWN);
            BigDecimal desired = remainingNeeded.min(available);

            if (remainingBudget != null) {
                BigDecimal maxAffordable = remainingBudget.divide(listing.getPricePerUnit(), 3, RoundingMode.DOWN);
                if (maxAffordable.compareTo(MIN_UNIT_STEP) < 0) {
                    skippedDueToBudget++;
                    continue;
                }
                desired = desired.min(maxAffordable);
                BigDecimal candidateCost = computeCost(desired, listing.getPricePerUnit());
                while (candidateCost.compareTo(remainingBudget) > 0 && desired.compareTo(MIN_UNIT_STEP) >= 0) {
                    desired = desired.subtract(MIN_UNIT_STEP);
                    candidateCost = computeCost(desired, listing.getPricePerUnit());
                }
                if (desired.compareTo(MIN_UNIT_STEP) < 0) {
                    skippedDueToBudget++;
                    continue;
                }
            }

            BigDecimal lineCost = computeCost(desired, listing.getPricePerUnit());
            boolean partialFromListing = desired.compareTo(available) < 0;
            String reason = buildAllocationReason(strategy, listing, desired, available, requestedEnergy, partialFromListing, candidate.score());

            allocations.add(new RecommendedAllocation(
                    listing.getListingId(),
                    listing.getSellerId(),
                    desired.setScale(3, RoundingMode.HALF_UP),
                    available.setScale(3, RoundingMode.HALF_UP),
                    listing.getPricePerUnit().setScale(4, RoundingMode.HALF_UP),
                    lineCost,
                    listing.getCreatedAt(),
                    candidate.score(),
                    reason
            ));

            totalAllocated = totalAllocated.add(desired).setScale(3, RoundingMode.HALF_UP);
            totalCost = totalCost.add(lineCost).setScale(2, RoundingMode.HALF_UP);
            remainingNeeded = requestedEnergy.subtract(totalAllocated).max(BigDecimal.ZERO).setScale(3, RoundingMode.HALF_UP);
            if (remainingBudget != null) {
                remainingBudget = remainingBudget.subtract(lineCost).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
            }
        }

        BigDecimal unfulfilled = requestedEnergy.subtract(totalAllocated).max(BigDecimal.ZERO).setScale(3, RoundingMode.HALF_UP);
        BigDecimal fulfillmentPct = requestedEnergy.compareTo(BigDecimal.ZERO) > 0
                ? totalAllocated.multiply(HUNDRED).divide(requestedEnergy, 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal weightedAvgPrice = totalAllocated.compareTo(BigDecimal.ZERO) > 0
                ? totalCost.divide(totalAllocated, 4, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        boolean fullyFulfilled = unfulfilled.compareTo(BigDecimal.ZERO) == 0 && totalAllocated.compareTo(BigDecimal.ZERO) > 0;

        List<String> explanations = buildExplanations(
                strategy, eligible.size(), allocations.size(), totalAllocated, requestedEnergy,
                totalCost, weightedAvgPrice, excludedSelf, excludedExpired, excludedOverMaxPrice, skippedDueToBudget
        );
        List<String> warnings = buildWarnings(
                allocations.isEmpty(), fullyFulfilled, unfulfilled, maxTotalBudget, skippedDueToBudget
        );

        log.info("Generated recommendation buyerId={} strategy={} requested={}kWh recommended={}kWh allocations={} cost={}INR",
                request.getBuyerId(), strategy, requestedEnergy, totalAllocated, allocations.size(), totalCost);

        return new EnergyRecommendationResponse(
                UUID.randomUUID(),
                now,
                strategy,
                requestedEnergy,
                totalAllocated,
                unfulfilled,
                fulfillmentPct,
                totalCost,
                weightedAvgPrice,
                CURRENCY,
                fullyFulfilled,
                allocations,
                explanations,
                warnings
        );
    }

    /**
     * Atomically executes a recommended multi-seller allocation plan by locking
     * all target listings in deterministic ID order, revalidating status, expiry,
     * price, available kWh, and optional budget, then creating MATCHED trades.
     */
    @Transactional
    public ExecuteRecommendationResponse execute(ExecuteRecommendationRequest request, String idempotencyKey) {
        String baseKey = StringUtils.hasText(idempotencyKey) ? idempotencyKey.trim() : null;
        if (baseKey != null && baseKey.length() > 70) {
            throw new IllegalArgumentException("Idempotency-Key must be at most 70 characters for batch execution");
        }

        List<ExecuteRecommendationItem> items = request.getItems();
        Set<UUID> seenListings = new HashSet<>();
        for (ExecuteRecommendationItem item : items) {
            if (!seenListings.add(item.getListingId())) {
                throw new IllegalArgumentException("Duplicate listingId in recommendation execution request: " + item.getListingId());
            }
        }

        // Idempotent replay check: if the same buyer already executed this batch key, return existing trades.
        if (baseKey != null) {
            Optional<Trade> firstExisting = tradeRepository.findByBuyerIdAndIdempotencyKey(request.getBuyerId(), baseKey + ":0");
            if (firstExisting.isPresent()) {
                List<Trade> existingTrades = new ArrayList<>();
                for (int i = 0; i < items.size(); i++) {
                    tradeRepository.findByBuyerIdAndIdempotencyKey(request.getBuyerId(), baseKey + ":" + i)
                            .ifPresent(existingTrades::add);
                }
                return buildExecutionResponse(existingTrades);
            }
        }

        // Lock listings in deterministic UUID order to prevent deadlocks under concurrent multi-seller requests.
        List<UUID> sortedListingIds = items.stream()
                .map(ExecuteRecommendationItem::getListingId)
                .sorted(Comparator.comparing(UUID::toString))
                .toList();

        Map<UUID, Listing> lockedListings = new HashMap<>();
        for (UUID listingId : sortedListingIds) {
            Listing listing = listingRepository.findByIdWithLock(listingId)
                    .orElseThrow(() -> new StaleRecommendationException(
                            "Listing " + listingId + " no longer exists. Please generate a fresh recommendation."));
            lockedListings.put(listingId, listing);
        }

        Instant now = Instant.now();
        BigDecimal totalVerifiedCost = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        // Revalidate every item before mutating any listing so the batch is all-or-nothing.
        for (ExecuteRecommendationItem item : items) {
            Listing listing = lockedListings.get(item.getListingId());
            if (!MatchingEngine.OPEN_STATUSES.contains(listing.getStatus())) {
                throw new StaleRecommendationException(
                        "Listing " + listing.getListingId() + " is no longer open (current status: " + listing.getStatus()
                                + "). Please regenerate the recommendation.");
            }
            if (listing.getExpiresAt() != null && listing.getExpiresAt().isBefore(now)) {
                throw new StaleRecommendationException(
                        "Listing " + listing.getListingId() + " has expired. Please regenerate the recommendation.");
            }
            if (listing.getSellerId().equals(request.getBuyerId())) {
                throw new StaleRecommendationException(
                        "Buyer cannot purchase from their own listing " + listing.getListingId() + ".");
            }
            if (listing.getPricePerUnit().compareTo(item.getExpectedPricePerUnit()) > 0) {
                throw new StaleRecommendationException(
                        "Listing " + listing.getListingId() + " price increased from " + item.getExpectedPricePerUnit()
                                + " to " + listing.getPricePerUnit() + " INR/kWh. Please regenerate the recommendation.");
            }
            if (listing.getAvailableAmount().compareTo(item.getEnergyAmount()) < 0) {
                throw new StaleRecommendationException(
                        "Listing " + listing.getListingId() + " now only has " + listing.getAvailableAmount()
                                + " kWh available (requested " + item.getEnergyAmount()
                                + " kWh). Please regenerate the recommendation.");
            }
            totalVerifiedCost = totalVerifiedCost.add(computeCost(item.getEnergyAmount(), listing.getPricePerUnit()));
        }

        if (request.getMaxTotalBudget() != null && totalVerifiedCost.compareTo(request.getMaxTotalBudget()) > 0) {
            throw new StaleRecommendationException(
                    "Total execution cost (" + totalVerifiedCost + " INR) exceeds maxTotalBudget ("
                            + request.getMaxTotalBudget() + " INR).");
        }

        List<Trade> createdTrades = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            ExecuteRecommendationItem item = items.get(i);
            Listing listing = lockedListings.get(item.getListingId());
            BigDecimal allocated = item.getEnergyAmount().setScale(3, RoundingMode.HALF_UP);
            BigDecimal remaining = listing.getAvailableAmount().subtract(allocated);
            listing.setAvailableAmount(remaining);
            listing.setStatus(remaining.compareTo(BigDecimal.ZERO) == 0 ? ListingStatus.FILLED : ListingStatus.PARTIALLY_FILLED);
            listingRepository.save(listing);

            Trade trade = new Trade();
            trade.setListingId(listing.getListingId());
            trade.setSellerId(listing.getSellerId());
            trade.setBuyerId(request.getBuyerId());
            trade.setEnergyAmount(allocated);
            trade.setClearingPrice(listing.getPricePerUnit());
            trade.setIdempotencyKey(baseKey == null ? null : baseKey + ":" + i);
            createdTrades.add(tradeRepository.save(trade));
        }

        log.info("Executed recommendation batch buyerId={} trades={} totalCost={}INR",
                request.getBuyerId(), createdTrades.size(), totalVerifiedCost);

        return buildExecutionResponse(createdTrades);
    }

    private List<ScoredListing> rankCandidates(List<Listing> eligible, RecommendationStrategy strategy,
                                               BigDecimal requestedEnergy, BigDecimal maxTotalBudget) {
        if (eligible.isEmpty()) {
            return List.of();
        }

        BigDecimal minPrice = eligible.stream().map(Listing::getPricePerUnit).min(Comparator.naturalOrder()).orElse(BigDecimal.ZERO);
        BigDecimal maxPrice = eligible.stream().map(Listing::getPricePerUnit).max(Comparator.naturalOrder()).orElse(BigDecimal.ZERO);
        BigDecimal priceSpread = maxPrice.subtract(minPrice);

        List<ScoredListing> scored = new ArrayList<>(eligible.size());
        for (Listing listing : eligible) {
            BigDecimal priceScore = priceSpread.compareTo(BigDecimal.ZERO) == 0
                    ? BigDecimal.ONE
                    : maxPrice.subtract(listing.getPricePerUnit()).divide(priceSpread, 6, RoundingMode.HALF_UP);
            BigDecimal availScore = listing.getAvailableAmount().min(requestedEnergy)
                    .divide(requestedEnergy, 6, RoundingMode.HALF_UP);

            BigDecimal finalScore = switch (strategy) {
                case LOWEST_COST -> priceScore.setScale(4, RoundingMode.HALF_UP);
                case BEST_AVAILABILITY -> availScore.setScale(4, RoundingMode.HALF_UP);
                case BALANCED -> priceScore.multiply(PRICE_WEIGHT)
                        .add(availScore.multiply(AVAILABILITY_WEIGHT))
                        .setScale(4, RoundingMode.HALF_UP);
            };
            scored.add(new ScoredListing(listing, finalScore));
        }

        Comparator<ScoredListing> tieBreaker = Comparator
                .comparing((ScoredListing s) -> s.listing().getPricePerUnit())
                .thenComparing(s -> s.listing().getCreatedAt(), Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(s -> s.listing().getListingId().toString());

        switch (strategy) {
            case LOWEST_COST -> scored.sort(tieBreaker);
            case BEST_AVAILABILITY -> {
                Comparator<ScoredListing> singleFillFirst = Comparator
                        .comparing((ScoredListing s) -> canSingleFill(s.listing(), requestedEnergy, maxTotalBudget) ? 0 : 1)
                        .thenComparing((a, b) -> {
                            boolean aSingle = canSingleFill(a.listing(), requestedEnergy, maxTotalBudget);
                            boolean bSingle = canSingleFill(b.listing(), requestedEnergy, maxTotalBudget);
                            if (aSingle && bSingle) {
                                int priceCmp = a.listing().getPricePerUnit().compareTo(b.listing().getPricePerUnit());
                                if (priceCmp != 0) {
                                    return priceCmp;
                                }
                                return b.listing().getAvailableAmount().compareTo(a.listing().getAvailableAmount());
                            }
                            return b.listing().getAvailableAmount().compareTo(a.listing().getAvailableAmount());
                        })
                        .thenComparing(tieBreaker);
                scored.sort(singleFillFirst);
            }
            case BALANCED -> scored.sort(
                    Comparator.comparing(ScoredListing::score).reversed().thenComparing(tieBreaker));
        }
        return scored;
    }

    private boolean canSingleFill(Listing listing, BigDecimal requestedEnergy, BigDecimal maxTotalBudget) {
        if (listing.getAvailableAmount().compareTo(requestedEnergy) < 0) {
            return false;
        }
        if (maxTotalBudget == null) {
            return true;
        }
        return computeCost(requestedEnergy, listing.getPricePerUnit()).compareTo(maxTotalBudget) <= 0;
    }

    private BigDecimal computeCost(BigDecimal energyKwh, BigDecimal pricePerUnit) {
        return energyKwh.multiply(pricePerUnit).setScale(2, RoundingMode.HALF_UP);
    }

    private String buildAllocationReason(RecommendationStrategy strategy, Listing listing,
                                         BigDecimal allocated, BigDecimal available,
                                         BigDecimal requested, boolean partialFromListing,
                                         BigDecimal score) {
        String fillDetail = partialFromListing
                ? String.format("Allocated %s of %s kWh available", allocated.toPlainString(), available.toPlainString())
                : String.format("Allocated full available %s kWh", allocated.toPlainString());

        return switch (strategy) {
            case LOWEST_COST -> String.format(
                    "Selected for lowest unit price (₹%s/kWh). %s.",
                    listing.getPricePerUnit().setScale(2, RoundingMode.HALF_UP).toPlainString(), fillDetail);
            case BEST_AVAILABILITY -> available.compareTo(requested) >= 0
                    ? String.format(
                    "Selected because a single offer satisfies the entire %s kWh requirement at ₹%s/kWh, avoiding multi-trade fragmentation.",
                    requested.toPlainString(), listing.getPricePerUnit().setScale(2, RoundingMode.HALF_UP).toPlainString())
                    : String.format(
                    "Selected for high available capacity (%s kWh at ₹%s/kWh) to minimize the number of seller trades. %s.",
                    available.toPlainString(), listing.getPricePerUnit().setScale(2, RoundingMode.HALF_UP).toPlainString(), fillDetail);
            case BALANCED -> String.format(
                    "Selected for balanced price-availability score (%s; 60%% price, 40%% availability) at ₹%s/kWh. %s.",
                    score.toPlainString(), listing.getPricePerUnit().setScale(2, RoundingMode.HALF_UP).toPlainString(), fillDetail);
        };
    }

    private List<String> buildExplanations(RecommendationStrategy strategy, int eligibleCount, int selectedCount,
                                           BigDecimal recommendedEnergy, BigDecimal requestedEnergy,
                                           BigDecimal totalCost, BigDecimal weightedAvgPrice,
                                           int excludedSelf, int excludedExpired,
                                           int excludedOverMaxPrice, int skippedDueToBudget) {
        List<String> notes = new ArrayList<>();
        notes.add(String.format("Evaluated %d eligible open listing(s) using the %s strategy.", eligibleCount, strategy.name()));

        if (selectedCount == 0) {
            notes.add("No eligible listings could be allocated under the requested energy and budget constraints.");
        } else if (selectedCount == 1) {
            notes.add(String.format("Selected 1 offer supplying %s kWh at an estimated total cost of ₹%s (avg ₹%s/kWh).",
                    recommendedEnergy.toPlainString(), totalCost.toPlainString(), weightedAvgPrice.toPlainString()));
        } else {
            notes.add(String.format("Combined %d offers to supply %s of %s kWh requested at an estimated total cost of ₹%s (weighted avg ₹%s/kWh).",
                    selectedCount, recommendedEnergy.toPlainString(), requestedEnergy.toPlainString(),
                    totalCost.toPlainString(), weightedAvgPrice.toPlainString()));
        }

        if (excludedOverMaxPrice > 0) {
            notes.add(String.format("Excluded %d listing(s) priced above your maxPricePerUnit ceiling.", excludedOverMaxPrice));
        }
        if (skippedDueToBudget > 0) {
            notes.add(String.format("Skipped %d listing(s) because the remaining maxTotalBudget could not cover at least 0.001 kWh.", skippedDueToBudget));
        }
        if (excludedSelf > 0) {
            notes.add(String.format("Excluded %d of your own listing(s) to prevent self-trading.", excludedSelf));
        }
        if (excludedExpired > 0) {
            notes.add(String.format("Excluded %d expired listing(s).", excludedExpired));
        }
        return notes;
    }

    private List<String> buildWarnings(boolean empty, boolean fullyFulfilled, BigDecimal unfulfilled,
                                       BigDecimal maxTotalBudget, int skippedDueToBudget) {
        List<String> warnings = new ArrayList<>();
        if (empty) {
            warnings.add("No matching energy supply is currently available for your criteria.");
        } else if (!fullyFulfilled) {
            if (maxTotalBudget != null && skippedDueToBudget > 0) {
                warnings.add(String.format("Partial recommendation: %s kWh unfulfilled due to your ₹%s budget cap.",
                        unfulfilled.toPlainString(), maxTotalBudget.setScale(2, RoundingMode.HALF_UP).toPlainString()));
            } else {
                warnings.add(String.format("Partial recommendation: %s kWh unfulfilled due to insufficient open marketplace supply.",
                        unfulfilled.toPlainString()));
            }
        }
        warnings.add("Recommendations are non-binding quotes; listing availability and prices are revalidated under database locks upon execution.");
        return warnings;
    }

    private ExecuteRecommendationResponse buildExecutionResponse(List<Trade> trades) {
        List<TradeResponse> tradeResponses = trades.stream()
                .map(t -> new TradeResponse(
                        t.getTradeId(), t.getListingId(), t.getSellerId(), t.getBuyerId(),
                        t.getEnergyAmount(), t.getClearingPrice(), t.getTradeStatus(),
                        t.getCreatedAt(), t.getUpdatedAt()))
                .toList();
        BigDecimal totalEnergy = trades.stream()
                .map(Trade::getEnergyAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(3, RoundingMode.HALF_UP);
        BigDecimal totalCost = trades.stream()
                .map(t -> computeCost(t.getEnergyAmount(), t.getClearingPrice()))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        return new ExecuteRecommendationResponse(tradeResponses.size(), totalEnergy, totalCost, CURRENCY, tradeResponses);
    }

    private record ScoredListing(Listing listing, BigDecimal score) {
    }
}
