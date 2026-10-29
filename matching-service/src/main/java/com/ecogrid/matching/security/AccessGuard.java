package com.ecogrid.matching.security;

import java.util.Set;

/**
 * Matching Service's authorization boundary (see docs/security.md — this
 * service runs no Spring Security filter of its own and trusts the
 * {@code X-Auth-Role} / {@code X-Auth-Prosumer-Id} headers the Gateway
 * attaches only after independently verifying the caller's JWT).
 */
public final class AccessGuard {

    /** Roles with cross-account visibility/override on the marketplace (oversight, not participation). */
    public static final Set<String> PLATFORM_ROLES = Set.of("ADMIN", "OPERATOR");

    /** Roles allowed to publish a sell listing — a listing represents a real generation asset. */
    public static final Set<String> SELLER_ROLES = Set.of("PROSUMER");

    /** Roles allowed to place a buy order — a prosumer may also buy (producer + consumer). */
    public static final Set<String> BUYER_ROLES = Set.of("BUYER", "PROSUMER");

    private AccessGuard() {
    }

    public static void requireSellerOwnerOrPlatformRole(String callerRole, Object callerProsumerId, Object sellerId) {
        if (callerRole != null && PLATFORM_ROLES.contains(callerRole)) {
            return;
        }
        if (callerRole != null && SELLER_ROLES.contains(callerRole)
                && callerProsumerId != null && sellerId != null && callerProsumerId.toString().equals(sellerId.toString())) {
            return;
        }
        throw new ForbiddenException("Only the PROSUMER who owns this seller id (or ADMIN/OPERATOR) may list energy for sale");
    }

    public static void requireBuyerOwnerOrPlatformRole(String callerRole, Object callerProsumerId, Object buyerId) {
        if (callerRole != null && PLATFORM_ROLES.contains(callerRole)) {
            return;
        }
        if (callerRole != null && BUYER_ROLES.contains(callerRole)
                && callerProsumerId != null && buyerId != null && callerProsumerId.toString().equals(buyerId.toString())) {
            return;
        }
        throw new ForbiddenException("Only the buyer placing this order (BUYER/PROSUMER, matching your own id) or ADMIN/OPERATOR may submit a buy order on their behalf");
    }

    public static void requireTradePartyOrPlatformRole(String callerRole, Object callerProsumerId, Object sellerId, Object buyerId) {
        if (callerRole != null && PLATFORM_ROLES.contains(callerRole)) {
            return;
        }
        if (callerProsumerId != null && ((sellerId != null && callerProsumerId.toString().equals(sellerId.toString())) || (buyerId != null && callerProsumerId.toString().equals(buyerId.toString())))) {
            return;
        }
        throw new ForbiddenException("Only a party to this trade, or ADMIN/OPERATOR, may change its status");
    }
}
