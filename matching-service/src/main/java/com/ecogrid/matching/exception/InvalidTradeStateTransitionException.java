package com.ecogrid.matching.exception;

import com.ecogrid.matching.entity.TradeStatus;

import java.util.UUID;

public class InvalidTradeStateTransitionException extends RuntimeException {

    public InvalidTradeStateTransitionException(UUID tradeId, TradeStatus currentStatus, TradeStatus targetStatus) {
        super(String.format("Invalid trade state transition for trade %s: cannot move from %s to %s",
                tradeId, currentStatus, targetStatus));
    }

    public InvalidTradeStateTransitionException(String message) {
        super(message);
    }
}

