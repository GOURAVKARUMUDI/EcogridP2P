package com.ecogrid.settlement.service;

import com.ecogrid.settlement.client.MatchingServiceClient;
import com.ecogrid.settlement.client.TradeDetails;
import com.ecogrid.settlement.dto.SettlementRequest;
import com.ecogrid.settlement.dto.SettlementResponse;
import com.ecogrid.settlement.dto.VerifyResponse;
import com.ecogrid.settlement.entity.Settlement;
import com.ecogrid.settlement.entity.SettlementStatus;
import com.ecogrid.settlement.exception.InsufficientBalanceException;
import com.ecogrid.settlement.exception.SettlementConflictException;
import com.ecogrid.settlement.repository.SettlementOutboxRepository;
import com.ecogrid.settlement.repository.SettlementRepository;
import com.ecogrid.settlement.security.ForbiddenException;
import com.ecogrid.settlement.util.TransactionHashGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SettlementServiceTest {

    private static final UUID TRADE_101_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID LISTING_1_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID SELLER_1_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");
    private static final UUID BUYER_2_ID = UUID.fromString("44444444-4444-4444-4444-444444444444");
    private static final UUID BUYER_999_ID = UUID.fromString("99999999-9999-9999-9999-999999999999");
    private static final UUID SETTLEMENT_55_ID = UUID.fromString("55555555-5555-5555-5555-555555555555");

    @Mock
    private SettlementRepository settlementRepository;
    @Mock
    private SettlementOutboxRepository outboxRepository;
    @Mock
    private MatchingServiceClient matchingServiceClient;
    @Mock
    private TransactionHashGenerator hashGenerator;
    @Mock
    private SettlementTransactionHelper txHelper;
    @Mock
    private SettlementOutboxProcessor outboxProcessor;

    @InjectMocks
    private SettlementService settlementService;

    private TradeDetails trade;

    @BeforeEach
    void setUp() {
        trade = new TradeDetails(TRADE_101_ID, LISTING_1_ID, SELLER_1_ID, BUYER_2_ID,
                new BigDecimal("5.000"), new BigDecimal("6.00"),
                "MATCHED", Instant.now(), Instant.now());
    }

    private Settlement makeSettlement(BigDecimal amount, String hash, SettlementStatus status) {
        Settlement s = new Settlement();
        s.setSettlementId(SETTLEMENT_55_ID);
        s.setTradeId(TRADE_101_ID);
        s.setTransferAmount(amount);
        s.setTransactionHash(hash);
        s.setSettlementStatus(status);
        s.setCompletedAt(Instant.now());
        return s;
    }

    @Test
    void settle_computesHash_commitsOutbox_andDeliversToMatchingService() {
        SettlementRequest request = new SettlementRequest();
        request.setTradeId(TRADE_101_ID);
        request.setTransferAmount(new BigDecimal("30.00"));

        Settlement processing = makeSettlement(new BigDecimal("30.00"), "abc123hash", SettlementStatus.PROCESSING);
        Settlement settled = makeSettlement(new BigDecimal("30.00"), "abc123hash", SettlementStatus.SETTLED);

        when(matchingServiceClient.getTrade(TRADE_101_ID)).thenReturn(trade);
        when(settlementRepository.findByTradeId(TRADE_101_ID)).thenReturn(Optional.empty());
        when(hashGenerator.generate(eq(TRADE_101_ID), eq(SELLER_1_ID), eq(BUYER_2_ID), any(), any(), any(), any()))
                .thenReturn("abc123hash");
        when(txHelper.commitSettlementWithOutbox(eq(trade),
                argThat(a -> a.compareTo(new BigDecimal("30.00")) == 0), eq("abc123hash"), any()))
                .thenReturn(processing);
        when(outboxProcessor.deliverBySettlementId(SETTLEMENT_55_ID)).thenReturn(settled);

        SettlementResponse response = settlementService.settle(request, "PROSUMER", SELLER_1_ID);

        assertThat(response.getSettlementId()).isEqualTo(SETTLEMENT_55_ID);
        assertThat(response.getTradeId()).isEqualTo(TRADE_101_ID);
        assertThat(response.getTransactionHash()).isEqualTo("abc123hash");
        assertThat(response.getSettlementStatus()).isEqualTo(SettlementStatus.SETTLED);

        verify(matchingServiceClient).markTradeSettling(TRADE_101_ID);
        verify(outboxProcessor).deliverBySettlementId(SETTLEMENT_55_ID);
    }

    @Test
    void settle_throwsForbidden_whenCallerIsNeitherTradePartyNorPlatformRole() {
        SettlementRequest request = new SettlementRequest();
        request.setTradeId(TRADE_101_ID);
        request.setTransferAmount(new BigDecimal("30.00"));

        when(matchingServiceClient.getTrade(TRADE_101_ID)).thenReturn(trade);

        assertThatThrownBy(() -> settlementService.settle(request, "BUYER", BUYER_999_ID))
                .isInstanceOf(ForbiddenException.class);

        verify(txHelper, never()).commitSettlementWithOutbox(any(), any(), any(), any());
    }

    @Test
    void settle_allowsPlatformRole_evenWhenNotATradeParty() {
        SettlementRequest request = new SettlementRequest();
        request.setTradeId(TRADE_101_ID);
        request.setTransferAmount(new BigDecimal("30.00"));

        Settlement processing = makeSettlement(new BigDecimal("30.00"), "abc123hash", SettlementStatus.PROCESSING);
        Settlement settled = makeSettlement(new BigDecimal("30.00"), "abc123hash", SettlementStatus.SETTLED);

        when(matchingServiceClient.getTrade(TRADE_101_ID)).thenReturn(trade);
        when(settlementRepository.findByTradeId(TRADE_101_ID)).thenReturn(Optional.empty());
        when(hashGenerator.generate(eq(TRADE_101_ID), eq(SELLER_1_ID), eq(BUYER_2_ID), any(), any(), any(), any()))
                .thenReturn("abc123hash");
        when(txHelper.commitSettlementWithOutbox(any(), any(), any(), any())).thenReturn(processing);
        when(outboxProcessor.deliverBySettlementId(SETTLEMENT_55_ID)).thenReturn(settled);

        SettlementResponse response = settlementService.settle(request, "ADMIN", BUYER_999_ID);

        assertThat(response.getSettlementId()).isEqualTo(SETTLEMENT_55_ID);
    }

    @Test
    void settle_throwsConflict_whenTradeAlreadySettled() {
        SettlementRequest request = new SettlementRequest();
        request.setTradeId(TRADE_101_ID);
        request.setTransferAmount(new BigDecimal("30.00"));

        Settlement existing = makeSettlement(new BigDecimal("30.00"), "abc123hash", SettlementStatus.SETTLED);

        when(matchingServiceClient.getTrade(TRADE_101_ID)).thenReturn(trade);
        when(settlementRepository.findByTradeId(TRADE_101_ID)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> settlementService.settle(request, "PROSUMER", SELLER_1_ID))
                .isInstanceOf(SettlementConflictException.class)
                .hasMessageContaining("already been settled");

        verify(txHelper, never()).commitSettlementWithOutbox(any(), any(), any(), any());
        verify(outboxProcessor, never()).deliverBySettlementId(any());
    }

    @Test
    void verify_returnsTrue_whenRecomputedHashMatchesStored() {
        Settlement settlement = makeSettlement(new BigDecimal("30.00"), "abc123hash", SettlementStatus.SETTLED);

        when(settlementRepository.findById(SETTLEMENT_55_ID)).thenReturn(Optional.of(settlement));
        when(matchingServiceClient.getTrade(TRADE_101_ID)).thenReturn(trade);
        when(hashGenerator.generate(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn("abc123hash");

        VerifyResponse response = settlementService.verify(SETTLEMENT_55_ID, "ADMIN", null);

        assertThat(response.isVerified()).isTrue();
    }

    @Test
    void verify_returnsFalse_whenHashesDiffer() {
        Settlement settlement = makeSettlement(new BigDecimal("30.00"), "original-hash", SettlementStatus.SETTLED);

        when(settlementRepository.findById(SETTLEMENT_55_ID)).thenReturn(Optional.of(settlement));
        when(matchingServiceClient.getTrade(TRADE_101_ID)).thenReturn(trade);
        when(hashGenerator.generate(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn("different-hash");

        VerifyResponse response = settlementService.verify(SETTLEMENT_55_ID, "ADMIN", null);

        assertThat(response.isVerified()).isFalse();
    }

    @Test
    void settle_rejectsAmountThatDiffersFromAmountDue() {
        SettlementRequest request = new SettlementRequest();
        request.setTradeId(TRADE_101_ID);
        request.setTransferAmount(new BigDecimal("0.01"));

        when(matchingServiceClient.getTrade(TRADE_101_ID)).thenReturn(trade);

        assertThatThrownBy(() -> settlementService.settle(request, "BUYER", BUYER_2_ID))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("30.00");

        verify(txHelper, never()).commitSettlementWithOutbox(any(), any(), any(), any());
    }

    @Test
    void settle_calculatesAmountRoundedHalfUp_whenCallerOmitsIt() {
        SettlementRequest request = new SettlementRequest();
        request.setTradeId(TRADE_101_ID);
        TradeDetails fractional = new TradeDetails(TRADE_101_ID, LISTING_1_ID, SELLER_1_ID, BUYER_2_ID,
                new BigDecimal("1.500"), new BigDecimal("6.3500"), "TRANSFER", Instant.now(), Instant.now());

        Settlement committed = makeSettlement(new BigDecimal("9.53"), "hash", SettlementStatus.SETTLED);
        when(matchingServiceClient.getTrade(TRADE_101_ID)).thenReturn(fractional);
        when(hashGenerator.generate(any(), any(), any(), any(), any(), any(), any())).thenReturn("hash");
        when(txHelper.commitSettlementWithOutbox(eq(fractional),
                argThat(a -> a.compareTo(new BigDecimal("9.53")) == 0), eq("hash"), any()))
                .thenReturn(committed);
        when(outboxProcessor.deliverBySettlementId(SETTLEMENT_55_ID)).thenReturn(committed);

        SettlementResponse response = settlementService.settle(request, "BUYER", BUYER_2_ID);

        assertThat(response.getTransferAmount()).isEqualByComparingTo("9.53");
    }

    @Test
    void settle_throwsConflict_whenTradeCancelled() {
        SettlementRequest request = new SettlementRequest();
        request.setTradeId(TRADE_101_ID);
        TradeDetails cancelled = new TradeDetails(TRADE_101_ID, LISTING_1_ID, SELLER_1_ID, BUYER_2_ID,
                new BigDecimal("5.000"), new BigDecimal("6.00"), "CANCELLED", Instant.now(), Instant.now());

        when(matchingServiceClient.getTrade(TRADE_101_ID)).thenReturn(cancelled);

        assertThatThrownBy(() -> settlementService.settle(request, "BUYER", BUYER_2_ID))
                .isInstanceOf(SettlementConflictException.class)
                .hasMessageContaining("cancelled");

        verify(txHelper, never()).commitSettlementWithOutbox(any(), any(), any(), any());
    }

    @Test
    void settle_doesNotDeliverOutbox_whenBuyerCannotAfford() {
        SettlementRequest request = new SettlementRequest();
        request.setTradeId(TRADE_101_ID);

        when(matchingServiceClient.getTrade(TRADE_101_ID)).thenReturn(trade);
        when(settlementRepository.findByTradeId(TRADE_101_ID)).thenReturn(Optional.empty());
        when(hashGenerator.generate(any(), any(), any(), any(), any(), any(), any())).thenReturn("hash");
        doThrow(new InsufficientBalanceException(new BigDecimal("1.00"), new BigDecimal("30.00")))
                .when(txHelper).commitSettlementWithOutbox(any(), any(), any(), any());

        assertThatThrownBy(() -> settlementService.settle(request, "BUYER", BUYER_2_ID))
                .isInstanceOf(InsufficientBalanceException.class);

        verify(outboxProcessor, never()).deliverBySettlementId(any());
    }

    @Test
    void findById_isForbidden_forNonParty() {
        Settlement settlement = makeSettlement(new BigDecimal("30.00"), "hash", SettlementStatus.SETTLED);
        when(settlementRepository.findById(SETTLEMENT_55_ID)).thenReturn(Optional.of(settlement));
        when(matchingServiceClient.getTrade(TRADE_101_ID)).thenReturn(trade);

        assertThatThrownBy(() -> settlementService.findById(SETTLEMENT_55_ID, "BUYER", BUYER_999_ID))
                .isInstanceOf(ForbiddenException.class);
    }
}
