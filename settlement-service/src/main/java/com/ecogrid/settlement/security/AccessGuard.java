package com.ecogrid.settlement.security;

import java.util.Set;

/**
 * Settlement Service's authorization boundary (see docs/security.md — this
 * service runs no Spring Security filter of its own and trusts the
 * {@code X-Auth-Role} / {@code X-Auth-Prosumer-Id} headers the Gateway
 * attaches only after independently verifying the caller's JWT).
 *
 * Settling a trade is restricted to a party of that trade (or ADMIN/OPERATOR)
 * — it moves real money and produces a permanent micro-ledger record.
 * Reading a settlement and verifying its hash stay open to any authenticated
 * caller: the whole point of a "cryptographically verifiable" record is that
 * anyone can check it, not just its two parties.
 */
import java.util.UUID;

public final class AccessGuard {

    public static final Set<String> PLATFORM_ROLES = Set.of("ADMIN", "OPERATOR");

    private AccessGuard() {
    }

    public static void requireTradePartyOrPlatformRole(String callerRole, UUID callerProsumerId,
                                                          UUID sellerId, UUID buyerId) {
        if (callerRole != null && PLATFORM_ROLES.contains(callerRole)) {
            return;
        }
        if (callerProsumerId != null && (callerProsumerId.equals(sellerId) || callerProsumerId.equals(buyerId))) {
            return;
        }
        throw new ForbiddenException("Only a party to this trade, or ADMIN/OPERATOR, may settle it");
    }

    /** The platform-wide settlement ledger view and retry action are ADMIN/OPERATOR only. */
    public static void requirePlatformRole(String callerRole) {
        if (callerRole == null || !PLATFORM_ROLES.contains(callerRole)) {
            throw new ForbiddenException("Requires ADMIN or OPERATOR");
        }
    }
}
