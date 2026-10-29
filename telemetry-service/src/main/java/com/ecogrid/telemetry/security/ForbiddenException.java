package com.ecogrid.telemetry.security;

/**
 * Thrown by {@link AccessGuard} when the caller's forwarded identity
 * (X-Auth-Role / X-Auth-Prosumer-Id, set by the Gateway's JwtAuthenticationFilter
 * after it has already verified the JWT) doesn't satisfy an endpoint's
 * ownership/role rule. Mapped to HTTP 403 by GlobalExceptionHandler.
 */
public class ForbiddenException extends RuntimeException {

    public ForbiddenException(String message) {
        super(message);
    }
}
