package com.ecogrid.settlement.entity;

public enum WalletTransactionType {
    /** Simulated top-up. */
    DEPOSIT,
    /** Buyer pays for a settled trade. */
    DEBIT,
    /** Seller is paid for a settled trade. */
    CREDIT
}
