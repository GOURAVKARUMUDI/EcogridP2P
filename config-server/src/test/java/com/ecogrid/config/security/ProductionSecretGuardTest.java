package com.ecogrid.config.security;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class ProductionSecretGuardTest {

    @Test
    void rejectsBlankShortAndPlaceholderPasswords_andAcceptsStrongPassword() {
        assertThatThrownBy(() -> new ProductionSecretGuard("").verifySecrets()).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new ProductionSecretGuard("short").verifySecrets()).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new ProductionSecretGuard("dev-config-secret-change-me").verifySecrets()).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new ProductionSecretGuard("replace_with_strong_password").verifySecrets()).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new ProductionSecretGuard("my-change-me-password").verifySecrets()).isInstanceOf(IllegalStateException.class);
        assertThatCode(() -> new ProductionSecretGuard("StrongConfigPass_2026!").verifySecrets()).doesNotThrowAnyException();
    }
}
