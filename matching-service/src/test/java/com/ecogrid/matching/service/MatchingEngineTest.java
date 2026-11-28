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
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * The order-matching algorithm computes real results from persisted listings:
 * a 10 kWh @ ₹6/kWh listing and a 5 kWh buyer with a ₹7 ceiling match 5 kWh at ₹6.
 */
@ExtendWith(MockitoExtension.class)
class MatchingEngineTest {

    private static final UUID LISTING_1_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID LISTING_2_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID SELLER_1_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");
    private static final UUID SELLER_3_ID = UUID.fromString("44444444-4444-4444-4444-444444444444");
    private static final UUID BUYER_2_ID = UUID.fromString("55555555-5555-5555-5555-555555555555");
    private static final UUID TRADE_101_ID = UUID.fromString("66666666-6666-6666-6666-666666666666");
    private static final BigDecimal MAX_PRICE = new BigDecimal("7.00");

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

    private MatchRequest order(String amount) {
        MatchRequest request = new MatchRequest();
        request.setBuyerId(BUYER_2_ID);
        request.setEnergyAmount(new BigDecimal(amount));
        request.setMaxPrice(MAX_PRICE);
        return request;
    }

    private void candidates(UUID... ids) {
        when(listingRepository.findCandidateIds(eq(MatchingEngine.OPEN_STATUSES), eq(MAX_PRICE), eq(BUYER_2_ID)))
                .thenReturn(List.of(ids));
    }

    @Test
    void match_fillsFromCheapestListing_withComputedClearingPrice() {
        Listing sellerListing = listing(LISTING_1_ID, SELLER_1_ID, "10.000", "6.00", ListingStatus.ACTIVE);
        candidates(LISTING_1_ID);
        when(listingRepository.findByIdWithLock(LISTING_1_ID)).thenReturn(Optional.of(sellerListing));
        when(tradeRepository.save(any(Trade.class))).thenAnswer(invocation -> {
            Trade trade = invocation.getArgument(0);
            trade.setTradeId(TRADE_101_ID);
            return trade;
        });

        TradeResponse response = matchingEngine.match(order("5.00"));

        assertThat(response.getTradeId()).isEqualTo(TRADE_101_ID);
        assertThat(response.getSellerId()).isEqualTo(SELLER_1_ID);
        assertThat(response.getBuyerId()).isEqualTo(BUYER_2_ID);
        assertThat(response.getEnergyAmount()).isEqualByComparingTo("5.00");
        assertThat(response.getClearingPrice()).isEqualByComparingTo("6.00");

        ArgumentCaptor<Listing> listingCaptor = ArgumentCaptor.forClass(Listing.class);
        verify(listingRepository).save(listingCaptor.capture());
        assertThat(listingCaptor.getValue().getAvailableAmount()).isEqualByComparingTo("5.000");
        assertThat(listingCaptor.getValue().getStatus()).isEqualTo(ListingStatus.PARTIALLY_FILLED);
    }

    @Test
    void match_usesFirstCandidate_inPriceTimeOrder() {
        Listing cheapListing = listing(LISTING_2_ID, SELLER_3_ID, "10.000", "5.75", ListingStatus.ACTIVE);
        candidates(LISTING_2_ID, LISTING_1_ID);
        when(listingRepository.findByIdWithLock(LISTING_2_ID)).thenReturn(Optional.of(cheapListing));
        when(tradeRepository.save(any(Trade.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TradeResponse response = matchingEngine.match(order("3.00"));

        assertThat(response.getSellerId()).isEqualTo(SELLER_3_ID);
        assertThat(response.getClearingPrice()).isEqualByComparingTo("5.75");
        verify(listingRepository, never()).findByIdWithLock(LISTING_1_ID);
    }

    @Test
    void match_fillsPartialAmount_whenListingSmallerThanDemand() {
        Listing smallListing = listing(LISTING_1_ID, SELLER_1_ID, "2.000", "6.00", ListingStatus.ACTIVE);
        candidates(LISTING_1_ID);
        when(listingRepository.findByIdWithLock(LISTING_1_ID)).thenReturn(Optional.of(smallListing));
        when(tradeRepository.save(any(Trade.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TradeResponse response = matchingEngine.match(order("5.00"));

        assertThat(response.getEnergyAmount()).isEqualByComparingTo("2.000");
        assertThat(smallListing.getStatus()).isEqualTo(ListingStatus.FILLED);
        assertThat(smallListing.getAvailableAmount()).isEqualByComparingTo("0");
    }

    @Test
    void match_skipsListingDrainedByConcurrentOrder_andUsesNextCandidate() {
        Listing drained = listing(LISTING_1_ID, SELLER_1_ID, "10.000", "5.00", ListingStatus.FILLED);
        drained.setAvailableAmount(BigDecimal.ZERO);
        Listing next = listing(LISTING_2_ID, SELLER_3_ID, "4.000", "6.00", ListingStatus.ACTIVE);
        candidates(LISTING_1_ID, LISTING_2_ID);
        when(listingRepository.findByIdWithLock(LISTING_1_ID)).thenReturn(Optional.of(drained));
        when(listingRepository.findByIdWithLock(LISTING_2_ID)).thenReturn(Optional.of(next));
        when(tradeRepository.save(any(Trade.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TradeResponse response = matchingEngine.match(order("3.00"));

        assertThat(response.getListingId()).isEqualTo(LISTING_2_ID);
        assertThat(drained.getAvailableAmount()).isEqualByComparingTo("0"); // never oversold
    }

    @Test
    void match_neverMatchesBuyersOwnListing() {
        Listing own = listing(LISTING_1_ID, BUYER_2_ID, "10.000", "5.00", ListingStatus.ACTIVE);
        candidates(LISTING_1_ID); // even if the query returned it, the locked re-check rejects it
        when(listingRepository.findByIdWithLock(LISTING_1_ID)).thenReturn(Optional.of(own));

        assertThatThrownBy(() -> matchingEngine.match(order("3.00"))).isInstanceOf(NoMatchFoundException.class);
        verify(tradeRepository, never()).save(any());
    }

    @Test
    void match_throwsNoMatchFound_whenNoListingBelowMaxPrice() {
        candidates();

        assertThatThrownBy(() -> matchingEngine.match(order("5.00"))).isInstanceOf(NoMatchFoundException.class);
    }

    @Test
    void match_withRepeatedIdempotencyKey_returnsOriginalTrade_withoutReservingAgain() {
        Trade original = new Trade();
        original.setTradeId(TRADE_101_ID);
        original.setListingId(LISTING_1_ID);
        original.setSellerId(SELLER_1_ID);
        original.setBuyerId(BUYER_2_ID);
        original.setEnergyAmount(new BigDecimal("5.000"));
        original.setClearingPrice(new BigDecimal("6.00"));
        when(tradeRepository.findByBuyerIdAndIdempotencyKey(BUYER_2_ID, "order-1")).thenReturn(Optional.of(original));

        TradeResponse response = matchingEngine.match(order("5.00"), "order-1");

        assertThat(response.getTradeId()).isEqualTo(TRADE_101_ID);
        verify(listingRepository, never()).findCandidateIds(any(), any(), any());
        verify(tradeRepository, never()).save(any());
    }

    @Test
    void match_storesIdempotencyKey_onNewTrade() {
        Listing sellerListing = listing(LISTING_1_ID, SELLER_1_ID, "10.000", "6.00", ListingStatus.ACTIVE);
        when(tradeRepository.findByBuyerIdAndIdempotencyKey(BUYER_2_ID, "order-2")).thenReturn(Optional.empty());
        candidates(LISTING_1_ID);
        when(listingRepository.findByIdWithLock(LISTING_1_ID)).thenReturn(Optional.of(sellerListing));
        when(tradeRepository.save(any(Trade.class))).thenAnswer(invocation -> invocation.getArgument(0));

        matchingEngine.match(order("1.00"), "order-2");

        ArgumentCaptor<Trade> tradeCaptor = ArgumentCaptor.forClass(Trade.class);
        verify(tradeRepository).save(tradeCaptor.capture());
        assertThat(tradeCaptor.getValue().getIdempotencyKey()).isEqualTo("order-2");
    }
}
