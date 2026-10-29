package com.ecogrid.gateway.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Binds the shared JWT secret used to validate tokens issued by prosumer-service.
 * Sourced from the {@code JWT_SECRET} environment variable — never hardcoded.
 */
@ConfigurationProperties(prefix = "ecogrid.jwt")
public class JwtProperties {

    /** Base64-agnostic raw secret string, must match prosumer-service's signing key. */
    private String secret;

    public String getSecret() {
        return secret;
    }

    public void setSecret(String secret) {
        this.secret = secret;
    }
}
