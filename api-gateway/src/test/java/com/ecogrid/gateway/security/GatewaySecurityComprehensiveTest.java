package com.ecogrid.gateway.security;

import com.ecogrid.gateway.config.JwtValidator;
import com.ecogrid.gateway.filter.JwtAuthenticationFilter;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GatewaySecurityComprehensiveTest {

    private static final String VALID_SECRET = "0123456789012345678901234567890123456789"; // > 32 bytes
    private static final String WRONG_SECRET = "abcdefabcdefabcdefabcdefabcdefabcdef1234";

    private JwtValidator jwtValidator;
    private JwtAuthenticationFilter filter;

    @BeforeEach
    void setUp() {
        jwtValidator = new JwtValidator(VALID_SECRET);
        filter = new JwtAuthenticationFilter(jwtValidator);
    }

    private String createToken(String secret, String subject, String role, String prosumerId, long validityMs) {
        SecretKey key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        return Jwts.builder()
                .subject(subject)
                .claim("role", role)
                .claim("prosumerId", prosumerId)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + validityMs))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    @Test
    @DisplayName("Should pass public endpoints without JWT authentication")
    void testPublicEndpoints_allowedWithoutToken() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/auth/login").build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        AtomicBoolean chainCalled = new AtomicBoolean(false);

        GatewayFilterChain chain = ex -> {
            chainCalled.set(true);
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();
        assertThat(chainCalled.get()).isTrue();
    }

    @Test
    @DisplayName("Should reject protected endpoints when Authorization header is missing")
    void testMissingAuthorizationHeader_returns401() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/prosumers").build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        filter.filter(exchange, ex -> Mono.empty()).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        String body = exchange.getResponse().getBodyAsString().block();
        assertThat(body).contains("AUTH_HEADER_MISSING");
    }

    @Test
    @DisplayName("Should reject protected endpoints when Bearer prefix is missing")
    void testMalformedAuthorizationHeader_returns401() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/prosumers")
                .header(HttpHeaders.AUTHORIZATION, "Basic user:pass")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        filter.filter(exchange, ex -> Mono.empty()).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        String body = exchange.getResponse().getBodyAsString().block();
        assertThat(body).contains("AUTH_HEADER_MISSING");
    }

    @Test
    @DisplayName("Should reject expired JWT token with TOKEN_EXPIRED error code")
    void testExpiredToken_returns401TokenExpired() {
        String expiredToken = createToken(VALID_SECRET, "test@ecogrid.dev", "PROSUMER", "1", -60000);
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/prosumers")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredToken)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        filter.filter(exchange, ex -> Mono.empty()).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        String body = exchange.getResponse().getBodyAsString().block();
        assertThat(body).contains("TOKEN_EXPIRED");
    }

    @Test
    @DisplayName("Should reject tampered JWT token signature")
    void testTamperedToken_returns401TokenInvalid() {
        String validToken = createToken(VALID_SECRET, "test@ecogrid.dev", "PROSUMER", "1", 60000);
        String tamperedToken = validToken.substring(0, validToken.length() - 5) + "zzzzz";
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/prosumers")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tamperedToken)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        filter.filter(exchange, ex -> Mono.empty()).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        String body = exchange.getResponse().getBodyAsString().block();
        assertThat(body).contains("TOKEN_INVALID");
    }

    @Test
    @DisplayName("Should reject token signed with different key")
    void testWrongSigningKey_returns401() {
        String wrongKeyToken = createToken(WRONG_SECRET, "test@ecogrid.dev", "PROSUMER", "1", 60000);
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/prosumers")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + wrongKeyToken)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        filter.filter(exchange, ex -> Mono.empty()).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        String body = exchange.getResponse().getBodyAsString().block();
        assertThat(body).contains("TOKEN_INVALID");
    }

    @Test
    @DisplayName("Security boundary: Gateway must strip client-supplied X-Auth-* and X-Internal-Token headers")
    void testHeaderSanitization_stripsUntrustedHeaders() {
        UUID prosumerId = UUID.randomUUID();
        String validToken = createToken(VALID_SECRET, "alice@ecogrid.dev", "PROSUMER", prosumerId.toString(), 60000);

        MockServerHttpRequest request = MockServerHttpRequest.post("/api/matching/match")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + validToken)
                .header("X-Auth-Role", "ADMIN") // Attacker attempting privilege escalation!
                .header("X-Auth-User-Email", "admin@ecogrid.dev")
                .header("X-Internal-Token", "fake-stolen-token") // Attacker trying to forge internal call!
                .build();

        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        AtomicReference<ServerWebExchange> downstreamExchange = new AtomicReference<>();

        GatewayFilterChain chain = ex -> {
            downstreamExchange.set(ex);
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        assertThat(downstreamExchange.get()).isNotNull();
        HttpHeaders forwardedHeaders = downstreamExchange.get().getRequest().getHeaders();

        // Enforced role from validated JWT, NOT attacker's spoofed ADMIN header!
        assertThat(forwardedHeaders.getFirst("X-Auth-Role")).isEqualTo("PROSUMER");
        assertThat(forwardedHeaders.getFirst("X-Auth-User-Email")).isEqualTo("alice@ecogrid.dev");
        assertThat(forwardedHeaders.getFirst("X-Auth-Prosumer-Id")).isEqualTo(prosumerId.toString());

        // Internal token must be stripped from external requests!
        assertThat(forwardedHeaders.getFirst("X-Internal-Token")).isNull();
    }

    @Test
    @DisplayName("Security boundary: Public endpoint must also strip client-supplied trust headers")
    void testPublicEndpoint_stripsUntrustedHeaders() {
        MockServerHttpRequest request = MockServerHttpRequest.post("/api/auth/register")
                .header("X-Auth-Role", "ADMIN")
                .header("X-Internal-Token", "exploit-attempt")
                .build();

        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        AtomicReference<ServerWebExchange> downstreamExchange = new AtomicReference<>();

        filter.filter(exchange, ex -> {
            downstreamExchange.set(ex);
            return Mono.empty();
        }).block();

        assertThat(downstreamExchange.get()).isNotNull();
        HttpHeaders forwardedHeaders = downstreamExchange.get().getRequest().getHeaders();
        assertThat(forwardedHeaders.getFirst("X-Auth-Role")).isNull();
        assertThat(forwardedHeaders.getFirst("X-Internal-Token")).isNull();
    }

    @Test
    @DisplayName("Configuration: Reject empty or weak JWT secrets")
    void testJwtSecretValidation() {
        assertThatThrownBy(() -> new JwtValidator(""))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT secret is not configured");

        assertThatThrownBy(() -> new JwtValidator("short-key-under-32-bytes"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at least 256 bits");
    }

    @Test
    @DisplayName("Security boundary: Path containing /v3/api-docs under /api/ is NOT treated as public")
    void testApiPathContainingApiDocs_requiresAuth() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/prosumers/foo/v3/api-docs").build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        filter.filter(exchange, ex -> Mono.empty()).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        String body = exchange.getResponse().getBodyAsString().block();
        assertThat(body).contains("AUTH_HEADER_MISSING").contains("\"status\":401").contains("\"timestamp\"");
    }

    @Test
    @DisplayName("Security boundary: Reject unsigned alg=none JWT token with 401")
    void testUnsupportedAlgorithmNone_returns401() {
        String unsignedToken = Jwts.builder()
                .subject("test@ecogrid.dev")
                .claim("role", "ADMIN")
                .claim("prosumerId", UUID.randomUUID().toString())
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .compact();

        MockServerHttpRequest request = MockServerHttpRequest.get("/api/prosumers")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + unsignedToken)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        filter.filter(exchange, ex -> Mono.empty()).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(exchange.getResponse().getBodyAsString().block()).contains("TOKEN_INVALID");
    }

    @Test
    @DisplayName("Security boundary: Reject JWT with untrusted issuer claim")
    void testUntrustedIssuer_returns401() {
        SecretKey key = Keys.hmacShaKeyFor(VALID_SECRET.getBytes(StandardCharsets.UTF_8));
        String wrongIssuerToken = Jwts.builder()
                .issuer("spoofed-issuer")
                .subject("test@ecogrid.dev")
                .claim("role", "ADMIN")
                .claim("prosumerId", UUID.randomUUID().toString())
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(key, Jwts.SIG.HS256)
                .compact();

        MockServerHttpRequest request = MockServerHttpRequest.get("/api/prosumers")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + wrongIssuerToken)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        filter.filter(exchange, ex -> Mono.empty()).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(exchange.getResponse().getBodyAsString().block()).contains("TOKEN_INVALID");
    }

    @Test
    @DisplayName("Security boundary: Reject HS384 and HS512 tokens to enforce exact HS256 algorithm")
    void testNonHs256Algorithms_returns401() {
        String longSecret = "01234567890123456789012345678901234567890123456789012345678901234567"; // > 64 bytes
        JwtValidator validator = new JwtValidator(longSecret);
        JwtAuthenticationFilter localFilter = new JwtAuthenticationFilter(validator);
        SecretKey key = Keys.hmacShaKeyFor(longSecret.getBytes(StandardCharsets.UTF_8));

        for (var alg : java.util.List.of(Jwts.SIG.HS384, Jwts.SIG.HS512)) {
            String nonHs256Token = Jwts.builder()
                    .issuer(JwtValidator.EXPECTED_ISSUER)
                    .audience().add(JwtValidator.EXPECTED_AUDIENCE).and()
                    .subject("test@ecogrid.dev")
                    .claim("role", "ADMIN")
                    .claim("prosumerId", UUID.randomUUID().toString())
                    .issuedAt(new Date())
                    .expiration(new Date(System.currentTimeMillis() + 60_000))
                    .signWith(key, alg)
                    .compact();

            MockServerHttpRequest request = MockServerHttpRequest.get("/api/prosumers")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + nonHs256Token)
                    .build();
            MockServerWebExchange exchange = MockServerWebExchange.from(request);

            localFilter.filter(exchange, ex -> Mono.empty()).block();

            assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
            assertThat(exchange.getResponse().getBodyAsString().block()).contains("TOKEN_INVALID");
        }
    }

    @Test
    @DisplayName("Security boundary: Reject JWT with untrusted audience claim and accept ecogrid-api")
    void testAudienceValidation_enforcedStrictly() {
        SecretKey key = Keys.hmacShaKeyFor(VALID_SECRET.getBytes(StandardCharsets.UTF_8));
        String wrongAudToken = Jwts.builder()
                .issuer(JwtValidator.EXPECTED_ISSUER)
                .audience().add("some-other-audience").and()
                .subject("test@ecogrid.dev")
                .claim("role", "BUYER")
                .claim("prosumerId", UUID.randomUUID().toString())
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(key, Jwts.SIG.HS256)
                .compact();

        MockServerHttpRequest badReq = MockServerHttpRequest.get("/api/prosumers")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + wrongAudToken)
                .build();
        MockServerWebExchange badExchange = MockServerWebExchange.from(badReq);
        filter.filter(badExchange, ex -> Mono.empty()).block();
        assertThat(badExchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(badExchange.getResponse().getBodyAsString().block()).contains("TOKEN_INVALID");

        String validAudToken = Jwts.builder()
                .issuer(JwtValidator.EXPECTED_ISSUER)
                .audience().add(JwtValidator.EXPECTED_AUDIENCE).and()
                .subject("test@ecogrid.dev")
                .claim("role", "BUYER")
                .claim("prosumerId", UUID.randomUUID().toString())
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(key, Jwts.SIG.HS256)
                .compact();

        MockServerHttpRequest okReq = MockServerHttpRequest.get("/api/prosumers")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + validAudToken)
                .build();
        MockServerWebExchange okExchange = MockServerWebExchange.from(okReq);
        AtomicBoolean passed = new AtomicBoolean(false);
        filter.filter(okExchange, ex -> {
            passed.set(true);
            return Mono.empty();
        }).block();
        assertThat(passed.get()).isTrue();
    }

    @Test
    @DisplayName("SecurityHeadersFilter attaches nosniff, DENY, Referrer-Policy and no-store on /api/")
    void testSecurityHeadersFilter_addsDefensiveHeaders() {
        var headersFilter = new com.ecogrid.gateway.filter.SecurityHeadersFilter();
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/matching/listings").build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        headersFilter.filter(exchange, ex -> Mono.empty()).block();

        HttpHeaders respHeaders = exchange.getResponse().getHeaders();
        assertThat(respHeaders.getFirst("X-Content-Type-Options")).isEqualTo("nosniff");
        assertThat(respHeaders.getFirst("X-Frame-Options")).isEqualTo("DENY");
        assertThat(respHeaders.getFirst("Referrer-Policy")).isEqualTo("strict-origin-when-cross-origin");
        assertThat(respHeaders.getFirst(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
    }
}

