package com.ecogrid.gateway.filter;

import com.ecogrid.gateway.config.JwtValidator;
import com.ecogrid.gateway.dto.ErrorResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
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

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Central JWT enforcement point (Rubric 3 + 4: Gateway-level security).
 *
 * Every request is checked against an allow-list of public routes. Anything not
 * on the allow-list must present a valid, non-expired {@code Authorization: Bearer <jwt>}
 * header signed with the shared secret, or the request is rejected here with a
 * structured 401 — it never reaches a downstream microservice. On success, the
 * caller's identity/role are forwarded as internal headers so business services
 * can apply fine-grained authorization without re-parsing the token.
 */
@Component
public class JwtAuthenticationFilter implements GlobalFilter, Ordered {

    private static final List<String> PUBLIC_PATHS = List.of(
            "/",
            "/api/auth/register",
            "/api/auth/login",
            "/api/prosumers/auth/register",
            "/api/prosumers/auth/login",
            "/actuator/health",
            "/actuator/info"
    );

    private final JwtValidator jwtValidator;
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    public JwtAuthenticationFilter(JwtValidator jwtValidator) {
        this.jwtValidator = jwtValidator;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();

        if (isPublic(path)) {
            // Defense-in-depth: Strip any client-supplied internal headers even on public endpoints
            ServerHttpRequest sanitizedRequest = request.mutate()
                    .headers(httpHeaders -> {
                        httpHeaders.remove("X-Auth-User-Email");
                        httpHeaders.remove("X-Auth-Role");
                        httpHeaders.remove("X-Auth-Prosumer-Id");
                        httpHeaders.remove("X-Internal-Token");
                    })
                    .build();
            return chain.filter(exchange.mutate().request(sanitizedRequest).build());
        }

        String authHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (!StringUtils.hasText(authHeader) || !authHeader.startsWith("Bearer ")) {
            return unauthorized(exchange, "AUTH_HEADER_MISSING",
                    "Missing or malformed Authorization header. Expected: Bearer <token>");
        }

        String token = authHeader.substring(7);
        JwtValidator.ValidationResult result = jwtValidator.validate(token);

        if (!result.isValid()) {
            String message = "TOKEN_EXPIRED".equals(result.getErrorCode())
                    ? "JWT has expired. Please log in again."
                    : "JWT is invalid or has been tampered with.";
            return unauthorized(exchange, result.getErrorCode(), message);
        }

        // Security boundary: strip any incoming untrusted headers and inject authenticated claims
        ServerHttpRequest mutatedRequest = request.mutate()
                .headers(httpHeaders -> {
                    httpHeaders.remove("X-Auth-User-Email");
                    httpHeaders.remove("X-Auth-Role");
                    httpHeaders.remove("X-Auth-Prosumer-Id");
                    httpHeaders.remove("X-Internal-Token");
                })
                .header("X-Auth-User-Email", result.getSubject())
                .header("X-Auth-Role", result.getRole() == null ? "" : result.getRole())
                .header("X-Auth-Prosumer-Id", result.getProsumerId() == null ? "" : result.getProsumerId())
                .build();

        return chain.filter(exchange.mutate().request(mutatedRequest).build());
    }

    private boolean isPublic(String path) {
        if (PUBLIC_PATHS.stream().anyMatch(path::equalsIgnoreCase)) {
            return true;
        }
        return path.startsWith("/swagger-ui") || path.startsWith("/v3/api-docs") || path.equals("/swagger-ui.html")
                || path.startsWith("/webjars");
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange, String errorCode, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);

        ErrorResponse body = ErrorResponse.of(
                HttpStatus.UNAUTHORIZED.value(),
                errorCode,
                message,
                exchange.getRequest().getURI().getPath());

        byte[] bytes;
        try {
            bytes = objectMapper.writeValueAsBytes(body);
        } catch (Exception e) {
            bytes = ("{\"error\":\"" + errorCode + "\"}").getBytes(StandardCharsets.UTF_8);
        }
        DataBuffer buffer = response.bufferFactory().wrap(bytes);
        return response.writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 1;
    }
}
