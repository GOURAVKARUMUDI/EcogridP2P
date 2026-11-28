package com.ecogrid.settlement.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/** Simulated top-up. Capped per request so demo balances stay realistic. */
public class DepositRequest {

    @NotNull(message = "amount is required")
    @DecimalMin(value = "1.00", message = "amount must be at least 1.00")
    @DecimalMax(value = "100000.00", message = "amount must be at most 100000.00 per deposit")
    @Digits(integer = 6, fraction = 2, message = "amount may have at most 2 decimal places")
    private BigDecimal amount;

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
}
