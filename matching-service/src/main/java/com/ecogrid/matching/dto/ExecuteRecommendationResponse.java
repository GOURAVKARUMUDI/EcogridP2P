package com.ecogrid.matching.dto;

import java.math.BigDecimal;
import java.util.List;

public class ExecuteRecommendationResponse {

    private int executionCount;
    private BigDecimal totalMatchedEnergy;
    private BigDecimal totalEstimatedCost;
    private String currency;
    private List<TradeResponse> trades;

    public ExecuteRecommendationResponse() {
    }

    public ExecuteRecommendationResponse(int executionCount, BigDecimal totalMatchedEnergy,
                                         BigDecimal totalEstimatedCost, String currency,
                                         List<TradeResponse> trades) {
        this.executionCount = executionCount;
        this.totalMatchedEnergy = totalMatchedEnergy;
        this.totalEstimatedCost = totalEstimatedCost;
        this.currency = currency;
        this.trades = trades;
    }

    public int getExecutionCount() {
        return executionCount;
    }

    public BigDecimal getTotalMatchedEnergy() {
        return totalMatchedEnergy;
    }

    public BigDecimal getTotalEstimatedCost() {
        return totalEstimatedCost;
    }

    public String getCurrency() {
        return currency;
    }

    public List<TradeResponse> getTrades() {
        return trades;
    }
}
