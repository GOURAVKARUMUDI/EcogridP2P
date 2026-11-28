package com.ecogrid.prosumer.security;

import com.ecogrid.prosumer.entity.Prosumer;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;

/**
 * Issues and verifies JWTs. This is the ONLY place in the platform that
 * signs a token — the API Gateway and downstream services only verify.
 * Uses explicit HS256 signing and issuer tagging ({@value #ISSUER}).
 */
@Service
public class JwtService {

    public static final String EXPECTED_ALGORITHM = "HS256";
    public static final String ISSUER = "ecogrid-prosumer-service";
    public static final String AUDIENCE = "ecogrid-api";

    private final SecretKey signingKey;
    private final long expirationMs;

    public JwtService(JwtProperties jwtProperties) {
        String secret = jwtProperties.getSecret();
        if (!StringUtils.hasText(secret)) {
            throw new IllegalStateException("JWT secret is not configured. Set the JWT_SECRET environment variable.");
        }
        if (secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalArgumentException("JWT secret must be at least 256 bits (32 bytes) long for HS256 algorithm.");
        }
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationMs = jwtProperties.getExpirationMs();
    }

    public GeneratedToken generateToken(Prosumer prosumer) {
        Instant now = Instant.now();
        Instant expiry = now.plusMillis(expirationMs);

        String token = Jwts.builder()
                .issuer(ISSUER)
                .audience().add(AUDIENCE).and()
                .subject(prosumer.getEmail())
                .claim("prosumerId", prosumer.getProsumerId())
                .claim("role", prosumer.getRole().name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiry))
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();

        return new GeneratedToken(token, expiry);
    }

    public Optional<Claims> parseClaims(String token) {
        ParseResult result = parseAndValidate(token);
        return result.valid() ? Optional.of(result.claims()) : Optional.empty();
    }

    public ParseResult parseAndValidate(String token) {
        if (!StringUtils.hasText(token)) {
            return ParseResult.fail("TOKEN_INVALID");
        }
        try {
            Jws<Claims> jws = Jwts.parser()
                    .verifyWith(signingKey)
                    .build()
                    .parseSignedClaims(token);
            String alg = jws.getHeader().getAlgorithm();
            if (!EXPECTED_ALGORITHM.equalsIgnoreCase(alg)) {
                return ParseResult.fail("TOKEN_INVALID");
            }
            Claims claims = jws.getPayload();
            String issuer = claims.getIssuer();
            if (StringUtils.hasText(issuer) && !ISSUER.equals(issuer)) {
                return ParseResult.fail("TOKEN_INVALID");
            }
            var audiences = claims.getAudience();
            if (audiences != null && !audiences.isEmpty() && !audiences.contains(AUDIENCE)) {
                return ParseResult.fail("TOKEN_INVALID");
            }
            if (!StringUtils.hasText(claims.getSubject())) {
                return ParseResult.fail("TOKEN_INVALID");
            }
            return ParseResult.ok(claims);
        } catch (ExpiredJwtException e) {
            return ParseResult.fail("TOKEN_EXPIRED");
        } catch (JwtException | IllegalArgumentException e) {
            return ParseResult.fail("TOKEN_INVALID");
        }
    }

    public record GeneratedToken(String token, Instant expiresAt) {
    }

    public record ParseResult(boolean valid, Claims claims, String errorCode) {
        static ParseResult ok(Claims claims) {
            return new ParseResult(true, claims, null);
        }

        static ParseResult fail(String errorCode) {
            return new ParseResult(false, null, errorCode);
        }
    }
}
