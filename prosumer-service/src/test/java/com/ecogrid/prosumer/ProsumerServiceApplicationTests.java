package com.ecogrid.prosumer;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest
@TestPropertySource(properties = {
        "eureka.client.enabled=false",
        "ecogrid.jwt.secret=test-only-secret-key-that-is-long-enough-for-hs256-signing"
})
class ProsumerServiceApplicationTests {

    @Test
    void contextLoads() {
        // Verifies the full context (JPA, Flyway/H2, Security, JWT beans) wires up cleanly.
    }
}
