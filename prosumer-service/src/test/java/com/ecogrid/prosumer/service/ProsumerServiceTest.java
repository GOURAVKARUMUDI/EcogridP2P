package com.ecogrid.prosumer.service;

import com.ecogrid.prosumer.dto.ProsumerResponse;
import com.ecogrid.prosumer.dto.RegisterRequest;
import com.ecogrid.prosumer.dto.UpdateProsumerRequest;
import com.ecogrid.prosumer.dto.UpdateStatusRequest;
import com.ecogrid.prosumer.entity.AuditEventType;
import com.ecogrid.prosumer.entity.Prosumer;
import com.ecogrid.prosumer.entity.ProsumerStatus;
import com.ecogrid.prosumer.entity.Role;
import com.ecogrid.prosumer.exception.DuplicateEmailException;
import com.ecogrid.prosumer.exception.ProsumerNotFoundException;
import com.ecogrid.prosumer.mapper.ProsumerMapper;
import com.ecogrid.prosumer.repository.ProsumerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProsumerServiceTest {

    @Mock
    private ProsumerRepository prosumerRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private AuditLogService auditLogService;

    private ProsumerService prosumerService;
    private UUID adminId;
    private UUID userId;

    @BeforeEach
    void setUp() {
        prosumerService = new ProsumerService(prosumerRepository, new ProsumerMapper(), passwordEncoder, auditLogService);
        adminId = UUID.randomUUID();
        userId = UUID.randomUUID();
    }

    private Prosumer sampleProsumer() {
        Prosumer p = new Prosumer();
        p.setProsumerId(userId);
        p.setName("Ravi Kumar");
        p.setEmail("ravi@ecogrid.dev");
        p.setPassword("hashed-pwd");
        p.setGridNodeId("NODE-BLR-01");
        p.setRole(Role.PROSUMER);
        p.setStatus(ProsumerStatus.ACTIVE);
        return p;
    }

    @Test
    @DisplayName("findAll returns paginated ProsumerResponse list")
    void findAll_returnsPage() {
        PageRequest pageable = PageRequest.of(0, 10);
        when(prosumerRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(sampleProsumer())));

        Page<ProsumerResponse> result = prosumerService.findAll(pageable);

        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent().get(0).getEmail()).isEqualTo("ravi@ecogrid.dev");
    }

    @Test
    @DisplayName("findById returns user when present and throws ProsumerNotFoundException when missing")
    void findById_handlesFoundAndMissing() {
        when(prosumerRepository.findById(userId)).thenReturn(Optional.of(sampleProsumer()));
        assertThat(prosumerService.findById(userId).getName()).isEqualTo("Ravi Kumar");

        UUID missing = UUID.randomUUID();
        when(prosumerRepository.findById(missing)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> prosumerService.findById(missing))
                .isInstanceOf(ProsumerNotFoundException.class);
    }

    @Test
    @DisplayName("create hashes password, saves prosumer, and records ADMIN audit attribution")
    void create_savesAndAudits() {
        RegisterRequest req = new RegisterRequest();
        req.setName("Ops Lead");
        req.setEmail("ops@ecogrid.dev");
        req.setPassword("StrongPass@123");
        req.setGridNodeId("NODE-OPS-01");
        req.setAccountType(Role.OPERATOR);

        when(prosumerRepository.existsByEmail("ops@ecogrid.dev")).thenReturn(false);
        when(passwordEncoder.encode("StrongPass@123")).thenReturn("$2a$10$encoded");
        when(prosumerRepository.save(any(Prosumer.class))).thenAnswer(inv -> {
            Prosumer p = inv.getArgument(0);
            p.setProsumerId(userId);
            return p;
        });

        ProsumerResponse created = prosumerService.create(req, "admin@ecogrid.dev", adminId, "ADMIN");

        assertThat(created.getRole()).isEqualTo(Role.OPERATOR);
        assertThat(created.getStatus()).isEqualTo(ProsumerStatus.ACTIVE);
        verify(auditLogService).record(
                eq(AuditEventType.USER_CREATED_BY_ADMIN), eq("admin@ecogrid.dev"), eq(adminId),
                eq("PROSUMER"), eq(userId.toString()), contains("[actorRole=ADMIN]"));
    }

    @Test
    @DisplayName("create throws DuplicateEmailException if email already exists")
    void create_rejectsDuplicateEmail() {
        RegisterRequest req = new RegisterRequest();
        req.setEmail("dup@ecogrid.dev");
        when(prosumerRepository.existsByEmail("dup@ecogrid.dev")).thenReturn(true);

        assertThatThrownBy(() -> prosumerService.create(req))
                .isInstanceOf(DuplicateEmailException.class);
    }

    @Test
    @DisplayName("update modifies name and gridNodeId and writes USER_UPDATED audit entry")
    void update_modifiesProfileAndAudits() {
        Prosumer existing = sampleProsumer();
        when(prosumerRepository.findById(userId)).thenReturn(Optional.of(existing));
        when(prosumerRepository.save(any(Prosumer.class))).thenAnswer(inv -> inv.getArgument(0));

        UpdateProsumerRequest req = new UpdateProsumerRequest();
        req.setName("Ravi Updated");
        req.setGridNodeId("NODE-BLR-99");

        ProsumerResponse updated = prosumerService.update(userId, req, "ravi@ecogrid.dev", userId, "PROSUMER");

        assertThat(updated.getName()).isEqualTo("Ravi Updated");
        assertThat(updated.getGridNodeId()).isEqualTo("NODE-BLR-99");
        verify(auditLogService).record(
                eq(AuditEventType.USER_UPDATED), eq("ravi@ecogrid.dev"), eq(userId),
                eq("PROSUMER"), eq(userId.toString()), contains("NODE-BLR-99"));
    }

    @Test
    @DisplayName("updateStatus toggles SUSPENDED and ACTIVE with corresponding audit event types")
    void updateStatus_recordsActivateAndDeactivateEvents() {
        Prosumer existing = sampleProsumer();
        when(prosumerRepository.findById(userId)).thenReturn(Optional.of(existing));
        when(prosumerRepository.save(any(Prosumer.class))).thenAnswer(inv -> inv.getArgument(0));

        UpdateStatusRequest suspend = new UpdateStatusRequest();
        suspend.setStatus(ProsumerStatus.SUSPENDED);
        assertThat(prosumerService.updateStatus(userId, suspend, "admin@ecogrid.dev", adminId, "ADMIN").getStatus())
                .isEqualTo(ProsumerStatus.SUSPENDED);
        verify(auditLogService).record(
                eq(AuditEventType.USER_DEACTIVATED), eq("admin@ecogrid.dev"), eq(adminId),
                eq("PROSUMER"), eq(userId.toString()), contains("SUSPENDED"));

        UpdateStatusRequest activate = new UpdateStatusRequest();
        activate.setStatus(ProsumerStatus.ACTIVE);
        assertThat(prosumerService.updateStatus(userId, activate, "admin@ecogrid.dev", adminId, "ADMIN").getStatus())
                .isEqualTo(ProsumerStatus.ACTIVE);
        verify(auditLogService).record(
                eq(AuditEventType.USER_ACTIVATED), eq("admin@ecogrid.dev"), eq(adminId),
                eq("PROSUMER"), eq(userId.toString()), contains("ACTIVE"));
    }

    @Test
    @DisplayName("delete removes prosumer and writes USER_DELETED_BY_ADMIN audit log")
    void delete_removesEntityAndAudits() {
        Prosumer existing = sampleProsumer();
        when(prosumerRepository.findById(userId)).thenReturn(Optional.of(existing));

        prosumerService.delete(userId, "admin@ecogrid.dev", adminId, "ADMIN");

        verify(prosumerRepository).delete(existing);
        verify(auditLogService).record(
                eq(AuditEventType.USER_DELETED_BY_ADMIN), eq("admin@ecogrid.dev"), eq(adminId),
                eq("PROSUMER"), eq(userId.toString()), contains("ravi@ecogrid.dev"));
    }
}
