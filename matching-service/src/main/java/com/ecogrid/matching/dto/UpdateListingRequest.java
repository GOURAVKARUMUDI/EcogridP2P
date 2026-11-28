package com.ecogrid.matching.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/** PUT body for a listing: only the asking price may change after publishing. */
public class UpdateListingRequest {

    @NotNull(message = "pricePerUnit is required")
    @DecimalMin(value = "0.01", message = "pricePerUnit must be greater than zero")
    @Digits(integer = 8, fraction = 4, message = "pricePerUnit has too many digits")
    private BigDecimal pricePerUnit;

    public BigDecimal getPricePerUnit() {
        return pricePerUnit;
    }

    public void setPricePerUnit(BigDecimal pricePerUnit) {
        this.pricePerUnit = pricePerUnit;
    }
}
