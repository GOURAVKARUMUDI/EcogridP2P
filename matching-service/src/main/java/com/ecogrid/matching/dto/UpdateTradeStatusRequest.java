package com.ecogrid.matching.dto;

import com.ecogrid.matching.entity.TradeStatus;
import jakarta.validation.constraints.NotNull;

/** Used internally by Settlement Service (service-to-service call via Eureka + load balancing) to advance a trade's status. */
public class UpdateTradeStatusRequest {

    @NotNull(message = "tradeStatus is required")
    private TradeStatus tradeStatus;

    public TradeStatus getTradeStatus() {
        return tradeStatus;
    }

    public void setTradeStatus(TradeStatus tradeStatus) {
        this.tradeStatus = tradeStatus;
    }
}
