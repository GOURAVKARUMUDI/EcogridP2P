package com.ecogrid.settlement.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Direct-call security: forged headers, missing/expired/forged JWTs, internal token. */
class JwtAuthorizationFilterTest {

    private static final String SECRET = "unit-test-secret-that-is-definitely-longer-than-32-bytes";
    private static final String INTERNAL = "unit-test-internal-token";
    private static final UUID USER = UUID.fromString("22222222-2222-2222-2222-222222222222");

    private JwtAuthorizationFilter filter;
    private final AtomicReference<HttpServletRequest> passed = new AtomicReference<>();
    private final FilterChain chain = (req, res) -> passed.set((HttpServletRequest) req);

    @BeforeEach
    void setUp() {
        filter = new JwtAuthorizationFilter(SECRET, INTERNAL);
        passed.set(null);
    }

    private String token(String secret, String role, long ttlMs) {
        return Jwts.builder().subject("user@example.com").claim("role", role).claim("prosumerId", USER.toString())
                .issuedAt(new Date()).expiration(new Date(System.currentTimeMillis() + ttlMs))
                .signWith(Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8))).compact();
    }

    private MockHttpServletResponse run(MockHttpServletRequest request) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, chain);
        return response;
    }

    @Test
    void forgedRoleHeaderWithoutJwt_isRejected401() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/anything");
        request.addHeader("X-Auth-Role", "ADMIN");
        request.addHeader("X-Auth-Prosumer-Id", USER.toString());

        MockHttpServletResponse response = run(request);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentAsString()).contains("AUTH_HEADER_MISSING");
        assertThat(passed.get()).isNull();
    }

    @Test
    void validJwt_overridesForgedRoleHeader_withTokenClaims() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/anything");
        request.addHeader("Authorization", "Bearer " + token(SECRET, "BUYER", 60_000));
        request.addHeader("X-Auth-Role", "ADMIN");

        MockHttpServletResponse response = run(request);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(passed.get().getHeader("X-Auth-Role")).isEqualTo("BUYER");
        assertThat(passed.get().getHeader("X-Auth-Prosumer-Id")).isEqualTo(USER.toString());
    }

    @Test
    void expiredJwt_isRejected401() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/anything");
        request.addHeader("Authorization", "Bearer " + token(SECRET, "BUYER", -60_000));

        MockHttpServletResponse response = run(request);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentAsString()).contains("TOKEN_EXPIRED");
    }

    @Test
    void jwtSignedWithWrongKey_isRejected401() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/anything");
        request.addHeader("Authorization", "Bearer " + token("an-attacker-controlled-secret-also-32-bytes-long", "ADMIN", 60_000));

        MockHttpServletResponse response = run(request);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentAsString()).contains("TOKEN_INVALID");
    }

    @Test
    void internalToken_passesWithoutUserIdentity_andStripsForgedRole() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("PATCH", "/api/anything");
        request.addHeader("X-Internal-Token", INTERNAL);
        request.addHeader("X-Auth-Role", "ADMIN");

        run(request);

        assertThat(passed.get()).isNotNull();
        assertThat(passed.get().getHeader("X-Auth-Role")).isNull();
        assertThat(passed.get().getHeader("X-Internal-Token")).isEqualTo(INTERNAL);
    }

    @Test
    void wrongInternalToken_isRejected401() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("PATCH", "/api/anything");
        request.addHeader("X-Internal-Token", "guess");

        assertThat(run(request).getStatus()).isEqualTo(401);
    }

    @Test
    void healthEndpoint_isPublic() throws Exception {
        assertThat(filter.shouldNotFilter(new MockHttpServletRequest("GET", "/actuator/health"))).isTrue();
        assertThat(filter.shouldNotFilter(new MockHttpServletRequest("GET", "/api/anything"))).isFalse();
    }

    @Test
    void shortSecret_failsFastAtStartup() {
        assertThatThrownBy(() -> new JwtAuthorizationFilter("too-short", INTERNAL))
                .isInstanceOf(IllegalStateException.class);
    }
}
