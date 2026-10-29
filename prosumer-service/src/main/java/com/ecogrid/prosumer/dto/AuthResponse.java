package com.ecogrid.prosumer.dto;

import java.time.Instant;

public class AuthResponse {

    private String token;
    private String tokenType = "Bearer";
    private Instant expiresAt;
    private ProsumerResponse prosumer;

    public AuthResponse() {
    }

    public AuthResponse(String token, Instant expiresAt, ProsumerResponse prosumer) {
        this.token = token;
        this.expiresAt = expiresAt;
        this.prosumer = prosumer;
    }

    public String getToken() {
        return token;
    }

    public String getTokenType() {
        return tokenType;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public ProsumerResponse getProsumer() {
        return prosumer;
    }
}
