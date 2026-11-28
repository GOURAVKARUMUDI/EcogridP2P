package com.ecogrid.matching.controller;

import com.ecogrid.matching.dto.EnergyRecommendationRequest;
import com.ecogrid.matching.dto.EnergyRecommendationResponse;
import com.ecogrid.matching.dto.ExecuteRecommendationRequest;
import com.ecogrid.matching.dto.ExecuteRecommendationResponse;
import com.ecogrid.matching.security.AccessGuard;
import com.ecogrid.matching.service.EnergyRecommendationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * EcoGrid Smart Energy Optimizer endpoints (Phase 3 Innovation).
 * Follows the existing {@code /api/matching/**} routing and {@link AccessGuard}
 * authorization boundary so buyers and prosumers can plan and execute
 * multi-seller energy allocations safely.
 */
@RestController
@RequestMapping("/api/matching/recommendations")
@Tag(name = "Smart Energy Optimizer", description = "Explainable multi-seller energy purchasing recommendations and atomic execution")
public class RecommendationController {

    private final EnergyRecommendationService recommendationService;

    public RecommendationController(EnergyRecommendationService recommendationService) {
        this.recommendationService = recommendationService;
    }

    @PostMapping("/energy")
    @Operation(summary = "Generate an explainable, deterministic energy purchasing recommendation across open listings (BUYER/PROSUMER own buyerId, or ADMIN/OPERATOR)")
    public ResponseEntity<EnergyRecommendationResponse> recommend(
            @Valid @RequestBody EnergyRecommendationRequest request,
            @RequestHeader(value = "X-Auth-Role", required = false) String callerRole,
            @RequestHeader(value = "X-Auth-Prosumer-Id", required = false) String callerProsumerId) {
        AccessGuard.requireBuyerOwnerOrPlatformRole(callerRole, callerProsumerId, request.getBuyerId());
        return ResponseEntity.ok(recommendationService.recommend(request));
    }

    @PostMapping("/execute")
    @Operation(summary = "Atomically execute a recommended multi-seller allocation plan after revalidating availability, prices, and budget under locks. Send Idempotency-Key for safe retries.")
    public ResponseEntity<ExecuteRecommendationResponse> execute(
            @Valid @RequestBody ExecuteRecommendationRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestHeader(value = "X-Auth-Role", required = false) String callerRole,
            @RequestHeader(value = "X-Auth-Prosumer-Id", required = false) String callerProsumerId) {
        AccessGuard.requireBuyerOwnerOrPlatformRole(callerRole, callerProsumerId, request.getBuyerId());
        return ResponseEntity.ok(recommendationService.execute(request, idempotencyKey));
    }
}
