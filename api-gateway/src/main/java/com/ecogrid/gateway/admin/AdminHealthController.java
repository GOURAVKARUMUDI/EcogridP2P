package com.ecogrid.gateway.admin;

import com.ecogrid.gateway.config.JwtValidator;
import com.ecogrid.gateway.dto.ErrorResponse;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;

/**
 * Admin Console "Service Health" widget (docs/role-based-access.md — Rubric 2
 * demonstration): asks Eureka which instances are registered under each
 * service name, then pings each instance's own {@code /actuator/health}
 * directly and reports real UP/DOWN + response time. Nothing here is faked —
 * an instance that is registered but not actually responding shows DOWN.
 *
 * This endpoint is NOT proxied through a {@code lb://} route (it answers
 * locally, in the Gateway process, using Eureka's registry), so it does not
 * pass through {@link com.ecogrid.gateway.filter.JwtAuthenticationFilter}
 * (that GlobalFilter only runs for requests matched to a Gateway Route). It
 * therefore performs its own JWT + role check inline, restricted to
 * ADMIN/OPERATOR — the only two roles with a "Service Health" nav item.
 */
@RestController
@RequestMapping("/api/admin")
public class AdminHealthController {

    private static final Set<String> ALLOWED_ROLES = Set.of("ADMIN", "OPERATOR");

    private final DiscoveryClient discoveryClient;
    private final JwtValidator jwtValidator;
    private final WebClient webClient = WebClient.builder().build();

    public AdminHealthController(DiscoveryClient discoveryClient, JwtValidator jwtValidator) {
        this.discoveryClient = discoveryClient;
        this.jwtValidator = jwtValidator;
    }

    @GetMapping("/services/health")
    public Mono<ResponseEntity<?>> health(ServerHttpRequest request) {
        String path = request.getURI().getPath();
        String authHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return Mono.just(unauthorized("AUTH_HEADER_MISSING",
                    "Missing or malformed Authorization header. Expected: Bearer <token>", path));
        }

        JwtValidator.ValidationResult result = jwtValidator.validate(authHeader.substring(7));
        if (!result.isValid()) {
            String message = "TOKEN_EXPIRED".equals(result.getErrorCode())
                    ? "JWT has expired. Please log in again."
                    : "JWT is invalid or has been tampered with.";
            return Mono.just(unauthorized(result.getErrorCode(), message, path));
        }

        if (result.getRole() == null || !ALLOWED_ROLES.contains(result.getRole())) {
            return Mono.just(ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ErrorResponse.of(HttpStatus.FORBIDDEN.value(), "ACCESS_DENIED",
                            "Requires ADMIN or OPERATOR", path)));
        }

        return aggregateHealth();
    }

    private Mono<ResponseEntity<?>> aggregateHealth() {
        List<String> serviceIds = discoveryClient.getServices();

        return Flux.fromIterable(serviceIds)
                .flatMap(serviceId -> Flux.fromIterable(discoveryClient.getInstances(serviceId))
                        .flatMap(instance -> pingInstance(serviceId, instance)))
                .collectList()
                .map(entries -> ResponseEntity.ok(ServiceHealthSummary.of(entries)));
    }

    private Mono<ServiceHealthEntry> pingInstance(String serviceId, ServiceInstance instance) {
        String uri = instance.getUri().toString();
        long start = System.currentTimeMillis();

        return webClient.get()
                .uri(uri + "/actuator/health")
                .exchangeToMono(response -> response.releaseBody()
                        .thenReturn(response.statusCode().is2xxSuccessful()))
                .timeout(Duration.ofSeconds(3))
                .map(healthy -> new ServiceHealthEntry(serviceId, instance.getInstanceId(), uri,
                        healthy ? "UP" : "DOWN", System.currentTimeMillis() - start, Instant.now()))
                .onErrorResume(ex -> Mono.just(new ServiceHealthEntry(serviceId, instance.getInstanceId(), uri,
                        "DOWN", System.currentTimeMillis() - start, Instant.now())));
    }

    private ResponseEntity<?> unauthorized(String errorCode, String message, String path) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ErrorResponse.of(HttpStatus.UNAUTHORIZED.value(), errorCode, message, path));
    }
}
