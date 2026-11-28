package com.ecogrid.prosumer.controller;

import com.ecogrid.prosumer.dto.AuditLogResponse;
import com.ecogrid.prosumer.dto.ProsumerResponse;
import com.ecogrid.prosumer.entity.AuditEventType;
import com.ecogrid.prosumer.entity.ProsumerStatus;
import com.ecogrid.prosumer.entity.Role;
import com.ecogrid.prosumer.security.AuthenticatedPrincipal;
import com.ecogrid.prosumer.service.AuditLogService;
import com.ecogrid.prosumer.service.ProsumerService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

/**
 * Verifies gateway-independent (defense-in-depth) authorization behaviour —
 * FR-03 / FR-09 and the platform's RBAC model (docs/role-based-access.md):
 * an anonymous caller is rejected outright; the resource owner can update
 * their own profile; a non-owner without a privileged role is forbidden;
 * and ADMIN-only surfaces (user directory, account status, audit log) 401 the
 * unauthenticated, 403 the wrong role, and 200 for ADMIN.
 */
@WebMvcTest(controllers = ProsumerController.class, excludeAutoConfiguration = UserDetailsServiceAutoConfiguration.class)
@AutoConfigureMockMvc
class ProsumerControllerTest {

    private static final UUID USER_1_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID USER_2_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID USER_3_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");
    private static final UUID USER_4_ID = UUID.fromString("44444444-4444-4444-4444-444444444444");

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ProsumerService prosumerService;

    @MockBean
    private AuditLogService auditLogService;

    private static UsernamePasswordAuthenticationToken authAs(String email, UUID id, String role) {
        var principal = new AuthenticatedPrincipal(email, id, role, List.of(new SimpleGrantedAuthority("ROLE_" + role)));
        return new UsernamePasswordAuthenticationToken(principal, null, principal.authorities());
    }

    @Test
    @WithAnonymousUser
    void getById_isRejected_withoutAuthentication() throws Exception {
        mockMvc.perform(get("/api/prosumers/" + USER_1_ID))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void update_succeeds_forOwner() throws Exception {
        when(prosumerService.update(eq(USER_1_ID), any(), eq("prosumer@example.com"), eq(USER_1_ID), eq("PROSUMER"))).thenReturn(
                new ProsumerResponse(USER_1_ID, "Anita Rao Updated", "prosumer@example.com", "NODE-NLR-014",
                        Role.PROSUMER, ProsumerStatus.ACTIVE, Instant.now(), Instant.now()));

        mockMvc.perform(put("/api/prosumers/" + USER_1_ID)
                        .with(SecurityMockMvcRequestPostProcessors.authentication(authAs("prosumer@example.com", USER_1_ID, "PROSUMER")))
                        .with(SecurityMockMvcRequestPostProcessors.csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "Anita Rao Updated", "gridNodeId": "NODE-NLR-014" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Anita Rao Updated"));
    }

    @Test
    void update_isForbidden_forNonOwnerNonAdmin() throws Exception {
        mockMvc.perform(put("/api/prosumers/" + USER_1_ID)
                        .with(SecurityMockMvcRequestPostProcessors.authentication(authAs("buyer@example.com", USER_2_ID, "BUYER")))
                        .with(SecurityMockMvcRequestPostProcessors.csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "Hacked Name", "gridNodeId": "NODE-NLR-014" }
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void findAll_succeeds_forAdmin() throws Exception {
        when(prosumerService.findAll(any())).thenReturn(new PageImpl<>(List.of()));

        mockMvc.perform(get("/api/prosumers")
                        .with(SecurityMockMvcRequestPostProcessors.authentication(authAs("admin@example.com", USER_1_ID, "ADMIN"))))
                .andExpect(status().isOk());
    }

    @Test
    void findAll_succeeds_forOperator() throws Exception {
        when(prosumerService.findAll(any())).thenReturn(new PageImpl<>(List.of()));

        mockMvc.perform(get("/api/prosumers")
                        .with(SecurityMockMvcRequestPostProcessors.authentication(authAs("operator@example.com", USER_4_ID, "OPERATOR"))))
                .andExpect(status().isOk());
    }

    @Test
    void findAll_isForbidden_forProsumer() throws Exception {
        mockMvc.perform(get("/api/prosumers")
                        .with(SecurityMockMvcRequestPostProcessors.authentication(authAs("prosumer@example.com", USER_1_ID, "PROSUMER"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void findAll_isForbidden_forBuyer() throws Exception {
        mockMvc.perform(get("/api/prosumers")
                        .with(SecurityMockMvcRequestPostProcessors.authentication(authAs("buyer@example.com", USER_3_ID, "BUYER"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void findAll_isRejected_withoutAuthentication() throws Exception {
        mockMvc.perform(get("/api/prosumers"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void updateStatus_succeeds_forAdmin() throws Exception {
        when(prosumerService.updateStatus(eq(USER_3_ID), any(), eq("admin@example.com"), eq(USER_1_ID), eq("ADMIN"))).thenReturn(
                new ProsumerResponse(USER_3_ID, "Meera Iyer", "buyer@example.com", "NODE-NLR-007",
                        Role.BUYER, ProsumerStatus.DEACTIVATED, Instant.now(), Instant.now()));

        mockMvc.perform(patch("/api/prosumers/" + USER_3_ID + "/status")
                        .with(SecurityMockMvcRequestPostProcessors.authentication(authAs("admin@example.com", USER_1_ID, "ADMIN")))
                        .with(SecurityMockMvcRequestPostProcessors.csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "status": "DEACTIVATED" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DEACTIVATED"));
    }

    @Test
    void updateStatus_isForbidden_forNonAdmin() throws Exception {
        mockMvc.perform(patch("/api/prosumers/" + USER_3_ID + "/status")
                        .with(SecurityMockMvcRequestPostProcessors.authentication(authAs("operator@example.com", USER_4_ID, "OPERATOR")))
                        .with(SecurityMockMvcRequestPostProcessors.csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "status": "DEACTIVATED" }
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void auditLogs_succeeds_forAdmin() throws Exception {
        Page<AuditLogResponse> page = new PageImpl<>(List.of(
                new AuditLogResponse(UUID.randomUUID(), AuditEventType.LOGIN_SUCCESS, "admin@example.com", USER_1_ID,
                        "PROSUMER", "99", "Role ADMIN", Instant.now())));
        when(auditLogService.findAll(any())).thenReturn(page);

        mockMvc.perform(get("/api/prosumers/admin/audit-logs")
                        .with(SecurityMockMvcRequestPostProcessors.authentication(authAs("admin@example.com", USER_1_ID, "ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].eventType").value("LOGIN_SUCCESS"));
    }

    @Test
    void auditLogs_isForbidden_forNonAdmin() throws Exception {
        mockMvc.perform(get("/api/prosumers/admin/audit-logs")
                        .with(SecurityMockMvcRequestPostProcessors.authentication(authAs("operator@example.com", USER_2_ID, "OPERATOR"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void update_returns400_onMalformedJson() throws Exception {
        mockMvc.perform(put("/api/prosumers/" + USER_1_ID)
                        .with(SecurityMockMvcRequestPostProcessors.authentication(authAs("prosumer@example.com", USER_1_ID, "PROSUMER")))
                        .with(SecurityMockMvcRequestPostProcessors.csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bad_json\":"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("MALFORMED_REQUEST"));
    }
}
