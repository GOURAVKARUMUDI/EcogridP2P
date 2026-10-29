package com.ecogrid.telemetry.service;

import com.ecogrid.telemetry.dto.TelemetryRequest;
import com.ecogrid.telemetry.dto.TelemetryResponse;
import com.ecogrid.telemetry.entity.Telemetry;
import com.ecogrid.telemetry.exception.NoTelemetryFoundException;
import com.ecogrid.telemetry.repository.TelemetryRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.util.UUID;

@ExtendWith(MockitoExtension.class)
class TelemetryServiceTest {

    private static final UUID PROSUMER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID READING_ID_1 = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID READING_ID_2 = UUID.fromString("33333333-3333-3333-3333-333333333333");

    @Mock
    private TelemetryRepository telemetryRepository;

    @InjectMocks
    private TelemetryService telemetryService;

    @Test
    void submit_persistsReading_andComputesNetSurplus() {
        TelemetryRequest request = new TelemetryRequest();
        request.setProsumerId(PROSUMER_ID);
        request.setEnergyGenerated(new BigDecimal("3.500"));
        request.setEnergyConsumed(new BigDecimal("1.200"));

        Telemetry saved = new Telemetry();
        saved.setReadingId(READING_ID_1);
        saved.setProsumerId(PROSUMER_ID);
        saved.setEnergyGenerated(new BigDecimal("3.500"));
        saved.setEnergyConsumed(new BigDecimal("1.200"));
        saved.setRecordedAt(Instant.now());

        when(telemetryRepository.save(any(Telemetry.class))).thenReturn(saved);

        TelemetryResponse response = telemetryService.submit(request);

        assertThat(response.getReadingId()).isEqualTo(READING_ID_1);
        assertThat(response.getNetSurplus()).isEqualByComparingTo("2.300");
    }

    @Test
    void latest_returnsMostRecentReading() {
        Telemetry telemetry = new Telemetry();
        telemetry.setReadingId(READING_ID_2);
        telemetry.setProsumerId(PROSUMER_ID);
        telemetry.setEnergyGenerated(new BigDecimal("4.0"));
        telemetry.setEnergyConsumed(new BigDecimal("1.5"));
        telemetry.setRecordedAt(Instant.now());

        when(telemetryRepository.findFirstByProsumerIdOrderByRecordedAtDesc(PROSUMER_ID))
                .thenReturn(Optional.of(telemetry));

        TelemetryResponse response = telemetryService.latest(PROSUMER_ID);

        assertThat(response.getReadingId()).isEqualTo(READING_ID_2);
    }

    @Test
    void latest_throwsNotFound_whenNoReadingsExist() {
        UUID unknownId = UUID.randomUUID();
        when(telemetryRepository.findFirstByProsumerIdOrderByRecordedAtDesc(unknownId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> telemetryService.latest(unknownId))
                .isInstanceOf(NoTelemetryFoundException.class);
    }

    @Test
    void history_returnsPagedResults() {
        Telemetry telemetry = new Telemetry();
        telemetry.setReadingId(READING_ID_1);
        telemetry.setProsumerId(PROSUMER_ID);
        telemetry.setEnergyGenerated(BigDecimal.ONE);
        telemetry.setEnergyConsumed(BigDecimal.ZERO);
        telemetry.setRecordedAt(Instant.now());

        Pageable pageable = PageRequest.of(0, 10);
        when(telemetryRepository.findByProsumerIdOrderByRecordedAtDesc(PROSUMER_ID, pageable))
                .thenReturn(new org.springframework.data.domain.PageImpl<>(java.util.List.of(telemetry)));

        var page = telemetryService.history(PROSUMER_ID, pageable);

        assertThat(page.getContent()).hasSize(1);
    }
}
