package com.ecogrid.matching.dto;

/**
 * Deterministic optimization strategies supported by the EcoGrid Smart Energy Optimizer.
 * Each strategy operates strictly on verified marketplace attributes (unit price,
 * available kWh, listing creation timestamp, and buyer constraints).
 */
public enum RecommendationStrategy {
    /** Minimizes total estimated purchasing cost via greedy lowest-unit-price allocation. */
    LOWEST_COST,
    /** Minimizes seller fragmentation by prioritizing single-fill offers or largest available supply. */
    BEST_AVAILABILITY,
    /** Balances price competitiveness (60% weight) and supply adequacy (40% weight) using deterministic scoring. */
    BALANCED
}
