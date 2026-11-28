package com.ecogrid.prosumer.security;

import com.ecogrid.prosumer.entity.Prosumer;
import com.ecogrid.prosumer.entity.Role;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

class JwtServiceTest {

    private static final UUID TEST_UUID = UUID.fromString("77777777-7777-7777-7777-777777777777");

    private JwtProperties properties(long expirationMs) {
        JwtProperties props = new JwtProperties();
        props.setSecret("test-only-secret-key-that-is-long-enough-for-hs256-signing");
        props.setExpirationMs(expirationMs);
        return props;
    }

    private Prosumer sampleProsumer() {
        Prosumer prosumer = new Prosumer();
        prosumer.setProsumerId(TEST_UUID);
        prosumer.setEmail("anita@ecogrid.dev");
        prosumer.setRole(Role.PROSUMER);
        return prosumer;
    }

    @Test
    void generatedToken_isValidAndCarriesClaims() {
        JwtService jwtService = new JwtService(properties(60_000));
        JwtService.GeneratedToken token = jwtService.generateToken(sampleProsumer());

        Optional<Claims> claims = jwtService.parseClaims(token.token());

        assertThat(claims).isPresent();
        assertThat(claims.get().getIssuer()).isEqualTo(JwtService.ISSUER);
        assertThat(claims.get().getAudience()).contains(JwtService.AUDIENCE);
        assertThat(claims.get().getSubject()).isEqualTo("anita@ecogrid.dev");
        assertThat(claims.get().get("role", String.class)).isEqualTo("PROSUMER");
        assertThat(claims.get().get("prosumerId", String.class)).isEqualTo(TEST_UUID.toString());
    }

    @Test
    void nonHs256AlgorithmAndUntrustedClaims_areRejected() {
        JwtProperties props = new JwtProperties();
        String longSecret = "01234567890123456789012345678901234567890123456789012345678901234567";
        props.setSecret(longSecret);
        props.setExpirationMs(60_000);
        JwtService jwtService = new JwtService(props);
        var key = io.jsonwebtoken.security.Keys.hmacShaKeyFor(longSecret.getBytes(java.nio.charset.StandardCharsets.UTF_8));

        String hs512 = io.jsonwebtoken.Jwts.builder()
                .issuer(JwtService.ISSUER)
                .audience().add(JwtService.AUDIENCE).and()
                .subject("anita@ecogrid.dev")
                .claim("role", "PROSUMER")
                .claim("prosumerId", TEST_UUID.toString())
                .issuedAt(new java.util.Date())
                .expiration(new java.util.Date(System.currentTimeMillis() + 60_000))
                .signWith(key, io.jsonwebtoken.Jwts.SIG.HS512)
                .compact();
        assertThat(jwtService.parseAndValidate(hs512).valid()).isFalse();

        String wrongIssuer = io.jsonwebtoken.Jwts.builder()
                .issuer("other-issuer")
                .audience().add(JwtService.AUDIENCE).and()
                .subject("anita@ecogrid.dev")
                .issuedAt(new java.util.Date())
                .expiration(new java.util.Date(System.currentTimeMillis() + 60_000))
                .signWith(key, io.jsonwebtoken.Jwts.SIG.HS256)
                .compact();
        assertThat(jwtService.parseAndValidate(wrongIssuer).valid()).isFalse();

        String wrongAud = io.jsonwebtoken.Jwts.builder()
                .issuer(JwtService.ISSUER)
                .audience().add("wrong-aud").and()
                .subject("anita@ecogrid.dev")
                .issuedAt(new java.util.Date())
                .expiration(new java.util.Date(System.currentTimeMillis() + 60_000))
                .signWith(key, io.jsonwebtoken.Jwts.SIG.HS256)
                .compact();
        assertThat(jwtService.parseAndValidate(wrongAud).valid()).isFalse();

        String noSubject = io.jsonwebtoken.Jwts.builder()
                .issuer(JwtService.ISSUER)
                .audience().add(JwtService.AUDIENCE).and()
                .issuedAt(new java.util.Date())
                .expiration(new java.util.Date(System.currentTimeMillis() + 60_000))
                .signWith(key, io.jsonwebtoken.Jwts.SIG.HS256)
                .compact();
        assertThat(jwtService.parseAndValidate(noSubject).valid()).isFalse();
        assertThat(jwtService.parseAndValidate("").valid()).isFalse();
    }

    @Test
    void expiredToken_failsParsing() throws InterruptedException {
        JwtService jwtService = new JwtService(properties(1));
        JwtService.GeneratedToken token = jwtService.generateToken(sampleProsumer());

        Thread.sleep(15);

        Optional<Claims> claims = jwtService.parseClaims(token.token());

        assertThat(claims).isEmpty();
    }

    @Test
    void malformedToken_failsParsing() {
        JwtService jwtService = new JwtService(properties(60_000));

        Optional<Claims> claims = jwtService.parseClaims("not-a-real-jwt");

        assertThat(claims).isEmpty();
    }

    @Test
    void missingSecret_throwsOnConstruction() {
        JwtProperties props = new JwtProperties();
        props.setSecret("");

        org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class,
                () -> new JwtService(props));
    }

    @Test
    void weakSecret_throwsOnConstruction() {
        JwtProperties props = new JwtProperties();
        props.setSecret("too-short-key");

        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> new JwtService(props));
    }

    @Test
    void tamperedToken_failsParsing() {
        JwtService jwtService = new JwtService(properties(60_000));
        JwtService.GeneratedToken token = jwtService.generateToken(sampleProsumer());
        String tampered = token.token().substring(0, token.token().length() - 4) + "abcd";

        Optional<Claims> claims = jwtService.parseClaims(tampered);
        assertThat(claims).isEmpty();
    }
}
