package com.ecogrid.matching.exception;

public class TradeNotFoundException extends RuntimeException {

    public TradeNotFoundException(Object id) {
        super("No trade found with id " + id);
    }
}
