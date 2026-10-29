package com.ecogrid.prosumer.mapper;

import com.ecogrid.prosumer.dto.ProsumerResponse;
import com.ecogrid.prosumer.entity.Prosumer;
import org.springframework.stereotype.Component;

/** Hand-written entity/DTO mapper — deliberately explicit rather than a codegen mapper, for a small, viva-readable footprint. */
@Component
public class ProsumerMapper {

    public ProsumerResponse toResponse(Prosumer prosumer) {
        return new ProsumerResponse(
                prosumer.getProsumerId(),
                prosumer.getName(),
                prosumer.getEmail(),
                prosumer.getGridNodeId(),
                prosumer.getRole(),
                prosumer.getStatus(),
                prosumer.getCreatedAt(),
                prosumer.getUpdatedAt()
        );
    }
}
