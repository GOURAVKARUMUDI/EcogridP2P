package com.ecogrid.settlement.service;

import com.ecogrid.settlement.client.MatchingServiceClient;
import com.ecogrid.settlement.client.TradeDetails;
import com.ecogrid.settlement.dto.SettlementRequest;
import com.ecogrid.settlement.dto.SettlementResponse;
import com.ecogrid.settlement.dto.VerifyResponse;
import com.ecogrid.settlement.entity.Settlement;
import com.ecogrid.settlement.entity.SettlementStatus;
import com.ecogrid.settlement.exception.SettlementConflictException;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import java.util.UUID;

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
    private MatchingServiceClient matchingServiceClient;
    @Mock
    private TransactionHashGenerator hashGenerator;

    @InjectMocks
    private SettlementService settlementService;

    private TradeDetails trade;

    @BeforeEach
    void setUp() {
        trade = new TradeDetails(TRADE_101_ID, LISTING_1_ID, SELLER_1_ID, BUYER_2_ID, new BigDecimal("5.000"), new BigDecimal("6.00"),
                "MATCHED", Instant.now(), Instant.now());
    }

    @Test
    void settle_computesHash_persistsSettlement_andClosesTradeInMatchingService() {
        SettlementRequest request = new SettlementRequest();
        request.setTradeId(TRADE_101_ID);
        request.setTransferAmount(new BigDecimal("30.00"));

        when(matchingServiceClient.getTrade(TRADE_101_ID)).thenReturn(trade);
        when(settlementRepository.findByTradeId(TRADE_101_ID)).thenReturn(Optional.empty());
        when(hashGenerator.generate(eq(TRADE_101_ID), eq(SELLER_1_ID), eq(BUYER_2_ID), any(), any(), any(), any()))
                .thenReturn("abc123hash");
        when(settlementRepository.save(any(Settlement.class))).thenAnswer(invocation -> {
            Settlement s = invocation.getArgument(0);
            s.setSettlementId(SETTLEMENT_55_ID);
            return s;
        });

        SettlementResponse response = settlementService.settle(request, "PROSUMER", SELLER_1_ID);

        assertThat(response.getSettlementId()).isEqualTo(SETTLEMENT_55_ID);
        assertThat(response.getTradeId()).isEqualTo(TRADE_101_ID);
        assertThat(response.getTransactionHash()).isEqualTo("abc123hash");
        assertThat(response.getSettlementStatus()).isEqualTo(SettlementStatus.SETTLED);

        verify(matchingServiceClient).markTradeSettled(TRADE_101_ID);
    }

    @Test
    void settle_throwsForbidden_whenCallerIsNeitherTradePartyNorPlatformRole() {
        SettlementRequest request = new SettlementRequest();
        request.setTradeId(TRADE_101_ID);
        request.setTransferAmount(new BigDecimal("30.00"));

        when(matchingServiceClient.getTrade(TRADE_101_ID)).thenReturn(trade);

        assertThatThrownBy(() -> settlementService.settle(request, "BUYER", BUYER_999_ID))
                .isInstanceOf(ForbiddenException.class);

        verify(settlementRepository, never()).save(any());
    }

    @Test
    void settle_allowsPlatformRole_evenWhenNotATradeParty() {
        SettlementRequest request = new SettlementRequest();
        request.setTradeId(TRADE_101_ID);
        request.setTransferAmount(new BigDecimal("30.00"));

        when(matchingServiceClient.getTrade(TRADE_101_ID)).thenReturn(trade);
        when(settlementRepository.findByTradeId(TRADE_101_ID)).thenReturn(Optional.empty());
        when(hashGenerator.generate(eq(TRADE_101_ID), eq(SELLER_1_ID), eq(BUYER_2_ID), any(), any(), any(), any()))
                .thenReturn("abc123hash");
        when(settlementRepository.save(any(Settlement.class))).thenAnswer(invocation -> {
            Settlement s = invocation.getArgument(0);
            s.setSettlementId(SETTLEMENT_55_ID);
            return s;
        });

        SettlementResponse response = settlementService.settle(request, "ADMIN", BUYER_999_ID);

        assertThat(response.getSettlementId()).isEqualTo(SETTLEMENT_55_ID);
    }

    @Test
    void settle_throwsConflict_whenTradeAlreadySettled() {
        SettlementRequest request = new SettlementRequest();
        request.setTradeId(TRADE_101_ID);
        request.setTransferAmount(new BigDecimal("30.00"));

        Settlement existing = new Settlement();
        existing.setSettlementId(SETTLEMENT_55_ID);
        existing.setTradeId(TRADE_101_ID);

        when(matchingServiceClient.getTrade(TRADE_101_ID)).thenReturn(trade);
        when(settlementRepository.findByTradeId(TRADE_101_ID)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> settlementService.settle(request, "PROSUMER", SELLER_1_ID))
                .isInstanceOf(SettlementConflictException.class)
                .hasMessageContaining("already been settled");

        verify(settlementRepository, never()).save(any());
        verify(matchingServiceClient, never()).markTradeSettled(any());
    }

    @Test
    void verify_returnsTrue_whenRecomputedHashMatchesStored() {
        Settlement settlement = new Settlement();
        settlement.setSettlementId(SETTLEMENT_55_ID);
        settlement.setTradeId(TRADE_101_ID);
        settlement.setTransferAmount(new BigDecimal("30.00"));
        settlement.setTransactionHash("abc123hash");
        settlement.setCompletedAt(Instant.now());

        when(settlementRepository.findById(SETTLEMENT_55_ID)).thenReturn(Optional.of(settlement));
        when(matchingServiceClient.getTrade(TRADE_101_ID)).thenReturn(trade);
        when(hashGenerator.generate(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn("abc123hash");

        VerifyResponse response = settlementService.verify(SETTLEMENT_55_ID);

        assertThat(response.isVerified()).isTrue();
    }

    @Test
    void verify_returnsFalse_whenHashesDiffer() {
        Settlement settlement = new Settlement();
        settlement.setSettlementId(SETTLEMENT_55_ID);
        settlement.setTradeId(TRADE_101_ID);
        settlement.setTransferAmount(new BigDecimal("30.00"));
        settlement.setTransactionHash("original-hash");
        settlement.setCompletedAt(Instant.now());

        when(settlementRepository.findById(SETTLEMENT_55_ID)).thenReturn(Optional.of(settlement));
        when(matchingServiceClient.getTrade(TRADE_101_ID)).thenReturn(trade);
        when(hashGenerator.generate(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn("different-hash");

        VerifyResponse response = settlementService.verify(SETTLEMENT_55_ID);

        assertThat(response.isVerified()).isFalse();
    }
}
