package com.ecogrid.settlement.controller;

import com.ecogrid.settlement.dto.PageResponse;
import com.ecogrid.settlement.dto.SettlementRequest;
import com.ecogrid.settlement.dto.SettlementResponse;
import com.ecogrid.settlement.dto.VerifyResponse;
import com.ecogrid.settlement.entity.SettlementStatus;
import com.ecogrid.settlement.security.AccessGuard;
import com.ecogrid.settlement.security.ForbiddenException;
import com.ecogrid.settlement.service.SettlementService;
import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.UUID;

/**
 * Trade settlement and micro-ledger verification (FR-08).
 */
@RestController
@RequestMapping("/api/settlement")
@Tag(name = "Settlement", description = "Trade settlement and cryptographic transaction verification")
public class SettlementController {

    private final SettlementService settlementService;
    private final String internalToken;

    public SettlementController(SettlementService settlementService,
                                @Value("${ecogrid.internal.token:}") String internalToken) {
        this.settlementService = settlementService;
        this.internalToken = internalToken;
    }

    @PostMapping
    @Operation(summary = "Settle a trade: server computes amount = kWh x price, debits the buyer's simulated wallet, credits the seller, stores a SHA-256 hash (a party to the trade, or ADMIN/OPERATOR)")
    public ResponseEntity<SettlementResponse> settle(
            @Valid @RequestBody SettlementRequest request,
            @RequestHeader(value = "X-Auth-Role", required = false) String callerRole,
            @RequestHeader(value = "X-Auth-Prosumer-Id", required = false) UUID callerProsumerId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(settlementService.settle(request, callerRole, callerProsumerId));
    }

    @GetMapping
    @Operation(summary = "Platform-wide settlement ledger, paginated, newest first, optional status filter (ADMIN/OPERATOR only)")
    public ResponseEntity<PageResponse<SettlementResponse>> findAll(
            @PageableDefault(size = 50, sort = "completedAt", direction = Sort.Direction.DESC) Pageable pageable,
            @RequestParam(required = false) SettlementStatus status,
            @RequestHeader(value = "X-Auth-Role", required = false) String callerRole) {
        AccessGuard.requirePlatformRole(callerRole);
        return ResponseEntity.ok(PageResponse.from(settlementService.findAll(pageable, status)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a settlement by id (a party to the trade, or ADMIN/OPERATOR)")
    public ResponseEntity<SettlementResponse> findById(
            @PathVariable UUID id,
            @RequestHeader(value = "X-Auth-Role", required = false) String callerRole,
            @RequestHeader(value = "X-Auth-Prosumer-Id", required = false) UUID callerProsumerId) {
        return ResponseEntity.ok(settlementService.findById(id, callerRole, callerProsumerId));
    }

    @GetMapping("/trade/{tradeId}")
    @Operation(summary = "Get the settlement for a given trade (a party to the trade, or ADMIN/OPERATOR)")
    public ResponseEntity<SettlementResponse> findByTradeId(
            @PathVariable UUID tradeId,
            @RequestHeader(value = "X-Auth-Role", required = false) String callerRole,
            @RequestHeader(value = "X-Auth-Prosumer-Id", required = false) UUID callerProsumerId) {
        return ResponseEntity.ok(settlementService.findByTradeId(tradeId, callerRole, callerProsumerId));
    }

    @GetMapping("/{id}/verify")
    @Operation(summary = "Recompute the SHA-256 hash and confirm the settlement record hasn't been altered")
    public ResponseEntity<VerifyResponse> verify(
            @PathVariable UUID id,
            @RequestHeader(value = "X-Auth-Role", required = false) String callerRole,
            @RequestHeader(value = "X-Auth-Prosumer-Id", required = false) UUID callerProsumerId) {
        return ResponseEntity.ok(settlementService.verify(id, callerRole, callerProsumerId));
    }

    @PatchMapping("/{id}/retry")
    @Operation(summary = "Retry a non-SETTLED settlement (ADMIN/OPERATOR only)")
    public ResponseEntity<SettlementResponse> retry(
            @PathVariable UUID id,
            @RequestHeader(value = "X-Auth-Role", required = false) String callerRole) {
        AccessGuard.requirePlatformRole(callerRole);
        return ResponseEntity.ok(settlementService.retry(id));
    }

    @Hidden
    @GetMapping("/internal/trade/{tradeId}/status")
    public ResponseEntity<SettlementResponse> internalStatusByTradeId(
            @PathVariable UUID tradeId,
            @RequestHeader(value = "X-Internal-Token", required = false) String presentedToken) {
        if (internalToken == null || internalToken.isEmpty() || presentedToken == null
                || !MessageDigest.isEqual(
                        internalToken.getBytes(StandardCharsets.UTF_8),
                        presentedToken.getBytes(StandardCharsets.UTF_8))) {
            throw new ForbiddenException("Internal endpoint requires a valid service-to-service token");
        }
        return ResponseEntity.ok(settlementService.findInternalByTradeId(tradeId));
    }
}
