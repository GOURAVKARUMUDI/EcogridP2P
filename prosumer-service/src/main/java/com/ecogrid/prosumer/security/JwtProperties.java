package com.ecogrid.prosumer.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "ecogrid.jwt")
public class JwtProperties {

    /** Raw HMAC secret, sourced from the JWT_SECRET environment variable. Never hardcoded. */
    private String secret;

    /** Access token lifetime in milliseconds. */
    private long expirationMs = 86_400_000L;

    public String getSecret() {
        return secret;
    }

    public void setSecret(String secret) {
        this.secret = secret;
    }

    public long getExpirationMs() {
        return expirationMs;
    }

    public void setExpirationMs(long expirationMs) {
        this.expirationMs = expirationMs;
    }
}
