package com.ecogrid.gateway.config;

import jakarta.annotation.PostConstruct;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Locale;

/**
 * Fails fast on startup in production/cloud profiles if JWT_SECRET is missing
 * or still set to a known development/example placeholder.
 */
@Component
@Profile({"prod", "cloud"})
public class ProductionSecretGuard {

    private final JwtProperties jwtProperties;

    public ProductionSecretGuard(JwtProperties jwtProperties) {
        this.jwtProperties = jwtProperties;
    }

    @PostConstruct
    public void verifySecrets() {
        String secret = jwtProperties.getSecret();
        if (!StringUtils.hasText(secret)) {
            throw new IllegalStateException("Production startup aborted: JWT_SECRET must be set.");
        }
        String lower = secret.toLowerCase(Locale.ROOT);
        if (lower.contains("dev-only") || lower.contains("replace_with") || lower.contains("change-me")) {
            throw new IllegalStateException(
                    "Production startup aborted: JWT_SECRET uses a development/template placeholder value.");
        }
    }
}
