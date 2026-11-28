package com.ecogrid.gateway.admin;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;

import static org.mockito.Mockito.when;

/**
 * RBAC coverage for GET /api/admin/services/health — the one admin endpoint
 * that runs entirely inside the Gateway process (not proxied through a
 * lb:// route, see AdminHealthController's class javadoc) and therefore
 * performs its own inline JWT + role check rather than relying on
 * JwtAuthenticationFilter. This is exactly the "ADMIN can access admin
 * endpoints; PROSUMER/BUYER cannot; OPERATOR is allowed here (it's a
 * monitoring endpoint, not a user-management one); unauthenticated is
 * rejected" contract described in docs/role-based-access.md.
 *
 * DiscoveryClient is mocked so this test never depends on a real Eureka
 * registry being up — it only exercises the auth/role gate in front of it.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
        "eureka.client.enabled=false",
        "ecogrid.jwt.secret=test-only-secret-key-that-is-long-enough-for-hs256-signing"
})
class AdminHealthControllerTest {

    private static final String SECRET = "test-only-secret-key-that-is-long-enough-for-hs256-signing";

    @LocalServerPort
    private int port;

    @MockBean
    private DiscoveryClient discoveryClient;

    @Test
    void health_returns401_whenNoAuthorizationHeader() {
        when(discoveryClient.getServices()).thenReturn(List.of());

        client().get().uri("/api/admin/services/health")
                .exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void health_returns401_whenTokenIsMalformed() {
        client().get().uri("/api/admin/services/health")
                .header("Authorization", "Bearer not-a-real-jwt")
                .exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void health_returns403_forProsumer() {
        client().get().uri("/api/admin/services/health")
                .header("Authorization", "Bearer " + token("PROSUMER"))
                .exchange()
                .expectStatus().isForbidden();
    }

    @Test
    void health_returns403_forBuyer() {
        client().get().uri("/api/admin/services/health")
                .header("Authorization", "Bearer " + token("BUYER"))
                .exchange()
                .expectStatus().isForbidden();
    }

    @Test
    void health_returnsOk_forAdmin() {
        when(discoveryClient.getServices()).thenReturn(List.of());

        client().get().uri("/api/admin/services/health")
                .header("Authorization", "Bearer " + token("ADMIN"))
                .exchange()
                .expectStatus().isOk();
    }

    @Test
    void health_returnsOk_forOperator() {
        when(discoveryClient.getServices()).thenReturn(List.of());

        client().get().uri("/api/admin/services/health")
                .header("Authorization", "Bearer " + token("OPERATOR"))
                .exchange()
                .expectStatus().isOk();
    }

    private WebTestClient client() {
        return WebTestClient.bindToServer().baseUrl("http://localhost:" + port).build();
    }

    private String token(String role) {
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        return Jwts.builder()
                .subject("user@ecogrid.dev")
                .claim("role", role)
                .claim("prosumerId", "1")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }
}
