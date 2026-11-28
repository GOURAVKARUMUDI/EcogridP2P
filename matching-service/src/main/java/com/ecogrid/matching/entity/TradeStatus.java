package com.ecogrid.matching.entity;

/**
 * A Trade is only created once a match is found, so its lifecycle here spans
 * MATCHED -> TRANSFER -> SETTLED (the earlier LISTED/MATCHING states in
 * docs/architecture.md describe the *listing's* journey before a match exists).
 */
public enum TradeStatus {
    MATCHED,
    TRANSFER,
    SETTLING,
    SETTLED,
    CANCELLED
}
