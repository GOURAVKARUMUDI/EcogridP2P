package com.ecogrid.prosumer.dto;

import com.ecogrid.prosumer.entity.AuditEventType;

import java.util.UUID;
import java.time.Instant;

public class AuditLogResponse {

    private UUID auditId;
    private AuditEventType eventType;
    private String actorEmail;
    private UUID actorProsumerId;
    private String targetType;
    private String targetId;
    private String details;
    private Instant createdAt;

    public AuditLogResponse() {
    }

    public AuditLogResponse(UUID auditId, AuditEventType eventType, String actorEmail, UUID actorProsumerId,
                             String targetType, String targetId, String details, Instant createdAt) {
        this.auditId = auditId;
        this.eventType = eventType;
        this.actorEmail = actorEmail;
        this.actorProsumerId = actorProsumerId;
        this.targetType = targetType;
        this.targetId = targetId;
        this.details = details;
        this.createdAt = createdAt;
    }

    public UUID getAuditId() {
        return auditId;
    }

    public AuditEventType getEventType() {
        return eventType;
    }

    public String getActorEmail() {
        return actorEmail;
    }

    public UUID getActorProsumerId() {
        return actorProsumerId;
    }

    public String getTargetType() {
        return targetType;
    }

    public String getTargetId() {
        return targetId;
    }

    public String getDetails() {
        return details;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
