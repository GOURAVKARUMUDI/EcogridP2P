package com.ecogrid.matching.exception;

public class NoMatchFoundException extends RuntimeException {

    public NoMatchFoundException() {
        super("No active listing satisfies the requested energy amount at or below the given maximum price");
    }
}
