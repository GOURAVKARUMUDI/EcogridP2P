package com.ecogrid.settlement.controller;

import com.ecogrid.settlement.dto.WalletResponse;
import com.ecogrid.settlement.dto.WalletTransactionResponse;
import com.ecogrid.settlement.entity.WalletTransactionType;
import com.ecogrid.settlement.exception.GlobalExceptionHandler;
import com.ecogrid.settlement.service.WalletService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class WalletControllerTest {

    private WalletService walletService;
    private MockMvc mockMvc;

    private static final UUID BUYER_ID = UUID.fromString("11111111-1111-4111-8111-111111111111");
    private static final UUID OTHER_ID = UUID.fromString("22222222-2222-4222-8222-222222222222");

    @BeforeEach
    void setUp() {
        walletService = mock(WalletService.class);
        WalletController controller = new WalletController(walletService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .build();
    }

    @Test
    @DisplayName("GET /api/wallet/balance returns caller's simulated INR wallet")
    void balance_returnsWallet() throws Exception {
        when(walletService.getOrCreate(BUYER_ID)).thenReturn(
                new WalletResponse(UUID.randomUUID(), BUYER_ID, new BigDecimal("250.00"), "INR", true, Instant.now()));

        mockMvc.perform(get("/api/wallet/balance")
                        .header("X-Auth-Prosumer-Id", BUYER_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(250.00))
                .andExpect(jsonPath("$.currency").value("INR"))
                .andExpect(jsonPath("$.simulated").value(true));
    }

    @Test
    @DisplayName("GET /api/wallet/balance returns 403 when caller identity header is absent")
    void balance_returns403_withoutCaller() throws Exception {
        mockMvc.perform(get("/api/wallet/balance"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("ACCESS_DENIED"));
    }

    @Test
    @DisplayName("GET /api/wallet/transactions returns paginated ledger entries")
    void transactions_returnsPage() throws Exception {
        WalletTransactionResponse tx = new WalletTransactionResponse(
                UUID.randomUUID(), WalletTransactionType.DEPOSIT, new BigDecimal("100.00"),
                new BigDecimal("100.00"), null, null, "Simulated deposit", Instant.now());
        when(walletService.transactions(eq(BUYER_ID), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(tx)));

        mockMvc.perform(get("/api/wallet/transactions")
                        .header("X-Auth-Prosumer-Id", BUYER_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].type").value("DEPOSIT"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    @DisplayName("POST /api/wallet/deposit allows BUYER/PROSUMER and blocks ADMIN/OPERATOR with 403")
    void deposit_enforcesTradingRoles() throws Exception {
        when(walletService.deposit(BUYER_ID, new BigDecimal("500.00"))).thenReturn(
                new WalletResponse(UUID.randomUUID(), BUYER_ID, new BigDecimal("500.00"), "INR", true, Instant.now()));

        mockMvc.perform(post("/api/wallet/deposit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Auth-Role", "BUYER")
                        .header("X-Auth-Prosumer-Id", BUYER_ID.toString())
                        .content("{\"amount\": 500.00}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(500.00));

        mockMvc.perform(post("/api/wallet/deposit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Auth-Role", "OPERATOR")
                        .header("X-Auth-Prosumer-Id", BUYER_ID.toString())
                        .content("{\"amount\": 500.00}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("ACCESS_DENIED"));
    }

    @Test
    @DisplayName("GET /api/wallet/{ownerId} and transactionsOf allow ADMIN/OPERATOR and forbid BUYER")
    void oversightEndpoints_enforcePlatformRoles() throws Exception {
        when(walletService.getOrCreate(OTHER_ID)).thenReturn(
                new WalletResponse(UUID.randomUUID(), OTHER_ID, new BigDecimal("42.00"), "INR", true, Instant.now()));
        when(walletService.transactions(eq(OTHER_ID), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        mockMvc.perform(get("/api/wallet/" + OTHER_ID)
                        .header("X-Auth-Role", "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(42.00));

        mockMvc.perform(get("/api/wallet/" + OTHER_ID + "/transactions")
                        .header("X-Auth-Role", "OPERATOR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(get("/api/wallet/" + OTHER_ID)
                        .header("X-Auth-Role", "BUYER"))
                .andExpect(status().isForbidden());
    }
}
