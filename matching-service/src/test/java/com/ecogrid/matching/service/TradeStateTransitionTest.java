package com.ecogrid.matching.service;

import com.ecogrid.matching.dto.TradeResponse;
import com.ecogrid.matching.entity.Trade;
import com.ecogrid.matching.entity.TradeStatus;
import com.ecogrid.matching.exception.InvalidTradeStateTransitionException;
import com.ecogrid.matching.repository.TradeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TradeStateTransitionTest {

    private static final UUID TRADE_ID = UUID.randomUUID();
    private static final UUID LISTING_ID = UUID.randomUUID();
    private static final UUID SELLER_ID = UUID.randomUUID();
    private static final UUID BUYER_ID = UUID.randomUUID();

    @Mock
    private TradeRepository tradeRepository;
    @Mock
    private com.ecogrid.matching.repository.ListingRepository listingRepository;

    private TradeService tradeService;

    @BeforeEach
    void setUp() {
        tradeService = new TradeService(tradeRepository, listingRepository);
    }

    private Trade createTrade(TradeStatus status) {
        Trade trade = new Trade();
        trade.setTradeId(TRADE_ID);
        trade.setListingId(LISTING_ID);
        trade.setSellerId(SELLER_ID);
        trade.setBuyerId(BUYER_ID);
        trade.setEnergyAmount(new BigDecimal("10.00"));
        trade.setClearingPrice(new BigDecimal("6.50"));
        trade.setTradeStatus(status);
        return trade;
    }

    @Test
    @DisplayName("Should allow transition from MATCHED to TRANSFER")
    void testMatchedToTransfer_succeeds() {
        Trade trade = createTrade(TradeStatus.MATCHED);
        when(tradeRepository.findByIdWithLock(TRADE_ID)).thenReturn(Optional.of(trade));
        when(tradeRepository.save(any(Trade.class))).thenAnswer(inv -> inv.getArgument(0));

        TradeResponse response = tradeService.updateStatus(TRADE_ID, TradeStatus.TRANSFER);
        assertThat(response.getTradeStatus()).isEqualTo(TradeStatus.TRANSFER);
    }

    @Test
    @DisplayName("Should allow transition from TRANSFER to SETTLED")
    void testTransferToSettled_succeeds() {
        Trade trade = createTrade(TradeStatus.TRANSFER);
        when(tradeRepository.findByIdWithLock(TRADE_ID)).thenReturn(Optional.of(trade));
        when(tradeRepository.save(any(Trade.class))).thenAnswer(inv -> inv.getArgument(0));

        TradeResponse response = tradeService.updateStatus(TRADE_ID, TradeStatus.SETTLED);
        assertThat(response.getTradeStatus()).isEqualTo(TradeStatus.SETTLED);
    }

    @Test
    @DisplayName("Should allow direct transition from MATCHED to SETTLED (fast-path settlement)")
    void testMatchedToSettled_succeeds() {
        Trade trade = createTrade(TradeStatus.MATCHED);
        when(tradeRepository.findByIdWithLock(TRADE_ID)).thenReturn(Optional.of(trade));
        when(tradeRepository.save(any(Trade.class))).thenAnswer(inv -> inv.getArgument(0));

        TradeResponse response = tradeService.updateStatus(TRADE_ID, TradeStatus.SETTLED);
        assertThat(response.getTradeStatus()).isEqualTo(TradeStatus.SETTLED);
    }

    @Test
    @DisplayName("Should allow transition from MATCHED to CANCELLED")
    void testMatchedToCancelled_succeeds() {
        Trade trade = createTrade(TradeStatus.MATCHED);
        when(tradeRepository.findByIdWithLock(TRADE_ID)).thenReturn(Optional.of(trade));
        when(tradeRepository.save(any(Trade.class))).thenAnswer(inv -> inv.getArgument(0));

        TradeResponse response = tradeService.updateStatus(TRADE_ID, TradeStatus.CANCELLED);
        assertThat(response.getTradeStatus()).isEqualTo(TradeStatus.CANCELLED);
    }

    @Test
    @DisplayName("Terminal state violation: Cannot modify SETTLED trade to CANCELLED")
    void testSettledToCancelled_throwsInvalidTransition() {
        Trade trade = createTrade(TradeStatus.SETTLED);
        when(tradeRepository.findByIdWithLock(TRADE_ID)).thenReturn(Optional.of(trade));

        assertThatThrownBy(() -> tradeService.updateStatus(TRADE_ID, TradeStatus.CANCELLED))
                .isInstanceOf(InvalidTradeStateTransitionException.class)
                .hasMessageContaining("cannot move from SETTLED to CANCELLED");
    }

    @Test
    @DisplayName("Terminal state violation: Cannot modify SETTLED trade back to MATCHED")
    void testSettledToMatched_throwsInvalidTransition() {
        Trade trade = createTrade(TradeStatus.SETTLED);
        when(tradeRepository.findByIdWithLock(TRADE_ID)).thenReturn(Optional.of(trade));

        assertThatThrownBy(() -> tradeService.updateStatus(TRADE_ID, TradeStatus.MATCHED))
                .isInstanceOf(InvalidTradeStateTransitionException.class)
                .hasMessageContaining("cannot move from SETTLED to MATCHED");
    }

    @Test
    @DisplayName("Terminal state violation: Cannot modify CANCELLED trade to SETTLED")
    void testCancelledToSettled_throwsInvalidTransition() {
        Trade trade = createTrade(TradeStatus.CANCELLED);
        when(tradeRepository.findByIdWithLock(TRADE_ID)).thenReturn(Optional.of(trade));

        assertThatThrownBy(() -> tradeService.updateStatus(TRADE_ID, TradeStatus.SETTLED))
                .isInstanceOf(InvalidTradeStateTransitionException.class)
                .hasMessageContaining("cannot move from CANCELLED to SETTLED");
    }

    @Test
    @DisplayName("Idempotent transition: setting same status succeeds")
    void testIdempotentStatus_succeeds() {
        Trade trade = createTrade(TradeStatus.SETTLED);
        when(tradeRepository.findByIdWithLock(TRADE_ID)).thenReturn(Optional.of(trade));
        when(tradeRepository.save(any(Trade.class))).thenAnswer(inv -> inv.getArgument(0));

        TradeResponse response = tradeService.updateStatus(TRADE_ID, TradeStatus.SETTLED);
        assertThat(response.getTradeStatus()).isEqualTo(TradeStatus.SETTLED);
    }

    @Test
    @DisplayName("Cancelling a trade returns its reserved kWh to the listing")
    void cancel_restoresEnergyToListing() {
        Trade trade = createTrade(TradeStatus.MATCHED);
        com.ecogrid.matching.entity.Listing listing = new com.ecogrid.matching.entity.Listing();
        listing.setListingId(LISTING_ID);
        listing.setEnergyAmount(new BigDecimal("10.00"));
        listing.setAvailableAmount(new BigDecimal("0.00"));
        listing.setStatus(com.ecogrid.matching.entity.ListingStatus.FILLED);
        when(tradeRepository.findByIdWithLock(TRADE_ID)).thenReturn(Optional.of(trade));
        when(listingRepository.findByIdWithLock(LISTING_ID)).thenReturn(Optional.of(listing));
        when(tradeRepository.save(any(Trade.class))).thenAnswer(inv -> inv.getArgument(0));

        tradeService.updateStatus(TRADE_ID, TradeStatus.CANCELLED);

        assertThat(listing.getAvailableAmount()).isEqualByComparingTo("10.00");
        assertThat(listing.getStatus()).isEqualTo(com.ecogrid.matching.entity.ListingStatus.ACTIVE);
    }

    @Test
    @DisplayName("Concurrent cancellation guard: Cannot cancel a trade that is SETTLING")
    void testSettlingToCancelled_throwsInvalidTransition() {
        Trade trade = createTrade(TradeStatus.SETTLING);
        when(tradeRepository.findByIdWithLock(TRADE_ID)).thenReturn(Optional.of(trade));

        assertThatThrownBy(() -> tradeService.updateStatus(TRADE_ID, TradeStatus.CANCELLED))
                .isInstanceOf(InvalidTradeStateTransitionException.class)
                .hasMessageContaining("cannot move from SETTLING to CANCELLED");
    }

    @Test
    @DisplayName("Crash recovery: Stale SETTLING trade after lease expiry is reverted to TRANSFER")
    void testReleaseStaleSettlingTrades_revertsOrphanedTrade() {
        Trade stale = createTrade(TradeStatus.SETTLING);
        when(tradeRepository.findByTradeStatusAndUpdatedAtBefore(
                org.mockito.ArgumentMatchers.eq(TradeStatus.SETTLING), any(Instant.class)))
                .thenReturn(java.util.List.of(stale));
        when(tradeRepository.findByIdWithLock(TRADE_ID)).thenReturn(Optional.of(stale));
        when(tradeRepository.save(any(Trade.class))).thenAnswer(inv -> inv.getArgument(0));

        int released = tradeService.releaseStaleSettlingTrades();

        assertThat(released).isEqualTo(1);
        assertThat(stale.getTradeStatus()).isEqualTo(TradeStatus.TRANSFER);
    }

    @Test
    @DisplayName("Split-brain protection: Stale SETTLING trade ALREADY settled heals to SETTLED and never reopens")
    void testReleaseStaleSettlingTrades_healsToSettled_whenSettlementCommitted() {
        var client = org.mockito.Mockito.mock(com.ecogrid.matching.client.SettlementVerificationClient.class);
        when(client.checkSettlementExists(TRADE_ID))
                .thenReturn(com.ecogrid.matching.client.SettlementVerificationClient.LookupStatus.COMMITTED);
        TradeService guardedService = new TradeService(tradeRepository, listingRepository, client, 60L);

        Trade stale = createTrade(TradeStatus.SETTLING);
        when(tradeRepository.findByTradeStatusAndUpdatedAtBefore(
                org.mockito.ArgumentMatchers.eq(TradeStatus.SETTLING), any(Instant.class)))
                .thenReturn(java.util.List.of(stale));
        when(tradeRepository.findByIdWithLock(TRADE_ID)).thenReturn(Optional.of(stale));
        when(tradeRepository.save(any(Trade.class))).thenAnswer(inv -> inv.getArgument(0));

        int released = guardedService.releaseStaleSettlingTrades();

        assertThat(released).isEqualTo(0);
        assertThat(stale.getTradeStatus()).isEqualTo(TradeStatus.SETTLED);
    }

    @Test
    @DisplayName("Fail-safe protection: Stale SETTLING trade is NOT reopened when Settlement Service is unavailable")
    void testReleaseStaleSettlingTrades_holdsSettling_whenSettlementUnavailable() {
        var client = org.mockito.Mockito.mock(com.ecogrid.matching.client.SettlementVerificationClient.class);
        when(client.checkSettlementExists(TRADE_ID))
                .thenReturn(com.ecogrid.matching.client.SettlementVerificationClient.LookupStatus.UNAVAILABLE);
        TradeService guardedService = new TradeService(tradeRepository, listingRepository, client, 60L);

        Trade stale = createTrade(TradeStatus.SETTLING);
        when(tradeRepository.findByTradeStatusAndUpdatedAtBefore(
                org.mockito.ArgumentMatchers.eq(TradeStatus.SETTLING), any(Instant.class)))
                .thenReturn(java.util.List.of(stale));
        when(tradeRepository.findByIdWithLock(TRADE_ID)).thenReturn(Optional.of(stale));

        int released = guardedService.releaseStaleSettlingTrades();

        assertThat(released).isEqualTo(0);
        assertThat(stale.getTradeStatus()).isEqualTo(TradeStatus.SETTLING);
    }

    @Test
    @DisplayName("Crash recovery: Stale SETTLING trade safely reverts to TRANSFER only when Settlement confirms NOT_FOUND")
    void testReleaseStaleSettlingTrades_revertsOnlyWhenNotFound() {
        var client = org.mockito.Mockito.mock(com.ecogrid.matching.client.SettlementVerificationClient.class);
        when(client.checkSettlementExists(TRADE_ID))
                .thenReturn(com.ecogrid.matching.client.SettlementVerificationClient.LookupStatus.NOT_FOUND);
        TradeService guardedService = new TradeService(tradeRepository, listingRepository, client, 60L);

        Trade stale = createTrade(TradeStatus.SETTLING);
        when(tradeRepository.findByTradeStatusAndUpdatedAtBefore(
                org.mockito.ArgumentMatchers.eq(TradeStatus.SETTLING), any(Instant.class)))
                .thenReturn(java.util.List.of(stale));
        when(tradeRepository.findByIdWithLock(TRADE_ID)).thenReturn(Optional.of(stale));
        when(tradeRepository.save(any(Trade.class))).thenAnswer(inv -> inv.getArgument(0));

        int released = guardedService.releaseStaleSettlingTrades();

        assertThat(released).isEqualTo(1);
        assertThat(stale.getTradeStatus()).isEqualTo(TradeStatus.TRANSFER);
    }
}
