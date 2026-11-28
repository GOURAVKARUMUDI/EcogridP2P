package com.ecogrid.matching.service;

import com.ecogrid.matching.dto.*;
import com.ecogrid.matching.entity.Listing;
import com.ecogrid.matching.entity.ListingStatus;
import com.ecogrid.matching.entity.Trade;
import com.ecogrid.matching.entity.TradeStatus;
import com.ecogrid.matching.exception.StaleRecommendationException;
import com.ecogrid.matching.repository.ListingRepository;
import com.ecogrid.matching.repository.TradeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EnergyRecommendationServiceTest {

    private static final UUID BUYER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID SELLER_A = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final UUID SELLER_B = UUID.fromString("00000000-0000-0000-0000-00000000000b");
    private static final UUID SELLER_C = UUID.fromString("00000000-0000-0000-0000-00000000000c");

    private static final UUID LISTING_A = UUID.fromString("10000000-0000-0000-0000-000000000001");
    private static final UUID LISTING_B = UUID.fromString("20000000-0000-0000-0000-000000000002");
    private static final UUID LISTING_C = UUID.fromString("30000000-0000-0000-0000-000000000003");

    @Mock
    private ListingRepository listingRepository;
    @Mock
    private TradeRepository tradeRepository;

    private EnergyRecommendationService service;

    @BeforeEach
    void setUp() {
        service = new EnergyRecommendationService(listingRepository, tradeRepository);
    }

    private Listing listing(UUID id, UUID sellerId, String available, String price, Instant createdAt, Instant expiresAt) {
        Listing l = new Listing();
        l.setListingId(id);
        l.setSellerId(sellerId);
        l.setEnergyAmount(new BigDecimal(available));
        l.setAvailableAmount(new BigDecimal(available));
        l.setPricePerUnit(new BigDecimal(price));
        l.setStatus(ListingStatus.ACTIVE);
        l.setCreatedAt(createdAt);
        l.setExpiresAt(expiresAt);
        return l;
    }

    @Test
    void recommend_lowestCost_combinesMultipleSellersDeterministically() {
        Instant t1 = Instant.parse("2026-11-28T10:00:00Z");
        Listing a = listing(LISTING_A, SELLER_A, "8.000", "4.0000", t1, null);
        Listing b = listing(LISTING_B, SELLER_B, "7.000", "5.0000", t1.plusSeconds(10), null);
        Listing c = listing(LISTING_C, SELLER_C, "10.000", "6.0000", t1.plusSeconds(20), null);
        when(listingRepository.findByStatusIn(MatchingEngine.OPEN_STATUSES)).thenReturn(List.of(c, b, a));

        EnergyRecommendationRequest req = new EnergyRecommendationRequest();
        req.setBuyerId(BUYER_ID);
        req.setEnergyAmount(new BigDecimal("20"));
        req.setStrategy(RecommendationStrategy.LOWEST_COST);

        EnergyRecommendationResponse res = service.recommend(req);

        assertThat(res.isFullyFulfilled()).isTrue();
        assertThat(res.getRecommendedEnergy()).isEqualByComparingTo("20.000");
        assertThat(res.getUnfulfilledEnergy()).isEqualByComparingTo("0.000");
        assertThat(res.getEstimatedTotalCost()).isEqualByComparingTo("97.00");
        assertThat(res.getWeightedAveragePrice()).isEqualByComparingTo("4.8500");
        assertThat(res.getCurrency()).isEqualTo("INR");
        assertThat(res.getAllocations()).hasSize(3);
        assertThat(res.getAllocations().get(0).getListingId()).isEqualTo(LISTING_A);
        assertThat(res.getAllocations().get(0).getAllocatedEnergy()).isEqualByComparingTo("8.000");
        assertThat(res.getAllocations().get(1).getListingId()).isEqualTo(LISTING_B);
        assertThat(res.getAllocations().get(1).getAllocatedEnergy()).isEqualByComparingTo("7.000");
        assertThat(res.getAllocations().get(2).getListingId()).isEqualTo(LISTING_C);
        assertThat(res.getAllocations().get(2).getAllocatedEnergy()).isEqualByComparingTo("5.000");
        assertThat(res.getExplanations()).anyMatch(e -> e.contains("Combined 3 offers"));
    }

    @Test
    void recommend_bestAvailability_prefersSingleFillOfferOverFragmentedCheaperOffers() {
        Instant t1 = Instant.parse("2026-11-28T10:00:00Z");
        Listing smallCheap = listing(LISTING_A, SELLER_A, "8.000", "4.0000", t1, null);
        Listing bigSingle = listing(LISTING_B, SELLER_B, "25.000", "5.5000", t1.plusSeconds(5), null);
        Listing smallCheap2 = listing(LISTING_C, SELLER_C, "12.000", "4.5000", t1.plusSeconds(10), null);
        when(listingRepository.findByStatusIn(MatchingEngine.OPEN_STATUSES)).thenReturn(List.of(smallCheap, bigSingle, smallCheap2));

        EnergyRecommendationRequest req = new EnergyRecommendationRequest();
        req.setBuyerId(BUYER_ID);
        req.setEnergyAmount(new BigDecimal("20"));
        req.setStrategy(RecommendationStrategy.BEST_AVAILABILITY);

        EnergyRecommendationResponse res = service.recommend(req);

        assertThat(res.isFullyFulfilled()).isTrue();
        assertThat(res.getAllocations()).hasSize(1);
        assertThat(res.getAllocations().get(0).getListingId()).isEqualTo(LISTING_B);
        assertThat(res.getAllocations().get(0).getEstimatedCost()).isEqualByComparingTo("110.00");
        assertThat(res.getAllocations().get(0).getReason()).contains("single offer satisfies");
    }

    @Test
    void recommend_bestAvailability_usesLargestFirstWhenNoSingleOfferSuffices() {
        Instant t1 = Instant.parse("2026-11-28T10:00:00Z");
        Listing small = listing(LISTING_A, SELLER_A, "5.000", "3.0000", t1, null);
        Listing large = listing(LISTING_B, SELLER_B, "15.000", "6.0000", t1.plusSeconds(5), null);
        Listing medium = listing(LISTING_C, SELLER_C, "10.000", "5.0000", t1.plusSeconds(10), null);
        when(listingRepository.findByStatusIn(MatchingEngine.OPEN_STATUSES)).thenReturn(List.of(small, large, medium));

        EnergyRecommendationRequest req = new EnergyRecommendationRequest();
        req.setBuyerId(BUYER_ID);
        req.setEnergyAmount(new BigDecimal("22"));
        req.setStrategy(RecommendationStrategy.BEST_AVAILABILITY);

        EnergyRecommendationResponse res = service.recommend(req);

        assertThat(res.getAllocations()).hasSize(2);
        assertThat(res.getAllocations().get(0).getListingId()).isEqualTo(LISTING_B);
        assertThat(res.getAllocations().get(0).getAllocatedEnergy()).isEqualByComparingTo("15.000");
        assertThat(res.getAllocations().get(1).getListingId()).isEqualTo(LISTING_C);
        assertThat(res.getAllocations().get(1).getAllocatedEnergy()).isEqualByComparingTo("7.000");
    }

    @Test
    void recommend_balanced_ranksByWeightedPriceAndAvailabilityScore() {
        Instant t1 = Instant.parse("2026-11-28T10:00:00Z");
        // Tiny super-cheap offer vs slightly pricier full-supply offer vs expensive small offer
        Listing tinyCheap = listing(LISTING_A, SELLER_A, "2.000", "4.0000", t1, null);
        Listing balancedBest = listing(LISTING_B, SELLER_B, "20.000", "4.5000", t1.plusSeconds(5), null);
        Listing expensiveSmall = listing(LISTING_C, SELLER_C, "5.000", "9.0000", t1.plusSeconds(10), null);
        when(listingRepository.findByStatusIn(MatchingEngine.OPEN_STATUSES)).thenReturn(List.of(tinyCheap, balancedBest, expensiveSmall));

        EnergyRecommendationRequest req = new EnergyRecommendationRequest();
        req.setBuyerId(BUYER_ID);
        req.setEnergyAmount(new BigDecimal("20"));
        req.setStrategy(RecommendationStrategy.BALANCED);

        EnergyRecommendationResponse res = service.recommend(req);

        assertThat(res.isFullyFulfilled()).isTrue();
        assertThat(res.getAllocations()).hasSize(1);
        assertThat(res.getAllocations().get(0).getListingId()).isEqualTo(LISTING_B);
        assertThat(res.getAllocations().get(0).getReason()).contains("balanced price-availability score");
    }

    @Test
    void recommend_equalPriceOffers_tieBreaksByCreatedAtThenListingId() {
        Instant t1 = Instant.parse("2026-11-28T10:00:00Z");
        Listing newer = listing(LISTING_A, SELLER_A, "10.000", "5.0000", t1.plusSeconds(30), null);
        Listing olderHigherId = listing(LISTING_C, SELLER_C, "10.000", "5.0000", t1, null);
        Listing olderLowerId = listing(LISTING_B, SELLER_B, "10.000", "5.0000", t1, null);
        when(listingRepository.findByStatusIn(MatchingEngine.OPEN_STATUSES)).thenReturn(List.of(newer, olderHigherId, olderLowerId));

        EnergyRecommendationRequest req = new EnergyRecommendationRequest();
        req.setBuyerId(BUYER_ID);
        req.setEnergyAmount(new BigDecimal("10"));
        req.setStrategy(null); // defaults to LOWEST_COST

        EnergyRecommendationResponse res = service.recommend(req);

        assertThat(res.getStrategy()).isEqualTo(RecommendationStrategy.LOWEST_COST);
        assertThat(res.getAllocations()).hasSize(1);
        assertThat(res.getAllocations().get(0).getListingId()).isEqualTo(LISTING_B);
    }

    @Test
    void recommend_filtersSelfExpiredAndOverMaxPrice_andEnforcesTotalBudget() {
        Instant now = Instant.now();
        Listing ownListing = listing(LISTING_A, BUYER_ID, "10.000", "1.0000", now.minusSeconds(60), null);
        Listing expiredListing = listing(LISTING_B, SELLER_B, "10.000", "2.0000", now.minusSeconds(60), now.minusSeconds(5));
        Listing tooExpensive = listing(LISTING_C, SELLER_C, "10.000", "9.0000", now.minusSeconds(30), null);
        Listing valid = listing(UUID.fromString("40000000-0000-0000-0000-000000000004"), SELLER_A, "10.000", "6.0000", now.minusSeconds(10), now.plusSeconds(3600));
        when(listingRepository.findByStatusIn(MatchingEngine.OPEN_STATUSES)).thenReturn(List.of(ownListing, expiredListing, tooExpensive, valid));

        EnergyRecommendationRequest req = new EnergyRecommendationRequest();
        req.setBuyerId(BUYER_ID);
        req.setEnergyAmount(new BigDecimal("10"));
        req.setMaxPricePerUnit(new BigDecimal("7.00"));
        req.setMaxTotalBudget(new BigDecimal("30.00")); // only affords 5.000 kWh at 6.00 INR/kWh
        req.setStrategy(RecommendationStrategy.LOWEST_COST);

        EnergyRecommendationResponse res = service.recommend(req);

        assertThat(res.isFullyFulfilled()).isFalse();
        assertThat(res.getRecommendedEnergy()).isEqualByComparingTo("5.000");
        assertThat(res.getUnfulfilledEnergy()).isEqualByComparingTo("5.000");
        assertThat(res.getEstimatedTotalCost()).isEqualByComparingTo("30.00");
        assertThat(res.getExplanations())
                .anyMatch(e -> e.contains("Excluded 1 listing(s) priced above"))
                .anyMatch(e -> e.contains("Excluded 1 of your own listing"))
                .anyMatch(e -> e.contains("Excluded 1 expired listing"));
        assertThat(res.getWarnings()).anyMatch(w -> w.contains("Partial recommendation"));
    }

    @Test
    void recommend_emptyMarketplace_returnsZeroFulfillmentWithWarning() {
        when(listingRepository.findByStatusIn(MatchingEngine.OPEN_STATUSES)).thenReturn(List.of());

        EnergyRecommendationRequest req = new EnergyRecommendationRequest();
        req.setBuyerId(BUYER_ID);
        req.setEnergyAmount(new BigDecimal("15"));

        EnergyRecommendationResponse res = service.recommend(req);

        assertThat(res.isFullyFulfilled()).isFalse();
        assertThat(res.getRecommendedEnergy()).isEqualByComparingTo("0.000");
        assertThat(res.getUnfulfilledEnergy()).isEqualByComparingTo("15.000");
        assertThat(res.getFulfillmentPercentage()).isEqualByComparingTo("0.00");
        assertThat(res.getAllocations()).isEmpty();
        assertThat(res.getWarnings()).anyMatch(w -> w.contains("No matching energy supply"));
    }

    @Test
    void execute_locksListingsAtomically_updatesStatusesAndCreatesTrades() {
        Instant t1 = Instant.parse("2026-11-28T10:00:00Z");
        Listing a = listing(LISTING_A, SELLER_A, "8.000", "4.0000", t1, null);
        Listing b = listing(LISTING_B, SELLER_B, "10.000", "5.0000", t1, null);

        when(listingRepository.findByIdWithLock(LISTING_A)).thenReturn(Optional.of(a));
        when(listingRepository.findByIdWithLock(LISTING_B)).thenReturn(Optional.of(b));
        when(listingRepository.save(any(Listing.class))).thenAnswer(inv -> inv.getArgument(0));
        when(tradeRepository.save(any(Trade.class))).thenAnswer(inv -> {
            Trade t = inv.getArgument(0);
            t.setTradeId(UUID.randomUUID());
            return t;
        });

        ExecuteRecommendationRequest req = new ExecuteRecommendationRequest();
        req.setBuyerId(BUYER_ID);
        req.setMaxTotalBudget(new BigDecimal("70.00"));
        req.setItems(List.of(
                new ExecuteRecommendationItem(LISTING_B, new BigDecimal("6.000"), new BigDecimal("5.0000")),
                new ExecuteRecommendationItem(LISTING_A, new BigDecimal("8.000"), new BigDecimal("4.0000"))
        ));

        ExecuteRecommendationResponse res = service.execute(req, "batch-key-1");

        assertThat(res.getExecutionCount()).isEqualTo(2);
        assertThat(res.getTotalMatchedEnergy()).isEqualByComparingTo("14.000");
        assertThat(res.getTotalEstimatedCost()).isEqualByComparingTo("62.00");
        assertThat(a.getStatus()).isEqualTo(ListingStatus.FILLED);
        assertThat(a.getAvailableAmount()).isEqualByComparingTo("0.000");
        assertThat(b.getStatus()).isEqualTo(ListingStatus.PARTIALLY_FILLED);
        assertThat(b.getAvailableAmount()).isEqualByComparingTo("4.000");

        ArgumentCaptor<Trade> tradeCaptor = ArgumentCaptor.forClass(Trade.class);
        verify(tradeRepository, times(2)).save(tradeCaptor.capture());
        assertThat(tradeCaptor.getAllValues()).extracting(Trade::getIdempotencyKey)
                .containsExactly("batch-key-1:0", "batch-key-1:1");
    }

    @Test
    void execute_idempotentReplay_returnsExistingTradesWithoutRelocking() {
        Trade existing = new Trade();
        existing.setTradeId(UUID.randomUUID());
        existing.setListingId(LISTING_A);
        existing.setSellerId(SELLER_A);
        existing.setBuyerId(BUYER_ID);
        existing.setEnergyAmount(new BigDecimal("8.000"));
        existing.setClearingPrice(new BigDecimal("4.0000"));
        existing.setTradeStatus(TradeStatus.MATCHED);

        when(tradeRepository.findByBuyerIdAndIdempotencyKey(BUYER_ID, "dup-key:0")).thenReturn(Optional.of(existing));

        ExecuteRecommendationRequest req = new ExecuteRecommendationRequest();
        req.setBuyerId(BUYER_ID);
        req.setItems(List.of(new ExecuteRecommendationItem(LISTING_A, new BigDecimal("8.000"), new BigDecimal("4.0000"))));

        ExecuteRecommendationResponse res = service.execute(req, "dup-key");

        assertThat(res.getExecutionCount()).isEqualTo(1);
        assertThat(res.getTrades().get(0).getTradeId()).isEqualTo(existing.getTradeId());
        verify(listingRepository, never()).findByIdWithLock(any());
    }

    @Test
    void execute_throwsStaleRecommendation_whenPriceIncreasedOrSupplyDrained() {
        Listing repriced = listing(LISTING_A, SELLER_A, "8.000", "5.5000", Instant.now(), null);
        when(listingRepository.findByIdWithLock(LISTING_A)).thenReturn(Optional.of(repriced));

        ExecuteRecommendationRequest req = new ExecuteRecommendationRequest();
        req.setBuyerId(BUYER_ID);
        req.setItems(List.of(new ExecuteRecommendationItem(LISTING_A, new BigDecimal("5.000"), new BigDecimal("4.0000"))));

        assertThatThrownBy(() -> service.execute(req, null))
                .isInstanceOf(StaleRecommendationException.class)
                .hasMessageContaining("price increased");

        Listing drained = listing(LISTING_A, SELLER_A, "2.000", "4.0000", Instant.now(), null);
        when(listingRepository.findByIdWithLock(LISTING_A)).thenReturn(Optional.of(drained));

        assertThatThrownBy(() -> service.execute(req, null))
                .isInstanceOf(StaleRecommendationException.class)
                .hasMessageContaining("only has 2.000 kWh");
    }

    @Test
    void execute_rejectsDuplicateListingIdAndExcessiveIdempotencyKey() {
        ExecuteRecommendationRequest req = new ExecuteRecommendationRequest();
        req.setBuyerId(BUYER_ID);
        req.setItems(List.of(
                new ExecuteRecommendationItem(LISTING_A, new BigDecimal("2.000"), new BigDecimal("4.0000")),
                new ExecuteRecommendationItem(LISTING_A, new BigDecimal("3.000"), new BigDecimal("4.0000"))
        ));

        assertThatThrownBy(() -> service.execute(req, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Duplicate listingId");

        assertThatThrownBy(() -> service.execute(req, "x".repeat(71)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at most 70 characters");
    }

    @Test
    void execute_throwsStaleRecommendation_forMissingClosedExpiredSelfOwnedAndOverBudget() {
        when(listingRepository.findByIdWithLock(LISTING_A)).thenReturn(Optional.empty());
        ExecuteRecommendationRequest missingReq = new ExecuteRecommendationRequest();
        missingReq.setBuyerId(BUYER_ID);
        missingReq.setItems(List.of(new ExecuteRecommendationItem(LISTING_A, new BigDecimal("2.000"), new BigDecimal("4.0000"))));
        assertThatThrownBy(() -> service.execute(missingReq, null))
                .isInstanceOf(StaleRecommendationException.class)
                .hasMessageContaining("no longer exists");

        Listing cancelled = listing(LISTING_A, SELLER_A, "8.000", "4.0000", Instant.now(), null);
        cancelled.setStatus(ListingStatus.CANCELLED);
        when(listingRepository.findByIdWithLock(LISTING_A)).thenReturn(Optional.of(cancelled));
        assertThatThrownBy(() -> service.execute(missingReq, null))
                .isInstanceOf(StaleRecommendationException.class)
                .hasMessageContaining("no longer open");

        Listing expired = listing(LISTING_A, SELLER_A, "8.000", "4.0000", Instant.now().minusSeconds(60), Instant.now().minusSeconds(5));
        when(listingRepository.findByIdWithLock(LISTING_A)).thenReturn(Optional.of(expired));
        assertThatThrownBy(() -> service.execute(missingReq, null))
                .isInstanceOf(StaleRecommendationException.class)
                .hasMessageContaining("has expired");

        Listing selfOwned = listing(LISTING_A, BUYER_ID, "8.000", "4.0000", Instant.now(), null);
        when(listingRepository.findByIdWithLock(LISTING_A)).thenReturn(Optional.of(selfOwned));
        assertThatThrownBy(() -> service.execute(missingReq, null))
                .isInstanceOf(StaleRecommendationException.class)
                .hasMessageContaining("own listing");

        Listing valid = listing(LISTING_A, SELLER_A, "8.000", "4.0000", Instant.now(), null);
        when(listingRepository.findByIdWithLock(LISTING_A)).thenReturn(Optional.of(valid));
        missingReq.setMaxTotalBudget(new BigDecimal("5.00")); // 2 * 4.00 = 8.00 > 5.00
        assertThatThrownBy(() -> service.execute(missingReq, null))
                .isInstanceOf(StaleRecommendationException.class)
                .hasMessageContaining("exceeds maxTotalBudget");
    }

    @Test
    void recommend_skipsListingsWhenBudgetTooSmallForEvenMinimumUnit() {
        Instant t1 = Instant.parse("2026-11-28T10:00:00Z");
        Listing expensive = listing(LISTING_A, SELLER_A, "10.000", "100.0000", t1, null);
        when(listingRepository.findByStatusIn(MatchingEngine.OPEN_STATUSES)).thenReturn(List.of(expensive));

        EnergyRecommendationRequest req = new EnergyRecommendationRequest();
        req.setBuyerId(BUYER_ID);
        req.setEnergyAmount(new BigDecimal("10"));
        req.setMaxTotalBudget(new BigDecimal("0.05")); // 0.05 / 100 = 0.0005 < 0.001

        EnergyRecommendationResponse res = service.recommend(req);
        assertThat(res.getAllocations()).isEmpty();
        assertThat(res.getExplanations()).anyMatch(e -> e.contains("Skipped 1 listing(s)"));
    }
}
