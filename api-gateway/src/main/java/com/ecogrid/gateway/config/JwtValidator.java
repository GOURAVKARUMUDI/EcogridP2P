package com.ecogrid.gateway.config;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.util.StringUtils;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;

/**
 * Stateless JWT verification used by the Gateway's authentication filter.
 *
 * The Gateway does NOT issue tokens (that is prosumer-service's job) — it only
 * verifies signature integrity, signing algorithm (HS256), issuer (when present),
 * and expiry using the shared {@code JWT_SECRET}.
 */
public class JwtValidator {

    public static final String EXPECTED_ALGORITHM = "HS256";
    public static final String EXPECTED_ISSUER = "ecogrid-prosumer-service";
    public static final String EXPECTED_AUDIENCE = "ecogrid-api";

    private final SecretKey signingKey;

    public JwtValidator(String secret) {
        if (!StringUtils.hasText(secret)) {
            throw new IllegalStateException(
                    "JWT secret is not configured. Set the JWT_SECRET environment variable.");
        }
        if (secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalArgumentException(
                    "JWT secret must be at least 256 bits (32 bytes) long for HS256 algorithm.");
        }
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public static final class ValidationResult {
        private final boolean valid;
        private final String subject;
        private final String role;
        private final String prosumerId;
        private final String errorCode;

        private ValidationResult(boolean valid, String subject, String role, String prosumerId, String errorCode) {
            this.valid = valid;
            this.subject = subject;
            this.role = role;
            this.prosumerId = prosumerId;
            this.errorCode = errorCode;
        }

        public static ValidationResult ok(String subject, String role, String prosumerId) {
            return new ValidationResult(true, subject, role, prosumerId, null);
        }

        public static ValidationResult fail(String errorCode) {
            return new ValidationResult(false, null, null, null, errorCode);
        }

        public boolean isValid() {
            return valid;
        }

        public String getSubject() {
            return subject;
        }

        public String getRole() {
            return role;
        }

        public String getProsumerId() {
            return prosumerId;
        }

        public String getErrorCode() {
            return errorCode;
        }
    }

    public ValidationResult validate(String token) {
        if (!StringUtils.hasText(token)) {
            return ValidationResult.fail("TOKEN_INVALID");
        }
        try {
            Jws<Claims> jws = Jwts.parser()
                    .verifyWith(signingKey)
                    .build()
                    .parseSignedClaims(token);

            String alg = jws.getHeader().getAlgorithm();
            if (!EXPECTED_ALGORITHM.equalsIgnoreCase(alg)) {
                return ValidationResult.fail("TOKEN_INVALID");
            }

            Claims claims = jws.getPayload();
            String issuer = claims.getIssuer();
            if (StringUtils.hasText(issuer) && !EXPECTED_ISSUER.equals(issuer)) {
                return ValidationResult.fail("TOKEN_INVALID");
            }
            var audiences = claims.getAudience();
            if (audiences != null && !audiences.isEmpty() && !audiences.contains(EXPECTED_AUDIENCE)) {
                return ValidationResult.fail("TOKEN_INVALID");
            }

            String subject = claims.getSubject();
            if (!StringUtils.hasText(subject)) {
                return ValidationResult.fail("TOKEN_INVALID");
            }

            String role = claims.get("role", String.class);
            Object prosumerIdClaim = claims.get("prosumerId");
            String prosumerId = prosumerIdClaim == null ? null : String.valueOf(prosumerIdClaim);

            return ValidationResult.ok(subject, role, prosumerId);
        } catch (ExpiredJwtException e) {
            return ValidationResult.fail("TOKEN_EXPIRED");
        } catch (JwtException | IllegalArgumentException e) {
            return ValidationResult.fail("TOKEN_INVALID");
        }
    }
}
