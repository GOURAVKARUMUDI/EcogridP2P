package com.ecogrid.settlement.exception;

import java.math.BigDecimal;

public class InsufficientBalanceException extends RuntimeException {
    public InsufficientBalanceException(BigDecimal available, BigDecimal required) {
        super("Insufficient wallet balance: available " + available.toPlainString()
                + ", required " + required.toPlainString() + ". Add simulated funds on the Wallet page.");
    }
}
