package com.ecogrid.settlement.exception;

/** Thrown when Matching Service cannot be reached via service discovery (down, not yet registered, etc). */
public class MatchingServiceUnavailableException extends RuntimeException {

    public MatchingServiceUnavailableException(Throwable cause) {
        super("Matching Service is currently unavailable", cause);
    }
}
