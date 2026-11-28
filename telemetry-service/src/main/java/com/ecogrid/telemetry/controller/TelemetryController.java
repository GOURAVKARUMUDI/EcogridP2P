package com.ecogrid.telemetry.controller;

import com.ecogrid.telemetry.dto.PageResponse;
import com.ecogrid.telemetry.dto.TelemetryRequest;
import com.ecogrid.telemetry.dto.TelemetryResponse;
import com.ecogrid.telemetry.security.AccessGuard;
import com.ecogrid.telemetry.service.TelemetryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Meter telemetry ingestion and retrieval (FR-04). Reached only through the
 * API Gateway, which has already verified the caller's JWT before this
 * request arrives — see docs/security.md for the trust boundary rationale.
 * Ownership/role enforcement below is real authorization, not UI hiding:
 * a BUYER or PROSUMER may only see their own readings; ADMIN/OPERATOR have
 * platform-wide visibility for the Admin Console and Operator control room.
 */
import java.util.UUID;

@RestController
@RequestMapping("/api/telemetry")
@Tag(name = "Telemetry", description = "Minute-level meter readings: generation, consumption, history")
public class TelemetryController {

    private final TelemetryService telemetryService;

    public TelemetryController(TelemetryService telemetryService) {
        this.telemetryService = telemetryService;
    }

    @PostMapping
    @Operation(summary = "Submit a meter reading (own prosumerId, or ADMIN/OPERATOR on behalf of any node)")
    public ResponseEntity<TelemetryResponse> submit(
            @Valid @RequestBody TelemetryRequest request,
            @RequestHeader(value = "X-Auth-Role", required = false) String callerRole,
            @RequestHeader(value = "X-Auth-Prosumer-Id", required = false) String callerProsumerId) {
        AccessGuard.requireOwnerOrPlatformRole(callerRole, callerProsumerId, request.getProsumerId());
        return ResponseEntity.status(HttpStatus.CREATED).body(telemetryService.submit(request));
    }

    @GetMapping("/{prosumerId}")
    @Operation(summary = "Get telemetry history for a prosumer (paginated, newest first — owner, ADMIN, or OPERATOR)")
    public ResponseEntity<PageResponse<TelemetryResponse>> history(
            @PathVariable UUID prosumerId,
            @PageableDefault(size = 50, sort = "recordedAt", direction = Sort.Direction.DESC) Pageable pageable,
            @RequestHeader(value = "X-Auth-Role", required = false) String callerRole,
            @RequestHeader(value = "X-Auth-Prosumer-Id", required = false) String callerProsumerId) {
        AccessGuard.requireOwnerOrPlatformRole(callerRole, callerProsumerId, prosumerId);
        return ResponseEntity.ok(PageResponse.from(telemetryService.history(prosumerId, pageable)));
    }

    @GetMapping("/{prosumerId}/latest")
    @Operation(summary = "Get the most recent meter reading for a prosumer (owner, ADMIN, or OPERATOR)")
    public ResponseEntity<TelemetryResponse> latest(
            @PathVariable UUID prosumerId,
            @RequestHeader(value = "X-Auth-Role", required = false) String callerRole,
            @RequestHeader(value = "X-Auth-Prosumer-Id", required = false) String callerProsumerId) {
        AccessGuard.requireOwnerOrPlatformRole(callerRole, callerProsumerId, prosumerId);
        return ResponseEntity.ok(telemetryService.latest(prosumerId));
    }

    @GetMapping
    @Operation(summary = "Platform-wide telemetry feed, paginated, newest first (ADMIN/OPERATOR only)")
    public ResponseEntity<PageResponse<TelemetryResponse>> allReadings(
            @PageableDefault(size = 100, sort = "recordedAt", direction = Sort.Direction.DESC) Pageable pageable,
            @RequestHeader(value = "X-Auth-Role", required = false) String callerRole) {
        AccessGuard.requirePlatformRole(callerRole);
        return ResponseEntity.ok(PageResponse.from(telemetryService.allReadings(pageable)));
    }
}
