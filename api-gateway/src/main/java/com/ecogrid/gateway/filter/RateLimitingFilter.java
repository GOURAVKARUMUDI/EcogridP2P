package com.ecogrid.gateway.filter;

import com.ecogrid.gateway.config.RateLimitProperties;
import com.ecogrid.gateway.dto.ErrorResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * In-memory per-IP rate limiting filter for EcoGrid API Gateway (Phase 3 Security Hardening).
 *
 * Applies tiered 60-second window quotas:
 * <ul>
 *   <li>Auth endpoints ({@code /api/auth/**}, {@code /api/prosumers/auth/**}): strictest quota against brute force.</li>
 *   <li>Recommendation endpoints ({@code /api/matching/recommendations/**}): dedicated quota for optimization workload.</li>
 *   <li>General API endpoints ({@code /api/**}): standard abuse protection.</li>
 * </ul>
 *
 * Limitation: state is local to a single gateway instance. For multi-replica horizontal
 * scaling, replace the in-memory map with a distributed Redis token bucket.
 */
@Component
public class RateLimitingFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(RateLimitingFilter.class);
    private static final long WINDOW_MS = 60_000L;

    private final RateLimitProperties properties;
    private final Clock clock;
    private final ConcurrentHashMap<String, WindowCounter> buckets = new ConcurrentHashMap<>();
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    @Autowired
    public RateLimitingFilter(RateLimitProperties properties) {
        this(properties, Clock.systemUTC());
    }

    RateLimitingFilter(RateLimitProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        if (!properties.isEnabled()) {
            return chain.filter(exchange);
        }

        String path = exchange.getRequest().getURI().getPath();
        if (!path.startsWith("/api/")) {
            return chain.filter(exchange);
        }

        String tier;
        int limit;
        if (isAuthPath(path)) {
            tier = "auth";
            limit = properties.getAuthRequestsPerMinute();
        } else if (isRecommendationPath(path)) {
            tier = "recommendation";
            limit = properties.getRecommendationRequestsPerMinute();
        } else {
            tier = "general";
            limit = properties.getGeneralApiRequestsPerMinute();
        }

        if (limit <= 0) {
            return chain.filter(exchange);
        }

        long nowMs = clock.millis();
        long windowId = nowMs / WINDOW_MS;
        String clientIp = resolveClientIp(exchange.getRequest());
        String key = tier + ":" + clientIp;

        if (buckets.size() > properties.getMaxBuckets()) {
            buckets.entrySet().removeIf(e -> e.getValue().windowId < windowId);
            if (buckets.size() > properties.getMaxBuckets()) {
                buckets.clear();
            }
        }

        WindowCounter counter = buckets.compute(key, (k, existing) -> {
            if (existing == null || existing.windowId != windowId) {
                return new WindowCounter(windowId);
            }
            return existing;
        });

        int used = counter.count.incrementAndGet();
        int remaining = Math.max(0, limit - used);
        long retryAfterSeconds = Math.max(1L, ((windowId + 1) * WINDOW_MS - nowMs + 999L) / 1000L);

        HttpHeaders responseHeaders = exchange.getResponse().getHeaders();
        responseHeaders.set("X-RateLimit-Limit", String.valueOf(limit));
        responseHeaders.set("X-RateLimit-Remaining", String.valueOf(remaining));

        if (used > limit) {
            log.warn("Rate limit exceeded tier={} ip={} path={} used={}/{}", tier, clientIp, path, used, limit);
            return tooManyRequests(exchange, tier, limit, retryAfterSeconds);
        }

        return chain.filter(exchange);
    }

    private boolean isAuthPath(String path) {
        return path.startsWith("/api/auth/") || path.startsWith("/api/prosumers/auth/");
    }

    private boolean isRecommendationPath(String path) {
        return path.startsWith("/api/matching/recommendations");
    }

    private String resolveClientIp(ServerHttpRequest request) {
        if (properties.isTrustProxyHeaders()) {
            // Nginx sets X-Real-IP authoritatively to $remote_addr, overwriting any client-supplied value.
            String realIp = request.getHeaders().getFirst("X-Real-IP");
            if (StringUtils.hasText(realIp)) {
                return realIp.trim();
            }
            // Fallback: use the RIGHTMOST entry appended by the trusted reverse proxy, never the client-spoofable leftmost entry.
            String forwarded = request.getHeaders().getFirst("X-Forwarded-For");
            if (StringUtils.hasText(forwarded)) {
                int lastComma = forwarded.lastIndexOf(',');
                return (lastComma >= 0 ? forwarded.substring(lastComma + 1) : forwarded).trim();
            }
        }
        InetSocketAddress remote = request.getRemoteAddress();
        if (remote != null && remote.getAddress() != null) {
            return remote.getAddress().getHostAddress();
        }
        return "unknown";
    }

    private Mono<Void> tooManyRequests(ServerWebExchange exchange, String tier, int limit, long retryAfterSeconds) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        response.getHeaders().set(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfterSeconds));

        ErrorResponse body = ErrorResponse.of(
                HttpStatus.TOO_MANY_REQUESTS.value(),
                "RATE_LIMIT_EXCEEDED",
                "Too many requests for " + tier + " endpoint (limit " + limit + "/min). Retry after " + retryAfterSeconds + "s.",
                exchange.getRequest().getURI().getPath()
        );

        byte[] bytes;
        try {
            bytes = objectMapper.writeValueAsBytes(body);
        } catch (Exception e) {
            bytes = "{\"error\":\"RATE_LIMIT_EXCEEDED\"}".getBytes(StandardCharsets.UTF_8);
        }
        DataBuffer buffer = response.bufferFactory().wrap(bytes);
        return response.writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 1;
    }

    private static final class WindowCounter {
        final long windowId;
        final AtomicInteger count = new AtomicInteger(0);

        WindowCounter(long windowId) {
            this.windowId = windowId;
        }
    }
}
