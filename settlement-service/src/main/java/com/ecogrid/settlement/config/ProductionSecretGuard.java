package com.ecogrid.settlement.config;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Component
@Profile({"prod", "cloud"})
public class ProductionSecretGuard {

    private final String jwtSecret;
    private final String dbPassword;
    private final String internalToken;

    public ProductionSecretGuard(
            @Value("${ecogrid.jwt.secret:}") String jwtSecret,
            @Value("${spring.datasource.password:}") String dbPassword,
            @Value("${ecogrid.internal.token:}") String internalToken) {
        this.jwtSecret = jwtSecret;
        this.dbPassword = dbPassword;
        this.internalToken = internalToken;
    }

    @PostConstruct
    public void verifySecrets() {
        validateSecret("JWT_SECRET", jwtSecret, 32);
        validateSecret("DB_PASSWORD", dbPassword, 12);
        validateSecret("INTERNAL_SERVICE_TOKEN", internalToken, 24);
    }

    private void validateSecret(String name, String value, int minBytes) {
        if (!StringUtils.hasText(value)) {
            throw new IllegalStateException("Production startup aborted: " + name + " must be set.");
        }
        if (value.getBytes(StandardCharsets.UTF_8).length < minBytes) {
            throw new IllegalStateException("Production startup aborted: " + name + " must be at least " + minBytes + " bytes.");
        }
        String lower = value.toLowerCase(Locale.ROOT);
        if (lower.contains("dev-only") || lower.contains("replace_with") || lower.contains("change-me") || lower.equals("root")) {
            throw new IllegalStateException("Production startup aborted: " + name + " uses an insecure default/placeholder value.");
        }
    }
}
