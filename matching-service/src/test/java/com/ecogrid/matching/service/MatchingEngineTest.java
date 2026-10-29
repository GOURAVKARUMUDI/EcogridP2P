package com.ecogrid.matching.service;

import com.ecogrid.matching.dto.MatchRequest;
import com.ecogrid.matching.dto.TradeResponse;
import com.ecogrid.matching.entity.Listing;
import com.ecogrid.matching.entity.ListingStatus;
import com.ecogrid.matching.entity.Trade;
import com.ecogrid.matching.exception.NoMatchFoundException;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Verifies the order-matching algorithm computes REAL results from persisted
 * listings rather than returning mock data — this is the scenario described
 * in the project brief: a 10kWh @ ₹6/kWh seller listing, a 5kWh buyer with a
 * ₹7 ceiling, expected match of 5kWh at a ₹6 clearing price.
 */
import java.util.UUID;

/**
 * Verifies the order-matching algorithm computes REAL results from persisted
 * listings rather than returning mock data — this is the scenario described
 * in the project brief: a 10kWh @ ₹6/kWh seller listing, a 5kWh buyer with a
 * ₹7 ceiling, expected match of 5kWh at a ₹6 clearing price.
 */
@ExtendWith(MockitoExtension.class)
class MatchingEngineTest {

    private static final UUID LISTING_1_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID LISTING_2_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID SELLER_1_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");
    private static final UUID SELLER_3_ID = UUID.fromString("44444444-4444-4444-4444-444444444444");
    private static final UUID BUYER_2_ID = UUID.fromString("55555555-5555-5555-5555-555555555555");
    private static final UUID TRADE_101_ID = UUID.fromString("66666666-6666-6666-6666-666666666666");

    @Mock
    private ListingRepository listingRepository;
    @Mock
    private TradeRepository tradeRepository;

    private MatchingEngine matchingEngine;

    @BeforeEach
    void setUp() {
        matchingEngine = new MatchingEngine(listingRepository, tradeRepository);
    }

    private Listing listing(UUID id, UUID sellerId, String available, String price, ListingStatus status) {
        Listing listing = new Listing();
        listing.setListingId(id);
        listing.setSellerId(sellerId);
        listing.setEnergyAmount(new BigDecimal(available));
        listing.setAvailableAmount(new BigDecimal(available));
        listing.setPricePerUnit(new BigDecimal(price));
        listing.setStatus(status);
        return listing;
    }

    @Test
    void match_fillsFromCheapestListing_withComputedClearingPrice() {
        Listing sellerListing = listing(LISTING_1_ID, SELLER_1_ID, "10.000", "6.00", ListingStatus.ACTIVE);

        when(listingRepository.findByStatusAndPricePerUnitLessThanEqualOrderByPricePerUnitAsc(
                ListingStatus.ACTIVE, new BigDecimal("7.00")))
                .thenReturn(List.of(sellerListing));
        when(listingRepository.findByStatusAndPricePerUnitLessThanEqualOrderByPricePerUnitAsc(
                ListingStatus.PARTIALLY_FILLED, new BigDecimal("7.00")))
                .thenReturn(List.of());
        when(listingRepository.findByIdWithLock(LISTING_1_ID)).thenReturn(java.util.Optional.of(sellerListing));
        when(tradeRepository.save(any(Trade.class))).thenAnswer(invocation -> {
            Trade trade = invocation.getArgument(0);
            trade.setTradeId(TRADE_101_ID);
            return trade;
        });

        MatchRequest request = new MatchRequest();
        request.setBuyerId(BUYER_2_ID);
        request.setEnergyAmount(new BigDecimal("5.00"));
        request.setMaxPrice(new BigDecimal("7.00"));

        TradeResponse response = matchingEngine.match(request);

        assertThat(response.getTradeId()).isEqualTo(TRADE_101_ID);
        assertThat(response.getSellerId()).isEqualTo(SELLER_1_ID);
        assertThat(response.getBuyerId()).isEqualTo(BUYER_2_ID);
        assertThat(response.getEnergyAmount()).isEqualByComparingTo("5.00");
        assertThat(response.getClearingPrice()).isEqualByComparingTo("6.00");

        // Listing should be decremented to 5.000 remaining and stay PARTIALLY_FILLED, not mocked/static.
        ArgumentCaptor<Listing> listingCaptor = ArgumentCaptor.forClass(Listing.class);
        org.mockito.Mockito.verify(listingRepository).save(listingCaptor.capture());
        assertThat(listingCaptor.getValue().getAvailableAmount()).isEqualByComparingTo("5.000");
        assertThat(listingCaptor.getValue().getStatus()).isEqualTo(ListingStatus.PARTIALLY_FILLED);
    }

    @Test
    void match_picksCheapestListing_whenMultipleQualify() {
        Listing expensiveListing = listing(LISTING_1_ID, SELLER_1_ID, "10.000", "6.50", ListingStatus.ACTIVE);
        Listing cheapListing = listing(LISTING_2_ID, SELLER_3_ID, "10.000", "5.75", ListingStatus.ACTIVE);

        when(listingRepository.findByStatusAndPricePerUnitLessThanEqualOrderByPricePerUnitAsc(
                ListingStatus.ACTIVE, new BigDecimal("7.00")))
                .thenReturn(List.of(cheapListing, expensiveListing));
        when(listingRepository.findByStatusAndPricePerUnitLessThanEqualOrderByPricePerUnitAsc(
                ListingStatus.PARTIALLY_FILLED, new BigDecimal("7.00")))
                .thenReturn(List.of());
        when(listingRepository.findByIdWithLock(LISTING_2_ID)).thenReturn(java.util.Optional.of(cheapListing));
        when(tradeRepository.save(any(Trade.class))).thenAnswer(invocation -> invocation.getArgument(0));

        MatchRequest request = new MatchRequest();
        request.setBuyerId(BUYER_2_ID);
        request.setEnergyAmount(new BigDecimal("3.00"));
        request.setMaxPrice(new BigDecimal("7.00"));

        TradeResponse response = matchingEngine.match(request);

        assertThat(response.getSellerId()).isEqualTo(SELLER_3_ID);
        assertThat(response.getClearingPrice()).isEqualByComparingTo("5.75");
    }

    @Test
    void match_fillsPartialAmount_whenListingSmallerThanDemand() {
        Listing smallListing = listing(LISTING_1_ID, SELLER_1_ID, "2.000", "6.00", ListingStatus.ACTIVE);

        when(listingRepository.findByStatusAndPricePerUnitLessThanEqualOrderByPricePerUnitAsc(
                ListingStatus.ACTIVE, new BigDecimal("7.00")))
                .thenReturn(List.of(smallListing));
        when(listingRepository.findByStatusAndPricePerUnitLessThanEqualOrderByPricePerUnitAsc(
                ListingStatus.PARTIALLY_FILLED, new BigDecimal("7.00")))
                .thenReturn(List.of());
        when(listingRepository.findByIdWithLock(LISTING_1_ID)).thenReturn(java.util.Optional.of(smallListing));
        when(tradeRepository.save(any(Trade.class))).thenAnswer(invocation -> invocation.getArgument(0));

        MatchRequest request = new MatchRequest();
        request.setBuyerId(BUYER_2_ID);
        request.setEnergyAmount(new BigDecimal("5.00"));
        request.setMaxPrice(new BigDecimal("7.00"));

        TradeResponse response = matchingEngine.match(request);

        // Only 2.000 kWh were available — the matched amount reflects reality, not the request.
        assertThat(response.getEnergyAmount()).isEqualByComparingTo("2.000");
    }

    @Test
    void match_throwsNoMatchFound_whenNoListingBelowMaxPrice() {
        when(listingRepository.findByStatusAndPricePerUnitLessThanEqualOrderByPricePerUnitAsc(
                any(), any())).thenReturn(List.of());

        MatchRequest request = new MatchRequest();
        request.setBuyerId(BUYER_2_ID);
        request.setEnergyAmount(new BigDecimal("5.00"));
        request.setMaxPrice(new BigDecimal("3.00"));

        assertThatThrownBy(() -> matchingEngine.match(request))
                .isInstanceOf(NoMatchFoundException.class);
    }
}
