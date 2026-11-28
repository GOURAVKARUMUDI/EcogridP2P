package com.ecogrid.settlement.controller;

import com.ecogrid.settlement.dto.DepositRequest;
import com.ecogrid.settlement.dto.PageResponse;
import com.ecogrid.settlement.dto.WalletResponse;
import com.ecogrid.settlement.dto.WalletTransactionResponse;
import com.ecogrid.settlement.security.AccessGuard;
import com.ecogrid.settlement.security.ForbiddenException;
import com.ecogrid.settlement.service.WalletService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Set;
import java.util.UUID;

/**
 * Simulated wallet (no real payment provider). A user sees and tops up only
 * their own wallet; ADMIN/OPERATOR may view anyone's for oversight but can
 * never deposit into or edit another user's balance.
 */
@RestController
@RequestMapping("/api/wallet")
@Tag(name = "Wallet (simulated)", description = "Simulated INR wallet balances and the append-only ledger")
public class WalletController {

    private static final Set<String> TRADING_ROLES = Set.of("PROSUMER", "BUYER");

    private final WalletService walletService;

    public WalletController(WalletService walletService) {
        this.walletService = walletService;
    }

    @GetMapping("/balance")
    @Operation(summary = "Your simulated wallet balance")
    public ResponseEntity<WalletResponse> balance(@RequestHeader(value = "X-Auth-Prosumer-Id", required = false) UUID caller) {
        return ResponseEntity.ok(walletService.getOrCreate(requireCaller(caller)));
    }

    @GetMapping("/transactions")
    @Operation(summary = "Your wallet ledger, newest first (paginated)")
    public ResponseEntity<PageResponse<WalletTransactionResponse>> transactions(
            @PageableDefault(size = 20) Pageable pageable,
            @RequestHeader(value = "X-Auth-Prosumer-Id", required = false) UUID caller) {
        return ResponseEntity.ok(PageResponse.from(walletService.transactions(requireCaller(caller), pageable)));
    }

    @PostMapping("/deposit")
    @Operation(summary = "Add SIMULATED funds to your own wallet (PROSUMER/BUYER). No real payment is taken.")
    public ResponseEntity<WalletResponse> deposit(
            @Valid @RequestBody DepositRequest request,
            @RequestHeader(value = "X-Auth-Role", required = false) String role,
            @RequestHeader(value = "X-Auth-Prosumer-Id", required = false) UUID caller) {
        if (role == null || !TRADING_ROLES.contains(role)) {
            throw new ForbiddenException("Only PROSUMER and BUYER accounts have a trading wallet to top up");
        }
        return ResponseEntity.ok(walletService.deposit(requireCaller(caller), request.getAmount()));
    }

    @GetMapping("/{ownerId}")
    @Operation(summary = "View any user's wallet balance (ADMIN/OPERATOR, read-only)")
    public ResponseEntity<WalletResponse> walletOf(@PathVariable UUID ownerId,
                                                   @RequestHeader(value = "X-Auth-Role", required = false) String role) {
        AccessGuard.requirePlatformRole(role);
        return ResponseEntity.ok(walletService.getOrCreate(ownerId));
    }

    @GetMapping("/{ownerId}/transactions")
    @Operation(summary = "View any user's wallet ledger (ADMIN/OPERATOR, read-only)")
    public ResponseEntity<PageResponse<WalletTransactionResponse>> transactionsOf(
            @PathVariable UUID ownerId,
            @PageableDefault(size = 20) Pageable pageable,
            @RequestHeader(value = "X-Auth-Role", required = false) String role) {
        AccessGuard.requirePlatformRole(role);
        return ResponseEntity.ok(PageResponse.from(walletService.transactions(ownerId, pageable)));
    }

    private static UUID requireCaller(UUID caller) {
        if (caller == null) {
            throw new ForbiddenException("An authenticated user is required");
        }
        return caller;
    }
}
