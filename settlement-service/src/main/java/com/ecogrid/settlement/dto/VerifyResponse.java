package com.ecogrid.settlement.dto;

import java.util.UUID;

/** Response for the "Verify Transaction" UI feature: recomputes the hash server-side and compares. */
public class VerifyResponse {

    private UUID settlementId;
    private boolean verified;
    private String storedHash;
    private String recomputedHash;

    public VerifyResponse() {
    }

    public VerifyResponse(UUID settlementId, boolean verified, String storedHash, String recomputedHash) {
        this.settlementId = settlementId;
        this.verified = verified;
        this.storedHash = storedHash;
        this.recomputedHash = recomputedHash;
    }

    public UUID getSettlementId() {
        return settlementId;
    }

    public boolean isVerified() {
        return verified;
    }

    public boolean isValid() {
        return verified;
    }

    public String getStoredHash() {
        return storedHash;
    }

    public String getRecomputedHash() {
        return recomputedHash;
    }

    public String getComputedHash() {
        return recomputedHash;
    }
}
