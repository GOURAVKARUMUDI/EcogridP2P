package com.ecogrid.gateway.filter;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Applies standard defensive HTTP security headers on all proxied gateway
 * responses (clickjacking, MIME sniffing, referrer leakage, and cache control
 * for authenticated API responses).
 */
@Component
public class SecurityHeadersFilter implements GlobalFilter, Ordered {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        HttpHeaders headers = exchange.getResponse().getHeaders();
        setIfMissing(headers, "X-Content-Type-Options", "nosniff");
        setIfMissing(headers, "X-Frame-Options", "DENY");
        setIfMissing(headers, "Referrer-Policy", "strict-origin-when-cross-origin");
        setIfMissing(headers, "Permissions-Policy", "geolocation=(), microphone=(), camera=()");
        if (exchange.getRequest().getURI().getPath().startsWith("/api/")) {
            setIfMissing(headers, HttpHeaders.CACHE_CONTROL, "no-store");
        }
        return chain.filter(exchange);
    }

    private void setIfMissing(HttpHeaders headers, String name, String value) {
        if (!headers.containsKey(name)) {
            headers.set(name, value);
        }
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 2;
    }
}
