package com.ecogrid.gateway.routing;

import com.ecogrid.gateway.filter.CorrelationIdFilter;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

class GatewayRouteMappingTest {

    private final CorrelationIdFilter correlationIdFilter = new CorrelationIdFilter();

    @Test
    @DisplayName("CorrelationIdFilter: injects X-Correlation-Id when not supplied by client")
    void testCorrelationIdFilter_generatesIdWhenMissing() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/settlement").build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        AtomicBoolean chainExecuted = new AtomicBoolean(false);

        GatewayFilterChain chain = ex -> {
            chainExecuted.set(true);
            String correlationId = ex.getRequest().getHeaders().getFirst(CorrelationIdFilter.CORRELATION_ID_HEADER);
            assertThat(correlationId).isNotNull().isNotBlank();
            return Mono.empty();
        };

        correlationIdFilter.filter(exchange, chain).block();

        assertThat(chainExecuted.get()).isTrue();
        String responseCorrelationId = exchange.getResponse().getHeaders().getFirst(CorrelationIdFilter.CORRELATION_ID_HEADER);
        assertThat(responseCorrelationId).isNotNull().isNotBlank();
    }

    @Test
    @DisplayName("CorrelationIdFilter: preserves existing client X-Correlation-Id")
    void testCorrelationIdFilter_preservesClientSuppliedId() {
        String clientTraceId = "client-trace-12345";
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/settlement")
                .header(CorrelationIdFilter.CORRELATION_ID_HEADER, clientTraceId)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        GatewayFilterChain chain = ex -> {
            String forwardedTraceId = ex.getRequest().getHeaders().getFirst(CorrelationIdFilter.CORRELATION_ID_HEADER);
            assertThat(forwardedTraceId).isEqualTo(clientTraceId);
            return Mono.empty();
        };

        correlationIdFilter.filter(exchange, chain).block();

        String responseTraceId = exchange.getResponse().getHeaders().getFirst(CorrelationIdFilter.CORRELATION_ID_HEADER);
        assertThat(responseTraceId).isEqualTo(clientTraceId);
    }
}

