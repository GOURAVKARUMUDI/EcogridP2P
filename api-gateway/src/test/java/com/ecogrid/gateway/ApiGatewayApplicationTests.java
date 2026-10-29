package com.ecogrid.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
        "eureka.client.enabled=false",
        "ecogrid.jwt.secret=test-only-secret-key-that-is-long-enough-for-hs256-signing"
})
class ApiGatewayApplicationTests {

    @Test
    void contextLoads() {
        // Verifies the Gateway's reactive context (routes, filters, CORS, JWT beans) wires up cleanly.
    }
}
