package com.ecogrid.settlement.controller;

import com.ecogrid.settlement.dto.SettlementResponse;
import com.ecogrid.settlement.entity.SettlementStatus;
import com.ecogrid.settlement.exception.SettlementConflictException;
import com.ecogrid.settlement.exception.TradeNotFoundException;
import com.ecogrid.settlement.service.SettlementService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

@WebMvcTest(controllers = SettlementController.class)
@AutoConfigureMockMvc(addFilters = false)
@TestPropertySource(properties = "ecogrid.internal.token=test-internal-secret")
class SettlementControllerTest {

    private static final UUID SETTLEMENT_55_ID = UUID.fromString("55555555-5555-5555-5555-555555555555");
    private static final UUID TRADE_101_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID TRADE_999_ID = UUID.fromString("99999999-9999-9999-9999-999999999999");
    private static final UUID USER_1_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private SettlementService settlementService;

    @Test
    void settle_returns201_withTransactionHash() throws Exception {
        when(settlementService.settle(any(), any(), any())).thenReturn(new SettlementResponse(
                SETTLEMENT_55_ID, TRADE_101_ID, new BigDecimal("30.00"), SettlementStatus.SETTLED,
                "9f8a1c2e4b7d0000000000000000000000000000000000000000000000abcd", Instant.now()));

        mockMvc.perform(post("/api/settlement")
                        .header("X-Auth-Role", "PROSUMER")
                        .header("X-Auth-Prosumer-Id", USER_1_ID.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "tradeId": "%s", "transferAmount": 30.00 }
                                """.formatted(TRADE_101_ID)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.settlementStatus").value("SETTLED"))
                .andExpect(jsonPath("$.transactionHash").isNotEmpty());
    }

    @Test
    void settle_returns404_whenTradeNotFoundInMatchingService() throws Exception {
        when(settlementService.settle(any(), any(), any())).thenThrow(new TradeNotFoundException(TRADE_999_ID));

        mockMvc.perform(post("/api/settlement")
                        .header("X-Auth-Role", "ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "tradeId": "%s", "transferAmount": 10.00 }
                                """.formatted(TRADE_999_ID)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("TRADE_NOT_FOUND"));
    }

    @Test
    void settle_returns400_onMissingTradeId() throws Exception {
        mockMvc.perform(post("/api/settlement")
                        .header("X-Auth-Role", "ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "transferAmount": 10.00 }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
    }

    @Test
    void settle_returns400_onMalformedJson() throws Exception {
        mockMvc.perform(post("/api/settlement")
                        .header("X-Auth-Role", "ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bad_json\":"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("MALFORMED_REQUEST"));
    }

    @Test
    void settle_returns409_onSettlementConflict() throws Exception {
        when(settlementService.settle(any(), any(), any())).thenThrow(new SettlementConflictException("Trade already settled"));

        mockMvc.perform(post("/api/settlement")
                        .header("X-Auth-Role", "ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "tradeId": "%s", "transferAmount": 10.00 }
                                """.formatted(TRADE_101_ID)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("SETTLEMENT_CONFLICT"));
    }

    @Test
    void findAll_returnsOk_forAdmin() throws Exception {
        SettlementResponse settlement = new SettlementResponse(
                SETTLEMENT_55_ID, TRADE_101_ID, new BigDecimal("30.00"), SettlementStatus.SETTLED, "hash", Instant.now());
        when(settlementService.findAll(any(), any())).thenReturn(new PageImpl<>(List.of(settlement)));

        mockMvc.perform(get("/api/settlement").header("X-Auth-Role", "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].settlementId").value(SETTLEMENT_55_ID.toString()));
    }

    @Test
    void findAll_returns403_forProsumer() throws Exception {
        mockMvc.perform(get("/api/settlement").header("X-Auth-Role", "PROSUMER"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("ACCESS_DENIED"));
    }

    @Test
    void findAll_returns403_whenUnauthenticated() throws Exception {
        mockMvc.perform(get("/api/settlement"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("ACCESS_DENIED"));
    }

    @Test
    void retry_returnsOk_forOperator() throws Exception {
        SettlementResponse settlement = new SettlementResponse(
                SETTLEMENT_55_ID, TRADE_101_ID, new BigDecimal("30.00"), SettlementStatus.SETTLED, "hash", Instant.now());
        when(settlementService.retry(SETTLEMENT_55_ID)).thenReturn(settlement);

        mockMvc.perform(patch("/api/settlement/" + SETTLEMENT_55_ID + "/retry").header("X-Auth-Role", "OPERATOR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.settlementStatus").value("SETTLED"));
    }

    @Test
    void retry_returns403_forBuyer() throws Exception {
        mockMvc.perform(patch("/api/settlement/" + SETTLEMENT_55_ID + "/retry").header("X-Auth-Role", "BUYER"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("ACCESS_DENIED"));
    }

    @Test
    void findByIdFindByTradeIdAndVerify_delegateToService() throws Exception {
        SettlementResponse resp = new SettlementResponse(
                SETTLEMENT_55_ID, TRADE_101_ID, new BigDecimal("30.00"), SettlementStatus.SETTLED, "hash", Instant.now());
        when(settlementService.findById(SETTLEMENT_55_ID, "BUYER", USER_1_ID)).thenReturn(resp);
        when(settlementService.findByTradeId(TRADE_101_ID, "BUYER", USER_1_ID)).thenReturn(resp);
        when(settlementService.verify(SETTLEMENT_55_ID, "BUYER", USER_1_ID))
                .thenReturn(new com.ecogrid.settlement.dto.VerifyResponse(SETTLEMENT_55_ID, true, "hash", "hash"));

        mockMvc.perform(get("/api/settlement/" + SETTLEMENT_55_ID)
                        .header("X-Auth-Role", "BUYER")
                        .header("X-Auth-Prosumer-Id", USER_1_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.settlementId").value(SETTLEMENT_55_ID.toString()));

        mockMvc.perform(get("/api/settlement/trade/" + TRADE_101_ID)
                        .header("X-Auth-Role", "BUYER")
                        .header("X-Auth-Prosumer-Id", USER_1_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tradeId").value(TRADE_101_ID.toString()));

        mockMvc.perform(get("/api/settlement/" + SETTLEMENT_55_ID + "/verify")
                        .header("X-Auth-Role", "BUYER")
                        .header("X-Auth-Prosumer-Id", USER_1_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verified").value(true));
    }

    @Test
    void internalStatusByTradeId_requiresExactInternalToken() throws Exception {
        SettlementResponse resp = new SettlementResponse(
                SETTLEMENT_55_ID, TRADE_101_ID, new BigDecimal("30.00"), SettlementStatus.PROCESSING, "hash", Instant.now());
        when(settlementService.findInternalByTradeId(TRADE_101_ID)).thenReturn(resp);

        mockMvc.perform(get("/api/settlement/internal/trade/" + TRADE_101_ID + "/status")
                        .header("X-Internal-Token", "test-internal-secret"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.settlementStatus").value("PROCESSING"));

        mockMvc.perform(get("/api/settlement/internal/trade/" + TRADE_101_ID + "/status"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("ACCESS_DENIED"));

        mockMvc.perform(get("/api/settlement/internal/trade/" + TRADE_101_ID + "/status")
                        .header("X-Internal-Token", "wrong-secret"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("ACCESS_DENIED"));
    }
}
