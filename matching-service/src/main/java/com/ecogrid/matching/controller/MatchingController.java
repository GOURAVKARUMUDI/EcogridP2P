package com.ecogrid.matching.controller;

import com.ecogrid.matching.dto.*;
import com.ecogrid.matching.entity.TradeStatus;
import com.ecogrid.matching.security.AccessGuard;
import com.ecogrid.matching.security.ForbiddenException;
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

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.UUID;

/**
 * The energy marketplace: listings (FR-05), order matching (FR-06), and the
 * resulting trade lifecycle (FR-07). Identity headers here are set by
 * {@link com.ecogrid.matching.security.JwtAuthorizationFilter} from a verified
 * JWT, never taken from the client. Ownership/role checks below are the real
 * authorization boundary; hiding a button in the UI is not security.
 */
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

    // ---------------------------------------------------------------- listings

    @PostMapping("/list")
    @Operation(summary = "Publish a sell listing for surplus energy (PROSUMER, own sellerId, or ADMIN/OPERATOR)")
    public ResponseEntity<ListingResponse> createListing(
            @Valid @RequestBody CreateListingRequest request,
            @RequestHeader(value = "X-Auth-Role", required = false) String callerRole,
            @RequestHeader(value = "X-Auth-Prosumer-Id", required = false) String callerProsumerId) {
        AccessGuard.requireSellerOwnerOrPlatformRole(callerRole, callerProsumerId, request.getSellerId());
        return ResponseEntity.status(HttpStatus.CREATED).body(listingService.create(request));
    }

    @GetMapping("/listings")
    @Operation(summary = "Browse open listings (ACTIVE and PARTIALLY_FILLED), cheapest first; optional price range. "
            + "With sellerId, returns that seller's listings in every status (own sellerId, or ADMIN/OPERATOR).")
    public ResponseEntity<List<ListingResponse>> listings(
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) UUID sellerId,
            @RequestHeader(value = "X-Auth-Role", required = false) String callerRole,
            @RequestHeader(value = "X-Auth-Prosumer-Id", required = false) String callerProsumerId) {
        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            throw new IllegalArgumentException("minPrice must not be greater than maxPrice");
        }
        if (sellerId != null) {
            AccessGuard.requireSelfOrPlatformRole(callerRole, callerProsumerId, sellerId);
            return ResponseEntity.ok(listingService.sellerListings(sellerId));
        }
        return ResponseEntity.ok(listingService.openListings(minPrice, maxPrice));
    }

    @GetMapping("/listings/{id}")
    @Operation(summary = "Get one listing by id")
    public ResponseEntity<ListingResponse> listingById(@PathVariable UUID id) {
        return ResponseEntity.ok(listingService.findById(id));
    }

    @PutMapping("/listings/{id}")
    @Operation(summary = "Change an open listing's price (the owning PROSUMER, or ADMIN/OPERATOR). Matched trades keep their price.")
    public ResponseEntity<ListingResponse> updateListing(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateListingRequest request,
            @RequestHeader(value = "X-Auth-Role", required = false) String callerRole,
            @RequestHeader(value = "X-Auth-Prosumer-Id", required = false) String callerProsumerId) {
        ListingResponse current = listingService.findById(id);
        AccessGuard.requireSellerOwnerOrPlatformRole(callerRole, callerProsumerId, current.getSellerId());
        return ResponseEntity.ok(listingService.updatePrice(id, request));
    }

    @DeleteMapping("/listings/{id}")
    @Operation(summary = "Withdraw an open listing (soft delete to CANCELLED; the owning PROSUMER, or ADMIN/OPERATOR)")
    public ResponseEntity<Void> cancelListing(
            @PathVariable UUID id,
            @RequestHeader(value = "X-Auth-Role", required = false) String callerRole,
            @RequestHeader(value = "X-Auth-Prosumer-Id", required = false) String callerProsumerId) {
        ListingResponse current = listingService.findById(id);
        AccessGuard.requireSellerOwnerOrPlatformRole(callerRole, callerProsumerId, current.getSellerId());
        listingService.cancel(id);
        return ResponseEntity.noContent().build();
    }

    // ------------------------------------------------------------------ orders

    @PostMapping("/match")
    @Operation(summary = "Submit a buy order and run the price/quantity clearing algorithm (BUYER/PROSUMER, own buyerId, or ADMIN/OPERATOR). "
            + "Send an Idempotency-Key header to make retries safe.")
    public ResponseEntity<TradeResponse> match(
            @Valid @RequestBody MatchRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestHeader(value = "X-Auth-Role", required = false) String callerRole,
            @RequestHeader(value = "X-Auth-Prosumer-Id", required = false) String callerProsumerId) {
        AccessGuard.requireBuyerOwnerOrPlatformRole(callerRole, callerProsumerId, request.getBuyerId());
        if (idempotencyKey != null && idempotencyKey.length() > 80) {
            throw new IllegalArgumentException("Idempotency-Key must be at most 80 characters");
        }
        return ResponseEntity.ok(matchingEngine.match(request, idempotencyKey));
    }

    // ------------------------------------------------------------------ trades

    @GetMapping("/trades")
    @Operation(summary = "List trades, optionally by status. mine=true returns the caller's own trades; "
            + "the platform-wide list is ADMIN/OPERATOR only.")
    public ResponseEntity<List<TradeResponse>> trades(
            @RequestParam(required = false) TradeStatus status,
            @RequestParam(required = false, defaultValue = "false") boolean mine,
            @RequestHeader(value = "X-Auth-Role", required = false) String callerRole,
            @RequestHeader(value = "X-Auth-Prosumer-Id", required = false) UUID callerProsumerId) {
        if (mine) {
            if (callerProsumerId == null) {
                throw new ForbiddenException("mine=true requires an authenticated user");
            }
            return ResponseEntity.ok(tradeService.findAll(status, callerProsumerId));
        }
        AccessGuard.requirePlatformRole(callerRole);
        return ResponseEntity.ok(tradeService.findAll(status, null));
    }

    @GetMapping("/trades/{id}")
    @Operation(summary = "Get a trade by id (a party to the trade, ADMIN/OPERATOR, or an internal service call)")
    public ResponseEntity<TradeResponse> tradeById(
            @PathVariable UUID id,
            @RequestHeader(value = "X-Auth-Role", required = false) String callerRole,
            @RequestHeader(value = "X-Auth-Prosumer-Id", required = false) String callerProsumerId,
            @RequestHeader(value = "X-Internal-Token", required = false) String internalCallerToken) {
        TradeResponse trade = tradeService.findById(id);
        if (!isTrustedInternalCall(internalCallerToken)) {
            AccessGuard.requireTradePartyOrPlatformRole(callerRole, callerProsumerId, trade.getSellerId(), trade.getBuyerId(),
                    "Only a party to this trade, or ADMIN/OPERATOR, may view it");
        }
        return ResponseEntity.ok(trade);
    }

    @PatchMapping("/trades/{id}/status")
    @Operation(summary = "Advance a trade's lifecycle status (a party to the trade, ADMIN or OPERATOR; SETTLED is reserved for the Settlement service). "
            + "Cancelling returns the reserved kWh to the listing.")
    public ResponseEntity<TradeResponse> updateStatus(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateTradeStatusRequest request,
            @RequestHeader(value = "X-Auth-Role", required = false) String callerRole,
            @RequestHeader(value = "X-Auth-Prosumer-Id", required = false) String callerProsumerId,
            @RequestHeader(value = "X-Internal-Token", required = false) String internalCallerToken) {
        if (!isTrustedInternalCall(internalCallerToken)) {
            if (request.getTradeStatus() == TradeStatus.SETTLED || request.getTradeStatus() == TradeStatus.SETTLING) {
                throw new ForbiddenException("Only the Settlement service may mark a trade SETTLING or SETTLED; use POST /api/settlement");
            }
            TradeResponse current = tradeService.findById(id);
            if (current.getTradeStatus() == TradeStatus.SETTLING) {
                throw new ForbiddenException("Trade is currently settling and cannot be modified by external callers");
            }
            AccessGuard.requireTradePartyOrPlatformRole(callerRole, callerProsumerId, current.getSellerId(), current.getBuyerId(),
                    "Only a party to this trade, or ADMIN/OPERATOR, may change its status");
        }
        return ResponseEntity.ok(tradeService.updateStatus(id, request.getTradeStatus()));
    }

    private boolean isTrustedInternalCall(String presented) {
        return internalToken != null && !internalToken.isEmpty() && presented != null
                && MessageDigest.isEqual(internalToken.getBytes(StandardCharsets.UTF_8), presented.getBytes(StandardCharsets.UTF_8));
    }
}
