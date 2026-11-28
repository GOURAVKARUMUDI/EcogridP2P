package com.ecogrid.matching.controller;

import com.ecogrid.matching.dto.*;
import com.ecogrid.matching.entity.TradeStatus;
import com.ecogrid.matching.exception.StaleRecommendationException;
import com.ecogrid.matching.service.EnergyRecommendationService;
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
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = RecommendationController.class)
@AutoConfigureMockMvc(addFilters = false)
class RecommendationControllerTest {

    private static final UUID BUYER_ID = UUID.fromString("44444444-4444-4444-4444-444444444444");
    private static final UUID OTHER_ID = UUID.fromString("99999999-9999-9999-9999-999999999999");
    private static final UUID LISTING_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID SELLER_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID TRADE_ID = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private EnergyRecommendationService recommendationService;

    @Test
    void recommend_returns200_forOwningBuyer() throws Exception {
        EnergyRecommendationResponse mockRes = new EnergyRecommendationResponse(
                UUID.randomUUID(), Instant.now(), RecommendationStrategy.LOWEST_COST,
                new BigDecimal("20.000"), new BigDecimal("20.000"), new BigDecimal("0.000"),
                new BigDecimal("100.00"), new BigDecimal("97.00"), new BigDecimal("4.8500"),
                "INR", true,
                List.of(new RecommendedAllocation(LISTING_ID, SELLER_ID, new BigDecimal("20.000"),
                        new BigDecimal("20.000"), new BigDecimal("4.8500"), new BigDecimal("97.00"),
                        Instant.now(), new BigDecimal("1.0000"), "Selected for lowest unit price.")),
                List.of("Evaluated 1 eligible open listing(s)."),
                List.of("Recommendations are non-binding quotes.")
        );
        when(recommendationService.recommend(any())).thenReturn(mockRes);

        mockMvc.perform(post("/api/matching/recommendations/energy")
                        .header("X-Auth-Role", "BUYER")
                        .header("X-Auth-Prosumer-Id", BUYER_ID.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "buyerId": "%s", "energyAmount": 20.0, "strategy": "LOWEST_COST" }
                                """.formatted(BUYER_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullyFulfilled").value(true))
                .andExpect(jsonPath("$.estimatedTotalCost").value(97.00))
                .andExpect(jsonPath("$.currency").value("INR"));
    }

    @Test
    void recommend_returns403_whenBuyerRequestsForAnotherUser() throws Exception {
        mockMvc.perform(post("/api/matching/recommendations/energy")
                        .header("X-Auth-Role", "BUYER")
                        .header("X-Auth-Prosumer-Id", OTHER_ID.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "buyerId": "%s", "energyAmount": 10.0 }
                                """.formatted(BUYER_ID)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("ACCESS_DENIED"));
    }

    @Test
    void recommend_returns400_onInvalidEnergyAmount() throws Exception {
        mockMvc.perform(post("/api/matching/recommendations/energy")
                        .header("X-Auth-Role", "BUYER")
                        .header("X-Auth-Prosumer-Id", BUYER_ID.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "buyerId": "%s", "energyAmount": 0 }
                                """.formatted(BUYER_ID)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
    }

    @Test
    void execute_returns200_forOwningBuyer() throws Exception {
        TradeResponse trade = new TradeResponse(TRADE_ID, LISTING_ID, SELLER_ID, BUYER_ID,
                new BigDecimal("10.000"), new BigDecimal("5.0000"), TradeStatus.MATCHED, Instant.now(), Instant.now());
        when(recommendationService.execute(any(), any())).thenReturn(
                new ExecuteRecommendationResponse(1, new BigDecimal("10.000"), new BigDecimal("50.00"), "INR", List.of(trade)));

        mockMvc.perform(post("/api/matching/recommendations/execute")
                        .header("X-Auth-Role", "BUYER")
                        .header("X-Auth-Prosumer-Id", BUYER_ID.toString())
                        .header("Idempotency-Key", "exec-123")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "buyerId": "%s",
                                  "items": [
                                    { "listingId": "%s", "energyAmount": 10.0, "expectedPricePerUnit": 5.0 }
                                  ]
                                }
                                """.formatted(BUYER_ID, LISTING_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.executionCount").value(1))
                .andExpect(jsonPath("$.trades[0].tradeId").value(TRADE_ID.toString()));
    }

    @Test
    void execute_returns409_whenRecommendationIsStale() throws Exception {
        when(recommendationService.execute(any(), any()))
                .thenThrow(new StaleRecommendationException("Listing price increased"));

        mockMvc.perform(post("/api/matching/recommendations/execute")
                        .header("X-Auth-Role", "BUYER")
                        .header("X-Auth-Prosumer-Id", BUYER_ID.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "buyerId": "%s",
                                  "items": [
                                    { "listingId": "%s", "energyAmount": 10.0, "expectedPricePerUnit": 5.0 }
                                  ]
                                }
                                """.formatted(BUYER_ID, LISTING_ID)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("STALE_RECOMMENDATION"));
    }
}
