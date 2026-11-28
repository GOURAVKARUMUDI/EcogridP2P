package com.ecogrid.matching.controller;

import com.ecogrid.matching.dto.ListingResponse;
import com.ecogrid.matching.dto.TradeResponse;
import com.ecogrid.matching.entity.ListingStatus;
import com.ecogrid.matching.entity.TradeStatus;
import com.ecogrid.matching.exception.InvalidTradeStateTransitionException;
import com.ecogrid.matching.exception.NoMatchFoundException;
import com.ecogrid.matching.service.ListingService;
import com.ecogrid.matching.service.MatchingEngine;
import com.ecogrid.matching.service.TradeService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Covers the matching-engine HTTP surface plus its RBAC boundary
 * (AccessGuard — see docs/role-based-access.md): a PROSUMER may only list
 * energy under their own sellerId; a BUYER/PROSUMER may only place an order
 * under their own buyerId; ADMIN/OPERATOR always pass; and the internal
 * Settlement→Matching call is trusted via X-Internal-Token even with no
 * X-Auth-* headers at all.
 */
import java.util.UUID;

@WebMvcTest(controllers = MatchingController.class)
@AutoConfigureMockMvc(addFilters = false)
class MatchingControllerTest {

    private static final String DEV_INTERNAL_TOKEN = "dev-only-internal-token-change-me";

    private static final UUID LISTING_1_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID SELLER_1_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID SELLER_2_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");
    private static final UUID BUYER_2_ID = UUID.fromString("44444444-4444-4444-4444-444444444444");
    private static final UUID BUYER_99_ID = UUID.fromString("99999999-9999-9999-9999-999999999999");
    private static final UUID TRADE_101_ID = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ListingService listingService;
    @MockBean
    private MatchingEngine matchingEngine;
    @MockBean
    private TradeService tradeService;

    @Test
    void createListing_returns201_forOwningProsumer() throws Exception {
        when(listingService.create(any())).thenReturn(
                new ListingResponse(LISTING_1_ID, SELLER_1_ID, new BigDecimal("10.0"), new BigDecimal("10.0"),
                        new BigDecimal("6.0"), ListingStatus.ACTIVE, Instant.now()));

        mockMvc.perform(post("/api/matching/list")
                        .header("X-Auth-Role", "PROSUMER")
                        .header("X-Auth-Prosumer-Id", SELLER_1_ID.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "sellerId": "%s", "energyAmount": 10.0, "pricePerUnit": 6.0 }
                                """.formatted(SELLER_1_ID)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void createListing_isForbidden_forDifferentProsumersSellerId() throws Exception {
        mockMvc.perform(post("/api/matching/list")
                        .header("X-Auth-Role", "PROSUMER")
                        .header("X-Auth-Prosumer-Id", SELLER_2_ID.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "sellerId": "%s", "energyAmount": 10.0, "pricePerUnit": 6.0 }
                                """.formatted(SELLER_1_ID)))
                .andExpect(status().isForbidden());
    }

    @Test
    void createListing_isForbidden_forBuyerRole() throws Exception {
        mockMvc.perform(post("/api/matching/list")
                        .header("X-Auth-Role", "BUYER")
                        .header("X-Auth-Prosumer-Id", SELLER_1_ID.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "sellerId": "%s", "energyAmount": 10.0, "pricePerUnit": 6.0 }
                                """.formatted(SELLER_1_ID)))
                .andExpect(status().isForbidden());
    }

    @Test
    void match_returns200_withComputedTrade_forOwningBuyer() throws Exception {
        when(matchingEngine.match(any(), any())).thenReturn(
                new TradeResponse(TRADE_101_ID, LISTING_1_ID, SELLER_1_ID, BUYER_2_ID, new BigDecimal("5.0"), new BigDecimal("6.0"),
                        TradeStatus.MATCHED, Instant.now(), Instant.now()));

        mockMvc.perform(post("/api/matching/match")
                        .header("X-Auth-Role", "BUYER")
                        .header("X-Auth-Prosumer-Id", BUYER_2_ID.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "buyerId": "%s", "energyAmount": 5.0, "maxPrice": 7.0 }
                                """.formatted(BUYER_2_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tradeStatus").value("MATCHED"))
                .andExpect(jsonPath("$.clearingPrice").value(6.0));
    }

    @Test
    void match_isForbidden_forDifferentBuyersId() throws Exception {
        mockMvc.perform(post("/api/matching/match")
                        .header("X-Auth-Role", "BUYER")
                        .header("X-Auth-Prosumer-Id", BUYER_99_ID.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "buyerId": "%s", "energyAmount": 5.0, "maxPrice": 7.0 }
                                """.formatted(BUYER_2_ID)))
                .andExpect(status().isForbidden());
    }

    @Test
    void match_succeeds_forAdminActingOnBehalfOfAnyBuyer() throws Exception {
        when(matchingEngine.match(any(), any())).thenReturn(
                new TradeResponse(TRADE_101_ID, LISTING_1_ID, SELLER_1_ID, BUYER_2_ID, new BigDecimal("5.0"), new BigDecimal("6.0"),
                        TradeStatus.MATCHED, Instant.now(), Instant.now()));

        mockMvc.perform(post("/api/matching/match")
                        .header("X-Auth-Role", "ADMIN")
                        .header("X-Auth-Prosumer-Id", BUYER_99_ID.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "buyerId": "%s", "energyAmount": 5.0, "maxPrice": 7.0 }
                                """.formatted(BUYER_2_ID)))
                .andExpect(status().isOk());
    }

    @Test
    void match_returns404_whenNoMatchFound() throws Exception {
        when(matchingEngine.match(any(), any())).thenThrow(new NoMatchFoundException());

        mockMvc.perform(post("/api/matching/match")
                        .header("X-Auth-Role", "BUYER")
                        .header("X-Auth-Prosumer-Id", BUYER_2_ID.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "buyerId": "%s", "energyAmount": 5.0, "maxPrice": 1.0 }
                                """.formatted(BUYER_2_ID)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NO_MATCH_FOUND"));
    }

    @Test
    void createListing_returns400_onMalformedJson() throws Exception {
        mockMvc.perform(post("/api/matching/list")
                        .header("X-Auth-Role", "PROSUMER")
                        .header("X-Auth-Prosumer-Id", SELLER_1_ID.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bad_json\": "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("MALFORMED_REQUEST"));
    }

    @Test
    void match_returns400_onNegativeAmount() throws Exception {
        mockMvc.perform(post("/api/matching/match")
                        .header("X-Auth-Role", "BUYER")
                        .header("X-Auth-Prosumer-Id", BUYER_2_ID.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "buyerId": "%s", "energyAmount": -5.0, "maxPrice": 7.0 }
                                """.formatted(BUYER_2_ID)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
    }

    @Test
    void updateStatus_returns409_onInvalidStateTransition() throws Exception {
        when(tradeService.findById(TRADE_101_ID)).thenReturn(
                new TradeResponse(TRADE_101_ID, LISTING_1_ID, SELLER_1_ID, BUYER_2_ID, new BigDecimal("5.0"), new BigDecimal("6.0"),
                        TradeStatus.SETTLED, Instant.now(), Instant.now()));
        when(tradeService.updateStatus(eq(TRADE_101_ID), eq(TradeStatus.MATCHED)))
                .thenThrow(new InvalidTradeStateTransitionException("Cannot move from SETTLED to MATCHED"));

        mockMvc.perform(patch("/api/matching/trades/" + TRADE_101_ID + "/status")
                        .header("X-Internal-Token", DEV_INTERNAL_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "tradeStatus": "MATCHED" }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("INVALID_STATE_TRANSITION"));
    }

    @Test
    void listings_returnsActiveListings() throws Exception {
        when(listingService.openListings(isNull(), isNull())).thenReturn(List.of(
                new ListingResponse(LISTING_1_ID, SELLER_1_ID, new BigDecimal("10.0"), new BigDecimal("10.0"),
                        new BigDecimal("6.0"), ListingStatus.ACTIVE, Instant.now())));

        mockMvc.perform(get("/api/matching/listings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].pricePerUnit").value(6.0));
    }

    @Test
    void trades_appliesMineFilter_usingCallerProsumerId() throws Exception {
        when(tradeService.findAll(isNull(), eq(BUYER_2_ID))).thenReturn(List.of(
                new TradeResponse(TRADE_101_ID, LISTING_1_ID, SELLER_1_ID, BUYER_2_ID, new BigDecimal("5.0"), new BigDecimal("6.0"),
                        TradeStatus.MATCHED, Instant.now(), Instant.now())));

        mockMvc.perform(get("/api/matching/trades")
                        .param("mine", "true")
                        .header("X-Auth-Prosumer-Id", BUYER_2_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].buyerId").value(BUYER_2_ID.toString()));
    }

    @Test
    void updateStatus_succeeds_forTradeParty() throws Exception {
        when(tradeService.findById(TRADE_101_ID)).thenReturn(
                new TradeResponse(TRADE_101_ID, LISTING_1_ID, SELLER_1_ID, BUYER_2_ID, new BigDecimal("5.0"), new BigDecimal("6.0"),
                        TradeStatus.MATCHED, Instant.now(), Instant.now()));
        when(tradeService.updateStatus(eq(TRADE_101_ID), eq(TradeStatus.TRANSFER))).thenReturn(
                new TradeResponse(TRADE_101_ID, LISTING_1_ID, SELLER_1_ID, BUYER_2_ID, new BigDecimal("5.0"), new BigDecimal("6.0"),
                        TradeStatus.TRANSFER, Instant.now(), Instant.now()));

        mockMvc.perform(patch("/api/matching/trades/" + TRADE_101_ID + "/status")
                        .header("X-Auth-Role", "PROSUMER")
                        .header("X-Auth-Prosumer-Id", SELLER_1_ID.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "tradeStatus": "TRANSFER" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tradeStatus").value("TRANSFER"));
    }

    @Test
    void updateStatus_isForbidden_forNonParty() throws Exception {
        when(tradeService.findById(TRADE_101_ID)).thenReturn(
                new TradeResponse(TRADE_101_ID, LISTING_1_ID, SELLER_1_ID, BUYER_2_ID, new BigDecimal("5.0"), new BigDecimal("6.0"),
                        TradeStatus.MATCHED, Instant.now(), Instant.now()));

        mockMvc.perform(patch("/api/matching/trades/" + TRADE_101_ID + "/status")
                        .header("X-Auth-Role", "BUYER")
                        .header("X-Auth-Prosumer-Id", BUYER_99_ID.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "tradeStatus": "CANCELLED" }
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void updateStatus_succeeds_forTrustedInternalCall_withNoAuthHeaders() throws Exception {
        when(tradeService.findById(TRADE_101_ID)).thenReturn(
                new TradeResponse(TRADE_101_ID, LISTING_1_ID, SELLER_1_ID, BUYER_2_ID, new BigDecimal("5.0"), new BigDecimal("6.0"),
                        TradeStatus.TRANSFER, Instant.now(), Instant.now()));
        when(tradeService.updateStatus(eq(TRADE_101_ID), eq(TradeStatus.SETTLED))).thenReturn(
                new TradeResponse(TRADE_101_ID, LISTING_1_ID, SELLER_1_ID, BUYER_2_ID, new BigDecimal("5.0"), new BigDecimal("6.0"),
                        TradeStatus.SETTLED, Instant.now(), Instant.now()));

        mockMvc.perform(patch("/api/matching/trades/" + TRADE_101_ID + "/status")
                        .header("X-Internal-Token", DEV_INTERNAL_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "tradeStatus": "SETTLED" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tradeStatus").value("SETTLED"));
    }

    @Test
    void updateStatus_isForbidden_withoutAuthHeadersOrInternalToken() throws Exception {
        when(tradeService.findById(TRADE_101_ID)).thenReturn(
                new TradeResponse(TRADE_101_ID, LISTING_1_ID, SELLER_1_ID, BUYER_2_ID, new BigDecimal("5.0"), new BigDecimal("6.0"),
                        TradeStatus.MATCHED, Instant.now(), Instant.now()));

        mockMvc.perform(patch("/api/matching/trades/" + TRADE_101_ID + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "tradeStatus": "SETTLED" }
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void updateStatus_toSettled_isForbidden_forTradePartyWithoutInternalToken() throws Exception {
        when(tradeService.findById(TRADE_101_ID)).thenReturn(
                new TradeResponse(TRADE_101_ID, LISTING_1_ID, SELLER_1_ID, BUYER_2_ID, new BigDecimal("5.0"), new BigDecimal("6.0"),
                        TradeStatus.TRANSFER, Instant.now(), Instant.now()));

        mockMvc.perform(patch("/api/matching/trades/" + TRADE_101_ID + "/status")
                        .header("X-Auth-Role", "PROSUMER")
                        .header("X-Auth-Prosumer-Id", SELLER_1_ID.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "tradeStatus": "SETTLED" }
                                """))
                .andExpect(status().isForbidden());

        org.mockito.Mockito.verify(tradeService, org.mockito.Mockito.never()).updateStatus(any(), any());
    }

    @Test
    void updateStatus_toSettled_isForbidden_forAdminWithoutInternalToken() throws Exception {
        when(tradeService.findById(TRADE_101_ID)).thenReturn(
                new TradeResponse(TRADE_101_ID, LISTING_1_ID, SELLER_1_ID, BUYER_2_ID, new BigDecimal("5.0"), new BigDecimal("6.0"),
                        TradeStatus.TRANSFER, Instant.now(), Instant.now()));

        mockMvc.perform(patch("/api/matching/trades/" + TRADE_101_ID + "/status")
                        .header("X-Auth-Role", "ADMIN")
                        .header("X-Auth-Prosumer-Id", BUYER_99_ID.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "tradeStatus": "SETTLED" }
                                """))
                .andExpect(status().isForbidden());

        org.mockito.Mockito.verify(tradeService, org.mockito.Mockito.never()).updateStatus(any(), any());
    }

    @Test
    void trades_platformWideList_isForbidden_forBuyer() throws Exception {
        mockMvc.perform(get("/api/matching/trades")
                        .header("X-Auth-Role", "BUYER")
                        .header("X-Auth-Prosumer-Id", BUYER_2_ID.toString()))
                .andExpect(status().isForbidden());
    }

    @Test
    void tradeById_isForbidden_forNonParty_butAllowedForInternalCall() throws Exception {
        when(tradeService.findById(TRADE_101_ID)).thenReturn(
                new TradeResponse(TRADE_101_ID, LISTING_1_ID, SELLER_1_ID, BUYER_2_ID, new BigDecimal("5.0"), new BigDecimal("6.0"),
                        TradeStatus.MATCHED, Instant.now(), Instant.now()));

        mockMvc.perform(get("/api/matching/trades/" + TRADE_101_ID)
                        .header("X-Auth-Role", "BUYER")
                        .header("X-Auth-Prosumer-Id", BUYER_99_ID.toString()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/matching/trades/" + TRADE_101_ID).header("X-Internal-Token", DEV_INTERNAL_TOKEN))
                .andExpect(status().isOk());
    }

    @Test
    void updateListing_isForbidden_forOtherProsumer() throws Exception {
        when(listingService.findById(LISTING_1_ID)).thenReturn(
                new ListingResponse(LISTING_1_ID, SELLER_1_ID, new BigDecimal("10.0"), new BigDecimal("10.0"),
                        new BigDecimal("6.0"), ListingStatus.ACTIVE, Instant.now()));

        mockMvc.perform(put("/api/matching/listings/" + LISTING_1_ID)
                        .header("X-Auth-Role", "PROSUMER")
                        .header("X-Auth-Prosumer-Id", SELLER_2_ID.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"pricePerUnit\": 1.00 }"))
                .andExpect(status().isForbidden());

        org.mockito.Mockito.verify(listingService, org.mockito.Mockito.never()).updatePrice(any(), any());
    }

    @Test
    void cancelListing_returns204_forOwner() throws Exception {
        when(listingService.findById(LISTING_1_ID)).thenReturn(
                new ListingResponse(LISTING_1_ID, SELLER_1_ID, new BigDecimal("10.0"), new BigDecimal("10.0"),
                        new BigDecimal("6.0"), ListingStatus.ACTIVE, Instant.now()));

        mockMvc.perform(delete("/api/matching/listings/" + LISTING_1_ID)
                        .header("X-Auth-Role", "PROSUMER")
                        .header("X-Auth-Prosumer-Id", SELLER_1_ID.toString()))
                .andExpect(status().isNoContent());

        org.mockito.Mockito.verify(listingService).cancel(LISTING_1_ID);
    }

    @Test
    void sellerListings_isForbidden_forAnotherUsersSellerId() throws Exception {
        mockMvc.perform(get("/api/matching/listings").param("sellerId", SELLER_1_ID.toString())
                        .header("X-Auth-Role", "PROSUMER")
                        .header("X-Auth-Prosumer-Id", SELLER_2_ID.toString()))
                .andExpect(status().isForbidden());
    }

    @Test
    void match_passesIdempotencyKeyToEngine() throws Exception {
        when(matchingEngine.match(any(), eq("order-123"))).thenReturn(
                new TradeResponse(TRADE_101_ID, LISTING_1_ID, SELLER_1_ID, BUYER_2_ID, new BigDecimal("5.0"), new BigDecimal("6.0"),
                        TradeStatus.MATCHED, Instant.now(), Instant.now()));

        mockMvc.perform(post("/api/matching/match")
                        .header("X-Auth-Role", "BUYER")
                        .header("X-Auth-Prosumer-Id", BUYER_2_ID.toString())
                        .header("Idempotency-Key", "order-123")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "buyerId": "%s", "energyAmount": 5.0, "maxPrice": 7.0 }
                                """.formatted(BUYER_2_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tradeId").value(TRADE_101_ID.toString()));
    }
}
