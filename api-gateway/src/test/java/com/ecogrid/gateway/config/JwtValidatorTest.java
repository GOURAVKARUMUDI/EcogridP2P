package com.ecogrid.gateway.config;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;

class JwtValidatorTest {

    private static final String SECRET = "test-only-secret-key-that-is-long-enough-for-hs256-signing";

    @Test
    void validToken_isAccepted() {
        JwtValidator validator = new JwtValidator(SECRET);
        String token = buildToken(SECRET, "user@ecogrid.dev", "PROSUMER", "1",
                new Date(System.currentTimeMillis() + 60_000));

        JwtValidator.ValidationResult result = validator.validate(token);

        assertThat(result.isValid()).isTrue();
        assertThat(result.getSubject()).isEqualTo("user@ecogrid.dev");
        assertThat(result.getRole()).isEqualTo("PROSUMER");
        assertThat(result.getProsumerId()).isEqualTo("1");
    }

    @Test
    void expiredToken_isRejected() {
        JwtValidator validator = new JwtValidator(SECRET);
        String token = buildToken(SECRET, "user@ecogrid.dev", "PROSUMER", "1",
                new Date(System.currentTimeMillis() - 60_000));

        JwtValidator.ValidationResult result = validator.validate(token);

        assertThat(result.isValid()).isFalse();
        assertThat(result.getErrorCode()).isEqualTo("TOKEN_EXPIRED");
    }

    @Test
    void tamperedToken_isRejected() {
        JwtValidator validator = new JwtValidator(SECRET);
        String token = buildToken(SECRET, "user@ecogrid.dev", "PROSUMER", "1",
                new Date(System.currentTimeMillis() + 60_000));
        String tampered = token.substring(0, token.length() - 2) + "xx";

        JwtValidator.ValidationResult result = validator.validate(tampered);

        assertThat(result.isValid()).isFalse();
        assertThat(result.getErrorCode()).isEqualTo("TOKEN_INVALID");
    }

    @Test
    void wrongSigningKey_isRejected() {
        JwtValidator validator = new JwtValidator(SECRET);
        String token = buildToken("a-completely-different-secret-key-value-1234567890",
                "user@ecogrid.dev", "PROSUMER", "1", new Date(System.currentTimeMillis() + 60_000));

        JwtValidator.ValidationResult result = validator.validate(token);

        assertThat(result.isValid()).isFalse();
    }

    private String buildToken(String secret, String subject, String role, String prosumerId, Date expiry) {
        SecretKey key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        return Jwts.builder()
                .subject(subject)
                .claim("role", role)
                .claim("prosumerId", prosumerId)
                .issuedAt(new Date())
                .expiration(expiry)
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }
}
