package com.ecogrid.prosumer.security;

import com.ecogrid.prosumer.entity.Prosumer;
import com.ecogrid.prosumer.entity.Role;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Direct-service JWT security tests for prosumer-service: verifies that
 * invalid, expired, algorithm-mismatched, untrusted-issuer, and malformed-claim
 * tokens return structured HTTP 401 JSON (including ISO-8601 timestamp) rather
 * than HTTP 500 or unauthenticated pass-through.
 */
class ProsumerJwtAuthenticationFilterTest {

    private static final String SECRET = "012345678901234567890123456789012345678901234567890123456789abcd";
    private JwtService jwtService;
    private JwtAuthenticationFilter filter;

    @BeforeEach
    void setUp() {
        JwtProperties props = new JwtProperties();
        props.setSecret(SECRET);
        props.setExpirationMs(3_600_000L);
        jwtService = new JwtService(props);
        filter = new JwtAuthenticationFilter(jwtService);
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Valid JWT populates SecurityContextHolder with AuthenticatedPrincipal")
    void validJwt_setsAuthentication() throws Exception {
        Prosumer p = new Prosumer();
        UUID id = UUID.randomUUID();
        p.setProsumerId(id);
        p.setEmail("solar@ecogrid.dev");
        p.setRole(Role.PROSUMER);
        String token = jwtService.generateToken(p).token();

        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/prosumers/" + id);
        req.addHeader("Authorization", "Bearer " + token);
        MockHttpServletResponse res = new MockHttpServletResponse();
        AtomicBoolean chainCalled = new AtomicBoolean(false);
        FilterChain chain = (r, s) -> chainCalled.set(true);

        filter.doFilterInternal(req, res, chain);

        assertThat(chainCalled.get()).isTrue();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
        AuthenticatedPrincipal principal = (AuthenticatedPrincipal) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        assertThat(principal.prosumerId()).isEqualTo(id);
        assertThat(principal.role()).isEqualTo("PROSUMER");
    }

    @Test
    @DisplayName("Expired JWT returns 401 with TOKEN_EXPIRED and serialized timestamp")
    void expiredJwt_returns401TokenExpiredJson() throws Exception {
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        String expired = Jwts.builder()
                .issuer(JwtService.ISSUER)
                .subject("solar@ecogrid.dev")
                .claim("prosumerId", UUID.randomUUID().toString())
                .claim("role", "PROSUMER")
                .issuedAt(new Date(System.currentTimeMillis() - 120_000))
                .expiration(new Date(System.currentTimeMillis() - 60_000))
                .signWith(key, Jwts.SIG.HS256)
                .compact();

        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/prosumers");
        req.addHeader("Authorization", "Bearer " + expired);
        MockHttpServletResponse res = new MockHttpServletResponse();

        filter.doFilterInternal(req, res, (r, s) -> {
            throw new AssertionError("Filter chain must not execute for expired token");
        });

        assertThat(res.getStatus()).isEqualTo(401);
        assertThat(res.getContentAsString())
                .contains("\"status\":401")
                .contains("\"error\":\"TOKEN_EXPIRED\"")
                .contains("\"timestamp\"");
    }

    @Test
    @DisplayName("Unsigned alg=none token is rejected with 401")
    void unsignedAlgNoneToken_returns401() throws Exception {
        String unsigned = Jwts.builder()
                .issuer(JwtService.ISSUER)
                .subject("solar@ecogrid.dev")
                .claim("prosumerId", UUID.randomUUID().toString())
                .claim("role", "ADMIN")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .compact();

        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/prosumers");
        req.addHeader("Authorization", "Bearer " + unsigned);
        MockHttpServletResponse res = new MockHttpServletResponse();

        filter.doFilterInternal(req, res, (r, s) -> {
            throw new AssertionError("Chain must not execute for unsigned alg=none token");
        });

        assertThat(res.getStatus()).isEqualTo(401);
        assertThat(res.getContentAsString()).contains("\"error\":\"TOKEN_INVALID\"");
    }

    @Test
    @DisplayName("Token with untrusted issuer is rejected with 401")
    void untrustedIssuer_returns401() throws Exception {
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        String spoofedIssuer = Jwts.builder()
                .issuer("evil-issuer")
                .subject("solar@ecogrid.dev")
                .claim("prosumerId", UUID.randomUUID().toString())
                .claim("role", "ADMIN")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(key, Jwts.SIG.HS256)
                .compact();

        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/prosumers");
        req.addHeader("Authorization", "Bearer " + spoofedIssuer);
        MockHttpServletResponse res = new MockHttpServletResponse();

        filter.doFilterInternal(req, res, (r, s) -> {
            throw new AssertionError("Chain must not execute for untrusted issuer");
        });

        assertThat(res.getStatus()).isEqualTo(401);
        assertThat(res.getContentAsString()).contains("\"error\":\"TOKEN_INVALID\"");
    }

    @Test
    @DisplayName("Token with malformed non-UUID prosumerId claim returns 401 instead of 500")
    void malformedProsumerIdClaim_returns401() throws Exception {
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        String badUuidToken = Jwts.builder()
                .issuer(JwtService.ISSUER)
                .subject("solar@ecogrid.dev")
                .claim("prosumerId", "not-a-uuid")
                .claim("role", "PROSUMER")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(key, Jwts.SIG.HS256)
                .compact();

        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/prosumers");
        req.addHeader("Authorization", "Bearer " + badUuidToken);
        MockHttpServletResponse res = new MockHttpServletResponse();

        filter.doFilterInternal(req, res, (r, s) -> {
            throw new AssertionError("Chain must not execute for malformed prosumerId");
        });

        assertThat(res.getStatus()).isEqualTo(401);
        assertThat(res.getContentAsString()).contains("\"error\":\"TOKEN_INVALID\"");
    }
}
