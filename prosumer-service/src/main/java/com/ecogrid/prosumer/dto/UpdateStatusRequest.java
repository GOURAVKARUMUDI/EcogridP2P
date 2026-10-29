package com.ecogrid.prosumer.dto;

import com.ecogrid.prosumer.entity.ProsumerStatus;
import jakarta.validation.constraints.NotNull;

/** ADMIN-only: activate/suspend/deactivate a prosumer account. */
public class UpdateStatusRequest {

    @NotNull(message = "status is required")
    private ProsumerStatus status;

    public ProsumerStatus getStatus() {
        return status;
    }

    public void setStatus(ProsumerStatus status) {
        this.status = status;
    }
}
