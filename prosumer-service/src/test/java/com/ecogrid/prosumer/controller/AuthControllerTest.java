package com.ecogrid.prosumer.controller;

import com.ecogrid.prosumer.dto.AuthResponse;
import com.ecogrid.prosumer.dto.ProsumerResponse;
import com.ecogrid.prosumer.entity.ProsumerStatus;
import com.ecogrid.prosumer.entity.Role;
import com.ecogrid.prosumer.exception.DuplicateEmailException;
import com.ecogrid.prosumer.exception.InvalidCredentialsException;
import com.ecogrid.prosumer.exception.InvalidSelfRegistrationRoleException;
import com.ecogrid.prosumer.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests the public auth endpoints in isolation, security filters disabled
 * (they are public routes anyway) so the focus stays on controller/DTO
 * behaviour: FR-01 registration, FR-02 login/JWT issuance, and their
 * failure paths (duplicate email, invalid password).
 */
@WebMvcTest(controllers = AuthController.class, excludeAutoConfiguration = UserDetailsServiceAutoConfiguration.class)
@AutoConfigureMockMvc(addFilters = false)
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AuthService authService;

    @Test
    void register_returns201_onSuccess() throws Exception {
        when(authService.register(any())).thenReturn(
                new ProsumerResponse(UUID.randomUUID(), "Anita Rao", "anita@ecogrid.dev", "NODE-NLR-014",
                        Role.PROSUMER, ProsumerStatus.ACTIVE, Instant.now(), Instant.now()));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Anita Rao",
                                  "email": "anita@ecogrid.dev",
                                  "password": "StrongPass!123",
                                  "gridNodeId": "NODE-NLR-014",
                                  "accountType": "PROSUMER"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("anita@ecogrid.dev"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void register_returns409_onDuplicateEmail() throws Exception {
        when(authService.register(any())).thenThrow(new DuplicateEmailException("anita@ecogrid.dev"));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Anita Rao",
                                  "email": "anita@ecogrid.dev",
                                  "password": "StrongPass!123",
                                  "gridNodeId": "NODE-NLR-014",
                                  "accountType": "PROSUMER"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("DUPLICATE_EMAIL"));
    }

    @Test
    void register_returns400_onValidationFailure() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "",
                                  "email": "not-an-email",
                                  "password": "short",
                                  "gridNodeId": "",
                                  "accountType": "PROSUMER"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
    }

    @Test
    void register_returns400_onSelfRegisteringAdminRole() throws Exception {
        when(authService.register(any())).thenThrow(new InvalidSelfRegistrationRoleException());

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Attacker",
                                  "email": "attacker@evil.com",
                                  "password": "StrongPass!123",
                                  "gridNodeId": "NODE-001",
                                  "accountType": "ADMIN"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_ROLE"));
    }

    @Test
    void register_returns400_onMalformedJson() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Incomplete JSON"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("MALFORMED_REQUEST"));
    }

    @Test
    void login_returns200_withToken_onSuccess() throws Exception {
        ProsumerResponse profile = new ProsumerResponse(UUID.randomUUID(), "Anita Rao", "anita@ecogrid.dev", "NODE-NLR-014",
                Role.PROSUMER, ProsumerStatus.ACTIVE, Instant.now(), Instant.now());
        when(authService.login(any())).thenReturn(new AuthResponse("signed.jwt.token", Instant.now().plusSeconds(3600), profile));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "email": "anita@ecogrid.dev", "password": "StrongPass!123" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("signed.jwt.token"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"));
    }

    @Test
    void login_returns401_onInvalidPassword() throws Exception {
        when(authService.login(any())).thenThrow(new InvalidCredentialsException());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "email": "anita@ecogrid.dev", "password": "wrong" }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("INVALID_CREDENTIALS"));
    }
}
