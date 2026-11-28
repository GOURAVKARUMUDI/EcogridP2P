package com.ecogrid.prosumer.service;

import com.ecogrid.prosumer.dto.ProsumerResponse;
import com.ecogrid.prosumer.dto.RegisterRequest;
import com.ecogrid.prosumer.dto.UpdateProsumerRequest;
import com.ecogrid.prosumer.dto.UpdateStatusRequest;
import com.ecogrid.prosumer.entity.AuditEventType;
import com.ecogrid.prosumer.entity.Prosumer;
import com.ecogrid.prosumer.entity.ProsumerStatus;
import com.ecogrid.prosumer.exception.DuplicateEmailException;
import com.ecogrid.prosumer.exception.ProsumerNotFoundException;
import com.ecogrid.prosumer.mapper.ProsumerMapper;
import com.ecogrid.prosumer.repository.ProsumerRepository;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProsumerService {

    private final ProsumerRepository prosumerRepository;
    private final ProsumerMapper prosumerMapper;
    private final PasswordEncoder passwordEncoder;
    private final AuditLogService auditLogService;

    public ProsumerService(ProsumerRepository prosumerRepository,
                            ProsumerMapper prosumerMapper,
                            PasswordEncoder passwordEncoder,
                            AuditLogService auditLogService) {
        this.prosumerRepository = prosumerRepository;
        this.prosumerMapper = prosumerMapper;
        this.passwordEncoder = passwordEncoder;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public Page<ProsumerResponse> findAll(Pageable pageable) {
        return prosumerRepository.findAll(pageable).map(prosumerMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public ProsumerResponse findById(UUID id) {
        return prosumerMapper.toResponse(getOrThrow(id));
    }

    @Transactional
    public ProsumerResponse create(RegisterRequest request) {
        return create(request, null, null, null);
    }

    @Transactional
    public ProsumerResponse create(RegisterRequest request, String actorEmail, UUID actorProsumerId, String actorRole) {
        if (prosumerRepository.existsByEmail(request.getEmail())) {
            throw new DuplicateEmailException(request.getEmail());
        }
        Prosumer prosumer = new Prosumer();
        prosumer.setName(request.getName());
        prosumer.setEmail(request.getEmail());
        prosumer.setPassword(passwordEncoder.encode(request.getPassword()));
        prosumer.setGridNodeId(request.getGridNodeId());
        prosumer.setRole(request.getAccountType());
        prosumer.setStatus(ProsumerStatus.ACTIVE);
        Prosumer saved = prosumerRepository.save(prosumer);
        String roleTag = actorRole != null ? " [actorRole=" + actorRole + "]" : "";
        auditLogService.record(AuditEventType.USER_CREATED_BY_ADMIN, actorEmail, actorProsumerId,
                "PROSUMER", String.valueOf(saved.getProsumerId()),
                "Created as " + saved.getRole() + " (" + saved.getEmail() + ")" + roleTag);
        return prosumerMapper.toResponse(saved);
    }

    @Transactional
    public ProsumerResponse update(UUID id, UpdateProsumerRequest request) {
        return update(id, request, null, null, null);
    }

    @Transactional
    public ProsumerResponse update(UUID id, UpdateProsumerRequest request, String actorEmail, UUID actorProsumerId, String actorRole) {
        Prosumer prosumer = getOrThrow(id);
        prosumer.setName(request.getName());
        prosumer.setGridNodeId(request.getGridNodeId());
        Prosumer saved = prosumerRepository.save(prosumer);
        String roleTag = actorRole != null ? " [actorRole=" + actorRole + "]" : "";
        auditLogService.record(AuditEventType.USER_UPDATED, actorEmail, actorProsumerId,
                "PROSUMER", String.valueOf(id),
                "Updated profile name=" + saved.getName() + ", gridNodeId=" + saved.getGridNodeId() + roleTag);
        return prosumerMapper.toResponse(saved);
    }

    @Transactional
    public ProsumerResponse updateStatus(UUID id, UpdateStatusRequest request) {
        return updateStatus(id, request, null, null, null);
    }

    @Transactional
    public ProsumerResponse updateStatus(UUID id, UpdateStatusRequest request, String actorEmail, UUID actorProsumerId, String actorRole) {
        Prosumer prosumer = getOrThrow(id);
        prosumer.setStatus(request.getStatus());
        Prosumer saved = prosumerRepository.save(prosumer);
        AuditEventType eventType = request.getStatus() == ProsumerStatus.ACTIVE
                ? AuditEventType.USER_ACTIVATED
                : AuditEventType.USER_DEACTIVATED;
        String roleTag = actorRole != null ? " [actorRole=" + actorRole + "]" : "";
        auditLogService.record(eventType, actorEmail, actorProsumerId,
                "PROSUMER", String.valueOf(id), "Status set to " + request.getStatus() + roleTag);
        return prosumerMapper.toResponse(saved);
    }

    @Transactional
    public void delete(UUID id) {
        delete(id, null, null, null);
    }

    @Transactional
    public void delete(UUID id, String actorEmail, UUID actorProsumerId, String actorRole) {
        Prosumer prosumer = getOrThrow(id);
        prosumerRepository.delete(prosumer);
        String roleTag = actorRole != null ? " [actorRole=" + actorRole + "]" : "";
        auditLogService.record(AuditEventType.USER_DELETED_BY_ADMIN, actorEmail, actorProsumerId,
                "PROSUMER", String.valueOf(id), "Deleted " + prosumer.getEmail() + roleTag);
    }

    private Prosumer getOrThrow(UUID id) {
        return prosumerRepository.findById(id).orElseThrow(() -> new ProsumerNotFoundException(id));
    }
}
