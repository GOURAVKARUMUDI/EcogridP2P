package com.ecogrid.prosumer.service;

import com.ecogrid.prosumer.dto.AuditLogResponse;
import com.ecogrid.prosumer.entity.AuditEventType;
import com.ecogrid.prosumer.entity.AuditLog;
import com.ecogrid.prosumer.repository.AuditLogRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Writes audit entries in their own transaction ({@code REQUIRES_NEW}) so a
 * failed login attempt — which rolls back everything else in its request —
 * still leaves a durable record of the failure.
 */
import java.util.UUID;

@Service
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;

    public AuditLogService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(AuditEventType eventType, String actorEmail, UUID actorProsumerId,
                        String targetType, String targetId, String details) {
        AuditLog log = new AuditLog();
        log.setEventType(eventType);
        log.setActorEmail(actorEmail);
        log.setActorProsumerId(actorProsumerId);
        log.setTargetType(targetType);
        log.setTargetId(targetId);
        log.setDetails(details);
        auditLogRepository.save(log);
    }

    @Transactional(readOnly = true)
    public Page<AuditLogResponse> findAll(Pageable pageable) {
        return auditLogRepository.findAllByOrderByCreatedAtDesc(pageable).map(this::toResponse);
    }

    private AuditLogResponse toResponse(AuditLog log) {
        return new AuditLogResponse(log.getAuditId(), log.getEventType(), log.getActorEmail(),
                log.getActorProsumerId(), log.getTargetType(), log.getTargetId(), log.getDetails(), log.getCreatedAt());
    }
}
