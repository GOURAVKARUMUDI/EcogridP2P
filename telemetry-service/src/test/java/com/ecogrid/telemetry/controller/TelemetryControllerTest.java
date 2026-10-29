package com.ecogrid.telemetry.controller;

import com.ecogrid.telemetry.dto.TelemetryResponse;
import com.ecogrid.telemetry.exception.NoTelemetryFoundException;
import com.ecogrid.telemetry.service.TelemetryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

@WebMvcTest(controllers = TelemetryController.class)
@AutoConfigureMockMvc(addFilters = false)
class TelemetryControllerTest {

    private static final UUID USER_1_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID USER_2_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID USER_99_ID = UUID.fromString("99999999-9999-9999-9999-999999999999");
    private static final UUID READING_1_ID = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private TelemetryService telemetryService;

    @Test
    void submit_returns201_withNetSurplusComputed() throws Exception {
        when(telemetryService.submit(any())).thenReturn(
                new TelemetryResponse(READING_1_ID, USER_1_ID, new BigDecimal("3.5"), new BigDecimal("1.2"), Instant.now()));

        mockMvc.perform(post("/api/telemetry")
                        .header("X-Auth-Role", "PROSUMER")
                        .header("X-Auth-Prosumer-Id", USER_1_ID.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "prosumerId": "%s", "energyGenerated": 3.5, "energyConsumed": 1.2 }
                                """.formatted(USER_1_ID)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.netSurplus").value(2.3));
    }

    @Test
    void submit_returns403_whenNotOwnerOrPlatformRole() throws Exception {
        mockMvc.perform(post("/api/telemetry")
                        .header("X-Auth-Role", "BUYER")
                        .header("X-Auth-Prosumer-Id", USER_2_ID.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "prosumerId": "%s", "energyGenerated": 3.5, "energyConsumed": 1.2 }
                                """.formatted(USER_1_ID)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("ACCESS_DENIED"));
    }

    @Test
    void submit_returns400_onNegativeGeneration() throws Exception {
        mockMvc.perform(post("/api/telemetry")
                        .header("X-Auth-Role", "PROSUMER")
                        .header("X-Auth-Prosumer-Id", USER_1_ID.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "prosumerId": "%s", "energyGenerated": -1, "energyConsumed": 1.2 }
                                """.formatted(USER_1_ID)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
    }

    @Test
    void submit_returns400_onMalformedJson() throws Exception {
        mockMvc.perform(post("/api/telemetry")
                        .header("X-Auth-Role", "PROSUMER")
                        .header("X-Auth-Prosumer-Id", USER_1_ID.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ malformed_json_body"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("MALFORMED_REQUEST"));
    }

    @Test
    void submit_returns400_onMissingProsumerId() throws Exception {
        mockMvc.perform(post("/api/telemetry")
                        .header("X-Auth-Role", "PROSUMER")
                        .header("X-Auth-Prosumer-Id", USER_1_ID.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "energyGenerated": 5.0, "energyConsumed": 2.0 }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
    }

    @Test
    void latest_returns404_whenNoReadings() throws Exception {
        when(telemetryService.latest(USER_99_ID)).thenThrow(new NoTelemetryFoundException(USER_99_ID));

        mockMvc.perform(get("/api/telemetry/" + USER_99_ID + "/latest")
                        .header("X-Auth-Role", "ADMIN"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("TELEMETRY_NOT_FOUND"));
    }

    @Test
    void latest_returns403_whenNotOwnerOrPlatformRole() throws Exception {
        mockMvc.perform(get("/api/telemetry/" + USER_99_ID + "/latest")
                        .header("X-Auth-Role", "BUYER")
                        .header("X-Auth-Prosumer-Id", USER_2_ID.toString()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("ACCESS_DENIED"));
    }

    @Test
    void history_returnsPagedList() throws Exception {
        TelemetryResponse reading = new TelemetryResponse(READING_1_ID, USER_1_ID, new BigDecimal("2.0"), new BigDecimal("1.0"), Instant.now());
        when(telemetryService.history(eq(USER_1_ID), any())).thenReturn(new PageImpl<>(List.of(reading)));

        mockMvc.perform(get("/api/telemetry/" + USER_1_ID)
                        .header("X-Auth-Role", "PROSUMER")
                        .header("X-Auth-Prosumer-Id", USER_1_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].netSurplus").value(1.0));
    }

    @Test
    void history_returnsOkForOperator_evenWhenNotOwner() throws Exception {
        TelemetryResponse reading = new TelemetryResponse(READING_1_ID, USER_1_ID, new BigDecimal("2.0"), new BigDecimal("1.0"), Instant.now());
        when(telemetryService.history(eq(USER_1_ID), any())).thenReturn(new PageImpl<>(List.of(reading)));

        mockMvc.perform(get("/api/telemetry/" + USER_1_ID)
                        .header("X-Auth-Role", "OPERATOR")
                        .header("X-Auth-Prosumer-Id", USER_99_ID.toString()))
                .andExpect(status().isOk());
    }

    @Test
    void allReadings_returns403_forNonPlatformRole() throws Exception {
        mockMvc.perform(get("/api/telemetry")
                        .header("X-Auth-Role", "PROSUMER")
                        .header("X-Auth-Prosumer-Id", USER_1_ID.toString()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("ACCESS_DENIED"));
    }

    @Test
    void allReadings_returnsOk_forAdmin() throws Exception {
        TelemetryResponse reading = new TelemetryResponse(READING_1_ID, USER_1_ID, new BigDecimal("2.0"), new BigDecimal("1.0"), Instant.now());
        when(telemetryService.allReadings(any())).thenReturn(new PageImpl<>(List.of(reading)));

        mockMvc.perform(get("/api/telemetry")
                        .header("X-Auth-Role", "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].netSurplus").value(1.0));
    }
}
