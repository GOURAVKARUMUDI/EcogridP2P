package com.ecogrid.settlement.config;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class ProductionSecretGuardTest {

    private static final String STRONG_JWT = "ProdStrongJwtSecretKey_2026_AtLeast32BytesLong";
    private static final String STRONG_DB = "StrongDbPass_2026!";
    private static final String STRONG_INT = "StrongInternalToken_2026_Secret";

    @Test
    void rejectsWeakOrPlaceholderSecrets_andAcceptsStrongSecrets() {
        assertThatThrownBy(() -> new ProductionSecretGuard("", STRONG_DB, STRONG_INT).verifySecrets()).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new ProductionSecretGuard("short", STRONG_DB, STRONG_INT).verifySecrets()).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new ProductionSecretGuard("dev-only-jwt-secret-key-at-least-32-bytes", STRONG_DB, STRONG_INT).verifySecrets()).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new ProductionSecretGuard(STRONG_JWT, "replace_with_db_pass", STRONG_INT).verifySecrets()).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new ProductionSecretGuard(STRONG_JWT, STRONG_DB, "internal-change-me-token-24bytes").verifySecrets()).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new ProductionSecretGuard(STRONG_JWT, "root", STRONG_INT).verifySecrets()).isInstanceOf(IllegalStateException.class);
        assertThatCode(() -> new ProductionSecretGuard(STRONG_JWT, STRONG_DB, STRONG_INT).verifySecrets()).doesNotThrowAnyException();
    }
}
