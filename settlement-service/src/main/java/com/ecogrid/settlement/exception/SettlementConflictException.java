package com.ecogrid.settlement.exception;

/**
 * Thrown when an operation doesn't make sense for a settlement's current
 * state — e.g. retrying a settlement that's already SETTLED. Mapped to
 * HTTP 409 by GlobalExceptionHandler.
 */
public class SettlementConflictException extends RuntimeException {

    public SettlementConflictException(String message) {
        super(message);
    }
}
