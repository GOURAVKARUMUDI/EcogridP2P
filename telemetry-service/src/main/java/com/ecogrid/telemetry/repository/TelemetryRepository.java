package com.ecogrid.telemetry.repository;

import com.ecogrid.telemetry.entity.Telemetry;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;
import java.util.Optional;

public interface TelemetryRepository extends JpaRepository<Telemetry, UUID> {

    Page<Telemetry> findByProsumerIdOrderByRecordedAtDesc(UUID prosumerId, Pageable pageable);

    Optional<Telemetry> findFirstByProsumerIdOrderByRecordedAtDesc(UUID prosumerId);
}
