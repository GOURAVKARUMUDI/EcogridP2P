package com.ecogrid.settlement.security;

import com.ecogrid.settlement.dto.ErrorResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/**
 * This service's own authentication boundary (defense in depth: the Gateway
 * checks the JWT too, but this service must stay safe if called directly).
 *
 * Rules, applied to every request except health/docs endpoints:
 *  1. Client-supplied {@code X-Auth-*} identity headers are ALWAYS discarded.
 *  2. A request carrying a valid {@code X-Internal-Token} (service-to-service
 *     call) is let through with no end-user identity.
 *  3. Otherwise a valid, unexpired {@code Authorization: Bearer <jwt>} is
 *     required. Its claims become the {@code X-Auth-Role},
 *     {@code X-Auth-Prosumer-Id} and {@code X-Auth-User-Email} headers that
 *     controllers and {@link AccessGuard} read.
 *  4. Anything else gets a structured HTTP 401.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class JwtAuthorizationFilter extends OncePerRequestFilter {

    static final String ROLE = "x-auth-role";
    static final String PROSUMER_ID = "x-auth-prosumer-id";
    static final String EMAIL = "x-auth-user-email";
    static final String INTERNAL_TOKEN = "x-internal-token";

    private static final List<String> PUBLIC_PREFIXES = List.of(
            "/actuator/health", "/actuator/info", "/swagger-ui", "/v3/api-docs", "/webjars");

    private final SecretKey signingKey;
    private final byte[] internalToken;
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    public JwtAuthorizationFilter(
            @Value("${ecogrid.jwt.secret}") String secret,
            @Value("${ecogrid.internal.token:}") String internalToken) {
        if (!StringUtils.hasText(secret) || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("ecogrid.jwt.secret (JWT_SECRET) must be set and at least 32 bytes long");
        }
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.internalToken = StringUtils.hasText(internalToken) ? internalToken.getBytes(StandardCharsets.UTF_8) : null;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return "OPTIONS".equalsIgnoreCase(request.getMethod())
                || PUBLIC_PREFIXES.stream().anyMatch(path::startsWith)
                || path.equals("/swagger-ui.html");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Map<String, String> trusted = new HashMap<>();

        if (isTrustedInternalCall(request.getHeader("X-Internal-Token"))) {
            trusted.put(INTERNAL_TOKEN, request.getHeader("X-Internal-Token"));
            chain.doFilter(new TrustedHeadersRequest(request, trusted), response);
            return;
        }

        String authHeader = request.getHeader("Authorization");
        if (!StringUtils.hasText(authHeader) || !authHeader.startsWith("Bearer ")) {
            writeUnauthorized(request, response, "AUTH_HEADER_MISSING",
                    "Missing or malformed Authorization header. Expected: Bearer <token>");
            return;
        }

        Claims claims;
        try {
            Jws<Claims> jws = Jwts.parser().verifyWith(signingKey).build()
                    .parseSignedClaims(authHeader.substring(7).trim());
            String alg = jws.getHeader().getAlgorithm();
            if (!"HS256".equalsIgnoreCase(alg)) {
                writeUnauthorized(request, response, "TOKEN_INVALID", "Unsupported JWT signing algorithm; HS256 required.");
                return;
            }
            claims = jws.getPayload();
            String issuer = claims.getIssuer();
            if (StringUtils.hasText(issuer) && !"ecogrid-prosumer-service".equals(issuer)) {
                writeUnauthorized(request, response, "TOKEN_INVALID", "Untrusted JWT issuer.");
                return;
            }
            var audiences = claims.getAudience();
            if (audiences != null && !audiences.isEmpty() && !audiences.contains("ecogrid-api")) {
                writeUnauthorized(request, response, "TOKEN_INVALID", "Untrusted JWT audience.");
                return;
            }
        } catch (ExpiredJwtException e) {
            writeUnauthorized(request, response, "TOKEN_EXPIRED", "JWT has expired. Please log in again.");
            return;
        } catch (JwtException | IllegalArgumentException e) {
            writeUnauthorized(request, response, "TOKEN_INVALID", "JWT is invalid or has been tampered with.");
            return;
        }

        String role = claims.get("role", String.class);
        Object prosumerId = claims.get("prosumerId");
        if (!StringUtils.hasText(role) || prosumerId == null) {
            writeUnauthorized(request, response, "TOKEN_INVALID", "JWT is missing required role/prosumerId claims.");
            return;
        }
        try {
            UUID.fromString(prosumerId.toString());
        } catch (IllegalArgumentException ex) {
            writeUnauthorized(request, response, "TOKEN_INVALID", "JWT contains malformed prosumerId claim.");
            return;
        }
        trusted.put(ROLE, role);
        trusted.put(PROSUMER_ID, prosumerId.toString());
        if (StringUtils.hasText(claims.getSubject())) {
            trusted.put(EMAIL, claims.getSubject());
        }
        chain.doFilter(new TrustedHeadersRequest(request, trusted), response);
    }

    private boolean isTrustedInternalCall(String presented) {
        return internalToken != null && presented != null
                && MessageDigest.isEqual(internalToken, presented.getBytes(StandardCharsets.UTF_8));
    }

    private void writeUnauthorized(HttpServletRequest request, HttpServletResponse response,
                                   String code, String message) throws IOException {
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write(objectMapper.writeValueAsString(
                ErrorResponse.of(HttpStatus.UNAUTHORIZED.value(), code, message, request.getRequestURI())));
    }

    /**
     * Hides every client-sent identity header and exposes only the values this
     * filter verified. Header names are compared case-insensitively.
     */
    static final class TrustedHeadersRequest extends HttpServletRequestWrapper {
        private static final Set<String> CONTROLLED = Set.of(ROLE, PROSUMER_ID, EMAIL, INTERNAL_TOKEN);
        private final Map<String, String> trusted;

        TrustedHeadersRequest(HttpServletRequest request, Map<String, String> trusted) {
            super(request);
            this.trusted = trusted;
        }

        @Override
        public String getHeader(String name) {
            String key = name.toLowerCase(Locale.ROOT);
            return CONTROLLED.contains(key) ? trusted.get(key) : super.getHeader(name);
        }

        @Override
        public Enumeration<String> getHeaders(String name) {
            String key = name.toLowerCase(Locale.ROOT);
            if (CONTROLLED.contains(key)) {
                String value = trusted.get(key);
                return Collections.enumeration(value == null ? List.of() : List.of(value));
            }
            return super.getHeaders(name);
        }

        @Override
        public Enumeration<String> getHeaderNames() {
            Set<String> names = new LinkedHashSet<>();
            for (Enumeration<String> e = super.getHeaderNames(); e != null && e.hasMoreElements(); ) {
                String n = e.nextElement();
                if (!CONTROLLED.contains(n.toLowerCase(Locale.ROOT))) {
                    names.add(n);
                }
            }
            names.addAll(trusted.keySet());
            return Collections.enumeration(names);
        }
    }
}
