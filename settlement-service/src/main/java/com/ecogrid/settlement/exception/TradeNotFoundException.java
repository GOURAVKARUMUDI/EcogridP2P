package com.ecogrid.settlement.exception;

import java.util.UUID;

public class TradeNotFoundException extends RuntimeException {

    public TradeNotFoundException(UUID tradeId) {
        super("No trade found with id " + tradeId + " in Matching Service");
    }
}
