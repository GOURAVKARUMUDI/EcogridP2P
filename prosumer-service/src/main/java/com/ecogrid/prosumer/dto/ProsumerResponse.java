package com.ecogrid.prosumer.dto;

import com.ecogrid.prosumer.entity.ProsumerStatus;
import com.ecogrid.prosumer.entity.Role;

import java.util.UUID;
import java.time.Instant;

public class ProsumerResponse {

    private UUID prosumerId;
    private String name;
    private String email;
    private String gridNodeId;
    private Role role;
    private ProsumerStatus status;
    private Instant createdAt;
    private Instant updatedAt;

    public ProsumerResponse() {
    }

    public ProsumerResponse(UUID prosumerId, String name, String email, String gridNodeId,
                             Role role, ProsumerStatus status, Instant createdAt, Instant updatedAt) {
        this.prosumerId = prosumerId;
        this.name = name;
        this.email = email;
        this.gridNodeId = gridNodeId;
        this.role = role;
        this.status = status;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public UUID getProsumerId() {
        return prosumerId;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getGridNodeId() {
        return gridNodeId;
    }

    public Role getRole() {
        return role;
    }

    public ProsumerStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
