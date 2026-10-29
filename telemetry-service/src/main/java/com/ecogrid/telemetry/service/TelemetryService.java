package com.ecogrid.telemetry.service;

import com.ecogrid.telemetry.dto.TelemetryRequest;
import com.ecogrid.telemetry.dto.TelemetryResponse;
import com.ecogrid.telemetry.entity.Telemetry;
import com.ecogrid.telemetry.exception.NoTelemetryFoundException;
import com.ecogrid.telemetry.repository.TelemetryRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

import java.util.UUID;

@Service
public class TelemetryService {

    private final TelemetryRepository telemetryRepository;

    public TelemetryService(TelemetryRepository telemetryRepository) {
        this.telemetryRepository = telemetryRepository;
    }

    @Transactional
    public TelemetryResponse submit(TelemetryRequest request) {
        Telemetry telemetry = new Telemetry();
        telemetry.setProsumerId(request.getProsumerId());
        telemetry.setEnergyGenerated(request.getEnergyGenerated());
        telemetry.setEnergyConsumed(request.getEnergyConsumed());
        telemetry.setRecordedAt(Instant.now());

        Telemetry saved = telemetryRepository.save(telemetry);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public Page<TelemetryResponse> history(UUID prosumerId, Pageable pageable) {
        return telemetryRepository.findByProsumerIdOrderByRecordedAtDesc(prosumerId, pageable)
                .map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public TelemetryResponse latest(UUID prosumerId) {
        return telemetryRepository.findFirstByProsumerIdOrderByRecordedAtDesc(prosumerId)
                .map(this::toResponse)
                .orElseThrow(() -> new NoTelemetryFoundException(prosumerId));
    }

    /** Platform-wide feed for ADMIN/OPERATOR dashboards — grid-node status derivation, service overview widgets. */
    @Transactional(readOnly = true)
    public Page<TelemetryResponse> allReadings(Pageable pageable) {
        return telemetryRepository.findAll(pageable).map(this::toResponse);
    }

    private TelemetryResponse toResponse(Telemetry telemetry) {
        return new TelemetryResponse(
                telemetry.getReadingId(),
                telemetry.getProsumerId(),
                telemetry.getEnergyGenerated(),
                telemetry.getEnergyConsumed(),
                telemetry.getRecordedAt());
    }
}
