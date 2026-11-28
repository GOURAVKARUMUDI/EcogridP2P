package com.ecogrid.config.security;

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

    private final String configPassword;

    public ProductionSecretGuard(@Value("${ecogrid.config.security.password:}") String configPassword) {
        this.configPassword = configPassword;
    }

    @PostConstruct
    public void verifySecrets() {
        if (!StringUtils.hasText(configPassword) || configPassword.getBytes(StandardCharsets.UTF_8).length < 12) {
            throw new IllegalStateException("Production startup aborted: CONFIG_SERVER_PASSWORD must be at least 12 bytes.");
        }
        String lower = configPassword.toLowerCase(Locale.ROOT);
        if (lower.contains("dev-config") || lower.contains("replace_with") || lower.contains("change-me")) {
            throw new IllegalStateException("Production startup aborted: CONFIG_SERVER_PASSWORD uses a placeholder value.");
        }
    }
}
