package com.ecogrid.telemetry.config;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class ProductionSecretGuardTest {

    private static final String STRONG_JWT = "ProdStrongJwtSecretKey_2026_AtLeast32BytesLong";
    private static final String STRONG_DB = "StrongDbPass_2026!";

    @Test
    void rejectsWeakOrPlaceholderSecrets_andAcceptsStrongSecrets() {
        assertThatThrownBy(() -> new ProductionSecretGuard("", STRONG_DB).verifySecrets()).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new ProductionSecretGuard("short-jwt", STRONG_DB).verifySecrets()).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new ProductionSecretGuard("dev-only-jwt-secret-key-at-least-32-bytes", STRONG_DB).verifySecrets()).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new ProductionSecretGuard("replace_with_secure_random_256_bit_secret", STRONG_DB).verifySecrets()).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new ProductionSecretGuard("please-change-me-super-secret-key-32-bytes", STRONG_DB).verifySecrets()).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new ProductionSecretGuard(STRONG_JWT, "root").verifySecrets()).isInstanceOf(IllegalStateException.class);
        assertThatCode(() -> new ProductionSecretGuard(STRONG_JWT, STRONG_DB).verifySecrets()).doesNotThrowAnyException();
    }
}
