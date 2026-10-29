package com.ecogrid.matching.controller;

import com.ecogrid.matching.dto.*;
import com.ecogrid.matching.entity.TradeStatus;
import com.ecogrid.matching.security.AccessGuard;
import com.ecogrid.matching.service.ListingService;
import com.ecogrid.matching.service.MatchingEngine;
import com.ecogrid.matching.service.TradeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * The energy marketplace: listings (FR-05), order matching (FR-06), and the
 * resulting trade lifecycle (FR-07). Ownership/role enforcement below is the
 * real authorization boundary (see docs/role-based-access.md) — the frontend
 * hiding a "Sell" button from a BUYER is a UX nicety, not security.
 */
import java.util.UUID;

@RestController
@RequestMapping("/api/matching")
@Tag(name = "Matching", description = "Energy listings, order matching, and trade lifecycle")
public class MatchingController {

    private final ListingService listingService;
    private final MatchingEngine matchingEngine;
    private final TradeService tradeService;
    private final String internalToken;

    public MatchingController(ListingService listingService, MatchingEngine matchingEngine, TradeService tradeService,
                               @Value("${ecogrid.internal.token}") String internalToken) {
        this.listingService = listingService;
        this.matchingEngine = matchingEngine;
        this.tradeService = tradeService;
        this.internalToken = internalToken;
    }

    @PostMapping("/list")
    @Operation(summary = "Publish a sell listing for surplus energy (PROSUMER, own sellerId, or ADMIN)")
    public ResponseEntity<ListingResponse> createListing(
            @Valid @RequestBody CreateListingRequest request,
            @RequestHeader(value = "X-Auth-Role", required = false) String callerRole,
            @RequestHeader(value = "X-Auth-Prosumer-Id", required = false) String callerProsumerId) {
        AccessGuard.requireSellerOwnerOrPlatformRole(callerRole, callerProsumerId, request.getSellerId());
        return ResponseEntity.status(HttpStatus.CREATED).body(listingService.create(request));
    }

    @GetMapping("/listings")
    @Operation(summary = "Browse active energy listings, cheapest first")
    public ResponseEntity<List<ListingResponse>> listings() {
        return ResponseEntity.ok(listingService.activeListings());
    }

    @PostMapping("/match")
    @Operation(summary = "Submit a buy order and run the price/quantity clearing algorithm (BUYER/PROSUMER, own buyerId, or ADMIN)")
    public ResponseEntity<TradeResponse> match(
            @Valid @RequestBody MatchRequest request,
            @RequestHeader(value = "X-Auth-Role", required = false) String callerRole,
            @RequestHeader(value = "X-Auth-Prosumer-Id", required = false) String callerProsumerId) {
        AccessGuard.requireBuyerOwnerOrPlatformRole(callerRole, callerProsumerId, request.getBuyerId());
        return ResponseEntity.ok(matchingEngine.match(request));
    }

    @GetMapping("/trades")
    @Operation(summary = "List trades, optionally filtered by status and/or restricted to the caller's own trades")
    public ResponseEntity<List<TradeResponse>> trades(
            @RequestParam(required = false) TradeStatus status,
            @RequestParam(required = false, defaultValue = "false") boolean mine,
            @RequestHeader(value = "X-Auth-Prosumer-Id", required = false) UUID callerProsumerId) {
        UUID ownerFilter = mine ? callerProsumerId : null;
        return ResponseEntity.ok(tradeService.findAll(status, ownerFilter));
    }

    @GetMapping("/trades/{id}")
    @Operation(summary = "Get a trade by id")
    public ResponseEntity<TradeResponse> tradeById(@PathVariable UUID id) {
        return ResponseEntity.ok(tradeService.findById(id));
    }

    @PatchMapping("/trades/{id}/status")
    @Operation(summary = "Advance a trade's lifecycle status (a party to the trade, ADMIN, OPERATOR, or an authenticated internal service call)")
    public ResponseEntity<TradeResponse> updateStatus(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateTradeStatusRequest request,
            @RequestHeader(value = "X-Auth-Role", required = false) String callerRole,
            @RequestHeader(value = "X-Auth-Prosumer-Id", required = false) String callerProsumerId,
            @RequestHeader(value = "X-Internal-Token", required = false) String internalCallerToken) {
        boolean isTrustedInternalCall = internalToken != null && internalToken.equals(internalCallerToken);
        if (!isTrustedInternalCall) {
            TradeResponse current = tradeService.findById(id);
            AccessGuard.requireTradePartyOrPlatformRole(callerRole, callerProsumerId, current.getSellerId(), current.getBuyerId());
        }
        return ResponseEntity.ok(tradeService.updateStatus(id, request.getTradeStatus()));
    }
}
