package com.ecogrid.gateway.filter;

import com.ecogrid.gateway.config.JwtProperties;
import com.ecogrid.gateway.config.ProductionSecretGuard;
import com.ecogrid.gateway.config.RateLimitProperties;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.*;

class RateLimitingFilterTest {

    private static final GatewayFilterChain PASS_THROUGH = exchange -> Mono.empty();

    @Test
    void enforcesAuthRateLimitAndReturns429WithRetryAfter_behindTrustedProxy() {
        RateLimitProperties props = new RateLimitProperties();
        props.setTrustProxyHeaders(true);
        props.setAuthRequestsPerMinute(2);
        Clock fixedClock = Clock.fixed(Instant.parse("2026-11-29T10:00:15Z"), ZoneOffset.UTC);
        RateLimitingFilter filter = new RateLimitingFilter(props, fixedClock);

        for (int i = 0; i < 2; i++) {
            MockServerWebExchange ex = MockServerWebExchange.from(
                    MockServerHttpRequest.post("/api/auth/login")
                            .header("X-Real-IP", "203.0.113.10")
                            .header("X-Forwarded-For", "1.1.1." + i + ", 203.0.113.10")
                            .build());
            filter.filter(ex, PASS_THROUGH).block();
            assertThat(ex.getResponse().getStatusCode()).isNull();
            assertThat(ex.getResponse().getHeaders().getFirst("X-RateLimit-Limit")).isEqualTo("2");
        }

        // Even with a different spoofed leftmost X-Forwarded-For IP, the real client IP is still rate-limited!
        MockServerWebExchange blocked = MockServerWebExchange.from(
                MockServerHttpRequest.post("/api/auth/login")
                        .header("X-Real-IP", "203.0.113.10")
                        .header("X-Forwarded-For", "9.9.9.9, 203.0.113.10")
                        .build());
        filter.filter(blocked, PASS_THROUGH).block();

        assertThat(blocked.getResponse().getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(blocked.getResponse().getHeaders().getFirst("X-RateLimit-Remaining")).isEqualTo("0");
        assertThat(blocked.getResponse().getHeaders().getFirst(HttpHeaders.RETRY_AFTER)).isNotBlank();
    }

    @Test
    void ignoresSpoofedForwardedHeadersWhenTrustProxyHeadersIsFalse() {
        RateLimitProperties props = new RateLimitProperties();
        props.setTrustProxyHeaders(false);
        props.setAuthRequestsPerMinute(1);
        RateLimitingFilter filter = new RateLimitingFilter(props);

        MockServerWebExchange first = MockServerWebExchange.from(
                MockServerHttpRequest.post("/api/auth/login")
                        .remoteAddress(new InetSocketAddress("192.0.2.50", 12345))
                        .header("X-Real-IP", "10.0.0.1")
                        .header("X-Forwarded-For", "10.0.0.1")
                        .build());
        filter.filter(first, PASS_THROUGH).block();
        assertThat(first.getResponse().getStatusCode()).isNull();

        MockServerWebExchange second = MockServerWebExchange.from(
                MockServerHttpRequest.post("/api/auth/login")
                        .remoteAddress(new InetSocketAddress("192.0.2.50", 12346))
                        .header("X-Real-IP", "10.0.0.2")
                        .header("X-Forwarded-For", "10.0.0.2")
                        .build());
        filter.filter(second, PASS_THROUGH).block();
        assertThat(second.getResponse().getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
    }

    @Test
    void enforcesSeparateRecommendationQuotaAndResetsNextWindow() {
        RateLimitProperties props = new RateLimitProperties();
        props.setTrustProxyHeaders(true);
        props.setRecommendationRequestsPerMinute(1);
        AtomicLong currentMillis = new AtomicLong(1_700_000_000_000L);
        Clock mutableClock = new Clock() {
            @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(java.time.ZoneId zone) { return this; }
            @Override public Instant instant() { return Instant.ofEpochMilli(currentMillis.get()); }
        };
        RateLimitingFilter filter = new RateLimitingFilter(props, mutableClock);

        MockServerWebExchange first = MockServerWebExchange.from(
                MockServerHttpRequest.post("/api/matching/recommendations/energy")
                        .header("X-Forwarded-For", "spoofed-1, 198.51.100.5").build());
        filter.filter(first, PASS_THROUGH).block();
        assertThat(first.getResponse().getStatusCode()).isNull();

        MockServerWebExchange second = MockServerWebExchange.from(
                MockServerHttpRequest.post("/api/matching/recommendations/energy")
                        .header("X-Forwarded-For", "spoofed-2, 198.51.100.5").build());
        filter.filter(second, PASS_THROUGH).block();
        assertThat(second.getResponse().getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);

        // Advance into next 60s window
        currentMillis.addAndGet(61_000L);
        MockServerWebExchange afterWindow = MockServerWebExchange.from(
                MockServerHttpRequest.post("/api/matching/recommendations/energy")
                        .header("X-Forwarded-For", "spoofed-3, 198.51.100.5").build());
        filter.filter(afterWindow, PASS_THROUGH).block();
        assertThat(afterWindow.getResponse().getStatusCode()).isNull();
    }

    @Test
    void skipsNonApiEndpointsAndDisabledMode() {
        RateLimitProperties props = new RateLimitProperties();
        props.setAuthRequestsPerMinute(1);
        RateLimitingFilter filter = new RateLimitingFilter(props);

        MockServerWebExchange health = MockServerWebExchange.from(
                MockServerHttpRequest.get("/actuator/health").build());
        filter.filter(health, PASS_THROUGH).block();
        assertThat(health.getResponse().getHeaders().getFirst("X-RateLimit-Limit")).isNull();

        props.setEnabled(false);
        MockServerWebExchange login = MockServerWebExchange.from(
                MockServerHttpRequest.post("/api/auth/login").build());
        filter.filter(login, PASS_THROUGH).block();
        assertThat(login.getResponse().getHeaders().getFirst("X-RateLimit-Limit")).isNull();
    }

    @Test
    void productionSecretGuard_rejectsDevAndPlaceholderSecrets() {
        JwtProperties devProps = new JwtProperties();
        devProps.setSecret("dev-only-change-me-super-secret-key-for-local-testing-only-32bytes");
        assertThatThrownBy(() -> new ProductionSecretGuard(devProps).verifySecrets())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("placeholder");

        JwtProperties validProps = new JwtProperties();
        validProps.setSecret("a9f8c7d6e5b4a39281706f5e4d3c2b1a0987654321fedcba");
        assertThatCode(() -> new ProductionSecretGuard(validProps).verifySecrets()).doesNotThrowAnyException();
    }
}
