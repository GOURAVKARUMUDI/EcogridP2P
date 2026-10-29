package com.ecogrid.telemetry.security;

import java.util.Set;

/**
 * Telemetry Service's authorization boundary. This service deliberately runs
 * no Spring Security filter of its own — see docs/security.md — and instead
 * trusts the {@code X-Auth-Role} / {@code X-Auth-Prosumer-Id} headers the
 * Gateway attaches only after independently verifying the caller's JWT. That
 * makes this class, not the frontend, the actual place telemetry privacy is
 * enforced: a BUYER passing another prosumer's id in the URL is rejected
 * here regardless of what the UI would have shown.
 */
public final class AccessGuard {

    /** Roles allowed cross-account visibility into any prosumer's telemetry. */
    public static final Set<String> PLATFORM_ROLES = Set.of("ADMIN", "OPERATOR");

    private AccessGuard() {
    }

    public static void requireOwnerOrPlatformRole(String callerRole, Object callerProsumerId, Object targetProsumerId) {
        if (callerRole != null && PLATFORM_ROLES.contains(callerRole)) {
            return;
        }
        if (callerProsumerId != null && targetProsumerId != null && callerProsumerId.toString().equals(targetProsumerId.toString())) {
            return;
        }
        throw new ForbiddenException("You may only access your own telemetry");
    }

    public static void requirePlatformRole(String callerRole) {
        if (callerRole == null || !PLATFORM_ROLES.contains(callerRole)) {
            throw new ForbiddenException("Requires ADMIN or OPERATOR");
        }
    }
}
